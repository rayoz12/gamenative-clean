package app.gamenative.ui.screen.support

import android.content.Context
import app.gamenative.api.SupportSuggestion
import app.gamenative.api.SuggestionConfigKeys
import app.gamenative.utils.BestConfigService
import app.gamenative.utils.ContainerUtils
import app.gamenative.utils.ManifestInstaller
import app.gamenative.utils.SessionReport
import com.winlator.container.Container
import com.winlator.container.ContainerData
import com.winlator.core.KeyValueSet
import com.winlator.core.envvars.EnvVars
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.json.JSONObject

object SupportSuggestionApplier {

    private const val MATCH_TYPE = "exact_gpu_match"

    private val COMPONENT_KEYS = setOf(
        "wineVersion", "dxwrapper", "dxwrapperConfig", "box64Version", "box64Preset", "emulator",
        "fexcoreVersion", "fexcorePreset", "graphicsDriver", "graphicsDriverVersion", "graphicsDriverConfig",
    )

    data class Edit(val key: String, val name: String?, val value: String?)

    sealed class Result {
        data object Done : Result()
        data object NoContainer : Result()
        data class MissingComponents(val names: List<String>) : Result()
        data class Failed(val message: String) : Result()
    }

    private fun kvRemove(data: String, key: String): String {
        val parts = mutableListOf<String>()
        for (pair in KeyValueSet(data)) {
            if (pair[0] != key) parts += "${pair[0]}=${pair[1]}"
        }
        return parts.joinToString(",")
    }

    internal fun updatesFor(live: ContainerData, edits: List<Edit>): Map<String, Any?> {
        val updates = linkedMapOf<String, Any?>()
        var env: EnvVars? = null
        val kv = linkedMapOf<String, String>()
        for (edit in edits) {
            when {
                edit.key == SupportSuggestion.ENV_KEY -> {
                    val name = edit.name ?: continue
                    val vars = env ?: EnvVars(live.envVars).also { env = it }
                    if (edit.value == null) vars.remove(name) else vars.put(name, edit.value)
                }
                edit.key.contains('.') -> {
                    val parent = edit.key.substringBefore('.')
                    val subKey = edit.key.substringAfter('.')
                    val current = kv[parent] ?: SuggestionConfigKeys.configValueOf(live, parent).orEmpty()
                    kv[parent] = if (edit.value == null) {
                        kvRemove(current, subKey)
                    } else {
                        KeyValueSet(current).put(subKey, edit.value).toString()
                    }
                }
                else -> {
                    val type = SuggestionConfigKeys.APPLICABLE_CONFIG_KEYS[edit.key] ?: continue
                    SuggestionConfigKeys.coerceConfigValue(type, edit.value)?.let { updates[edit.key] = it }
                }
            }
        }
        env?.let { updates[SupportSuggestion.ENV_KEY] = it.toString() }
        updates.putAll(kv)
        return updates
    }

    private fun componentJson(data: ContainerData): JSONObject = JSONObject().apply {
        put("containerVariant", data.containerVariant)
        put("wineVersion", data.wineVersion)
        put("dxwrapper", data.dxwrapper)
        put("dxwrapperConfig", data.dxwrapperConfig)
        put("box64Version", data.box64Version)
        put("box64Preset", data.box64Preset)
        put("emulator", data.emulator)
        put("fexcoreVersion", data.fexcoreVersion)
        put("fexcorePreset", data.fexcorePreset)
        put("graphicsDriver", data.graphicsDriver)
        put("graphicsDriverVersion", data.graphicsDriverVersion)
        put("graphicsDriverConfig", data.graphicsDriverConfig)
    }

    private suspend fun ensureComponents(
        context: Context,
        data: ContainerData,
        onProgress: (Float, String) -> Unit,
    ): Result? {
        val configJson = Json.parseToJsonElement(componentJson(data).toString()).jsonObject
        val requests = BestConfigService.resolveMissingManifestInstallRequests(
            context = context,
            configJson = configJson,
            matchType = MATCH_TYPE,
            preserveConfigValues = true,
        )
        for (request in requests) {
            val label = request.entry.id
            onProgress(-1f, label)
            val result = ManifestInstaller.installManifestEntry(
                context = context,
                entry = request.entry,
                isDriver = request.isDriver,
                contentType = request.contentType,
                onProgress = { progress -> onProgress(progress.coerceIn(0f, 1f), label) },
            )
            if (!result.success) return Result.Failed(result.message)
        }
        val missing = BestConfigService.parseConfigResult(
            context = context,
            configJson = configJson,
            matchType = MATCH_TYPE,
            applyKnownConfig = true,
            preserveConfigValues = true,
        ).missingComponents
        return if (missing.isNotEmpty()) Result.MissingComponents(missing) else null
    }

    internal suspend fun applyEdits(
        context: Context,
        container: Container,
        live: ContainerData,
        edits: List<Edit>,
        onProgress: (Float, String) -> Unit,
        beforeSave: () -> Unit,
        source: String,
    ): Result {
        val updated = ContainerUtils.applyBestConfigMapToContainerData(live, updatesFor(live, edits))
        if (edits.any { it.key.substringBefore('.') in COMPONENT_KEYS }) {
            ensureComponents(context, updated, onProgress)?.let { return it }
        }
        withContext(NonCancellable) {
            ContainerUtils.applyToContainer(context, container, updated)
            beforeSave()
            SessionReport.markConfigApplied(container, source)
        }
        return Result.Done
    }
}
