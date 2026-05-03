# Endpointy: Playback Progress

## Gdzie `playbackProgress` jest zwracany

Poza dedykowanymi endpointami z tego dokumentu, obiekt `PlaybackProgressView` jest tez zwracany jako pole w odpowiedziach:

- `GET /movies/{id}` -> pole `playbackProgress`
- `POST /movies/search` -> pole `items[*].playbackProgress`
- `GET /series/{seriesId}/episode/{episodeId}` -> pole `playbackProgress`
- `GET /series/{id}` -> pole `activeEpisode.playbackProgress`
- `GET /series/{id}` -> pole `seasons[*][*].playbackProgress`
- `POST /series/search` -> pole `items[*].activeEpisode.playbackProgress`
- `POST /common/search` -> pole `items[*].playbackProgress` dla filmow i `items[*].activeEpisode.playbackProgress` dla seriali

## `GET /movies/{id}/playback-progress`

Zwraca postep odtwarzania filmu dla aktualnie zalogowanego uzytkownika.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY`).
- Parametry:
  - `id` - liczba calkowita (`\d+`).
- Odpowiedz: `PlaybackProgressView`.
- Gdy rekord nie istnieje, endpoint zwraca wyzerowany stan:
  - `time = 0`
  - `duration = 0`
  - `percentage = 0`
  - `updatedAt = null`
- Blad `404`: gdy film nie istnieje lub nie jest widoczny.

## `POST /movies/{id}/playback-progress`

Tworzy albo aktualizuje postep odtwarzania filmu dla aktualnie zalogowanego uzytkownika.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY`).
- Parametry:
  - `id` - liczba calkowita (`\d+`).
- Request body:
  - `time` - aktualna pozycja odtwarzania w sekundach, `>= 0`
  - `duration` - calkowita dlugosc materialu w sekundach, `>= 0`
- Walidacja:
  - gdy `duration > 0`, pole `time` musi byc `<= duration`
- Odpowiedz: `PlaybackProgressView`.
- Blad `404`: gdy film nie istnieje lub nie jest widoczny.
- Kompatybilnosc:
  - endpoint akceptuje rowniez `PUT /movies/{id}/playback-progress`

## `GET /series/{seriesId}/episode/{episodeId}/playback-progress`

Zwraca postep odtwarzania odcinka serialu dla aktualnie zalogowanego uzytkownika.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY`).
- Parametry:
  - `seriesId` - liczba calkowita (`\d+`).
  - `episodeId` - liczba calkowita (`\d+`).
- Odpowiedz: `PlaybackProgressView`.
- Gdy rekord nie istnieje, endpoint zwraca wyzerowany stan:
  - `time = 0`
  - `duration = 0`
  - `percentage = 0`
  - `updatedAt = null`
- Blad `404`: gdy odcinek o podanym `episodeId` nie istnieje w podanym `seriesId` lub nie jest widoczny.

## `POST /series/{seriesId}/episode/{episodeId}/playback-progress`

Tworzy albo aktualizuje postep odtwarzania odcinka serialu dla aktualnie zalogowanego uzytkownika.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY`).
- Parametry:
  - `seriesId` - liczba calkowita (`\d+`).
  - `episodeId` - liczba calkowita (`\d+`).
- Request body:
  - `time` - aktualna pozycja odtwarzania w sekundach, `>= 0`
  - `duration` - calkowita dlugosc materialu w sekundach, `>= 0`
- Walidacja:
  - gdy `duration > 0`, pole `time` musi byc `<= duration`
- Odpowiedz: `PlaybackProgressView`.
- Blad `404`: gdy odcinek o podanym `episodeId` nie istnieje w podanym `seriesId` lub nie jest widoczny.
- Kompatybilnosc:
  - endpoint akceptuje rowniez `PUT /series/{seriesId}/episode/{episodeId}/playback-progress`

## Struktura `PlaybackProgressView`

- `time` - aktualna pozycja odtwarzania
- `duration` - znana dlugosc materialu
- `percentage` - zaokraglony postep w procentach (`0-100`)
- `updatedAt` - data ostatniej aktualizacji w ISO 8601 albo `null`
