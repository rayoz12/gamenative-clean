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
For example, `ConversionTracker` has about 17 call sites and `SessionReport`
also contains non-telemetry, locally-used diagnostics. The PRs below therefore
separate "disable" from "delete".

`FORK_PRINCIPLES.md` is authoritative. PR 1 is closed. Where this plan differs
from the principles document, the principles document wins.

---

## PR 1 — Default to headed Steam client

> **Status: closed.** This did not change login, and it is not part of the
> fork's principles. The rest of this section is kept for history only.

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
toggles and dead UI.

> **Superseded detail:** `FORK_PRINCIPLES.md` withdraws the earlier "keep the
> house recommendation card" exception. Remove the affiliate recommendation
> card and its tracking too. A non-commercial, untracked discovery feature may
> return later; until then, no promotional card remains.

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

## PR 3 — Remove GameNative accounts, billing, and paid features

### Scope
Remove the entire GameNative account and monetization stack. The fork must ship
no sign-up, account, plan, trial, checkout, subscription, tip, donor list, paid
support, or entitlement check. Store logins (Steam, Epic, GOG, Amazon) stay:
those are the user's own accounts and are required to access their libraries.

This supersedes the earlier "make `isMember()` return true" approach. Hiding the
paywall is not enough; the code, network calls, settings, and entry points must
go.

Optimize stays only if it can run without a GameNative account. Remove its
account-backed server path and keep the local engine/rules, or remove Optimize
if it cannot work without the server. Do not keep an account for Optimize.

### Dependency order

PR 4 and PR 5 remove some remaining consumers of `AccountApi`. Delete
`AccountApi` only after those are gone, or split this PR:

- **PR 3a:** billing, checkout, membership, paid/account UI, pitches, supporters.
- **PR 3b:** account deletion, account-backed support, community themes,
  Optimize server auth, after PR 4/PR 5 land.

If PR 3 lands first, `AccountApi` may remain temporarily as an internal detail
for features still being removed, but no account UI or paid code may remain. The
final state must contain no GameNative account or monetization code.

### Exact code changes

1. Billing, plans, and checkout
   - Delete `app/gamenative/billing/Membership.kt` and
     `app/gamenative/billing/PlayBilling.kt`.
   - Remove the RevenueCat dependency from `app/build.gradle.kts`; remove the
     `release-gold` product flavor and the `GOLD` BuildConfig field.
   - Remove `PlayBilling.init(this)` and `PendingCheckout.init(this)` from
     `PluviaApp.kt`.
   - Delete `app/gamenative/api/PendingCheckout.kt` and the
     `PrefManager.pendingCheckouts` encrypted preference.
   - Delete `SupportUpgradeDialog.kt` and remove its call sites from
     `PluviaMain.kt`, `SupportChatScreen.kt`, and `SupportScreen.kt`.
   - Remove plan/entitlement UI from `SettingsGroupGameNativeAccount.kt`,
     `SettingsGroupInfo.kt`, `OptimizeCardDialog.kt`, `OptimizeVisuals.kt`,
     `OptimizeStatus.kt`, `OptimizeDialog.kt`, `MainViewModel.kt`,
     `PluviaMain.kt`, and `GameOptionsPanel.kt`.
   - Remove `MainViewModel`'s warm membership pitch (`pendingWarmPitch`,
     `ShowMembershipPitch`) and every plans-dialog entry point in `PluviaMain`.
   - Remove `PremiumComponents.kt` if it is only used by paid surfaces.
   - Remove the Ko-fi/donor surface: `SupportersDialog.kt`,
     `SupportersApi.kt`, `SupportersUtils.kt`, and the entries in
     `ProfileDialog.kt` and `SystemMenu.kt`.

2. GameNative account and sign-up
   - Delete `app/gamenative/api/AccountApi.kt`,
     `app/gamenative/ui/component/dialog/AccountSignInDialog.kt`, and
     `app/gamenative/ui/screen/settings/SettingsGroupGameNativeAccount.kt`.
   - Remove `SettingsGroupGameNativeAccount()` from `SettingsScreen.kt`.
   - Remove `AccountSignInDialog` call sites from `PluviaMain.kt`,
     `OptimizeDialog.kt`, `SupportScreen.kt`, and `ThemeManagerDialog.kt`.
   - Remove GameNative account state and tokens from `PrefManager.kt`, including
     `gameNativeSignedIn`, pending checkouts, plan/trial/tip flags, and account
     migration code. Keep Steam's own token storage.
   - Account-backed support goes with the account: remove `SupportScreen.kt`,
     `SupportChatScreen.kt`, `SupportViewModel.kt`, `SupportApi.kt`,
     `SupportSession.kt`, reply watchers, report submitters, and the support
     repository/API layer.
   - Replace the support entry point with local help/community links only if
     useful; do not replace it with another account flow.
   - Remove account-gated community themes. Either make theme browsing anonymous
     and account-free, or remove `CommunityThemeClient` community browsing and
     keep bundled/local themes. Do not fall back to `AccountApi`.
   - Remove `AppOptionMenuType.GetSupport` and `SubmitFeedback` if they lead to
     the removed account/support screens; local links may stay.

3. Optimize
   - Keep the local engine and rules only.
   - Remove `Membership.isMember()` / `planKey()` checks and plan messages from
     `OptimizeStatus`, `OptimizeController`, and the Optimize dialogs.
   - Remove account-dependent `OptimizeApi.nextRung()` / `postOutcome()` calls.
     If the local engine cannot work without the server, remove the Optimize UI
     and engine instead of reintroducing an account.
   - `OptimizeEvents` server posts are removed in PR 5; do not leave a plan or
     account dependency behind.

4. Strings, routes, and build cleanup
   - Remove account, plan, billing, checkout, trial, tip, supporter, and
     membership strings/settings.
   - Remove account/support routes and menu items that no longer have a screen.
   - Remove dead `GOLD`, `premium`, and `membership` flags and build variants.
   - Keep store-auth strings and flows for Steam/Epic/GOG/Amazon.

5. Store accounts (must stay)
   - Steam, Epic, GOG, and Amazon login code stays.
   - Steam login is a store login, not a GameNative account. Do not remove
     `SteamService`, `UserLoginScreen`, or store credential storage.
   - Do not add a new GameNative account to replace the old one.

### Tests to add or update
- Delete `app/src/test/java/app/gamenative/optimize/EntitlementLineTest.kt`
  and any account/plan assertions.
- Remove `OptimizeServerTest` / `OptimizeServerSamplesTest` if the server path
  is removed; keep local Optimize tests.
- Delete or update any test that references `Membership`, `PlayBilling`,
  `PendingCheckout`, `SupportUpgradeDialog`, `AccountApi`, the GameNative
  account settings, or supporters.
- Add a local-only Optimize test if Optimize survives without the account.
- Add a CI/grep check that the forbidden account/billing/support symbols are
  gone; this is not a JVM unit test.

### Verification commands
```sh
grep -R "AccountApi\|gameNativeSignedIn\|AccountSignInDialog" app/src/main || echo "account clean"
grep -R "PlayBilling\|RevenueCat\|Membership\|PendingCheckout\|SupportUpgradeDialog" app/src/main || echo "billing clean"
grep -R "SupportApi\|SupportScreen\|SupportViewModel\|SupportersApi\|SupportersDialog" app/src/main || echo "support clean"
grep -R "GOLD\|release-gold" app/src/main app/build.gradle.kts || echo "gold clean"
./gradlew :app:testModernDebugUnitTest
./gradlew :app:assembleModernDebug :app:assembleLegacyDebug
```

### Manual test
1. Fresh install. Confirm there is no GameNative sign-up, sign-in, profile,
   membership, trial, checkout, or supporters entry point.
2. Open Settings. Confirm there is no GameNative account or plan section.
3. Open a game's options. Confirm Optimize works locally, or is absent if it
   could not be made account-free.
4. Confirm no paywall, tip, upgrade, or post-game pitch appears.
5. Confirm Steam/Epic/GOG/Amazon store login still works.
6. Inspect network traffic. Confirm no account, checkout, support, or
   entitlement calls are made.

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
1. Fresh install: confirm there is no GameNative sign-up or account prompt.
2. Confirm Steam/Epic/GOG/Amazon store logins still work.
3. Open game options and confirm no ads, no AI help item, and no paywall.
4. Boot repeatedly and confirm no sponsor cards or promotional network calls.
5. Confirm Optimize runs locally or is absent without an account.
6. Inspect network/logcat and confirm no account, checkout, support, or
   PostHog/telemetry events.

---

## Suggested order

1. PR 2 (advertising and promotion)
2. PR 5 (telemetry; also removes the upload consumers of `AccountApi`)
3. PR 4 (AI help)
4. PR 3 (accounts, billing, and paid features; split into 3a/3b if needed)

PR 3a (paid/account UI) can start earlier, but delete `AccountApi` only after
PR 4 and PR 5 remove its remaining consumers.