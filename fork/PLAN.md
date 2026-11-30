# GameNative fork plan

This fork removes the "garbage" sponsor/paywall/AI-help surfaces, disables all
telemetry, and switches the default Steam client from headless to the headed
(GUI) client.

## 1. Remove sponsor (boot-screen ads)

Files:
- `app/src/main/java/app/gamenative/data/BootAd.kt` (`BootAdRepository`)
- `app/src/main/java/app/gamenative/ui/components/BootingSplash.kt`
- `app/src/main/java/app/gamenative/ui/model/MainViewModel.kt`
- `app/src/main/java/app/gamenative/PrefManager.kt` (`bootScreenAdsEnabled`, `bootScreenRecommendationsEnabled`, cache/show-count prefs)
- `app/src/main/java/app/gamenative/ui/screen/settings/SettingsGroupInterface.kt`
- `app/src/main/java/app/gamenative/data/RecommendationRepository.kt`
- `app/src/main/java/app/gamenative/utils/ConversionTracker.kt`

Changes:
- Make `BootAdRepository.pickBootCard()` / `getActiveAd()` return `null`.
- Stop storing/prefetching boot ads in `RecommendationRepository`.
- Remove boot-ad toggles from settings and the related prefs.
- Remove sponsor impression reporting calls in `MainViewModel`/`ConversionTracker`.

## 2. Remove paid features (membership / Optimize gating)

Files:
- `app/src/main/java/app/gamenative/billing/Membership.kt`
- `app/build.gradle.kts` (`release-gold`)
- `app/src/main/java/app/gamenative/ui/screen/support/SupportUpgradeDialog.kt`
- `app/src/main/java/app/gamenative/optimize/*`
- `app/src/main/java/app/gamenative/ui/screen/library/components/GameOptionsPanel.kt`

Changes:
- Make `Membership.isMember()` always `true` (or default `BuildConfig.GOLD` to `true`).
- Stop presenting `SupportUpgradeDialog`.
- Make Optimize always available (remove premium gating).
- Remove/ignore billing and checkout entry points where practical.

## 3. Remove AI help

Files:
- `app/src/main/java/app/gamenative/ui/enums/AppOptionMenuType.kt` (`AiDebugRun`)
- `app/src/main/java/app/gamenative/ui/screen/library/appscreen/BaseAppScreen.kt`
- `app/src/main/java/app/gamenative/ui/model/MainViewModel.kt` (`maybeOfferAiDebugRun`, `offerAiDebugRun`)
- `app/src/main/java/app/gamenative/ui/screen/library/components/GameOptionsPanel.kt`
- `app/src/main/java/app/gamenative/api/SupportSuggestion.kt`
- `app/src/main/java/app/gamenative/ui/screen/support/SupportSuggestion*.kt`
- `app/src/main/java/app/gamenative/billing/Membership.kt` (`aiTrialOffered`, `aiTrialUsed`)

Changes:
- Stop adding `AiDebugRun` to option menus.
- Disable `maybeOfferAiDebugRun` calls.
- Remove suggestion appliers and related UI wiring where feasible.

## 4. Enable headed Steam client (not headless)

Files:
- `app/src/main/java/com/winlator/core/DefaultVersion.java`
- `app/src/main/java/app/gamenative/utils/ContainerUtils.kt`
- `app/src/main/java/com/winlator/container/ContainerData.kt`
- `app/src/main/java/app/gamenative/utils/BestConfigService.kt`
- `app/src/main/java/app/gamenative/ui/component/dialog/ContainerConfigDialog.kt`
- `app/src/main/java/app/gamenative/ui/component/dialog/GeneralTab.kt`

Changes:
- Change default `STEAM_TYPE` from `STEAM_TYPE_HEADLESS` to `STEAM_TYPE_NORMAL`.
- Update all `setContainerDefaults` branches and XR overrides accordingly.
- Update `ContainerData` default/fallback.
- Keep headless selectable in `GeneralTab`.
- Update tests that assert headless defaults (`CommunityConfigApplicationTest`, `BestConfigServiceTest`).

## 5. Remove all telemetry

Files:
- `app/src/main/java/app/gamenative/PluviaApp.kt` (PostHog setup)
- `app/build.gradle.kts` (`POSTHOG_API_KEY`, `POSTHOG_HOST`)
- `app/src/main/java/app/gamenative/MainActivity.kt`
- `app/src/main/java/app/gamenative/utils/ConversionTracker.kt`
- `app/src/main/java/app/gamenative/utils/SessionReport.kt`
- `app/src/main/java/app/gamenative/optimize/OptimizeEvents.kt`
- `app/src/main/java/app/gamenative/powercontrol/metrics/*Telemetry*.kt`, `PerformanceMetricsCollector.kt`, `SessionPerfSampler.kt`
- `app/src/main/java/app/gamenative/html5/host/Html5SessionTelemetry.kt`
- `app/src/main/java/app/gamenative/shadercache/FossilizeManager.kt`
- `app/src/main/java/app/gamenative/PrefManager.kt` (`usageAnalyticsEnabled`, `fexCodeMapUploadEnabled`, shared shader cache upload, etc.)

Changes:
- Remove PostHog SDK initialization and all `PostHog.capture/register` calls.
- Remove `ConversionTracker` and `SessionReport` reporting paths.
- Disable upload of FEX code maps and shader-cache telemetry.
- Disable power/perf telemetry collectors or make them no-ops.
- Remove/disable HTML5 session telemetry.
- Remove analytics toggles from settings or make them always off.

## Notes
- This is a large, cross-cutting change; prefer incremental PRs per section.
- Run unit tests after each section; several tests assert current headless/analytics behavior and will need updates.