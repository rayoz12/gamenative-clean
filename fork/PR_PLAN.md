# Fork PR plan (implementation detail)

This document breaks the cleanup into reviewable PRs. Each PR is intended to be
independently buildable and testable. The guiding rule is:

> **First make the behaviour impossible, then remove the dead code.**
>
> Each PR should start by turning the relevant feature off at its choke point
> (a single function that every call site already flows through), then delete the
> UI entry points that are now unreachable. This keeps diffs reviewable and lets
> us validate each PR with unit tests before removing plumbing.

The current code is large enough that deleting a subsystem in one go is risky.
For example, `ConversionTracker` has 83 call sites and `SessionReport` also
contains non-telemetry, locally-used diagnostics. The PRs below therefore
separate "disable" from "delete".

---

## PR 1 — Default to headed Steam client

### Why this is first
It is the smallest change and unblocks manual verification of the rest of the
work: with the headed client, it is easier to see Steam state (library, invites,
downloads) while confirming other PRs.

### Scope
Change the default Steam type from `STEAM_TYPE_HEADLESS` to
`STEAM_TYPE_NORMAL` everywhere a default is chosen, while keeping headless,
light, and ultralight selectable in the container UI.

### Exact code changes

1. `com/winlator/core/DefaultVersion.java`
   - Change `STEAM_TYPE` initialiser from `STEAM_TYPE_HEADLESS` to `STEAM_TYPE_NORMAL`.

2. `app/gamenative/utils/ContainerUtils.kt`
   - In `setContainerDefaults`, replace every `DefaultVersion.STEAM_TYPE = Container.STEAM_TYPE_HEADLESS`
     with `Container.STEAM_TYPE_NORMAL`.
   - There are 6 branches (Turnip, Adreno A12, Adreno 85x, Adreno 8 Elite Gen5,
     Adreno 8 Elite, fallback). Change all of them.
   - Leave the XR override at line ~1336 alone for this PR; XR headless is a
     deliberate special case and will be revisited separately if desired.

3. `com/winlator/container/ContainerData.kt`
   - Change the default property value for `steamType` to `Container.STEAM_TYPE_NORMAL`.
   - Change the deserialisation fallback at ~line 248 to `STEAM_TYPE_NORMAL` as well.

4. `app/gamenative/utils/BestConfigService.kt`
   - Leave the XR-only `steamType` override alone for now.
   - Update the test-supporting behaviour if needed: currently a community
     config cannot set `steamType` (see
     `CommunityConfigService.communityConfigAllowedKeys`), so this file mostly
     matters for XR.

5. `app/gamenative/ui/component/dialog/ContainerConfigDialog.kt`
   - Update the preview `ContainerData` at ~line 1533 to use `STEAM_TYPE_NORMAL`
     so the UI preview matches the new default.

6. `app/gamenative/ui/component/dialog/GeneralTab.kt`
   - No change needed here; headless remains selectable.

### Tests to add or update
- Update `BestConfigServiceTest.testKnownConfigAppliesSteamClientButNotSteamType`
  if it currently relies on the previous default.
- Update `CommunityConfigApplicationTest` if the container default change
  propagates into its expected `steamType`.
- Add `ContainerUtilsDefaultsTest` asserting `DefaultVersion.STEAM_TYPE`
  is `STEAM_TYPE_NORMAL` after `setContainerDefaults` is called for a fake
  context, so this cannot silently regress.

### Verification commands
```sh
./gradlew :app:testModernDebugUnitTest --tests "app.gamenative.utils.BestConfigServiceTest"
./gradlew :app:testModernDebugUnitTest --tests "app.gamenative.utils.CommunityConfigApplicationTest"
./gradlew :app:testModernDebugUnitTest --tests "app.gamenative.utils.ContainerUtilsDefaultsTest"
./gradlew :app:assembleModernDebug :app:assembleLegacyDebug
```

### Manual test
1. Fresh install or clear data.
2. Create a new container (see glossary below) from the container config dialog.
3. Inspect `home/xuser-<id>/.container` and confirm `"steamType": "normal"`.
4. Launch a Steam game and confirm the headed Steam client UI appears.

---

## PR 2 — Remove sponsor boot-screen ads

### Scope
Disable the sponsor card system at its choke points, then remove the settings
toggles and dead UI. This PR does **not** remove the house recommendation card
(`bootScreenRecommendationsEnabled`), only the paid sponsor card path.

### Exact code changes

1. `app/gamenative/data/BootAd.kt`
   - Make `BootAdRepository.pickBootCard()` return `null` immediately.
   - Make `BootAdRepository.getActiveAd()` return `null` immediately.
   - Make `store`, `prefetchVideos`, `recordShown`, and `noteShown` no-ops.
   - This is the single choke point for sponsor behaviour.

2. `app/gamenative/data/RecommendationRepository.kt`
   - Remove the calls to `BootAdRepository.store` and `BootAdRepository.prefetchVideos`
     at ~lines 347-350.

3. `app/gamenative/ui/model/MainViewModel.kt`
   - Remove the boot-ad bookkeeping inside `setShowBootingSplash`
     (~lines 436-470): the `bootAd` reuse window, impression recording,
     `ConversionTracker.bootAdShown/bootRecShown` calls, and
     `resolveHouseTrailer` upgrade.
   - Simplify `MainState.bootAd` usage: it can stay as a nullable field that is
     now always `null`, or be removed entirely in a follow-up.

4. `app/gamenative/ui/screen/settings/SettingsGroupInterface.kt`
   - Remove the “boot screen ads” switch at ~line 478.
   - Keep the “boot screen recommendations” switch for now.

5. `app/gamenative/PrefManager.kt`
   - Remove `bootScreenAdsEnabled` and the related boot-ad cache/show-count prefs.
   - Keep `bootScreenRecommendationsEnabled` for now.

6. `app/gamenative/ui/components/BootingSplash.kt`
   - Remove the sponsor-card rendering branch (the `bootAd` parameter can remain
     for the recommendation card, or be removed in a follow-up if the
     recommendation card is also dropped).

### Tests to add
- `BootAdRepositoryTest`:
  - `pickBootCard()` returns `null` even when a cached ad exists.
  - `getActiveAd()` returns `null`.
  - `store()` / `prefetchVideos()` / `recordShown()` / `noteShown()` do not throw
    and do not write to prefs.
- `MainViewModelBootSplashTest` (if practical):
  - `setShowBootingSplash(true)` never puts a non-null `bootAd` into state.

### Verification commands
```sh
./gradlew :app:testModernDebugUnitTest --tests "app.gamenative.data.BootAdRepositoryTest"
./gradlew :app:testModernDebugUnitTest
./gradlew :app:assembleModernDebug
```

### Manual test
1. Launch the app repeatedly.
2. Confirm the booting splash never shows a sponsor card.
3. Confirm Settings → Interface no longer has a boot-ads toggle.
4. Confirm no sponsor-related network calls appear in logcat/network inspector.

---

## PR 3 — Remove paid feature gating

### Scope
Make the membership state always “active” locally, remove the paywall UI, and
make Optimize available without a plan. This does **not** remove the Optimize
engine itself; it removes the gating around it.

### Exact code changes

1. `app/gamenative/billing/Membership.kt`
   - Make `isMember()` return `true` unconditionally.
   - Make `canPitch()` return `false`.
   - Make `aiTrialOffered()` return `false` and `aiTrialUsed()` return `false`.
   - Make `planKey()` return `"pro"` so Optimize treats the local plan as unlimited.
   - `refresh()` can remain but should not be allowed to change the above.

2. `app/gamenative/ui/screen/support/SupportUpgradeDialog.kt`
   - Make `upgradeOffered()` return `false` so the dialog never presents.
   - Keep the composable for now so call sites still compile; remove in follow-up.

3. `app/gamenative/ui/screen/library/components/GameOptionsPanel.kt`
   - Remove the `isPremium` treatment for `Optimize`/`AiDebugRun`
     (AiDebugRun itself is handled in PR 4).

4. `app/gamenative/optimize/*`
   - Keep the Optimize engine.
   - Where `Membership.isMember()`/`planKey()` is used for entitlement logic,
     the unconditional values from step 1 should make the ladder treat the user
     as unlimited.
   - If the server still returns `entitlement_required`, log it but do not block
     the user; this is acceptable for a private fork.

5. `app/build.gradle.kts`
   - Optional: set `GOLD=true` in the default config so the debug build also has
     the “gold” behaviour.
   - Leave `release-gold` as-is.

### Tests to add or update
- Update any `Membership` tests to expect member state.
- Update `OptimizeStatusTest`/`EntitlementLineTest` if `planKey() == "pro"`
  changes the expected entitlement line.
- Add `MembershipAlwaysActiveTest`:
  - `isMember()` is `true`
  - `canPitch()` is `false`
  - `aiTrialOffered()` is `false`
  - `planKey()` is `"pro"`

### Verification commands
```sh
./gradlew :app:testModernDebugUnitTest --tests "app.gamenative.billing.MembershipAlwaysActiveTest"
./gradlew :app:testModernDebugUnitTest --tests "app.gamenative.optimize.*"
./gradlew :app:assembleModernDebug
```

### Manual test
1. Open a game’s options.
2. Confirm “Optimize” runs without a membership prompt.
3. Confirm no upgrade/paywall dialog appears from support or AI flows.
4. Confirm no billing/checkout entry point is reachable in normal UI.

---

## PR 4 — Remove AI help

### Scope
Remove the AI debug run option and automatic offers. This PR also removes the
“hide AI features” setting, because AI features no longer exist.

### Exact code changes

1. `app/gamenative/ui/enums/AppOptionMenuType.kt`
   - Remove `AiDebugRun`.

2. `app/gamenative/ui/screen/library/appscreen/BaseAppScreen.kt`
   - Remove `getAiDebugRunOption` and its call site at ~line 1399.
   - Remove the `onAiDebugRun` parameter from `getOptionsMenu` and its callers.

3. `app/gamenative/ui/model/MainViewModel.kt`
   - Remove `maybeOfferAiDebugRun` and `offerAiDebugRun`.
   - Remove the call in `onGameExited` (~line 849) and the low-rating hook (~line 116).
   - Remove `MainUiEvent.ShowAiDebugOffer` handling.

4. `app/gamenative/ui/screen/library/components/GameOptionsPanel.kt`
   - Remove the `AiDebugRun` icon and ordering logic.

5. `app/gamenative/ui/PluviaMain.kt`
   - Remove the `onAiDebugRun` lambda at ~line 2339.
   - Remove the `debugPreRun*` state and dialog wiring.

6. `app/gamenative/ui/screen/support/SupportSuggestion*.kt` and
   `app/gamenative/api/SupportSuggestion.kt`
   - These are the AI suggestion appliers. If they are only reachable from AI
     help, remove them. If they are also used for community configs, keep the
     non-AI path and note it here.

7. `app/gamenative/PrefManager.kt`
   - Remove `hideAiFeatures`.

8. `app/gamenative/ui/screen/settings/SettingsGroupInterface.kt`
   - Remove the “hide AI features” switch at ~line 466.

### Tests to add or update
- Update any menu-construction tests that referenced `AiDebugRun`.
- Add `BaseAppScreenMenuTest`:
  - `getOptionsMenu` never returns an option with `optionType == AiDebugRun`
    (compile-time removal makes this trivial, but keep the test for regression).
- Manual: confirm no “AI debug run” item and no automatic AI offer after a
  failed/short session.

### Verification commands
```sh
./gradlew :app:testModernDebugUnitTest
./gradlew :app:assembleModernDebug :app:assembleLegacyDebug
```

### Manual test
1. Open a game’s options; confirm no AI debug run item.
2. Play a game briefly / force a failure; confirm no AI offer appears.
3. Confirm Settings → Interface no longer has the “hide AI” toggle.

---

## PR 5 — Remove all telemetry

### Scope
Remove network telemetry (PostHog and conversion reporting) while keeping
locally-used diagnostics. This is the key distinction:

- **Remove:** anything that sends data off-device (PostHog capture/register,
  conversion tracking, usage analytics).
- **Keep:** local run files, crash fingerprints, and GPU/power metrics that are
  only written to disk for user-initiated export or local Optimize tuning.

### Exact code changes

1. `app/gamenative/PluviaApp.kt`
   - Remove PostHog setup (~lines 154-183), `DeviceInfo.registerSuperProperties`,
     `registerGpuSuperProperties`, `registerPowerSuperProperties`, and the
     recommendation `\u0024set` capture.
   - Keep `PlayIntegrity.warmUp` and `PowerManager.initialize`.

2. `app/gamenative/MainActivity.kt`
   - Remove the two `usageAnalyticsEnabled`-gated PostHog captures.

3. `app/gamenative/utils/ConversionTracker.kt`
   - Make every public function a no-op now, and delete the file once no call
     sites remain.
   - There are 83 direct telemetry call sites; the no-op first, then mechanical
     removal, is the safe order.

4. `app/gamenative/utils/SessionReport.kt`
   - Keep `SessionReport` (local run files) and `DeviceInfo.exportProperties`
     (used for user-initiated export).
   - Remove `DeviceInfo.registerSuperProperties`, `registerGpuSuperProperties`,
     `registerPowerSuperProperties`, and `registerAll` (PostHog).

5. `app/gamenative/optimize/OptimizeEvents.kt`
   - Remove the PostHog capture path. Keep local event recording used by Optimize.

6. `app/gamenative/powercontrol/metrics/*`
   - Keep these: they feed local Optimize tuning and the performance HUD, and do
     not send data off-device by themselves.
   - Remove any PostHog/`ConversionTracker` usage from them if present.

7. `app/gamenative/html5/host/Html5SessionTelemetry.kt`
   - Make it a no-op or delete it if nothing else uses it.

8. `app/gamenative/shadercache/FossilizeManager.kt`
   - Remove the two `usageAnalyticsEnabled`-gated PostHog captures.
   - Keep the local shader-cache sharing behaviour.

9. `app/gamenative/PrefManager.kt`
   - Remove `usageAnalyticsEnabled`.
   - Keep `fexCodeMapUploadEnabled` only if it is a local cache; if it uploads,
     force it off and remove the toggle.

10. `app/gamenative/ui/screen/settings/SettingsGroupInfo.kt`
    - Remove the usage-analytics switch.

11. `app/build.gradle.kts`
    - Remove the PostHog dependency (`com.posthog:posthog-android:3.8.0`).
    - Remove `POSTHOG_API_KEY`/`POSTHOG_HOST` build config fields and the CI
      credential injection in `.github/workflows/*`.

### Tests to add or update
- `TelemetryRemovedTest`:
  - No references to `com.posthog` remain in `app/src/main`.
  - `PrefManager.usageAnalyticsEnabled` no longer exists.
- Update `PowerTelemetryFormatTest` / `BottleneckTelemetryTest` only if the
  local metric format changes (it should not).

### Verification commands
```sh
grep -R "com.posthog\|PostHog\|ConversionTracker" app/src/main || echo "clean"
./gradlew :app:testModernDebugUnitTest
./gradlew :app:assembleModernDebug :app:assembleLegacyDebug
```

### Manual test
1. Run the app with a network inspector (or `adb logcat` filtered on `posthog`).
2. Confirm no analytics network calls are made.
3. Confirm Settings → Info no longer has a usage-analytics toggle.
4. Confirm local diagnostics export (share diagnostics / export run metrics)
   still works, since that is user-initiated and stays local.

---

## Testing glossary

### What “create a container” means
A container is an isolated Wine/Proton runtime environment for a game. Creating
one creates a new user prefix directory under the image filesystem (for example
`home/xuser-<id>`), writes its JSON config (Wine version, DXVK/VKD3D, graphics
driver, env vars, Steam type, etc.), and symlinks it as the active prefix. It is
the equivalent of making a new Wine prefix with a specific runtime configuration.

### How an implementation agent can test without a device
- Run targeted unit tests for changed utilities:
  - `./gradlew :app:testModernDebugUnitTest --tests "app.gamenative.utils.BestConfigServiceTest"`
  - `./gradlew :app:testModernDebugUnitTest --tests "app.gamenative.utils.CommunityConfigApplicationTest"`
- Run the full unit suite for the touched flavour:
  - `./gradlew :app:testModernDebugUnitTest`
- Compile all flavours to catch resource/API breakage:
  - `./gradlew :app:assembleModernDebug :app:assembleLegacyDebug`
- Use `grep` as a cheap “is it really gone” check, e.g. for PostHog or sponsor symbols.

### Manual verification checklist
1. Fresh install → onboarding/login.
2. Create a new container and confirm `steamType` defaults to `normal`.
3. Launch a Steam game and confirm the headed Steam client UI appears.
4. Open game options and confirm no sponsor cards, no AI help item, and Optimize
   runs without a paywall.
5. Boot repeatedly and confirm no sponsor cards or sponsor network calls.
6. Inspect network/logcat and confirm no PostHog/telemetry events.

---

## Suggested order

1. PR 1 (Steam headed default)
2. PR 2 (sponsors)
3. PR 3 (paid gating)
4. PR 4 (AI help)
5. PR 5 (telemetry)