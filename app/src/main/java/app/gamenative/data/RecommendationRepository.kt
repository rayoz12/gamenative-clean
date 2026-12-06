package app.gamenative.data

import android.content.Context
import app.gamenative.PrefManager
import app.gamenative.utils.Net
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import timber.log.Timber

object RecommendationRepository {

    private const val API_URL = "https://api.gamenative.app/api/games/hero"
    private const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Static recommendation for the All-tab hero slot. Promotional/sponsored fields are ignored:
     * this fork does not render paid placements. The recommendation stays stable for the day via
     * its own cache; the cache is the offline fallback.
     */
    suspend fun getHero(context: Context): HeroResponse =
        withContext(Dispatchers.IO) {
            val fetched = fetchRemote()
            if (fetched != null) {
                return@withContext HeroResponse(recommendation = stableRecommendation(fetched.recommendation))
            }
            // Offline: last stable recommendation.
            HeroResponse(recommendation = loadCachedRecommendation())
        }

    suspend fun getCurrentRecommendation(context: Context): RecommendedGame? =
        getHero(context).recommendation
    /** The day's cached static recommendation, if any; no network. */
    fun getCachedRecommendation(): RecommendedGame? = loadCachedRecommendation()

    // The recommendation the library hero currently shows: personalized when the user opted in,
    // else the static pick. Set by LibraryViewModel; read by the boot splash so both agree.
    @Volatile private var currentHeroRecommendation: RecommendedGame? = null

    fun setCurrentHeroRecommendation(rec: RecommendedGame?) {
        currentHeroRecommendation = rec
    }

    fun getCurrentHeroRecommendation(): RecommendedGame? = currentHeroRecommendation ?: loadCachedRecommendation()

    // Today's personalized Discover cards (empty unless the user opted in); the boot splash
    // rotates through them so it isn't stuck on the single hero pick.
    @Volatile private var recommendationPool: List<app.gamenative.data.gog.GogRecCard> = emptyList()

    fun setRecommendationPool(cards: List<app.gamenative.data.gog.GogRecCard>) {
        recommendationPool = cards
    }

    fun getRecommendationPool(): List<app.gamenative.data.gog.GogRecCard> = recommendationPool

    // The library hero slot as last shown, so a cold start can place the card with the first
    // list instead of inserting it once the fetch lands. Only a placeholder until getHero
    // resolves; the live fetch always decides what the slot finally shows.
    private const val HERO_SLOT_FILE = "library_hero_slot.json"
    private const val HERO_SLOT_MAX_AGE_MS = 3L * 24L * 60L * 60L * 1000L
    @Volatile private var lastHeroSlot: LibraryHeroSlot? = null
    @Volatile private var lastHeroSlotLoaded = false

    /** The last shown hero slot (memory, else the small file in app storage); call off the main thread. */
    fun loadLastHeroSlot(context: Context): LibraryHeroSlot? {
        if (!lastHeroSlotLoaded) {
            lastHeroSlot = runCatching {
                val file = java.io.File(context.filesDir, HERO_SLOT_FILE)
                if (file.isFile) json.decodeFromString<LibraryHeroSlot>(file.readText()) else null
            }.onFailure {
                Timber.tag("RecommendationRepo").d(it, "Failed to read the last hero slot")
            }.getOrNull()
            lastHeroSlotLoaded = true
        }
        val slot = lastHeroSlot ?: return null
        val age = System.currentTimeMillis() - slot.savedAtMs
        return slot.takeIf { age in 0..HERO_SLOT_MAX_AGE_MS && it.recommendation != null }
    }

    /** Remembers what the hero slot shows now; writes only when it changed. Call off the main thread. */
    fun saveLastHeroSlot(context: Context, recommendation: RecommendedGame?) {
        val previous = lastHeroSlot
        if (lastHeroSlotLoaded && previous != null &&
            previous.recommendation == recommendation &&
            System.currentTimeMillis() - previous.savedAtMs in 0..CACHE_TTL_MS
        ) {
            return
        }
        val slot = LibraryHeroSlot(recommendation, System.currentTimeMillis())
        lastHeroSlot = slot
        lastHeroSlotLoaded = true
        runCatching {
            val file = java.io.File(context.filesDir, HERO_SLOT_FILE)
            if (recommendation == null) {
                file.delete()
            } else {
                file.writeText(json.encodeToString(slot))
            }
        }.onFailure {
            Timber.tag("RecommendationRepo").d(it, "Failed to save the last hero slot")
        }
    }

    private fun fetchRemote(): HeroResponse? {
        return try {
            val mediaType = "application/json".toMediaType()
            val body = "{}".toRequestBody(mediaType)
            val request = Request.Builder()
                .url(API_URL)
                .post(body)
                .header("Content-Type", "application/json")
                .build()
            Net.http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val responseBody = response.body?.string() ?: return null
                parseHero(responseBody)
            }
        } catch (e: Exception) {
            Timber.tag("RecommendationRepo").d(e, "Remote hero fetch failed, will try fallback")
            null
        }
    }

    /**
     * Keeps the recommendation stable for a day: reuses the cached pick until it goes stale,
     * then adopts (and caches) the freshly fetched one.
     */
    private fun stableRecommendation(fresh: RecommendedGame?): RecommendedGame? {
        val cached = loadCachedRecommendation()
        val cacheAgeMs = System.currentTimeMillis() - PrefManager.recommendationCacheTimestamp
        if (cached != null && cacheAgeMs in 0..CACHE_TTL_MS) return cached

        if (fresh != null) {
            PrefManager.recommendationCacheJson = json.encodeToString(fresh)
            PrefManager.recommendationCacheTimestamp = System.currentTimeMillis()
            return fresh
        }
        return cached
    }

    private fun loadCachedRecommendation(): RecommendedGame? {
        val cached = PrefManager.recommendationCacheJson
        if (cached.isEmpty()) return null
        return try {
            parseRecommendation(cached)
        } catch (e: Exception) {
            Timber.tag("RecommendationRepo").d(e, "Failed to parse cached recommendation")
            null
        }
    }

    private fun parseHero(body: String): HeroResponse? {
        val trimmed = body.trimStart()
        return when {
            trimmed.startsWith("{") -> {
                val hero = runCatching { json.decodeFromString<HeroResponse>(body) }.getOrNull()
                if (hero?.recommendation != null) {
                    hero
                } else {
                    // Legacy: a single recommendation object.
                    runCatching { json.decodeFromString<RecommendedGame>(body) }
                        .getOrNull()
                        ?.let { HeroResponse(recommendation = it) }
                }
            }
            // Legacy: the old bare array response.
            trimmed.startsWith("[") ->
                json.decodeFromString<List<RecommendedGame>>(body).firstOrNull()
                    ?.let { HeroResponse(recommendation = it) }
            else -> null
        }
    }

    /** Cache holds a bare recommendation object; tolerate legacy hero/array shapes too. */
    private fun parseRecommendation(body: String): RecommendedGame? {
        val trimmed = body.trimStart()
        return when {
            trimmed.startsWith("[") ->
                json.decodeFromString<List<RecommendedGame>>(body).firstOrNull()
            trimmed.startsWith("{") ->
                runCatching { json.decodeFromString<HeroResponse>(body).recommendation }.getOrNull()
                    ?: runCatching { json.decodeFromString<RecommendedGame>(body) }.getOrNull()
            else -> null
        }
    }

}

/** The library hero slot as last shown. */
@kotlinx.serialization.Serializable
data class LibraryHeroSlot(
    val recommendation: RecommendedGame? = null,
    val savedAtMs: Long = 0L,
)
