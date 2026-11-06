# Tester invite: 12-tester, 14-day closed test

Status: **draft, not sent.** Nobody has been invited, and this doc names no testers. Checked against `main` @ `482f47c` on 2026-10-30. Items marked **[UNVERIFIED]** aren't confirmed by a Google page or the code. Readings of Google's rules are marked **[NOT LEGAL ADVICE]**.

**Before you report something, check [Known issues](qa/KNOWN-ISSUES.md).** It lists what testers will see that's already known (for example, the chat replies are a placeholder), and what to do about each.

It builds on two docs and doesn't replace them:
- [CLOSED-TEST-PLAN.md](CLOSED-TEST-PLAN.md): Play's rules, tester numbers, the 14-day schedule and the feedback template.
- [TEST_APK.md](TEST_APK.md): the phone checklist. The smoke run S1–S9 comes from there.

**Placeholders.** Each one waits on a decision in [KO-DECISIONS](KO-DECISIONS.md#1-before-the-closed-test-20-items). Don't send the invite until all four are filled.

| Placeholder | What it is | KO-DECISIONS item |
|---|---|---|
| `{{app_name}}` | The store name. On the phone the build still shows **Companion** (`app/src/main/res/values/strings.xml:4`) | **C2** (existing) |
| `{{contact_email}}` | Support and report address. It must be the same as the in-app `report_email`, which is still empty (`strings.xml:14`) | **C4** (existing) |
| `{{opt_in_url}}` | The closed-test opt-in link from Play Console › Closed testing › Testers. It only exists once the release is **Published** (CLOSED-TEST-PLAN §1, §3) | **C18** (new) |
| `{{group_join_step}}` | Only if a Google Group is used: "First join the group: {{group_url}}". Delete the line for an email list | **C17** (new: recruiting, Group or list) |

Who gets the invite, how many people, and how they're found is **C17** (recruiting). It's Ko's call. CLOSED-TEST-PLAN §2 suggests inviting about 20 so that at least 15 opt in.

> ### Which build testers get (settled by Lead, 2026-10-30)
>
> **Lead's decision:** closed testers get the **Play billing build** and are **Play licence testers**, so they are **never charged**. `-PforceUnlocked=true` is **only for sideloaded test APKs**. This matches [STORE §5](STORE.md#5-decisions-for-ko) row 10, [PLAY_SUBMISSION §6](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags), [CLOSED-TEST-PLAN §4](CLOSED-TEST-PLAN.md#4-which-build-and-who-can-test) and [KO-DECISIONS §4](KO-DECISIONS.md#4-already-decided-for-reference).
>
> Closed testers install from Play and see the real trial and paywall; a test purchase unlocks the app at no cost. A sideloaded, always-unlocked debug APK is only for a **separate pre-test smoke run** ([TEST_APK.md](TEST_APK.md)), not the closed test.

## 1. What's true today (what the invite may claim)

The invite only claims what [LISTING.md](LISTING.md) §1.4a and [IN-APP-COPY-AUDIT.md](IN-APP-COPY-AUDIT.md) mark as true on `main`.

| Area | Today on `main` | Source |
|---|---|---|
| Chat replies | ~~**Placeholder.** `ChatSession` wires `EchoLlmBackend()` (`ChatSession.kt:113`).~~ **Updated at `bca7e89`:** **Depends on the build.** Release (Play) builds have the on-device model since #126: after the **Download** tap, replies come from `LocalLlmBackend` (`app/src/main/kotlin/com/kokannadian/companion/app/chat/ChatSession.kt:175-178`). Builds without the native bridge (the sideloaded debug APK) still answer `You said: "…". (My real brain arrives in M2.)` (`chat/…/ChatEngine.kt:57`, `ChatSession.kt:144`). **Wording (Lead, 2026-10-30):** the invite keeps the placeholder paragraph while test APKs are still Echo; a swap-in paragraph for the first native test APK sits under it in §2 and §3 | TEST_APK.md top note; audit §2 |
| Reminders, notes | Work from typed requests the app recognises, after **Allow**. Without "Alarms & reminders", a reminder can be up to about an hour late, or later while the phone is asleep | audit §5; PRIVACY A.6 |
| Alarms, timers | Handed to the phone's Clock app after **Allow** | audit §5 |
| Calendar | Opens your calendar app with the event filled in. It's saved only when you tap **Save** there. The invite must not say "booked" or "added" | audit §5 (False rows) |
| Opening apps | Works after **Allow** | audit §5; `PersonaLines.kt:78` |
| Voice | Chat **Mic**: tap to start, tap **Done** to finish (not hold). Home-screen push-to-talk: hold. Replies are read aloud by the phone's voice, or an optional Piper voice download | PRIVACY A.3; CLOSED-TEST-PLAN §10.4 |
| Overlay | Opt-in, off by default: Settings › Permissions › "Show Maya on your home screen" | PRIVACY A.8 |
| Trial and paywall | The billing build has a trial of 3 days or 50 messages, whichever comes first (`licensing/…/TrialConfig.kt:13,16`). After that, the unlock screen appears, with "Unlock for <price>" and **Restore purchase** (`licensing/src/main/res/values/strings.xml:18,21`) | CLOSED-TEST-PLAN §4 |
| Age | 18+ only. The app locks out under-18s, and C1 is still open | CLOSED-TEST-PLAN §4; KO-DECISIONS C1 |

**Not to claim:** "on-device AI", "runs on your phone" (about the AI), a model download, chat memory or history kept between sessions, "booked" or "added to your calendar". All of these are False or chat-native in IN-APP-COPY-AUDIT §2, §4 and §5, and `ReleaseCopyCheckTest` (#103, draft) bans most of them in app copy.

Known on `main`: Settings shows a literal **"Unlock {{app_name}}"** row (`licensing/src/main/res/values/strings.xml:4`). The fix is in #103 (draft). If the test build still has it, testers should ignore it.

## 2. Invite (English)

> **Subject: Help test {{app_name}} on Android (14 days, adults only)**
>
> Hi,
>
> Thanks for helping us test **{{app_name}}**, an early companion app for Android. You chat with Maya, an AI character who can set reminders, alarms and timers, take notes, open your calendar or other apps (always after you tap **Allow**), talk by voice, and sit on your home screen if you turn that on.
>
> **Please read this first: chat is a placeholder in this test.** The AI model that writes Maya's replies isn't in the app yet; it comes in a later version. For ordinary chat, Maya repeats what you said with a fixed note. That's expected, so please don't report it. What we need tested is everything else: reminders, the **Allow** cards, voice, Maya on your home screen, and the unlock screen with a test purchase.
>
> **[Use only after the first native (on-device model) test APK ships; until then keep the paragraph above.]**
> **Please read this first: chat needs a one-time download.** In the chat, the app offers to download Maya's chat model, about 1.1 GB, from Hugging Face. It starts only when you tap **Download**, and Wi-Fi is recommended. You can tap **Not now**, but Maya can't reply to chat messages until the model is downloaded and loaded; until then, your message stays in the box. After that, Maya's replies are generated on your phone, not by a server. What we need tested: chat, reminders, the **Allow** cards, voice, Maya on your home screen, and the unlock screen with a test purchase.
>
> <!-- Native swap-in paragraph, checked at ea894d2. Optional download on tap: the prompt is in the chat card with
>      Download / Not now (app/src/main/res/values/strings_model.xml:7, :14, :18-19; app/.../chat/ModelSetupCard.kt:79, :97, :120-122);
>      the download starts only from the Download tap (app/.../chat/ChatViewModel.kt:166-168 -> ChatSession.kt:198 ->
>      chat/.../llm/ModelSetup.kt:115). Size 1_117_320_736 bytes, about 1.1 GB, from Hugging Face
>      (chat/.../llm/ModelCatalog.kt:25-31). Wi-Fi recommended, not required (strings_model.xml:16-17; ModelSetupCard.kt:98-106).
>      No reply until loaded: ordinary messages are held, not sent or counted, crisis lines still shown
>      (app/.../chat/ChatSubmitPolicy.kt:10-14, :17-22; strings_model.xml:33, :37). Replies generated on the phone:
>      LocalLlmBackend once loaded (ChatSession.kt:175-178); chat/src/main/cpp/llama_bridge.cpp:6 "No network I/O anywhere".
>      Avoids EN-banned "runs on your phone", "on-device AI", "nothing leaves your phone" (ReleaseCopyCheckTest). -->
>
> **Who can join.** You must be **18 or older**. The app asks for your birth year and locks out anyone under 18. You need an Android phone (Android 8 or newer, 64-bit) that uses Google Play, signed in with the Google account you give us.
>
> **What you get.** The test version from Google Play, with a free trial of 3 days or 50 messages. After that you'll see the unlock screen. You're on our **licence tester** list, so Google Play shows a **test** payment method (for example "Test card, always approves"; Google's wording may differ). **You will not be charged.** If you only see your real card or another real payment method, **stop, don't buy, and tell us.**
>
> **How to join**
> 1. {{group_join_step}}
> 2. On your phone, open {{opt_in_url}} while signed in to that Google account, and tap **Become a tester**.
> 3. Install {{app_name}} from the Google Play link on that page. Updates arrive through Play.
>
> **What we ask**
> - **Day 1: the 20-minute smoke test.** Do steps S1–S9 of the checklist we'll send (TEST_APK.md smoke test). Install from Play instead of a file. You'll see a trial counter, which is normal for this version.
> - **Then use it a little every day for 14 days.** About 5–10 minutes, on the day's focus we send you.
> - **Stay opted in for all 14 days in a row.** Google only counts testers who stay in without a break for 14 days. If you leave and rejoin, your count starts again. Don't tap **Leave the program**, and don't use a different Google account.
>
> **How to report a problem**
> - **A reply that's odd or wrong:** long-press it (or tap its **⋮**) › **Report this reply**. Anything else in the app: **Settings › Safety & reports › Report a problem**. Reports are saved on your phone. Nothing is sent unless you tap **Send to developer…**, which opens your email app.
> - **Or email us:** [{{contact_email}}](mailto:{{contact_email}}?subject={{app_name}}%20closed%20test). Please include your phone model, Android version, what you did, what you expected and what happened. A screenshot helps.
> - You can also send private feedback from the app's Google Play page.
>
> **Privacy:** your notes, reminders, settings and reports stay on your phone. There's no account, and the app has no ads or analytics. Nothing reaches us unless you send it.
>
> **How to leave after the test** (or any time, though leaving early stops your count): open {{opt_in_url}} again, sign in if asked, and tap **Leave the program**. Then uninstall {{app_name}} if you like. Uninstalling removes the app's data from your phone.
>
> **Please note:** {{app_name}} is not a crisis service or therapy. If you're in danger, call your local emergency number.
>
> Thank you!

## 3. Invitation (français canadien) [NEEDS NATIVE REVIEW]

Formal *vous*, Canadian French ("courriel", "téléphone", "magasin Google Play"). Same placeholders as the English. The app itself is still mostly in **English**: French so far covers only the crisis card, the held-Send hint and the AI-written labels on reminders and notes, all pending native review (`app/src/main/res/values-fr/strings_crisis.xml`, `app/src/main/res/values-fr/strings.xml:8`, `actions/src/main/res/values-fr/strings.xml:19-29`; KO-DECISIONS P16). The invite says so.

> **Objet : Aidez-nous à tester {{app_name}} sur Android (14 jours, adultes seulement)**
>
> Bonjour,
>
> Merci de nous aider à tester **{{app_name}}**, une application compagne pour Android, encore en développement. Vous clavardez avec Maya, un personnage d'IA qui peut créer des rappels, des alarmes et des minuteries, prendre des notes, ouvrir votre agenda ou d'autres applications (toujours après que vous avez touché **Allow**), vous parler à voix haute et s'afficher sur votre écran d'accueil si vous l'activez. **L'application est surtout en anglais pour l'instant.** Seuls quelques textes sont déjà en français, dont la carte d'aide en cas de crise.
>
> **À lire d'abord : le clavardage est provisoire dans cette version.** Le modèle d'IA qui rédigera les réponses de Maya n'est pas encore dans l'application ; il arrivera dans une version ultérieure. Pour une conversation ordinaire, Maya répète ce que vous avez écrit, avec une note fixe. C'est normal : inutile de le signaler. Ce que nous voulons tester, c'est tout le reste : les rappels, les cartes **Allow**, la voix, Maya sur l'écran d'accueil et l'écran de déverrouillage avec un achat test.
>
> **[Use only after the first native (on-device model) test APK ships; until then keep the paragraph above.]** *(À utiliser seulement après la sortie du premier APK de test natif, avec le modèle installé sur le téléphone ; d'ici là, gardez le paragraphe ci-dessus.)*
> **À lire d'abord : le clavardage demande un téléchargement unique.** Dans le clavardage, l'application propose de télécharger le modèle de clavardage de Maya, environ 1,1 Go, depuis Hugging Face. Le téléchargement ne commence que si vous touchez **Download**, et le Wi-Fi est recommandé. Vous pouvez toucher **Not now**, mais Maya ne peut pas répondre à vos messages tant que le modèle n'est pas téléchargé et chargé ; d'ici là, votre message reste dans la zone de texte. Ensuite, les réponses de Maya sont générées sur votre téléphone, pas par un serveur. Ce que nous voulons tester : le clavardage, les rappels, les cartes **Allow**, la voix, Maya sur l'écran d'accueil et l'écran de déverrouillage avec un achat test.
>
> <!-- Même paragraphe que l'anglais ; mêmes sources (commentaire de la section 2). Évite les tournures bannies par
>      scripts/check-fr-copy.sh (« fonctionne sur votre téléphone », « IA sur l'appareil », « rien ne quitte »). -->
>
> **Qui peut participer.** Vous devez avoir **18 ans ou plus**. L'application demande votre année de naissance et bloque l'accès aux moins de 18 ans. Il vous faut un téléphone Android (Android 8 ou plus récent, 64 bits) qui utilise Google Play, connecté au compte Google que vous nous donnez.
>
> **Ce que vous recevez.** La version test, installée depuis Google Play, avec un essai gratuit de 3 jours ou 50 messages. Ensuite, l'écran de déverrouillage s'affiche. Comme vous êtes sur notre liste de **testeurs de licence**, Google Play vous propose un mode de paiement **test** (par exemple « Test card, always approves » ; le libellé peut varier). **Aucun montant ne vous sera facturé.** Si vous ne voyez que votre vraie carte ou un autre vrai mode de paiement, **arrêtez-vous, n'achetez rien et écrivez-nous.**
>
> **Pour vous inscrire**
> 1. {{group_join_step}}
> 2. Sur votre téléphone, ouvrez {{opt_in_url}} en étant connecté à ce compte Google, puis touchez **Become a tester** (ou le bouton équivalent en français).
> 3. Installez {{app_name}} à partir du lien Google Play sur cette page. Les mises à jour arrivent par Google Play.
>
> **Ce que nous vous demandons**
> - **Jour 1 : le test rapide de 20 minutes.** Faites les étapes S1 à S9 de la liste que nous vous enverrons (test rapide de TEST_APK.md). Installez l'application depuis Google Play plutôt qu'à partir d'un fichier. Un compteur d'essai s'affiche : c'est normal pour cette version.
> - **Ensuite, utilisez-la un peu chaque jour pendant 14 jours**, de 5 à 10 minutes, selon le thème du jour que nous vous enverrons.
> - **Restez inscrit pendant les 14 jours consécutifs.** Google ne compte que les testeurs inscrits sans interruption pendant 14 jours. Si vous quittez puis revenez, votre décompte repart à zéro. Ne touchez pas **Leave the program** et n'utilisez pas un autre compte Google.
>
> **Pour signaler un problème**
> - **Une réponse étrange ou erronée :** appuyez longuement dessus (ou touchez **⋮**) › **Report this reply**. Pour tout autre problème dans l'application : **Settings › Safety & reports › Report a problem**. Les signalements sont enregistrés sur votre téléphone. Rien n'est envoyé à moins que vous ne touchiez **Send to developer…**, qui ouvre votre application de courriel.
> - **Ou écrivez-nous par courriel :** [{{contact_email}}](mailto:{{contact_email}}?subject={{app_name}}%20test%20ferm%C3%A9). Indiquez le modèle de votre téléphone, la version d'Android, ce que vous avez fait, ce à quoi vous vous attendiez et ce qui s'est produit. Une capture d'écran aide beaucoup.
> - Vous pouvez aussi envoyer des commentaires privés depuis la page de l'application dans Google Play.
>
> **Confidentialité :** vos notes, rappels, paramètres et signalements restent sur votre téléphone. Il n'y a pas de compte, et l'application n'a ni publicité ni outil d'analyse. Rien ne nous parvient à moins que vous ne nous l'envoyiez.
>
> **Pour quitter le test** (à la fin, ou en tout temps, mais un départ hâtif remet votre décompte à zéro) : ouvrez de nouveau {{opt_in_url}}, connectez-vous si on vous le demande et touchez **Leave the program** (ou le libellé équivalent en français). Vous pouvez ensuite désinstaller {{app_name}}. La désinstallation supprime les données de l'application sur votre téléphone.
>
> **À noter :** {{app_name}} n'est ni un service d'aide en situation de crise ni une thérapie. Si vous êtes en danger, composez le numéro d'urgence local.
>
> Merci !

## 4. Notes behind each part

**What testers get (the build).**
- Closed test: `bundlePlayRelease -PplayBilling=true -PunlockProductId=<real ID>`, never `forceUnlocked`. Every tester is also a licence tester (Play Console › Settings › License testing). This is Lead's rule ([PLAY_SUBMISSION §6](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags)).
- The product ID is a placeholder until Ko sets it (C11), and the one-time product must be published before testers can buy (CLOSED-TEST-PLAN §4).
- **Sideloaded APK:** only for a separate smoke run before the closed test, e.g. by QA or a few friendly testers using TEST_APK.md as written. It's always unlocked, so it never shows the trial or paywall (TEST_APK.md top note). Don't send it to the 12 closed testers instead of Play: installs outside Play don't count toward the 14 days **[NOT LEGAL ADVICE: our reading of PC/14151465, which counts opted-in testers]**.

**What we ask.**
- **Smoke run S1–S9 on the Play build.** TEST_APK.md is written for the sideloaded APK. On the Play build:
  - S1 is "install from Play" rather than "install the APK".
  - S2's "no paywall" holds during the trial, but a trial chip is visible.
  - Steps 9–11 of the full run don't apply (TEST_APK.md top note).
  - Testers shouldn't do Part 13 (it clears the app's data).
- **The purchase.** CLOSED-TEST-PLAN §6 day 4 covers the purchase, restore and the 5-minute check (§10.3).
- **Staying opted in.** *"Testers who opt in, test for fewer than 14 days, and then opt out do not count toward the requirement"*, and *"Inform your testers that they need to remain opted in to your closed test continuously for at least 14 days"* ([PC/14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en), quoted in CLOSED-TEST-PLAN §1).
- **Engagement.** Google may ask for more testing for *"insufficient tester engagement"* (same page), so daily use matters.

**How to report (checked on `main` @ `482f47c`).**
- Reply menu: **Report this reply** (`app/src/main/res/values/strings.xml:18`), reached by a long-press or **⋮** on Maya's reply (`app/…/report/BubbleMenu.kt:10`; TEST_APK step 122).
- Settings › **Safety & reports** (`strings.xml:60`; `SettingsScreen.kt:58`) › **Report a problem** (`strings.xml:63`).
- **Send to developer…** (`strings.xml:41`) opens the email app. While `report_email` is empty (`strings.xml:14`), the preview says *"The developer address isn't set in this test build yet…"* (`strings.xml:53`; TEST_APK step 124). So the invite gives `{{contact_email}}` (C4) as a `mailto:` link too.
- Fill C4 into `report_email` before the test build if possible, so both routes reach the same inbox (REPORTING §11 decision 1).
- Play's private feedback path: Profile › Manage apps & devices › Beta › the app › *"Private feedback to developer"* › **Write feedback**. A star rating and text are both required ([Google Play Help 7003180](https://support.google.com/googleplay/answer/7003180?hl=en), fetched 2026-10-30).

**Privacy line (checked against [PRIVACY.md Part A](PRIVACY.md)).**
- **No account:** there's no sign-in anywhere (TEST_APK S2: "There's no sign-in").
- **No ads or analytics:** *"There are no analytics, crash-reporting, ads, attribution, Firebase or Play Services SDKs"* (A.1).
- **Data stays on the phone:** notes, reminders, settings and reports are app-private files and preferences, excluded from backup (A.4, A.5).
- **Chats:** they are **in memory only** and gone when the app closes (A.4). That's why the line doesn't say chats are saved or kept.
- **Caveats the one line leaves out** (put them in a FAQ if testers ask):
  - The billing build adds the Play Billing Library and Google Data Transport. Whether that library itself logs to Google is **[UNVERIFIED]** (A.8). So the line says *the app* has no ads or analytics, not that nothing ever talks to Google.
  - The optional Piper voice download reaches Hugging Face and GitHub (A.7).
  - Opt-in online speech recognition may send audio to the phone's speech provider (A.3).
  - Calendar, Clock, Play Store, email and the browser are other apps under their own terms.
- The line deliberately avoids "on-device AI": there's no AI model in the build (audit §1–§2).

**How to opt out (cited).**
- Play Console Help says testers *"receive an explanation of tester responsibilities and a link to opt in"* ([PC/9845334](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en), Step 3). It doesn't give the leaving steps.
- Google's help for the same Play testing opt-in page does: *"Stop the beta test: Go to the testing program opt-out page. If needed, sign in to your Google Account. Select **Leave the program**."* ([Google Search Help 6307673](https://support.google.com/websearch/answer/6307673?hl=en), fetched 2026-10-30).
- Google Play Help adds that you *"can leave the app's beta program"*, and *"When you leave and uninstall a beta app, you may lose your progress and any customizations you made to the app"* ([7003180](https://support.google.com/googleplay/answer/7003180?hl=en)).
- **[UNVERIFIED for our own page]:** those pages describe Google's own apps, and the opt-out page for a closed test is the opt-in URL itself. Confirm the button labels on day 0 (CLOSED-TEST-PLAN §10.1).
- In French, the Play page may show translated labels **[UNVERIFIED]**. The French invite gives the English label with "or the French equivalent".

**Age.** Adults only while C1 is open. The app's under-18 lock is real (`ComplianceCopy.UNDER_AGE_TITLE`, CLOSED-TEST-PLAN §4). Recruiting (C17) must only invite adults.

## 5. Before sending (checklist)

- [ ] C2 app name, C4 contact email, C17 recruiting (who, how many, Group or list), and C18 opt-in URL filled in.
- [ ] Billing build published on the closed track. Every tester is on **both** the tester list and License testing. The product is published (CLOSED-TEST-PLAN §8).
- [ ] The opt-in link tested with one test account. "Become a tester" / "Leave the program" labels checked (§4).
- [ ] The day-by-day focus messages are drafted from CLOSED-TEST-PLAN §6, with day 2 ("Chat") replaced by voice or reminders while chat is a placeholder.
- [ ] French reviewed by a native Canadian-French speaker.
- [ ] Sent by Ko (or whoever Ko picks). This doc sends nothing.
