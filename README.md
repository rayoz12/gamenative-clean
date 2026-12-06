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

**Tracking and uploads**

- PostHog analytics
- Conversion tracking that ran with analytics off
- Device, GPU, and power properties
- FEX code map and code page uploads
- Automatic shader cache uploads
- HTML5 session telemetry
- Optimize event uploads

**Accounts, AI, and paid features**

- GameNative accounts, sign-in, profiles, plans, and Discord linking
- AI help, AI trials, AI support, and AI debug/report uploads
- Paid Optimize tuning
- Account-gated community themes and account-backed support

**Device attestation**

- Play Integrity
- Hardware key attestation
- Signing certificate fingerprinting
- `X-Integrity-Token`, `signingCertSha256`, `nonce`, and `attestationChain`

**Defaults changed**

- Recommendations: off by default, tab hidden when off
- Compatibility and device/GPU stat requests: no automatic prefetch
- Known-config apply: off by default
- Shader-cache startup check: off by default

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
