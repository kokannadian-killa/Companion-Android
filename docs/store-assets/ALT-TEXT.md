# Alt text for the Play listing graphics (Final draft, pending Ko sign-off)

Play Console asks for alt text on each graphic ("highly recommended": ≤ 140 characters, don't start with "image of";
[Play Console Help 9866151](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en)). Paste each
line into the asset's alt-text field. **No app name** appears here, so a rename doesn't touch this file. Maya is the only
companion shown.

**Status: final draft, pending Ko's sign-off (2026-11-17, `feature/store-captions`)**, like
[CAPTIONS.md](screenshots/CAPTIONS.md). English and French (Canada) are both ≤ 140 characters (Python `len()`). Each line
describes only what the frame shows. The French lines describe English-UI frames, so on-screen text is described, not
quoted (except the app label « Calculator »). French needs native review, like docs/fr. Recheck a line if its frame is
retaken or if the horns change (#319: icon and feature graphic).

| Asset | Alt text (EN) | Chars | Texte de remplacement (fr-CA) | Car. |
|---|---|---|---|---|
| `hi-res-icon-512x512.png` | Maya, a cartoon companion with a lavender bob and small coral horns, smiling on a lavender-to-mint background. | 110 | Maya, un personnage dessiné aux cheveux lavande coupés au carré et aux petites cornes corail, sourit sur un fond lavande et menthe. | 131 |
| `feature-graphic-1024x500.png` | Maya in a mint hoodie smiles beside chat bubbles with a bell and a checkmark on a soft lavender background. | 107 | Maya, en coton ouaté menthe, sourit à côté de bulles de discussion avec une cloche et un crochet, sur un fond lavande pâle. | 123 |
| `screenshots/final/01-chat.png` | Phone home screen with Maya standing at the bottom edge and a reminder notification to call Mom at the top. | 107 | Écran d'accueil d'un téléphone : Maya debout au bas de l'écran et, en haut, une notification de rappel pour appeler maman. | 122 |
| `screenshots/final/02-reminder.png` | Chat where Maya starts a 10-minute pasta timer, then asks to approve a reminder to call Mom tomorrow at 9 AM. | 109 | Discussion : Maya lance une minuterie de 10 minutes pour les pâtes, puis demande d'autoriser un rappel pour appeler maman demain à 9 h. | 135 |
| `screenshots/final/03-abilities.png` | Onboarding page listing what Maya can do: reminders, alarms, timers, calendar, notes and opening apps. | 102 | Page d'accueil qui liste ce que Maya peut faire : rappels, alarmes, minuteries, calendrier, notes et ouverture d'applis. | 120 |
| `screenshots/final/04-onboarding.png` | Onboarding welcome page with Maya waving, a notice that she is an AI companion, and how to report a reply. | 106 | Page de bienvenue : Maya fait signe de la main, avec un avis qu'elle est une IA et la façon de signaler une réponse. | 116 |
| `screenshots/final/05-dark.png` | Dark-theme chat: Maya starts a tea timer, then asks to open the calendar with a dentist visit filled in. | 104 | Discussion en thème sombre : Maya lance une minuterie pour le thé, puis demande d'ouvrir le calendrier avec un rendez-vous de dentiste. | 135 |
| `screenshots/final/07-open-app.png` | Chat asking Maya to open the Calculator app, with an approval card to allow it or not. | 86 | Discussion où l'on demande à Maya d'ouvrir l'appli « Calculator », avec une carte pour l'autoriser ou non. | 106 |
| `screenshots/final/08-safety.png` | Settings page for safety and reports: age rule, privacy notes, and a button to report a problem. | 96 | Page des paramètres Sécurité et signalements : règle d'âge, notes sur la confidentialité et un bouton pour signaler un problème. | 128 |
