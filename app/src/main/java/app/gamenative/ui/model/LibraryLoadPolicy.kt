package app.gamenative.ui.model

/** Pure rules for how the library list loads and refreshes. */
internal object LibraryLoadPolicy {

    /**
     * Whether a filter pass shows the loading state (skeletons). Only while nothing is on
     * screen yet: once a list was shown, a refresh keeps it and updates it in place.
     */
    fun showLoading(shownItemCount: Int): Boolean = shownItemCount == 0

    /**
     * The hero slot's content. Once this session's fetch resolved, its pick decides. Until then
     * the slot as last shown stands in, so the card is there with the first list and is replaced
     * in place, not inserted later.
     */
    fun <R : Any> heroSlot(
        freshResolved: Boolean,
        freshRecommendation: R?,
        cachedRecommendation: R?,
    ): R? = if (freshResolved) freshRecommendation else cachedRecommendation

    /**
     * The frosted pre-consent teaser day rule: only before consent, every day until the first
     * "Not now", then that day and one day in three.
     */
    fun isTeaserDay(
        showRecommendations: Boolean,
        disclosureShown: Boolean,
        dismissedDay: Long,
        daySeed: Long,
    ): Boolean = showRecommendations &&
        !disclosureShown &&
        (dismissedDay == 0L || dismissedDay == daySeed || daySeed % 3 == 0L)
}
