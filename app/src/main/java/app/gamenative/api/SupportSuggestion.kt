package app.gamenative.api

/** Shared container keys used by Optimize's local config applier. */
object SupportSuggestion {
    const val ENV_KEY = "envVars"

    val KV_PARENTS = setOf("dxwrapperConfig", "wincomponents", "graphicsDriverConfig")
}
