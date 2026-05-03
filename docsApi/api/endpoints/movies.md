# Endpointy: Movie

## `GET /movies/{id}`

Zwraca pojedynczy film po identyfikatorze.

W odpowiedzi detail filmu zwracane jest tez pole `playbackProgress` dla aktualnie uwierzytelnionego uzytkownika.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Parametry:
  - `id` - liczba calkowita (`\d+`).
- Odpowiedz: `MovieDetailView`.
- Blad `404`: gdy film nie istnieje lub nie jest widoczny (`visible = 1` jest wymagane w zapytaniu).

## `GET /movies/{id}/comments`

Zwraca drzewko komentarzy dla filmu.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Parametry:
  - `id` - liczba calkowita (`\d+`).
- Odpowiedz: `CommentTreeView` z polem `comments` (lista komentarzy glownych).
- Blad `404`: gdy film nie istnieje lub nie jest widoczny.

### Struktura `CommentTreeView`

Kazdy element w `comments` i `replies` (`CommentTreeNodeView`) zawiera:

- `id`
- `username` (login autora komentarza)
- `comment`
- `parentId`
- `spoiler`
- `up`
- `down`
- `modifiedAt`
- `createdAt`
- `replies` - lista odpowiedzi (wielokrotnie zagniezdzona)

### Zasady budowy drzewka

- Dla endpointu filmu komentarze sa wybierane po `movie_id`.
- Relacje odpowiedzi sa budowane po polu `parent` (`parentId` w API).
- Kolejnosc komentarzy i odpowiedzi jest rosnaco po `created_date` (z dodatkowym tie-breakerem po `comment_id`).

## `POST /movies/search`

Zwraca paginowana liste filmow.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Request body: zgodny z `docs/api/search/common-search-payload.md`.
- Odpowiedz: `MovieSearchView` (items, page, itemsPerPage).
- Cache: requesty pasujace do aktywnego template'u search korzystaja z Redis template cache; pozostale warianty `POST /movies/search` sa cache'owane on-demand na `24h`.
- Uwaga: `itemsPerPage` mozna nadal przekazac w body dla kompatybilnosci, ale backend zawsze wymusza wartosc `10`.

## Dostepne filtry (`type`)

> Endpoint nie dokleja filtra `visible` automatycznie. Jezeli chcesz ograniczyc wynik do widocznych rekordow, przekaz jawnie filtr `visible = 1`.

### `title`

Implementuje:
- `equals`
- `not_equals`
- `contains`

### `category`

Implementuje:
- `equals`
- `not_equals`
- `in`
- `not_in`

### `created_at`

Implementuje:
- `equals`
- `not_equals`
- `gte`
- `lte`
- `between`

### `year`

Implementuje:
- `equals`
- `not_equals`
- `gte`
- `lte`
- `between`

### `quality`

Implementuje:
- `equals`
- `not_equals`
- `in`
- `not_in`

Rekomendacja:
- przekazuj stringi zgodne z API: `360p`, `480p`, `720p`, `HD`
- dla kompatybilnosci backend akceptuje tez legacy wartosci liczbowe z bazy

### `version`

Implementuje:
- `equals`
- `not_equals`
- `in`
- `not_in`

Rekomendacja:
- przekazuj stringi zgodne z API: `PL`, `Dubbing`, `Lektor`, `Napisy`, `ENG`, `Dubbing_Kino`, `Lektor_IVO`, `Napisy_Tansl`, `Lektor_AI`
- dla kompatybilnosci backend akceptuje tez legacy wartosci liczbowe z bazy

### `imdb.rate`

Implementuje:
- `equals`
- `not_equals`
- `gte`
- `lte`
- `between`

### `imdb.votes`

Implementuje:
- `equals`
- `not_equals`
- `gte`
- `lte`
- `between`

### `view_date`

Filtr po kolumnie `view_movie.date` (osobna tabela odslon). Dla `gte` mozesz podac date (`YYYY-MM-DD`) albo liczbe dni wstecz (np. `3`).

Implementuje:
- `equals`
- `not_equals`
- `gte`
- `lte`
- `between`

### `view_count`

Filtr po liczbie rekordow w `view_movie` dla filmu (`COUNT(view_movie.movie_id)`).
Jesli jednoczesnie podasz filtr `view_date`, licznik uwzglednia zakres dat z `view_date`.

Implementuje:
- `equals`
- `not_equals`
- `gte`
- `lte`
- `between`

### `view_legacy_count`

Filtr po legacy kolumnie `movie.view`.

Implementuje:
- `equals`
- `not_equals`
- `gte`
- `lte`
- `between`

### `visible`

Implementuje:
- `equals`
- `not_equals`
- `in`
- `not_in`

### `direct`

Implementuje:
- `equals`
- `not_equals`

Rekomendacja:
- `equals` / `not_equals` z wartoscia `null` sa mapowane odpowiednio na `IS NULL` / `IS NOT NULL`

### `slider`

Implementuje:
- `equals`
- `not_equals`
- `in`
- `not_in`

### Wazna uwaga o nieznanych filtrach

Jesli podasz `type`, dla ktorego nie ma implementacji filtra, backend nie zglosi bledu i po prostu pominie taki filtr.

## Dostepne sortowania

- `id` -> `m.movie_id`
- `title` -> `m.title`
- `rate` -> `m.rate`
- `rate_count` -> `m.imdb_votes`
- `imdb_rate` -> `m.imdb_rate`
- `year` -> `m.year`
- `created_at` -> `m.created_date`
- `view_count` -> `COUNT(view_movie.movie_id)` (agregacja na tabeli `view_movie`; z uwzglednieniem `view_date`, jesli podane)
- `view_legacy_count` -> `m.view` (legacy kolumna w tabeli `movie`)
- `random` -> `RAND()` (dla losowych kolekcji)

## Dane zwracane w `MovieView` i `MovieDetailView`

- `id`
- `title`
- `description`
- `available` (`true` gdy `movie.direct IS NOT NULL`, w przeciwnym razie `false`)
- `quality` (`360p`, `480p`, `720p`, `HD` albo `null`; mapowane z liczbowej kolumny `movie.quality`)
- `availableQualities` (lista dostepnych jakosci dla filmu; gdy `direct` zawiera `.urlset`, backend zwraca warianty wynikajace z tego pola, obecnie `1080p` i opcjonalnie `720p`; gdy `direct` nie zawiera `.urlset`, lista zawiera pojedyncza wartosc z pola `quality`)
- `version` (`PL`, `Dubbing`, `Lektor`, `Napisy`, `ENG`, `Dubbing_Kino`, `Lektor_IVO`, `Napisy_Tansl`, `Lektor_AI` albo `null`; mapowane z liczbowej kolumny `movie.version`)
- `imdb`
  - `rate` (`float` albo `null`; mapowane z `movie.imdb_rate`)
  - `votes` (`int` albo `null`; mapowane z `movie.imdb_votes`)
- `year`
- `rate`
- `viewCount`
- `posterUrl` (link do plakatu)
- `bannerUrl` (link do banera)
- `createdAt` (ISO 8601 lub `null`)
- `categoryIds` (lista ID kategorii)
- `commentIds` (lista ID komentarzy przypisanych do filmu)
- `playbackProgress` (`PlaybackProgressView` albo `null`; pole wyliczane dla aktualnie uwierzytelnionego uzytkownika)

## Znaczenie pola `playbackProgress`

Pole `playbackProgress` jest zwracane w detalu filmu `GET /movies/{id}` oraz w wynikach `POST /movies/search`.

- `null` - gdy dla aktualnego uzytkownika nie istnieje rekord w tabeli `item_time`
- obiekt `PlaybackProgressView` - gdy taki rekord istnieje

W `POST /movies/search` pole jest wyliczane tylko dla zwroconych filmow i aktualnie uwierzytelnionego uzytkownika.

## Przyklad payload

```json
{
  "page": 1,
  "itemsPerPage": 10,
  "filters": [
    { "type": "view_date", "condition": "gte", "value": 3 },
    { "type": "visible", "condition": "equals", "value": 1 },
    { "type": "year", "condition": "gte", "value": 2018 }
  ],
  "sorts": [
    { "type": "view_count", "direction": "DESC" }
  ]
}
```

## Gotowe requesty dla kolekcji filmowych

Ponizsze payloady odwzorowuja wskazane kryteria biznesowe przez `POST /movies/search`.

### 1. Filmy na czasie

Odwzorowanie SQL:
- `created_date >= DATE(NOW()) - INTERVAL 6 DAY` -> filtr `created_at >=`
- `visible = 1` -> filtr `visible = 1`
- `direct IS NOT NULL` -> filtr `direct != null`
- `view <= 12000` -> filtr `view_legacy_count <= 12000`
- `ORDER BY m.view DESC` -> sort `view_legacy_count DESC`

```json
{
  "page": 1,
  "itemsPerPage": 10,
  "filters": [
    { "type": "created_at", "condition": "gte", "value": "2026-03-19" },
    { "type": "visible", "condition": "equals", "value": 1 },
    { "type": "direct", "condition": "not_equals", "value": null },
    { "type": "view_legacy_count", "condition": "lte", "value": 12000 }
  ],
  "sorts": [
    { "type": "view_legacy_count", "direction": "DESC" }
  ]
}
```

Uwagi:
- Data `2026-03-19` odpowiada 6 dniom wstecz liczonym od `2026-03-25`.
- Jesli chcesz zachowac ruchome okno czasu bez wpisywania stalej daty, backend nie ma jeszcze specjalnej semantyki "dni wstecz" dla `created_at`, wiec tutaj trzeba podawac konkretna date.

### 2. Filmy na topie

Odwzorowanie SQL:
- `v.date >= DATE(NOW()) - INTERVAL 3 DAY` -> filtr `view_date >= 3`
- `m.visible = 1` -> filtr `visible = 1`
- `m.direct IS NOT NULL` -> filtr `direct != null`
- `m.year >= 2018` -> filtr `year >= 2018`
- `ORDER BY view_count DESC` -> sort `view_count DESC`

```json
{
  "page": 1,
  "itemsPerPage": 10,
  "filters": [
    { "type": "view_date", "condition": "gte", "value": 3 },
    { "type": "visible", "condition": "equals", "value": 1 },
    { "type": "direct", "condition": "not_equals", "value": null },
    { "type": "year", "condition": "gte", "value": 2018 }
  ],
  "sorts": [
    { "type": "view_count", "direction": "DESC" }
  ]
}
```

### 3. Losowe filmy

To kryterium nie bylo w pelni obslugiwane przez search API, bo brakowalo filtra `slider` i sortowania `random`. Zostaly dodane.

Odwzorowanie SQL:
- `slider = 1` -> filtr `slider = 1`
- `visible = 1` -> filtr `visible = 1`
- `direct IS NOT NULL` -> filtr `direct != null`
- `ORDER BY RAND()` -> sort `random`

```json
{
  "page": 1,
  "itemsPerPage": 10,
  "filters": [
    { "type": "slider", "condition": "equals", "value": 1 },
    { "type": "visible", "condition": "equals", "value": 1 },
    { "type": "direct", "condition": "not_equals", "value": null }
  ],
  "sorts": [
    { "type": "random", "direction": "DESC" }
  ]
}
```


