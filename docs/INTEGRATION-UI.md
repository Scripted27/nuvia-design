# Intégration interface TV — signatures exactes (NUV-PIS-003)

Pour les applications clientes TV. Signatures copiées des sources à la tête de
cette PR ; exemple compilable : `demo-tv/.../DialogIntegrationExample.kt`
et `TvComponentsPreview.kt`, compilés en CI avec la démo.

## Imports

```kotlin
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.EngineFocusTokens
import io.nuvia.design.core.ThemeAppearanceTokens
import io.nuvia.design.core.ThemeMode
import io.nuvia.design.ui.EngineBadge
import io.nuvia.design.ui.EngineButton
import io.nuvia.design.ui.EngineCard
import io.nuvia.design.ui.EngineDialog
import io.nuvia.design.ui.EngineDialogInitialFocus
import io.nuvia.design.ui.EngineEmptyState
import io.nuvia.design.ui.EngineErrorState
import io.nuvia.design.ui.EngineGrid
import io.nuvia.design.ui.EngineLoadingState
import io.nuvia.design.ui.EngineRow
import io.nuvia.design.ui.EngineSelectionSetting
import io.nuvia.design.ui.EngineSliderSetting
import io.nuvia.design.ui.EngineSwitchSetting
import io.nuvia.design.ui.EngineTheme
import io.nuvia.design.ui.EngineThemePreview
import io.nuvia.design.ui.EngineUnavailableState
```

## Signatures

```kotlin
@Composable fun EngineTheme(tokens: DesignTokens, visualTokens: VisualTokens = VisualTokens(),
    colorScheme: ColorScheme? = null, appearance: ThemeAppearanceTokens = ThemeAppearanceTokens(),
    typographyCustomization: TypographyCustomizationTokens = TypographyCustomizationTokens(),
    content: @Composable () -> Unit)

data class EngineFocusTokens(focusedScale: Float = 1.06f, borderWidthDp: Float = 3f,
    cornerRadiusDp: Float = 16f, animationDurationMs: Int = 150,
    requestInitialFocus: Boolean = false)

@Composable fun EngineCard(title: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    subtitle: String? = null, badge: String? = null, enabled: Boolean = true,
    selected: Boolean = false, width: Dp = 220.dp, artworkHeight: Dp = 124.dp,
    focusTokens: EngineFocusTokens = EngineFocusTokens(),
    artwork: @Composable BoxScope.() -> Unit = {})
@Composable fun EngineRow(modifier: Modifier = Modifier, title: String? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp),
    itemSpacing: Dp = 16.dp, content: LazyListScope.() -> Unit)
@Composable fun EngineGrid(columns: Int, modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(24.dp), itemSpacing: Dp = 16.dp,
    content: LazyGridScope.() -> Unit)
@Composable fun EngineButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, selected: Boolean = false,
    focusTokens: EngineFocusTokens = EngineFocusTokens())
@Composable fun EngineBadge(text: String, modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary)

@Composable fun EngineLoadingState(title: String = "Chargement…", message: String? = null,
    modifier: Modifier = Modifier)
@Composable fun EngineEmptyState(title: String, message: String? = null,
    modifier: Modifier = Modifier, actionLabel: String? = null,
    onAction: (() -> Unit)? = null)
@Composable fun EngineErrorState(title: String, message: String? = null,
    modifier: Modifier = Modifier, retryLabel: String = "Réessayer",
    onRetry: (() -> Unit)? = null)
@Composable fun EngineUnavailableState(title: String, message: String? = null,
    modifier: Modifier = Modifier)

@Composable fun EngineSliderSetting(label: String, value: Float,
    onValueChange: (Float) -> Unit, modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f, steps: Int = 0,
    enabled: Boolean = true, valueLabel: String? = null)
@Composable fun EngineSwitchSetting(label: String, checked: Boolean,
    onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, description: String? = null)
@Composable fun <T> EngineSelectionSetting(label: String, options: List<T>, selected: T,
    optionLabel: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, focusTokens: EngineFocusTokens = EngineFocusTokens())
@Composable fun EngineThemePreview(appearance: ThemeAppearanceTokens,
    modifier: Modifier = Modifier, title: String = "Aperçu du thème",
    sampleText: String = "Texte d'exemple")

enum class EngineDialogInitialFocus { PRIMARY, SECONDARY }
@Composable fun EngineDialog(title: String, primaryLabel: String, onPrimary: () -> Unit,
    onDismiss: () -> Unit, modifier: Modifier = Modifier,
    secondaryLabel: String? = null, onSecondary: (() -> Unit)? = null,
    initialFocus: EngineDialogInitialFocus = EngineDialogInitialFocus.PRIMARY,
    dismissOnBackPress: Boolean = true, dismissOnClickOutside: Boolean = true,
    focusTokens: EngineFocusTokens = EngineFocusTokens(),
    restoreFocusRequester: FocusRequester? = null,
    content: @Composable () -> Unit = {})
```

## Restauration de focus

- Écran : un seul `requestInitialFocus = true`, sur le premier élément.
- Retour d'écran : conserver le `FocusRequester` de l'élément d'origine
  côté client et le redemander à la recomposition ; les rangées/grilles
  paresseuses restaurent leur défilement si l'état est hissé par le client.
- Dialogue : passer `restoreFocusRequester` de l'ouvreur ; le moteur
  rend le focus à la fermeture, Back appelle `onDismiss`.

## Limites et alternatives

- Pas de recherche/clavier/profil moteur : métier client (arbitrage).
- Hero : utiliser la surcharge état ; renommage proposé dans
  `docs/AUDIT-HERO-BANNER.md`, signatures inchangées pour l'instant.
- Vrai flou d'arrière-plan non garanti : repli opaque, ne pas le promettre.
- Distribution : build composite à SHA exact, voir `docs/DISTRIBUTION.md`.
- Validation boîtier réel : 0 % ; les tests instrumentés CI sont sur
  émulateur TV API 36, pas une mesure MiBox.

## NUV-PIS-004 — média générique et Hero renommé

Voir `docs/MEDIA-ADAPTATIF.md` : imports, signatures exactes
`EngineMediaFrame` (slot Compose et slot AndroidView hôte), états
`EngineMediaState` pilotés par l'hôte, `HeroBannerState` /
`HeroBannerGallery` (anciennes façades `HeroBanner` dépréciées WARNING),
exemple compilable `demo-tv/.../MediaIntegrationExample.kt`.

## NUV-PIS-005 — moteur premium

Voir `docs/MOTEUR-PREMIUM.md` : imports et signatures exactes
`EngineMaterialSurface`, `EngineBackdrop` (slot hôte, aucun média chargé
par le moteur), `EngineFocusFrame`, `EngineAnimatedVisibility`, profils
REDUCED/BALANCED/ENRICHED/CUSTOM via le nouveau paramètre `renderProfile`
de `EngineTheme`, `HeroBannerGallery(colors = HeroColorTokens())`.
Exemple compilable multi-configurations :
`demo-tv/.../PremiumShowcaseExample.kt`. Replis honnêtes : sans flou
réel, matériau translucide puis solide, jamais un backdrop blur promis.
