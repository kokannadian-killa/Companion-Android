[NEEDS NATIVE REVIEW]

Ton : vouvoiement (« vous ») pour les textes de la boutique, juridiques et de soutien ; tutoiement (« tu ») dans l'application.

<!-- Maintainer note (English, not published): French (Canada) translation of docs/PRIVACY.md Part B (the text
     published as site/privacy.html), at main @ 53d4172. Not a native-speaker translation, and not legal advice: the
     English Part B is the reference; if they differ, the English wins until a reviewed French version is approved.
     Draft markers ([FUTURE – …], [OPEN for Ko: …], [KO: …], [KO DECISION: …]) keep their English keyword so tools that
     look for them still find them. App button and menu names stay in English (the app UI is English-only except the
     crisis card). Re-translate when Part B changes. Re-synced at a760f76 for the chat model download (Part B §1, §2,
     §5, §6), as in English. -->

# Politique de confidentialité de {{app_name}}

> Hébergez cette page à une adresse HTML publique, accessible partout (pas de PDF), et liez-la dans la Play Console et dans l'application. [KO DECISION: hosting and privacy URL, C7; developer name and effective date, C5] Voir [KO-DECISIONS.md](../KO-DECISIONS.md).

**Date d'entrée en vigueur :** {{effective_date}}
**Développeur :** {{developer_name}}
**Contact :** {{contact_email}}

Cette politique explique comment {{app_name}} (l'« Application »), publiée sur Google Play par {{developer_name}} (« nous »), traite vos renseignements. En bref, l'Application est conçue pour fonctionner sur votre cellulaire. **Nous n'avons ni comptes, ni analytique, ni publicité, ni pistage, et vos conversations ne sont envoyées ni à nous ni à aucun serveur d'IA.**

## 1. Les renseignements que l'Application traite, et où ils restent

**Conversations avec le personnage.**
- Les réponses sont générées par un modèle d'IA qui fonctionne **sur votre appareil**. Le modèle est téléchargé une seule fois, quand vous touchez **Download** (section 2). D'ici là, votre compagnon ne peut pas répondre aux messages. [Note : les copies de test marquées « Test build » n'ont pas de modèle d'IA; leurs réponses viennent d'un module provisoire qui répète votre message.]
- Vos messages et les réponses du personnage ne sont envoyés ni à nous ni à aucun serveur pour produire les réponses.
- L'historique des conversations est stocké seulement dans le stockage privé de l'Application, sur votre appareil. [FUTURE – pas dans la version actuelle : la version actuelle garde les conversations en mémoire seulement, et elles sont effacées à la fermeture de l'Application.]

**Paramètres.** De petites préférences (configuration initiale terminée, vitesse ou choix de la voix, autorisation des alarmes à l'heure exacte, si l'Application vous a déjà demandé pour les notifications, et si vous avez activé le personnage sur l'écran d'accueil) sont stockées seulement sur votre appareil.

**Sécurité et âge (sur votre appareil seulement).** Avant votre première conversation, l'Application vous demande votre année de naissance. Elle l'utilise une seule fois pour vérifier que vous avez 18 ans ou plus et **ne la conserve pas**. Elle garde seulement un indicateur oui/non « adulte confirmé » et la date de votre réponse ou, si vous avez moins de 18 ans, un indicateur qui garde la conversation verrouillée. Elle garde aussi le moment où elle vous a montré pour la dernière fois l'avis « Vous clavardez avec une IA » et le moment de votre dernière conversation (deux heures, sans texte), ainsi que le nombre de fois où elle vous a montré des lignes de crise (un nombre, sans messages ni heures). Si vous mentionnez le suicide, l'automutilation ou un trouble alimentaire, ce message reste à l'écran seulement jusqu'à la fermeture de l'Application et n'est utilisé ni pour les réponses ni pour les signalements. Rien de cela n'est envoyé à nous ni à personne d'autre. Si vous touchez une ligne de crise sur la carte, l'Application ouvre votre application de téléphone, de messages ou votre navigateur avec ce numéro ou ce site déjà rempli.

**Personnage sur l'écran d'accueil (facultatif, désactivé par défaut).** Si vous activez l'option qui affiche votre compagnon sur l'écran d'accueil, l'Application montre le personnage dans une petite fenêtre par-dessus les autres applications, grâce à l'autorisation « Superposition à d'autres applications » d'Android, que vous accordez dans les paramètres d'Android. Si les notifications sont activées, une notification permet de masquer ou d'arrêter votre compagnon ; si elles sont désactivées, Android n'affiche pas cette notification (touchez votre compagnon deux fois, ou glissez sur le ×). Votre compagnon ne peut ni voir ni lire votre écran ou vos autres applications, n'utilise pas le micro et n'envoie rien nulle part.

**Rappels et notes.**
- Vous les demandez dans la conversation, par exemple « rappelle-moi dans 10 minutes de m'étirer ». Rien n'est enregistré tant que vous ne touchez pas **Allow** sur la carte qui montre ce qui va se passer.
- L'Application les enregistre **seulement sur votre appareil**, dans son stockage privé : le texte demandé, l'heure, la répétition éventuelle et la date de création.
- Ils ne sont jamais envoyés à nous ni à personne d'autre.
- Un rappel ponctuel est supprimé du stockage de l'Application après avoir sonné.
- À l'heure prévue, l'Application affiche le texte du rappel dans une notification. Sur l'écran de verrouillage, l'Application demande à Android d'afficher seulement « Reminder » (rappel), pas votre texte; le texte s'affiche une fois le cellulaire déverrouillé. Les paramètres de votre écran de verrouillage décident si les notifications y apparaissent.

**Alarmes, minuteries, événements d'agenda et ouverture d'applications.** Chacune de ces actions se fait seulement après que vous avez touché **Allow** dans la conversation.
- Les alarmes et minuteries sont transmises à votre **application d'horloge**, qui les garde. L'Application ne les stocke pas.
- Pour un événement d'agenda, l'Application ouvre l'écran « nouvel événement » de votre **application d'agenda**, déjà rempli. Rien n'est enregistré tant que vous ne l'enregistrez pas là. L'Application ne peut pas lire votre agenda.
- Pour ouvrir une application par son nom, l'Application consulte la liste des applications de votre écran d'accueil, sur votre appareil seulement. Elle ne stocke ni n'envoie cette liste. Si l'application n'est pas installée, l'Application peut proposer d'ouvrir sa page **Google Play**, et le fait seulement si vous touchez Allow; Google traite cette page selon ses propres conditions. L'Application n'installe jamais d'applications elle-même. Si une demande était en cours (par exemple régler une alarme), l'Application la garde sur votre cellulaire jusqu'à 30 minutes pour proposer de la terminer une fois l'application installée. Elle vous redemande d'abord et ne l'envoie nulle part.

**Micro (toucher pour parler, seulement quand vous le demandez).**
- L'Application utilise le micro **seulement après que vous avez touché le bouton Mic** dans la conversation. Elle écoute un seul message : touchez **Done** quand vous avez fini, ou la reconnaissance vocale de votre cellulaire s'arrête d'elle-même quand vous cessez de parler ou si elle n'entend rien. Ce que vous avez dit est alors envoyé comme message. L'Application n'écoute pas en arrière-plan.
- La première fois que vous touchez **Mic** (ou l'option du micro dans **Settings › Voice**), Android vous demande l'autorisation du micro. Si vous refusez, vous pouvez toujours écrire.
- Par défaut, la parole est convertie en texte **seulement sur votre cellulaire**, par sa reconnaissance vocale **sur l'appareil**. Si votre cellulaire n'en a pas, la fonction appuyer pour parler n'est pas disponible et vous pouvez écrire. Rien n'est envoyé nulle part.
- **Facultatif : « Allow online speech recognition »** (reconnaissance vocale en ligne; paramètres de voix, **désactivé par défaut**). Seulement si vous l'activez, et si votre cellulaire n'a pas de reconnaissance sur l'appareil (ou qu'elle ne prend pas en charge votre langue), l'Application utilise le **service de reconnaissance vocale par défaut** de votre cellulaire (sur beaucoup de cellulaires, celui de Google). Ce service est fourni par le fabricant de votre cellulaire ou par Google, pas par nous, et il peut envoyer votre audio à ses propres serveurs selon sa propre politique de confidentialité. Vous pouvez désactiver ce paramètre en tout temps.
- Nous ne recevons, ne stockons ni ne transmettons vos enregistrements vocaux. L'Application garde seulement le texte obtenu, dans votre conversation.

**Réponses lues à voix haute.** Les réponses sont **lues à voix haute par défaut**; vous pouvez désactiver **Speak replies** dans **Settings › Voice**. Elles sont lues par le moteur de synthèse vocale intégré de votre cellulaire, ou par une voix téléchargée si vous en choisissez une. Dans la liste des voix, l'Application propose seulement les voix que le moteur déclare utilisables sans connexion réseau. Si vous gardez la voix par défaut, les paramètres de synthèse vocale de votre cellulaire décident de la voix, et ce moteur est fourni par le fabricant de votre cellulaire ou par Google selon ses propres conditions.
- **Voix à télécharger facultatives (« Piper voice »).** Vous pouvez télécharger une voix naturelle qui fonctionne **sur votre appareil**. Vos réponses sont transformées en parole sur l'appareil; aucun texte ni audio n'est envoyé. Le téléchargement est décrit à la section 2.

**Achat du déverrouillage.** Si vous achetez le déverrouillage complet, l'achat se fait par **Google Play** : Google affiche l'écran de paiement et traite vos renseignements de paiement selon ses propres conditions et sa politique de confidentialité (https://policies.google.com/privacy). Nous ne recevons pas les renseignements de votre carte ou de paiement. L'Application demande à Google Play, sur votre cellulaire, si vous avez acheté le déverrouillage, confirme l'achat auprès de Google Play et garde seulement deux choses sur votre appareil : un indicateur oui/non « déverrouillé » et le moment où Google Play a confirmé votre achat pour la dernière fois. Si l'Application ne peut pas vérifier auprès de Google Play pendant 14 jours [OPEN for Ko: 14 jours est proposé, pas décidé] (par exemple, parce que votre cellulaire est hors ligne), le déverrouillage est suspendu et les limites de l'essai gratuit s'appliquent de nouveau jusqu'à ce que Google Play confirme votre achat. Votre achat n'est pas perdu. L'Application ne nous envoie pas votre achat.

## 2. Téléchargements (fichiers du modèle et des voix)

- **Le modèle de clavardage d'IA** (Qwen2.5 1.5B Instruct, environ 1,1 Go, licence Apache-2.0) est téléchargé une seule fois, **seulement quand vous touchez Download** sur la carte dans la conversation, qui montre sa taille et sa provenance. Rien ne se télécharge tout seul. Le Wi-Fi est recommandé; sur les données mobiles, la carte vous avertit d'abord. Un téléchargement interrompu reprend là où il s'était arrêté. Ensuite, les réponses sont produites sur votre appareil, sans connexion Internet.
- Les **voix facultatives** sont téléchargées **seulement si vous touchez Download, puis confirmez** dans une boîte de dialogue qui montre la voix, sa taille, sa provenance et sa licence. Chaque voix fait environ 60 à 115 Mo, plus un dictionnaire de prononciation (environ 3,6 Mo) la première fois.
- **Provenance des fichiers :**
  - Le modèle d'IA et les voix viennent de **Hugging Face** (huggingface.co et son réseau de diffusion de contenu). Politique de confidentialité : https://huggingface.co/privacy.
  - Le dictionnaire de prononciation (CMUdict) vient de **GitHub** (raw.githubusercontent.com). Politique de confidentialité : https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement.
- Comme tout serveur Web, ces hôtes reçoivent des renseignements de connexion standard : votre **adresse IP** (qui permet de déduire une position approximative), le fichier demandé (et, quand un téléchargement reprend, la partie demandée) et l'heure. L'Application s'identifie seulement par une étiquette générique et son numéro de version (par exemple « CompanionApp/1.0 »), pas par le modèle de votre appareil ni la version d'Android. Ces hôtes les traitent selon leurs politiques ci-dessus.
- L'Application n'envoie **aucun** contenu de conversation, compte, identifiant publicitaire ou autre renseignement personnel avec un téléchargement. Elle ne fait que récupérer des fichiers; rien sur vous n'est téléversé.
- Nous ne recevons pas les journaux de ces serveurs.
- **Vérification d'intégrité :** chaque fichier est comparé à une empreinte SHA-256 fixe avant utilisation. Un fichier qui ne correspond pas est supprimé.
- **Stockage :** les fichiers téléchargés sont gardés dans le stockage privé de l'Application, sur votre appareil, et ne sont pas inclus dans les sauvegardes infonuagiques.
- **Suppression :** retirez une voix téléchargée en tout temps dans **Settings › Voice** (**Remove**). Le modèle de clavardage n'a pas encore de bouton pour le retirer seul. Effacer le stockage ou désinstaller l'Application supprime tous les fichiers téléchargés, y compris le modèle (section 6).

## 3. Signaler une réponse (facultatif, à votre initiative)

- Vous pouvez signaler toute réponse que vous trouvez offensante avec **Report this reply** (appui long ou ⋮ sur la réponse), ou signaler un problème général dans **Settings › Safety & reports**. Le signalement (la réponse, éventuellement votre message précédent, le motif, votre note et la version de l'application et du modèle) est enregistré **seulement sur votre appareil**.
- **Les signalements enregistrés sont supprimés automatiquement de votre appareil 90 jours après leur création.** L'Application le vérifie à son démarrage et chaque fois que vous enregistrez un nouveau signalement. Vous pouvez les supprimer plus tôt en tout temps (**Settings › Safety & reports** : Delete, ou Delete all reports). L'Application garde au plus 200 signalements.
- Rien n'est envoyé à moins que **vous** choisissiez **Send**. L'Application ouvre alors votre propre application de courriel avec le signalement prérempli, adressé à {{report_email}}. Vous pouvez relire ou supprimer le texte avant l'envoi.
- Si vous l'envoyez, nous recevons le courriel : son contenu et votre adresse courriel. Nous utilisons les signalements **seulement** pour améliorer les filtres de sécurité de l'Application et corriger des problèmes. Nous les supprimons dans les **90 jours** suivant leur réception [OPEN for Ko: mailbox retention, REPORTING.md §11 decision 2] et ne les communiquons à personne, sauf si la loi l'exige.
- Supprimer un signalement sur votre appareil ne supprime pas une copie déjà envoyée par courriel; voir la section 6.

## 4. Ce que nous ne faisons pas

- Aucun compte ni connexion.
- Aucune analytique, aucun rapport de plantage, aucune publicité, aucun identifiant publicitaire.
- Aucun pistage entre applications ou sites Web.
- Aucune vente ni communication de renseignements personnels. Aucune trousse de développement (SDK) d'analytique, de rapports de plantage, de publicité ou d'attribution.
- La version Google Play de l'Application inclut la bibliothèque Play Billing de Google (pour l'achat). Cette bibliothèque comprend un composant de Google, Google Data Transport, qui peut envoyer à Google des renseignements sur l'appareil, comme le modèle de l'appareil, la version d'Android, le pays, la langue et le type de réseau. Nous n'avons pas encore vérifié ce qu'il envoie réellement [UNVERIFIED, en attente d'une capture du trafic réseau de l'Application]. <!-- Source PRIVACY.md Part A, A.9 (2026-11-15) -->
- Aucun accès à vos contacts, à votre position, à vos photos, à vos fichiers ou à votre agenda (les événements s'ouvrent dans votre application d'agenda, déjà remplis, et vous les y enregistrez ; c'est vous qui contrôlez cette application).

## 5. Autorisations

| Autorisation | Pourquoi |
|---|---|
| Internet | Seulement pour télécharger le modèle de clavardage et les voix facultatives quand vous le demandez (section 2). L'Application elle-même n'envoie jamais vos conversations par Internet. Un signalement que vous choisissez d'envoyer par courriel part par votre application de courriel (section 3). L'achat du déverrouillage passe par Google Play (section 1), et les liens que vous touchez s'ouvrent dans le Play Store ou votre navigateur. Si vous activez la reconnaissance vocale en ligne, c'est le service vocal de votre cellulaire qui s'en charge (section 1). |
| Notifications | Seulement pour afficher les rappels que vous avez demandés. Sur Android 13 et plus, l'Application demande pendant la configuration (vous pouvez passer) ou à votre premier rappel. Si vous refusez, l'Application ne réglera pas de rappels. Vous pouvez changer cela plus tard dans les paramètres d'Android. |
| Alarmes et rappels (alarmes exactes) | Pour que les rappels sonnent à l'heure. Sur Android 12 et plus, l'Application l'explique pendant la configuration (vous pouvez passer), puis une fois de plus la première fois que vous réglez un rappel sans elle, et ouvre la page **Alarmes et rappels** d'Android, où vous décidez. Sans elle, les rappels fonctionnent quand même, mais peuvent avoir jusqu'à environ une heure de retard, ou plus tard pendant que le téléphone est en veille. Vous pouvez changer cela dans Android : Paramètres › Applications › Accès spéciaux des applications › Alarmes et rappels. |
| Lancement au démarrage | Après un redémarrage, l'Application reprogramme discrètement les rappels enregistrés sur votre appareil, parce qu'Android les efface au redémarrage. Elle ne fait rien d'autre au démarrage et n'utilise pas le réseau. |
| Régler des alarmes | Permet à l'Application de demander à votre application d'horloge de régler une alarme ou une minuterie. |
| Superposition à d'autres applications | Seulement si vous activez l'option qui affiche votre compagnon sur l'écran d'accueil. La page de paramètres d'Android vous le demande; vous pouvez la désactiver là ou dans l'Application en tout temps. |
| Exécution au premier plan (usage spécial) | Garde le personnage sur l'écran d'accueil pendant que vous utilisez d'autres applications. Une notification s'affiche si les notifications sont activées ; si elles sont désactivées, Android n'en affiche pas (touchez deux fois pour masquer ou arrêter, ou glissez sur le ×). Arrêtez votre compagnon depuis la notification (quand elle s'affiche), depuis le menu ou en désactivant le paramètre. |
| Micro | Seulement quand vous touchez **Mic** pour parler (section 1). Android le demande la première fois que vous touchez Mic ou activez le micro dans Settings › Voice. Vous pouvez refuser ou révoquer cette autorisation dans les paramètres d'Android; l'écriture fonctionne toujours. |
| Facturation Google Play | Permet à l'Application d'ouvrir l'écran d'achat de Google Play pour le déverrouillage et de vérifier si vous l'avez acheté (section 1). |

## 6. Supprimer vos renseignements

- **Conversations et paramètres :**
  - Effacez-les dans l'Application [FUTURE – pas dans la version actuelle : une commande « supprimer l'historique des conversations »].
  - Ou utilisez Android : **Paramètres › Applications › {{app_name}} › Stockage › Effacer le stockage**.
  - Ou désinstallez l'Application.
- **Rappels et notes :**
  - Dans l'Application : **Settings › Reminders & Notes**, puis **Cancel** pour un rappel ou **Delete** pour une note (vous confirmez chaque fois).
  - Vous pouvez aussi annuler un rappel dans la conversation, par exemple « quels sont mes rappels? », puis « annule le rappel du dentiste », et touchez **Allow**.
  - Ou utilisez **Effacer le stockage** (ci-dessus), qui les supprime toutes et annule les rappels en attente.
  - **Désinstaller l'Application les supprime.** Ils sont gardés dans le stockage privé de l'Application, qu'Android efface à la désinstallation, et ils ne sont pas dans les sauvegardes infonuagiques : ils ne reviennent pas si vous réinstallez.
  - Les alarmes, minuteries et événements d'agenda que vous avez créés se trouvent dans vos applications d'horloge et d'agenda. Supprimez-les là.
- **Réponses de sécurité et d'âge :** **Effacer le stockage** ou désinstaller supprime l'indicateur d'adulte, le verrouillage des moins de 18 ans, les heures des avis et le nombre de cartes de crise. On vous redemandera alors votre année de naissance.
- **Fichiers du modèle et des voix téléchargés :** retirez une voix téléchargée dans **Settings › Voice › Remove**. Le modèle de clavardage n'a pas encore de bouton pour le retirer seul. Effacer le stockage ou désinstaller supprime tous les fichiers téléchargés, y compris le modèle.
- **Signalements enregistrés sur votre appareil :** supprimés automatiquement 90 jours après leur création. Supprimez-les plus tôt dans **Settings › Safety & reports** (Delete, ou Delete all reports), avec Effacer le stockage, ou en désinstallant.
- **La sauvegarde infonuagique est désactivée** pour l'Application : vos conversations ne sont pas copiées dans les sauvegardes Google Drive. L'Application demande aussi à Android d'exclure toutes ses données quand vous passez à un nouveau cellulaire avec le transfert d'appareil à appareil d'Android.
- **Signalements que vous nous avez envoyés par courriel :** ils sont supprimés dans les 90 jours [OPEN for Ko: REPORTING.md §11 decision 2]. Écrivez à {{contact_email}} pour nous demander d'en supprimer un plus tôt.

## 7. Enfants

- L'Application s'adresse aux utilisateurs de **13 ans et plus** et est conçue pour un contenu adapté aux adolescents (PG-13). [KO: Ko's decision, 2026-10-29.]
- Elle **ne s'adresse pas aux enfants de moins de 13 ans**, et nous ne recueillons pas sciemment de renseignements personnels à leur sujet.
- Si vous pensez qu'un enfant de moins de 13 ans nous a envoyé un signalement par courriel, écrivez à {{contact_email}} et nous le supprimerons.

> **CONFLICT (ouvert) :** Ko a choisi **13+**, mais la barrière d'âge de l'application **bloque toute personne de moins de 18 ans** (section 1, « Sécurité et âge »). Le premier point ci-dessus ne décrit donc pas la version actuelle. Voir la note CONFLICT de PRIVACY.md §7 et KO-DECISIONS C1. [KO DECISION: audience 13+ or 18+, C1]

## 8. Sécurité

- Les données stockées par l'Application se trouvent dans son stockage privé, que les autres applications ne peuvent pas lire sur un appareil Android normal (non rooté).
- Les téléchargements du modèle et des voix utilisent **HTTPS**, et l'intégrité de chaque fichier est vérifiée avec une empreinte SHA-256 avant utilisation.
- Les signalements envoyés par courriel sont protégés par la sécurité de votre fournisseur de courriel et du nôtre. Le courriel n'est pas chiffré de bout en bout.

## 9. Modifications de cette politique

- Si nous changeons la façon dont l'Application traite les renseignements, nous mettrons cette page à jour, ainsi que la **date d'entrée en vigueur** ci-dessus.
- Si une modification ajoute une nouvelle collecte ou communication, nous vous en informerons aussi dans l'Application avant qu'elle prenne effet.

## 10. Contact

Questions ou demandes : **{{developer_name}}**, {{contact_email}}.
