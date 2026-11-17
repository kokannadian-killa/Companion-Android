# Ko decision sheet: what blocks a Play submission

Eight questions, about five minutes. Write your answer in the last column. Each recommendation is copied from the cited line (checked 2026-11-17 against `main` @ `1512a154`). "No recommendation on file" means no doc picks one, and none is invented here. Nothing is legal advice. Everything else, including the Console steps, is in [LAUNCH-READINESS](LAUNCH-READINESS.md) and [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md).

**Order:** the decisions that most later steps wait on come first ([PLAY_SUBMISSION, Status at a glance](../PLAY_SUBMISSION.md#status-at-a-glance)).

| # | Question | Recommendation on file (cite) | Ko's answer |
|---|---|---|---|
| 1 | Store: where is it sold first? | **Google Play first**, Gumroad later if people ask ([STORE](../STORE.md):305; [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):15) | ____ |
| 2 | Who creates the Play developer account and the upload key, and which account type? | **Ko** creates both. Account type: **Personal** ([KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):32; [PLAY-CONSOLE-RUNBOOK](../PLAY-CONSOLE-RUNBOOK.md):31). Upload key: made off the repo and off the shared box, RSA 2048-bit or more ([KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):17; [RELEASE-SIGNING](../RELEASE-SIGNING.md):92). The Owner column at [PLAY_SUBMISSION](../PLAY_SUBMISSION.md):24-25 and :35 is Ko | ____ |
| 3 | App name? | **KOKompanion** (working name), pending a trademark agent's clearance; fallbacks Rascalette, then Glintkin, then Fizzimp ([KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):11) | ____ |
| 4 | Final `applicationId` (the package name)? | **No recommendation on file**. The code has the placeholder `com.kokannadian.companion` (`app/build.gradle.kts:181`; [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):12) | ____ |
| 5 | Which countries first? | Ask a lawyer first. The first wave to discuss is **Canada (English) and the US** ([COUNTRY-LAUNCH-BRIEF](../COUNTRY-LAUNCH-BRIEF.md):136; [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):16) | ____ |
| 6 | Price of the one-time unlock? | **US$9.99**, then accept or review Play's local prices ([PRICING](../PRICING.md):165; [STORE](../STORE.md):227) | ____ |
| 7 | Trial terms (C12): size, and when it starts? | **No recommendation on file**. Today it's 3 days or ~50 messages from first launch ([KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):40) | ____ |
| 8 | Age line: the privacy text says 13+ ([PRIVACY](../PRIVACY.md):390), but the app gate is 18 (`chat/.../compliance/AgeGate.kt:11`, `ComplianceCopy.kt:58`). Which one changes? | **No recommendation on file** (Ko's call, [LAUNCH-READINESS](LAUNCH-READINESS.md):21) | ____ |
