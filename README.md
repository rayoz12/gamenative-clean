# GameNative Clean Fork

A privacy-first fork of [GameNative](https://github.com/utkarshdalal/GameNative). It runs the PC games you already own through Steam, Epic, GOG, and Amazon on Android.

No ads. No GameNative account. No telemetry. No paid upsells.

## Dark patterns removed or disabled

**Ads and monetization**

- Boot-screen sponsor cards, quizzes, videos, and impression/dwell tracking
- Server-driven "featured" campaigns, paid CTAs, and sponsored placements
- CJ affiliate wrappers, referral sub-IDs, click IDs, and campaign attribution
- Hidden WebView Steam wishlist automation with UTM tracking
- GameNative accounts, memberships, trials, and Play Billing/RevenueCat checkout
- Paid Optimize tuning
- Checkout polling, supporter/donor surfaces, and post-game money pitches
- Ko-fi, membership, and sponsor links

**Tracking and uploads**

- PostHog analytics and the usage-analytics setting
- Conversion tracking that still fired when analytics was off
- Device/GPU/power super-properties
- FEX code-map and code-page uploads
- Automatic shader-cache uploads
- HTML5 session telemetry
- Optimize event uploads

**AI, gates, and support funnels**

- AI help, AI trials, and AI support suggestions
- AI debug/report uploads
- Account-gated community themes and account-backed support
- Account sign-in, profiles, plans, and Discord linking

**Device attestation**

- Play Integrity tokens and warm-up
- Hardware key attestation (nonce + certificate chain)
- Signing-certificate fingerprinting
- `X-Integrity-Token`, `signingCertSha256`, `nonce`, and `attestationChain` request fields

**Engagement dark patterns**

- Recommendations on by default; now opt-in and hidden when off
- Automatic compatibility, device-stat, and GPU-stat prefetches
- Automatic known-config application; now off by default
- Automatic shader-cache pool checks at startup; now off by default

## Kept

- Steam, Epic, GOG, and Amazon store logins
- Game install, launch, updates, and cloud saves
- Controller and touch support, HUD, and control editor
- Steam DLC, Workshop, and branch support
- Local diagnostics, logs, and user-initiated export
- User-initiated compatibility and config lookups
- Opt-in GOG recommendations with no affiliate links
- Local shader caching and local/DeckThemes themes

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

- `master` tracks upstream exactly.
- `rayoz12` is the fork integration branch.

See [FORK_PRINCIPLES.md](FORK_PRINCIPLES.md), [QUESTIONABLE_PRACTICES.md](QUESTIONABLE_PRACTICES.md), and [HANDOFF.md](HANDOFF.md) for the policy and audit trail.

## Privacy

This build has no analytics, advertising, crash-reporting, or usage-tracking SDKs. Diagnostics stay on your device unless you export them. Recommendations are off by default and only share game identifiers with GOG after you opt in.

See the [Privacy Policy](PrivacyPolicy/README.md).

## License

[GPL 3.0](LICENSE). See [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES) for attributions.

---

This software is for playing games you legally own. Do not use it for piracy or anything else illegal.
