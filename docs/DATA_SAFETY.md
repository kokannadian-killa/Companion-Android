# Play Data safety form: answers

Status: **DRAFT**, 2026-10-29, based on `main` @ `e75ca0b` and the merged manifest (see PRIVACY.md Part A).

Sources:
- [Provide information for Google Play's Data safety section (answer/10787469)](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) ("DS help" below)
- [User Data policy (answer/10144311)](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en)
- REPORTING.md §10.3

Labels:
- **[FUTURE]** = not in the current build.
- **[UNVERIFIED]** = a reading Google hasn't confirmed publicly.

## 0. The rules these answers rely on (quoted from DS help)

- **Collect:** *"'Collect' means transmitting data from your app off a user's device."*
- **On-device:** *"User data accessed by your app that is only processed locally on the user's device and not sent off device does not need to be disclosed."*
- **Sharing:** *"'Sharing' refers to transferring user data collected from your app to a third party."* It includes *"On-device transfer to another app."*
- **Sharing exemption:** *"Transferring user data to a third party based on a specific user-initiated action, where the user reasonably expects the data to be shared…"* doesn't count as sharing.
- **Permissions:** *"You do not need to declare collection or sharing unless data is actually collected and/or shared."* This answers "Do I need to declare data if my app includes a permission but does not actually collect or share the data?"
- **Ephemeral:** *"accessing and using it while the data is only stored in memory and retained for no longer than necessary to service the specific request in real-time."*
- **Required vs. optional:** *"You should not describe collection as optional if it is required for any of your app's users."*
- **IP addresses:** IP-inferred location must be disclosed under Location: *"Approximate location that is inferred, such as via IP address … must be disclosed here."*

## 1. Two versions of the form

| | **Form A: current build** (echo chat, no download, no voice, no reports) | **Form B: v1 release** (model download, push-to-talk, emailed reports) |
|---|---|---|
| When | Only if an internal or closed test track ships `e75ca0b` as-is | Production submission |
| Collects or shares required data types? | **No** | **Yes**: one optional type, for emailed reports only (§3) |

Form A is straightforward. The app transmits nothing: no network call is reachable, and `RECORD_AUDIO` is never requested. Answer **"No"** to the first question; the encryption and deletion questions are then skipped. The rest of this file is **Form B**.

## 2. Form B: "Data collection and security"

| Console question | Answer | Reasoning |
|---|---|---|
| *"Does your app collect or share any of the required user data types?"* | **Yes** (cautious reading) | Only because emailed reports reach us (§3). If Ko takes the strict reading (REPORTING.md decision 4), the answer is **No** and the rest of the form doesn't apply. |
| *"Is all of the user data collected by your app encrypted in transit?"* | **Yes [UNVERIFIED]** | The only "collected" data comes by email. Gmail and most major providers use TLS between servers, but our app doesn't control the user's email provider. If unsure, answer **No**; that's honest and only removes a badge. **Recommend: No** unless Ko confirms the support mailbox's provider enforces TLS. Model downloads use HTTPS but carry no user data. |
| *"Do you provide a way for users to request that their data is deleted?"* | **Yes** | Users can email `{{contact_email}}` to delete a report, and reports are auto-deleted within 90 days. DS help allows the badge if you *"automatically initiate deletion or anonymization of collected data within 90 days of collection"*. |
| Account creation / login | **No account** | There's no sign-in. |

## 3. Form B: data types (each marked Yes or No)

| Category › type | Collected? | Shared? | Reasoning |
|---|---|---|---|
| **Messages › Other in-app messages** (*"instant messages or chat content"*) | **Yes**, *only via emailed reports* (cautious) | No | A sent report contains the AI reply and optionally the user's prior message. It reaches **us**, the first party. The user-initiated exemption is written for *sharing with third parties*, so we don't rely on it for collection. |
| **App activity › Other user-generated content** | **Yes**, *only via emailed reports* (cautious) | No | The user's free-text note on a report. You could fold it into "Other in-app messages" instead; pick one and keep it consistent with the privacy policy §3. **[UNVERIFIED which label reviewers expect]** |
| **Personal info › Email address** | **Yes**, *only via emailed reports* **[UNVERIFIED]** | No | The sender's address arrives with the email. Strictly, our app doesn't transmit it (the mail app does), but we do receive and keep it. Cautious answer: Yes, optional. |
| **App info and performance › Diagnostics / Other app performance data** | **Yes**, *only via emailed reports* (if the report includes app and model version) | No | REPORTING.md §3 includes app version, model id and safety outcome. If only version strings are sent, this could be argued as not user data **[UNVERIFIED]**. Cautious: Yes, optional. |
| **Audio › Voice or sound recordings** | **No** | No | Push-to-talk audio goes to the on-device recognizer. With the **system-recognizer fallback**, audio may leave the device, but it's sent by the system speech service (not our app or an SDK in our app) under that provider's terms. Our code never receives or sends raw audio. **[UNVERIFIED]**: if Ko wants zero ambiguity, set `allowSystemFallback = false` (VOICE.md Q3). |
| **Messages › Other in-app messages** (normal chatting) | **No** | No | On-device inference only. Not transmitted. |
| **Location › Approximate** (via IP at the download host) | **No** **[UNVERIFIED]** | No | Our app doesn't collect or use the IP. The download host sees it as part of any HTTPS connection, and we never infer location. See §5. |
| **Device or other IDs** | **No** | No | No IMEI, Android ID, advertising ID or install ID is read or sent. The User-Agent (Android version and model) isn't an identifier in Play's definition **[UNVERIFIED]**. |
| **App info and performance › Crash logs** | **No** | No | No crash reporter SDK. |
| **App activity › App interactions / In-app search history / Installed apps** | **No** | No | No analytics. `<queries>` only covers speech/TTS services; we don't list installed apps. |
| **Personal info › Name, User IDs, Phone, Address, etc.** | **No** | No | No account. |
| **Financial info** | **No** | No | Play Billing (if used) is Google's; licensing is not implemented yet **[FUTURE]**. |
| **Health and fitness, Contacts, Photos and videos, Files and docs, Web browsing** | **No** | No | Not accessed. |
| **Calendar › Calendar events** | **No** **[FUTURE]** | No | `:actions` calendar is a stub. When it ships it'll stay on-device (CalendarContract), so it still needs no entry unless transmitted. |

## 4. Form B: "Data usage and handling" (for each **Yes** type above)

| Question (Console wording from the DS help CSV guide) | Answer |
|---|---|
| *"Is this data collected, shared, or both?"* | **Collected** |
| *"Is this data processed ephemerally?"* | **No**. Reports are kept up to 90 days. |
| *"Is this data required for your app, or can users choose whether it's collected?"* | **"Users can choose whether this data is collected"**. Nothing is sent unless the user taps Send in their email app. |
| *"Why is this user data collected? Select all that apply."* | **App functionality** (moderation of AI output, as required by the AI-Generated Content policy). Optionally also **Fraud prevention, security, and compliance**. **Not** Analytics, Developer communications, Advertising, Personalization or Account management. |

## 5. Model download requests (how they're treated)

- The download is a user-started HTTPS GET to Hugging Face (huggingface.co, redirected to its CDN, e.g. `us.aws.cdn.hf.co`).
- The app sends no user data in it. The host sees the IP and User-Agent, which are inherent to any HTTP request.
- **Answer: not declared.** DS help defines collection as data your app transmits off the device; here the app transmits nothing beyond the request itself. Sharing means transferring user data *your app collected* to a third party, and we collect none.
- **[UNVERIFIED]**: Play has no FAQ that explicitly covers "IP address seen by a third-party file host for a static download". The closest note says IP-*inferred* location must be disclosed, which we don't do.
- If a reviewer disagrees, the fallback is to declare **Location › Approximate location: Shared, optional, App functionality, ephemeral**.
- Hosting the model ourselves wouldn't change this.

## 6. Things that would change these answers

- Adding any SDK (analytics, crash reporting, ads, Firebase, Play Integrity, etc.), a direct HTTPS report submit (REPORTING.md §1 fallback), cloud STT or TTS of our own, or accounts.
- Turning on the system-recognizer fallback vs. on-device only: no form change under our reading, but it does change privacy policy §1.
- Changing report contents (REPORTING.md §3). Keep §3 of this file in sync.

## 7. Uncertain items (summary)

1. **Emailed reports as "collected":** this is the cautious reading (REPORTING.md §10.3). The strict reading is "No data collected". Ko decides (REPORTING.md decision 4).
2. **Encryption-in-transit badge** for email: depends on the mail providers. Recommend **No** unless confirmed.
3. **Email address** and **app-version diagnostics** inside reports: declared cautiously.
4. **System STT fallback audio:** not declared, because it's sent by a system service rather than our app or its SDKs.
5. **IP and User-Agent at the download host:** not declared (§5).
6. `RECORD_AUDIO` and `INTERNET` are declared but unused in the current build. That's fine for Data safety ("permission but does not actually collect"), but Play's permissions policy expects permissions to be used. Wire push-to-talk or drop the permission before production.

## Appendix: sensitive permissions in the merged manifest (checked by `scripts/check-permissions.sh`)

`scripts/verify.sh` fails if a dangerous, special-access or disclosure permission in the final app manifest isn't named
in this file. This table is the **inventory only**: it makes no Data safety claim. Store owns the reasoning in §2–§7.
When a module adds a permission, add a row here and update the sections above. Don't add a row just to make the gate pass.

| Permission | Class | Declared by | Data safety handling |
|---|---|---|---|
| `INTERNET` | disclosure | `:voice` / `:app` (model download) | Covered in §5 and §7 item 6 |
| `RECORD_AUDIO` | dangerous | `:voice` (push-to-talk) | Covered in §3 (Audio) and §7 items 4 and 6 |
| `POST_NOTIFICATIONS` | dangerous (API 33+) | `:actions` (`set_reminder`, PR #21) | TODO(Store): reminder notifications are posted locally; confirm nothing is collected and add to §3 |
| `SCHEDULE_EXACT_ALARM` | special access (API 31+) | `:actions` (`set_reminder`, PR #21) | TODO(Store): on-device alarm scheduling only; confirm nothing is collected; Play exact-alarm policy note in STORE.md |
