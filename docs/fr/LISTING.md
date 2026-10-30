[NEEDS NATIVE REVIEW]

# Fiche Google Play : français (Canada)

<!-- Maintainer note (English): French (Canada, fr-CA) translation of the short and full descriptions in docs/LISTING.md
     §1.3 and §1.4 (main @ 53d4172). Translation by the docs agent, not a native speaker: needs native review before
     upload. The same release gate applies (LISTING.md §1.0): the copy describes v1 as planned, and rows marked
     "Planned" in LISTING.md §1.1 must work in the uploaded build, or the matching bullet must go, in both languages.
     Counts are checked with the script in "Comptage" below; re-run it after any edit. -->

Statut : **brouillon**, rien n'a été saisi dans la Play Console. Source : `docs/LISTING.md` §1.3 et §1.4. Variante : français canadien (fr-CA) : « clavarder », « courriel », « cellulaire ».

## Limites de Google Play (vérifiées le 2026-10-30)

| Champ | Limite | Source |
|---|---|---|
| Nom de l'application | 30 caractères | [Créer et configurer votre application, answer/9859152 (fr)](https://support.google.com/googleplay/android-developer/answer/9859152?hl=fr) ; [version anglaise](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en) |
| Description courte | 80 caractères | Idem |
| Description complète | 4 000 caractères | Idem |

Page en français, citée telle quelle : « Le nombre maximal de caractères s'applique aux caractères en demi ou pleine largeur. » La même page : « Vous pouvez ajouter un nom localisé par langue. »

## Titre

`{{app_name}}` : à traduire seulement si Ko choisit un nom localisé. [KO DECISION: app name, C2] Voir [KO-DECISIONS.md](../KO-DECISIONS.md). Avec un suffixe, par exemple `{{app_name}} : compagnon IA`, le suffixe « : compagnon IA » compte 15 caractères ; le nom ne doit donc pas dépasser 15 caractères.

## Description courte (limite 80)

```
Quatre compagnons IA qui clavardent et gèrent vos rappels, sur votre cellulaire.
```

Variante plus courte, si Ko préfère garder « choisir » : `Choisissez parmi quatre compagnons IA pour clavarder et gérer vos rappels.`

## Description complète (limite 4 000)

```
Voici {{app_name}} : choisissez parmi quatre compagnons IA, deux femmes et deux hommes, tous des adultes dans la vingtaine ou la trentaine. Chacun a de petites cornes, un sourire chaleureux et une pointe d'espièglerie. Votre compagnon clavarde avec vous, vous tient compagnie et vous aide avec les petites choses de votre journée, directement sur votre cellulaire.

CONFIDENTIALITÉ DÈS LA CONCEPTION
• Les réponses viennent d'un modèle d'IA qui fonctionne sur votre appareil. Vos conversations ne sont pas envoyées à un serveur pour obtenir des réponses.
• Aucun compte, aucune connexion, aucune publicité, aucune analytique et aucun pistage.
• L'historique des conversations reste sur votre cellulaire, et vous pouvez l'effacer en tout temps.
• Après un téléchargement unique du modèle (environ 1,1 Go; Wi-Fi recommandé), le clavardage fonctionne hors ligne.

UN COMPAGNON AMICAL
• Choisissez le compagnon qui vous convient. Vous pourrez en changer plus tard.
• Parlez de votre journée, réfléchissez à voix haute ou dites simplement bonjour.
• Chaleureux, enjoué et un brin taquin, mais toujours bienveillant.
• Chaque personnage animé réagit pendant que vous parlez : il vous salue, réfléchit et célèbre quand vous terminez quelque chose.
• Votre compagnon se souvient de la conversation quand vous revenez.
• Un thème clair et un thème sombre, assortis à votre cellulaire.

DE L'AIDE POUR LES PETITES CHOSES
Demandez simplement, dans vos propres mots :
• Rappels : « rappelle-moi d'appeler maman à 18 h »
• Alarmes et minuteries
• Événements d'agenda, ouverts dans votre application d'agenda pour que vous les enregistriez
• Notes rapides, gardées sur votre appareil
• Ouverture de vos applications par leur nom
Votre compagnon vous dit clairement ce qu'il a fait, et vous demande d'abord quand quelque chose nécessite votre confirmation.

LA VOIX, QUAND VOUS LE VOULEZ
• Maintenez le bouton de parole enfoncé pour parler. Le micro n'est utilisé que pendant que vous le maintenez.
• La parole est reconnue sur votre appareil lorsque votre cellulaire le permet.
• Les réponses peuvent être lues à voix haute avec les voix de synthèse vocale de votre cellulaire.

SÉCURITAIRE ET HONNÊTE
• Votre compagnon est une IA, pas une personne. L'application le dit quand vous commencez à clavarder et vous le rappelle régulièrement.
• Toutes les réponses sont générées par l'IA. Elles peuvent parfois être fausses ou étranges; ne vous y fiez donc pas pour des décisions médicales, juridiques, financières ou d'urgence. Ce n'est pas une application de thérapie ni de santé mentale.
• Le contenu reste de niveau PG-13. Les demandes explicites sont poliment refusées.
• Si une réponse vous semble inappropriée, appuyez longuement dessus et choisissez « Report this reply » (Signaler cette réponse). Les signalements sont enregistrés sur votre appareil, et c'est vous qui décidez de nous en envoyer un par courriel.
• Si vous mentionnez le suicide ou l'automutilation, l'application met la conversation en pause et affiche des lignes de crise que vous pouvez appeler ou texter, comme le 988 aux États-Unis et le 9-8-8 au Canada.
• Pour les 18 ans et plus. Les robots conversationnels de compagnie peuvent ne pas convenir à certains mineurs.

DES AUTORISATIONS SEULEMENT AU BESOIN
• Notifications et alarmes : pour que les rappels arrivent à l'heure.
• Micro : seulement pour parler à votre compagnon.
• Internet : seulement pour télécharger le modèle d'IA quand vous le demandez.
Vous pouvez refuser chacune de ces autorisations et continuer à clavarder par écrit.

Des questions ou des commentaires? Écrivez-nous par courriel à {{contact_email}}. Politique de confidentialité : {{privacy_url}}.
```

## Comptage

Méthode : les blocs ci-dessus sont extraits de ce fichier tels quels (sans le saut de ligne final) et comptés avec Python `len()` (points de code) et en unités UTF-16. Tous les caractères sont dans le plan multilingue de base, donc les deux méthodes donnent le même nombre. Chaque saut de ligne compte pour 1. La façon exacte dont Play compte « • » et les sauts de ligne n'est pas documentée **[UNVERIFIED]**.

```python
import re
blocks = re.findall(r"```\n(.*?)\n```", open("docs/fr/LISTING.md", encoding="utf-8").read(), re.S)
for b in blocks[:2]:
    print(len(b), len(b.encode("utf-16-le")) // 2)
```

Résultat (2026-10-30) :

| Texte | Caractères | Limite | Marge |
|---|---|---|---|
| Description courte | 80 | 80 | 0 |
| Variante courte | 74 | 80 | 6 |
| Description complète | 3683 | 4 000 | 317 |

Les espaces réservés comptent tels qu'écrits : `{{app_name}}` (12), `{{contact_email}}` (17), `{{privacy_url}}` (15). La longueur finale change de (nom − 12) + (courriel − 17) + (URL − 15).

## Points à vérifier

- **Langue de l'application :** l'application n'est pas traduite ; seule la carte de crise existe en français (`app/src/main/res/values-fr/strings_crisis.xml`). Le libellé « Report this reply » reste donc en anglais, avec sa traduction entre parenthèses. Une fiche en français pour une interface en anglais pourrait décevoir des utilisateurs ; à décider par Ko **[UNVERIFIED: aucune règle Play trouvée à ce sujet]**.
- **Tutoiement :** cette fiche vouvoie, alors que la carte de crise de l'application tutoie (« Si tu es en danger immédiat… »). À harmoniser lors de la révision.
- **Fidèle à l'anglais, y compris ses écarts :** « Maintenez le bouton de parole enfoncé » traduit « Hold the talk button » ; dans la conversation, le bouton **Mic** fonctionne par toucher puis **Done** (LISTING.md §1.1). L'historique conservé, le modèle sur l'appareil et son téléchargement sont **[PLANNED v1 – not in current build]** (LISTING.md §1.1).
- **Âge :** « Pour les 18 ans et plus » suit l'anglais et la barrière d'âge actuelle ; Ko a choisi 13+ pour Play. [KO DECISION: audience 13+ or 18+, C1] (CONFLICT, STORE.md §6.7a).
