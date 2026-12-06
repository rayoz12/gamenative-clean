# Fork handoff — 2026-12-06

Read this first when starting a new session.

## Authoritative docs

- `FORK_PRINCIPLES.md` — the policy: privacy, no ads, no GameNative accounts,
  no monetization, no AI help, local-first.
- `QUESTIONABLE_PRACTICES.md` — inventory of upstream behaviors, with file paths
  and fork status.
- `fork/PR_PLAN.md` — implementation breakdown.

If a plan conflicts with `FORK_PRINCIPLES.md`, the principles win.

## Branch model

- `master` tracks `utkarshdalal/GameNative:master` exactly. Do not commit fork
  changes there.
- `clean` is the fork integration branch. All feature PRs target `clean`.
- Feature branches should be created from `clean`.
- `origin` is `rayoz12/gamenative-clean`; `upstream` is
  `utkarshdalal/GameNative`.

Current refs at handoff:

```text
master                   41de9fdb  (upstream)
clean                    61b9a66c  (merged PR #2 and PR #3; handoff commit)
pr-2-remove-ads          aad08d23  (merged via PR #3)
pr-5-remove-telemetry    1be7032c  (PR #4 open, targets clean)
```

## PR status

- **PR #1** — headed Steam default — **closed**. It did not change login and
  is not part of the fork.
- **PR #2** — boot-screen ads, affiliate links, UTM wishlist attribution,
  campaign tracking — **merged** into `clean` as `22fdab39`.
- **PR #3** — remove “Keeping this on helps support GameNative” from the
  recommendations setting — **merged** into `clean` as `64692596`.
  https://github.com/rayoz12/gamenative-clean/pull/3
- **PR #5 / PR #4** — telemetry and automatic uploads — **implemented on
  `pr-5-remove-telemetry`**, built, installed, and verified on the AYN Thor.
  Open as https://github.com/rayoz12/gamenative-clean/pull/4 (targets `clean`).
  Not merged yet.

## What PR #2 changed

- Deleted `BootAd.kt` and the entire boot sponsor/recommendation-card system,
  including quizzes, videos, prefs, settings toggles, and `BootAdView`.
- Simplified `BootingSplash` back to logo/progress/tips.
- Removed CJ affiliate wrappers, referral sub-IDs, click IDs, campaign
  attribution, and the UTM `WishlistWebViewAdder` path.
- Recommendation links now use direct store URLs; campaign attribution and
  featured-campaign tracking were removed.
- Library hero ignores sponsored `featured` campaigns.
- The static/GOG discovery feed remains, but is non-affiliate and untracked.

## What PR #5 changed

### Analytics

- Removed the PostHog SDK dependency, build config fields, and CI secrets.
- Deleted PostHog setup, super-properties, all direct captures, and the
  `usageAnalyticsEnabled` preference plus Settings → Info toggle and strings.
- Deleted `ConversionTracker` and the recommendation impression/tab tracking.
- Deleted `Html5SessionTelemetry` (web `game_exited` and runtime-switch events);
  local HTML5 session IDs are no longer created.
- Removed `OptimizeEvents` and the `/api/optimize/events` batch upload.
- Kept `DeviceInfo.exportProperties` for user-initiated local diagnostics.

### Automatic uploads

- FEX: removed code-map and code-page uploads; deleted `CodeMapApi`,
  `CodePageApi`, and `FexCodePages`. FEX recording is now controlled by the
  local code-cache setting (`fexCodeCacheUseEnabled`), not by an upload toggle.
  The local on-device FEX code cache still works and is off by default.
  Removed the “Upload FEX code data” toggle and its strings.
- Shader cache: removed recording, uploads, `ShaderCacheUploadWorker`, and
  `UploadedEntries`. Shared shader **downloads and replay remain**; the
  setting is now “Download shader caches” and states that this device never
  uploads shader data.
- Added a CI grep guard in `.github/workflows/pluvia-pr-check.yml` so the
  removed symbols cannot silently return.

### FEX dead code note

`FexCodeMaps.kt` still contains pure parsing/delta helpers that were only used
by the removed upload path (and are still covered by `FexCodeMapsTest`). They
are not called by the app. Removing them and trimming its tests is a mechanical
follow-up, not a behavioral change.

## Device verification (AYN Thor, Android 13 / API 33)

- Installed the PR #5 debug APK over the existing app with `adb install -r`;
  Steam login and the installed library were preserved.
- Settings → Emulation shows **Use FEX code caches (experimental)** and no
  “Upload FEX code data” toggle.
- Settings → Performance shows **Download shader caches** with “This device
  never uploads shader data”.
- Settings → Info has no usage-analytics toggle.
- Launched **Emily is Away**: boot splash and the game config window appeared.
- Exited via the in-game quick menu.
- No PostHog, conversion, Optimize-event, code-map, code-page, or shader-upload
  log lines appeared. The stale `posthog-android-.xml` pref file kept its old
  modification time, confirming the SDK no longer runs.
- The short session triggered the existing AI-help prompt; that is Plan PR 4
  scope, not a regression.

## Verification gaps

- No emulator run is possible on this x86_64 host: the app ships only arm64
  native libraries, and the ARM64 emulator image is rejected on x86_64.
- Full `:app:testModernDebugUnitTest` has one pre-existing failure:
  `OptimizeCyberpunkSettingsTest.theDevicesFileTakesEachShapeAndSkipsWhatIsAlreadyLow`
  (expected length 1778, got 1718). It is a CRLF/LF-sensitive assertion:
  `core.autocrlf=true` checks the fixture out with CRLF while the applier writes
  the declared `UTF8UnixLF` encoding. Reproduced on upstream `master` without
  fork changes; passes on LF checkouts/CI. See section 11 of
  `QUESTIONABLE_PRACTICES.md`.
- Shader-cache download/replay was not exercised with a fresh install in this
  pass; the setting and upload removal were verified. Re-check the download
  path after PR 3 removes the support-account dependencies it shares.
- The local FEX code cache install is broken on `FEXCore 2611-gn-13`: the
  compiler writes `...-0000000000000000.new`, while the installer only matches
  `...-0000000000000000`, so the cache is treated as missing and deleted. The
  capture, merge, and compile steps all succeed (P3R: 590,943 blocks, exit 0).
  See section 11 of `QUESTIONABLE_PRACTICES.md`.

## Next work

Suggested order:

1. **Plan PR 4 — AI help**: AI debug option/offers, AI trials, support
   suggestions, debug pre-run/report flows, and the `trackAiDebug` remnants.
2. **Plan PR 3 — accounts and money**: GameNative account/sign-up, support
   account, membership/plans, Play Billing/RevenueCat, checkout,
   `PendingCheckout`, supporters/donations, post-game pitches. Split into
   3a/3b because `AccountApi` is still used by upload/support features until
   Plan PR 4/5 land.
3. Optional FEX upload-helper deletion described above.

Open decisions:

- GOG recommendation sharing: remove, or keep opt-in with the current disclosure.
- Support/AI report upload: remove with account-backed support, or keep a
  user-initiated diagnostics export only.
- Device attestation/Play Integrity: keep only if required for store/account
  safety; never for analytics.
- Sponsored `featured` model/parsing cleanup: GitHub PR #2 stops rendering them; remove
  the dead model code in a follow-up.

Resolved by PR #5:

- FEX code maps: keep the local on-device cache, remove all uploads.
- Shader caches: remove uploads, keep downloads/replay.

## Build and test commands

The repo’s `gradlew` is CRLF in this WSL checkout, so use the wrapper JAR
directly (or temporarily normalize it and restore before committing):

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

`local.properties` points at the Homebrew Android SDK and is gitignored.

## Device testing

The AYN Thor is reachable over ADB (wireless debugging; reconnect with the port
shown under Wireless debugging). The installed package is `app.gamenative`.

```sh
adb devices -l
adb install -r app/build/outputs/apk/modern/debug/app-modern-debug.apk
adb logcat -c
adb shell am force-stop app.gamenative
adb shell monkey -p app.gamenative -c android.intent.category.LAUNCHER 1
adb logcat -d | grep -iE 'posthog|conversiontracker|optimize/events|code.?map|code.?page|shader_cache_uploaded|upload/(begin|done)'
```

The Thor has two displays; `screencap` captures the built-in screen. Wake it
with `adb shell input keyevent KEYCODE_WAKEUP` if it is asleep. Use
`KEYCODE_BUTTON_A` for the gamepad A button when driving the UI.

## Syncing master with upstream

```sh
git fetch upstream master
git checkout master
git reset --hard upstream/master
git push --force-with-lease origin master
```

Keep fork changes on `clean`; master should have no unique commits.

## Cautions

- Do not run `sudo` or change system/device settings without explicit permission.
- Upstream history contains a historical PostHog project key in
  `gradle.properties`: added in `b198d5c9`, removed in `eec1e9ad`. It is a
  write-only ingestion key (`phc_`), not a server/personal key, but upstream
  should rotate it if that PostHog project is still active. The fork no longer
  uses PostHog at all. Do not paste the key into new files or issues.
- `/dev/kvm` was restored to its original `660 root:kvm` mode.
- Workflow-file changes may need the GitHub `workflow` PAT scope.
- The debug APK has a different signature from a signed release build; replacing
  a signed install will wipe app data.
- Current device ADB port is ephemeral; reconnect with the port shown under
  Wireless debugging.
