[NEEDS NATIVE REVIEW]

Ton : tutoiement (« tu ») dans l'application, comme la carte de crise (`app/src/main/res/values-fr/strings_crisis.xml:20-21`). Vocabulaire : des mots qui conviennent au Canada et à la France (« téléphone », « discussion »).

**Choix ouverts : la personne qui fait la révision native décide.** Les brouillons ci-dessous utilisent le premier mot de chaque paire.

- « téléphone » ou « cellulaire » : les textes de l'application disent « téléphone » (`chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/AiHonesty.kt:16`); les documents fr-CA disent « cellulaire » (`docs/fr/LISTING.md:18`).
- « discussion », « chat » ou « clavardage » (y compris les verbes « discuter » ou « clavarder ») : la notice de la version de test dit « les réponses du chat » (`chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/ComplianceCopy.kt:23`); les documents fr-CA et les brouillons de la version française complète disent « clavarder » (`docs/fr/LISTING.md:18`, `docs/IN-APP-COPY-AUDIT.md:184`).
- « vérification du fichier » ou « somme de contrôle » pour « checksum » (`model_failed_checksum`).
- « tu » ou « vous » dans l'application : « tu » pour l'instant, comme la carte de crise (`app/src/main/res/values-fr/strings_crisis.xml:20-21`) et la note de ton de `docs/fr/SUPPORT-FAQ.md:3`; la carte de crise attend aussi la révision native (STORE.md OPEN-9).

<a id="typographie"></a>
**Typographie : une seule règle pour tous les textes français (application et documents).** Choix provisoire de Store, en attente de la révision native. Les autres pages (dont [AI-BANNER-DRAFT.md §1](AI-BANNER-DRAFT.md#1-conventions-used)) renvoient ici.

<!-- Maintainer note (English): Store's provisional rule, 2026-10-30. Why: a plain (breaking) space lets "?", "!", ";",
     ":" or "»" wrap onto a line of its own on a narrow screen. The text of this rule itself follows it (U+202F and
     U+00A0 are in the file; they look like plain spaces). The rest of this page and the other docs/fr pages are not
     converted yet: the sweep is in the PR that added this rule. Encoding checked with the project's aapt2 (AGP 9.5.0,
     aapt2 2.20-16666295) on 2026-10-30: a literal U+202F, "\u202F" and "&#8239;" all reach the compiled string unchanged,
     and so does U+00A0; rendering on a real phone is not checked yet. -->

- Jamais d'espace ordinaire avant « ? », « ! », « ; », « : » ou « % », ni juste après « « » ou juste avant « » ». Sur un écran étroit, une espace ordinaire peut renvoyer le signe seul au début de la ligne suivante.
- Espace fine insécable (U+202F) avant « ? », « ! », « ; » et à l'intérieur des guillemets : « comme ceci ». Espace insécable (U+00A0) avant « : » et « % ». C'est l'usage de France.
- Québec : l'OQLF met « pas d'espace ou une espace fine » avant « ? », « ! » et « ; », et une espace insécable avant les deux-points, avant % et à l'intérieur des guillemets ([Banque de dépannage linguistique, « Espacement avec les signes de ponctuation et les symboles »](https://vitrinelinguistique.oqlf.gouv.qc.ca/22039/la-typographie/espacement/espacement-avant-et-apres-les-signes-de-ponctuation-et-les-symboles)). L'OQLF accepte donc l'espace fine avant ces trois signes. Pour les guillemets, elle indique une espace insécable, sans préciser fine ou non. Retirer l'espace avant « ? », « ! » et « ; » en fr-CA (l'usage courant au Québec) est le choix de la personne qui fait la révision native. D'ici là, une seule règle pour tout le français.
- Pour l'usage de France, aucune source n'a pu être consultée en ligne : c'est le choix provisoire de Store, sans citation.
- Dans `strings.xml` : écrire `\u202F` et `\u00A0` (échappement Android) plutôt que le caractère lui-même, qui ne se voit pas à la relecture. Les apostrophes restent `\'`, comme dans les fichiers `values-fr` actuels (`app/src/main/res/values-fr/strings_crisis.xml:7`). Dans le code Kotlin : `\u202F` et `\u00A0` dans la chaîne. Le texte de cette règle la suit déjà ; le reste de cette page et les autres pages `docs/fr` pas encore.

# Carte de configuration du modèle de discussion : textes français (brouillon)

<!-- Maintainer note (English, not published): French drafts of the model setup / "getting ready" card strings, for the
     native-speaker review in docs/STORE.md OPEN-9 (docs/STORE.md:469: "The "getting ready" card (`strings_model.xml`)
     is English only too."). Written by Store & Licensing, not a native speaker.
     NOT SHIPPED: there is no values-fr/strings_model.xml. Lead decided on 2026-10-30 to keep values-fr crisis-only
     until a full French pass (docs/IN-APP-COPY-AUDIT.md:184), and the English file is marked
     tools:ignore="MissingTranslation" (app/src/main/res/values/strings_model.xml:2). Nothing here changes the app.
     Source: app/src/main/res/values/strings_model.xml at main @ bedfd1b (line numbers below). Section 2 is from PR #143,
     merged as f7933b7 (line numbers at `main` @ 2506457; #139, which the "still work" sentence relies on, merged as
     c4b829e), so it is no longer marked pending; it replaces the
     "modèle de chat" drafts that #143 adds under OPEN-9 (docs/STORE.md:470 on that branch). Wording per Lead on #165
     (2026-10-30): words that work in Canada and France ("téléphone", "discussion"); the native reviewer makes the final
     call on the open choices listed at the top.
     Rules: pronoun-free for the companion (the companion name %1$s, "ton compagnon" or "l'application", never a
     third-person pronoun), and no adjective that agrees with the companion name (so "%1$s se prépare", not "prêt/prête").
     Keep every placeholder (%1$s, %2$s, %3$s, %1$d, %2$d, %%) exactly as in English. -->

Statut : **dans l'application, en attente de la révision native.** Avant, ces textes étaient un brouillon hors de l'application. Depuis la passe française du premier lancement (Ko, 2026-12-24), ces textes sont dans l'application (`app/src/main/res/values-fr/strings_first_run.xml`), adaptés là où l'anglais a changé depuis; toujours **PENDING NATIVE-SPEAKER REVIEW**. L'application est en anglais, sauf la carte de crise. Ces textes servent à la révision par une personne de langue maternelle française (STORE.md OPEN-9) et à la future version française complète.

## 1. Textes actuels (`main`)

Source : `app/src/main/res/values/strings_model.xml` à `main` @ `bedfd1b`.

| Clé | Ligne | Anglais (actuel) | Brouillon français |
|---|---|---|---|
| `model_prompt_title` | :7 | Download %1$s's on-device chat model? | Télécharger sur ton téléphone le modèle de discussion de %1$s? |
| `model_prompt_body` | :14 | One-time download of %1$s from Hugging Face: %2$s (%3$s licence). Your chats are then answered on your phone, not by a server. A chat is shared only if you choose to send a report, and your voice only if you turn on online speech recognition. | Téléchargement unique de %1$s depuis Hugging Face : %2$s (licence %3$s). Ensuite, les réponses à tes discussions sont produites sur ton téléphone, pas par un serveur. Une discussion est partagée seulement si tu choisis d'envoyer un signalement, et ta voix seulement si tu actives la reconnaissance vocale en ligne. |
| `model_prompt_metered` | :16 | You're on mobile data. Wi-Fi is recommended: this download uses about %1$s of your data. | Tu utilises les données mobiles. Le Wi-Fi est recommandé : ce téléchargement utilise environ %1$s de tes données. |
| `model_prompt_wifi` | :17 | Wi-Fi recommended. | Wi-Fi recommandé. |
| `model_prompt_download` | :18 | Download | Télécharger |
| `model_prompt_not_now` | :19 | Not now | Pas maintenant |
| `model_downloading` | :21 | Downloading the chat model: %1$d%% (%2$s of %3$s) | Téléchargement du modèle de discussion : %1$d %% (%2$s sur %3$s) |
| `model_retrying` | :23 | Connection dropped, resuming (try %1$d of %2$d) | Connexion interrompue, reprise en cours (essai %1$d sur %2$d) |
| `model_loading` | :24 | Loading the chat model… | Chargement du modèle de discussion… |
| `model_failed_download` | :25 | The download stopped. Check your connection and try again; what's downloaded so far is kept. | Le téléchargement s'est arrêté. Vérifie ta connexion et réessaie; ce qui est déjà téléchargé est conservé. |
| `model_failed_checksum` | :26 | The downloaded file didn't match the expected checksum, so it was deleted and won't be used. | Échec de la vérification du fichier téléchargé : le fichier a été supprimé et ne sera pas utilisé. |
| `model_failed_load` | :27 | The chat model couldn't be loaded on this phone. | Le modèle de discussion n'a pas pu être chargé sur ce téléphone. |
| `model_try_again` | :28 | Try again | Réessayer |
| `model_ready_title` | :30 | %1$s is getting ready | %1$s se prépare |
| `model_ready_checking` | :31 | Checking for the chat model on your phone… | Recherche du modèle de discussion sur ton téléphone… |
| `model_ready_needs_download` | :33 | %1$s can't reply until the chat model is downloaded to your phone. | %1$s ne peut pas répondre tant que le modèle de discussion n'est pas téléchargé sur ton téléphone. |
| `model_ready_unavailable` | :35 | The chat model can't run on this phone, so %1$s can't reply here. | Le modèle de discussion ne peut pas fonctionner sur ce téléphone, donc %1$s ne peut pas répondre ici. |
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

## 2. Textes de la PR #143 (fusionnée)

Ces quatre textes sont sur `main` depuis la fusion de la PR #143 (`f7933b7`; `app/src/main/res/values/strings_model.xml:34-40` à `2506457`), en anglais seulement : il n'y a pas de `values-fr/strings_model.xml`.

| Clé | Ligne (`main`) | Anglais (`main`) | Brouillon français |
|---|---|---|---|
| `model_failed_storage` | :34 | Free up about %1$s GB to download the chat model. | Libère environ %1$s Go pour télécharger le modèle de discussion. |
| `model_cant_run_ram` | :36 | This phone doesn't have enough memory for the on-device chat model, so %1$s can't chat here. Reminders, alarms, timers and notes still work. | Ce téléphone n'a pas assez de mémoire pour faire fonctionner le modèle de discussion, donc la discussion avec %1$s n'est pas possible ici. Les rappels, alarmes, minuteries et notes fonctionnent quand même. |
| `model_cant_run_memory_now` | :38 | Your phone is low on free memory right now. Close a few apps, then try again. | Ton téléphone manque de mémoire libre en ce moment. Ferme quelques applications, puis réessaie. |
| `model_cant_run_crashed` | :40 | Loading the chat model closed the app twice, so it won't be loaded again until the app is updated, and %1$s can't chat here. Reminders, alarms, timers and notes still work. | Le chargement du modèle de discussion a fermé l'application deux fois : le modèle ne sera donc plus chargé avant une mise à jour de l'application, et la discussion avec %1$s n'est pas possible ici. Les rappels, alarmes, minuteries et notes fonctionnent quand même. |

<!-- Sources (`main` @ 2506457; #143 merged as f7933b7):
     model_failed_storage: the number is decimal GB rounded up to one decimal, at least 0.1
     (chat/.../llm/DeviceGuards.kt:28-29), formatted in the phone's locale (DeviceGuards.kt:31-35), so a French phone
     shows "1,4" and the unit is "Go". Margin clamp(10% of the volume, 500 MB, 2 GB) (DeviceGuards.kt:18-31).
     "Reminders, alarms, timers and notes still work": relies on #139 (tools without the model, K19), merged as c4b829e:
     ChatReadiness.kt:23-30 admits(crisis, toolIntent), app/.../chat/ChatSubmitPolicy.kt:11-14, :19-25.
     Changes from #143's own French drafts (docs/STORE.md:470 on that branch): "modèle de chat" → "modèle de
     discussion"; "appli(s)" → "application(s)"; "%1$s ne peut pas discuter ici" → "la discussion avec %1$s n'est pas
     possible ici";
     "fonctionnent toujours" → "fonctionnent quand même" ("toujours" can read as "always"); "il ne sera plus chargé"
     → "le modèle ne sera donc plus chargé" (no pronoun); "pour le modèle de chat sur l'appareil" → "pour faire
     fonctionner le modèle de discussion" ("sur l'appareil" repeated "ce téléphone"). -->

## 3. Autres points à vérifier (révision native)

- « zone de texte » pour « the box » (`model_ready_held`) : gardé tel quel; à confirmer à l'écran.
- « Échec de la vérification du fichier téléchargé » (`model_failed_checksum`) : assez clair?

Voir aussi : le brouillon français de la bannière et des étiquettes « IA » ([AI-BANNER-DRAFT.md](AI-BANNER-DRAFT.md)), mêmes conventions.
