# Fork PR plan

This document breaks the cleanup into reviewable PRs. Each PR should be
independently buildable and testable.

## PR 1 — Default to headed Steam client

### Scope
- Change the default Steam type from `STEAM_TYPE_HEADLESS` to
  `STEAM_TYPE_NORMAL` in all default-setting paths.
- Keep `headless`, `light`, and `ultralight` selectable in container config.

### Files
- `com/winlator/core/DefaultVersion.java`
- `app/gamenative/utils/ContainerUtils.kt`
- `com/winlator/container/ContainerData.kt`
- `app/gamenative/utils/BestConfigService.kt`
- `app/gamenative/ui/component/dialog/ContainerConfigDialog.kt`
- `app/gamenative/ui/component/dialog/GeneralTab.kt`

### Done when
- Newly created containers default to `steamType = "normal"`.
- Existing containers keep their saved `steamType`.
- XR-only headless override is removed or made opt-in.
- `Container.isLaunchHeadlessSteam()` still works for explicitly headless containers.

### Testing
- Unit: `ContainerUtils` default-setting tests.
- Unit: `BestConfigServiceTest` (update expected default from headless to normal).
- Unit: `CommunityConfigApplicationTest` (if default changes affect it).
- Manual: create a container and confirm Steam launches the headed client and shows the Steam UI.

## PR 2 — Remove sponsor boot-screen ads

### Scope
- Disable sponsor card selection and reporting.
- Remove boot-ad prefetch/store calls and settings toggles.

### Files
- `app/gamenative/data/BootAd.kt`
- `app/gamenative/ui/components/BootingSplash.kt`
- `app/gamenative/ui/model/MainViewModel.kt`
- `app/gamenative/data/RecommendationRepository.kt`
- `app/gamenative/ui/screen/settings/SettingsGroupInterface.kt`
- `app/gamenative/PrefManager.kt`
- `app/gamenative/utils/ConversionTracker.kt`

### Done when
- `BootAdRepository.pickBootCard()` never returns a sponsored card.
- No sponsor impression/click events are emitted.
- Boot splash no longer shows sponsor cards or sponsor-related UI.
- Boot-ad settings toggles are removed.

### Testing
- Unit: `BootAdRepository` returns `null` for sponsor eligibility.
- Manual: boot the app repeatedly and confirm no sponsor card appears.
- Manual: inspect logs/network and confirm no sponsor impression calls.

## PR 3 — Remove paid feature gating

### Scope
- Make membership always active.
- Remove paywall/checkout presentation.
- Make Optimize always available.

### Files
- `app/gamenative/billing/Membership.kt`
- `app/gamenative/ui/screen/support/SupportUpgradeDialog.kt`
- `app/gamenative/optimize/*`
- `app/gamenative/ui/screen/library/components/GameOptionsPanel.kt`
- `app/build.gradle.kts` (optional: default `GOLD=true`)

### Done when
- `Membership.isMember()` returns `true`.
- `SupportUpgradeDialog` is not shown from app flows.
- Optimize is available without membership.
- No checkout/billing entry points are reachable in normal UI.

### Testing
- Unit: `Membership` tests (if present) expect member state.
- Manual: open game options and run Optimize without a membership prompt.
- Manual: confirm no upgrade dialog appears from support/AI flows.

## PR 4 — Remove AI help

### Scope
- Remove the AI debug run option and automatic offers.
- Remove suggestion appliers where they only serve AI help.

### Files
- `app/gamenative/ui/enums/AppOptionMenuType.kt`
- `app/gamenative/ui/screen/library/appscreen/BaseAppScreen.kt`
- `app/gamenative/ui/model/MainViewModel.kt`
- `app/gamenative/ui/screen/library/components/GameOptionsPanel.kt`
- `app/gamenative/api/SupportSuggestion.kt`
- `app/gamenative/ui/screen/support/SupportSuggestion*.kt`
- `app/gamenative/billing/Membership.kt`

### Done when
- `AiDebugRun` is not present in option menus.
- `maybeOfferAiDebugRun` is not called.
- No AI help entry points remain in game options.
- Support suggestion application code is removed or unused.

### Testing
- Unit: menu construction tests (if any) no longer include `AiDebugRun`.
- Manual: open game options and confirm no "AI debug run" item.
- Manual: play a game and confirm no AI help offer appears.

## PR 5 — Remove all telemetry

### Scope
- Remove PostHog initialization and capture calls.
- Remove conversion/session reporting.
- Disable FEX code map and shader cache uploads.
- Disable power/performance telemetry collectors.
- Disable HTML5 session telemetry.

### Files
- `app/gamenative/PluviaApp.kt`
- `app/build.gradle.kts`
- `app/gamenative/MainActivity.kt`
- `app/gamenative/utils/ConversionTracker.kt`
- `app/gamenative/utils/SessionReport.kt`
- `app/gamenative/optimize/OptimizeEvents.kt`
- `app/gamenative/powercontrol/metrics/*`
- `app/gamenative/html5/host/Html5SessionTelemetry.kt`
- `app/gamenative/shadercache/FossilizeManager.kt`
- `app/gamenative/PrefManager.kt`

### Done when
- No analytics SDK is initialized.
- No telemetry events are emitted.
- Upload toggles are removed or forced off.
- App functions normally without analytics configuration.

### Testing
- Unit: code compiles without PostHog dependency where removed.
- Manual: run app and confirm no analytics network calls.
- Manual: inspect settings and confirm no analytics toggles (or they are inert).

## Cross-cutting testing

- Build: `./gradlew :app:assembleModernDebug` (or relevant flavor).
- Unit tests: `./gradlew :app:testModernDebugUnitTest`.
- Manual smoke test: install, log in, create container, install/launch a game, open settings.
- Verify no sponsor cards, no membership prompts, no AI help, no telemetry calls.

## Testing glossary

### What "create a container" means
A container is an isolated Wine/Proton runtime environment for a game. Creating one
creates a new user prefix directory under the image filesystem (for example
`home/xuser-<id>`), writes its JSON config (wine version, DXVK/VKD3D, graphics
driver, env vars, Steam type, etc.), and symlinks it as the active prefix. It is
the equivalent of making a new Wine prefix with a specific runtime configuration.

### How an implementation agent can test without a device
- Run targeted unit tests for changed utilities:
  - `./gradlew :app:testModernDebugUnitTest --tests "app.gamenative.utils.ContainerUtilsTest"` (if present)
  - `./gradlew :app:testModernDebugUnitTest --tests "app.gamenative.utils.BestConfigServiceTest"`
  - `./gradlew :app:testModernDebugUnitTest --tests "app.gamenative.utils.CommunityConfigApplicationTest"`
- Run the full unit suite for the touched flavor:
  - `./gradlew :app:testModernDebugUnitTest`
- Compile all flavors to catch resource/API breakage:
  - `./gradlew :app:assembleModernDebug :app:assembleLegacyDebug`

### Manual verification checklist
1. Fresh install -> onboarding/login.
2. Create a new container from the UI and confirm `steamType` defaults to `normal`.
3. Launch a Steam game and confirm the headed Steam client UI appears.
4. Open game options and confirm no sponsor cards, no AI help item, and Optimize runs without a paywall.
5. Boot repeatedly and confirm no sponsor cards or sponsor network calls.
6. Inspect network/logcat and confirm no PostHog/telemetry events.

## Suggested order

1. PR 1 (Steam headed default)
2. PR 2 (sponsors)
3. PR 3 (paid gating)
4. PR 4 (AI help)
5. PR 5 (telemetry)