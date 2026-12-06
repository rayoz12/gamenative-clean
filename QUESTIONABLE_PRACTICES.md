# Questionable practices in upstream GameNative

Status: inventory for the `rayoz12` fork. This is not a legal finding; it is a list of
behaviors that conflict with this fork's privacy and no-monetization principles.

`master` tracks upstream. `rayoz12` is the fork integration branch. Status below refers
to work targeting `rayoz12`.

## Short version

The main patterns to remove are:

- Boot-screen sponsor ads, ad quizzes, ad videos, and ad impression/dwell tracking.
- Affiliate-wrapped store links, CJ referral IDs, click IDs, and campaign attribution.
- Hidden WebView wishlist automation that injects the user's Steam login token and UTM
  parameters into Steam's store.
- Server-driven sponsored "featured" campaigns, paid CTAs, and impression/click tracking.
- PostHog analytics, device/GPU/power super-properties, conversion tracking, and
  analytics that still fire when the usage-analytics switch is off.
- Automatic uploads of FEX code maps/pages and shader caches, including device and
  game metadata.
- GameNative accounts, membership plans, trials, Play Billing/RevenueCat checkout,
  pending checkout polling, donor/supporter surfaces, and post-game money pitches.
- AI help, AI trials, AI support suggestions, and AI debug/report uploads.
- Account-gated community themes and account-backed support.

## 1. Advertising and sponsored placements

| Practice | Where | What happens | Status |
|---|---|---|---|
| Sponsor boot cards | `data/BootAd.kt`, `ui/components/BootingSplash.kt`, `ui/model/MainViewModel.kt` | Server-driven sponsor cards render over the boot splash. `bootScreenAdsEnabled` defaults to **true**. Campaigns have daily caps, show rates, weights, video prefetch, quizzes, and dwell/impression reporting. | PR #2 removes. |
| House recommendation card | `BootAd.kt` (`recommendationCard`, `pickBootCard`) | When no sponsor is eligible, a GOG recommendation card can render on the boot splash. | PR #2 removes. |
| Ad videos and prefetch | `BootAdRepository.prefetchVideos` | Downloads advertiser video files to the app cache and rotates campaign art. | PR #2 removes. |
| Gamified ad quizzes | `BootAdItem.questions`, `BootQuizCard` | Sponsor quiz cards with advertiser copy and CTA links. | PR #2 removes. |
| Sponsored "featured" campaigns | `data/Featured.kt`, `data/RecommendationRepository.kt`, `ui/screen/library/RecommendedTabPane.kt` | Server-driven campaigns with `campaignId`, actions, start/end windows, build flavors, and CTA types. Rendered as the first Discover items and sometimes the library hero. | PR #2 stops rendering them; PR #7 deletes the model and UI. |
| Featured CTA clicks | `ui/screen/library/FeaturedCtaButton.kt` | "Wishlist", "Get demo", "Buy", "Pre-order", etc. The code explicitly treats plain-link CTAs as **billable clicks** and records conversions even when usage analytics is off. | PR #2 removes affiliate/tracking; PR #7 deletes the CTA component. |
| Boot ad defaults | `PrefManager.bootScreenAdsEnabled` | Ads are opt-out, not opt-in. | PR #2 removes. |

No third-party AdMob/AppLovin SDK was found. The advertising is first-party, delivered by
the GameNative API.

## 2. Affiliate links and referral monetization

| Practice | Where | What happens | Status |
|---|---|---|---|
| CJ affiliate wrapper | `data/gog/GogRecommendationsRepository.kt` | Store URLs are wrapped in `https://www.anrdoezrs.net/click-101723120-15554897?url=...`. | PR #2 removes. |
| Affiliate sub-IDs | `GogRecommendationsRepository.affiliateSubId` / `withAffiliateSubId` | Encodes source, rank, and a per-click token into CJ `sid` parameters for commission attribution. | PR #2 removes. |
| Affiliate URL in models | `GogRecCard.affiliateUrl`, `RecommendedGame.affiliateUrl` | Carries the wrapped URL through the recommendation UI. | PR #2 replaces with direct `storeUrl`. |
| Affiliate click IDs | `ConversionTracker.newClickId` | Generates a random token appended to outbound links so a sale can be tied back to a click. | PR #2 removes. |
| Campaign attribution storage | `ConversionTracker.rememberCampaignClick` | Stores the last campaign click for 14 days and attaches `campaign_id`/`campaign_source` to later install and launch events. | PR #2 removes. |
| Billable click conversions | `ConversionTracker.featuredConversion` | Sends `featured_conversion` events; uses `capture()` which still posts when usage analytics is off, with a random distinct ID. | PR #2 removes. |

## 3. UTM attribution and Steam wishlist automation

| Practice | Where | What happens | Status |
|---|---|---|---|
| Hidden WebView wishlist automation | `service/WishlistWebViewAdder.kt` | Creates a 1x1 transparent WebView, spoofs a desktop browser user agent, blocks images/CSS/fonts/video, injects `steamLoginSecure` with the user's Steam access token, waits for Akamai bot-manager cookies, then runs an in-page wishlist add. | PR #2 deletes. |
| UTM wishlist add | `service/SteamWishlistService.addToWishlistAttributed` | Alternative bare-HTTP path sends the Steam login cookie and a `utm_source=gamenative&utm_medium=app&utm_campaign=<campaignId>` URL. | PR #2 deletes. |
| Steam token in cookies | `WishlistWebViewAdder` / `SteamWishlistService` | Reuses the user's Steam access token in a `steamLoginSecure` cookie and writes it for `.steampowered.com`. | PR #2 deletes. |
| UTM attribution visit | `WishlistWebViewAdder` | The whole point is to make Valve count a tracked visit so the wishlist action attributes to the campaign. | PR #2 deletes. |

This is the most sensitive item in the list: it combines hidden UI, browser
fingerprint spoofing, bot-manager bypass, credential injection, and marketing
attribution.

## 4. Analytics, profiling, and tracking

| Practice | Where | What happens | Status |
|---|---|---|---|
| PostHog initialization | `PluviaApp.kt` | Initializes PostHog with `PersonProfiles.ALWAYS` and device/GPU/power super-properties. | PR #5 removes. |
| Usage analytics default | `PrefManager.usageAnalyticsEnabled` | Defaults to **true**. | PR #5 removes. |
| Conversion tracking | `utils/ConversionTracker.kt` | Boot-ad impressions/dwell, featured clicks/conversions, campaign attribution. `capture()` still sends events with a random ID when analytics is off. | PR #2 removes ad/affiliate parts; PR #5 removes the rest. |
| Login analytics | `ui/model/UserLoginViewModel.kt` | Sends `login_success`/`login_failed` with method and failure reason. | PR #5 removes. |
| Game launch/install analytics | `ui/PluviaMain.kt`, `SteamAppScreen.kt` | Sends game launch/install events, including campaign attribution. | PR #2 removes attribution; PR #5 removes events. |
| Recommendation impressions | `RecommendedTabPane.kt`, `LibraryDetailPane.kt` | Sends featured/recommendation impression and opened events. | PR #2 removes featured tracking; PR #5 removes the rest. |
| Boot ad impressions | `ConversionTracker.BootAdView`, `MainViewModel` | Tracks card render, dwell, video, quiz, and opt-out. | PR #2 removes. |
| Shader upload analytics | `shadercache/FossilizeManager.kt` | Sends `shader_cache_uploaded` when analytics is on. | PR #5 removes. |
| HTML5 telemetry | `html5/host/Html5SessionTelemetry.kt` | Sends `game_exited` and runtime-switch events; some fields follow the analytics setting. | PR #5 removes. |
| Device/GPU/power properties | `utils/SessionReport.kt` (`DeviceInfo`) | Registers model, GPU, power, and other device properties with PostHog. | PR #5 removes. |
| Optimize server events | `optimize/OptimizeEvents.kt`, `OptimizeController.kt` | Batches game/profile/card events and a device block (`model`, `soc_model`, `gpu_name`, `device_id_hash`) to `/api/optimize/events`. | PR #5 removed the event upload; PR #3 removes Optimize. |

## 5. Automatic uploads and data sharing

| Practice | Where | What happens | Status |
|---|---|---|---|
| FEX code map upload | `utils/FexCodeMaps.kt`, `api/CodeMapApi.kt` | After a session, uploads translated code maps to `/api/code-maps`. Metadata includes store, game ID/name, FEX version, device model/manufacturer, SoC, GPU, Android version, app version, session length, and FEX options. `fexCodeMapUploadEnabled` defaults to **true**. | PR #5 removes. |
| FEX code page upload | `utils/FexCodePages.kt`, `api/CodePageApi.kt` | Uploads pages/blocks for game images and the game's program-file list. | PR #5 removes. |
| Shader cache upload | `shadercache/FossilizeManager.kt` | Uploads recorded `.foz` shader databases through signed URLs. Metadata includes app version, GPU, driver, and display server. Runs after a session. | PR #5 removes uploads; downloads and replay stay. |
| Support/AI report upload | `api/DebugReportApi.kt`, `ui/screen/support/SupportReportSubmitter.kt` | Uploads logs, logcat, performance files, and report text to `relay.gamenative.app` for support/AI help. | PR #4 removes the AI relay; PR #3 removes account support. |
| GOG recommendation seeds | `data/gog/GogSeedCollector.kt`, `GogRecommendationsRepository.kt` | Sends owned/played game IDs/titles to GOG's recommendations API, optionally with a GOG `user_id`, to build recommendations. | PR #2 removes affiliate; PR #7 makes it opt-in and off by default. Identifiers are only sent after explicit consent. |
| Recommendation hero fetch | `data/RecommendationRepository.kt` | Calls `https://api.gamenative.app/api/games/hero` and receives recommendation/featured/boot-ad campaigns. | PR #2 removes ad/featured use; PR #7 gates the fetch on the opt-in and ignores promotional fields. |
| Community themes | `theme/CommunityThemeClient.kt`, `ui/screen/settings/ThemeManagerDialog.kt` | Uses the GameNative account session for community theme listing/install/delete. | PR #3 removes community browsing/sharing UI; local and DeckThemes store themes stay. |
| Startup shader-cache check | `PluviaApp.kt`, `shadercache/FossilizeManager.kt`, `PrefManager.sharedShaderCache` | On every start, when `sharedShaderCache` is true (default **true**), checks `api.gamenative.app/v1/shadercache` for pools for every installed game, sending game ids. | PR #7 defaults it to **false**; explicit opt-in and per-install downloads stay. |

## 6. Accounts, money, and dark patterns

| Practice | Where | What happens | Status |
|---|---|---|---|
| GameNative account | `api/AccountApi.kt`, `ui/component/dialog/AccountSignInDialog.kt`, `SettingsGroupGameNativeAccount.kt` | Device/QR sign-in, account profile, Discord link, plan management. | PR #3 removes. |
| Membership plans | `billing/Membership.kt`, `PlayBilling.kt` | Paid tiers (`basic`/`pro`/`patron`), `GOLD` build flavor, Play Billing and RevenueCat. | PR #3 removes. |
| Checkout and pending checkout | `api/PendingCheckout.kt`, `SupportUpgradeDialog.kt` | Creates guest/account checkout codes, polls them after the dialog closes, and persists them across restarts. | PR #3 removes. |
| Support paywall/fair use | `ui/screen/support/SupportUpgradeDialog.kt` | Upgrade dialog for membership and support fair-use limits. | PR #3 removes. |
| Donor/supporter surfaces | `SupportersDialog.kt`, `SupportersApi.kt`, `SupportersUtils.kt`, `ProfileDialog.kt`, `SystemMenu.kt` | Ko-fi supporter list and "Become a member" entry points. | PR #3 removes. |
| Post-game pitches | `MainViewModel.onGameFeedbackResolved`, `PluviaMain` | Low ratings trigger an AI-debug offer; five-star/long sessions trigger a membership pitch. Cooldowns and "warm pitch" logic. | PR #4 removes the AI offer; PR #3 removes the pitch. |
| Account-gated themes | `ThemeManagerDialog.kt` | Community theme browsing requires a GameNative account. | PR #3 removes. |
| AI trial | `Membership.aiTrialOffered` / `aiTrialUsed`, `DebugPreRunDialog` | Free AI-help game tied to account/membership state. | PR #4 removes. |

## 7. AI help and support

| Practice | Where | What happens | Status |
|---|---|---|---|
| AI debug option/offers | `ui/enums/AppOptionMenuType.kt`, `BaseAppScreen.kt`, `MainViewModel.kt`, `GameOptionsPanel.kt` | Adds "AI debug run" to game options and offers it after short/failed sessions or low feedback. | PR #4 removes. |
| AI support suggestions | `api/SupportSuggestion.kt`, `ui/screen/support/SupportSuggestion*` | Applies AI-suggested config changes and components. | PR #4 removed the parser/card; PR #3 removed the remaining applier with Optimize. |
| AI pre-run/report dialogs | `ui/component/dialog/DebugPreRunDialog.kt`, `DebugReportDialog.kt`, `DebugReportUtils.kt` | Collects a debug run and uploads logs/report data for AI/support analysis. | PR #4 removes the AI dialogs/upload; the local report builder stays for support and HTML5 diagnostics. |
| AI analytics | Former `PluviaMain` AI tracking helpers | Sent AI offer/debug events to PostHog. | PR #5 removes the analytics; PR #4 removes the remaining AI flow. |

## 8. Credential and device-attestation concerns

| Practice | Where | What happens | Status |
|---|---|---|---|
| Steam token in WebView | `WishlistWebViewAdder.kt` | Injects the Steam access token as a `.steampowered.com` cookie in a hidden WebView. | PR #2 deletes. |
| Steam token in HTTP cookie | `SteamWishlistService.webAttributedAdd` | Sends the Steam access token in a Cookie header for wishlist attribution. | PR #2 deletes. |
| Steam refresh token in prefix | `utils/SteamTokenLogin.kt` | Writes a Steam-compatible refresh-token copy into `config.vdf`/`local.vdf` for the headed Steam client. | Keep for headed Steam, but treat as sensitive. |
| Steam host token seal | `utils/SteamHostAuth.kt` | Obfuscates the refresh token with an FNV-based stream key for the headless host, not real encryption. | Review; local-only but weak. |
| Play Integrity gate | `utils/PlayIntegrity.kt`, `PrefManager.playIntegrityAvailable` | Requests a Google Play Integrity token bound to a SHA-256 hash of the exact request body, using `CLOUD_PROJECT_NUMBER`, and sends it as `X-Integrity-Token`. Proves the request came from the Play-distributed binary on a device that passes Google's integrity checks. Tokens are prefetched at app start, cached in a `StandardIntegrityTokenProvider`, and retried/backed off. | PR #7 removes. |
| Hardware key attestation fallback | `utils/KeyAttestationHelper.kt`, `PrefManager.keyAttestationAvailable` | Fetches a nonce from `https://api.gamenative.app/api/attestation/nonce`, generates a StrongBox/TEE-backed EC key in Android Keystore with the nonce as the attestation challenge, then sends `nonce` + `attestationChain` in request bodies. Used when no Play Integrity token was available. | PR #7 removes. |
| Signing-certificate claim | `utils/SigningCertificate.kt` | Reads this APK's own signing certificate at runtime and adds `signingCertSha256` to request bodies so the server can reject repackaged builds. Self-reported and only meaningful next to a real attestation signal. | PR #7 removes. |

### What the attestation was for

It was not user authentication or store-account security. It was a server-side gate for the
GameNative-hosted API (`api.gamenative.app`): compatibility data, known/best container configs,
shared shader-cache pools, and recommendation/hero data. The backend could verify that a request
came from an official, unmodified GameNative build on a genuine Android device and refuse
unofficial, patched, emulated, or replayed clients. The removed source files carried explicit
legal threats against spoofing the token, attestation chain, or signing-certificate claim, which
shows the intent was license/tamper enforcement, not protecting the user.

What it did **not** do:

- It did not authenticate Steam/Epic/GOG/Amazon logins; those still go directly to each store.
- It did not protect local saves, credentials, or containers.
- It was not needed for offline use or normal game launching.

Privacy cost: it tied ordinary API requests to Google Play/device identity, required Play
Services, and collected a hardware-backed device attestation chain plus the app's signing
certificate. For a local-first fork that is unnecessary off-device identity infrastructure, so
PR #7 deletes it and stops sending `X-Integrity-Token`, `signingCertSha256`, `nonce`, or
`attestationChain`.

Caveat: removing the client does not remove any server-side enforcement. Checked against the
live API on 2026-12-06 with no integrity token, signing-certificate hash, nonce, or attestation
chain:

| Endpoint | Result |
|---|---|
| `POST /api/game-compat` | **200** — compatibility data still returned |
| `POST /api/best-config` | **200** — known/best configs still returned |
| `POST /api/games/hero` | **200** — recommendations still returned |
| `POST /v1/shadercache/pools` | **403** `integrity_required` — official builds only |

So removing attestation does **not** break compatibility data, known configs, or recommendations
for debug/self-signed builds today. The shared shader-cache service is the one endpoint that
actually enforces the gate; that is why PR #7 defaults `sharedShaderCache` to **false**. If a
user enables it, pool checks/downloads will fail with 403 and the app should fall back to local
shader caching, which still works. The server could tighten other endpoints later, so this table
is an observation, not a guarantee.

## 9. Other manipulative or nagging behavior

- `RecommendationDisclosure` uses a frosted pre-consent teaser, stored dismissal day, and
  scheduled re-showing. This is a consent gate, but the "teaser" presentation is
  engagement-driven.
- `RecommendationRepository`/`LibraryViewModel` show a hero recommendation on the library
  screen and a Discover tab. `showRecommendations` defaulted to **true**; PR #7 sets it to
  **false**, hides the tab, and skips the fetch while off.
- `SupportUpgradeDialog` combines support fair-use caps with paid-plan upsell.
- `BootAd` campaigns use advertiser-written quiz copy such as "Faster than 81% of players"
  and store CTAs. This is gamified advertising.
- `PendingCheckout` keeps polling checkout codes after the dialog closes and across app
  restarts. It is framed as not losing a payment, but it also keeps a payment funnel alive
  in the background.
- `ConversionTracker.capture()` still sends events when the analytics switch is **off**
  (with a random distinct ID and `$process_person_profile=false`). That makes the switch
  an opt-out of identity, not an opt-out of network telemetry.

## 10. Keep / not inherently questionable

These should not be removed just because they look similar:

- Steam, Epic, GOG, and Amazon store logins. These are the user's own storefront
  accounts, not GameNative accounts.
- Local diagnostics, crash logs, and user-initiated export.
- Local run metrics and performance data used by Optimize on-device, provided they are
  not uploaded automatically.
- Store downloads, updates, cloud saves, and ownership checks.
- Steam DRM/ownership checks. This fork is not a piracy tool and does not bypass
  ownership or store terms.

## 11. Low-quality or AI-generated implementation mistakes

These are not policy violations, but they are concrete examples of code that
looks plausible, reports success, and then fails in a way that wastes time or
destroys work. They are recorded so they get fixed instead of inherited.

| Defect | Where | What happens | Status |
|---|---|---|---|
| FEX cache install name mismatch | `utils/FexCodeCaches.kt` (`compile()` install loop) | The offline compiler writes `staging/<image>-<fileid>-0000000000000000.new`, but the installer only matches names ending `-0000000000000000`. It skips the output, then the staging cleanup deletes it. The compile itself exits 0 and logs success. | Open; local cache produces no usable caches on `FEXCore 2611-gn-13`. |
| Line-ending-sensitive test | `app/src/test/java/app/gamenative/optimize/OptimizeCyberpunkSettingsTest.kt` | `assertEquals(fixture.length - 2, after.length)` assumes the resource is checked out with LF. Under `core.autocrlf=true` the fixture has CRLF, the applier writes LF (the lever declares `UTF8UnixLF`), and the assertion fails by 60 bytes even though the edit is correct. The test measures the checkout, not the applier. | Removed with Optimize in PR #3. |

### FEX cache install details

Observed on the AYN Thor (2026-12-06) with `FEXCore 2611-gn-13` and
Persona 3 Reload:

- 4 code maps kept, 21 images merged; `p3r.exe` recorded 590,943 blocks.
- `FEXOfflineCompiler64.exe` exited 0 and reported “Successfully populated cache”.
- The produced file was `staging/p3r.exe-...-0000000000000000.new` (593 MB).
- `fex-emu/cache` stayed empty and `fex-codecache.json` gained no
  `cacheName`/`builtBlocks`.
- No uploads or telemetry were involved; this is a local-cache install bug.

Likely fix: accept the `.new` suffix and rename it to the expected name (or
strip `.new` before the move), then add a regression test around install naming
and verify against this FEX pack. Do not assume `.new` is a partial file without
checking: the compiler process has exited and reports success.

### Line-ending test details

The test resource is stored as LF but checked out as CRLF when
`core.autocrlf=true`. The applier re-encodes the file as `UTF8UnixLF`, so 60
CRLF endings become LF (`-60` bytes) and the two intended value edits account
for the remaining `-2`. The expected length `fixture.length - 2` therefore
describes a file the applier never writes in that checkout. Normalize the
fixture (or pin the resource to LF with `.gitattributes`) before comparing
lengths.

## Status summary

| Area | PR |
|---|---|
| Boot ads, affiliate links, UTM wishlist attribution, campaign tracking | PR #2 |
| GameNative accounts, billing, checkout, supporters, paid support | PR #3 (implemented) |
| AI help/trial/support suggestions | PR #4 (implemented) |
| PostHog, conversion tracking, FEX uploads, shader uploads, HTML5 telemetry | PR #5 (implemented) |
| Local FEX code-cache install name mismatch | Follow-up fix needed |
| Line-ending-sensitive Optimize test | Removed with Optimize (PR #3) |
| Play Integrity, hardware key attestation, signing-certificate claim | PR #7 (implemented) |
| Featured campaign/CTA code, startup shader check, automatic compat/stat prefetch | PR #7 (implemented) |
| GOG seed data sharing | Opt-in only (PR #7); identifiers still sent after explicit consent |
