[NEEDS NATIVE REVIEW]

Ton : tutoiement (« tu ») dans l'application, comme la carte de crise (`app/src/main/res/values-fr/strings_crisis.xml:20-21`). Variante : français canadien (fr-CA) : « clavarder », « clavardage ».

# Carte de configuration du modèle de clavardage : textes français (brouillon)

<!-- Maintainer note (English, not published): French drafts of the model setup / "getting ready" card strings, for the
     native-speaker review in docs/STORE.md OPEN-9 (docs/STORE.md:469: "The "getting ready" card (`strings_model.xml`)
     is English only too."). Written by Store & Licensing, not a native speaker.
     NOT SHIPPED: there is no values-fr/strings_model.xml. Lead decided on 2026-10-30 to keep values-fr crisis-only
     until a full French pass (docs/IN-APP-COPY-AUDIT.md:184), and the English file is marked
     tools:ignore="MissingTranslation" (app/src/main/res/values/strings_model.xml:2). Nothing here changes the app.
     Source: app/src/main/res/values/strings_model.xml at main @ bedfd1b (line numbers below). Section 2 is from PR #143
     (branch feature/model-device-guards @ 57de7f9, not merged), so it is marked [FUTURE – PENDING #143]; it replaces the
     "modèle de chat" drafts that #143 adds under OPEN-9 (docs/STORE.md:470 on that branch) with fr-CA "clavardage".
     Rules: pronoun-free for the companion (the companion name %1$s, "ton compagnon" or "l'application", never a
     third-person pronoun), and no adjective that agrees with the companion name (so "%1$s se prépare", not "prêt/prête").
     Keep every placeholder (%1$s, %2$s, %3$s, %1$d, %2$d, %%) exactly as in English. -->

Statut : **brouillon, pas dans l'application.** L'application est en anglais, sauf la carte de crise. Ces textes servent à la révision par une personne de langue maternelle française (STORE.md OPEN-9) et à la future version française complète.

## 1. Textes actuels (`main`)

Source : `app/src/main/res/values/strings_model.xml` à `main` @ `bedfd1b`.

| Clé | Ligne | Anglais (actuel) | Brouillon français |
|---|---|---|---|
| `model_prompt_title` | :7 | Download %1$s's on-device chat model? | Télécharger sur ton téléphone le modèle de clavardage de %1$s? |
| `model_prompt_body` | :14 | One-time download of %1$s from Hugging Face: %2$s (%3$s licence). Your chats are then answered on your phone, not by a server. A chat is shared only if you choose to send a report, and your voice only if you turn on online speech recognition. | Téléchargement unique de %1$s depuis Hugging Face : %2$s (licence %3$s). Ensuite, les réponses à tes conversations sont produites sur ton téléphone, pas par un serveur. Une conversation est partagée seulement si tu choisis d'envoyer un signalement, et ta voix seulement si tu actives la reconnaissance vocale en ligne. |
| `model_prompt_metered` | :16 | You're on mobile data. Wi-Fi is recommended: this download uses about %1$s of your data. | Tu utilises les données mobiles. Le Wi-Fi est recommandé : ce téléchargement utilise environ %1$s de tes données. |
| `model_prompt_wifi` | :17 | Wi-Fi recommended. | Wi-Fi recommandé. |
| `model_prompt_download` | :18 | Download | Télécharger |
| `model_prompt_not_now` | :19 | Not now | Pas maintenant |
| `model_downloading` | :21 | Downloading the chat model: %1$d%% (%2$s of %3$s) | Téléchargement du modèle de clavardage : %1$d %% (%2$s sur %3$s) |
| `model_retrying` | :23 | Connection dropped, resuming (try %1$d of %2$d) | Connexion interrompue, reprise en cours (essai %1$d sur %2$d) |
| `model_loading` | :24 | Loading the chat model… | Chargement du modèle de clavardage… |
| `model_failed_download` | :25 | The download stopped. Check your connection and try again; what's downloaded so far is kept. | Le téléchargement s'est arrêté. Vérifie ta connexion et réessaie; ce qui est déjà téléchargé est conservé. |
| `model_failed_checksum` | :26 | The downloaded file didn't match the expected checksum, so it was deleted and won't be used. | Le fichier téléchargé ne correspondait pas à la somme de contrôle attendue : le fichier a donc été supprimé et ne sera pas utilisé. |
| `model_failed_load` | :27 | The chat model couldn't be loaded on this phone. | Le modèle de clavardage n'a pas pu être chargé sur ce téléphone. |
| `model_try_again` | :28 | Try again | Réessayer |
| `model_ready_title` | :30 | %1$s is getting ready | %1$s se prépare |
| `model_ready_checking` | :31 | Checking for the chat model on your phone… | Recherche du modèle de clavardage sur ton téléphone… |
| `model_ready_needs_download` | :33 | %1$s can't reply until the chat model is downloaded to your phone. | %1$s ne peut pas répondre tant que le modèle de clavardage n'est pas téléchargé sur ton téléphone. |
| `model_ready_unavailable` | :35 | The chat model can't run on this phone, so %1$s can't reply here. | Le modèle de clavardage ne peut pas fonctionner sur ce téléphone, donc %1$s ne peut pas répondre ici. |
| `model_ready_held` | :37 | Your message stays in the box until %1$s is ready. If you need support right now, Send still shows crisis lines. | Ton message reste dans la zone de texte jusqu'à ce que %1$s puisse répondre. Si tu as besoin de soutien tout de suite, le bouton d'envoi affiche quand même des lignes de crise. |
| `model_ready_set_up` | :38 | Set up | Configurer |

<!-- Sources for the claims kept from English (not new claims):
     model_prompt_body: replies come from LocalLlmBackend once loaded and there is no network code in the bridge
     (comment at strings_model.xml:8-13: app/.../chat/ChatSession.kt:175-178, chat/src/main/cpp/llama_bridge.cpp:6);
     reports leave only through the user's "Open email app" tap (ReportSender.kt:46-62, ReportUi.kt:296); online speech
     recognition is off by default (voice/.../VoiceSettings.kt:17). "nothing you type is sent" stays out
     (ReleaseCopyCheckTest bans it; strings_model.xml:13), so the French says only what the English says.
     model_ready_held: ordinary messages are held, crisis messages still go through (strings_model.xml:36).
     "%1$d %%": French puts a space before %; in the XML it should be a no-break space (U+00A0). -->

## 2. Textes de la PR #143 [FUTURE – PENDING #143]

Ces quatre textes n'existent que sur la branche de la PR #143 (`feature/model-device-guards` @ `57de7f9`, `app/src/main/res/values/strings_model.xml`), qui n'est pas fusionnée. Avant la fusion, l'application affiche « Check your connection » quand le téléphone est plein (`docs/qa/KNOWN-ISSUES.md:50`, K22).

| Clé | Ligne (#143) | Anglais (#143) | Brouillon français |
|---|---|---|---|
| `model_failed_storage` | :30 | Free up about %1$s GB to download the chat model. | Libère environ %1$s Go pour télécharger le modèle de clavardage. |
| `model_cant_run_ram` | :32 | This phone doesn't have enough memory for the on-device chat model, so %1$s can't chat here. Reminders, alarms, timers and notes still work. | Ce téléphone n'a pas assez de mémoire pour faire fonctionner le modèle de clavardage, donc %1$s ne peut pas clavarder ici. Les rappels, alarmes, minuteries et notes fonctionnent quand même. [FUTURE – PENDING #139 pour la 2e phrase] |
| `model_cant_run_memory_now` | :34 | Your phone is low on free memory right now. Close a few apps, then try again. | Ton téléphone manque de mémoire libre en ce moment. Ferme quelques applications, puis réessaie. |
| `model_cant_run_crashed` | :36 | Loading the chat model closed the app twice, so it won't be loaded again on this phone and %1$s can't chat here. Reminders, alarms, timers and notes still work. | Le chargement du modèle de clavardage a fermé l'application deux fois : le modèle ne sera donc plus chargé sur ce téléphone, et %1$s ne peut pas clavarder ici. Les rappels, alarmes, minuteries et notes fonctionnent quand même. [FUTURE – PENDING #139 pour la 2e phrase] |

<!-- Sources (branch feature/model-device-guards @ 57de7f9, not merged):
     model_failed_storage: the number is decimal GB rounded up to one decimal, at least 0.1
     (chat/.../llm/DeviceGuards.kt:28-29), formatted in the phone's locale (DeviceGuards.kt:32-34), so a French phone
     shows "1,4" and the unit is "Go". Margin about 200 MB (DeviceGuards.kt:13-14).
     "Reminders, alarms, timers and notes still work": #143's description says this depends on #139 (tools without the
     model, KNOWN-ISSUES K19, docs/qa/KNOWN-ISSUES.md:47), so the French sentence is pending #139 as well.
     Changes from #143's own French drafts (docs/STORE.md:470 on that branch): "modèle de chat" → "modèle de
     clavardage" (fr-CA, like docs/fr/LISTING.md:18); "appli(s)" → "application(s)"; "discuter" → "clavarder";
     "fonctionnent toujours" → "fonctionnent quand même" ("toujours" can read as "always"); "il ne sera plus chargé"
     → "le modèle ne sera donc plus chargé" (no pronoun); "pour le modèle de chat sur l'appareil" → "pour faire
     fonctionner le modèle de clavardage" ("sur l'appareil" repeated "ce téléphone"). -->

## 3. Points à vérifier (révision native)

- « téléphone » ou « cellulaire »? Les textes de l'application disent « téléphone » (`chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/AiHonesty.kt:16`); les documents fr-CA disent « cellulaire » (`docs/fr/LISTING.md:18`).
- « clavardage » ou « chat »? La notice de la version de test dit « les réponses du chat » (`chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/ComplianceCopy.kt:23`); les brouillons pour la version française complète disent « clavarder » (`docs/IN-APP-COPY-AUDIT.md:184`).
- « zone de texte » pour « the box » (`model_ready_held`) et « somme de contrôle » pour « checksum » (`model_failed_checksum`) : assez clairs?
