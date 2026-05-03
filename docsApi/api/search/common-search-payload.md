# Wspolny payload wyszukiwania (`/movies/search`, `/series/search`, `/common/search`)

## Pola request body

- `filters: array` - lista filtrow.
- `sorts: array` - lista sortowan.
- `page: int` - numer strony, min. `1`.
- `itemsPerPage: int` - pole zachowane dla kompatybilnosci; backend zawsze wymusza `10` elementow na stronie niezaleznie od przekazanej wartosci.

Backend nie liczy `totalItems` ani `totalPages`. Odpowiedz zawiera tylko przekazane `page` oraz wymuszone `itemsPerPage = 10`; jesli poprosisz o strone poza dostepnym zakresem, dostaniesz po prostu pusta liste `items`.

## Filtry

Kazdy filtr to obiekt:

```json
{
  "type": "title",
  "condition": "contains",
  "value": "matrix"
}
```

`payload` i `value` sa rownowazne - backend akceptuje oba pola.

### Wspierane `condition`

- `equals`
- `not_equals`
- `contains`
- `in`
- `not_in`
- `gte`
- `lte`
- `between`

> Uwaga: parser wejscia dopuszcza powyzsze warunki globalnie, ale konkretne filtry (`type`) implementuja tylko czesc z nich.

### Semantyka `null` dla `equals` / `not_equals`

- Dla filtrow opartych o bezposrednie porownanie SQL, `equals` z wartoscia `null` mapuje sie na `IS NULL`, a `not_equals` na `IS NOT NULL`.
- Dla filtrow relacyjnych opartych o `EXISTS` / `NOT EXISTS` (`category`, `view_date`) wartosc `null` oznacza odpowiednio brak lub obecnosc powiazanego rekordu.
- Dotyczy to `/movies/search`, `/series/search` oraz `/common/search`.

### Dodatkowe semantyki filtrowania

- `created_at`:
  - `gte` / `lte` przyjmuje pojedyncza date (`YYYY-MM-DD`).
  - `between` przyjmuje zakres, np. `{"from": "2026-03-01", "to": "2026-03-07"}`.
- `year`:
  - `gte` / `lte` przyjmuje rok jako liczbe calkowita.
  - `between` przyjmuje zakres, np. `{"from": 2018, "to": 2026}`.
- `imdb.rate`:
  - dostepny dla `/movies/search`, `/series/search` i `/common/search`.
  - `equals` / `not_equals` przyjmuje pojedyncza wartosc liczbowa lub `null`.
  - `gte` / `lte` przyjmuje pojedyncza wartosc liczbowa.
  - `between` przyjmuje zakres, np. `{"from": 7.0, "to": 8.5}`.
- `imdb.votes`:
  - dostepny dla `/movies/search`, `/series/search` i `/common/search`.
  - `equals` / `not_equals` przyjmuje pojedyncza wartosc liczbowa lub `null`.
  - `gte` / `lte` przyjmuje pojedyncza wartosc liczbowa.
  - `between` przyjmuje zakres, np. `{"from": 1000, "to": 50000}`.
- `view_date`:
  - filtruje date odslon z tabel `view_movie` / `view_series` (`...date`).
  - `gte` przyjmuje date (`YYYY-MM-DD`) lub liczbe dni wstecz (np. `3` = od dzisiaj minus 3 dni).
  - `lte` przyjmuje pojedyncza date.
  - `between` przyjmuje zakres dat, np. `{"from": "2026-03-01", "to": "2026-03-07"}`.
- `view_count`:
  - `gte` / `lte` przyjmuje liczbe calkowita.
  - `between` przyjmuje zakres, np. `{"from": 0, "to": 12000}`.
  - dla movie/series liczony jest jako agregacja po tabelach odslon (`view_movie` / `view_series`), a przy aktywnym `view_date` licznik respektuje to okno dat.
- `view_legacy_count`:
  - filtr i sort po legacy kolumnie `movie.view` / `series.view`.
  - `gte` / `lte` przyjmuje liczbe calkowita.
  - `between` przyjmuje zakres, np. `{"from": 0, "to": 12000}`.
- `visible`:
  - `equals` / `not_equals` przyjmuje `0` lub `1`.
  - `in` / `not_in` przyjmuje liste wartosci `0/1`.
  - backend stosuje ten filtr tylko wtedy, gdy zostanie jawnie wyslany w request body.
- `slider`:
  - dostepny dla `/movies/search`.
  - dla `/common/search` ogranicza wynik tylko do filmow.
  - `equals` / `not_equals` przyjmuje `0` lub `1`.
  - `in` / `not_in` przyjmuje liste wartosci `0/1`.
- `direct`:
  - dostepny dla `/movies/search`, `/series/search` i `/common/search`.
  - dla filmow dziala na `movie.direct`, a dla seriali relacyjnie po widocznych odcinkach (`episode.direct`).
  - `equals` / `not_equals` z wartoscia `null` sa traktowane jak `IS NULL` / `IS NOT NULL` lub odpowiednio brak/obecnosc dopasowanego rekordu relacyjnego.
- `favourite`:
  - dostepny dla `/series/search`.
  - dla `/common/search` ogranicza wynik tylko do seriali.
  - `equals` / `not_equals` przyjmuje `0` lub `1`.
  - `in` / `not_in` przyjmuje liste wartosci `0/1`.

## Sortowanie

Kazdy sort to obiekt:

```json
{
  "type": "rate",
  "direction": "DESC"
}
```

### Wspierane `type`

- `id`
- `title`
- `rate`
- `rate_count`
- `imdb_rate`
- `year`
- `created_at`
- `view_count`
- `view_legacy_count`
- `random`

### Wspierane kierunki

- `ASC`
- `DESC`

Jesli `sorts` jest puste, domyslnie uzywane jest: `id DESC`.

- `rate_count` mapuje sie na liczbe glosow IMDb (`movie.imdb_votes` / `series.imdb_votes`).
- `imdb_rate` mapuje sie na ocene IMDb (`movie.imdb_rate` / `series.imdb_rate`).

### Uwaga dla `random`

Sort `random` mapuje sie na `ORDER BY RAND()` i sluzy do zwracania losowych rekordow. W praktyce przekazana wartosc `direction` nie ma znaczenia.

## Aliasy pol wejsciowych

- Dla sortowania:
  - `field` jako alias `type`
  - `dir` lub `order` jako alias `direction`
- Dla filtra:
  - `value` jako alias `payload`
  - `payload` jako alias `value`

## Walidacja i bledy 400

Blad `400 Bad Request` (z `BadRequestHttpException`) pojawi sie gdy:

- `page < 1`
- brak `type` w filtrze
- nieobslugiwany `condition`
- brak `type/field` w sortowaniu
- nieobslugiwany typ sortowania
- nieobslugiwany kierunek sortowania
