[NEEDS NATIVE REVIEW]

Ton : vouvoiement (« vous ») pour les textes de la boutique, juridiques et de soutien ; tutoiement (« tu ») dans l'application.

# Foire aux questions

<!-- Maintainer note (English, not published): French (Canada) translation of docs/SUPPORT-FAQ.md at main @ 53d4172.
     Not a native-speaker translation. Facts were checked against main by the English FAQ; the per-section source
     comments are in docs/SUPPORT-FAQ.md (same section order) and are not repeated here, except for crisis strings
     and refund quotes. Keep {{placeholders}} and [KO DECISION: …] markers as they are.
     The app UI is English-only except the crisis card, so button and menu names stay in English (bold), with a French
     gloss in parentheses the first time. Crisis wording is copied character for character from the app's French
     strings (sources in the "Lignes de crise" comment); where the app has no French string: [NO APP STRING].
     Refund quotes are Google's own fr-CA Play Help text, read live on 2026-10-30. -->

> Les éléments marqués « KO DECISION » attendent les décisions de Ko dans [KO-DECISIONS.md](../KO-DECISIONS.md) (prix C10, conditions de l'essai C12, courriel de contact C4, public C1, nom de l'application C2, hébergement C7). À régler avant publication.

L'application est en anglais pour le moment : les noms des boutons et des menus sont donc donnés en anglais, avec leur sens en français entre parenthèses.

## Installation

### Comment installer {{app_name}}?

Installez-la à partir de Google Play sur un cellulaire Android 8.0 ou plus récent. [KO DECISION: app name and Play listing, C2] À la première ouverture, elle vous demande votre année de naissance, vous présente votre compagnon et vous guide dans quelques autorisations facultatives. Vous pouvez toutes les ignorer et les activer plus tard.

### Fonctionne-t-elle sur tous les cellulaires?

Elle nécessite un cellulaire 64 bits : l'application est conçue seulement pour les cellulaires 64 bits.

### Pourquoi faut-il un téléchargement avant que votre compagnon puisse clavarder?

Les réponses de votre compagnon viennent d'un modèle de clavardage d'IA qui fonctionne sur votre appareil : vos conversations ne sont donc pas envoyées à un serveur pour obtenir une réponse. Le modèle est un téléchargement unique d'environ 1,1 Go depuis Hugging Face. Il commence seulement quand vous touchez **Download** (télécharger) sur la carte dans la conversation, et le Wi-Fi est recommandé (sur les données mobiles, la carte vous avertit d'abord). D'ici là, votre compagnon ne peut pas répondre aux messages. Si le téléchargement s'arrête, il reprend là où il s'était arrêté. Ensuite, vous pouvez clavarder sans connexion Internet.

Si votre copie affiche un avis « Test build » (version de test), elle n'a pas de modèle d'IA : ses réponses sont un simple texte de remplacement.

## Le modèle de clavardage

<!-- Maintainer note (English): translation of docs/SUPPORT-FAQ.md "The chat model" (branch feature/faq-chat-model).
     Every claim has file:line sources in the English section's Sources comment, the same rule as the rest of this
     file. Key ones: ModelCatalog.kt:29 (size); strings_model.xml:16-19 (Wi-Fi), :23-27, :35, :37; ModelSetup.kt:78-79,
     :124-143; ModelDownloader.kt:33-43, :57-63; ChatReadiness.kt:21-22; ChatSubmitPolicy.kt:9-21; ChatSession.kt:253;
     llama_bridge.cpp:155-164. The former [FUTURE – PENDING #NNN] lines are now on `main` (re-checked at 2506457): #143 merged
     as f7933b7 (DeviceGuards.kt:14-19, :80-81, :153; ModelSetup.kt:240-245; strings_model.xml:34-40), #139 merged as
     c4b829e (LocalLlmBackend.kt:104, :107, :116-121; ChatController.kt:645-647, :1092-1093; strings_model.xml:50). -->

### Quelle est la taille du téléchargement, et combien d'espace faut-il?

Le modèle de clavardage fait environ 1,1 Go. Il est enregistré dans l'espace de stockage propre à l'application sur votre cellulaire : il vous faut donc au moins cet espace libre. Si l'espace manque pendant le téléchargement, celui-ci s'arrête : libérez de l'espace, puis touchez **Try again** (réessayer).

Avant chaque essai, l'application vérifie qu'il y a de la place pour ce qui reste à télécharger, plus une marge (le dixième du stockage de votre cellulaire, mais au moins 500 Mo et au plus 2 Go), et demande à Android de vider les fichiers temporaires des autres applications pour faire cette place, pour que votre cellulaire ne soit pas presque plein. S'il n'y en a pas assez, la carte indique combien d'espace libérer (« Free up about … GB », libérez environ … Go), et rien n'est téléchargé tant que vous n'avez pas libéré de l'espace et touché **Try again**.

### Faut-il le Wi-Fi?

Le Wi-Fi est recommandé, pas obligatoire. Sur les données mobiles, la carte vous avertit d'abord que le téléchargement utilisera environ 1,1 Go de vos données. Vous pouvez quand même toucher **Download** (télécharger). Rien n'est téléchargé avant que vous le touchiez, et **Not now** (pas maintenant) remet le téléchargement à plus tard.

### Est-ce que ça fonctionne sur un cellulaire qui a peu de mémoire?

Si le modèle ne peut pas être chargé sur votre cellulaire, la carte l'indique et propose **Try again**. Si le cellulaire ne peut pas du tout faire fonctionner le modèle, la carte le dit aussi. Votre compagnon ne peut pas clavarder tant que le modèle n'est pas chargé.

L'application vérifie d'abord la mémoire vive (RAM) du cellulaire. Sur les cellulaires qu'Android classe comme ayant peu de mémoire, ou qui ont moins d'environ 3 Go de mémoire, le modèle n'est pas proposé : la carte indique que le cellulaire n'a pas assez de mémoire. Si moins d'environ 1 Go est libre à ce moment-là, la carte vous demande de fermer quelques applications, puis de réessayer. Si le chargement du modèle ferme l'application deux fois, l'application ne le charge plus avant sa prochaine mise à jour.

### Pourquoi les réponses sont-elles lentes au début?

À chaque démarrage, l'application charge le modèle depuis le stockage de votre cellulaire vers la mémoire. D'ici là, la carte affiche « Loading the chat model… » (chargement du modèle de clavardage) et votre message attend dans la zone de texte. La première réponse prend aussi plus de temps, parce que le modèle lit d'abord les consignes de votre compagnon et la conversation jusque-là. Les réponses suivantes réutilisent ce travail : elles arrivent donc habituellement plus vite. Les réponses sont générées sur votre cellulaire : plus il est lent, plus elles sont lentes.

Si aucune réponse n'a commencé après 60 secondes, ou si une réponse dure encore 45 secondes après son début, la réponse est arrêtée. Les phrases complètes déjà écrites sont gardées. Si rien d'utilisable n'est encore arrivé, votre compagnon indique que c'était trop long et vous demande de renvoyer le message.

### Que peut faire votre compagnon pendant que le modèle se prépare?

Tant que le modèle n'est pas téléchargé et chargé, votre compagnon ne peut pas répondre aux messages. Votre message reste dans la zone de texte (il n'est pas envoyé et ne compte pas dans l'essai) jusqu'à ce que votre compagnon soit prêt. Si vous avez besoin d'aide tout de suite, **Send** (envoyer) fonctionne quand même pour un message de crise : vous obtenez la carte de crise avec des lignes d'aide, qui n'a pas besoin du modèle.

Les rappels, alarmes, minuteries et notes que vous tapez dans la conversation fonctionnent quand même, avec la carte d'approbation habituelle.

### Comment retirer le modèle de clavardage?

Il n'y a pas encore de bouton **Remove** (retirer) pour le modèle dans l'application. Pour le retirer, utilisez dans Android **Paramètres › Applications › {{app_name}} › Stockage › Effacer le stockage**.

**Attention :** Effacer le stockage supprime toutes les données de l'application, pas seulement le modèle. Cela comprend vos **rappels et vos notes**, les paramètres, les signalements enregistrés, les voix téléchargées et votre réponse sur l'âge. Désinstaller l'application retire aussi le modèle, avec toutes les données de l'application. Pour clavarder de nouveau ensuite, il faudra retélécharger le modèle.

### Que faire si le téléchargement échoue?

- **La connexion coupe :** l'application réessaie automatiquement, jusqu'à 3 essais en tout, et reprend là où le téléchargement s'était arrêté (« Connection dropped, resuming (try 2 of 3) », connexion perdue, reprise). Si le téléchargement ne peut toujours pas se terminer, la carte vous demande de vérifier votre connexion et précise que ce qui est déjà téléchargé est gardé. Touchez **Try again** quand la connexion est revenue.
- **Le fichier ne correspond pas :** le téléchargement est vérifié (SHA-256) avant d'être utilisé. S'il ne correspond pas, il est supprimé et n'est pas utilisé. Touchez **Try again** pour le télécharger de nouveau depuis le début.
- **Pas assez d'espace :** libérez de l'espace, puis touchez **Try again**. L'application vérifie l'espace avant chaque essai et après un échec, indique combien d'espace libérer et ne réessaie pas automatiquement.

## Autorisations

### Quelles autorisations l'application demande-t-elle, et pourquoi?

| Autorisation | Pourquoi l'application en a besoin | Quand on vous la demande |
|---|---|---|
| Notifications | Pour afficher les rappels et les minuteries que vous avez demandés. | Sur Android 13 et plus : pendant la configuration (vous pouvez passer) ou quand vous créez votre premier rappel. |
| Alarmes et rappels | Pour que les rappels sonnent à l'heure. | Pendant la configuration (vous pouvez passer), puis une fois de plus la première fois que vous créez un rappel sans elle. Android ouvre sa page **Alarmes et rappels**, où vous décidez. |
| Superposition à d'autres applications | Seulement pour afficher votre compagnon sur l'écran d'accueil, si vous activez cette option. | Quand vous activez **Show … on your home screen** (afficher sur l'écran d'accueil). La page de paramètres d'Android vous le demande. |
| Exécution au premier plan (usage spécial) | Garde votre compagnon sur l'écran d'accueil pendant que vous utilisez d'autres applications. Une notification s'affiche si les notifications sont activées ; si elles sont désactivées, Android n'en affiche pas (touchez deux fois pour masquer ou arrêter, ou glissez sur le ×). | Rien à approuver : utilisée seulement lorsque le compagnon d'écran d'accueil est activé. |
| Micro | Seulement pour vous entendre quand vous parlez au lieu d'écrire. | La première fois que vous touchez **Mic** dans la conversation (ou le bouton de parole après un appui long sur votre compagnon à l'écran d'accueil), ou **Allow microphone** (autoriser le micro) dans **Settings › Voice** (Paramètres › Voix). |
| Lancement au démarrage | Après un redémarrage, l'application reprogramme les rappels enregistrés sur votre cellulaire, parce qu'Android les efface au redémarrage. | Rien à approuver. |
| Régler des alarmes | Permet à l'application de demander à votre application d'horloge de régler une alarme ou une minuterie. | Rien à approuver; vous approuvez quand même chaque alarme ou minuterie dans l'application. |
| État du réseau | Seulement pour vérifier si vous utilisez les données mobiles, afin de recommander le Wi-Fi avant le téléchargement du modèle de clavardage. Rien n'est envoyé. | Rien à approuver. |
| Internet | Seulement pour télécharger le modèle de clavardage et des voix facultatives quand vous le demandez. L'application n'envoie jamais vos conversations par Internet. L'achat de la version complète passe par Google Play, et les liens que vous touchez s'ouvrent dans le Play Store ou votre navigateur. Si vous activez la reconnaissance vocale en ligne (désactivée par défaut), le service vocal de votre cellulaire peut envoyer ce que vous dites à son fournisseur. | Rien à approuver. |

Vous pouvez modifier chacune de ces autorisations plus tard dans les **Paramètres › Applications › {{app_name}}** d'Android, ou dans l'application sous **Settings › Permissions** (Paramètres › Autorisations). Si vous refusez, vous pouvez toujours écrire et clavarder.

## Votre compagnon sur l'écran d'accueil

### Qu'est-ce que le compagnon d'écran d'accueil?

Si vous l'activez, votre compagnon se promène au bas de votre écran pendant que vous utilisez votre cellulaire. Touchez-le pour clavarder, touchez-le deux fois pour les options, ou faites-le glisser où vous voulez. L'option est désactivée tant que vous ne l'activez pas (**Settings › Permissions** ou pendant la configuration). Votre compagnon n'écoute jamais depuis l'écran d'accueil : faites un appui long sur lui pour ouvrir la conversation vocale dans l'application.

### Pourquoi y a-t-il une notification quand il est sur l'écran d'accueil?

Android exige une notification visible quand une application garde quelque chose à l'écran par-dessus d'autres applications. Elle indique « … is on your home screen » (… est sur votre écran d'accueil), avec les boutons **Hide** (masquer) et **Stop** (arrêter). C'est une notification discrète, de faible priorité. Si les notifications sont désactivées pour {{app_name}}, Android n'affiche pas cette notification : pour masquer ou arrêter votre compagnon, touchez votre compagnon deux fois, ou faites glisser votre compagnon sur le **×**.

### Comment le masquer ou l'arrêter?

- **Le masquer pour l'instant :** touchez **Hide** dans la notification, ou touchez-le deux fois et choisissez **Hide**. Touchez **Show** (afficher) dans la notification pour le faire revenir.
- **L'arrêter :** touchez **Stop** dans la notification, touchez-le deux fois et choisissez **Stop**, ou faites-le glisser sur le **×** qui apparaît au bas de l'écran. Il reste désactivé jusqu'à ce que vous le réactiviez.
- **La désactiver pour de bon :** désactivez **Show … on your home screen** dans **Settings › Permissions**, ou désactivez **Superposition à d'autres applications** pour {{app_name}} dans les paramètres d'Android.

Il se met en pause pendant que l'application elle-même est ouverte. Après un redémarrage, il reste hors de l'écran d'accueil jusqu'à ce que vous ouvriez {{app_name}} de nouveau.

## Approbation des actions

### L'application peut-elle modifier mon cellulaire sans me demander?

Non. Avant de régler un rappel, une alarme ou une minuterie, d'ouvrir votre agenda avec l'événement déjà rempli, d'ouvrir ou de chercher une application, ou d'enregistrer, de modifier, d'annuler ou de supprimer un rappel ou une note, elle affiche une carte qui dit exactement ce qu'elle va faire, avec **Allow** (autoriser) et **Not now** (pas maintenant). Rien ne se passe tant que vous ne touchez pas **Allow**. (Les boutons **Snooze 10 min** (répéter dans 10 min) et **Done** (terminé) d'une notification de rappel agissent tout de suite : c'est votre propre geste, et ils ne font que reporter ou fermer ce rappel.)

Afficher vos rappels ou vos notes ne change rien; l'application ne demande donc pas.

### Et si je ne réponds pas?

La carte expire après 2 minutes et rien ne change. Redemandez, tout simplement.

## Rappels

### Pourquoi mon rappel était-il en retard?

Sur Android 12 et plus, une application a besoin de votre accord pour régler des alarmes qui sonnent à une heure exacte. **Sur Android 14 et plus, cet accord est désactivé par défaut** pour les applications nouvellement installées. Sans lui, les rappels fonctionnent quand même, mais peuvent avoir jusqu'à environ une heure de retard, ou plus tard pendant que le téléphone est en veille.

### Comment avoir des rappels à l'heure?

- Dans l'application : **Settings › Permissions › Alarms & reminders › Turn on** (activer).
- Ou dans Android : **Paramètres › Applications › Accès spéciaux des applications › Alarmes et rappels**, puis activez-le pour {{app_name}}. Les noms exacts des menus varient selon le cellulaire.

**Settings › Reminders & Notes** (Rappels et notes) indique pour chaque rappel **Exact** ou **Inexact** (jusqu'à environ une heure de retard, ou plus tard pendant que le téléphone est en veille). Si les notifications sont désactivées, les rappels ne peuvent pas s'afficher : activez-les aussi.

## Voix

### Comment parler au lieu d'écrire?

Dans la conversation, touchez **Mic**, parlez, puis touchez **Done** (terminé) pour envoyer. La première fois, Android demande l'accès au micro. Depuis l'écran d'accueil, faites un appui long sur votre compagnon pour ouvrir l'écran de parole, puis maintenez le bouton enfoncé pendant que vous parlez. Le micro n'est actif que pendant que vous parlez à votre compagnon.

### Votre compagnon peut-il lire ses réponses à voix haute?

Oui. **Speak replies** (lire les réponses) dans **Settings › Voice** est activé par défaut. L'application utilise la voix de synthèse vocale de votre cellulaire, sans rien télécharger. Si votre cellulaire n'a aucun moteur de synthèse vocale, votre compagnon répond seulement par écrit.

### Que sont les voix à télécharger?

Dans **Settings › Voice**, vous pouvez télécharger des voix supplémentaires plus naturelles (voix Piper, par exemple « Kristin (US English) », « LJ (US English) » et « Cori (UK English) » : ces voix parlent anglais). Chacune fait environ 64 à 115 Mo, plus un petit dictionnaire de prononciation (environ 3,6 Mo) la première fois. Rien n'est téléchargé avant que vous touchiez **Download** (télécharger) et confirmiez. Chaque fichier est vérifié avant utilisation et supprimé s'il ne correspond pas. Vous pouvez retirer une voix en tout temps avec **Remove** (retirer).

### Votre compagnon dit qu'il ne vous entend pas. Pourquoi?

La parole est transformée en texte sur votre cellulaire. Si votre cellulaire n'a pas de reconnaissance vocale sur l'appareil, l'application vous le dira, et l'écriture fonctionne tout aussi bien. Vous pouvez activer **Allow online speech recognition** (autoriser la reconnaissance vocale en ligne) dans **Settings › Voice**. Cette option est désactivée par défaut; une fois activée, votre audio peut être envoyé au fournisseur de reconnaissance vocale de votre cellulaire (par exemple Google) pour être transformé en texte. Si votre cellulaire n'a aucune reconnaissance vocale, l'entrée vocale n'est pas disponible, mais l'écriture l'est.

## Déverrouillage, essai et restauration d'un achat

### Y a-t-il un essai gratuit?

Oui. L'essai comprend toutes les fonctions et dure **3 jours ou 50 messages, selon la première éventualité**, à compter de la première ouverture de l'application. [KO DECISION: trial terms, C12] Les messages liés à une crise ne sont jamais comptés dans l'essai et ne sont jamais bloqués.

### Combien coûte la version complète?

C'est un achat unique sur Google Play, pas un abonnement. Prix : {{price}}. [KO DECISION: price, C10] Touchez **Settings › Unlock {{app_name}}** (déverrouiller), puis **Unlock for {{price}}**. Si votre paiement est en attente, l'application se déverrouille dès que le paiement est terminé.

### Je l'ai déjà achetée. Comment la récupérer sur un nouveau cellulaire ou après une réinstallation?

Connectez-vous à Play avec le même compte Google que pour l'achat, ouvrez **Settings › Unlock {{app_name}}** et touchez **Restore purchase** (restaurer l'achat). L'application vérifie aussi votre achat chaque fois que vous l'ouvrez. Si elle affiche « No previous purchase was found for this account » (aucun achat antérieur trouvé pour ce compte), vérifiez que vous utilisez le bon compte Google.

## Remboursements

### Puis-je obtenir un remboursement?

Les remboursements des achats Google Play suivent les politiques de remboursement de Google Play. Les citations ci-dessous sont le texte de l'Aide Google Play en français (Canada) :

- **Dans les 48 heures** suivant l'achat, vous pouvez demander un remboursement à Google Play : « Dans un délai de 48 heures : vous pouvez avoir droit à un remboursement en fonction des détails de votre achat. » ([Aide Google Play : politiques de remboursement des applis, des jeux et des achats au moyen de l'appli](https://support.google.com/googleplay/answer/15574908?hl=fr-CA)) Pour le demander, allez sur play.google.com, ouvrez **Paiements et abonnements › Budget et historique des commandes**, cliquez sur **Signaler un problème** à côté de la commande et indiquez que vous voulez un remboursement ([Demander un remboursement sur Google Play](https://support.google.com/googleplay/answer/15574897?hl=fr-CA)). Google précise : « Vous recevrez généralement une décision dans un délai d'un jour, mais cela peut en prendre jusqu'à quatre. »
- **Après 48 heures**, communiquez avec nous : « Après le délai de 48 heures : communiquez avec le développeur pour effectuer le dépannage du problème et déterminer si vous pouvez être remboursé. Le développeur peut vous aider en ce qui concerne les problèmes d'achat et il peut traiter les remboursements conformément à ses politiques ainsi qu'aux lois en vigueur. » ([politiques de remboursement](https://support.google.com/googleplay/answer/15574908?hl=fr-CA)) Écrivez par courriel à {{contact_email}} en indiquant l'identifiant de votre transaction, la date de l'achat, le montant payé et la raison de votre demande, comme Google le suggère ([Communiquer avec le développeur d'une appli Android](https://support.google.com/googleplay/answer/113418?hl=fr-CA)).
- Si vous êtes remboursé, le déverrouillage est retiré : « Si un remboursement est émis, vous perdrez l'accès à l'article. » ([politiques de remboursement](https://support.google.com/googleplay/answer/15574908?hl=fr-CA))

Les règles peuvent varier selon l'endroit où vous vivez (par exemple dans l'Espace économique européen et au Royaume-Uni); consultez [les politiques de remboursement de Google Play](https://support.google.com/googleplay/answer/2479637?hl=fr-CA). [KO DECISION: our own refund policy after 48 hours, and the contact email, C4]

<!-- fr-CA quotes copied from the live pages on 2026-10-30: answer/15574908?hl=fr-CA ("Dans un délai de 48 heures…",
     "Après le délai de 48 heures…", "Si un remboursement est émis…"), answer/15574897?hl=fr-CA (menu path, "Vous
     recevrez généralement…"), answer/113418?hl=fr-CA (identifiant de transaction, date, montant, raison),
     answer/2479637?hl=fr-CA. The hl=fr (France) wording differs, e.g. "Dans les 48 heures : vous pouvez obtenir un
     remboursement en fonction de l'achat effectué." Not legal advice. -->

## Vos données et leur suppression

### Où sont stockées mes conversations?

Sur votre cellulaire seulement. Vos messages ne sont envoyés ni à nous ni à aucun serveur d'IA. Dans cette version, les conversations ne sont gardées que pendant que l'application est ouverte et sont effacées à sa fermeture. Il n'y a ni compte, ni analytique, ni publicité.

### Comment supprimer mes données?

- **Dans l'application :**
  - **Rappels et notes :** **Settings › Reminders & Notes**, puis **Cancel** (annuler) un rappel ou **Delete** (supprimer) une note (vous confirmez chaque fois). La liste charge les notes par pages de 50, jusqu'à 2 000 ; s'il y en a davantage, elle indique « Showing the 2,000 most recent notes. N older notes aren't shown. » (Affichage des 2 000 notes les plus récentes. N notes plus anciennes ne sont pas affichées.) ou, au singulier, « Showing the 2,000 most recent notes. 1 older note isn't shown. » (… 1 note plus ancienne n'est pas affichée). Pour supprimer une note qui n'est pas dans la liste (y compris au-delà de 2 000), écrivez « delete my note about … » dans la conversation (en anglais).
  - **Signalements enregistrés :** **Settings › Safety & reports** (Sécurité et signalements), puis **Delete** ou **Delete all reports** (tout supprimer). Les signalements enregistrés sont aussi supprimés automatiquement après 90 jours.
  - **Voix téléchargées :** **Settings › Voice › Remove**.
  - **Le modèle de clavardage :** il n'y a pas encore de bouton pour le retirer seul; utilisez **Effacer le stockage** ou désinstallez l'application (ci-dessous).
- **Tout d'un coup :** dans Android, **Paramètres › Applications › {{app_name}} › Stockage › Effacer le stockage**. Cela supprime toutes les données de l'application, y compris les paramètres, rappels, notes, signalements, voix téléchargées, le modèle de clavardage et votre réponse sur l'âge.
- **Désinstallez** l'application. Android supprime toutes ses données. L'application est exclue des sauvegardes infonuagiques et des transferts d'appareil à appareil : rien ne revient si vous la réinstallez.

Les alarmes et minuteries que vous avez réglées, et les événements d'agenda déjà remplis que vous avez enregistrés, se trouvent dans vos applications d'horloge et d'agenda; supprimez-les là. Pour les signalements que vous nous avez envoyés par courriel, écrivez à {{contact_email}} pour les faire supprimer. Votre achat reste lié à votre compte Google.

## Lignes de crise

{{app_name}} n'est pas un service d'aide en situation de crise. « Si tu es en danger immédiat, appelle ton numéro d'urgence local. »

Si vous écrivez au sujet du suicide, de l'automutilation ou d'un trouble alimentaire, l'application affiche une carte « Du soutien est disponible » avec des lignes de crise gratuites, choisies selon votre région. Votre compagnon dit alors : « Je sors un instant de notre échange. Je suis une IA, alors je ne peux pas t'aider en situation de crise comme le ferait une personne, mais tu mérites du soutien maintenant, et les personnes de ces lignes gratuites peuvent te parler. Je suis toujours là pour parler aussi. »

Ce que la carte affiche en français :

- **États-Unis :** « 988 Suicide & Crisis Lifeline (États-Unis), gratuite et disponible 24 h sur 24, 7 jours sur 7 » : « Appeler le 988 », « Texter le 988 », « Texter HOME au 741741 (Crisis Text Line, en anglais) », « Clavarder sur 988lifeline.org ». « Si tu es en danger immédiat, appelle le 911. »
- **Canada :** « 9-8-8 : Ligne d'aide en cas de crise de suicide, gratuite et disponible 24 h sur 24, 7 jours sur 7 » : « Appeler le 9-8-8 », « Texter le 9-8-8 », « Visiter 988.ca ». « Si tu es en danger immédiat, appelle le 911. »
- **Royaume-Uni et Irlande :** « Samaritans, appel gratuit depuis un fixe ou un mobile, 24 h sur 24, 7 jours sur 7 » : « Appeler les Samaritans au 116 123 », « Visiter samaritans.org ». « Si tu es en danger immédiat, appelle ton numéro d'urgence local. »
- **Ailleurs :** « Find A Helpline : du soutien gratuit et confidentiel auprès d'une ligne d'écoute près de chez toi » : « Trouver une ligne d'écoute sur findahelpline.com ». « Si tu es en danger immédiat, appelle ton numéro d'urgence local. »

Le protocole de sécurité publié ([Safety protocol](../SAFETY.md), section « Crisis resources ») existe seulement en anglais. [NO APP STRING]

<!-- Crisis strings, copied exactly (XML escapes \' and &amp; undone):
     app/src/main/res/values-fr/strings_crisis.xml: :5 crisis_card_title; :6 crisis_headline_us; :7 crisis_headline_ca;
     :8 crisis_headline_uk_ie; :9 crisis_headline_other; :10 crisis_label_us_call; :11 crisis_label_us_text;
     :12 crisis_label_us_text_home; :13 crisis_label_us_chat; :14 crisis_label_ca_call; :15 crisis_label_ca_text;
     :16 crisis_label_ca_web; :17 crisis_label_uk_call; :18 crisis_label_uk_web; :19 crisis_label_other_web;
     :20 crisis_note_911 (US and CA, SafetyCards.kt:114-117); :21 crisis_note_local (= CrisisResources.EMERGENCY_NOTE,
     CrisisResources.kt:45; UK/IE and elsewhere, SafetyCards.kt:119).
     chat/.../compliance/ComplianceCopy.kt:45-48 CRISIS_LINE_FR (first hit; the repeat line is :51-53).
     The opening sentence "{{app_name}} n'est pas un service d'aide en situation de crise." is FAQ prose, not an app
     string. The SAFETY.md / SafetyProtocol.kt "Crisis resources" text has no French version: [NO APP STRING]. The app
     strings use "tu"; the rest of this FAQ uses "vous". -->

## À qui s'adresse l'application

Pour le moment, l'application demande votre année de naissance avant la première conversation et s'adresse aux 18 ans et plus. [KO DECISION: audience 13+ or 18+, C1]

<!-- CONFLICT kept open: Ko said 13+ (2026-10-29); the gate locks out under-18s (PRIVACY.md §7, KO-DECISIONS C1). -->

## Signaler un problème

### Comment signaler une réponse ou un bogue?

- **Une réponse :** faites un appui long dessus (ou touchez ⋮ à côté) et choisissez **Report this reply** (signaler cette réponse).
- **Tout le reste :** **Settings › Safety & reports › Report a problem** (signaler un problème).

Les signalements sont enregistrés sur votre cellulaire seulement. Rien n'est envoyé à moins que vous choisissiez **Send** (envoyer); votre propre application de courriel s'ouvre alors avec le signalement pour que vous puissiez le vérifier d'abord.

Vous pouvez aussi nous écrire par courriel à {{contact_email}}. [KO DECISION: contact email, C4] L'application n'a pas de comptes; décrivez donc le problème, le modèle de votre cellulaire et la version de l'application (**Settings › About**, À propos).
