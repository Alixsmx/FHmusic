package com.music.bitchord.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.LookPref
import com.music.bitchord.data.settings.LookPrefs
import com.music.bitchord.ui.components.IntroSeconds
import com.music.bitchord.ui.components.LocalAppBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.music.bitchord.ui.components.glassContentColor
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.components.liquidGlass
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.rememberIsForeground
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Liquid Glass, set by looking at it: a piece of glass over something moving at
 * the top, which stays put while the sliders under it are pulled. The app's own
 * bar answers at the same time.
 */
@Composable
fun GlassScreen(song: Song?, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val enabled by AppSettings.liquidGlass.collectAsState()
    val frosted by AppSettings.glassPerformance.collectAsState()
    val supported = isGlassSupported()
    Column(modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
        SettingsPageTitle("Liquid Glass")
        if (supported) GlassPreview(song, Modifier.padding(horizontal = 16.dp))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 12.dp)) {
            if (!supported) {
                item { SettingsGroup { SettingsRow(icon = SfIcons.AutoAwesome, title = "Niedostępne na tym telefonie", subtitle = "Liquid Glass działa od Androida 12", enabled = false) } }
                return@LazyColumn
            }
            item(key = "presets") { GlassPresets() }
            item(key = "on") {
                SettingsGroup(topSpacing = 10.dp) {
                    Toggle(SfIcons.AutoAwesome, "Liquid Glass", "Pasek, odtwarzacz i przyciski ze szkła", enabled, AppSettings::setLiquidGlass)
                    RowDivider()
                    Toggle(SfIcons.Tune, "Tryb wydajny", "Bez załamania światła. Dla słabszych telefonów", frosted, AppSettings::setGlassPerformance)
                }
            }
            item(key = "glass") {
                SettingsGroup(header = "Szkło") {
                    Slide(SfIcons.BlurOff, "Przezroczystość", LookPrefs.glassFill, 0f..1f, turned = true) { "${((1f - it) * 100).roundToInt()}%" }
                    Slide(SfIcons.Tune, "Rozmycie", LookPrefs.glassBlur, 0f..32f) { "${it.roundToInt()}" }
                    Slide(SfIcons.AutoAwesome, "Załamanie", LookPrefs.glassBend, 0f..1f, enabled = !frosted) { "${(it * 100).roundToInt()}%" }
                    Slide(SfIcons.Fullscreen, "Głębokość krawędzi", LookPrefs.glassDepth, 0f..1f, enabled = !frosted) { "${(it * 100).roundToInt()}%" }
                    Slide(SfIcons.Gradient, "Nasycenie kolorów", LookPrefs.glassColor, 0f..2f) { "${(it * 100).roundToInt()}%" }
                    RowDivider()
                    Toggle(SfIcons.Gradient, "Tęcza na krawędziach", "Rozszczepia światło jak pryzmat", LookPrefs.glassPrism.value, LookPrefs.glassPrism::set)
                }
            }
            item(key = "rim") {
                SettingsGroup(header = "Ramka") {
                    Choice(listOf("light" to "Ze światłem", "even" to "Równa", "none" to "Brak"), LookPrefs.glassRimStyle)
                    if (LookPrefs.glassRimStyle.value != "none") {
                        Slide(SfIcons.AutoAwesome, "Jasność", LookPrefs.glassRim, 0f..2f) { "${(it * 100).roundToInt()}%" }
                        Slide(SfIcons.Fullscreen, "Grubość", LookPrefs.glassRimWidth, 0.25f..3f) { "%.1f".format(java.util.Locale.forLanguageTag("pl"), it) }
                        if (LookPrefs.glassRimStyle.value == "light") Slide(SfIcons.Clock, "Kierunek światła", LookPrefs.glassLight, 0f..360f) { "${it.roundToInt()}°" }
                    }
                    Slide(SfIcons.Gradient, "Cień", LookPrefs.glassShadow, 0f..3f) { "${(it * 100).roundToInt()}%" }
                }
            }
            item(key = "tint") {
                SettingsGroup(header = "Kolor szkła", footer = "Przy dużej przezroczystości kolor jest słabiej widoczny.") {
                    Swatches()
                }
            }
            item(key = "reset") { SettingsGroup { DestructiveRow("Przywróć zwykłe szkło", onClick = LookPrefs::resetGlass) } }
        }
    }
}

private val Tints = listOf(
    "auto" to Color(0xFF3A3A3E), "black" to Color.Black, "white" to Color(0xFFFAFAFA),
    "red" to Color(0xFFB0152E), "blue" to Color(0xFF1B5FC4), "violet" to Color(0xFF6B34C9),
)

@Composable
private fun Swatches() {
    val ink = MaterialTheme.colorScheme.onBackground
    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Tints.forEach { (id, color) ->
            val on = LookPrefs.glassTint.value == id
            Box(
                Modifier.size(40.dp).border(2.dp, if (on) ink else Color.Transparent, CircleShape).padding(4.dp)
                    .clip(CircleShape).background(color).border(0.5.dp, ink.copy(alpha = 0.25f), CircleShape)
                    .clickable { LookPrefs.glassTint.set(id) },
                contentAlignment = Alignment.Center,
            ) { if (id == "auto") Text("A", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.W600) }
        }
    }
}

@Composable
private fun GlassPresets() {
    val ink = MaterialTheme.colorScheme.onBackground
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LookPrefs.Glass.entries.forEach { preset ->
            val on = preset.active
            Text(
                preset.title,
                style = MaterialTheme.typography.labelLarge,
                color = if (on) MaterialTheme.colorScheme.background else ink,
                maxLines = 1,
                modifier = Modifier.clip(CircleShape).background(if (on) ink else ink.copy(alpha = 0.08f))
                    .clickable(onClick = preset::apply).padding(horizontal = 15.dp, vertical = 9.dp),
            )
        }
    }
}

/** A bar and a round button of the real glass, over a cover, colours or text; a finger moves them about. */
@Composable
private fun GlassPreview(song: Song?, modifier: Modifier) {
    var behind by rememberSaveable { mutableIntStateOf(0) }
    val floor: ContentDrawScope.() -> Unit = remember { { drawRect(Color.Black); drawContent() } }
    val backdrop = rememberLayerBackdrop(onDraw = floor)
    var moved by remember { mutableStateOf(Offset.Zero) }
    Column(modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(208.dp).clip(RoundedCornerShape(26.dp))) {
            val limitX = constraints.maxWidth * 0.16f
            val limitY = constraints.maxHeight * 0.3f
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) { PreviewScene(behind, song) }
            CompositionLocalProvider(LocalAppBackdrop provides backdrop) {
                val content = glassContentColor()
                Row(
                    Modifier
                        .align(Alignment.Center)
                        .offset { IntOffset(moved.x.roundToInt(), moved.y.roundToInt()) }
                        .pointerInput(limitX, limitY) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                moved = Offset((moved.x + drag.x).coerceIn(-limitX, limitX), (moved.y + drag.y).coerceIn(-limitY, limitY))
                            }
                        },
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        Modifier.width(236.dp).height(60.dp).liquidGlass(RoundedCornerShape(percent = 50)).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = song?.thumbnailUrl?.artworkAt(120), contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(38.dp).clip(CircleShape).background(content.copy(alpha = 0.15f)),
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text(song?.title ?: "FH Music", color = content, fontSize = 14.sp, fontWeight = FontWeight.W600, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(song?.artist ?: "Przesuń mnie palcem", color = content.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(BitChordIcons.Play, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
                    }
                    Box(Modifier.size(60.dp).liquidGlass(CircleShape), contentAlignment = Alignment.Center) {
                        Icon(BitChordIcons.TabSearch, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
        SegmentedControl(listOf("Okładka", "Kolory", "Tekst"), behind, { behind = it }, Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun PreviewScene(kind: Int, song: Song?) {
    val still by AppSettings.reduceAnimation.collectAsState()
    val moving = rememberIsForeground() && !still
    val turn = if (!moving) null else rememberInfiniteTransition(label = "glassScene")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(16_000, easing = LinearEasing), if (kind == 1) RepeatMode.Restart else RepeatMode.Reverse), label = "glassSceneTurn")
    val cover = song?.thumbnailUrl
    when {
        kind == 0 && cover != null -> AsyncImage(
            model = cover.artworkAt(720), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = 1.35f
                scaleY = 1.35f
                translationX = size.width * 0.12f * (2f * (turn?.value ?: 0.5f) - 1f)
            },
        )
        kind == 2 -> Column(Modifier.fillMaxWidth().graphicsLayer { translationY = -size.height * 0.30f * (turn?.value ?: 0f) }.padding(horizontal = 18.dp)) {
            repeat(9) { i ->
                Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(SceneColors[i % SceneColors.size]))
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(SceneTitles[i % SceneTitles.size], color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.W600)
                        Text("Wykonawca ${i + 1}", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
                    }
                }
            }
        }
        else -> Canvas(Modifier.fillMaxSize().background(Color(0xFF08080C))) {
            val t = (turn?.value ?: 0.2f) * 6.2832f
            SceneColors.forEachIndexed { i, color ->
                val at = Offset(size.width * (0.5f + 0.42f * cos(t + i * 1.7f)), size.height * (0.5f + 0.40f * sin(t * (1 + i % 2) + i)))
                drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), at, size.height * 0.55f), size.height * 0.55f, at)
            }
        }
    }
}

private val SceneColors = listOf(Color(0xFFFF2D55), Color(0xFF2F7BFF), Color(0xFFFF9F0A), Color(0xFF8E44EC), Color(0xFF00C2A8))
private val SceneTitles = listOf("Nocny pociąg", "Szklane miasto", "Lato na dachu", "Ostatni refren", "Zimne ognie")

/** How the app is laid out and moves. */
@Composable
fun LayoutScreen(contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val direction = LocalLayoutDirection.current
    val reduce by AppSettings.reduceAnimation.collectAsState()
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = contentPadding.calculateLeftPadding(direction), end = contentPadding.calculateRightPadding(direction),
            top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding() + 12.dp,
        ),
    ) {
        item { SettingsPageTitle("Układ i animacje") }
        item {
            SettingsGroup(header = "Ruch", topSpacing = 0.dp) {
                Toggle(SfIcons.AutoAwesome, "Animacja startu", "Kurtyna spada z góry na dół razem z logo", LookPrefs.intro.value, LookPrefs.intro::set)
                if (LookPrefs.intro.value) {
                    RowDivider()
                    Slide(SfIcons.Tune, "Czas opadania", LookPrefs.introTime, IntroSeconds, steps = 10) { "%.1f s".format(it) }
                    RowDivider()
                    SettingsRow(icon = SfIcons.Phone, title = "Zobacz animację", onClick = { LookPrefs.introShown++ })
                }
                RowDivider()
                SettingsRow(icon = SfIcons.Animation, title = "Przejścia między stronami", subtitle = if (reduce) "Szybkie, bo włączone jest „Mniej animacji”" else null)
                Choice(listOf("smooth" to "Płynne", "fast" to "Szybkie", "none" to "Brak"), LookPrefs.pages, enabled = !reduce)
            }
        }
        item {
            SettingsGroup(header = "Start i pasek") {
                SettingsRow(icon = SfIcons.Phone, title = "Otwieraj na", subtitle = "Pierwsza strona po uruchomieniu")
                SegmentedControl(
                    listOf("Główna", "Odkryw.", "Radio", "Bibliot.", "Szukaj"), LookPrefs.startTab.value, LookPrefs.startTab::set,
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                )
                RowDivider()
                Toggle(SfIcons.Info, "Nazwy pod ikonami", "Wyłączone: same ikony na dolnym pasku", LookPrefs.tabLabels.value, LookPrefs.tabLabels::set)
                RowDivider()
                Toggle(SfIcons.Tune, "Zwijaj pasek przy przewijaniu", "Dotyczy paska Liquid Glass", LookPrefs.foldBar.value, LookPrefs.foldBar::set)
            }
        }
        item {
            SettingsGroup(header = "Replay") {
                SettingsRow(icon = SfIcons.BarChart, title = "Panel w Bibliotece", subtitle = "Ile słuchasz i co gra najczęściej")
                Choice(listOf("slim" to "Minimalny", "full" to "Pełny", "none" to "Ukryty"), LookPrefs.replayPanel)
                RowDivider()
                SettingsRow(icon = SfIcons.Gradient, title = "Tło strony Replay", subtitle = "Ile koloru z okładki najczęstszego utworu")
                Choice(listOf("black" to "Czarne", "soft" to "Lekkie", "full" to "Mocne"), LookPrefs.replayColor)
                RowDivider()
                Toggle(SfIcons.AutoAwesome, "Przycisk Replay na Głównej", "Pojawia się trzy razy w roku", LookPrefs.replayButton.value, LookPrefs.replayButton::set)
            }
        }
        item {
            SettingsGroup(header = "Święta") {
                Toggle(SfIcons.AutoAwesome, "Czapka Mikołaja na logo", "Od 1 grudnia do 6 stycznia. Dotknięta sypie śniegiem i włącza świąteczne hity", LookPrefs.santa.value, LookPrefs.santa::set)
            }
        }
        item {
            SettingsGroup(header = "Rozmiar") {
                Slide(SfIcons.Fullscreen, "Wielkość interfejsu", LookPrefs.scale, 0.85f..1.2f, steps = 6) { "${(it * 100).roundToInt()}%" }
            }
        }
        item {
            SettingsGroup {
                DestructiveRow("Przywróć domyślny układ") {
                    listOf(LookPrefs.pages, LookPrefs.replayPanel, LookPrefs.replayColor).forEach { LookPrefs.reset(it) }
                    listOf(LookPrefs.intro, LookPrefs.tabLabels, LookPrefs.foldBar, LookPrefs.replayButton, LookPrefs.santa).forEach { LookPrefs.reset(it) }
                    LookPrefs.reset(LookPrefs.startTab)
                    LookPrefs.reset(LookPrefs.scale)
                    LookPrefs.reset(LookPrefs.introTime)
                }
            }
        }
    }
}

@Composable
private fun Toggle(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, on: Boolean, set: (Boolean) -> Unit) =
    SettingsRow(icon = icon, title = title, subtitle = subtitle, trailing = { com.music.bitchord.ui.components.IosSwitch(checked = on, onCheckedChange = set) }, onClick = { set(!on) })

/** Saved as it moves; the glass and the page behind answer at once. [turned] runs it the other way. */
@Composable
private fun Slide(
    icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, pref: LookPref<Float>, range: ClosedFloatingPointRange<Float>,
    turned: Boolean = false, steps: Int = 0, enabled: Boolean = true, text: (Float) -> String,
) {
    if (!enabled) return
    fun flip(v: Float) = if (turned) range.start + range.endInclusive - v else v
    SliderRow(
        icon = icon, title = title, value = text(pref.value), sliderValue = flip(pref.value), valueRange = range, steps = steps,
        // Two decimals: a preset is recognised by its values.
        onSliderValue = { pref.set(((flip(it) * 100).roundToInt()) / 100f) },
    )
}

@Composable
private fun Choice(options: List<Pair<String, String>>, pref: LookPref<String>, enabled: Boolean = true) =
    SegmentedControl(
        options.map { it.second }, options.indexOfFirst { it.first == pref.value }.coerceAtLeast(0), { pref.set(options[it].first) },
        Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp), enabled = enabled,
    )
