# Composants multimédias génériques et adaptation (NUV-PIS-004)

Le moteur fournit le cadre, le focus, les tokens et la présentation des
états. L'hôte fournit la surface et pilote l'état. Aucun lecteur, aucune
dépendance Media3, aucune connaissance de source TV, de chaîne,
d'application ou de mise à jour dans le moteur.

## Imports (interface cliente)

```kotlin
import io.nuvia.design.core.EngineAspectRatio
import io.nuvia.design.core.EngineMediaState
import io.nuvia.design.core.EngineMediaSurfaceKind
import io.nuvia.design.core.EngineMediaTokens
import io.nuvia.design.core.HeroColorTokens
import io.nuvia.design.ui.EngineMediaFrame
import io.nuvia.design.ui.HeroBannerGallery
import io.nuvia.design.ui.HeroBannerState
```

## Signatures exactes

```kotlin
@Composable
fun EngineMediaFrame(
    state: EngineMediaState,
    contentDescription: String,
    modifier: Modifier = Modifier,
    aspectRatio: EngineAspectRatio? = EngineAspectRatio.WIDESCREEN_16_9,
    surfaceKind: EngineMediaSurfaceKind = EngineMediaSurfaceKind.COMPOSE,
    focusable: Boolean = true,
    enabled: Boolean = true,
    requestInitialFocus: Boolean = false,
    tokens: EngineMediaTokens = EngineMediaTokens(),
    stateMessage: String? = null,
    onActivate: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
)

@Composable
fun <T : View> EngineMediaFrame(
    state: EngineMediaState,
    contentDescription: String,
    factory: (Context) -> T,
    modifier: Modifier = Modifier,
    aspectRatio: EngineAspectRatio? = EngineAspectRatio.WIDESCREEN_16_9,
    surfaceKind: EngineMediaSurfaceKind = EngineMediaSurfaceKind.ANDROID_VIEW,
    focusable: Boolean = true,
    enabled: Boolean = true,
    requestInitialFocus: Boolean = false,
    tokens: EngineMediaTokens = EngineMediaTokens(),
    stateMessage: String? = null,
    onActivate: (() -> Unit)? = null,
    update: (T) -> Unit = {},
)
```

Exemple compilable : `demo-tv/.../MediaIntegrationExample.kt` (slot
SurfaceView hôte + variante slot Compose, état piloté par l'hôte).

## États pilotés par l'hôte

`IDLE, LOADING, PRESENTING, PAUSED, BUFFERING, ERROR, UNAVAILABLE`.
L'hôte mappe ses callbacks (préparation, lecture, pause, erreur) sur ces
états ; le moteur affiche progression, badge pause ou message, sans
capturer le focus. `stateMessage` remplace le libellé par défaut.

## Focus et surfaces (frontière couche plateforme)

- Le cadre est un seul arrêt D-pad quand `focusable = true` : échelle +
  contour depuis `EngineMediaTokens`, Entrée/centre active une fois par
  relâchement, clic tactile conservé, description et rôle accessibles.
- `focusable = false` : le cadre ne prend pas le focus, l'hôte garde la
  main (utile plein écran).
- Compose : clipping coins arrondis effectif. TextureView : composée
  comme une vue normale, clipping effectif. SurfaceView : surface
  séparée, ses règles de composition priment ; les coins arrondis
  Compose peuvent ne pas clipper la surface selon la version plateforme,
  à valider sur appareil réel. Superposition : les overlays Compose se
  dessinent au-dessus, sauf surfaces protégées dont la plateforme décide.
- Surfaces protégées : le moteur ne capture, ne copie et ne contourne
  rien ; HDCP/DRM restent entièrement côté plateforme/hôte.
- TIF / TvView / sources TV : côté plateforme (couche plateforme). Le moteur ne
  reçoit qu'une `View` hôte et un état générique ; aucun code source TV
  dans le moteur.

## HeroBannerState / HeroBannerGallery

- `HeroBannerState(state: HeroContentState, …)` : hero piloté par état.
- `HeroBannerGallery(items, artwork, …, height: Dp? = null)` : hero
  collection ; hauteur adaptative `adaptiveHeroHeightDp` (62 % de la
  hauteur disponible, bornée 220–520 dp) au lieu des 520 dp fixes.
- Anciennes surcharges `HeroBanner` : façades de compatibilité
  `@Deprecated(level = WARNING)` avec `ReplaceWith`, une version de
  transition, retrait seulement après accord architecte/propriétaire.
- Couleurs : `HeroColorTokens` (ARGB) remplace progressivement les
  constantes codées en dur ; défauts identiques à l'existant.

## Adaptation

720p/1080p/4K logiques, densités, thèmes clair/sombre, textes longs
(troncature), D-pad et mouvement réduit (`EngineMediaTokens.reduceMotion`
= aucune animation ni échelle) sont couverts par les tests instrumentés
émulateur. Aucun seuil de qualité inventé : les valeurs sont des défauts
de présentation à confirmer par mesures appareil réel.

## Protocole de validation graphique MiBox (préparé, non exécuté)

Coordination moteur UI (moteur) / couche plateforme (plateforme, surfaces) / équipe qualité
(qualité, mesures). Aucune validation physique revendiquée sans mesures.

1. Prise MiBox selon besoin : annonce aux trois autres, accusés, une
   seule pilote, libération annoncée.
2. Noter modèle exact, version Android, SHA moteur et client testés,
   résolution/densité affichées, espace libre réel.
3. Parcours : focus D-pad complet (cadre média, hero, rangées, grille),
   activation unique, restauration après retour/dialogue.
4. Surfaces : slot Compose, TextureView, SurfaceView hôte ; vérifier
   clipping, superposition des overlays, reprise après suspension.
5. Mesures : démarrage froid/chaud, temps d'image p50/p90/p95/p99,
   saccades, latence D-pad, PSS/RSS, cache images, température, crashs,
   ANR, pertes de focus ; captures à l'appui.
6. Comparer effets vs repli opaque, thèmes clair/sombre, mouvement
   réduit ; rapport chiffré avec conditions, jamais CI = appareil.
