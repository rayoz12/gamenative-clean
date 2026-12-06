# GameNative Clean Fork

Fork of [GameNative](https://github.com/utkarshdalal/GameNative) with ads, tracking, GameNative accounts, and paid features removed. Runs owned PC games from Steam, Epic, GOG, and Amazon on Android.

## Removed or disabled

**Ads and sponsorships**

- Boot-screen ads, quizzes, videos, and impression tracking
- Pre and post game ads and sponsorships
- Featured campaigns, paid placements, and call-to-action buttons
- Affiliate links, referral IDs, click IDs, and campaign attribution
- Hidden Steam wishlist automation and UTM tracking
- Membership, billing, checkout, and supporter/donor UI

Risk: sponsored placements took over the screen, reported impressions and dwell time, and could decide what the library recommended. Affiliate wrappers and click IDs let the app earn money from the user's store click. The hidden wishlist automation injected the user's Steam session token into a hidden WebView, which exposed credentials and did something in the user's store account that the user did not ask for.

Moral issue: GameNative is GPL-3.0, so sponsorships and paid support are legal. The objection is not the license, and donations or sponsorship by themselves are not the problem. The problem is selling placement and attention inside an app built on upstream open-source work and community contributions: paid campaigns and affiliate clicks become the revenue source, and paid placement can decide what "recommended" means. This fork keeps the GPL and attribution and removes paid placement, affiliate links, and sponsor inventory.

**Tracking and uploads**

- PostHog analytics
- Conversion tracking that ran with analytics off
- Device, GPU, and power properties
- FEX code map and code page uploads
- Automatic shader cache uploads
- HTML5 session telemetry
- Optimize event uploads

Risk: analytics and uploads sent game names, device model, GPU, session length, and error data off the device. Conversion tracking still fired when the analytics switch was off, so the switch did not stop network telemetry. That data could be retained or joined with other records, and none of it was needed to launch a game.

**Accounts, AI, and paid features**

- GameNative accounts, sign-in, profiles, plans, and Discord linking
- AI help, AI trials, AI support, and AI debug/report uploads
- Paid Optimize tuning
- Account-gated community themes and account-backed support

Risk: a GameNative account tied access to a remote identity and service. If the service or account was lost, gated features stopped working. AI help and support uploads sent logs, file lists, and system details to a remote service, and could apply config or file changes that were hard to review. Paid tiers put feature access behind payment and added pressure to upgrade.

**Device attestation**

- Play Integrity
- Hardware key attestation
- Signing certificate fingerprinting
- `X-Integrity-Token`, `signingCertSha256`, `nonce`, and `attestationChain`

Risk: the app sent a hardware-backed attestation chain and signing certificate to the API, linking requests to the device and Google Play. It required Play Services and official signing keys, so self-built or modified builds could be blocked by the server. Users could not inspect or opt out, and the backend could change enforcement at any time.

**Defaults changed**

- Recommendations: off by default, tab hidden when off
- Compatibility and device/GPU stat requests: no automatic prefetch
- Known-config apply: off by default
- Shader-cache startup check: off by default

Risk: opt-out defaults shared data before the user made a choice. Recommendations defaulted to on and sent play history and game identifiers to GOG; automatic compatibility and stat prefetches sent game and device data during library loads; known-config auto-apply changed container settings without review; shader-cache checks contacted a server at startup.

## Kept

- Steam, Epic, GOG, and Amazon logins
- Install, launch, updates, and cloud saves
- Controller and touch support, HUD, and control editor
- Steam DLC, Workshop, and branches
- Local diagnostics and logs
- User-requested compatibility and config lookups
- Opt-in GOG recommendations with direct links
- Local shader cache and local/DeckThemes themes

## Build

1. Fetch the submodules:
   ```sh
   git submodule update --init --recursive
   ```
2. Build with Android Studio or Gradle:
   ```sh
   ./gradlew :app:assembleModernDebug
   ./gradlew :app:assembleLegacyDebug
   ```
3. Optional: set `STEAMGRIDDB_API_KEY` in `local.properties` for custom-game artwork.

## Branches

- `master` tracks upstream.
- `rayoz12` is the fork integration branch.

See [FORK_PRINCIPLES.md](FORK_PRINCIPLES.md), [QUESTIONABLE_PRACTICES.md](QUESTIONABLE_PRACTICES.md), and [HANDOFF.md](HANDOFF.md).

## Privacy

No analytics, advertising, crash reporting, or usage tracking SDKs. Diagnostics stay on the device unless exported. Recommendations are off by default and send game identifiers to GOG only after opt-in.

See the [Privacy Policy](PrivacyPolicy/README.md).

## License

[GPL 3.0](LICENSE). See [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES) for attributions.

---

This software is for playing games you legally own. Do not use it for piracy or anything else illegal.
