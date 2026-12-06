# GameNative Clean Fork Principles

Status: living document. These principles decide what this fork keeps, changes, and removes.

## Branch model

- `master` tracks `utkarshdalal/GameNative:master` and must stay identical to upstream.
- `rayoz12` is the fork integration branch. It carries this document, the fork plan, and
  the merged fork changes.
- Feature branches and PRs target `rayoz12`, never `master`.
- Keep the fork's own commits out of `master`; upstream can then be fast-forwarded
  without conflicts.

## Purpose

This fork exists to keep GameNative useful for running games the user already owns, while removing the parts of the app that advertise, profile, monetize, or require an account.

The fork is local-first and privacy-first. It should be possible to use the app without creating a GameNative account, without seeing ads or upsells, without sending telemetry, and without being routed into a payment flow.

This is not a piracy tool. It does not bypass game ownership, store DRM, or store terms. Store accounts are still required to access games the user owns.

## Non-negotiable principles

1. **Privacy by default.**
   No telemetry, analytics, advertising IDs, device fingerprinting, or background uploads. Data leaves the device only when the user explicitly asks for a store action, a download, a cloud-save operation, or a diagnostics export.

2. **No advertising.**
   No sponsor cards, paid placements, affiliate links, referral IDs, conversion tracking, or promotional popups.

3. **No monetization.**
   The fork must not be able to take money from users. No billing, checkout, subscriptions, paid tiers, tips, donation prompts, or paid upgrades. No feature is gated behind a plan. Money must never move through an unauthorized, deceptive, or hidden charge.

4. **No GameNative account.**
   No GameNative account creation, sign-in, profile, membership, trial, paid support account, or account-backed sync. Store logins are separate and remain only where required to access the user's own library.

5. **No AI help.**
   No AI debug runs, AI offers, AI trials, AI support suggestions, or AI-backed processing of game/session data.

6. **Transparency.**
   Every remaining network call must have a clear user-facing purpose. There must be no hidden analytics, ad prefetching, remote monetization configuration, or silent data collection.

7. **User control.**
   Defaults are local, offline-friendly, and conservative. Any optional upload or sharing must be explicit, per-action, and reversible.

8. **No dark patterns.**
   No forced sign-in, artificial scarcity, countdowns, pre-checked consent, post-game pitches, or nag screens.

## What "remove" means

### Telemetry and tracking

Remove all code whose purpose is to report usage or device data off-device, including:

- PostHog and any other analytics SDK.
- `ConversionTracker` and conversion/affiliate attribution.
- Optimize event batches sent to a server.
- FEX code-map and code-page uploads.
- Automatic shader-cache uploads.
- HTML5 session telemetry.
- Usage-analytics settings, device super-properties, session IDs used for analytics, and ad/conversion click IDs.

Local diagnostics that stay on disk are allowed. Sending them anywhere must be a user-initiated export.

### Advertising and promotion

Remove all commercial promotion, including:

- Sponsor boot-screen cards.
- Sponsored or affiliate recommendation cards.
- Affiliate links, referral sub-IDs, and click tracking.
- Paid placements and "featured" commercial calls to action.
- Upsell, membership, plan, and tip surfaces.

A non-commercial discovery feature may only return if it is opt-in, has no affiliate links, no paid placement, and no tracking. Until then, remove the promotional surfaces.

### Money, accounts, and sign-ups

Remove every path that can create an account or take money:

- GameNative account creation, sign-in, profile, and account-backed support.
- Membership, plans, trials, entitlements, and paid tiers.
- Play Billing, RevenueCat, checkout, pending-checkout polling, and payment links.
- Support upgrade dialogs, plan-change prompts, tips, and post-game pitches.
- Any `GOLD`/paid build flavor or feature unlocked by a plan.
- Any server request whose purpose is to check or change a paid entitlement.

Store authentication is not a GameNative account. Steam, Epic, GOG, and Amazon logins stay only because they are the user's own storefront credentials and are required for library access, downloads, cloud saves, and ownership checks.

### AI help

Remove AI-assisted troubleshooting and its backend:

- AI debug-run option, automatic offers, trials, and pre-run dialogs.
- AI support suggestions and config appliers.
- AI report generation and any upload of game/session data for AI processing.
- AI-related settings, strings, and entry points.

Generic local diagnostics and user-initiated log export may stay.

## What stays

- Game compatibility, Wine/Proton, graphics, audio, input, and performance work.
- Store logins for Steam, Epic, GOG, and Amazon, limited to what the user's own accounts require.
- Store downloads, updates, cloud saves, and ownership checks.
- Local diagnostics, crash logs, and user-initiated export.
- Local settings and local-only features.
- App update checks, provided they carry no telemetry.

## Relationship to the cleanup plan

The detailed implementation breakdown lives on the `fork-plans` branch in `fork/PR_PLAN.md`. This document is the policy that plan must satisfy.

- **PR 2 — sponsor boot ads:** remove sponsor cards, affiliate recommendation cards, and ad tracking. The earlier "keep house recommendations" exception is withdrawn unless the result is non-commercial and untracked.
- **PR 3 — paid features:** expand beyond membership gating. Remove checkout, pending checkouts, account sign-up, support plans, billing SDKs, and all paid entry points.
- **PR 4 — AI help:** remove the AI debug/support/report flow and its settings.
- **PR 5 — telemetry:** remove PostHog, conversion tracking, Optimize event uploads, FEX code-map/code-page uploads, automatic shader-cache uploads, and HTML5 telemetry.
- **PR 1 — headed Steam default:** closed. It did not change login and is not part of the fork's principles.

Additional work not covered by the original plan:

- Remove the GameNative account system and account-backed support.
- Remove `PendingCheckout` and all checkout persistence.
- Remove Play Billing/RevenueCat and paid-entitlement code.
- Remove affiliate/referral monetization in the library and recommendation UI.
- Remove every analytics/ad/billing dependency and CI secret.
- Remove paid/ads/AI strings and settings so they cannot reappear through upstream merges.

## Decision rules

When upstream adds or changes a feature:

1. If it exists to advertise, monetize, require a GameNative account, collect telemetry, or provide AI help, remove it.
2. If it is required for store access, game compatibility, local diagnostics, or user-requested downloads, keep it with the minimum data necessary.
3. If it is ambiguous, choose the local, off-by-default, privacy-preserving option.
4. Any new network endpoint must be documented with its purpose and the data it sends.
5. A PR that changes this policy must update this document in the same PR.

## PR checklist

- [ ] No new analytics, advertising, billing, account, or AI dependency.
- [ ] No new off-device data flow without an explicit user action and documentation.
- [ ] No strings, settings, or UI that mention plans, ads, trials, or AI help.
- [ ] Removed features leave no dead settings, prefs, or background jobs behind.
- [ ] Tests or grep checks prove the removed surface is gone.
- [ ] This document is updated if a principle changes.

## Verification examples

```sh
grep -R "com.posthog\|PostHog\|ConversionTracker\|usageAnalyticsEnabled" app/src/main
grep -R "PlayBilling\|RevenueCat\|Membership\|PendingCheckout\|SupportUpgradeDialog" app/src/main
grep -R "BootAd\|bootScreenAds\|affiliate\|sponsor" app/src/main
grep -R "AiDebugRun\|SupportSuggestion\|aiTrial" app/src/main
grep -R "fexCodeMapUploadEnabled\|uploadAfterSession" app/src/main
```

These checks are illustrative, not exhaustive. Review the remaining network calls as well.
