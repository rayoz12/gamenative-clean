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

> **Status: implemented on `pr-3-remove-accounts` (GitHub PR #6), pending merge.**
>
> Decisions taken during implementation:
>
> - Optimize was removed entirely. Its engine had no local rung source; every
>   new step came from `/api/optimize/next-rung`, so it could not work without
>   the account-backed server. Local diagnostics, power control, and session
>   reports remain.
> - Account-backed support was removed with the account. The game-options
>   “Get support” entry stays as the plain Discord community link.
> - Community theme browsing, uploading, sharing, reporting, and deleting were
>   removed with the account UI. Installed/custom themes and the DeckThemes
>   store remain; the community client is anonymous.
> - Shader-cache downloads keep the signed-URL downloader in
>   `api/SignedDownload.kt`.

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

> **Status: implemented on `pr-4-remove-ai-help` (GitHub PR #5), pending merge.**
>
> Decisions taken during implementation:
>
> - `SupportSuggestionApplier` stays because Optimize's applier/reverter use its
>   edit pipeline. The AI suggestion parser, suggestion card, and snapshot/apply
>   entry points were removed.
> - Account-backed support stays for PR 3, including `SupportApi` report upload
>   and the support chat's debug-run follow-up. The direct AI debug-report relay
>   (`DebugReportApi`) and its dialogs are gone.
> - `DebugReportUtils` keeps the local report builder used by support runs and
>   HTML5 debug runs. Interrupted-run recovery and the startup AI offer were
>   removed.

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

## PR 5 — Remove telemetry and automatic uploads

> **Status: implemented on `pr-5-remove-telemetry`.**
>
> This resolves the earlier contradiction in this plan: `FORK_PRINCIPLES.md`
> wins, so automatic uploads are removed. FEX keeps its local on-device code
> cache, and shader caches keep download/replay only.

### Scope

Remove network telemetry and automatic uploads while keeping locally-used
diagnostics and the local FEX code cache.

- **Remove:** PostHog and every direct capture, conversion/impression tracking,
  usage-analytics settings, Optimize event batches, HTML5 telemetry, FEX
  code-map/code-page uploads, and shader-cache recording/uploads.
- **Keep:** local run files, crash fingerprints, GPU/power metrics used by
  Optimize on-device, the local FEX code cache, and shared shader **downloads**
  plus replay.

### What changed

1. **PostHog and usage analytics**
   - Removed the `com.posthog:posthog-android` dependency, `POSTHOG_*` build
     config fields, and CI credential injection.
   - Deleted PostHog setup, super-properties, deep-link sanitization, and every
     direct capture.
   - Removed `PrefManager.usageAnalyticsEnabled`, the Settings → Info toggle,
     and the related strings/translations.
   - Deleted `ConversionTracker` and the recommendation tab/impression tracking
     that used it.
   - Deleted `Html5SessionTelemetry` and its call sites.
   - Removed `OptimizeEvents` and `OptimizeApi.postEvents()`; Optimize keeps its
     local state and server `next-rung`/`outcome` path until PR 3.
   - Kept `DeviceInfo.exportProperties()` for user-initiated export.

2. **FEX code maps**
   - Removed `CodeMapApi`, `CodePageApi`, and `FexCodePages`.
   - Removed `FexCodeMaps.uploadAfterSession()` and the exit-path upload calls.
   - `FexCodeMaps.captureEnabled()` now depends on
     `PrefManager.fexCodeCacheUseEnabled`, not an upload switch.
   - Removed the server-driven indirect-branch, extension, capture-option, and
     managed-method settings; those paths are off.
   - Removed the “Upload FEX code data” toggle and strings. The local “Use FEX
     code caches (experimental)” toggle remains, off by default.
   - Removed the sent-block merge from the local cache build.

3. **Shader caches**
   - Removed recording, upload sessions, `ShaderCacheUploadWorker`,
     `UploadedEntries`, and the `ShaderCacheApi` upload endpoints.
   - Kept `fetchPools`, `checkPools`, install-time downloads, replay, and the
     shared-cache setting.
   - The setting is now “Download shader caches” and states that this device
     never uploads shader data.

4. **Guardrail**
   - `.github/workflows/pluvia-pr-check.yml` fails if the removed analytics or
     upload symbols reappear in `app/src/main` or `app/build.gradle.kts`.

### Tests and verification

```sh
grep -RInE 'com\.posthog|PostHog|usageAnalyticsEnabled|ConversionTracker|CodeMapApi|CodePageApi|FexCodePages|ShaderCacheUploadWorker|UploadedEntries|OptimizeEvents|uploadAfterSession' app/src/main app/build.gradle.kts
./gradlew :app:testModernDebugUnitTest
./gradlew :app:assembleModernDebug :app:assembleLegacyDebug
```

Device checks on the AYN Thor:

1. Install over the existing app; Steam login and library survive.
2. Settings → Emulation has no upload toggle; the local cache toggle remains.
3. Settings → Performance says “Download shader caches” and no uploads.
4. Settings → Info has no usage-analytics toggle.
5. Launch and exit a game; logcat shows no PostHog, Optimize-event, code-map,
   code-page, or shader-upload activity.

### Follow-up

`FexCodeMaps.kt` still contains pure parsing/delta helpers that only the removed
upload path used. They are not called by the app; deleting them and trimming
`FexCodeMapsTest` is mechanical cleanup.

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

1. PR 2 (advertising and promotion) — merged
2. PR 5 (telemetry and automatic uploads) — implemented, pending merge
3. PR 4 (AI help) — implemented on `pr-4-remove-ai-help` (GitHub PR #5), pending merge
4. PR 3 (accounts, billing, and paid features) — implemented on `pr-3-remove-accounts` (GitHub PR #6), pending merge

PR 5 removed the Optimize event upload. PR 3 removed the remaining
account-backed `next-rung`/`outcome` calls and the Optimize UI entirely.