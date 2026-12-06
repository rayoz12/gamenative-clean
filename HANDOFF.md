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
clean                    64692596  (merged PR #2 and PR #3; plus this handoff commit)
pr-2-remove-ads          aad08d23  (merged via PR #3)
```

## PR status

- **PR #1** — headed Steam default — **closed**. It did not change login and
  is not part of the fork.
- **PR #2** — boot-screen ads, affiliate links, UTM wishlist attribution,
  campaign tracking — **merged** into `clean` as `22fdab39`.
- **PR #3** — remove “Keeping this on helps support GameNative” from the
  recommendations setting — **merged** into `clean` as `64692596`.
  https://github.com/rayoz12/gamenative-clean/pull/3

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

## Device verification (AYN Thor, Android 13 / API 33)

- Debug build installed. The existing signed app had a different signature, so
  it was uninstalled first, which wiped app data. Debug reinstall succeeded.
- Logged into Steam and installed **Emily is Away**.
- Launched the game:
  - boot splash showed only the normal GameNative logo/progress/tips;
  - no sponsor card, no recommendation card, no ad UI;
  - game reached its config window and main menu.
- Settings → Interface confirmed:
  - no boot-ads toggle;
  - no boot-recommendations toggle;
  - “Show game recommendations” now has no subtitle (PR #3 build).
- No `BootAdTrace`, `boot_ad`, `anrdoezrs`, UTM, or affiliate log lines were
  found in logcat.
- Screen recording was deleted after review.

Still visible and outside GitHub PR #2/#3 scope:

- Membership upsell on app launch (“Become a member… From $5/month”) — Plan PR 3
  (accounts/billing) work.
- Recommendation disclosure: “we share the games you play with GOG” — privacy
  decision still needed.
- “Show game recommendations” is still on by default.

## Verification gaps

- No emulator run is possible on this x86_64 host: the app ships only arm64
  native libraries, and the ARM64 emulator image is rejected on x86_64.
- Full `:app:testModernDebugUnitTest` has one pre-existing failure:
  `OptimizeCyberpunkSettingsTest.theDevicesFileTakesEachShapeAndSkipsWhatIsAlreadyLow`
  (expected length 1778, got 1718). Reproduced on upstream `master` without
  fork changes; not caused by GitHub PR #2/#3.
- GitHub PR #3 was compiled, built, installed, and visually checked. Full unit suite
  was not rerun for that single string deletion.

## Next work

Suggested order:

1. **Plan PR 5 — telemetry** (largest): PostHog, `ConversionTracker`,
   `OptimizeEvents` server batches, FEX code-map/page uploads, shader-cache
   uploads, HTML5 telemetry, usage-analytics settings/prefs.
2. **Plan PR 4 — AI help**: AI debug option/offers, AI trials, support suggestions,
   debug pre-run/report flows.
3. **Plan PR 3 — accounts and money**: GameNative account/sign-up, support account,
   membership/plans, Play Billing/RevenueCat, checkout, `PendingCheckout`,
   supporters/donations, post-game pitches. Split into 3a/3b because
   `AccountApi` is still used by upload/support features until Plan PR 4/5 land.

Open decisions:

- GOG recommendation sharing: remove, or keep opt-in with the current disclosure.
- Shader-cache upload/sharing: remove automatic upload; decide whether any
  explicit sharing remains.
- Support/AI report upload: remove with account-backed support, or keep a
  user-initiated diagnostics export only.
- Device attestation/Play Integrity: keep only if required for store/account
  safety; never for analytics.
- Sponsored `featured` model/parsing cleanup: GitHub PR #2 stops rendering them; remove
  the dead model code in a follow-up.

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
- `/dev/kvm` was restored to its original `660 root:kvm` mode.
- Workflow-file changes may need the GitHub `workflow` PAT scope.
- The debug APK has a different signature from a signed release build; replacing
  a signed install will wipe app data.
- Current device ADB port is ephemeral; reconnect with the port shown under
  Wireless debugging.
