# API publiques Nuvia Design — inventaire NUV-PIS-001

État inventorié sur `fix/standalone-engine-ci` au commit
`b19ebd08007804ae26974611af8cb16e56594d8d` (tête PR #4), avant la correction
`demo-tv` de cette mission. Aucune API n'a été ajoutée, retirée ou modifiée
par cette mission ; seule une correction d'appel Android dans une démo et la
documentation sont proposées.

Modules : `:engine-core` (Kotlin/JVM pur, package `io.nuvia.design.core`,
19 fichiers, 2 365 lignes), `:engine-ui` (Android/Compose, package
`io.nuvia.design.ui`, 8 fichiers, 1 709 lignes), démos `:demo-android` et
`:demo-tv`. Groupe Gradle racine `io.nuvia` ; aucune publication Maven/AAR
n'existe encore dans le dépôt : l'intégration actuelle est par modules
Gradle du même dépôt.

## engine-core — thèmes et tokens

- `ThemeMode` (SYSTEM/LIGHT/DARK), `IconShape`, `IconTokens`, `MenuTokens`,
  `DesignTokens` (`DesignTokens.kt`).
- `ColorPaletteTokens`, `ColorPalettes`, `SpacingTokens`, `TypographyTokens`,
  `ComponentTokens`, `VisualTokens` (`VisualTokens.kt`).
- Six réglages continus `ThemeAppearanceTokens` : `blurRadiusDp` 0..100,
  `materialOpacity` 0..1, `lightDarkBalance` 0..1, `brightness` -1..1,
  `contrast` 0..2, `colorIntensity` 0..2 ; `AdjustedThemeColor`,
  `ThemeAppearanceTokens.applyToColor(argb)` applique les réglages à toute
  couleur ARGB fournie par l'appelant.
- `FontFamilyOption`, `FontFamilyCatalog`, `TypographyCustomizationTokens`,
  `contrastRatio()`, `resolveAccessibleTextColor()`
  (`TypographyCustomizationTokens.kt`).
- Présentation : `TabBarPlacement`, `TabPresentationTokens`, `MenuPlacement`,
  `MenuBackdropMode` (IMAGE_VISIBLE/BLURRED_PREVIEW/OPAQUE),
  `MenuPresentationTokens`, `ResolvedMenuPresentation`,
  `MenuPresentationTokens.resolve(hasBackdropRenderer)`,
  `compositePresentationColor()`, `AccessibleMenuColors`,
  `MenuPresentationTokens.resolveAccessibleColors(finalOpaqueBackgroundArgb)`.
- Effets : `EffectFallback` (SOLID_SURFACE/TRANSLUCENT_TINT),
  `SurfaceEffectSpec`, `RenderCapabilities`, `ResolvedSurfaceEffects`,
  `SurfaceEffectSpec.resolve(capabilities)`.
- Mouvement : `AnimationTokens`, `HardwareProfile`
  (`AdaptiveMotionTokens.kt`).

## engine-core — focus, navigation, viewport

- `TabFocusPolicy` (dont FOCUS_SELECT : le focus sélectionne, OK reste aux
  actions de contenu), `TabNavigationState`, `TabNavigationEntry`,
  `TabNavigationEvent`, deux surcharges `reduceTabNavigation(...)`.
- `TabViewportState`, `TabViewportMemory(maxTabs = 5)` : mémoire LRU de
  l'item focalisé et du premier index visible par onglet.
- `NavigationDirection`, `PrefetchBudget`, `planAdjacentPrefetch(...)`.

## engine-core — Hero, images, préchargement

- Hero : `HeroArtwork`, `HeroMetadata`, `HeroAction`, `HeroItem`,
  `HeroContentState` (Loading/Ready/PartiallyReady/…), `HeroVisualState`,
  `HeroMotionTokens` (rotation 8 000 ms, crossfade 700 ms par défaut),
  `HeroRotationSnapshot`, `HeroRotationMachine`, `HeroScrollPolicy`,
  `HeroParallaxPolicy`, `HeroSourceCloseReason`, `HeroSourceMetrics`,
  `HeroPipelineMetrics`, `HeroContentPolicy`, `HeroSourceStrategy`,
  `HeroInteractionState`, `HeroSourceRequest`, `HeroSourceCancellation`,
  `HeroSource`, `HeroSourcePipeline`, `HeroPipelineResult`,
  `HeroMemoryBudget` (défauts 24 Mio / 8 entrées, valeurs de contrat à
  calibrer par mesure, pas des plafonds produit).
- Images : `ImageLoadPriority`, `ImageScaleMode`, `ImageNetworkPolicy`,
  `ImageCachePolicy`, `ImageCacheKey`, `ImageLoadRequest`,
  `ImageLoadResult`, `ImageLoader<T>`, `ImageMemoryBudget`.
- Préchargement : `PrefetchState`, `PrefetchLoadResult`,
  `PrefetchCancellation`, `PrefetchCancelledException`, `PrefetchLoader`,
  `PrefetchHandle`, `PrefetchCoordinator`.

## engine-core — capacités physiques et diagnostic

- `CapabilityStatus`, `PlatformClassification`, `PhysicalDeviceKind`,
  `PhysicalDeviceSelection`, `PhysicalDeviceDetection`, `DeviceCapability`,
  `CapabilityEvidenceSource`, `CapabilityEvidenceScope`, `CapabilityEvidence`,
  `CapabilityAssessment`, `PlatformAssessment`, `CapabilityOverride`,
  `PlatformOverride`, `DeviceCapabilityProfile`.
- `CapabilityUiDisposition`, `DeviceCapabilityUiPolicy.control(...)`.
- `DeviceDiagnosticToken`, `DiagnosticTvInput`, `TvInputDiagnosticCatalog`,
  `DeviceDiagnosticReport`, `DeviceBootstrapGate`.
- `DisplayConnection`, `DeviceSignalBoundary`, `DeviceSignalProvenance`,
  `DisplayConnectionHint`, `PhysicalSelectionRecord`.
- `CapabilityTopologyDomain`, `CapabilityTopologyEvent`,
  `CapabilityObservationCache` (tickets d'observation générationnels).

## engine-ui — composants Compose

- `EngineTheme(tokens, visualTokens, colorScheme, appearance,
  typographyCustomization, content)`, `EngineText(...)`,
  `EngineTab(id, label, enabled)`, `EngineTabBarColors`,
  `EngineTabBarDefaults`, `EngineTabBar(tabs, navigation,
  onNavigationChange, policy, …)`, `EnginePanel(tokens, …)`.
- Deux surcharges `HeroBanner` : `HeroBanner(state: HeroContentState, …,
  artworkContent)` dans `HeroBanner.kt` et `HeroBanner(items, artwork:
  Map<String, Painter>, …)` dans `EngineComponents.kt`. Même nom, contrats
  différents : risque de confusion à arbitrer par l'architecte.
- `EngineBackdropMenuDialog(...)`, `EngineMenuContrastText(...)`,
  `EngineCustomizationPanel(...)`, `EngineTabPresentationSurface(...)`,
  `EngineMenuPresentationSurface(...)`, `EngineBlurredBackdropPreview(...)`.
- Images Android : `AndroidBitmapImageLoader`, `AndroidImagePipeline(context,
  imageBudget, connectTimeoutMs = 5 000, readTimeoutMs = 10 000)` avec
  `request(key, networkPolicy): PrefetchHandle<Bitmap>` et `close()`.
  `ImageDecodeSizing.kt` ne déclare que des fonctions internes.

## API manquantes pour un client TV complet (attentes interface cliente)

Constat d'inventaire, pas une promesse de livraison :

1. Aucun composant carte/grille/rangée (cards, rows, rails) ni focus
   d'item avec échelle/anneau paramétrables : seul l'onglet a un composant.
2. Aucun contrôle de réglages générique (slider, toggle, liste de choix,
   sélecteur de couleur/police) hors `EngineCustomizationPanel` monolithique.
3. Aucun composant recherche/clavier, profil/avatar, badge, bouton d'action
   générique, dialogue de confirmation, état vide/erreur/chargement hors Hero.
4. Aucun vrai backdrop blur inter-fenêtres exposé comme contrat vérifié :
   `BLURRED_PREVIEW` retombe en `OPAQUE` sans renderer ; le flou de panneau
   ne doit pas être présenté comme backdrop blur.
5. Aucune publication AAR/Maven versionnée ni politique de compatibilité
   binaire/source : intégration par modules du même dépôt uniquement.
6. Aucun contrat de persistance des thèmes/personnalisations (créer, nommer,
   dupliquer, restaurer, réinitialiser) : les tokens sont des valeurs,
   le stockage reste au client.
7. Aucune API d'icônes d'applications ni de chargement d'icône par package ;
   `AndroidImagePipeline` charge des URI génériques.
8. Validation boîtier TV réel : 0 % à ce jour ; les mesures CI sont
   émulateur logiciel (SwiftShader), non représentatives du matériel.

## Frontière vérifiée

`tools/check-engine-independence.py` sur cette tête : statut `pass`,
0 finding ; `engine-core` sans dépendance, `engine-ui -> engine-core`,
démos -> `engine-core` + `engine-ui`. Aucune dépendance de code du moteur
vers Nuvia TV ni vers l'ancien dépôt supprimé. Restent des mentions
historiques documentaires et un outil d'audit (`tools/audit-nuvia-boundary.py`)
référençant l'ancien dépôt ; ils ne sont pas des dépendances de compilation
mais leur sort est à arbitrer (voir guide d'intégration).
