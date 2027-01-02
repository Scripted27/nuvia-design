package io.nuvia.design.tv

import android.os.Bundle
import android.graphics.Bitmap
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.ImageCacheKey
import io.nuvia.design.core.ImageNetworkPolicy
import io.nuvia.design.core.PrefetchState
import io.nuvia.design.core.EffectFallback
import io.nuvia.design.core.IconTokens
import io.nuvia.design.core.MenuTokens
import io.nuvia.design.core.MenuBackdropMode
import io.nuvia.design.core.MenuPlacement
import io.nuvia.design.core.MenuPresentationTokens
import io.nuvia.design.core.ColorPalettes
import io.nuvia.design.core.ThemeAppearanceTokens
import io.nuvia.design.core.VisualTokens
import io.nuvia.design.core.TabBarPlacement
import io.nuvia.design.core.TabPresentationTokens
import io.nuvia.design.core.RenderCapabilities
import io.nuvia.design.core.SurfaceEffectSpec
import io.nuvia.design.core.TabFocusPolicy
import io.nuvia.design.core.TabNavigationState
import io.nuvia.design.core.TabViewportMemory
import io.nuvia.design.core.TabViewportState
import io.nuvia.design.core.ThemeMode
import io.nuvia.design.core.TypographyCustomizationTokens
import io.nuvia.design.core.resolve
import io.nuvia.design.ui.EnginePanel
import io.nuvia.design.ui.EngineBackdropMenuDialog
import io.nuvia.design.ui.EngineMenuContrastText
import io.nuvia.design.ui.EngineCustomizationPanel
import io.nuvia.design.ui.EngineTabPresentationSurface
import io.nuvia.design.ui.EngineTab
import io.nuvia.design.ui.EngineTabBar
import io.nuvia.design.ui.EngineTabBarDefaults
import io.nuvia.design.ui.EngineTheme
import io.nuvia.design.ui.EngineText
import io.nuvia.design.core.HeroAction
import io.nuvia.design.core.HeroArtwork
import io.nuvia.design.core.HeroContentState
import io.nuvia.design.core.HeroItem
import io.nuvia.design.core.HeroMetadata
import io.nuvia.design.core.HeroMotionTokens
import io.nuvia.design.ui.HeroBannerState
import io.nuvia.design.ui.AndroidImagePipeline
import kotlinx.coroutines.launch

private const val TAG = "NuviaDesignTvDemo"

private val heroDemoItems = listOf(
    HeroItem("hero-feature-1", HeroArtwork("hero-art-1", "fixture://hero/one", "Artwork abstrait bleu et corail"), "Au-delà des étoiles",
        HeroMetadata("SÉRIE ORIGINALE  •  SAISON 1", "Une expédition aux confins d'un monde inconnu.", listOf("À LA UNE", "4K")),
        listOf(HeroAction("play", "Regarder"), HeroAction("details", "Détails"))),
    HeroItem("hero-feature-2", HeroArtwork("hero-art-2", "fixture://hero/two", "Artwork abstrait vert"), "Les cités englouties",
        HeroMetadata("DOCUMENTAIRE  •  52 MIN", "Les secrets d'un royaume sous-marin."),
        listOf(HeroAction("play", "Regarder"), HeroAction("details", "Détails"))),
    HeroItem("hero-feature-3", HeroArtwork("hero-art-3", "fixture://hero/three", "Artwork abstrait violet"), "Dernier signal",
        HeroMetadata("FILM  •  SCIENCE-FICTION", "Un signal bouleverse le destin de l'humanité."),
        listOf(HeroAction("play", "Regarder"), HeroAction("details", "Détails"))),
)
private val Ink = Color(0xFF080D18)
private val Panel = Color(0xFF142238)
private val Accent = Color(0xFF78D7C2)
private val Muted = Color(0xFFB2C0D2)

class TvDemoActivity : ComponentActivity() {
    private lateinit var imagePipeline: AndroidImagePipeline
    private lateinit var physicalSelection: HostPhysicalSelectionController
    private lateinit var capabilityObserver: HostCapabilityObserver
    private var fixtureBitmap by mutableStateOf<Bitmap?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        imagePipeline = AndroidImagePipeline(applicationContext)
        val fixtureKey = ImageCacheKey(
            uri = "android.resource://$packageName/drawable/hero_fixture",
            targetWidthPx = 320,
            targetHeightPx = 180,
        )
        imagePipeline.request(fixtureKey, ImageNetworkPolicy.LOCAL_ONLY).completion.whenComplete { state, failure ->
            if (failure != null) {
                Log.e(TAG, "image_pipeline_failed reason=${failure.javaClass.simpleName}")
            } else if (state is PrefetchState.Ready) {
                runOnUiThread {
                    fixtureBitmap = state.value
                    Log.i(
                        TAG,
                        "image_pipeline_ready width=${state.value.width};height=${state.value.height};decoded_bytes=${state.sizeBytes}",
                    )
                }
            } else {
                Log.w(TAG, "image_pipeline_not_ready state=${state.javaClass.simpleName}")
            }
        }
        val requestedTestPlacement = intent.getStringExtra("nuvia.test.tabPlacement")
        val testPlacement = requestedTestPlacement
            ?.let { runCatching { TabBarPlacement.valueOf(it) }.getOrNull() }
            ?: TabBarPlacement.TOP
        val testShowBackdrop = intent.getBooleanExtra("nuvia.test.showBackdrop", false)
        val testForceOpaqueBackdrop = intent.getBooleanExtra("nuvia.test.forceOpaqueBackdrop", false)
        Log.i(TAG, "test_tab_placement requested=${requestedTestPlacement ?: "default"};effective=${testPlacement.name}")
        capabilityObserver = HostCapabilityObserver(this)
        capabilityObserver.start()
        physicalSelection = HostPhysicalSelectionController(this, capabilityObserver)
        setContent { TvDemoScreen(fixtureBitmap, testPlacement, testShowBackdrop, testForceOpaqueBackdrop, physicalSelection) }
        physicalSelection.showFirstRunIfNeeded()
    }

    override fun onDestroy() {
        if (::physicalSelection.isInitialized) physicalSelection.close()
        if (::capabilityObserver.isInitialized) capabilityObserver.close()
        if (::imagePipeline.isInitialized) imagePipeline.close()
        super.onDestroy()
    }
}

@Composable
private fun TvDemoScreen(fixtureBitmap: Bitmap?, initialPlacement: TabBarPlacement, showBackdropInitially: Boolean, forceOpaqueBackdrop: Boolean, physicalSelection: HostPhysicalSelectionController) {
    val tabs = remember {
        listOf(
            EngineTab("home", "Accueil"),
            EngineTab("library", "Bibliothèque"),
            EngineTab("discover", "Découvrir"),
            EngineTab("settings", "Réglages"),
        )
    }
    var navigation by remember {
        mutableStateOf(TabNavigationState(selectedTabId = "home"))
    }
    var tabBarHasFocus by remember { mutableStateOf(false) }
    var showBackdropMenu by remember { mutableStateOf(showBackdropInitially) }
    var appearance by remember { mutableStateOf(ThemeAppearanceTokens(blurRadiusDp = 22f, materialOpacity = 0.88f)) }
    var palette by remember { mutableStateOf(ColorPalettes.dark) }
    var typography by remember { mutableStateOf(TypographyCustomizationTokens(fontFamilyId = "sans-serif-condensed", textColorArgb = 0xFFB2C0D2L, fontWeight = 500, fontSizeSp = 16f)) }
    var tabPresentation by remember { mutableStateOf(TabPresentationTokens(placement = initialPlacement, backgroundArgb = 0xE6142238L, backgroundOpacity = 0.94f, cornerRadiusDp = 18f, borderArgb = 0xFF40536BL, borderWidthDp = 1f)) }
    var menuPresentation by remember { mutableStateOf(MenuPresentationTokens(placement = MenuPlacement.FLOATING, backdropMode = MenuBackdropMode.BLURRED_PREVIEW, surfaceArgb = 0xEE142238L, surfaceOpacity = 0.88f, blurRadiusDp = 22f, widthDp = 460f, cornerRadiusDp = 24f, borderArgb = 0xFF78D7C2L)) }
    val selected = tabs.firstOrNull { it.id == navigation.selectedTabId } ?: tabs.first()
    val listStates = remember {
        tabs.associate { it.id to LazyListState() }
    }
    val viewportMemory = remember { TabViewportMemory(maxTabs = tabs.size) }
    val focusedItemIds = remember { mutableStateMapOf<String, String>() }
    val itemFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val selectedTabFocusRequester = remember { FocusRequester() }
    var pendingEndRailContentFocus by remember { mutableStateOf(false) }
    val focusScope = rememberCoroutineScope()
    val itemsByTab = remember(tabs) {
        tabs.associate { tab ->
            tab.id to List(24) { index -> "${tab.id}-item-${index + 1}" }
        }
    }

    fun saveViewport(tabId: String) {
        val listState = listStates.getValue(tabId)
        val snapshot = TabViewportState(
            focusedItemId = focusedItemIds[tabId],
            firstVisibleItemIndex = listState.firstVisibleItemIndex,
            firstVisibleItemScrollOffsetPx = listState.firstVisibleItemScrollOffset,
        )
        viewportMemory.save(tabId, snapshot)
        Log.i(
            TAG,
            "viewport_saved tab=$tabId;reason=tab_change;item=${snapshot.focusedItemId ?: "none"};" +
                "index=${snapshot.firstVisibleItemIndex};offset=${snapshot.firstVisibleItemScrollOffsetPx}",
        )
    }

    LaunchedEffect(selected.id) {
        val snapshot = viewportMemory.restore(selected.id) ?: return@LaunchedEffect
        val listState = listStates.getValue(selected.id)
        listState.scrollToItem(
            index = snapshot.firstVisibleItemIndex.coerceAtMost(itemsByTab.getValue(selected.id).size),
            scrollOffset = snapshot.firstVisibleItemScrollOffsetPx,
        )
        val focusedItemId = snapshot.focusedItemId
        if (focusedItemId != null) {
            withFrameNanos { }
            if (tabBarHasFocus) {
                Log.i(
                    TAG,
                    "viewport_restored tab=${selected.id};item=$focusedItemId;" +
                        "index=${snapshot.firstVisibleItemIndex};offset=${snapshot.firstVisibleItemScrollOffsetPx};focus=tab_bar",
                )
            } else {
                val requester = itemFocusRequesters[focusedItemId]
                if (requester != null) {
                    requester.requestFocus()
                    Log.i(
                        TAG,
                        "viewport_restored tab=${selected.id};item=$focusedItemId;" +
                            "index=${snapshot.firstVisibleItemIndex};offset=${snapshot.firstVisibleItemScrollOffsetPx}",
                    )
                } else {
                    Log.w(TAG, "viewport_restore_focus_requester_missing tab=${selected.id};item=$focusedItemId")
                }
            }
        } else {
            Log.i(
                TAG,
                "viewport_restored tab=${selected.id};item=none;" +
                    "index=${snapshot.firstVisibleItemIndex};offset=${snapshot.firstVisibleItemScrollOffsetPx}",
            )
        }
    }

    LaunchedEffect(pendingEndRailContentFocus, selected.id) {
        if (pendingEndRailContentFocus) {
            val listState = listStates.getValue(selected.id)
            // LazyColumn index 0 is the descriptive intro. Scroll to index 1 so
            // the first actual content row is composed and its FocusRequester
            // is attached before attempting the hand-off.
            listState.scrollToItem(1)
            val itemId = "${selected.id}-item-1"
            var requester: FocusRequester? = null
            // Composition/attachment can take more than one frame on TV. Wait
            // for the keyed item to register, but keep the hand-off bounded.
            for (attempt in 0 until 30) {
                withFrameNanos { }
                requester = itemFocusRequesters[itemId]
                if (requester != null) break
            }
            // Allow the focus modifier to attach after registration.
            if (requester != null) withFrameNanos { }
            val accepted = requester?.requestFocus() ?: false
            Log.i(
                TAG,
                "vertical_rail_content_focus_request placement=END;item=$itemId;" +
                    "registered=${requester != null};accepted=$accepted",
            )
            pendingEndRailContentFocus = false
        }
    }

    val tokens = remember {
        DesignTokens(
            icons = IconTokens(),
            menus = MenuTokens(widthDp = 544f, heightDp = 720f, cornerRadiusDp = 24f),
            themeMode = ThemeMode.DARK,
        )
    }
    val effects = remember {
        SurfaceEffectSpec(
            blurRadiusDp = 22f,
            opacity = 0.88f,
            fallback = EffectFallback.TRANSLUCENT_TINT,
        ).resolve(RenderCapabilities(supportsBlur = false, supportsTransparency = false))
    }

    EngineTheme(
        tokens = tokens,
        visualTokens = VisualTokens(lightColors = palette, darkColors = palette),
        appearance = appearance,
        typographyCustomization = typography,
    ) {
        Box(
            Modifier.fillMaxSize()
                .background(Brush.linearGradient(listOf(Ink, Color(0xFF101D32), Color(0xFF17283C))))
                .padding(horizontal = 64.dp, vertical = 36.dp)
        ) {
            val verticalRail = tabPresentation.placement == TabBarPlacement.START || tabPresentation.placement == TabBarPlacement.END
            Column(
                Modifier.fillMaxSize().then(
                    when (tabPresentation.placement) {
                        TabBarPlacement.START -> Modifier.padding(start = 184.dp)
                        TabBarPlacement.END -> Modifier.padding(end = 184.dp)
                        else -> Modifier
                    },
                ),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "NUVIA DESIGN ENGINE",
                            color = Color.White,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            "ANDROID TV  /  D-PAD  /  COMPOSE",
                            color = Accent,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (selected.id == "settings") {
                        // The lower contract panel can be clipped on a 960×540 dp TV.
                        // Keep this essential settings action within the visible header.
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = physicalSelection::showChooser) {
                                Text("Type physique : ${physicalSelection.summary}")
                            }
                            Button(onClick = physicalSelection::showDiagnostic) { Text("Diagnostic") }
                        }
                    } else {
                        Text(
                            "DÉMO TV AUTONOME",
                            Modifier.background(Panel, RoundedCornerShape(24.dp))
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            color = Accent,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                HeroBannerState(
                    state = HeroContentState.Ready(heroDemoItems),
                    modifier = Modifier.fillMaxWidth().height(204.dp),
                    motionTokens = HeroMotionTokens(rotationIntervalMs = 5_000L, crossfadeDurationMs = 700L),
                    onAction = { item, action -> Log.i(TAG, "hero_action item=${item.id};action=${action.id}") },
                    onArtworkChanged = { item -> Log.i(TAG, "hero_artwork_changed item=${item.id}") },
                    artworkContent = { artwork, artworkModifier ->
                        val colors = when (artwork.id) {
                            "hero-art-1" -> listOf(Color(0xFF172D54), Color(0xFF6D3C66), Color(0xFFDE9165))
                            "hero-art-2" -> listOf(Color(0xFF123C43), Color(0xFF287A75), Color(0xFFB8B56D))
                            else -> listOf(Color(0xFF34244E), Color(0xFF754B73), Color(0xFFC17A82))
                        }
                        if (artwork.id == "hero-art-1" && fixtureBitmap != null) {
                            Image(
                                bitmap = fixtureBitmap.asImageBitmap(),
                                contentDescription = artwork.contentDescription,
                                modifier = artworkModifier,
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Box(artworkModifier.background(Brush.linearGradient(colors)), contentAlignment = Alignment.CenterEnd) {
                                Box(Modifier.padding(end = 72.dp).width(180.dp).height(150.dp)
                                    .background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(28.dp)))
                                Text("NUVIA  /  ORIGINALS", Modifier.align(Alignment.TopEnd).padding(24.dp),
                                    color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    },
                )

                if (!verticalRail) {
                    EngineTabPresentationSurface(
                        tokens = tabPresentation,
                        modifier = Modifier.fillMaxWidth().height(68.dp),
                    ) {
                        EngineTabBar(
                        tabs = tabs,
                        navigation = navigation,
                        onNavigationChange = { next ->
                            if (next.selectedTabId != navigation.selectedTabId) {
                                navigation.selectedTabId?.let(::saveViewport)
                            }
                            navigation = next
                        },
                        policy = TabFocusPolicy.FOCUS_SELECT,
                        modifier = Modifier.fillMaxWidth(),
                        colors = EngineTabBarDefaults.colors(
                            selectedContainer = Accent.copy(alpha = 0.18f),
                            focusedContainer = Accent.copy(alpha = 0.18f),
                            border = Color(0xFF40536B),
                            focusedBorder = Accent,
                            content = Color.White,
                            selectedContent = Accent,
                        ),
                        itemSpacing = 18.dp,
                        shape = RoundedCornerShape(18.dp),
                        horizontalPadding = 28.dp,
                        verticalPadding = 18.dp,
                        fontSize = 18.sp,
                        requestInitialFocus = true,
                        selectedTabFocusRequester = selectedTabFocusRequester,
                        onTabFocus = { id ->
                            tabBarHasFocus = true
                            Log.i(TAG, "focused_tab=$id;selected_tab=$id")
                        },
                        )
                    }
    
    
                }
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(30.dp),
                ) {
                    LazyColumn(
                        state = listStates.getValue(selected.id),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "intro-${selected.id}") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    "Un contrat portable, rendu TV réel.",
                                    color = Color.White,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "Chaque onglet conserve sa position et son élément focalisé lors du changement de section.",
                                    color = Muted,
                                    fontSize = 16.sp,
                                )
                                Text(
                                    "ONGLET ACTIF = ${selected.label}",
                                    color = Accent,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "D-PAD : parcourir les éléments ; haut/bas : déplacer le focus.",
                                    color = Muted,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                        itemsIndexed(
                            items = itemsByTab.getValue(selected.id),
                            key = { _, itemId -> itemId },
                        ) { index, itemId ->
                            val requester = remember(itemId) {
                                FocusRequester().also { itemFocusRequesters[itemId] = it }
                            }
                            DisposableEffect(itemId, requester) {
                                onDispose {
                                    if (itemFocusRequesters[itemId] === requester) {
                                        itemFocusRequesters.remove(itemId)
                                    }
                                }
                            }
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .focusRequester(requester)
                                    .onFocusChanged { focusState ->
                                        if (focusState.isFocused) {
                                            tabBarHasFocus = false
                                            focusedItemIds[selected.id] = itemId
                                            val listState = listStates.getValue(selected.id)
                                            viewportMemory.save(
                                                selected.id,
                                                TabViewportState(
                                                    focusedItemId = itemId,
                                                    firstVisibleItemIndex = listState.firstVisibleItemIndex,
                                                    firstVisibleItemScrollOffsetPx = listState.firstVisibleItemScrollOffset,
                                                ),
                                            )
                                            Log.i(
                                                TAG,
                                                "viewport_focus tab=${selected.id};item=$itemId;row=$index;" +
                                                    "index=${listState.firstVisibleItemIndex};offset=${listState.firstVisibleItemScrollOffset}",
                                            )
                                        }
                                    }
                                    .focusable()
                                    .onKeyEvent { event ->
                                        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
                                            if (index == 0) {
                                                selectedTabFocusRequester.requestFocus()
                                            } else {
                                                val previousId = itemsByTab.getValue(selected.id)[index - 1]
                                                val previousRequester = itemFocusRequesters[previousId]
                                                if (previousRequester != null) {
                                                    previousRequester.requestFocus()
                                                } else {
                                                    focusScope.launch {
                                                        listStates.getValue(selected.id).scrollToItem(index - 1)
                                                        withFrameNanos { }
                                                        itemFocusRequesters[previousId]?.requestFocus()
                                                    }
                                                }
                                            }
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    .background(Panel, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 20.dp, vertical = 18.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = itemId,
                                        color = Color.White,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Élément ${index + 1} — focus et position mémorisés",
                                        color = Muted,
                                        fontSize = 14.sp,
                                    )
                                }
                            }
                        }
                    }

                    EnginePanel(
                        tokens = tokens,
                        opacity = effects.opacity,
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        width = tokens.menus.widthDp.dp,
                        maxHeight = tokens.menus.heightDp.dp,
                        containerColor = Panel,
                        borderColor = Color(0xFF40536B),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp),
                    ) {
                        Text("CONTRATS MOTEUR", color = Accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        EngineCustomizationPanel(
                            appearance = appearance, onAppearanceChange = { appearance = it },
                            palette = palette, onPaletteChange = { palette = it },
                            typography = typography, onTypographyChange = { typography = it },
                            tabs = tabPresentation, onTabsChange = { tabPresentation = it },
                            menu = menuPresentation, onMenuChange = { menuPresentation = it },
                        )
                        Text("TYPOGRAPHIE LIBRE — aperçu réel", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        EngineText(
                            "Serif • bleu • gras • 20 sp",
                            backgroundColor = Panel,
                            typographyCustomization = TypographyCustomizationTokens(
                                fontFamilyId = "serif",
                                textColorArgb = 0xFF61A5FFL,
                                fontWeight = 700,
                                fontSizeSp = 20f,
                            ),
                        )
                        EngineText(
                            "Sans Condensed • ambre • moyen • 16 sp",
                            backgroundColor = Panel,
                            typographyCustomization = TypographyCustomizationTokens(
                                fontFamilyId = "sans-serif-condensed",
                                textColorArgb = 0xFFFFC857L,
                                fontWeight = 500,
                                fontSizeSp = 16f,
                            ),
                        )
                        EngineText(
                            "Monospace • vert • extra-gras • 14 sp",
                            backgroundColor = Panel,
                            typographyCustomization = TypographyCustomizationTokens(
                                fontFamilyId = "monospace",
                                textColorArgb = 0xFF35D0A4L,
                                fontWeight = 800,
                                fontSizeSp = 14f,
                            ),
                        )
                        Text("Icône : " + tokens.icons.sizeDp.toInt() + " dp / " + tokens.icons.shape, color = Color.White, fontSize = 17.sp)
                        Text("Menu : " + tokens.menus.widthDp.toInt() + " × " + tokens.menus.heightDp.toInt() + " dp", color = Color.White, fontSize = 17.sp)
                        Text("Thème : " + tokens.themeMode, color = Color.White, fontSize = 17.sp)
                        Text("Flou demandé : 22 dp / opacité : 0,88", color = Muted, fontSize = 16.sp)
                        Text("Fallback actif : " + effects.usedFallback, color = Accent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Button(onClick = { showBackdropMenu = true }) {
                            Text("Ouvrir le menu système flouté")
                        }
                        EngineBackdropMenuDialog(
                            visible = showBackdropMenu,
                            tokens = menuPresentation,
                            onDismissRequest = { showBackdropMenu = false },
                            backdropBlurSupportedOverride = if (forceOpaqueBackdrop) false else null,
                        ) {
                            Column(
                                Modifier.padding(28.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                EngineMenuContrastText(
                                    text = "MENU FLOU NATIF — FENÊTRE ARRIÈRE",
                                    finalOpaqueBackgroundArgb = (menuPresentation.surfaceArgb and 0x00FFFFFFL) or 0xFF000000L,
                                    requestedTextArgb = 0xFFFFFFFFL,
                                    fontSizeSp = 20f,
                                    fontWeight = 700,
                                )
                                EngineMenuContrastText(
                                    text = "Le flou porte sur le contenu derrière cette fenêtre. Les contrôles restent nets.",
                                    finalOpaqueBackgroundArgb = (menuPresentation.surfaceArgb and 0x00FFFFFFL) or 0xFF000000L,
                                    requestedTextArgb = 0xFFB2C0D2L,
                                    fontSizeSp = 16f,
                                )
                                Button(onClick = { showBackdropMenu = false }) {
                                    Text("Fermer")
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Mémoire viewport LRU : ${viewportMemory.size()}/${tabs.size} onglets", color = Accent, fontSize = 15.sp)
                        Text("API Android TV indépendante de Nuvia TV", color = Muted, fontSize = 15.sp)
                    }
                }
            }
            if (verticalRail) {
                EngineTabPresentationSurface(tokens = tabPresentation, modifier = Modifier.fillMaxSize()) {
                    EngineTabBar(
                        tabs = tabs,
                        navigation = navigation,
                        onNavigationChange = { next ->
                            if (next.selectedTabId != navigation.selectedTabId) next.selectedTabId?.let(::saveViewport)
                            navigation = next
                        },
                        policy = TabFocusPolicy.FOCUS_SELECT,
                        modifier = Modifier.width(180.dp).fillMaxHeight().onKeyEvent { event ->
                            if (
                                initialPlacement == TabBarPlacement.END &&
                                event.type == KeyEventType.KeyDown &&
                                event.key == Key.DirectionLeft
                            ) {
                                // Defer the hand-off until after key dispatch. The first
                                // LazyColumn item must be attached to the focus tree before
                                // its FocusRequester can accept the request.
                                pendingEndRailContentFocus = true
                                true
                            } else {
                                false
                            }
                        },
                        colors = EngineTabBarDefaults.colors(
                            selectedContainer = Accent.copy(alpha = 0.18f),
                            focusedContainer = Accent.copy(alpha = 0.18f),
                            border = Color(0xFF40536B),
                            focusedBorder = Accent,
                            content = Color.White,
                            selectedContent = Accent,
                        ),
                        itemSpacing = 18.dp,
                        shape = RoundedCornerShape(18.dp),
                        horizontalPadding = 28.dp,
                        verticalPadding = 18.dp,
                        fontSize = 18.sp,
                        requestInitialFocus = true,
                        selectedTabFocusRequester = selectedTabFocusRequester,
                        onTabFocus = { id -> tabBarHasFocus = true; Log.i(TAG, "focused_tab=$id;selected_tab=$id") },
                    )
                }
            }
        }
    }
}

