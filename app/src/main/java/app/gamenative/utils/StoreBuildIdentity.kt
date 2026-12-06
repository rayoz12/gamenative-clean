package app.gamenative.utils

import app.gamenative.data.GameSource
import app.gamenative.service.SteamService
import app.gamenative.service.amazon.AmazonService
import app.gamenative.service.epic.EpicService
import app.gamenative.service.store.StoreGames
import java.io.File
import org.json.JSONObject

/** The installed build of a store game, for local diagnostics. */
object StoreBuildIdentity {
    private const val MAX_INFO_BYTES = 256L * 1024
    private const val MAX_BUILD_LENGTH = 64

    fun build(source: GameSource, gameId: Int, install: File?): String? = when (source) {
        GameSource.STEAM -> runCatching {
            val branch = SteamService.getInstalledApp(gameId)?.branch ?: "public"
            SteamService.getAppInfoOf(gameId)?.branches?.get(branch)?.buildId?.takeIf { it > 0 }?.toString()
        }.getOrNull()
        GameSource.GOG -> runCatching { gogInfo(install, gameId)?.let { gogBuild(it) } }.getOrNull()
        GameSource.EPIC -> runCatching { EpicService.getEpicGameOf(gameId)?.version }.getOrNull()
        GameSource.AMAZON -> runCatching { AmazonService.getAmazonGameByAppId(gameId)?.versionId }.getOrNull()
        GameSource.CUSTOM_GAME -> null
        else -> StoreGames.game(gameId)?.installedVersion
    }?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_BUILD_LENGTH)

    private fun gogInfo(install: File?, gameId: Int): JSONObject? {
        if (install == null || !install.isDirectory) return null
        val name = "goggame-$gameId.info"
        val file = sequenceOf(File(install, name)).plus(
            install.listFiles()?.asSequence()?.filter { it.isDirectory }?.map { File(it, name) }.orEmpty(),
        ).firstOrNull { it.isFile && it.length() in 1..MAX_INFO_BYTES } ?: return null
        return runCatching { JSONObject(file.readText()) }.getOrNull()
    }

    private fun gogBuild(info: JSONObject): String? {
        fun text(name: String): String? =
            if (!info.has(name) || info.isNull(name)) null else info.optString(name).trim().ifEmpty { null }
        return text("buildId") ?: text("versionName")
    }
}
