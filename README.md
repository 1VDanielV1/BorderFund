# BorderFund

A Paper plugin for community-funded, temporary World Border expansion events.

## Target platform

- Minecraft: Paper 26.3
- Java: 25
- Build system: Gradle (Kotlin DSL)

## Zbiórka

Otwórz `/bf menu` (dawne `/bf values` nadal działa). Kliknij stos w ekwipunku, żeby go zaznaczyć lub odznaczyć. LPM na ikonie materiału wybiera wszystkie jego stosy, PPM usuwa je z koszyka. Skrzynia zaznacza wszystkie zwykłe materiały, także z paska szybkiego dostępu. Zbroja, druga ręka i przedmioty z własnymi metadanymi są pomijane.

Sprawdź koszyk pod ikoną leja. Zielony przycisk zatwierdza całą wpłatę. Zamknięcie okna pozostawia przedmioty w ekwipunku. Jeśli zabraknie miejsca na punkty lub szmaragdy, zmniejsz wpłatę. Do oddania części stosu służy `/bf deposit [liczba]`.

| Materiał | Punkty za sztukę | Przyrost średnicy |
| --- | ---: | ---: |
| Sztabka żelaza | 0,002 | 0,004 |
| Sztabka miedzi | 0,004 | 0,008 |
| Sztabka złota | 0,008 | 0,016 |
| Diament | 2 | 4 |
| Pradawne zgliszcza | 6 | 12 |
| Sztabka netherytu | 24,032 | 48,064 |

Szmaragdy służą wyłącznie do przyspieszania rozszerzania. Każde 8 sztuk we wspólnej puli skraca je o sekundę. Reszta przechodzi na następną wpłatę w tej samej zbiórce. Przy 4800 sztukach granica rośnie przez 20 minut, przy 9600 przez 10 minut. Same szmaragdy nie wystarczą do startu.

- `/bf balance` pokazuje wkład punktowy, przyrost średnicy i zasięgu na stronę oraz czas rozszerzania.
- `/bf top` pokazuje ranking punktowy bez szmaragdów.
- `/bf admin start` zużywa obie pule. Wpłaty podczas wydarzenia finansują następną rundę.
- `/bf admin status` pokazuje fazę i czas do jej końca.
- `/bf admin cancel` zeruje obie pule również podczas zbiórki. Aktywna granica płynnie wraca do rozmiaru bazowego.

Komendy administratora wymagają `borderfund.admin` (domyślnie OP). Aliasy to `/borderfund`, `/bfund` i `/bf`.

## Ustawienia

W `plugins/BorderFund/config.yml` ustaw świat i limit średnicy. Początkowa średnica świata musi być mniejsza od `border.maximum-size` (domyślnie 6000). Przelicznik to 2 kratki średnicy za punkt. Ustawienia `border.expansion-seconds`, `border.minimum-expansion-seconds` i `border.emeralds-per-second` sterują przyspieszeniem. Utrzymanie trwa 3600 s, powrót 900 s.

Przy aktualizacji starszej konfiguracji plugin tworzy kopię config-v1-*.yml.bak. Zmienia stare domyślne ceny i czas 600 s, zachowuje własne stawki pozostałych materiałów. Historyczne punkty pozostają w puli, ponieważ stare zapisy nie zawierają rodzaju przedmiotów. Stan wydarzenia zapisuje się w event.yml, a punkty i szmaragdy w fund.yml.

## Build

Requires JDK 25.

```bash
gradle clean build
```

The plugin JAR is generated in `build/libs/`. GitHub Actions also builds the project on pushes and pull requests and uploads the JAR as an artifact.

## Development notes

This is an early development build. The contribution ledger is persisted synchronously using an atomic file replacement where supported. This protects against ordinary save failures, but it is not a transactional database spanning both Minecraft player-data files and the plugin ledger; do not treat it as a hardened economy system until crash-recovery testing is complete.
