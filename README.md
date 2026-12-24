<div align="center">

<img src="docs/img/baner.png" alt="FH Music" width="100%" />

<br/>
<br/>

[![Wersja](https://img.shields.io/github/v/release/Alixsmx/FHmusic?style=for-the-badge&label=wersja&labelColor=0C0B0D&color=FF4A26)](https://github.com/Alixsmx/FHmusic/releases/latest)
[![Pobrania](https://img.shields.io/github/downloads/Alixsmx/FHmusic/total?style=for-the-badge&label=pobrania&labelColor=0C0B0D&color=2B3CFF)](https://github.com/Alixsmx/FHmusic/releases)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-A8F0C6?style=for-the-badge&labelColor=0C0B0D)
[![Discord](https://img.shields.io/badge/Discord-dołącz-FFC21A?style=for-the-badge&logo=discord&logoColor=white&labelColor=0C0B0D)](https://discord.gg/vkRAj2PfSE)

**[Pobierz](#pobierz)** · **[Replay](#replay)** · **[Funkcje](#funkcje)** · **[Bezpieczeństwo](#bezpieczeństwo)** · **[Pytania](#pytania)**

</div>

Odtwarzacz muzyki na Androida, w całości po polsku. YouTube Music, playlisty ze Spotify i pliki z telefonu w jednym miejscu, a na Discordzie widać, czego właśnie słuchasz.

## Pobierz

### [⬇ Pobierz najnowszy APK](https://github.com/Alixsmx/FHmusic/releases/latest)

1. Pobierz plik `FHMusic-vX.Y.Z.apk`. Pasuje do każdego telefonu z Androidem 8.0 lub nowszym.
2. Otwórz go i pozwól telefonowi na instalację z tego źródła.
3. Zaloguj się albo pomiń logowanie i słuchaj.

## Replay

<img src="docs/img/replay.gif" alt="Replay w ruchu" width="100%" />

<img src="docs/img/plakaty.png" alt="Przykładowe strony Replay" width="100%" />

Twój rok jako kolorowe plakaty, które przewijasz w dół. Litery falują, liczby się rozpędzają, a niektórych stron można dotknąć:

- **zgadnij**, który utwór był numerem jeden,
- **zakręć płytą** z utworem roku,
- **przerzuć albumy** w skrzynce,
- **odwróć kartę** i sprawdź, jakim jesteś słuchaczem,
- **wybierz kolor plakatu** i wyślij go znajomym.

Replay całego roku pojawia się na stronie głównej w grudniu. Tydzień, miesiąc i całą historię obejrzysz w każdej chwili z Biblioteki.

## Funkcje

<table>
  <tr>
    <td width="50%"><img src="docs/img/odtwarzacz.png" alt="Odtwarzacz" /></td>
    <td width="50%"><img src="docs/img/discord.png" alt="Status na Discordzie" /></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/img/biblioteka.png" alt="Czas słuchania w Bibliotece" /></td>
    <td width="50%"><img src="docs/img/aktualizacje.png" alt="Aktualizacje w aplikacji" /></td>
  </tr>
</table>

| Muzyka | Wygoda |
| :-- | :-- |
| YouTube Music z Twoim kontem, playlistami i polubionymi | Pobieranie do wybranego folderu |
| Import playlist i polubionych ze Spotify | Teksty piosenek zsynchronizowane z muzyką |
| Pliki z telefonu | Korektor, płynne przejścia i Automix |
| Radio i miksy dobrane do Ciebie | Widżety, Android Auto i Wear OS |

<img src="docs/img/ustawienia.png" alt="Ustawienia aplikacji" width="100%" />

> [!NOTE]
> Status na Discordzie działa przez zalogowanie się kontem Discord w aplikacji. To nieoficjalny sposób, więc korzystasz z niego na własną odpowiedzialność.

## Bezpieczeństwo

Nie musisz wierzyć na słowo. Wszystko poniżej da się sprawdzić w tym repozytorium.

| | |
| :-- | :-- |
| **Otwarty kod** | Każda linijka aplikacji jest tutaj, publicznie. |
| **APK powstaje z tego kodu** | Wersje od 1.1.0 buduje i publikuje [GitHub Actions](https://github.com/Alixsmx/FHmusic/actions/workflows/release.yml), a każdy przebieg jest publiczny. |
| **Jeden podpis** | Wszystkie wersje mają ten sam klucz. Android odrzuci aktualizację podpisaną innym. |
| **Sprawdzane pobieranie** | Aplikacja porównuje sumę SHA-256 aktualizacji z tą na GitHubie, zanim ją zainstaluje. |
| **Bez reklam i śledzenia** | Aplikacja nie ma reklam, płatności ani narzędzi analitycznych. |
| **Historia zostaje u Ciebie** | Statystyki i Replay liczą się na telefonie. |

<details>
<summary><b>Po co aplikacji uprawnienia?</b></summary>
<br/>

| Uprawnienie | Do czego |
| :-- | :-- |
| Internet i stan sieci | odtwarzanie, okładki, teksty i jakość zależna od połączenia |
| Praca w tle | muzyka przy zgaszonym ekranie i pobieranie |
| Powiadomienia | sterowanie muzyką, pobieranie i informacja o nowej wersji |
| Muzyka i pliki audio | granie utworów zapisanych w telefonie |
| Bluetooth | rozpoznanie słuchawek i wznawianie po połączeniu |
| Instalowanie aplikacji | aktualizacje FH Music, zawsze za Twoją zgodą |

</details>

<details>
<summary><b>Z czym łączy się aplikacja?</b></summary>
<br/>

- **YouTube Music:** muzyka, wyszukiwanie i Twoje konto,
- **serwisy z tekstami i gatunkami:** dostają tytuł i wykonawcę utworu,
- **GitHub:** sprawdzanie i pobieranie nowych wersji,
- **Spotify, Discord, ListenBrainz:** tylko gdy sam połączysz konto,
- **Wspólne słuchanie:** osobny serwer, tylko gdy z niego korzystasz.

Logujesz się na stronach tych serwisów. Dane logowania nie trafiają do autora aplikacji.

</details>

<details>
<summary><b>Jak sprawdzić, że APK jest prawdziwy?</b></summary>
<br/>

Odcisk SHA-256 klucza, którym podpisana jest każda wersja:

```
c08ee6bc7b0eb2a5c57044627e67d2508ea8b8f17e6dc067e960bdaeebe44393
```

Porównaj go z wynikiem `apksigner verify --print-certs plik.apk`. Pobieraj FH Music tylko z tego repozytorium.

</details>

## Aktualizacje

Aplikacja szuka nowej wersji przy starcie, po powrocie na ekran i w tle, a potem pokazuje listę zmian i instaluje ją po Twojej zgodzie. Sprawdzisz też ręcznie: **Ustawienia → Sprawdź aktualizacje**. Historia zmian: [CHANGELOG.md](CHANGELOG.md).

## Pytania

<details>
<summary><b>Telefon ostrzega przed instalacją. To normalne?</b></summary>
<br/>
Tak. Android pokazuje to przy każdej aplikacji spoza Sklepu Play. Wystarczy raz pozwolić przeglądarce na instalowanie.
</details>

<details>
<summary><b>Muszę się logować?</b></summary>
<br/>
Nie. Logowanie dodaje Twoje playlisty, polubione i polecane utwory.
</details>

<details>
<summary><b>Czy aktualizacja usunie moje dane?</b></summary>
<br/>
Nie. Playlisty, pobrane utwory i statystyki zostają.
</details>

<details>
<summary><b>Gdzie są pobrane utwory?</b></summary>
<br/>
W folderze <code>Music/FH Music</code>. Zmienisz go w Ustawienia → Pobrane.
</details>

<details>
<summary><b>Nie widzę Replay na stronie głównej</b></summary>
<br/>
Przycisk pojawia się w grudniu. W pozostałe miesiące otwórz Replay z Biblioteki.
</details>

## Społeczność

**[Dołącz na Discord](https://discord.gg/vkRAj2PfSE)**, żeby zobaczyć nowości i podrzucić pomysł. Błędy zgłaszaj tam albo w [Issues](https://github.com/Alixsmx/FHmusic/issues): podaj model telefonu, wersję Androida i co się stało.

---

<div align="center">

**FH Music** rozwija [Alixsmx](https://github.com/Alixsmx)

<sub>Utwory i dane na zrzutach są przykładowe. Projekt nie jest powiązany z YouTube, Google, Spotify ani Discordem.<br/>Licencja <a href="LICENSE">GPL-3.0</a> · <a href="NOTICE">informacje prawne</a></sub>

</div>
