![Nuvia Design — moteur graphique Compose](docs/assets/nuvia-design.svg)

# Nuvia Design Engine

**Une bibliothèque Kotlin et Compose pour créer des interfaces Android qui fonctionnent au toucher comme à la télécommande.**

[Composants TV](docs/COMPOSANTS-TV.md) · [API publiques](docs/API-PUBLIQUES.md) · [Exemples](#exemples) · [Compilation](#compilation) · [Licence](LICENSE)

## Du premier écran au retour du focus

Une application TV doit indiquer où se trouve le focus, même après la fermeture d’un dialogue ou la disparition d’une source vidéo. Nuvia Design fournit les composants, les états visuels et les règles de navigation. L’application choisit le contenu et conserve la maîtrise des actions.

| Besoin | Point d’entrée |
| --- | --- |
| Définir les couleurs, la typographie et les comportements de focus | [Contrats Kotlin du moteur](engine-core/) |
| Composer une grille, une rangée ou un dialogue à la télécommande | [Bibliothèque Compose](engine-ui/) |
| Adapter les effets et les transitions au matériel | [Profils de rendu](docs/MOTEUR-PREMIUM.md) |
| Accueillir une surface vidéo fournie par le client | [Cadre média et états de lecture](docs/MEDIA-ADAPTATIF.md) |
| Gérer la reprise et la libération des ressources | [Cycle de vie du rendu](docs/RESILIENCE-CYCLE-DE-VIE.md) |

## Exemples

Les deux applications de démonstration consomment le même moteur. [Android](demo-android/) présente l’intégration mobile. [Android TV](demo-tv/) permet d’explorer les parcours D-pad.

- [Premier écran](demo-tv/src/main/kotlin/io/nuvia/design/tv/MinimalIntegrationExample.kt) — thème, onglets et bannière.
- [Dialogue](demo-tv/src/main/kotlin/io/nuvia/design/tv/DialogIntegrationExample.kt) — choix initial et retour au contrôle d’origine.
- [Média](demo-tv/src/main/kotlin/io/nuvia/design/tv/MediaIntegrationExample.kt) — affichage d’une surface pilotée par l’hôte.
- [Profils visuels](demo-tv/src/main/kotlin/io/nuvia/design/tv/PremiumShowcaseExample.kt) — comparaison des variantes de rendu.

## Compilation

À la racine du dépôt, avec JDK 17, Gradle 9.9.4, Python 3 et la plateforme Android 37.1 installés.

```sh
python3 tools/test-engine-independence.py
python3 tools/check-engine-independence.py --root .
gradle --no-daemon :engine-core:test :engine-ui:test
gradle --no-daemon :demo-android:assembleDebug :demo-tv:assembleDebug
```

Le [workflow de validation](.github/workflows/engine-core.yml) vérifie aussi la séparation entre le moteur et ses clients, construit la démo TV optimisée et exécute les parcours sur émulateurs Android 35 et Android TV 36. Les [mesures physiques](docs/physical-tv-validation.md) sont suivies séparément.

## Intégration dans une application

Le [guide UI](docs/INTEGRATION-UI.md) détaille les paramètres des composants. Le [guide de distribution](docs/DISTRIBUTION.md) décrit le build composite Gradle utilisé par [Nuvia TV](https://github.com/Scripted27/nuvia-tv). Le client épingle une révision du moteur afin de reproduire le même assemblage.

**Statut** · En développement. Aucune version Maven ou AAR officielle publiée.

[Architecture](docs/ARCHITECTURE.md) · [Feuille de route](docs/ROADMAP.md) · [Licence propriétaire](LICENSE) · [Composants tiers](NOTICE)
