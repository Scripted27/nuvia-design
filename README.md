# Nuvia Design Engine

Moteur UI générique, modulaire et réutilisable pour Android mobile et Android TV.

Le dépôt est le produit du moteur, pas une application cliente. Nuvia sera un consommateur de référence, au même titre qu'une application de démonstration indépendante.

## Objectifs V1

- Kotlin comme langage principal.
- Jetpack Compose pour l'UI Android ; composants Compose for TV et navigation au D-pad sur téléviseur.
- Tokens, thèmes, composants, typographie, icônes, animations et préférences configurables.
- Navigation TV par focus : le contenu d'un onglet peut changer dès que son onglet reçoit le focus, sans exiger OK.
- Préchargement prédictif borné (données, images et état UI), piloté par la mémoire et le contexte.
- Fonctionnement mesuré sur appareils modestes, avec une cible de validation incluant les box 1,5 Go.
- Aucune dépendance du moteur vers les écrans, ressources ou règles métier d'une application cliente.

## Documents

- [Architecture et frontières](docs/ARCHITECTURE.md)
- [Décisions d'architecture](docs/adr/0001-kotlin-compose-modular-engine.md)
- [Feuille de route et critères de validation](docs/ROADMAP.md)

## État du projet

Le dépôt démarre par la définition des contrats et des frontières. Le premier incrément est documentaire et architectural ; le code des modules sera ajouté après validation des contrats et de la matrice de compatibilité. Aucun écran Nuvia ne doit être copié dans ce dépôt.

## Règles de contribution

- Travail sur branches et pull requests ; pas de commit direct sur main.
- Une PR = un incrément cohérent et vérifiable.
- Pas de fusion sans CI verte et revue.
- Les versions d'outils et de bibliothèques doivent être épinglées et justifiées par une matrice de compatibilité vérifiée.
- Toute optimisation mémoire/performance doit être mesurée en build Release sur des cibles représentatives.
