package app.gamenative.utils

import app.gamenative.PrefManager
import com.posthog.PostHog
import timber.log.Timber

object ConversionTracker {

    /** Usage-analytics-gated capture; null values are dropped. */
    fun track(event: String, properties: Map<String, Any?> = emptyMap()) {
        if (!PrefManager.usageAnalyticsEnabled) return
        val props = properties.entries
            .filter { it.value != null }
            .associate { it.key to it.value!! }
        runCatching { PostHog.capture(event = event, properties = props) }
            .onFailure { Timber.w(it, "Failed to capture %s", event) }
    }


}
