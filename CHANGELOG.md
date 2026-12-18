# BorderFund 0.5

Plugin do czasowego rozszerzania granicy świata na serwerach Paper 26.3 z Javą 25.

## Dla graczy

- W `/bf menu` znajdziesz cennik i 36 pól depozytu. Możesz dzielić stosy, przeciągać przedmioty i przenieść wszystkie dostępne materiały jednym kliknięciem. Zamknięcie okna zwraca niezatwierdzone wpłaty.
- `/bf deposit [liczba]` pobiera przedmioty z dłoni. `/bf balance` pokazuje wkład, docelową średnicę, przyrost na każdą stronę i czas rozszerzania. `/bf top` wyświetla ranking.
- Wspólny próg pełnej wartości wynosi 4096 sztabek miedzi, 2048 żelaza, 1024 złota, 512 diamentów, 256 pradawnych zgliszcz i 64 sztabki netherytu. Każdy materiał ma osobny licznik. Nadwyżka daje 10% punktów. Gdy wycena w otwartym depozycie się zmieni, gra poprosi o ponowne potwierdzenie.
- Co 8 szmaragdów skraca rozszerzanie o sekundę, z 30 do minimum 10 minut. Szmaragdy nie zmieniają średnicy.

## Dla administracji

- `/bf admin start` rozpoczyna płynne rozszerzanie. Domyślnie granica pozostaje powiększona przez godzinę i wraca do początkowej średnicy przez 15 minut.
- `/bf admin status` pokazuje etap i pozostały czas. `/bf admin cancel` zeruje punkty, szmaragdy i progi, a aktywna granica płynnie wraca. Komendy wymagają `borderfund.admin`.
- Wpłaty podczas wydarzenia finansują następną rundę. Plugin zapisuje stan zbiórki i wydarzenia na dysku.

## Instalacja i aktualizacja

Zatrzymaj serwer, wykonaj kopię katalogu `plugins/BorderFund` i zastąp stary plik pluginu plikiem `BorderFund-0.5.jar`. Po uruchomieniu sprawdź nazwę świata i limit średnicy w `config.yml`. Początkowa średnica musi być mniejsza od limitu, domyślnie 6000 kratek.

Migracja starszej konfiguracji tworzy kopię zapasową. Jeśli poprzednia wersja nie zapisywała liczników materiałów, będą naliczane od zera przy zachowaniu zgromadzonych punktów.
