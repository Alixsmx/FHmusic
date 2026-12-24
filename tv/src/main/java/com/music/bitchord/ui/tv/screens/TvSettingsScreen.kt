package com.music.bitchord.ui.tv.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.music.bitchord.BuildConfig
import com.music.bitchord.data.AppUpdateChecker
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.TvSettings
import com.music.bitchord.ui.MainViewModel
import com.music.bitchord.ui.tv.TvAppMark
import com.music.bitchord.ui.tv.audio.TvSpatialAudioEngine
import com.music.bitchord.ui.tv.components.TvChromePinned
import com.music.bitchord.ui.tv.components.TvListHeader
import com.music.bitchord.ui.tv.components.TvListRow
import com.music.bitchord.ui.tv.dialogs.TvAboutDialog
import com.music.bitchord.ui.tv.dialogs.TvEqualizerDialog
import com.music.bitchord.ui.tv.dialogs.TvLyricsSourcesDialog
import com.music.bitchord.ui.tv.dialogs.TvRefreshRateDialog
import com.music.bitchord.ui.tv.dialogs.TvScrobbleDialog
import com.music.bitchord.data.settings.TvPlayerStyle
import com.music.bitchord.ui.tv.dialogs.TvThemeDialog
import com.music.bitchord.ui.tv.dialogs.TvUpdateDialog
import com.music.bitchord.ui.tv.display.TvRefreshRateController
import com.music.bitchord.ui.tv.personalization.AppThemeOption
import com.music.bitchord.ui.tv.theme.TvDimensions
import com.music.bitchord.ui.tv.theme.TvGlass
import com.music.bitchord.ui.tv.theme.TvType

// Discord Rich Presence is hidden on TV for now; TvDiscordDialog is kept for when it returns.
private enum class SettingsSheet { Theme, RefreshRate, Equalizer, Scrobbling, LyricsSources, Update, About }

private const val DefaultBlurb = "Odtwarzanie, dźwięk i ekran FH Music na tym telewizorze."

/**
 * Settings, as tvOS lays it out: the app on the left with a plain description of
 * whatever row has focus, the grouped rows on the right. Values are written out
 * ("On", "6 s") and change in place on select; rows that need a choice open one.
 */
@Composable
fun TvSettingsScreen(
    viewModel: MainViewModel,
    onOpenAccount: () -> Unit,
    onRunSetupAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvChromePinned()
    val signedIn by viewModel.signedIn.collectAsState()
    val account by viewModel.account.collectAsState()

    val automix by AppSettings.smartFadeEnabled.collectAsState()
    val automixModels by com.music.bitchord.playback.smart.AutomixModels.state.collectAsState()
    val crossfade by AppSettings.crossfadeSeconds.collectAsState()
    val autoplay by AppSettings.autoplay.collectAsState()
    val skipSilence by AppSettings.skipSilence.collectAsState()
    val eqEnabled by AppSettings.equalizerEnabled.collectAsState()
    val spatial by TvSettings.spatialAudioEnabled.collectAsState()
    val loudness by AppSettings.loudnessNormalization.collectAsState()
    val usbDac by AppSettings.preferUsbDac.collectAsState()
    val syncedLyrics by AppSettings.syncedLyrics.collectAsState()
    val lyricsSources by AppSettings.lyricsSources.collectAsState()
    val canvas by AppSettings.animatedCanvas.collectAsState()
    val lyricsCanvas by TvSettings.tvLyricsCanvasEnabled.collectAsState()
    val nerdStats by AppSettings.showNerdStats.collectAsState()
    val themeId by TvSettings.tvTheme.collectAsState()
    val playerStyle by TvSettings.tvPlayerStyle.collectAsState()
    val uiScale by TvSettings.tvUiScale.collectAsState()
    val refreshRate by TvRefreshRateController.preference.collectAsState()
    val reduceMotion by AppSettings.reduceAnimation.collectAsState()
    val reduceTransparency by AppSettings.reduceDynamicBlur.collectAsState()

    var blurb by remember { mutableStateOf(DefaultBlurb) }
    var sheet by remember { mutableStateOf<SettingsSheet?>(null) }
    val update by AppUpdateChecker.available.collectAsState()

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(top = TvDimensions.ContentTop),
    ) {
        Column(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            TvAppMark(size = 120.dp)
            Spacer(modifier = Modifier.height(22.dp))
            AnimatedContent(
                targetState = blurb,
                transitionSpec = { fadeIn().togetherWith(fadeOut()) },
                label = "settingsBlurb",
            ) { text ->
                Text(
                    text = text,
                    style = TvType.Callout,
                    color = TvGlass.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 272.dp),
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(end = TvDimensions.SafeMarginHorizontal, bottom = 38.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            item { TvListHeader("Konto") }
            item {
                TvListRow(
                    title = "YouTube Music",
                    value = if (signedIn) account?.name ?: "Zalogowano" else "Zaloguj się",
                    onFocused = { blurb = "Z tego konta pochodzą biblioteka, playlisty i polecane." },
                    onClick = onOpenAccount,
                )
            }

            item { TvListHeader("Odtwarzanie") }
            item {
                TvListRow(
                    title = "Automix",
                    // Its models are fetched on first use; until then songs crossfade normally.
                    value = when (val models = automixModels) {
                        is com.music.bitchord.playback.smart.AutomixModels.State.Downloading ->
                            if (automix) "Pobieranie ${(models.fraction * 100).toInt()}%" else onOff(false)
                        com.music.bitchord.playback.smart.AutomixModels.State.Failed ->
                            if (automix) "Nie udało się pobrać" else onOff(false)
                        else -> onOff(automix)
                    },
                    onFocused = { blurb = "Łączy utwory w rytmie, jak DJ." },
                    onClick = { AppSettings.setSmartFadeEnabled(!automix) },
                )
            }
            item {
                TvListRow(
                    title = "Płynne przejścia",
                    value = if (crossfade > 0) "$crossfade s" else "Wył.",
                    onFocused = { blurb = "Jeden utwór cichnie, gdy drugi się zaczyna. Wybierz, aby zmienić długość." },
                    onClick = {
                        AppSettings.setCrossfadeSeconds(
                            when (crossfade) {
                                0 -> 3
                                3 -> 6
                                6 -> 10
                                else -> 0
                            },
                        )
                    },
                )
            }
            item {
                TvListRow(
                    title = "Autoodtwarzanie",
                    value = onOff(autoplay),
                    onFocused = { blurb = "Po końcu kolejki gra podobna muzyka." },
                    onClick = { AppSettings.setAutoplay(!autoplay) },
                )
            }
            item {
                TvListRow(
                    title = "Pomijaj ciszę",
                    value = onOff(skipSilence),
                    onFocused = { blurb = "Pomija ciszę na początku i końcu utworów." },
                    onClick = { AppSettings.setSkipSilence(!skipSilence) },
                )
            }

            item { TvListHeader("Dźwięk") }
            item {
                TvListRow(
                    title = "Korektor",
                    value = onOff(eqEnabled),
                    onFocused = { blurb = "Ustaw brzmienie gotowym profilem albo siedmioma pasmami." },
                    onClick = { sheet = SettingsSheet.Equalizer },
                )
            }
            item {
                TvListRow(
                    title = "Dźwięk przestrzenny",
                    value = onOff(spatial),
                    onFocused = { blurb = "Poszerza dźwięk stereo, jeśli telewizor to potrafi." },
                    onClick = {
                        TvSettings.setSpatialAudioEnabled(!spatial)
                        TvSpatialAudioEngine.setEnabled(!spatial)
                    },
                )
            }
            item {
                TvListRow(
                    title = "Wyrównanie głośności",
                    value = onOff(loudness),
                    onFocused = { blurb = "Wszystkie utwory grają z podobną głośnością." },
                    onClick = { AppSettings.setLoudnessNormalization(!loudness) },
                )
            }
            item {
                TvListRow(
                    title = "USB DAC",
                    value = onOff(usbDac),
                    onFocused = { blurb = "Wysyła dźwięk bez zmian do podłączonego przetwornika USB." },
                    onClick = { AppSettings.setPreferUsbDac(!usbDac) },
                )
            }

            item { TvListHeader("Teraz odtwarzane") }
            item {
                TvListRow(
                    title = "Teksty na żywo",
                    value = onOff(syncedLyrics),
                    onFocused = { blurb = "Tekst, który idzie razem z utworem, wers po wersie." },
                    onClick = { AppSettings.setSyncedLyrics(!syncedLyrics) },
                )
            }
            item {
                TvListRow(
                    title = "Źródła tekstów",
                    value = "Włączone: ${lyricsSources.size}",
                    onFocused = { blurb = "Wybierz bazy z tekstami i ich kolejność." },
                    onClick = { sheet = SettingsSheet.LyricsSources },
                )
            }
            item {
                TvListRow(
                    title = "Animowane okładki",
                    value = onOff(canvas),
                    onFocused = { blurb = "Pokazuje ruchomą okładkę za odtwarzaczem, jeśli utwór ją ma." },
                    onClick = { AppSettings.setAnimatedCanvas(!canvas) },
                )
            }
            item {
                TvListRow(
                    title = "Animowane okładki pod tekstem",
                    value = onOff(lyricsCanvas),
                    onFocused = { blurb = "Animowana okładka gra dalej pod tekstem na pełnym ekranie." },
                    onClick = { TvSettings.setTvLyricsCanvasEnabled(!lyricsCanvas) },
                )
            }
            item {
                TvListRow(
                    title = "Szczegóły dźwięku",
                    value = onOff(nerdStats),
                    onFocused = { blurb = "Pokazuje kodek, przepływność i próbkowanie." },
                    onClick = { AppSettings.setShowNerdStats(!nerdStats) },
                )
            }

            item { TvListHeader("Ekran") }
            item {
                TvListRow(
                    title = "Wygląd",
                    value = AppThemeOption.fromId(themeId).title,
                    onFocused = { blurb = "Tło stron FH Music." },
                    onClick = { sheet = SettingsSheet.Theme },
                )
            }
            item {
                TvListRow(
                    title = "Tło odtwarzacza",
                    value = playerStyle.label,
                    onFocused = { blurb = "Tło za utworem: kolory okładki albo czysta czerń." },
                    onClick = {
                        val styles = TvPlayerStyle.entries
                        TvSettings.setTvPlayerStyle(styles[(playerStyle.ordinal + 1) % styles.size])
                    },
                )
            }
            item {
                TvListRow(
                    title = "Rozmiar interfejsu",
                    value = "${(uiScale * 100).toInt()}%",
                    onFocused = { blurb = "Powiększa lub zmniejsza całość. Wybierz, aby zmienić rozmiar." },
                    onClick = {
                        val steps = listOf(0.8f, 0.9f, 1f, 1.1f, 1.2f, 1.3f)
                        val next = steps.firstOrNull { it > uiScale + 0.01f } ?: steps.first()
                        TvSettings.setTvUiScale(next)
                    },
                )
            }
            item {
                TvListRow(
                    title = "Częstotliwość odświeżania",
                    value = refreshRate.label.substringBefore(" ("),
                    onFocused = { blurb = "Jak często odświeża się ekran podczas przeglądania." },
                    onClick = { sheet = SettingsSheet.RefreshRate },
                )
            }
            item {
                TvListRow(
                    title = "Mniej animacji",
                    value = onOff(reduceMotion),
                    onFocused = { blurb = "Uspokaja ruchome tło i ozdobne animacje." },
                    onClick = { AppSettings.setReduceAnimation(!reduceMotion) },
                )
            }
            item {
                TvListRow(
                    title = "Mniej przezroczystości",
                    value = onOff(reduceTransparency),
                    onFocused = { blurb = "Zamienia rozmyte tła na jednolite. Pomaga na wolniejszych telewizorach." },
                    onClick = { AppSettings.setReduceDynamicBlur(!reduceTransparency) },
                )
            }

            item { TvListHeader("Połączenia") }
            item {
                TvListRow(
                    title = "Scrobblowanie",
                    onFocused = { blurb = "Last.fm i ListenBrainz." },
                    onClick = { sheet = SettingsSheet.Scrobbling },
                )
            }

            item { TvListHeader("Ogólne") }
            if (update != null) {
                item {
                    TvListRow(
                        title = "Aktualizacja",
                        value = "Dostępna: ${update?.version.orEmpty()}",
                        onFocused = { blurb = "Pobierz i zainstaluj nową wersję FH Music na TV." },
                        onClick = { sheet = SettingsSheet.Update },
                    )
                }
            }
            item {
                TvListRow(
                    title = "Skonfiguruj ponownie",
                    onFocused = { blurb = "Przejdź pierwszą konfigurację jeszcze raz." },
                    onClick = onRunSetupAgain,
                )
            }
            item {
                TvListRow(
                    title = "O aplikacji",
                    value = BuildConfig.VERSION_NAME,
                    onFocused = { blurb = DefaultBlurb },
                    onClick = { sheet = SettingsSheet.About },
                )
            }
        }
    }

    when (sheet) {
        SettingsSheet.Theme -> TvThemeDialog(onDismiss = { sheet = null })
        SettingsSheet.RefreshRate -> TvRefreshRateDialog(onDismiss = { sheet = null })
        SettingsSheet.Equalizer -> TvEqualizerDialog(onDismiss = { sheet = null })
        SettingsSheet.Scrobbling -> TvScrobbleDialog(onDismiss = { sheet = null })
        SettingsSheet.LyricsSources -> TvLyricsSourcesDialog(onDismiss = { sheet = null })
        SettingsSheet.Update -> update?.let { TvUpdateDialog(update = it, onDismiss = { sheet = null }) }
        SettingsSheet.About -> TvAboutDialog(onDismiss = { sheet = null })
        null -> Unit
    }
}

private fun onOff(value: Boolean) = if (value) "On" else "Wył."
