# Composants TV — fondation (NUV-PIS-002)

Contrats ajoutés sans modification des signatures publiques existantes.
Le client décide quoi afficher ; le moteur décide comment l'afficher.
Aucune dépendance vers une application cliente.

## Focus et navigation D-pad

`EngineFocusTokens` (engine-core) : échelle focus (défaut 1,06), largeur de
contour (3 dp), rayon de coin (16 dp), durée d'animation (150 ms, 0 =
mouvement réduit), demande de focus initial. Valeurs de départ à valider
par mesure sur boîtier réel, pas des garanties produit.

Chaque composant interactif : focus visible (échelle + contour couleur
primaire du thème), activation Entrée/centre D-pad et clic tactile,
description de contenu et rôle pour les services d'accessibilité, état
désactivé non focusable et visuellement atténué. Le contraste du texte suit
les couleurs du thème ; vérifier le contraste final composé (objectif
WCAG AA 4,5:1) sur le fond réel affiché.

## Composants

| Composant | Rôle | D-pad |
| --- | --- | --- |
| `EngineCard` | carte titre/sous-titre/badge/artwork fourni par l'hôte | focus + centre |
| `EngineRow` | rangée horizontale paresseuse, titre optionnel | flèches entre cartes |
| `EngineGrid` | grille verticale paresseuse, colonnes fixes | flèches entre cartes |
| `EngineBadge` | étiquette courte non interactive | — |
| `EngineButton` | action, état sélectionné optionnel | focus + centre |

## États de contenu

`EngineLoadingState` (indicateur + texte), `EngineEmptyState`,
`EngineErrorState` (action réessayer focusable), `EngineUnavailableState`.
`EngineContentStateKind` énumère LOADING/EMPTY/ERROR/UNAVAILABLE.

## Réglages génériques

- `EngineSliderSetting` : libellé, valeur, plage, pas, libellé de valeur ;
  le slider Material est focusable, gauche/droite ajuste.
- `EngineSwitchSetting` : libellé, description, interrupteur ; la ligne
  entière est activable.
- `EngineSelectionSetting<T>` : choix parmi options, sélection visible.
- `EngineThemePreview` : aperçu d'`ThemeAppearanceTokens` (opacité, flou
  annoncé en badge) sans prétendre à un vrai flou d'arrière-plan ;
  l'hôte décide persistance et application globale.

## Guide pour interface cliente (interface TV)

- Home : `EngineRow` + `EngineCard` (artwork hôte), états ci-dessus pour
  chargement/vide/erreur de chaque rangée.
- Apps : `EngineGrid` + `EngineCard`, badge pour les marqueurs.
- Settings : slider/switch/sélection + `EngineThemePreview` pour les six
  réglages d'apparence ; persistance côté client.
- Recherche, clavier, profil et organisation des écrans restent côté
  client (arbitrage architecte du 2027-01-01).
- Focus initial : `EngineFocusTokens(requestInitialFocus = true)` sur le
  premier élément seulement ; mémoire de position via
  `TabViewportMemory` pour les onglets.

## Limites connues

- Pas de test Compose instrumenté dans ce lot : tests unitaires du contrat
  focus et des états, previews demo-tv, compilation CI. Tests focus
  instrumentés et validation boîtier réel restent à faire.
- Animation d'échelle à mesurer sur matériel réel (budget image) ;
  durée 0 disponible pour capacités réduites.
