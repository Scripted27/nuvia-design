# Moteur graphique premium et personnalisation avancée (NUV-PIS-005)

Extension du système de tokens existant, pas un second système de thèmes :
`VisualTokens`, `ThemeAppearanceTokens`, `EngineFocusTokens` et
`AnimationTokens` restent la base ; les contrats premium s'y branchent.

## Imports

```kotlin
import io.nuvia.design.core.EngineAdvancedFocusTokens
import io.nuvia.design.core.EngineBackdropKind
import io.nuvia.design.core.EngineBackdropTokens
import io.nuvia.design.core.EngineMaterialKind
import io.nuvia.design.core.EngineMaterialTokens
import io.nuvia.design.core.EngineRenderProfile
import io.nuvia.design.core.EngineRenderProfileTokens
import io.nuvia.design.core.EngineTransitionTokens
import io.nuvia.design.core.RenderCapabilities
import io.nuvia.design.core.adaptiveForegroundArgb
import io.nuvia.design.core.resolve
import io.nuvia.design.ui.EngineAnimatedVisibility
import io.nuvia.design.ui.EngineBackdrop
import io.nuvia.design.ui.EngineFocusFrame
import io.nuvia.design.ui.EngineMaterialSurface
import io.nuvia.design.ui.EnginePremium
import io.nuvia.design.ui.EngineTheme
import io.nuvia.design.ui.rememberEngineRenderCapabilities
```

## Signatures exactes

```kotlin
// engine-core
data class EngineMaterialTokens(
    val kind: EngineMaterialKind = GLASS, val opacity: Float = 0.72f,
    val blurRadiusDp: Float = 24f, val gradientIntensity: Float = 0.35f,
    val shadowElevationDp: Float = 12f, val luminousBorderWidthDp: Float = 1.5f,
    val luminousBorderAlpha: Float = 0.55f, val depthDp: Float = 8f,
    val adaptiveContrast: Boolean = true)
fun EngineMaterialTokens.resolve(capabilities: RenderCapabilities): ResolvedEngineMaterial
fun EngineMaterialTokens.Companion.fromAppearance(appearance: ThemeAppearanceTokens): EngineMaterialTokens

data class EngineBackdropTokens(
    val kind: EngineBackdropKind = GRADIENT, val scrimAlpha: Float = 0.45f,
    val gradientIntensity: Float = 0.5f, val material: EngineMaterialTokens = ...)

data class EngineAdvancedFocusTokens(
    val haloWidthDp: Float = 6f, val haloAlpha: Float = 0.45f,
    val outlineWidthDp: Float = 3f, val focusedScale: Float = 1.06f,
    val elevationDp: Float = 16f, val brightnessBoost: Float = 0.08f,
    val animationDurationMs: Int = 150,
    val focusedColorArgb: Long? = null, val unfocusedColorArgb: Long? = null,
    val intensity: Float = 1f)
fun EngineAdvancedFocusTokens.resolve(reduceMotion: Boolean): EngineAdvancedFocusTokens
fun EngineAdvancedFocusTokens.toEngineFocusTokens(requestInitialFocus: Boolean = false): EngineFocusTokens

enum class EngineRenderProfile { REDUCED, BALANCED, ENRICHED, CUSTOM }
data class EngineRenderProfileTokens(
    val profile: EngineRenderProfile = BALANCED,
    val material: EngineMaterialTokens = ..., val focus: EngineAdvancedFocusTokens = ...,
    val backdrop: EngineBackdropTokens = ..., val reduceMotion: Boolean = false)
fun EngineRenderProfileTokens.resolve(capabilities: RenderCapabilities): EngineRenderProfileTokens

data class EngineTransitionTokens(
    val kind: EngineTransitionKind = FADE_SLIDE, val durationMs: Int = 220,
    val slideFraction: Float = 0.04f, val scaleFrom: Float = 0.97f)
fun EngineTransitionTokens.resolve(reduceMotion: Boolean): EngineTransitionTokens
fun adaptiveForegroundArgb(backgroundArgb: Long, lightArgb: Long, darkArgb: Long): Long

// engine-ui
@Composable fun EngineTheme(
    tokens: DesignTokens, visualTokens: VisualTokens = ..., colorScheme: ColorScheme? = null,
    appearance: ThemeAppearanceTokens = ..., typographyCustomization: TypographyCustomizationTokens = ...,
    renderProfile: EngineRenderProfileTokens = EngineRenderProfileTokens(),
    content: @Composable () -> Unit)
@Composable fun EngineMaterialSurface(
    modifier: Modifier = Modifier, material: EngineMaterialTokens = profil courant,
    capabilities: RenderCapabilities = rememberEngineRenderCapabilities(),
    containerColor: Color = surface du thème, shape: Shape = RoundedCornerShape(24.dp),
    contentDescription: String? = null, content: @Composable BoxScope.() -> Unit)
@Composable fun EngineBackdrop(
    modifier: Modifier = Modifier, tokens: EngineBackdropTokens = profil courant,
    hostContent: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit)
@Composable fun EngineFocusFrame(
    focused: Boolean, modifier: Modifier = Modifier,
    tokens: EngineAdvancedFocusTokens = profil courant,
    shape: Shape = RoundedCornerShape(18.dp), content: @Composable BoxScope.() -> Unit)
@Composable fun EngineAnimatedVisibility(
    visible: Boolean, modifier: Modifier = Modifier,
    tokens: EngineTransitionTokens = résolu depuis le profil,
    content: @Composable () -> Unit)
@Composable fun EnginePremium.renderProfile(): EngineRenderProfileTokens
@Composable fun rememberEngineRenderCapabilities(): RenderCapabilities
```

## Règles et replis honnêtes

- Matériaux : translucidité, verre, flou demandé, dégradés, ombres,
  bordures lumineuses, profondeur, contraste adaptatif du contenu
  (`adaptiveForegroundArgb`, ratio WCAG existant). Le flou s'applique à la
  couche décorative de la surface, jamais présenté comme un vrai backdrop
  blur inter-fenêtres. Sans support (API < 31 ou capacité déclarée fausse) :
  repli translucide, puis solide si la transparence est indisponible ;
  `ResolvedEngineMaterial.usedFallback` le signale.
- Arrière-plans génériques : slot hôte uniquement. Le moteur ne télécharge,
  ne stocke, ne décode et ne lit aucun média ; aucune capture de surface
  protégée/native.
- Focus avancé : halo, contour, agrandissement, élévation, luminosité,
  couleurs et intensité configurables ; visible sans animation
  (mouvement réduit = durée 0, halo/contour inchangés).
- Profils REDUCED / BALANCED / ENRICHED / CUSTOM : REDUCED retire flou et
  profondeur coûteuse d'abord ; ENRICHED n'enrichit que si le renderer
  supporte réellement flou et transparence ; CUSTOM transmet les valeurs
  de l'appelant. Aucun seuil de performance inventé : le choix du profil
  appartient à l'hôte après ses mesures.
- Hero : `HeroBannerGallery` accepte désormais `colors: HeroColorTokens`
  (paramètre en fin de signature, compatibilité positionnelle conservée) ;
  les constantes blanc/noir restantes de la galerie sont migrées vers ces
  tokens. Façades `HeroBanner` dépréciées WARNING conservées.
- Démonstrateur multi-configurations compilable :
  `demo-tv/.../PremiumShowcaseExample.kt` (3 profils, verre, backdrop hôte,
  focus avancé, transition).
- Validation : tests unitaires core + instrumentés émulateur TV CI
  (matrice 720p/1080p/4K logiques, densités, thèmes clair/sombre, textes
  longs, D-pad, mouvement réduit, repli sans flou). Temps de composition
  et heap journalisés tels qu'observés sur émulateur ; validation boîtier
  réel toujours 0 %.
