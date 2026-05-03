# Endpointy: Series

Plik opisuje kontrakty HTTP dla seriali oraz dodatkowy systemowy stan per uzytkownik, ktory przechowuje aktualnie aktywny odcinek serialu.
Stan ten jest zapisywany w bazie aplikacji (tabela `series_active_episode`), a nie w bazie Filman.

## `GET /series/{id}`

Zwraca pojedynczy serial po identyfikatorze.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Parametry:
  - `id` - liczba calkowita (`\d+`).
- Odpowiedz: `SeriesDetailView`.
- Lista odcinkow w `seasons` zwraca pole `available` dla kazdego odcinka:
  - `true` - gdy `episode.direct IS NOT NULL`
  - `false` - gdy `episode.direct IS NULL`
- Blad `404`: gdy serial nie istnieje lub nie jest widoczny (`visible = 1` jest wymagane w zapytaniu).

## `GET /series/{seriesId}/episode/{episodeId}`

Zwraca pojedynczy odcinek dla wskazanego serialu.

W odpowiedzi detail odcinka zwracane jest tez pole `playbackProgress` dla aktualnie uwierzytelnionego uzytkownika.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Parametry:
  - `seriesId` - liczba calkowita (`\d+`).
  - `episodeId` - liczba calkowita (`\d+`).
- Odpowiedz: `SeriesEpisodeDetailView`.
- Blad `404`: gdy odcinek o podanym `episodeId` nie istnieje w podanym `seriesId` lub nie jest widoczny.
- Pole `availableQualities` w odpowiedzi odcinka i aktywnego odcinka jest wyliczane z `episode.direct` oraz `episode.quality`: dla `.urlset` backend zwraca jawne warianty (`1080p`, opcjonalnie `720p`), a bez `.urlset` zwracana jest pojedyncza wartosc z pola `episode.quality`.

## `GET /series/{id}/comments`

Zwraca drzewko komentarzy dla serialu.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Parametry:
  - `id` - liczba calkowita (`\d+`).
- Odpowiedz: `CommentTreeView` z polem `comments`.
- Blad `404`: gdy serial nie istnieje lub nie jest widoczny.

## `GET /series/{seriesId}/episode/{episodeId}/comments`

Zwraca drzewko komentarzy dla odcinka serialu.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Parametry:
  - `seriesId` - liczba calkowita (`\d+`).
  - `episodeId` - liczba calkowita (`\d+`).
- Odpowiedz: `CommentTreeView` z polem `comments`.
- Blad `404`: gdy odcinek nie istnieje w podanym serialu lub nie jest widoczny.

### Zasady budowy drzewka komentarzy

- Kazdy wezel komentarza zwraca `username` (login autora) zamiast `userId`.
- Dla serialu komentarze sa wybierane po `series_id`.
- Dla odcinka komentarze sa wybierane po `episode_id` (bez potrzeby filtrowania po `series_id`).
- Relacje odpowiedzi sa budowane po polu `parent` (`parentId` w API).
- Zagniezdzenia odpowiedzi sa nieograniczone (`replies` w kazdym wezle).
- Kolejnosc komentarzy i odpowiedzi jest rosnaco po `created_date` (z dodatkowym tie-breakerem po `comment_id`).

## `PUT /series/{seriesId}/episode/{episodeId}/watched`

Oznacza wskazany odcinek serialu jako obejrzany dla aktualnie zalogowanego uzytkownika.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY`).
- Parametry:
  - `seriesId` - liczba calkowita (`\d+`).
  - `episodeId` - liczba calkowita (`\d+`).
- Odpowiedz: `SeriesEpisodeWatchedView` z polem:
  - `watched` (`true` po poprawnym oznaczeniu odcinka jako obejrzany).
- Blad `404`: gdy odcinek o podanym `episodeId` nie istnieje w podanym `seriesId` lub nie jest widoczny.

## `PUT /series/{seriesId}/episode/{episodeId}/active`

Ustawia wskazany odcinek jako aktualnie aktywny dla zalogowanego uzytkownika w kontekscie danego serialu.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY`).
- Parametry:
  - `seriesId` - liczba calkowita (`\d+`).
  - `episodeId` - liczba calkowita (`\d+`).
- Odpowiedz: `SeriesActiveEpisodeView` z polami:
  - `id`
  - `title`
  - `season`
  - `episode`
  - `quality` (`360p`, `480p`, `720p`, `HD` albo `null`; mapowane z `episode.quality`)
  - `version` (`PL`, `Dubbing`, `Lektor`, `Napisy`, `ENG`, `Dubbing_Kino`, `Lektor_IVO`, `Napisy_Tansl`, `Lektor_AI` albo `null`; mapowane z `episode.version`)
  - `availableQualities`
  - `playbackProgress` (`PlaybackProgressView` albo `null`)
  - `updatedAt` (ISO 8601)
- Blad `404`: gdy odcinek o podanym `episodeId` nie istnieje w podanym `seriesId` lub nie jest widoczny.

### Zasady zapisu aktywnego odcinka

- Stan jest utrzymywany per para `(user_id, series_id)`.
- Kolejne wywolanie endpointu dla tego samego serialu nadpisuje poprzedni `episode_id`.
- Endpoint nie zapisuje danych do bazy Filman; korzysta z niej tylko do walidacji, czy odcinek nalezy do wskazanego serialu i jest widoczny.
- Pole `updatedAt` odzwierciedla czas ostatniej zmiany zapisanego aktywnego odcinka.

## `POST /series/search`

Zwraca paginowana liste seriali.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Request body: zgodny z `docs/api/search/common-search-payload.md`.
- Odpowiedz: `SeriesSearchView` z lekkimi itemami searchowymi bez listy `seasons`.
- Cache: requesty pasujace do aktywnego template'u search korzystaja z Redis template cache; pozostale warianty `POST /series/search` sa cache'owane on-demand na `24h`.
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

Semantyka dla seriali:
- filtr dziala relacyjnie po widocznych odcinkach (`episode.visible = 1`)
- serial pasuje, gdy co najmniej jeden widoczny odcinek ma wskazana jakosc
- dla warunkow negowanych (`not_equals`, `not_in`) serial pasuje, gdy nie ma zadnego widocznego odcinka z wskazana jakoscia

Rekomendacja:
- przekazuj stringi zgodne z API: `360p`, `480p`, `720p`, `HD`
- dla kompatybilnosci backend akceptuje tez legacy wartosci liczbowe z bazy

### `version`

Implementuje:
- `equals`
- `not_equals`
- `in`
- `not_in`

Semantyka dla seriali:
- filtr dziala relacyjnie po widocznych odcinkach (`episode.visible = 1`)
- serial pasuje, gdy co najmniej jeden widoczny odcinek ma wskazana wersje
- dla warunkow negowanych (`not_equals`, `not_in`) serial pasuje, gdy nie ma zadnego widocznego odcinka z wskazana wersja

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

Filtr po kolumnie `view_series.date` (osobna tabela odslon). Dla `gte` mozesz podac date (`YYYY-MM-DD`) albo liczbe dni wstecz (np. `3`).

Implementuje:
- `equals`
- `not_equals`
- `gte`
- `lte`
- `between`

### `view_count`

Filtr po liczbie rekordow w `view_series` dla serialu (`COUNT(view_series.series_id)`).
Jesli jednoczesnie podasz filtr `view_date`, licznik uwzglednia zakres dat z `view_date`.

Implementuje:
- `equals`
- `not_equals`
- `gte`
- `lte`
- `between`

### `view_legacy_count`

Filtr po legacy kolumnie `series.view`.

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

Filtr relacyjny po tabeli `episode`, liczony tylko dla widocznych odcinkow (`episode.visible = 1`).

Implementuje:
- `equals`
- `not_equals`

Dokladna semantyka:
- `equals` z wartoscia tekstowa zwraca seriale, ktore maja przynajmniej jeden widoczny odcinek z `episode.direct = <wartosc>`
- `not_equals` z wartoscia tekstowa zwraca seriale, ktore nie maja zadnego widocznego odcinka z `episode.direct = <wartosc>`
- `equals` z wartoscia `null` zwraca seriale, ktore nie maja zadnego widocznego odcinka z `episode.direct IS NOT NULL`
- `not_equals` z wartoscia `null` zwraca seriale, ktore maja przynajmniej jeden widoczny odcinek z `episode.direct IS NOT NULL`

Przyklady:
- `{"type":"direct","condition":"equals","value":"dasds"}` -> serial ma co najmniej jeden widoczny odcinek z `direct = "dasds"`
- `{"type":"direct","condition":"not_equals","value":"dasds"}` -> serial nie ma ani jednego widocznego odcinka z `direct = "dasds"`
- `{"type":"direct","condition":"not_equals","value":null}` -> serial ma co najmniej jeden widoczny odcinek z ustawionym `direct`

### `favourite`

Implementuje:
- `equals`
- `not_equals`
- `in`
- `not_in`

### Wazna uwaga o nieznanych filtrach

Jesli podasz `type`, dla ktorego nie ma implementacji filtra, backend nie zglosi bledu i pominie taki filtr.

## Dostepne sortowania

- `id` -> `s.series_id`
- `title` -> `s.title`
- `rate` -> `s.rate`
- `rate_count` -> `s.imdb_votes`
- `imdb_rate` -> `s.imdb_rate`
- `year` -> `s.year`
- `created_at` -> `s.created_date`
- `view_count` -> `COUNT(view_series.series_id)` (agregacja na tabeli `view_series`; z uwzglednieniem `view_date`, jesli podane)
- `view_legacy_count` -> `s.view` (legacy kolumna w tabeli `series`)
- `random` -> `RAND()` (dla losowych kolekcji)

## Dane zwracane w `SeriesSearchItemView`

- `id`
- `title`
- `description`
- `quality`
  - wartosc z aktywnego odcinka (`episode.quality`) dla aktualnie uwierzytelnionego uzytkownika
  - `null`, gdy aktywny odcinek nie istnieje
- `version`
  - wartosc z aktywnego odcinka (`episode.version`) dla aktualnie uwierzytelnionego uzytkownika
  - `null`, gdy aktywny odcinek nie istnieje
- `imdb`
  - `rate` (`float` albo `null`; mapowane z `series.imdb_rate`)
  - `votes` (`int` albo `null`; mapowane z `series.imdb_votes`)
- `year`
- `rate`
- `viewCount`
- `posterUrl` (link do plakatu)
- `bannerUrl` (link do banera)
- `createdAt` (ISO 8601 lub `null`)
- `categoryIds` (lista ID kategorii)
- `activeEpisode` (`SeriesActiveEpisodeView` albo `null`; pole dostepne takze w wyniku wyszukiwania serialu)
  - gdy istnieje, obiekt zawiera `quality` i `version` aktywnego odcinka obok `availableQualities`, `playbackProgress` i `updatedAt`

## Dodatkowe dane w `SeriesDetailView`

Detail pojedynczego serialu `GET /series/{id}` rozszerza searchowy payload o pole `seasons` oraz bardziej szczegolowa liste odcinkow:

- `quality`
  - wartosc z aktywnego odcinka (`episode.quality`) dla aktualnie uwierzytelnionego uzytkownika
  - `null`, gdy aktywny odcinek nie istnieje albo nie jest juz widoczny
- `version`
  - wartosc z aktywnego odcinka (`episode.version`) dla aktualnie uwierzytelnionego uzytkownika
  - `null`, gdy aktywny odcinek nie istnieje albo nie jest juz widoczny
- `activeEpisode`
  - `null` - gdy uzytkownik nie ma jeszcze zapisanego aktywnego odcinka dla tego serialu albo zapis wskazuje na odcinek, ktory nie jest juz widoczny w aktualnym detalu serialu
  - obiekt `SeriesActiveEpisodeView` - gdy aktywny odcinek istnieje; zawiera m.in. `quality`, `version`, `availableQualities`, `playbackProgress`, `updatedAt`
- `seasons` - mapa sezonow (`"1"`, `"2"`, ...), kazdy zawiera liste odcinkow:
  - `id`
  - `title`
  - `description`
  - `available` (`true` gdy `episode.direct IS NOT NULL`, w przeciwnym razie `false`)
  - `availableQualities` (lista dostepnych jakosci dla odcinka; dla `.urlset` backend zwraca `1080p` i opcjonalnie `720p`, a bez `.urlset` pojedyncza wartosc z `episode.quality`)
  - `episode`
  - `season`
  - `createdAt`
  - `commentIds` (lista ID komentarzy przypisanych do odcinka)
  - `watched` (`true` jesli istnieje rekord w `watched_episode` dla pary `(user_id, episode_id)`, w przeciwnym razie `false`)
- kazdy odcinek w `seasons` zwraca dodatkowo `playbackProgress` (`PlaybackProgressView` albo `null`)

## Model systemowy `series_active_episode`

Stan aktywnego odcinka jest przechowywany w systemowej bazie aplikacji jako osobny model:

- tabela: `series_active_episode`
- unikalnosc: jedna aktywna pozycja na `(user_id, series_id)`
- pola biznesowe:
  - `user_id`
  - `series_id`
  - `episode_id`
  - `created_at`
  - `updated_at`

Ten model sluzy do synchronizacji miedzy klientami aplikacji i nie zmienia danych katalogowych serialu/odcinka w Filman DB.

## Znaczenie pola `watched`

Pole `watched` jest wyliczane dla aktualnie uwierzytelnionego uzytkownika, ktory wyslal request:

- `true` - gdy istnieje rekord w tabeli `watched_episode` dla tego uzytkownika i danego odcinka,
- `false` - gdy rekordu nie ma (albo uzytkownik nie jest zalogowany).

## Znaczenie pola `playbackProgress`

Pole `playbackProgress` jest zwracane dla aktualnie uwierzytelnionego uzytkownika w nastepujacych miejscach:

- `null` - gdy dla aktualnego uzytkownika nie istnieje rekord w tabeli `item_time`
- obiekt `PlaybackProgressView` - gdy taki rekord istnieje

Pole jest zwracane w `GET /series/{seriesId}/episode/{episodeId}`, w `GET /series/{id}` dla `activeEpisode` i listy odcinkow w `seasons`, a takze w `POST /series/search` dla `activeEpisode`.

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

## Gotowe requesty dla kolekcji serialowych

Ponizsze payloady odwzorowuja wskazane kryteria biznesowe przez `POST /series/search`.

### 4. Popularne seriale

Odwzorowanie SQL:
- `v.date >= DATE(NOW()) - INTERVAL 2 DAY` -> filtr `view_date >= 2`
- `visible = 1` -> filtr `visible = 1`
- `episode.direct IS NOT NULL` -> filtr `direct != null`
- `ORDER BY count DESC` -> sort `view_count DESC`

```json
{
  "page": 1,
  "itemsPerPage": 10,
  "filters": [
    { "type": "view_date", "condition": "gte", "value": 2 },
    { "type": "visible", "condition": "equals", "value": 1 },
    { "type": "direct", "condition": "not_equals", "value": null }
  ],
  "sorts": [
    { "type": "view_count", "direction": "DESC" }
  ]
}
```

Uwaga:
- W podanym SQL pojawia sie `SELECT ..., 'favourite', view`, ale bez warunku `WHERE favourite = 1`. Dlatego do odwzorowania kryterium "Popularne seriale" filtr `favourite` nie jest potrzebny.

### 5. Losowe seriale

To kryterium nie bylo w pelni obslugiwane przez search API, bo brakowalo filtra `favourite` i sortowania `random`. Zostaly dodane.

Odwzorowanie SQL:
- `favourite = 1` -> filtr `favourite = 1`
- `visible = 1` -> filtr `visible = 1`
- `episode.direct IS NOT NULL` -> filtr `direct != null`
- `ORDER BY RAND()` -> sort `random`

```json
{
  "page": 1,
  "itemsPerPage": 10,
  "filters": [
    { "type": "favourite", "condition": "equals", "value": 1 },
    { "type": "visible", "condition": "equals", "value": 1 },
    { "type": "direct", "condition": "not_equals", "value": null }
  ],
  "sorts": [
    { "type": "random", "direction": "DESC" }
  ]
}
```








