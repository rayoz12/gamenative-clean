# GameNative fork plan

This fork removes the sponsor/paywall/AI-help surfaces, disables all telemetry,
and removes the GameNative account and monetization stack. The Windows Steam
client type stays at the upstream default; headed mode is not part of this fork.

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

## 2. Remove GameNative accounts, billing, and paid features

Files:
- `app/src/main/java/app/gamenative/billing/*`
- `app/src/main/java/app/gamenative/api/AccountApi.kt`
- `app/src/main/java/app/gamenative/api/PendingCheckout.kt`
- `app/src/main/java/app/gamenative/ui/component/dialog/AccountSignInDialog.kt`
- `app/src/main/java/app/gamenative/ui/screen/settings/SettingsGroupGameNativeAccount.kt`
- `app/src/main/java/app/gamenative/ui/screen/support/*`
- `app/src/main/java/app/gamenative/ui/screen/library/components/GameOptionsPanel.kt`
- `app/src/main/java/app/gamenative/optimize/*`
- `app/build.gradle.kts` (`release-gold`, RevenueCat)

Changes:
- Remove the GameNative account system: sign-up, sign-in, profile, account
  settings, account tokens, and account-backed support.
- Remove billing, checkout, pending checkouts, memberships, plans, trials,
  tips, donor lists, and all paid entry points.
- Remove Play Billing and RevenueCat; remove `release-gold`/`GOLD`.
- Remove the paywall and premium UI; Optimize stays only if it can run locally
  without an account.
- Remove account-gated community themes or make browsing anonymous.
- Keep Steam, Epic, GOG, and Amazon store logins: those are the user's own
  accounts, not GameNative accounts.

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

## 4. Headed Steam default (closed — not part of this fork)

This was PR 1 and is closed. Changing `steamType` did not change the login
mechanism: GameNative still authenticates through JavaSteam and injects the
refresh token into whichever Steam mode is selected. Headed mode also stays
heavier and upstream still recommends headless.

Do not change the Steam client default or the XR headless override. The rest of
the old PR 1 text is kept only in `fork/PR_PLAN.md` for history.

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