# Guide d'intégration Nuvia Design — NUV-PIS-001

Destinataires : interface cliente (interface TV) et l'architecte. État de référence :
`fix/standalone-engine-ci` à `b19ebd08007804ae26974611af8cb16e56594d8d`
(PR #4, brouillon, base PR #3 `6658ddc`). Inventaire complet :
`docs/API-PUBLIQUES.md`. Exemple compilé avec la démo TV :
`demo-tv/src/main/kotlin/io/nuvia/design/tv/MinimalIntegrationExample.kt`.

## Principe

Le client décide quoi afficher ; le moteur décide comment l'afficher.
Aucune logique métier de launcher dans le moteur, aucune dépendance du
moteur vers le client. `engine-core` est Kotlin/JVM pur (aucun Android,
AndroidX ou Compose) ; `engine-ui` adapte les contrats en Compose ;
le client fournit contenu, artwork décodé et persistance.

Intégration actuelle : modules Gradle du même dépôt
(`implementation(project(":engine-core"))`,
`implementation(project(":engine-ui"))`). Aucune publication AAR/Maven
versionnée n'existe encore : le mode de distribution entre dépôts est un
arbitrage architecte, pas un acquis.

## Thèmes et design tokens

- Point d'entrée Compose : `EngineTheme(tokens = DesignTokens(themeMode),
  visualTokens, appearance, typographyCustomization) { … }`.
- Six réglages continus `ThemeAppearanceTokens` (flou, opacité matière,
  équilibre clair/sombre, luminosité, contraste, intensité couleurs)
  s'appliquent à toute couleur via `applyToColor(argb)` : ne pas coder de
  rôle d'accent unique en dur côté client.
- Typographie : `TypographyCustomizationTokens` + `FontFamilyCatalog` ;
  vérifier le contraste sur la couleur finale composée
  (`resolveAccessibleTextColor`, `resolveAccessibleColors`), jamais sur
  une couleur intermédiaire.
- La persistance des thèmes (créer/nommer/dupliquer/restaurer) n'existe
  pas dans le moteur : le client stocke les valeurs de tokens.

## Composants

Disponibles : `EngineTabBar`, `EnginePanel`, `EngineText`, `HeroBanner`
(deux surcharges, voir inventaire), `EngineBackdropMenuDialog`,
`EngineCustomizationPanel`, surfaces de présentation onglet/menu.
Manquants pour home/apps/settings : cartes/grilles/rangées, contrôles de
réglages génériques, recherche, profil, états vide/erreur hors Hero.
Ne pas recréer ces manques côté client sans arbitrage : ils relèvent du
moteur ou d'une décision explicite de périmètre.

## Focus et D-pad

- `TabFocusPolicy.FOCUS_SELECT` : le focus D-pad sélectionne l'onglet,
  OK reste aux actions de contenu. État porté par `TabNavigationState`,
  transitions par `reduceTabNavigation`.
- `EngineTabBar(..., requestInitialFocus = true)` pour le focus initial ;
  conserver `TabViewportMemory` par onglet pour restaurer item focalisé
  et premier index visible au retour.
- Le focus d'item (échelle, anneau, durée) n'a pas encore de composant
  moteur : toute valeur client doit être mesurée sur boîtier réel avant
  d'être figée en token.

## Animations et transitions

`AnimationTokens` (transition écran 220 ms, focus 120 ms par défaut),
`HeroMotionTokens` (rotation 8 000 ms, crossfade 700 ms),
`HeroScrollPolicy` / `HeroParallaxPolicy` pour l'atténuation au scroll.
Ces défauts sont des valeurs de départ à valider par mesure frame sur
matériel réel, pas des garanties de fluidité.

## Images et ressources

- Contrat : `ImageCacheKey(uri, targetWidthPx, targetHeightPx, …)`,
  `ImageLoadRequest`, `ImageLoader<T>`, politiques réseau/cache/priorité.
- Android : `AndroidImagePipeline(context).request(key, networkPolicy)`
  rend un `PrefetchHandle<Bitmap>` ; fermer le pipeline avec le cycle de
  vie de l'hôte (`close()`).
- Mémoire décodée d'une image RGBA : largeur × hauteur × 4 octets.
  Dimensionner les demandes à la taille d'affichage réelle ; les budgets
  par défaut (24 Mio / 8 entrées) sont des valeurs de contrat à calibrer
  sur espace libre et pression mémoire réels de l'appareil, sans plafond
  produit inventé.
- Préchargement adjacent : `planAdjacentPrefetch` + `PrefetchCoordinator`
  (annulable, borné par `PrefetchBudget`).

## Effets et replis

- `SurfaceEffectSpec.resolve(RenderCapabilities)` rend l'effet effectif et
  son repli (`SOLID_SURFACE` / `TRANSLUCENT_TINT`).
- `MenuPresentationTokens.resolve(hasBackdropRenderer)` : sans renderer
  d'arrière-plan, `BLURRED_PREVIEW` retombe en `OPAQUE`. Ne jamais
  présenter un flou de panneau comme un vrai backdrop blur.
- Le vrai backdrop blur inter-fenêtres n'est pas un contrat vérifié sur
  boîtier réel à ce jour.

## Capacités physiques

- Ne jamais déduire une capacité d'un seul indice : `CapabilityAssessment`
  porte statut + preuve (`CapabilityEvidence` source/portée/date).
  `UNKNOWN` est un état normal, pas un échec.
- `DeviceCapabilityProfile` + `DeviceCapabilityUiPolicy.control(...)`
  décident de l'affichage d'un contrôle (disponible, explication
  d'indisponibilité, masqué) sans logique métier client.
- Diagnostic local : `DeviceDiagnosticReport` / `DeviceBootstrapGate` ;
  une entrée TV énumérée n'est ni lisible ni autorisée, un HOME résolu
  n'est pas une touche livrée.
- Les observateurs Android vivent dans les démos
  (`HostCapabilityObserver`) : un client réel doit fournir les siens ou
  demander leur promotion en API moteur à l'architecte.

## Performances

- Budget frame 60 Hz : 16,67 ms ; à mesurer sur boîtier réel (frame
  p50/p90/p95/p99, jank, latence D-pad, PSS/RSS, démarrage froid/chaud,
  coût du flou, hits/misses cache, espace libre réel, crashs/ANR/pertes
  de focus). Les chiffres CI actuels sont émulateur logiciel SwiftShader :
  ils prouvent compilation et démarrage, pas la fluidité matérielle.
- Validation boîtier TV réel du moteur : 0 % à ce jour.

## Exemple minimal

`MinimalIntegrationExample.kt` (démo TV) compose `EngineTheme`,
`EngineTabBar` en `FOCUS_SELECT` et `HeroBanner(state, artworkContent)`
avec un artwork fourni par l'hôte. Il compile avec `:demo-tv` en CI et ne
référence aucun package client.

## Limites et arbitrages demandés à l'architecte

1. Distribution entre dépôts : AAR/Maven versionnés ou modules partagés ;
   politique de compatibilité des contrats publics.
2. Deux surcharges `HeroBanner` homonymes : renommer ou déprécier l'une.
3. Composants manquants home/apps/settings (cartes, rangées, contrôles) :
   périmètre moteur ou client.
4. Promotion des observateurs de capacités des démos en API moteur.
5. Sort des mentions et de l'outil d'audit référençant l'ancien dépôt
   supprimé (`tools/audit-nuvia-boundary.py`, docs d'audit historiques) :
   aucune dépendance de compilation, mais référence documentaire restante.
6. Ordre de fusion de la pile PR #2 → PR #3 → PR #4 → cette PR :
   aucune fusion sans l'autorité finale.
