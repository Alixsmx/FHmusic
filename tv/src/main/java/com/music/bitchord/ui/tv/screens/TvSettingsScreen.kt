package com.music.bitchord.ui.tv.screens

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import com.music.bitchord.BuildConfig
import com.music.bitchord.data.AppUpdateChecker
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.settings.AutomixPerformanceMode
import com.music.bitchord.data.settings.TvPerf
import com.music.bitchord.data.settings.TvPlayerStyle
import com.music.bitchord.data.settings.TvPref
import com.music.bitchord.data.settings.TvPrefs
import com.music.bitchord.data.settings.TvSettings
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.playback.SleepTimer
import com.music.bitchord.playback.smart.AutomixModels
import com.music.bitchord.ui.MainViewModel
import com.music.bitchord.data.model.UiState
import com.music.bitchord.ui.tv.TvDestination
import com.music.bitchord.ui.tv.TvKeyAction
import com.music.bitchord.ui.tv.TvRemote
import com.music.bitchord.ui.tv.audio.TvSpatialAudioEngine
import com.music.bitchord.ui.tv.components.TvChromePinned
import com.music.bitchord.ui.tv.components.TvDialog
import com.music.bitchord.ui.tv.components.TvIntros
import com.music.bitchord.ui.tv.components.TvListHeader
import com.music.bitchord.ui.tv.components.TvListRow
import com.music.bitchord.ui.tv.components.TvSkies
import com.music.bitchord.ui.tv.components.tvInitialFocus
import com.music.bitchord.ui.tv.dialogs.TvAboutDialog
import com.music.bitchord.ui.tv.dialogs.TvEqualizerDialog
import com.music.bitchord.ui.tv.dialogs.TvLyricsSourcesDialog
import com.music.bitchord.ui.tv.dialogs.TvRefreshRateDialog
import com.music.bitchord.ui.tv.dialogs.TvScrobbleDialog
import com.music.bitchord.ui.tv.dialogs.TvSleepTimerDialog
import com.music.bitchord.ui.tv.dialogs.TvUpdateDialog
import com.music.bitchord.ui.tv.display.TvRefreshRateController
import com.music.bitchord.ui.tv.personalization.AppThemeOption
import com.music.bitchord.ui.tv.theme.TvDimensions
import com.music.bitchord.ui.tv.theme.TvGlass
import com.music.bitchord.ui.tv.theme.TvLook
import com.music.bitchord.ui.tv.theme.TvType

private enum class Sheet { RefreshRate, Equalizer, Scrobbling, LyricsSources, Update, About, Sleep, HomeRows }

private enum class Category(val title: String, val icon: ImageVector, val blurb: String) {
    ACCOUNT("Konto", Icons.Rounded.AccountCircle, "Z tego konta pochodzą biblioteka, playlisty i polecane."),
    SPEED("Wydajność", Icons.Rounded.Speed, "Ile pracy ma telewizor: im mniej, tym płynniej na słabszych."),
    LOOK("Wygląd", Icons.Rounded.Palette, "Motyw, kolory, czcionka i rozmiar."),
    CARDS("Okładki i karty", Icons.Rounded.ViewCarousel, "Wielkość, rogi i wyróżnienie okładki, na której stoisz."),
    MOTION("Tło i animacje", Icons.Rounded.AutoAwesome, "Start aplikacji, zmiana stron i ruchome tło."),
    BAR("Pasek i strony", Icons.Rounded.Dashboard, "Co jest na górnym pasku i na czym otwiera się aplikacja."),
    HOME("Strona główna", Icons.Rounded.Home, "Które rzędy widać i w jakiej kolejności."),
    PLAYER("Odtwarzacz", Icons.Rounded.PlayCircle, "Wygląd ekranu z utworem."),
    LYRICS("Teksty", Icons.Rounded.Lyrics, "Tekst piosenki, jego rozmiar i źródła."),
    PLAYBACK("Odtwarzanie", Icons.Rounded.Audiotrack, "Przejścia, kolejka i jakość."),
    SOUND("Dźwięk", Icons.Rounded.GraphicEq, "Korektor, głośność i wyjście."),
    REMOTE("Pilot", Icons.Rounded.SettingsRemote, "Co robią strzałki, cyfry i kolorowe przyciski."),
    REST("Wygaszacz i wyjście", Icons.Rounded.Nightlight, "Co dzieje się, gdy odłożysz pilota albo wyjdziesz."),
    STORAGE("Pamięć i połączenia", Icons.Rounded.Storage, "Miejsce na dysku, scrobblowanie."),
    ABOUT("O aplikacji", Icons.Rounded.Info, "Wersja, aktualizacje i przywracanie ustawień."),
}

/** A row of a category: [onClick] null makes it a heading. */
private class Entry(val title: String, val value: String?, val blurb: String, val destructive: Boolean, val onClick: (() -> Unit)?)

private class Picker(val title: String, val options: List<String>, val selected: Int, val onPick: (Int) -> Unit)

/** Gathers a category's rows. Two choices flip on select; more open a list to pick from. */
private class Rows(private val pick: (Picker) -> Unit) {
    val list = mutableListOf<Entry>()

    fun header(title: String) {
        list += Entry(title, null, "", false, null)
    }

    fun action(title: String, value: String? = null, blurb: String = "", destructive: Boolean = false, onClick: () -> Unit) {
        list += Entry(title, value, blurb, destructive, onClick)
    }

    fun toggle(title: String, on: Boolean, blurb: String, set: (Boolean) -> Unit) =
        action(title, if (on) "Wł." else "Wył.", blurb) { set(!on) }

    fun toggle(title: String, pref: TvPref<Boolean>, blurb: String) = toggle(title, pref.value, blurb, pref::set)

    fun <T> choice(title: String, options: List<Pair<T, String>>, now: T, blurb: String, set: (T) -> Unit) {
        val at = options.indexOfFirst { it.first == now }
        action(title, options.getOrNull(at)?.second ?: now.toString(), blurb) {
            if (options.size == 2) set(options[if (at == 0) 1 else 0].first)
            else pick(Picker(title, options.map { it.second }, at) { set(options[it].first) })
        }
    }

    fun <T : Any> choice(title: String, options: List<Pair<T, String>>, pref: TvPref<T>, blurb: String) =
        choice(title, options, pref.value, blurb, pref::set)
}

/**
 * Settings in two panes: the categories down the left, following focus as the
 * Library's do, and the focused one's rows on the right, with a line above them
 * saying in plain words what the focused row does.
 */
@Composable
fun TvSettingsScreen(
    viewModel: MainViewModel,
    onOpenAccount: () -> Unit,
    onRunSetupAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvChromePinned()
    var category by rememberSaveable { mutableStateOf(Category.SPEED) }
    var blurb by remember { mutableStateOf<String?>(null) }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var picker by remember { mutableStateOf<Picker?>(null) }
    val update by AppUpdateChecker.available.collectAsState()
    val categoryFocus = remember { FocusRequester() }

    val rows = Rows { picker = it }
    when (category) {
        Category.ACCOUNT -> rows.account(viewModel, onOpenAccount)
        Category.SPEED -> rows.speed()
        Category.LOOK -> rows.look { sheet = it }
        Category.CARDS -> rows.cards()
        Category.MOTION -> rows.motion()
        Category.BAR -> rows.bar()
        Category.HOME -> rows.home { sheet = it }
        Category.PLAYER -> rows.player()
        Category.LYRICS -> rows.lyrics { sheet = it }
        Category.PLAYBACK -> rows.playback { sheet = it }
        Category.SOUND -> rows.sound { sheet = it }
        Category.REMOTE -> rows.remote()
        Category.REST -> rows.rest()
        Category.STORAGE -> rows.storage { sheet = it }
        Category.ABOUT -> rows.about(update?.version, onRunSetupAgain) { sheet = it }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(top = TvDimensions.ContentTop),
    ) {
        LazyColumn(
            modifier = Modifier
                .width(262.dp)
                .fillMaxHeight()
                // Left from a row comes back to its own category, not to the nearest one.
                .focusProperties { onEnter = { runCatching { categoryFocus.requestFocus() } } }
                .focusGroup(),
            contentPadding = PaddingValues(start = TvDimensions.SafeMarginHorizontal - 10.dp, end = 6.dp, bottom = 32.dp, top = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            itemsIndexed(Category.entries, key = { _, c -> c.name }) { _, c ->
                TvListRow(
                    title = c.title,
                    leadingIcon = c.icon,
                    resting = if (c == category) Color.White.copy(alpha = 0.12f) else Color.Transparent,
                    modifier = if (c == category) Modifier.focusRequester(categoryFocus) else Modifier,
                    onFocused = {
                        category = c
                        blurb = null
                    },
                    onClick = { category = c },
                )
            }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight().padding(start = 12.dp)) {
            // A fixed height, so the rows stay put from one line to the next.
            Column(modifier = Modifier.height(66.dp).padding(start = 16.dp, end = TvDimensions.SafeMarginHorizontal)) {
                Text(category.title, style = TvType.Title, color = TvGlass.TextPrimary, maxLines = 1)
                Text(
                    text = blurb ?: category.blurb,
                    style = TvType.Callout,
                    color = TvGlass.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // Another category starts at its own top.
            androidx.compose.runtime.key(category) {
                LazyColumn(
                    state = rememberLazyListState(),
                    modifier = Modifier.fillMaxSize().focusGroup(),
                    contentPadding = PaddingValues(end = TvDimensions.SafeMarginHorizontal, top = 4.dp, bottom = 38.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    itemsIndexed(rows.list, key = { i, r -> "$i${r.title}" }, contentType = { _, r -> r.onClick == null }) { _, row ->
                        val click = row.onClick
                        if (click == null) TvListHeader(row.title)
                        else TvListRow(
                            title = row.title,
                            value = row.value,
                            destructive = row.destructive,
                            onFocused = { blurb = row.blurb.ifBlank { null } },
                            onClick = click,
                        )
                    }
                }
            }
        }
    }

    picker?.let { p -> TvPickerDialog(p) { picker = null } }
    val close = { sheet = null }
    when (sheet) {
        Sheet.RefreshRate -> TvRefreshRateDialog(onDismiss = close)
        Sheet.Equalizer -> TvEqualizerDialog(onDismiss = close)
        Sheet.Scrobbling -> TvScrobbleDialog(onDismiss = close)
        Sheet.LyricsSources -> TvLyricsSourcesDialog(onDismiss = close)
        Sheet.Update -> update?.let { TvUpdateDialog(update = it, onDismiss = close) }
        Sheet.About -> TvAboutDialog(onDismiss = close)
        Sheet.Sleep -> TvSleepTimerDialog(onDismiss = close)
        Sheet.HomeRows -> TvHomeRowsDialog(viewModel, close)
        null -> Unit
    }
}

/** One of several, with the one in force ticked and focused. */
@Composable
private fun TvPickerDialog(picker: Picker, onDismiss: () -> Unit) {
    TvDialog(title = picker.title, width = 400.dp, onDismissRequest = onDismiss) {
        val state = rememberLazyListState(initialFirstVisibleItemIndex = (picker.selected - 2).coerceAtLeast(0))
        LazyColumn(state = state, modifier = Modifier.heightIn(max = 330.dp), contentPadding = PaddingValues(vertical = 6.dp, horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            itemsIndexed(picker.options) { i, label ->
                TvListRow(
                    title = label,
                    trailingIcon = if (i == picker.selected) Icons.Rounded.Check else null,
                    modifier = Modifier.tvInitialFocus(i == picker.selected.coerceAtLeast(0)),
                    onClick = {
                        picker.onPick(i)
                        onDismiss()
                    },
                )
            }
        }
    }
}

/** Home's rows as YouTube Music sent them, each shown or hidden. */
@Composable
private fun TvHomeRowsDialog(viewModel: MainViewModel, onDismiss: () -> Unit) {
    val home by viewModel.home.collectAsState()
    val sent = (home as? UiState.Success)?.data.orEmpty().map { it.title }
    val hidden = TvPrefs.hiddenRows.value.split('\n').filter { it.isNotBlank() }
    val titles = (sent + hidden).distinct()
    TvDialog(
        title = "Rzędy strony głównej",
        message = if (titles.isEmpty()) "Strona główna jeszcze się nie wczytała." else "Wybierz, aby ukryć albo pokazać.",
        onDismissRequest = onDismiss,
    ) {
        LazyColumn(modifier = Modifier.heightIn(max = 300.dp), contentPadding = PaddingValues(vertical = 6.dp, horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            itemsIndexed(titles, key = { _, t -> t }) { i, title ->
                TvListRow(
                    title = title,
                    value = if (title in hidden) "Ukryty" else "Widoczny",
                    modifier = Modifier.tvInitialFocus(i == 0),
                    onClick = { TvPrefs.setRowHidden(title, title !in hidden) },
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// The categories
// ─────────────────────────────────────────────────────────────────────────────

private val AutoOnOff = listOf("auto" to "Automatycznie", "on" to "Włączone", "off" to "Wyłączone")
private fun percents(vararg values: Int) = values.map { it to "$it%" }
private fun scales(vararg values: Float) = values.map { it to "${(it * 100).toInt()}%" }

@Composable
private fun Rows.account(viewModel: MainViewModel, onOpenAccount: () -> Unit) {
    val signedIn by viewModel.signedIn.collectAsState()
    val account by viewModel.account.collectAsState()
    action("YouTube Music", if (signedIn) account?.name ?: "Zalogowano" else "Zaloguj się", "Zmień konto, profil albo ustaw PIN.", onClick = onOpenAccount)
    val cloud by AppSettings.cloudMinutes.collectAsState()
    val status by com.music.bitchord.data.stats.ReplayCloudSync.status.collectAsState()
    toggle(
        "Połączone urządzenia", cloud,
        if (cloud) com.music.bitchord.data.stats.ReplayCloudSync.describe(status) + ". Ostatni utwór włączysz dalej na telefonie i komputerze. Zapis jest w nazwach prywatnych playlist „FH Music…” na Twoim koncie." else "Widać tylko minuty z tego telewizora.",
        AppSettings::setCloudMinutes,
    )
}

@Composable
private fun Rows.speed() {
    val context = LocalContext.current
    val memory = remember {
        val info = android.app.ActivityManager.MemoryInfo()
        context.getSystemService(android.app.ActivityManager::class.java)?.getMemoryInfo(info)
        "%.1f GB".format(java.util.Locale.forLanguageTag("pl"), info.totalMem / 1e9)
    }
    val tier = when (TvPerf.tier) {
        TvPerf.Tier.LITE -> "lekki"
        TvPerf.Tier.BALANCED -> "zrównoważony"
        TvPerf.Tier.FULL -> "pełny"
    }
    choice(
        "Tryb", listOf("auto" to "Automatycznie", "lite" to "Lekki: najszybszy", "balanced" to "Zrównoważony", "full" to "Pełny: wszystkie efekty"),
        TvPrefs.performance, "Działa teraz tryb $tier. Ten telewizor ma $memory pamięci i ${Runtime.getRuntime().availableProcessors()} rdzenie.",
    )
    val reduceMotion by AppSettings.reduceAnimation.collectAsState()
    toggle("Mniej animacji", reduceMotion, "Fokus przeskakuje od razu, tło stoi, a strony otwierają się bez ruchu.", AppSettings::setReduceAnimation)
    header("Grafika")
    choice("Cienie pod okładkami", AutoOnOff, TvPrefs.shadows, "Ładne, ale należą do najcięższych rzeczy dla telewizora.")
    choice("Rozmycie w tekstach", AutoOnOff, TvPrefs.lyricsBlur, "Rozmywa wersy, które nie są teraz śpiewane.")
    choice("Ruchome okładki", AutoOnOff, TvPrefs.canvas, "Krótki film zamiast okładki, jeśli utwór go ma. Dekoduje się razem z muzyką.")
    val reduceBlur by AppSettings.reduceDynamicBlur.collectAsState()
    toggle("Mniej przezroczystości", reduceBlur, "Zamienia rozmyte tła na jednolite.", AppSettings::setReduceDynamicBlur)
    header("Okładki")
    choice("Ostrość okładek", listOf("auto" to "Automatycznie", "small" to "Oszczędna", "medium" to "Średnia", "large" to "Najlepsza"), TvPrefs.artwork, "Mniejsze okładki wczytują się szybciej i zajmują mniej pamięci.")
    choice("Pamięć na okładki", listOf(0 to "Automatycznie", 8 to "Mała", 15 to "Średnia", 25 to "Duża", 35 to "Największa"), TvPrefs.coverMemory, "Więcej: wracasz do obejrzanych okładek bez wczytywania. Działa od następnego startu.")
}

@Composable
private fun Rows.look(open: (Sheet) -> Unit) {
    val theme by TvSettings.tvTheme.collectAsState()
    choice("Motyw", AppThemeOption.entries.map { it.id to it.title }, AppThemeOption.fromId(theme).id, "Kolor tła wszystkich stron.", TvSettings::setTvTheme)
    choice("Kolor fokusu", TvLook.accents.map { it.id to it.title }, TvPrefs.accent, "Kolor przycisku i wiersza, na którym stoisz. „Z okładki” zmienia się z utworem.")
    choice("Siła koloru okładki", percents(0, 25, 40, 55, 70, 85), TvPrefs.tint, "Jak mocno tło bierze kolor grającego utworu.")
    choice("Moc szkła", listOf(0.5f to "Delikatna", 1f to "Zwykła", 1.6f to "Mocna", 2.4f to "Bardzo mocna"), TvPrefs.glass, "Jak widać pasek, przyciski i wiersze na tle.")
    choice("Krawędź szkła", listOf(0f to "Brak", 0.5f to "Delikatna", 1f to "Zwykła", 1.7f to "Mocna"), TvPrefs.rim, "Światło na górnej krawędzi przycisków i paska.")
    toggle("Nazwy przycisków odtwarzacza", TvPrefs.buttonNames, "Nazwa nad przyciskiem, na którym stoisz.")
    header("Tekst i rozmiar")
    choice("Czcionka", listOf("sf_pro" to "SF Pro", "google_sans" to "Google Sans", "system" to "Systemowa", "serif" to "Szeryfowa", "minecraft" to "Pikselowa"), TvPrefs.font, "Krój liter w całej aplikacji.")
    val scale by TvSettings.tvUiScale.collectAsState()
    choice("Rozmiar interfejsu", scales(0.8f, 0.9f, 1f, 1.1f, 1.2f, 1.3f, 1.4f), scale, "Powiększa albo zmniejsza całość.", TvSettings::setTvUiScale)
    header("Ekran")
    val rate by TvRefreshRateController.preference.collectAsState()
    action("Częstotliwość odświeżania", rate.label.substringBefore(" ("), "Jak często odświeża się ekran.") { open(Sheet.RefreshRate) }
}

private fun Rows.cards() {
    choice("Wielkość okładek", scales(0.8f, 0.9f, 1f, 1.15f, 1.3f, 1.5f), TvPrefs.cardSize, "Mniejsze: więcej naraz. Większe: lepiej widać z kanapy.")
    choice("Odstępy", listOf(8 to "Małe", 12 to "Mniejsze", 16 to "Zwykłe", 22 to "Większe", 30 to "Duże"), TvPrefs.cardGap, "Miejsce między okładkami w rzędzie.")
    choice("Rogi", listOf(0 to "Proste", 5 to "Lekko zaokrąglone", 10 to "Zwykłe", 16 to "Okrągłe", 24 to "Bardzo okrągłe"), TvPrefs.corners, "Zaokrąglenie okładek, przycisków i wierszy.")
    choice("Podpisy", listOf("full" to "Tytuł i wykonawca", "title" to "Sam tytuł", "none" to "Brak"), TvPrefs.captions, "Co stoi pod okładką.")
    header("Okładka, na której stoisz")
    choice("Wyróżnienie", listOf("lift" to "Uniesienie", "frame" to "Ramka", "glow" to "Poświata"), TvPrefs.focusStyle, "Ramka i poświata mają kolor fokusu z Wyglądu.")
    choice("Powiększenie", listOf(0f to "Brak", 0.5f to "Małe", 1f to "Zwykłe", 1.6f to "Duże"), TvPrefs.focusGrowth, "O ile rośnie wybrana okładka.")
}

private fun Rows.motion() {
    choice("Animacja startu", TvIntros, TvPrefs.intro, "Pokazuje się, zanim wczyta się pierwsza strona.")
    if (TvPrefs.intro.value == "split") choice("Czas opadania", (9..20).map { it / 10f to "${it / 10},${it % 10} s" }, TvPrefs.introTime, "Jak długo kurtyna spada z logo na dół.")
    choice("Zmiana strony", listOf("fade" to "Przenikanie", "rise" to "Z dołu", "slide" to "Z boku", "off" to "Bez animacji"), TvPrefs.pageTurn, "Jak pojawia się strona wybrana na pasku.")
    header("Ruchome tło")
    choice("Rodzaj", TvSkies, TvPrefs.sky, "Powoli porusza się za stronami. W odtwarzaczu też, gdy jego tło to „Tło aplikacji”.")
    choice("Siła", percents(30, 45, 60, 80, 100), TvPrefs.skyPower, "Jak wyraźnie je widać.")
}

private fun Rows.bar() {
    choice("Otwieraj na", listOf("HOME" to "Główna", "EXPLORE" to "Odkrywaj", "LIBRARY" to "Biblioteka", "SEARCH" to "Szukaj"), TvPrefs.startPage, "Pierwsza strona po uruchomieniu.")
    toggle("Strony zmieniają się z fokusem", TvPrefs.switchOnFocus, "Wyłącz, a strona zmieni się dopiero po OK. Pomaga na wolnych telewizorach.")
    toggle("Pasek zawsze widoczny", TvPrefs.barAlways, "Zostaje na górze także przy przewijaniu.")
    choice("Zegar", listOf("off" to "Wyłączony", "24" to "24 godziny", "12" to "12 godzin"), TvPrefs.clock, "Na pasku, obok konta.")
    header("Na pasku")
    toggle("Ikony obok nazw", TvPrefs.barIcons, "Małe ikony przy Głównej, Odkrywaj i Bibliotece.")
    toggle(TvDestination.EXPLORE.label, TvPrefs.showExplore, "Nowości, nastroje i gatunki.")
    toggle(TvDestination.LIBRARY.label, TvPrefs.showLibrary, "Twoje playlisty, albumy i wykonawcy.")
    toggle("Teraz odtwarzane", TvPrefs.showNowPlaying, "Przejście do ekranu z utworem.")
}

@Composable
private fun Rows.home(open: (Sheet) -> Unit) {
    toggle("Duży pierwszy rząd", TvPrefs.bigFirstRow, "Pierwszy rząd ma większe karty z kolorem okładki.")
    toggle("Ostatnio słuchane na górze", TvPrefs.recentFirst, "Rząd z historii Twojego konta przed poleconymi.")
    val noVideos by AppSettings.hideHomeVideos.collectAsState()
    toggle("Bez teledysków", noVideos, "Zostają same utwory, albumy i playlisty.", AppSettings::setHideHomeVideos)
    val hidden = TvPrefs.hiddenRows.value.split('\n').count { it.isNotBlank() }
    action("Rzędy", if (hidden == 0) "Wszystkie" else "Ukryte: $hidden", "Ukryj rzędy, których nie słuchasz.") { open(Sheet.HomeRows) }
}

@Composable
private fun Rows.player() {
    val style by TvSettings.tvPlayerStyle.collectAsState()
    choice("Tło", TvPlayerStyle.entries.map { it to it.label }, style, "Co jest za okładką i tekstem.", TvSettings::setTvPlayerStyle)
    choice("Przyciemnienie tła", percents(0, 12, 22, 35, 50, 65), TvPrefs.dim, "Ciemniej: tekst łatwiej przeczytać.")
    header("Okładka")
    choice("Kształt", listOf("rounded" to "Zaokrąglona", "square" to "Kwadrat", "disc" to "Obracająca się płyta"), TvPrefs.coverShape, "Płyta kręci się, gdy gra muzyka.")
    choice("Wielkość", scales(0.75f, 0.9f, 1f, 1.1f, 1.2f), TvPrefs.coverScale, "Rozmiar okładki na ekranie.")
    choice("Strona", listOf("left" to "Po lewej", "right" to "Po prawej"), TvPrefs.coverSide, "Tekst piosenki jest po drugiej stronie.")
    val canvas by AppSettings.animatedCanvas.collectAsState()
    toggle("Animowane okładki", canvas, "Pokazuje ruchomą okładkę, jeśli utwór ją ma. O tym, czy telewizor da radę, decyduje Wydajność.", AppSettings::setAnimatedCanvas)
    toggle("Tytuł pod okładką", TvPrefs.titleUnderCover, "Gdy przyciski są schowane.")
    header("Przyciski i czas")
    choice("Chowaj przyciski po", listOf(3 to "3 s", 5 to "5 s", 8 to "8 s", 15 to "15 s", 0 to "Nigdy"), TvPrefs.controlsTimeout, "Pasek i przyciski znikają, gdy nie używasz pilota.")
    toggle("Pozostały czas", TvPrefs.remaining, "Po prawej: ile zostało. Wyłączone: ile trwa utwór.")
    toggle("Zegar w odtwarzaczu", TvPrefs.playerClock, "Godzina w rogu ekranu.")
    val stats by AppSettings.showNerdStats.collectAsState()
    toggle("Szczegóły dźwięku", stats, "Kodek, przepływność i próbkowanie.", AppSettings::setShowNerdStats)
}

@Composable
private fun Rows.lyrics(open: (Sheet) -> Unit) {
    toggle("Pokazuj tekst", TvPrefs.lyricsOpen, "Tekst obok okładki, gdy utwór go ma.")
    val synced by AppSettings.syncedLyrics.collectAsState()
    toggle("Teksty na żywo", synced, "Tekst idzie razem z utworem, wers po wersie.", AppSettings::setSyncedLyrics)
    choice("Rozmiar tekstu", scales(0.7f, 0.85f, 1f, 1.2f, 1.4f, 1.6f), TvPrefs.lyricSize, "Wielkość liter w tekście piosenki.")
    val offset by AppSettings.lyricsOffsetMs.collectAsState()
    choice(
        "Przesunięcie", listOf(-2000, -1000, -500, -250, 0, 250, 500, 1000, 2000).map { it to if (it == 0) "Brak" else "%+.2f s".format(java.util.Locale.forLanguageTag("pl"), it / 1000f) },
        offset, "Gdy tekst spieszy się albo spóźnia, na przykład przez soundbar.", AppSettings::setLyricsOffsetMs,
    )
    header("Skąd")
    val sources by AppSettings.lyricsSources.collectAsState()
    action("Źródła tekstów", "Włączone: ${sources.size}", "Wybierz bazy z tekstami i ich kolejność.") { open(Sheet.LyricsSources) }
    val syllables by AppSettings.prioritizeSyllableSync.collectAsState()
    toggle("Najpierw słowo po słowie", syllables, "Szuka tekstu podświetlanego słowami, zanim weźmie zwykły.", AppSettings::setPrioritizeSyllableSync)
}

@Composable
private fun Rows.playback(open: (Sheet) -> Unit) {
    val quality by AppSettings.audioQualityWifi.collectAsState()
    choice("Jakość", listOf(AudioQuality.LOW to "Niska", AudioQuality.MEDIUM to "Średnia", AudioQuality.HIGH to "Wysoka", AudioQuality.LOSSLESS to "Najlepsza"), quality, "${quality.detail}. Zużycie: ${quality.hourly}.") {
        AppSettings.setAudioQualityWifi(it)
        // A TV on a phone's hotspot counts as mobile data; it is one setting here.
        AppSettings.setAudioQualityCellular(it)
    }
    val speed by AppSettings.playbackSpeed.collectAsState()
    choice("Szybkość", listOf(0.5f, 0.75f, 0.85f, 0.9f, 1f, 1.1f, 1.25f, 1.5f, 2f).map { it to if (it == 1f) "Zwykła" else "${it}×".replace('.', ',') }, speed, "Wolniej albo szybciej dla każdego utworu.", AppSettings::setPlaybackSpeed)
    val buffering by AppSettings.smartTrackBuffering.collectAsState()
    toggle("Pobieranie całego utworu z góry", buffering, "Trzyma cały grany utwór w pamięci, więc przewijanie i zaniki sieci nie przerywają muzyki. Potrzebuje wolnego miejsca.", AppSettings::setSmartTrackBuffering)
    header("Przejścia")
    val automix by AppSettings.smartFadeEnabled.collectAsState()
    val models by AutomixModels.state.collectAsState()
    action(
        "Automix",
        when (val m = models) {
            is AutomixModels.State.Downloading -> if (automix) "Pobieranie ${(m.fraction * 100).toInt()}%" else "Wył."
            AutomixModels.State.Failed -> if (automix) "Nie udało się pobrać" else "Wył."
            else -> if (automix) "Wł." else "Wył."
        },
        "Łączy utwory w rytmie, jak DJ. Sporo liczy, na słabym telewizorze lepiej zostawić wyłączony.",
    ) { AppSettings.setSmartFadeEnabled(!automix) }
    if (automix) {
        val mode by AppSettings.automixPerformanceMode.collectAsState()
        choice("Praca Automixu", listOf(AutomixPerformanceMode.EFFICIENT to "Oszczędna", AutomixPerformanceMode.BALANCED to "Zrównoważona", AutomixPerformanceMode.PERFORMANCE to "Szybka"), mode, "Ile rdzeni bierze analiza utworów.", AppSettings::setAutomixPerformanceMode)
        val sameAlbum by AppSettings.automixSameAlbum.collectAsState()
        toggle("Miksuj utwory z albumu", sameAlbum, "Miksuje też kolejne utwory z tego samego albumu, zamiast grać je bez przerw.", AppSettings::setAutomixSameAlbum)
    }
    val crossfade by AppSettings.crossfadeSeconds.collectAsState()
    choice("Płynne przejścia", listOf(0, 1, 2, 3, 4, 6, 8, 10, 12).map { it to if (it == 0) "Wyłączone" else "$it s" }, crossfade, "Jeden utwór cichnie, gdy drugi się zaczyna.", AppSettings::setCrossfadeSeconds)
    val silence by AppSettings.skipSilence.collectAsState()
    toggle("Pomijaj ciszę", silence, "Pomija ciszę na początku i końcu utworów.", AppSettings::setSkipSilence)
    header("Kolejka")
    val autoplay by AppSettings.autoplay.collectAsState()
    toggle("Autoodtwarzanie", autoplay, "Po końcu kolejki gra podobna muzyka.", AppSettings::setAutoplay)
    val fresh by AppSettings.dontRepeatSuggestions.collectAsState()
    toggle("Nie powtarzaj polecanych", fresh, "Autoodtwarzanie omija utwory, które już grały.", AppSettings::setDontRepeatSuggestions)
    header("Na noc")
    val deadline by SleepTimer.deadline.collectAsState()
    val afterTrack by SleepTimer.afterTrack.collectAsState()
    val left = deadline?.let { ((it - android.os.SystemClock.elapsedRealtime()) / 60_000L + 1).coerceAtLeast(1) }
    action("Wyłącznik czasowy", if (left != null) "Za $left min" else if (afterTrack) "Po utworze" else "Wył.", "Zatrzymuje muzykę po czasie albo po tym utworze.") { open(Sheet.Sleep) }
    val fade by AppSettings.sleepTimerFadeOut.collectAsState()
    toggle("Wyciszaj na koniec", fade, "Przed zatrzymaniem muzyka powoli cichnie.", AppSettings::setSleepTimerFadeOut)
}

@Composable
private fun Rows.sound(open: (Sheet) -> Unit) {
    val eq by AppSettings.equalizerEnabled.collectAsState()
    action("Korektor", if (eq) "Wł." else "Wył.", "Gotowe profile albo siedem pasm.") { open(Sheet.Equalizer) }
    val spatial by TvSettings.spatialAudioEnabled.collectAsState()
    toggle("Dźwięk przestrzenny", spatial, "Poszerza dźwięk stereo, jeśli telewizor to potrafi.") {
        TvSettings.setSpatialAudioEnabled(it)
        TvSpatialAudioEngine.setEnabled(it)
    }
    val loudness by AppSettings.loudnessNormalization.collectAsState()
    toggle("Wyrównanie głośności", loudness, "Wszystkie utwory grają z podobną głośnością.", AppSettings::setLoudnessNormalization)
    val balance by AppSettings.equalizerBalance.collectAsState()
    choice("Balans", listOf(-0.6f to "Mocno w lewo", -0.3f to "W lewo", 0f to "Środek", 0.3f to "W prawo", 0.6f to "Mocno w prawo"), balance, "Gdy siedzisz bliżej jednego głośnika. Działa przy włączonym korektorze.", AppSettings::setEqualizerBalance)
    header("Wyjście")
    val atmos by AppSettings.dolbyAtmos.collectAsState()
    toggle("Dolby Atmos", atmos, "Wybiera wersję Atmos, gdy utwór ją ma.", AppSettings::setDolbyAtmos)
    val dac by AppSettings.preferUsbDac.collectAsState()
    toggle("USB DAC", dac, "Wysyła dźwięk do podłączonego przetwornika USB.", AppSettings::setPreferUsbDac)
}

private fun Rows.remote() {
    choice("Przewijanie o", listOf(5, 10, 15, 30, 60).map { it to "$it s" }, TvPrefs.scrubStep, "O ile przesuwa jedno naciśnięcie strzałki na pasku.")
    choice("Strzałki, gdy przyciski są schowane", listOf("track" to "Zmieniają utwór", "seek" to "Przewijają"), TvPrefs.stageArrows, "W lewo i w prawo na ekranie z utworem.")
    toggle("Cyfry skaczą po utworze", TvPrefs.digits, "0 to początek, 5 to połowa, 9 prawie koniec.")
    choice("CH + i CH −", listOf("track" to "Zmieniają utwór", "off" to "Nic"), TvPrefs.channelKeys, "Przyciski kanałów, na każdej stronie.")
    header("Kolorowe przyciski")
    val actions = TvKeyAction.entries.map { it.id to it.title }
    choice("Czerwony", actions, TvPrefs.redKey, "Działa na każdej stronie, jeśli pilot go ma.")
    choice("Zielony", actions, TvPrefs.greenKey, "Działa na każdej stronie, jeśli pilot go ma.")
    choice("Żółty", actions, TvPrefs.yellowKey, "Działa na każdej stronie, jeśli pilot go ma.")
    choice("Niebieski", actions, TvPrefs.blueKey, "Działa na każdej stronie, jeśli pilot go ma.")
}

private fun Rows.rest() {
    choice("Wygaszacz po", listOf(0 to "Wyłączony", 1 to "1 min", 3 to "3 min", 5 to "5 min", 10 to "10 min", 20 to "20 min", 30 to "30 min"), TvPrefs.ambientAfter, "Gdy gra muzyka i nie używasz pilota. Chroni ekran przed wypaleniem.")
    choice("Wygląd wygaszacza", listOf("cover" to "Okładka i zegar", "clock" to "Zegar i tytuł", "black" to "Czarny ekran"), TvPrefs.ambientStyle, "Co pół minuty zmienia miejsce.")
    action("Pokaż teraz", blurb = "Dowolny przycisk go zamyka.") { TvRemote.ambient = true }
    toggle("Nie usypiaj telewizora", TvPrefs.keepAwake, "Ekran nie gaśnie, dopóki gra muzyka, także na innych stronach.")
    header("Wejście i wyjście")
    toggle("Graj po uruchomieniu", TvPrefs.resume, "Od razu gra to, co ostatnio.")
    toggle("Graj dalej po wyjściu", TvPrefs.playAfterExit, "Muzyka gra w tle, gdy zamkniesz aplikację przyciskiem Wstecz.")
    toggle("Pytaj przed wyjściem", TvPrefs.confirmExit, "Wstecz trzeba nacisnąć dwa razy.")
}

@Composable
private fun Rows.storage(open: (Sheet) -> Unit) {
    val context = LocalContext.current
    val gb = 1024L * 1024 * 1024
    val limit by AppSettings.audioCacheLimitBytes.collectAsState()
    choice("Miejsce na muzykę", listOf(gb / 2 to "0,5 GB", gb to "1 GB", 2 * gb to "2 GB", 4 * gb to "4 GB", 8 * gb to "8 GB", 10 * gb to "10 GB"), limit, "Słuchane utwory zostają na dysku i drugi raz grają bez internetu.", AppSettings::setAudioCacheLimitBytes)
    var cleared by remember { mutableStateOf("") }
    action("Wyczyść zapisaną muzykę", cleared.takeIf { it == "music" }?.let { "Wyczyszczono" }, "Pobranych utworów to nie rusza.") { AudioCache.clear { cleared = "music" } }
    action("Wyczyść okładki", cleared.takeIf { it == "covers" }?.let { "Wyczyszczono" }, "Wczytają się ponownie z internetu.") {
        SingletonImageLoader.get(context).let {
            it.memoryCache?.clear()
            it.diskCache?.clear()
        }
        cleared = "covers"
    }
    header("Połączenia")
    action("Scrobblowanie", blurb = "Last.fm i ListenBrainz.") { open(Sheet.Scrobbling) }
}

private fun Rows.about(newer: String?, onRunSetupAgain: () -> Unit, open: (Sheet) -> Unit) {
    if (newer != null) action("Aktualizacja", "Dostępna: $newer", "Pobierz i zainstaluj nową wersję FH Music na TV.") { open(Sheet.Update) }
    action("Wersja", BuildConfig.VERSION_NAME, "Licencja i autorzy. Nowa wersja pokaże się sama.") { open(Sheet.About) }
    action("Skonfiguruj ponownie", blurb = "Przejdź pierwszą konfigurację jeszcze raz.", onClick = onRunSetupAgain)
    action("Przywróć ustawienia TV", blurb = "Wygląd, wydajność, pasek, pilot i wygaszacz jak po instalacji. Konto i muzyka zostają.", destructive = true) { TvPrefs.reset() }
}
