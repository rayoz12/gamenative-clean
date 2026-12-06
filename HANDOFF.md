# Fork handoff — 2026-12-06

Read this first when starting a new session.

## Authoritative docs

- `FORK_PRINCIPLES.md` — policy: privacy, no ads, no GameNative accounts, no
  monetization, no AI help, local-first.
- `QUESTIONABLE_PRACTICES.md` — inventory of upstream behavior with file paths
  and fork status. Section 11 records low-quality/AI-generated implementation
  mistakes found so far.
- `fork/PR_PLAN.md` — implementation breakdown.

If a plan conflicts with `FORK_PRINCIPLES.md`, the principles win.

## Branch model

- `master` tracks `utkarshdalal/GameNative:master` exactly. Never commit fork
  changes there.
- `clean` is the fork integration branch. All feature PRs target `clean`.
- Feature branches are created from `clean`.
- `origin` is `rayoz12/gamenative-clean`; `upstream` is
  `utkarshdalal/GameNative`.

Current refs:

```text
master                   41de9fdb  (upstream)
clean                    8c585eca  (plan PR 5 merged via GitHub PR #4)
pr-4-remove-ai-help      5cbe9c94  (plan PR 4, GitHub PR #5, pending merge)
pr-3-remove-accounts      c7b0624c  (plan PR 3, GitHub PR #6, pending merge)
pr-5-remove-telemetry    f7b4c65b  (merged, kept for history)
pr-2-remove-ads          aad08d23  (merged)
```

## PR status

- **Plan PR 1** — headed Steam default — **closed**. Not part of the fork.
- **Plan PR 2** — boot-screen ads, affiliate links, UTM wishlist attribution,
  campaign tracking — **merged** into `clean`.
- **Plan PR 3** — remove the recommendations support hint — **merged** into
  `clean` as `64692596` (GitHub PR #3).
- **Plan PR 5** — telemetry and automatic uploads — **merged** into `clean` as
  `8c585eca` (GitHub PR #4).
- **Plan PR 4** — AI help — **implemented** on `pr-4-remove-ai-help` as
  `5cbe9c94` (GitHub PR #5), pending merge into `clean`.
- **Plan PR 3** — accounts, billing, and paid features — **implemented** on
  `pr-3-remove-accounts` as `c7b0624c` (GitHub PR #6), pending merge into `clean`.
- **Next: maintenance and the remaining open decisions in
  `QUESTIONABLE_PRACTICES.md`.**

Note: GitHub PR #4 was **plan PR 5**. Do not confuse the numbers when reading
old notes.

## What plan PR 5 changed

- Removed PostHog, the usage-analytics setting, `ConversionTracker`, HTML5
  telemetry, Optimize event batches, and the related CI secrets.
- Removed FEX code-map/code-page uploads and APIs. The local on-device FEX code
  cache remains, off by default under `fexCodeCacheUseEnabled`.
- Removed shader-cache recording/uploads. Shared shader **downloads and replay**
  remain; the setting is now “Download shader caches”.
- Added a grep guard to the PR workflow. CI is disabled on this repo; do not
  change workflow triggers unless asked.
- Updated `QUESTIONABLE_PRACTICES.md` and `fork/PR_PLAN.md`.

## Plan PR 4 — remove AI help (implemented on `pr-4-remove-ai-help`)

### Goal

Remove AI debug runs, automatic offers, AI trials, AI support suggestions, and
AI report upload. Keep generic local diagnostics, local logs, and user-initiated
export. Store logins are unrelated and must stay.

PR 5 already removed the AI analytics calls; only the AI UI/flows remain.

### Main code paths

1. **Game options**
   - Remove `AppOptionMenuType.AiDebugRun`.
   - Remove `BaseAppScreen.getAiDebugRunOption` and the `onAiDebugRun` plumbing
     through `getOptionsMenu`.
   - Clean up `onAiDebugRun` parameters/call sites in:
     `PluviaMain`, `HomeScreen`, `LibraryScreen`, `LibraryAppScreen`,
     `DownloadsScreen`, `LibraryDetailPane`.
   - Remove the AI icon/ordering logic in `GameOptionsPanel`.

2. **Offers and post-game prompts**
   - Remove `MainViewModel.maybeOfferAiDebugRun`, `offerAiDebugRun`,
     `MainUiEvent.ShowAiDebugOffer`, `AI_DEBUG_OFFER_INTERVAL_MS`, the
     `onGameExited` call, and the low-rating hook.
   - Remove `PluviaMain` handling of `ShowAiDebugOffer`,
     `DialogType.AI_DEBUG_OFFER`, the `debugPreRun*` state, and the
     `DebugPreRunDialog` wiring.

3. **AI trial**
   - Remove the trial text/checks from `DebugPreRunDialog` and
     `DebugReportDialog`.
   - Remove `Membership.aiTrialOffered()` / `aiTrialUsed()` usage. Do not delete
     `Membership` itself; plan PR 3 removes billing.

4. **AI report/upload**
   - Remove `api/DebugReportApi.kt`, the debug-report dialogs/sign-in surfaces,
     and the AI report flow in `PluviaMain`.
   - Decide what remains of `utils/DebugReportUtils.kt`:
     - It is also used by `html5/diag/Html5DebugRun.kt`,
       `html5/host/WebViewScreen.kt`, and `PluviaApp` interrupted-run recovery.
     - If HTML5 debug runs are local diagnostics only, keep the local file/log
       parts and remove only upload/offer paths.
     - If they exist only to feed AI/support, remove them and their recovery.
   - Do not turn this into a support-account change; account-backed support and
     `SupportApi` report upload are plan PR 3.

5. **AI support suggestions**
   - `api/SupportSuggestion.kt` and `ui/screen/support/SupportSuggestion*` are
     mixed. `SupportSuggestionApplier` is used by `OptimizeApplier` and
     `OptimizeReverter`; **keep it**.
   - Remove only the AI parsing/application entry points that are reachable from
     AI help/support. Do not break Optimize’s local config applier.

6. **Settings and strings**
   - Remove `PrefManager.hideAiFeatures`.
   - Remove the “Hide AI features” switch from `SettingsGroupInterface` and its
     strings.
   - Remove AI strings such as `option_ai_debug_run`, `debug_offer_*`,
     `debug_trial_note`, and the debug pre-run/report copy that no longer has a
     screen.
   - Keep generic local-diagnostics strings.

### Verification for PR 4

Grep targets:

```sh
grep -RInE 'AiDebugRun|ShowAiDebugOffer|maybeOfferAiDebugRun|offerAiDebugRun|hideAiFeatures|aiTrialOffered|aiTrialUsed|DebugPreRunDialog|DebugReportApi' app/src/main
grep -RInE 'AI_DEBUG|debug_offer|debug_trial|option_ai_debug_run' app/src/main/res
```

Manual checks on the AYN Thor:

1. Open a game’s options; confirm there is no “Get AI help” / AI debug item.
2. Play briefly or force a failure; confirm no AI offer appears.
3. Confirm Settings → Interface has no “Hide AI features” toggle.
4. Confirm no AI report upload is attempted.
5. Confirm local diagnostics/export that is meant to stay still works.
6. Confirm Steam/Epic/GOG/Amazon store login still works.

## Known issues and open decisions

- **Local FEX cache install is broken on `FEXCore 2611-gn-13`.** The compiler
  writes `...-0000000000000000.new`, the installer only matches
  `...-0000000000000000`, and the staging cleanup deletes the cache. Capture,
  merge, and compile succeed. See section 11 of `QUESTIONABLE_PRACTICES.md`.
- `FexCodeMaps.kt` still has pure parsing/delta helpers used only by the removed
  upload path. They are covered by `FexCodeMapsTest`; deleting them is a
  mechanical follow-up.
- Optimize still calls the account-backed `next-rung`/`outcome` endpoints. Plan
  PR 3 removes them; do not delete `AccountApi` before that.
- GOG recommendation data sharing: remove, or keep opt-in with disclosure.
- Device attestation/Play Integrity: keep only if required for store/account
  safety, never for analytics.
- Historical PostHog project key: upstream added one in `b198d5c9` and removed
  it in `eec1e9ad`. It is a write-only `phc_` ingestion key, not a server key.
  The fork no longer uses PostHog; upstream should rotate it if the project is
  still active. Do not copy the key into new files or issues.

## Build and test commands

`gradlew` is CRLF in this WSL checkout; use the wrapper JAR directly.

```sh
export JAVA_HOME=/home/linuxbrew/.linuxbrew/opt/openjdk@17
export PATH="$JAVA_HOME/bin:$PATH"

java -Xmx64m -classpath gradle/wrapper/gradle-wrapper.jar \
  org.gradle.wrapper.GradleWrapperMain :app:compileModernDebugKotlin

java -Xmx64m -classpath gradle/wrapper/gradle-wrapper.jar \
  org.gradle.wrapper.GradleWrapperMain :app:assembleModernDebug :app:assembleLegacyDebug

java -Xmx64m -classpath gradle/wrapper/gradle-wrapper.jar \
  org.gradle.wrapper.GradleWrapperMain :app:testModernDebugUnitTest
```

Known pre-existing failure: `OptimizeCyberpunkSettingsTest` is CRLF/LF-sensitive
(`core.autocrlf=true` here, LF on CI). It is documented in section 11 of
`QUESTIONABLE_PRACTICES.md`; do not treat it as a fork regression.

## Device testing

The AYN Thor is reachable over ADB. The installed package is `app.gamenative`;
the debug build is debuggable, so `adb install -r` preserves app data.

```sh
adb devices -l
adb install -r app/build/outputs/apk/modern/debug/app-modern-debug.apk
adb logcat -c
adb shell am force-stop app.gamenative
adb shell monkey -p app.gamenative -c android.intent.category.LAUNCHER 1
adb logcat -d | grep -iE 'posthog|conversiontracker|optimize/events|code.?map|code.?page|shader_cache_uploaded|upload/(begin|done)'
```

The Thor has two displays; `screencap` captures the built-in screen. Wake it
with `adb shell input keyevent KEYCODE_WAKEUP` if asleep. Use
`KEYCODE_BUTTON_A` for the gamepad A button.

## Cautions

- Do not run `sudo` or change system/device settings without explicit permission.
- Do not change workflow triggers or CI behavior; CI is disabled by choice.
- Keep `master` identical to upstream.
- The debug APK has a different signature from a signed release build; replacing
  a signed install will wipe app data.
- The ADB port is ephemeral; reconnect with the port shown under Wireless
  debugging.
