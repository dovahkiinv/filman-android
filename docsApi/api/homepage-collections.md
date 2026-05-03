# Homepage collections

Ten plik zbiera w jednym miejscu 5 gotowych requestow do API dla kolekcji:

- Filmy na czasie
- Filmy na topie
- Losowe filmy
- Popularne seriale
- Losowe seriale

## Uwaga o cache

Te kolekcje sa obslugiwane przez search template cache w Redis, jesli payload pasuje do zdefiniowanego wzorca.

W praktyce oznacza to:

- backend zapisuje do Redis tylko `shared payload`,
- scheduler odswieza krytyczne wpisy homepage co `20` minut,
- dane per-user, np. progress bar albo `activeEpisode`, sa doklejane po odczycie z cache shared payload.

Jesli potrzebujesz szczegolow implementacyjnych, przejdz do:

- [Cache: Search template cache](../cache/search-template-cache.md)
- [API: Redis search cache](./search/redis-search-cache.md)

Wszystkie requesty korzystaja z istniejacych endpointow:

- `POST /movies/search`
- `POST /series/search`

Pole `itemsPerPage` mozna nadal przekazac dla kompatybilnosci, ale backend zawsze wymusza wartosc `10`.

## 1. Filmy na czasie

Kryteria:

- `created_date >= DATE(NOW()) - INTERVAL 6 DAY`
- `visible = 1`
- `direct IS NOT NULL`
- `view <= 12000`
- `ORDER BY view DESC`

Request:

```http
POST /movies/search
Content-Type: application/json
Authorization: Bearer <token>
```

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

Uwaga:

- Data `2026-03-19` odpowiada 6 dniom wstecz liczonym od `2026-03-25`.
- Dla `created_at` trzeba podac konkretna date. Search API nie ma specjalnego wariantu "ostatnie N dni" dla daty utworzenia.

## 2. Filmy na topie

Kryteria:

- `view_movie.date >= DATE(NOW()) - INTERVAL 3 DAY`
- `visible = 1`
- `direct IS NOT NULL`
- `year >= 2018`
- `ORDER BY view_count DESC`

Request:

```http
POST /movies/search
Content-Type: application/json
Authorization: Bearer <token>
```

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

## 3. Losowe filmy

Kryteria:

- `slider = 1`
- `visible = 1`
- `direct IS NOT NULL`
- `ORDER BY RAND()`

Request:

```http
POST /movies/search
Content-Type: application/json
Authorization: Bearer <token>
```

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

## 4. Popularne seriale

Kryteria:

- `view_series.date >= DATE(NOW()) - INTERVAL 2 DAY`
- `visible = 1`
- serial ma przynajmniej jeden widoczny odcinek z `episode.direct IS NOT NULL`
- `ORDER BY count DESC`

Request:

```http
POST /series/search
Content-Type: application/json
Authorization: Bearer <token>
```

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

- W dostarczonym SQL pojawia sie `SELECT ..., 'favourite', view`, ale bez warunku `WHERE favourite = 1`, wiec filtr `favourite` nie jest tu potrzebny.
- Filtr `direct != null` dla seriali jest relacyjny: zwraca seriale, ktore maja co najmniej jeden widoczny odcinek z ustawionym `episode.direct`.

## 5. Losowe seriale

Kryteria:

- `favourite = 1`
- `visible = 1`
- serial ma przynajmniej jeden widoczny odcinek z `episode.direct IS NOT NULL`
- `ORDER BY RAND()`

Request:

```http
POST /series/search
Content-Type: application/json
Authorization: Bearer <token>
```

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

## Powiazane dokumenty

- [API: Redis search cache](./search/redis-search-cache.md)
- [Cache: Search template cache](../cache/search-template-cache.md)
- [Movies endpoint](./endpoints/movies.md)
- [Series endpoint](./endpoints/series.md)
- [Common search payload](./search/common-search-payload.md)

