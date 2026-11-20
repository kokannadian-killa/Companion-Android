# Launch readiness: Google Play submission

Maintainer checklist (EN only). Every citation was re-checked on 2026-11-17 against `main` @ `017fa118`, which is #329 and #327 (`f417888c`) plus the QA/docs merges #358–#360. Rows added later were checked against `232b031e` (#354), which changed none of the cited files. Nothing has been submitted, published, bought or registered. **Statuses:** **Done** = in `main` and usable as is. **Missing** = work or a fact not in the repo yet. **Pending Ko** = waits on a Ko-only decision (below). **[UNVERIFIED]** = not checkable from the repo. The full decision list with sources is [KO-OPEN-DECISIONS.md](../KO-OPEN-DECISIONS.md); the step-by-step table is [PLAY_SUBMISSION, Status at a glance](../PLAY_SUBMISSION.md#status-at-a-glance) (re-checked 2026-11-17 at `232b031e`).

## Checklist

| Area | Item | Status | Evidence (verified at `017fa118`) |
|---|---|---|---|
| Listing (EN) | Short and full description, claims limited to the built app | **Done** (draft) | [LISTING §1.3](../LISTING.md#13-short-description-limit-80) (:54), [§1.4](../LISTING.md#14-full-description-limit-4000) (:64); counts 70 / 2850 at :173-174 |
| Listing (EN) | Placeholders `{{app_name}}`, `{{contact_email}}`, `{{privacy_url}}` | **Pending Ko** (C2, C4, C7) | [LISTING](../LISTING.md):10 |
| Listing (FR) | fr-CA short and full description | **Missing**: native review (OPEN-9); publishing French at all is P16 | [fr/LISTING](../fr/LISTING.md):1 `[NEEDS NATIVE REVIEW]`, "Points à vérifier" :159 |
| Listing | Screenshots, icon, feature graphic | **Pending Ko**: art rights and AI label (P1), Maya's horns (#314) | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):21, :57; [PLAY_SUBMISSION §3.3](../PLAY_SUBMISSION.md#33-ai-label-on-store-images) |
| Privacy policy | Part B text matches the billing build (#324, #326, #329) | **Done** (draft) | [PRIVACY](../PRIVACY.md) Part B from :276; billing paragraph :323 |
| Privacy policy | Google Data Transport line, marked `[UNVERIFIED, pending a capture of the App's network traffic]` | **Missing**: the billing traffic capture on a licence-tester phone; the marker stays until then | [PRIVACY](../PRIVACY.md):353; A.9 Data Transport row :265; [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):49 |
| Privacy policy | `{{developer_name}}`, `{{effective_date}}`, `{{contact_email}}`, report retention `[OPEN]` :386, age line :390 (13+) vs the in-app 18+ gate | **Pending Ko** (C5, C4, C8, C1) | [PRIVACY](../PRIVACY.md):386, :390; `chat/.../compliance/AgeGate.kt:11` (`ADULT_AGE = 18`) |
| Privacy policy | Hosted URL; in-app "Privacy policy" link | **Pending Ko** (C7). The link stays hidden until the build gets `-PprivacyPolicyUrl` | `app/build.gradle.kts:79-88`, `:188` |
| Data safety | Draft answers for the billing build | **Done** (draft) | [DATA_SAFETY §9.6](../DATA_SAFETY.md#96-form-answers-at-fda17657-summary) (:403) |
| Data safety | Financial info: capture first, then keep **No** or declare more | **Pending Ko** (capture) | [DATA_SAFETY §9.1](../DATA_SAFETY.md#91-play-billing-315-licensing-licensing-play); [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):49 |
| Data safety | Emailed reports (C9), download-host IP (C20), mailbox TLS | **Pending Ko** | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):38, :48; [DATA_SAFETY §9.6](../DATA_SAFETY.md#96-form-answers-at-fda17657-summary) "Encrypted in transit" row. §9.7 there lists PRIVACY lines that #324 has since fixed |
| Content rating | IARC questionnaire draft | **Done** (draft); result **[UNVERIFIED]** until IARC calculates it | [LISTING §2](../LISTING.md#2-iarc-content-rating-questionnaire-draft-answers) (:313); [PLAY_SUBMISSION §4](../PLAY_SUBMISSION.md#4-iarc-content-rating-summary) (:318) |
| Age | The privacy text says 13+ ([PRIVACY](../PRIVACY.md):390), but the in-app gate is 18 (`chat/.../compliance/AgeGate.kt:11` `ADULT_AGE = 18`; `ComplianceCopy.kt:58` "This app is for ages 18 and over") | **Pending Ko**: Ko's call (no recommendation here) | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):31 (C1) |
| Content rating | Rating target (C16) and target audience (C1: Play 13+ vs app gate 18) | **Pending Ko** | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):31, :44; `ComplianceCopy.kt:58` |
| AI content | AI-generated content answers; in-app **Report this reply** | **Done** (draft; no Console AI form found, **[CONSOLE?]**) | [PLAY_SUBMISSION §3.4](../PLAY_SUBMISSION.md#34-ai-generated-content-answers-re-checked-at-fda17657-2026-11-15) (:297) |
| AI content | Reviewer access past the trial (C14) | **Pending Ko** | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):42 |
| Billing | Play Billing gateway, ack, restore, refund re-check | **Done** in code (#69, #315). A licence-tester buy, restore and refund on a real phone is **Missing** (hard gate) | [PLAY_SUBMISSION §6](../PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags) (:422) |
| Billing | Build flags: `-PenforceLicensing` (debug paywall), `-PplayBilling`, `-PunlockProductId` | **Done** | `app/build.gradle.kts:52-54`, `:58-75`; billing dependency `:515-519` |
| Billing | Real product ID (replaces `TODO_KO_full_unlock`; a billing bundle refuses the placeholder) | **Pending Ko** (C11; the Console product needs the app to exist first) | `app/build.gradle.kts:63`, `:71-75`; [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):39 |
| Billing | 14-day offline grace | **Pending Ko** (proposed default, marked PENDING) | `licensing/.../OfflineGrace.kt:22`, `:26`; [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):22 |
| Signing | Release signing from `KOKOMPANION_KEYSTORE_*`, unsigned when absent; CI step | **Done** in code | `app/build.gradle.kts:132-133`, `:212-215`; `.github/workflows/android.yml:89-100`; [RELEASE-SIGNING](../RELEASE-SIGNING.md):11-26 |
| Signing | Upload key and CI signing secrets | **Missing**: no upload key exists in the repo's records, and `gh secret list` returned no repository secrets on 2026-11-17. CI signs only when the keystore secret is set and otherwise builds unsigned. Secret values never go in the repo | CI step `.github/workflows/android.yml:86-100`; [RELEASE-SIGNING](../RELEASE-SIGNING.md):11-26 (secret names), :90-101 (create the key); [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):17 |
| Signing | Final `applicationId` (still `com.kokannadian.companion // PLACEHOLDER`); `app_name` string is still `Companion` | **Pending Ko** (name clearance first) | `app/build.gradle.kts:176`, `:181`; `app/src/main/res/values/strings.xml:4` |
| Support | `report_email` is empty, so the report email has no recipient; also the listing contact | **Pending Ko** (C4) | `app/src/main/res/values/strings.xml:15`; [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):33 |
| Site | `site/` (index, privacy, safety, support) generated from the docs | **Done**. `build-site.py --check` passes. Placeholders left: app_name, contact_email, developer_name, effective_date, price, report_email | `scripts/build-site.py`; [site/README](../../site/README.md) |
| Site | Hosting | **Pending Ko** (C7) | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):36 |
| Phone-test APK | Latest pre-release `v0.0.1-2e5fd46` (2026-11-16, 07:01 UTC-6) is a **debug placeholder** build without the on-device model | **Done** for the placeholder. A model or billing release candidate isn't published (QA & Release owns tonight's RC) | [TEST_APK](../TEST_APK.md):7-10; `gh release list` (2026-11-17) |
| Phone-test APK | Publish the model test APK to testers, or sideload on Ko's phone first (T1) | **Pending Ko** | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):23 |
| Account | Play developer account (C3), developer name (C5) | **Missing** / **Pending Ko**: the repo has no record of an account | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):32, :34 |

## Needs Ko's decision

One recommendation each, copied from the cited line. "No recommendation on file" means the docs don't pick one. Detail and the rest (later items, lawyer items P9–P18, T2, T3) are in [KO-OPEN-DECISIONS.md](../KO-OPEN-DECISIONS.md). The eight that block a submission are on one page in [KO-DECISION-SHEET](KO-DECISION-SHEET.md).

| # | Decision | Recommendation on file | Source |
|---|---|---|---|
| 1 | **App name** (C2) and store title | **KOKompanion** (working name), pending a trademark agent's clearance; fall back to Rascalette, then Glintkin, then Fizzimp. Store title: no recommendation on file. STORE's older pick (Rascalette) predates KOKompanion | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):11; [STORE](../STORE.md):300 |
| 2 | **Price** (C10) | **US$9.99** one-time unlock, then accept or review Play's local prices; no recommendation on file for hand-set round prices | [PRICING](../PRICING.md):165; [STORE](../STORE.md):227, :301; [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):13 |
| 3 | **Store** | **Google Play first**, Gumroad later if people ask | [STORE](../STORE.md):305; [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):15 |
| 4 | **Countries** (P7 / OPEN-1) | Ask a lawyer first; wave 1 to discuss: **Canada (English) and the US** (not legal advice) | [COUNTRY-LAUNCH-BRIEF](../COUNTRY-LAUNCH-BRIEF.md):136; [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):16 |
| 5 | `applicationId` | No recommendation on file (not before the name is cleared) | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):12 |
| 6 | Upload key / keystore secret | Ko creates the upload key off the repo and off this box (RSA 2048+), with Play App Signing | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):17; [RELEASE-SIGNING](../RELEASE-SIGNING.md):7 |
| 7 | Product ID (C11) | Create the one-time product in Play Console, then give the repo its ID; no recommended ID on file | [PRICING](../PRICING.md):171; [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):39 |
| 8 | Offline grace | **14 days** (proposed, PENDING) | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):22 |
| 9 | Billing traffic capture / Financial info | **Capture before submitting**, then keep **No** if nothing purchase-related shows | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):49 |
| 10 | Support address (C4) | An address on Ko's own domain (C6); no address chosen | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):33 |
| 11 | Account type (C3); developer name and effective date (C5) | **Personal**; developer name matches the account; effective date = the day the policy goes live | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):32, :34 |
| 12 | Policy and site hosting (C7) | **GitHub Pages from a separate public repo** | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):36 |
| 13 | Data safety: emailed reports (C9); download-host IP (C20) | C9: **declare as collected** (optional, not shared). C20: **don't declare** | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):38, :48 |
| 14 | Content rating (C16); teens 13–17 (C1) | **Teen / PG-13**, mild suggestive themes. Teens: **yes, after a teen setup is built** and a lawyer checks it; adults only until then | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):44, :31 |
| 15 | Trial terms (C12) | No recommendation on file | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):40 |
| 16 | Reviewer access past the trial (C14) | Form answer **Yes**; how the reviewer continues: no recommendation on file | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):42 |
| 17 | Ship the overlay (C13) | **Yes, opt-in and off by default** | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):41 |
| 18 | K10 / K11 overlay behaviour | No recommendation on file | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):19-20 |
| 19 | Roster K9 / roster sheet v2 | Only Maya selectable today; roster sheet v2: no recommendation on file | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):18 |
| 20 | AI-art rights and the AI label (P1) | Confirm the rights or have the art redrawn; tick the AI label on each upload | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):57 |
| 21 | Maya's horns (#314) | No recommendation on file | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):21 |
| 22 | French listing (P16) | English listing only until the app UI is translated (docs agent's suggestion) | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):72 |
| 23 | Phone-test APK (T1) | No recommendation on file | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):23 |
| 24 | GST/HST registration (C10) | No recommendation on file | [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):14 |

## Remaining Play submission steps (for Ko)

In order. Each step points to the doc with the detail. Console labels are quoted only where the cited doc quotes them. Nothing here is done for Ko, and only Ko submits.

1. [ ] **Create or verify the Play developer account**: account type (C3), sign-up, identity and device verification ([PLAY-CONSOLE-RUNBOOK](../PLAY-CONSOLE-RUNBOOK.md) §1; [PLAY_SUBMISSION §5 A](../PLAY_SUBMISSION.md#a-developer-account)).
2. [ ] **Create the upload key off the repo and off this box** (RSA 2048-bit or more), keep an offline backup, and use **Play App Signing**, which is automatic for new apps ([RELEASE-SIGNING](../RELEASE-SIGNING.md):7, :90-101, :103).
3. [ ] **Add the CI signing secrets** in GitHub, using the names listed in [RELEASE-SIGNING](../RELEASE-SIGNING.md):11-26. Never commit the keystore, its Base64 or a password. CI picks them up at `.github/workflows/android.yml:86-100`.
4. [ ] **Set the final `applicationId` and pick the product ID**: name first (C2), then `app/build.gradle.kts:181`. The product ID (C11) replaces `TODO_KO_full_unlock` via `-PunlockProductId` (`app/build.gradle.kts:63-75`; [PLAY-CONSOLE-RUNBOOK](../PLAY-CONSOLE-RUNBOOK.md) §5.2).
5. [ ] **Create the app in Play Console and set up the payments profile** ([PLAY-CONSOLE-RUNBOOK](../PLAY-CONSOLE-RUNBOOK.md) §2, §5.1).
6. [ ] **Upload a signed billing AAB to internal testing** (`bundlePlayRelease -PplayBilling=true -PunlockProductId=<ID>`, never `-PforceUnlocked`). The runbook says a billing build must be uploaded before the product can be created ([PLAY-CONSOLE-RUNBOOK](../PLAY-CONSOLE-RUNBOOK.md) §5.3; [PLAY_SUBMISSION §6](../PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags)).
7. [ ] **Create the one-time in-app product** with the same ID and the price (C10) ([PLAY-CONSOLE-RUNBOOK](../PLAY-CONSOLE-RUNBOOK.md) §5.4; [PRICING §7](../PRICING.md#7-decisions-for-ko)).
8. [ ] **Add licence testers** ("Settings › License testing", per [PLAY-CONSOLE-RUNBOOK](../PLAY-CONSOLE-RUNBOOK.md) §6), using the same group as the closed test (C17).
9. [ ] **Real-phone purchase, restore and refund test** with a licence tester (gate G2, [PLAY_SUBMISSION §6](../PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags)), plus the **billing traffic capture** in the same session ([KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):49; [DATA_SAFETY §9.1](../DATA_SAFETY.md#91-play-billing-315-licensing-licensing-play)). How to capture isn't written down yet **[UNVERIFIED]**. The result settles the [UNVERIFIED] line in [PRIVACY](../PRIVACY.md):353. Run the licensing launch smoke test ([LICENSING-LAUNCH-SMOKE](LICENSING-LAUNCH-SMOKE.md): fresh install, corrupt trial file, disk full, store offline) on the same build first.
10. [ ] **Fill in the Console forms from the drafts:**
    - listing: [LISTING §1](../LISTING.md#1-store-listing), [PLAY-CONSOLE-RUNBOOK](../PLAY-CONSOLE-RUNBOOK.md) §3
    - Data safety: [DATA_SAFETY §9.6](../DATA_SAFETY.md#96-form-answers-at-fda17657-summary)
    - content rating: [LISTING §2](../LISTING.md#2-iarc-content-rating-questionnaire-draft-answers)
    - AI declaration and image labels: [PLAY_SUBMISSION §3.3–3.4](../PLAY_SUBMISSION.md#34-ai-generated-content-answers-re-checked-at-fda17657-2026-11-15)
    - app access: [§3.2](../PLAY_SUBMISSION.md#32-reviewer-access-instructions)
    - foreground service: [§1.3](../PLAY_SUBMISSION.md#13-console-declaration-text-console)
    - the rest: [PLAY-CONSOLE-RUNBOOK](../PLAY-CONSOLE-RUNBOOK.md) §4
11. [ ] **Closed test, if the account is personal**: the docs record a closed-test requirement for new personal accounts ([PLAY_SUBMISSION](../PLAY_SUBMISSION.md):351; [PLAY-CONSOLE-RUNBOOK](../PLAY-CONSOLE-RUNBOOK.md) §7).
12. [ ] **Submit (Ko only)**: apply for production, then the production release ([PLAY-CONSOLE-RUNBOOK](../PLAY-CONSOLE-RUNBOOK.md) §8).

## Top missing items (not decisions)

1. Upload key and CI signing secrets (none on 2026-11-17).
2. Billing traffic capture on a licence-tester phone. It clears the [UNVERIFIED] marker in [PRIVACY](../PRIVACY.md):353 and settles Financial info.
3. A licence-tester buy, restore and refund on a real phone with the billing build (hard gate, [PLAY_SUBMISSION §6](../PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags)).
4. A published release candidate with the on-device model and billing. Only a debug placeholder pre-release exists.
5. A native French review of every French string (OPEN-9).
6. The Play developer account, and the Console steps that follow it.
