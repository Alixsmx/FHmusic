// Wszystkie ustawienia w jednym miejscu: [klucz, rodzaj, nazwa, opis, domyślnie, dane]. Widok i wyszukiwarka robią się z tej listy.
const EQ = { Płasko: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0], 'Więcej basu': [7, 6, 5, 3, 1, 0, 0, 0, 0, 0], 'Mniej basu': [-6, -5, -4, -2, 0, 0, 0, 0, 0, 0], Wokal: [-2, -2, -1, 1, 3, 4, 4, 2, 1, 0], Rock: [5, 4, 2, 0, -1, 0, 2, 3, 4, 4], Pop: [-1, 1, 3, 4, 3, 0, -1, -1, 1, 2], 'Hip-hop': [6, 5, 3, 2, -1, -1, 1, 0, 2, 3], Elektronika: [6, 5, 1, 0, -2, 1, 1, 2, 4, 5], Klasyka: [4, 3, 2, 1, -1, -1, 0, 2, 3, 4], Akustyka: [4, 3, 2, 1, 2, 2, 3, 3, 2, 1], Noc: [-4, -3, -1, 0, 2, 3, 2, 0, -2, -4], Głośnik: [-6, -2, 2, 4, 3, 1, 1, 2, 3, 2] };
const AKCENTY = { Biały: '#ffffff', Czerwony: '#ff453a', Różowy: '#ff6bb0', Pomarańczowy: '#ff9f0a', Żółty: '#ffd60a', Zielony: '#30d158', Morski: '#40c8e0', Niebieski: '#4da3ff', Fioletowy: '#b28cff' };
const MOTYWY = { czarny: ['Czarny', '#000000', '#0b0b0c', '#19191b', '#252528'], grafit: ['Grafit', '#0c0c0e', '#17171a', '#232327', '#303035'] };
const OPCJE = [
  { nazwa: 'Wygląd', lista: [
    ['szklo', 'wl', 'Liquid Glass', 'Czarne szkło z jasną krawędzią, które załamuje to, co jest pod nim.', true],
    ['szkloMoc', 'suwak', 'Moc szkła', 'Mniej: matowe. Więcej: przezroczyste.', 60, { min: 0, max: 100, jed: '%', gdy: 'szklo' }],
    ['szkloSoczewka', 'wl', 'Załamanie na krawędziach', 'Wyłącz na słabszej karcie graficznej.', true, { gdy: 'szklo' }],
    ['motyw', 'wybor', 'Motyw', '', 'czarny', { z: Object.entries(MOTYWY).map(([k, m]) => [k, m[0]]) }],
    ['akcent', 'kolor', 'Kolor akcentu', 'Przyciski, suwaki i zaznaczenia.', '#ffffff'],
    ['akcentOkladka', 'wl', 'Akcent z okładki', 'Kolor zmienia się z każdym utworem.', false],
    ['tlo', 'wybor', 'Tło stron', 'Poświata u góry list.', 'brak', { z: [['brak', 'Czarne'], ['okladka', 'Kolor okładki']] }],
    ['promien', 'suwak', 'Zaokrąglenie', 'Rogi paneli i okładek.', 18, { min: 0, max: 26, jed: ' px' }],
    ['skala', 'suwak', 'Rozmiar wszystkiego', 'Większy interfejs na dużym ekranie.', 100, { min: 80, max: 140, krok: 5, jed: '%', koniec: true }],
    ['czcionka', 'wybor', 'Czcionka nagłówków', '', 'fh', { z: [['fh', 'FH Music'], ['system', 'Systemowa'], ['okragla', 'Okrągła']] }],
    ['gestosc', 'wybor', 'Listy', 'Ile utworów mieści się na ekranie.', 'normalne', { z: [['luzne', 'Luźne'], ['normalne', 'Normalne'], ['zwarte', 'Zwarte']] }],
  ] },
  { nazwa: 'Układ i animacje', lista: [
    ['plywa', 'wl', 'Pływający odtwarzacz', 'Pasek unosi się nad stroną, zamiast zajmować dół okna.', true],
    ['chowaj', 'wl', 'Zwijaj odtwarzacz przy przewijaniu', 'Pasek ściąga się w kroplę i wraca, gdy przewiniesz w górę albo najedziesz myszką.', true, { gdy: 'plywa' }],
    ['ruch', 'wybor', 'Animacje', 'Sprężystość przycisków, stron i paneli.', 'pelne', { z: [['pelne', 'Sprężyste'], ['lekkie', 'Spokojne'], ['brak', 'Wyłączone']] }],
    ['prawa', 'wl', 'Panel z prawej', 'Obraz z YouTube, kolejka i tekst.', true],
    ['numery', 'wl', 'Numery utworów', '', true],
    ['powitanie', 'wl', 'Powitanie na stronie głównej', '', true],
    ['podobne', 'wl', 'Podobne do słuchanych', 'Półki na stronie głównej ułożone z tego, co ostatnio grało.', true],
  ] },
  { nazwa: 'Dźwięk', lista: [
    ['eqWl', 'wl', 'Korektor', 'Działa dla YouTube i plików z komputera.', false],
    ['eq', 'eq', 'Pasma', 'Przeciągnij suwaki albo wybierz gotowe ustawienie.', EQ.Płasko, { gdy: 'eqWl' }],
    ['bas', 'suwak', 'Wzmocnienie basu', '', 0, { min: 0, max: 12, jed: ' dB' }],
    ['wyrownaj', 'wl', 'Wyrównaj głośność', 'Ciche utwory są głośniejsze, a głośne nie straszą.', false],
    ['balans', 'suwak', 'Balans', 'Lewe i prawe ucho.', 0, { min: -100, max: 100, krok: 5 }],
    ['mono', 'wl', 'Dźwięk mono', 'To samo w obu słuchawkach.', false],
    ['cisza', 'wl', 'Pomijaj ciszę', 'Przyspiesza przerwy dłuższe niż sekunda.', false],
  ] },
  { nazwa: 'Granie', lista: [
    ['radio', 'wl', 'Graj podobne utwory', 'Gdy kolejka się skończy, muzyka leci dalej.', true],
    ['przejscie', 'suwak', 'Łagodne przejścia', 'Utwór cichnie na końcu, a następny łagodnie wchodzi.', 0, { min: 0, max: 12, jed: ' s', zero: 'wyłączone' }],
    ['tempo', 'suwak', 'Prędkość', '', 1, { min: .5, max: 2, krok: .05, jed: '×' }],
    ['tonacja', 'wl', 'Prędkość zmienia tonację', 'Jak na płycie: wolniej znaczy niżej (slowed), szybciej znaczy wyżej (nightcore).', false],
    ['styl', 'przyciski', 'Szybkie style', '', null, { z: [['Zwykły', { tempo: 1, tonacja: false }], ['Slowed', { tempo: .85, tonacja: true }], ['Nightcore', { tempo: 1.25, tonacja: true }]] }],
    ['wstawki', 'wl', 'Pomijaj wstawki bez muzyki', 'Dialogi i czołówki w teledyskach (SponsorBlock).', false],
    ['naStart', 'wl', 'Graj po uruchomieniu', 'Wraca do ostatniego utworu.', false],
    ['bezPowtorek', 'wl', 'Podobne bez powtórek', 'Nie proponuje utworów z ostatnich 200.', false],
    ['zablokowani', 'lista', 'Zablokowani wykonawcy', 'Nie pojawią się w podobnych. Dodasz ich z menu ⋯ przy utworze.', []],
  ] },
  { nazwa: 'Tekst piosenki', lista: [
    ['slowaRozmiar', 'suwak', 'Rozmiar na pełnym ekranie', '', 36, { min: 20, max: 64, jed: ' px' }],
    ['slowaPrzesun', 'suwak', 'Przesunięcie tekstu', 'Gdy tekst wyprzedza muzykę albo się spóźnia.', 0, { min: -5, max: 5, krok: .1, jed: ' s' }],
    ['slowaSrodek', 'wl', 'Tekst na środku', '', false],
    ['slowaRozmycie', 'wl', 'Rozmywaj dalsze linie', '', true],
  ] },
  { nazwa: 'Słuchanie i Discord', lista: [
    ['discord', 'wl', 'Status na Discordzie', 'Znajomi widzą, czego słuchasz, z okładką i paskiem czasu. Program Discord musi być włączony.', false],
    ['discordId', 'tekst', 'Numer aplikacji Discord', 'Na discord.com/developers kliknij New Application, nazwij ją „FH Music” i skopiuj Application ID.', '', { gdy: 'discord', wzor: '123456789012345678', link: 'https://discord.com/developers/applications' }],
    ['lb', 'wl', 'ListenBrainz', 'Zapisuje, czego słuchasz, na Twoim profilu.', false],
    ['lbKlucz', 'haslo', 'Token ListenBrainz', 'Znajdziesz go na listenbrainz.org/settings.', '', { gdy: 'lb', link: 'https://listenbrainz.org/settings/' }],
    ['wspolny', 'wl', 'Wspólny licznik minut', 'Jedna liczba minut na telefonie, telewizorze i komputerze z tym samym kontem. Jest zapisana w nazwie prywatnej playlisty „FH Music Replay” na Twoim koncie YouTube, więc jej nie usuwaj.', true],
    ['prywatnie', 'wl', 'Tryb prywatny', 'Nic nie trafia do historii, Replay, Discorda ani ListenBrainz.', false],
    ['powiadom', 'wl', 'Powiadomienie o nowym utworze', 'Tylko gdy okno jest schowane.', false],
  ] },
  { nazwa: 'Komputer', lista: [
    ['wydajnosc', 'przyciski', 'Wydajność', 'Jednym kliknięciem ustawia szkło, animacje i rozmycie. Najszybsza jest dla słabszych komputerów.', null, { z: [['Pełna', { szklo: true, szkloSoczewka: true, ruch: 'pelne', slowaRozmycie: true }], ['Zrównoważona', { szklo: true, szkloSoczewka: false, ruch: 'lekkie', slowaRozmycie: false }], ['Najszybsza', { szklo: false, szkloSoczewka: false, ruch: 'brak', slowaRozmycie: false }]] }],
    ['zasobnik', 'wl', 'Graj w tle po zamknięciu okna', 'Krzyżyk chowa aplikację do ikony przy zegarze.', true],
    ['autostart', 'wl', 'Uruchamiaj razem z komputerem', 'Startuje schowana przy zegarze.', false],
    ['miniSam', 'wl', 'Mini odtwarzacz po zminimalizowaniu', 'Małe okienko zawsze na wierzchu.', false],
    ['kolkoGlos', 'wl', 'Kółko myszy zmienia głośność', 'Nad paskiem odtwarzacza.', true],
  ] },
];
const DOMYSLNE = Object.fromEntries(OPCJE.flatMap(s => s.lista).map(o => [o[0], o[4]]));
