# Endpointy: Continue watching

## Zasady ogolne

Endpointy `continue-watching` sa per-user i maja jawnie wylaczony cache HTTP. Odpowiedzi zwracaja `Cache-Control: private, no-store, no-cache, must-revalidate`, `Pragma: no-cache` oraz `Expires: 0`.

Lista nie korzysta z osobnego cache aplikacyjnego przy odczycie. Provider za kazdym razem buduje odpowiedz na podstawie danych przypisanych do aktualnie zalogowanego uzytkownika.

Aktualizacja wpisow `continue_watching_*` jest wykonywana asynchronicznie przez Messenger, wiec po zapisie progressu nowy wpis moze pojawic sie z niewielkim opoznieniem, jesli worker `async` jeszcze nie przetworzyl wiadomosci.

## `GET /continue-watching/movies`

Zwraca liste filmow użytkownika uporzadkowana malejaco po `updatedAt`.

- Wymagane uwierzytelnienie: `IS_AUTHENTICATED_FULLY`.
- Odpowiedz:
  - `items[]` z danymi filmu,
  - `playbackProgress`,
  - `updatedAt`.

## `GET /continue-watching/series`

Zwraca liste seriali użytkownika uporzadkowana malejaco po `updatedAt`.

- Wymagane uwierzytelnienie: `IS_AUTHENTICATED_FULLY`.
- Odpowiedz:
  - `items[]` z danymi serialu,
  - `activeEpisode` (`SeriesActiveEpisodeView`) z polami `id`, `title`, `season`, `episode`, `quality`, `version`, `availableQualities`, `playbackProgress`, `updatedAt`,
  - `updatedAt`.
