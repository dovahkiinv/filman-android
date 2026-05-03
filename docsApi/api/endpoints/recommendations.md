# Recommendations

Endpoint udostepnia kolekcje rekomendacji dla filmu albo serialu na podstawie tabeli `recommendations`.

Kazdy wpis jest powiazaniem:

- `source_type`: `movie` albo `series`
- `source_id`: identyfikator filmu albo serialu, dla ktorego pobieramy kolekcje
- `target_type`: `movie` albo `series`
- `target_id`: identyfikator rekomendowanego filmu albo serialu
- `type`: typ kolekcji, np. `similar`, `sequel`, `spin-off`

Dla `source_type=series` i `target_type=series` identyfikatory wskazuja na rekordy z tabeli `series`, nie na `episode`.

## POST /recommendations/{sourceType}/{sourceId}

Zwraca paginowana mieszana liste rekomendacji `movie` i `series` dla zadanego zrodla.

- Wymagane uwierzytelnienie: `Bearer JWT` (`IS_AUTHENTICATED_FULLY`).
- Endpoint korzysta z aktualnej konfiguracji firewalla `api`; schemat `ApiToken` nie jest obecnie aktywny w runtime.

Lista jest:

- filtrowana po polu `type` z body,
- ograniczana do pozycji dostepnych do odtwarzania,
- sortowana malejaco po `score`,
- ograniczona do widocznych rekordow docelowych (`movie.visible = 1` albo `series.visible = 1`),
- stronicowana po `page` i `itemsPerPage`,
- cache'owana on-demand w Redis na `24h`.

### Parametry sciezki

- `sourceType`: `movie` albo `series`
- `sourceId`: dodatni identyfikator zrodla

### Body JSON

- `type`: typ kolekcji; obslugiwane wartosci: `similar`, `sequel`, `spin-off`; domyslnie `similar`
- `page`: numer strony, minimum `1`, domyslnie `1`
- `itemsPerPage`: pole zachowane dla kompatybilnosci; backend zawsze wymusza `10` elementow na strone niezaleznie od przekazanej wartosci

### Request

```http
POST /recommendations/movie/1
Authorization: Bearer <token>
Content-Type: application/json

{
  "type": "sequel",
  "page": 1,
  "itemsPerPage": 10
}
```

### Response 200

```json
{
  "sourceType": "movie",
  "sourceId": 1,
  "type": "sequel",
  "items": [
    {
      "type": "movie",
      "id": 7118,
      "title": "Toy Story 2",
      "description": "Woody gets stolen by a toy collector.",
      "available": true,
      "year": 1999,
      "rate": 7.8,
      "viewCount": 15324,
      "score": 98,
      "position": 1,
      "posterUrl": "https://cloud.vodi.cc/img/poster/big/7118.jpg",
      "bannerUrl": "https://cloud.vodi.cc/img/photo/7118.jpg",
      "createdAt": "2026-03-04T20:51:57+00:00"
    },
    {
      "type": "series",
      "id": 910,
      "title": "Monsters at Work",
      "description": "Tylor starts work at Monsters, Inc. after the city switches from screams to laughter.",
      "available": true,
      "year": 2021,
      "rate": 6.9,
      "viewCount": 8421,
      "score": 91,
      "position": 2,
      "posterUrl": "https://cloud.vodi.cc/img/poster/big/910-series.jpg",
      "bannerUrl": "https://cloud.vodi.cc/img/photo/910-series.jpg",
      "createdAt": "2026-03-05T18:20:00+00:00"
    }
  ],
  "page": 1,
  "itemsPerPage": 10
}
```

### Uwagi

- Kolekcja moze zawierac jednoczesnie wpisy `movie` i `series`.
- `available=true` dla filmu oznacza, ze `movie.direct IS NOT NULL`.
- `available=true` dla serialu oznacza, ze istnieje przynajmniej jeden widoczny odcinek z `episode.direct IS NOT NULL`.
- Publiczne API nie wystawia obecnie przelacznika tej reguly; rekomendacje sa domyslnie zawezane do filmow z `movie.direct IS NOT NULL` i seriali z co najmniej jednym widocznym odcinkiem z `episode.direct IS NOT NULL`.
- Cache recommendations nie ma schedulera warmupu; po wygasnieciu wpis odswieza sie dopiero przy kolejnym identycznym requestcie.
- URL-e obrazkow w odpowiedzi sa stabilne w ramach jednego wpisu cache przez caly czas jego zycia.
