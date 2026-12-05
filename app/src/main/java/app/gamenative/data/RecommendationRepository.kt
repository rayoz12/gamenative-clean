package app.gamenative.data

import android.content.Context
import app.gamenative.PrefManager
import app.gamenative.utils.Net
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    private const val MOCK_HERO_RESPONSE = false

    internal val MOCK_HERO_JSON = """
        {
          "recommendation": null,
          "featured": {
            "campaignId": "mock-whisk",
            "title": "Whisk",
            "appId": 3602270,
            "developer": "Double Dusk Inc.",
            "heroImageUrl": "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/3602270/92fb97a2832c9c075165c43d14d974c730ca716b/library_hero.jpg",
            "capsuleImageUrl": "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/3602270/435512f90bdf39498f17fcbd103b19fa1223a430/library_capsule.jpg",
            "screenshots": [
              "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/3602270/e0a52a09cd85472aecfb430ad086aae040cb100c/ss_e0a52a09cd85472aecfb430ad086aae040cb100c.1920x1080.jpg",
              "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/3602270/77719570b08d1b46facf8477df20aa5b97b54573/ss_77719570b08d1b46facf8477df20aa5b97b54573.1920x1080.jpg",
              "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/3602270/08fd286888a7efb1e782a5106fdb1b1f237bcdb2/ss_08fd286888a7efb1e782a5106fdb1b1f237bcdb2.1920x1080.jpg"
            ],
            "tags": ["Action", "Indie"],
            "status": "COMING_SOON",
            "description": {
              "en": "Whisk is a two-player platformer about shared movement and communication. Coordinate jumps, climbs and throws with a partner to get every Dreamcat home."
            },
            "actions": [
              { "type": "WISHLIST", "url": "https://store.steampowered.com/app/3602270/", "store": "Steam", "style": "primary" },
              { "type": "GET_DEMO", "url": "https://store.steampowered.com/app/3602270/", "appId": 4320000 },
              { "type": "VISIT", "url": "https://store.steampowered.com/app/3602270/" }
            ]
          },
          "featuredList": [
            {
              "campaignId": "mock-lethal",
              "title": "Lethal Company",
              "appId": 1966720,
              "developer": "Zeekerss",
              "heroImageUrl": "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/1966720/library_hero.jpg",
              "capsuleImageUrl": "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/1966720/library_600x900.jpg",
              "tags": ["Roguelike", "Action"],
              "status": "AVAILABLE",
              "description": { "en": "Battle beyond the Underworld using dark sorcery to take on the Titan of Time." },
              "actions": [
                { "type": "VISIT", "url": "https://store.steampowered.com/app/1966720/", "store": "Steam", "style": "primary" }
              ]
            },
            {
              "campaignId": "mock-wukong",
              "title": "Black Myth: Wukong",
              "appId": 2358720,
              "developer": "Game Science",
              "heroImageUrl": "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/2358720/library_hero.jpg",
              "capsuleImageUrl": "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/2358720/library_600x900.jpg",
              "tags": ["Card Game", "Roguelike"],
              "status": "AVAILABLE",
              "description": { "en": "A poker roguelike. Build illegal poker hands and discover game-changing jokers." },
              "actions": [
                { "type": "VISIT", "url": "https://store.steampowered.com/app/2358720/", "store": "Steam", "style": "primary" }
              ]
            }
          ]
        }
    """.trimIndent()

    private val json = Json { ignoreUnknownKeys = true }

    // Latest featured from the most recent fetch. Kept in memory (not the disk cache) so the
    // featured decision is always live and never served stale from the daily recommendation cache.
    @Volatile private var lastFeatured: List<FeaturedItem> = emptyList()
    private val featuredListState = MutableStateFlow<List<FeaturedItem>>(emptyList())

    /**
     * Static recommendation for the All-tab hero slot. Sponsored/featured campaigns are ignored:
     * this fork does not render paid placements. The recommendation stays stable for the day via
     * its own cache; the cache is the offline fallback.
     */
    suspend fun getHero(context: Context): HeroResponse =
        withContext(Dispatchers.IO) {
            val fetched = if (MOCK_HERO_RESPONSE) parseHero(MOCK_HERO_JSON) else fetchRemote()
            if (fetched != null) {
                lastFeatured = emptyList()
                featuredListState.value = emptyList()
                return@withContext HeroResponse(recommendation = stableRecommendation(fetched.recommendation))
            }
            // Offline: last stable recommendation (or bundled), no featured.
            HeroResponse(recommendation = loadCachedRecommendation() ?: loadBundledFallback(context))
        }

    suspend fun getCurrentRecommendation(context: Context): RecommendedGame? =
        getHero(context).recommendation

    /** Discover-tab campaigns from the latest fetch; updates as fetches land. */
    val featuredList: StateFlow<List<FeaturedItem>> = featuredListState.asStateFlow()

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

    fun getFeaturedGame(context: Context, campaignId: String): RecommendedGame? =
        lastFeatured.firstOrNull { it.campaignId == campaignId }?.toRecommendedGame(context)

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
        return slot.takeIf { age in 0..HERO_SLOT_MAX_AGE_MS && (it.featured != null || it.recommendation != null) }
    }

    /** Remembers what the hero slot shows now; writes only when it changed. Call off the main thread. */
    fun saveLastHeroSlot(context: Context, shownFeatured: FeaturedItem?, recommendation: RecommendedGame?) {
        // A featured card is never kept across starts; only a recommendation is.
        val featured: FeaturedItem? = null
        if (shownFeatured != null && recommendation == null) return
        val previous = lastHeroSlot
        if (lastHeroSlotLoaded && previous != null &&
            previous.featured == featured && previous.recommendation == recommendation &&
            System.currentTimeMillis() - previous.savedAtMs in 0..CACHE_TTL_MS
        ) {
            return
        }
        val slot = LibraryHeroSlot(featured, recommendation, System.currentTimeMillis())
        lastHeroSlot = slot
        lastHeroSlotLoaded = true
        runCatching {
            val file = java.io.File(context.filesDir, HERO_SLOT_FILE)
            if (featured == null && recommendation == null) {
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
                if (hero != null && (hero.recommendation != null || hero.featured != null || hero.featuredList.isNotEmpty())) {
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

    private fun loadBundledFallback(context: Context): RecommendedGame? {
        return try {
            val body = context.assets.open("recommendations.json").bufferedReader().use { it.readText() }
            val list = json.decodeFromString<List<RecommendedGame>>(body)
            list.firstOrNull()
        } catch (e: Exception) {
            Timber.tag("RecommendationRepo").d(e, "Bundled recommendation fallback unavailable")
            null
        }
    }
}

/** The library hero slot as last shown: a featured campaign, else a recommendation. */
@kotlinx.serialization.Serializable
data class LibraryHeroSlot(
    val featured: FeaturedItem? = null,
    val recommendation: RecommendedGame? = null,
    val savedAtMs: Long = 0L,
)
