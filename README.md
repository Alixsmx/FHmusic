<p align="center"><img src="Logo.png" width="140" alt="FH Music"></p>
<h1 align="center">FH Music</h1>
<p align="center">Odtwarzacz muzyki na Androida, w całości po polsku.</p>
<p align="center"><a href="https://github.com/Alixsmx/FHmusic/releases/latest"><b>⬇ Pobierz najnowszy APK</b></a></p>

- muzyka z YouTube Music, logowanie na swoje konto, playlisty i polubione,
- import playlist i polubionych utworów ze Spotify,
- pobieranie utworów do wybranego folderu,
- status na Discordzie: okładka, tytuł, wykonawca, czas i link do pobrania aplikacji,
- teksty piosenek, korektor, Automix, widżety, Android Auto i Wear OS,
- aktualizacje prosto w aplikacji.

## Instalacja
Pobierz `FHMusic-vX.Y.Z.apk` i pozwól telefonowi na instalację z tego źródła. Wymagany Android 8.0 lub nowszy.

## Nowa wersja
1. Podnieś `bitchordVersionCode` i `bitchordVersionName` w `build.gradle.kts`.
2. Opisz zmiany w `CHANGELOG.md` (ten tekst zobaczą użytkownicy w oknie aktualizacji).
3. Wyślij na `main`. GitHub Actions zbuduje APK i opublikuje wydanie.

Wymaga sekretów repozytorium `KEYSTORE_BASE64` i `KEYSTORE_PASSWORD`. Bez nich wydanie trzeba dodać ręcznie, podpisane tym samym kluczem.

Budowanie lokalne: JDK 17+, `./gradlew :app:assembleProdRelease`.

## Licencja
FH Music to zmodyfikowana wersja [BitChord](https://github.com/kushagrasinghx/BitChord) 1.11.1 (autor: Kushagra Singh i współtwórcy), zmieniona w grudniu 2026: nazwa, ikona, język, źródło aktualizacji, folder pobierania. Całość na licencji [GPL-3.0](LICENSE).

Projekt nie jest powiązany z YouTube, Google, Spotify ani Discordem.
