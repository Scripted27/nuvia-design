# Audit HeroBanner / Gallery (NUV-PIS-003)

Audit de cohérence, aucune signature publique modifiée dans ce lot.
Évolution compatible proposée à l'architecte avant tout changement.

## Les deux surcharges homonymes

| | `HeroBanner(state: HeroContentState, …)` | `HeroBanner(items: List<HeroItem>, artwork: Map<String, Painter>, …)` |
| --- | --- | --- |
| Fichier | `engine-ui/.../HeroBanner.kt` | `engine-ui/.../EngineComponents.kt` |
| Entrée | état complet (Loading/Ready/PartiallyReady/Empty/Offline/Failed/Cancelled) | collection d'items + painters déjà décodés |
| Artwork | callback `artworkContent(artwork, modifier)`, décodage hôte | `Painter` fournis, `Image` interne |
| Rotation | `HeroMotionTokens` (intervalle, crossfade, reduceMotion), cycle de vie STARTED | paramètres bruts `rotationIntervalMillis`, `crossfadeMillis`, `isActive` |
| Actions | `onAction(item, action)`, actions désactivées masquées | `onAction(action)`, `onActionFocusChanged` en plus |
| États vides | messages intégrés par état | interdit : `require(items.isNotEmpty())` |
| Hauteur | libre (modifier hôte) | fixe 520 dp |
| Couleurs | constantes sombres codées en dur | constantes + `MaterialTheme` pour les actions |

## Consommateurs réels (recherche dans les deux démos et les tests)

- Surcharge état : `demo-tv` (`TvDemoActivity`, `MinimalIntegrationExample`).
- Surcharge collection : aucun consommateur applicatif ; seuls
  `validateHeroBannerConfiguration` et ses tests unitaires la couvrent.
- Aucun consommateur ne dépend des deux à la fois.

## Divergences à résorber

1. Même nom, contrats incompatibles : ambiguïté à l'import et en revue.
2. Rotation/crossfade exprimés deux fois (tokens vs paramètres bruts),
   reduceMotion seulement côté état.
3. Actions : signature de rappel différente, focus rapporté d'un seul côté.
4. Couleurs codées en dur des deux côtés, hors tokens de thème ; le
   contraste final sur artwork réel n'est garanti par aucun des deux.
5. Hauteur fixe 520 dp côté collection, incompatible 720p sans adaptation.

## Évolution compatible proposée (arbitrage architecte)

1. Ajouter `HeroBannerState(...)` = délégation exacte de la surcharge état,
   et `HeroBannerGallery(...)` = délégation exacte de la surcharge
   collection. Aucun comportement changé.
2. Marquer les deux `HeroBanner` `@Deprecated` avec `ReplaceWith` vers le
   nouveau nom correspondant, niveau WARNING d'abord.
3. Migrer les démos, laisser une version de transition, puis retirer les
   façades seulement après accord architecte et propriétaire.
4. Dans un lot séparé : tokens de couleur Hero, hauteur paramétrable,
   `HeroMotionTokens` partagé, rappel d'action unifié `(item, action)`.

Aucune réécriture dans NUV-PIS-003 : la proposition attend l'arbitrage.
