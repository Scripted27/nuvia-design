# Nuvia Design Engine

Moteur d'interface indépendant pour Android et Android TV, développé en Kotlin et Jetpack Compose.

**État : version de développement, intégration composite uniquement.** Aucun artefact Maven ou AAR officiel publié.

## Modules

| Module | Responsabilité |
| --- | --- |
| `engine-core` | Contrats Kotlin purs, tokens, capacités, focus, politiques de ressources |
| `engine-ui` | Composants Compose, thèmes, surfaces, focus TV, cadre média, cycle de vie du rendu |
| `demo-android` | Application de démonstration autonome mobile |
| `demo-tv` | Application de démonstration autonome TV et parcours D-pad |

L'application cliente possède ses données, ses services système, ses sources vidéo et ses permissions. Le moteur ne dépend d'aucune application cliente. Les effets visuels ont des replis adaptés aux capacités disponibles.

## Compilation et vérification

JDK 17, Gradle 9.9.4, SDK Android 37.1 (minSdk 24 pour le moteur UI). Se référer au [workflow CI](.github/workflows/engine-core.yml) pour la configuration complète.

```sh
python3 tools/test-engine-independence.py
python3 tools/check-engine-independence.py --root .
gradle --no-daemon :engine-core:test :engine-ui:test :demo-android:assembleDebug :demo-tv:assembleDebug
```

La CI comprend des preuves de compilation et des parcours sur émulateurs Android et Android TV. Ces résultats ne prouvent pas les performances sur un téléviseur physique.

## Intégration cliente

Utiliser un build composite Gradle, avec les deux dépôts à des révisions exactes. Ne pas copier le moteur dans le client.

- [Architecture](docs/ARCHITECTURE.md)
- [API publiques](docs/API-PUBLIQUES.md)
- [Guide d'intégration UI](docs/INTEGRATION-UI.md)
- [Guide du client Nuvia TV](docs/GUIDE-INTEGRATION-NUVIA-TV.md)
- [Distribution](docs/DISTRIBUTION.md) et [feuille de route](docs/ROADMAP.md)
- [Qualification de l'intégration](docs/QUALIFICATION-INTEGRATION.md)

## Contribution

Une branche et une PR par incrément cohérent, revue et tests sur SHA exact avant fusion. Les mesures de performance précisent l'appareil, le build et les conditions. La licence de distribution reste à confirmer par le propriétaire du projet ; aucune publication n'est implicite.
