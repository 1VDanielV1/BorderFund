# BorderFund

[Zmiany w wersji 0.5 i instalacja](CHANGELOG.md)

A Paper plugin for community-funded, temporary World Border expansion events.

## Target platform

- Minecraft: Paper 26.3
- Java: 25
- Build system: Gradle (Kotlin DSL)

## Zbiórka

Otwórz `/bf menu` (działa też `/bf values`). Pierwsze 36 pól to depozyt. Włóż dowolną liczbę przedmiotów jak do skrzyni. PPM na stosie podnosi połowę, a PPM z przedmiotami na kursorze odkłada jedną sztukę. Shift + LPM przenosi stos. Ikona skrzyni przenosi wszystkie pasujące materiały z ekwipunku i paska. Przyjmowane są zwykłe przedmioty bez własnych metadanych.

Sprawdź podsumowanie pod ikoną leja, odłóż przedmioty z kursora i kliknij zielony przycisk. Czerwony barwnik zwraca przedmioty do ekwipunku. Zamknięcie okna zwraca niezatwierdzony depozyt, a przy braku miejsca nadmiar wypada obok gracza. Przy przekroczeniu limitu zmniejsz wpłatę. Możesz też wpisać `/bf deposit [liczba]`.

## Progi opłacalności

Każdy materiał ma osobny licznik wspólny dla wszystkich graczy w danej zbiórce. Po przekroczeniu progu kolejne sztuki dają 10% podstawowej wartości. Zebrane wcześniej punkty pozostają bez zmian. Przy domyślnych ustawieniach 1 punkt przesuwa każdą ścianę o 1 kratkę.

| Materiał | Pełna stawka do | Punkty za sztukę | Kratki na stronę za 64 szt. przed progiem | Po progu |
| --- | ---: | ---: | ---: | ---: |
| Miedź | 4096 | 0,0625 | 4 | 0,4 |
| Żelazo | 2048 | 0,09375 | 6 | 0,6 |
| Złoto | 1024 | 0,1875 | 12 | 1,2 |
| Diament | 512 | 0,625 | 40 | 4 |
| Pradawne zgliszcza | 256 | 0,875 | 56 | 5,6 |
| Sztabka netherytu | 64 | 4,25 | 272 | 27,2 |

Jeśli gracze oddali 500 diamentów, następny stos daje 12 × 0,625 + 52 × 0,0625 = 10,75 pkt. Podział na stosy, graczy i komendy niczego nie zmienia. W menu najedź na materiał, aby zobaczyć liczbę sztuk pozostałych po pełnej stawce. Jeśli inna wpłata zmieni wycenę otwartego depozytu, sprawdź nową kwotę i potwierdź ponownie.

W config.yml ustaw dodatnie liczby sztuk w `contributions.thresholds`. Dodatkowe materiały bez wpisu korzystają z `contributions.default-threshold` (512). Wspólny procent po progu określa `contributions.overflow-percent` (1–100). Liczniki zapisują się w fund.yml i zerują przy udanym starcie wydarzenia lub anulowaniu zbiórki. Aktualizacja do 0.5.3 zachowuje zapisane punkty i liczniki. Nowa wycena dotyczy kolejnych wpłat. Przy aktualizacji z 0.5.2 plugin zmienia stawkę 20% za nadwyżkę na 10% i zachowuje ceny podstawowe. Pozostałe wartości administratora zostają zachowane.

Szmaragdy służą wyłącznie do przyspieszania rozszerzania. Każde 8 sztuk we wspólnej puli skraca je o sekundę. Reszta przechodzi na następną wpłatę w tej samej zbiórce. Przy 4800 sztukach granica rośnie przez 20 minut, przy 9600 przez 10 minut. Same szmaragdy nie wystarczą do startu.

- `/bf balance` pokazuje wkład punktowy, przyrost średnicy i zasięgu na stronę oraz czas rozszerzania.
- `/bf top` pokazuje ranking punktowy bez szmaragdów.
- `/bf admin start [czas]` zużywa obie pule. Wpłaty podczas wydarzenia finansują następną rundę.
- `/bf admin status` pokazuje fazę i czas do jej końca.
- `/bf admin cancel` zeruje obie pule również podczas zbiórki. Aktywna granica płynnie wraca do rozmiaru bazowego.

Komendy administratora wymagają `borderfund.admin` (domyślnie OP). Aliasy to `/borderfund`, `/bfund` i `/bf`.

## Czas wydarzenia

`/bf admin start 24H` utrzymuje pełną średnicę przez 24 godziny po zakończeniu rozszerzania. Potem rozpoczyna się płynny powrót. Czas obowiązuje tylko dla tego wydarzenia i jest zapisywany w `event.yml`. Czas wyłączenia serwera wlicza się do harmonogramu.

Podaj dodatnią liczbę całkowitą i jednostkę bez spacji. Obsługiwane są sekundy (`30s`), minuty (`10m`), godziny (`12h`) i dni (`2d`). Wielkość liter jest dowolna. Bez argumentu `/bf admin start` używa `border.hold-seconds` (domyślnie 3600 sekund). Błędny czas przerywa start przed pobraniem wpłat.

## Ustawienia

W `plugins/BorderFund/config.yml` ustaw świat i limit średnicy. Początkowa średnica świata musi być mniejsza od `border.maximum-size` (domyślnie 6000). Przelicznik to 2 kratki średnicy za punkt. Ustawienia `border.expansion-seconds`, `border.minimum-expansion-seconds` i `border.emeralds-per-second` sterują przyspieszeniem. Utrzymanie trwa 3600 s, powrót 900 s.

Przy aktualizacji starszej konfiguracji plugin tworzy kopię config-v*-*.yml.bak. Aktualizacja z wersji cennika 2 zmienia wyłącznie poprzednie domyślne stawki. Pozostawia własne ceny i czasy wydarzenia. Historyczne punkty pozostają w puli, ponieważ stare zapisy nie zawierają rodzaju przedmiotów. Stan wydarzenia zapisuje się w event.yml, a punkty i szmaragdy w fund.yml.

## Build

Requires JDK 25.

```bash
gradle clean build
```

The plugin JAR is generated in `build/libs/`. GitHub Actions also builds the project on pushes and pull requests and uploads the JAR as an artifact.

## Development notes

This is an early development build. The contribution ledger is persisted synchronously using an atomic file replacement where supported. This protects against ordinary save failures, but it is not a transactional database spanning both Minecraft player-data files and the plugin ledger; do not treat it as a hardened economy system until crash-recovery testing is complete.
