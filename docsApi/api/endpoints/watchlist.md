# Endpointy: Watchlist

## `PUT /watchlist`

Dodaje wpis do listy „do obejrzenia” (ustawia `visible = 1`) dla zalogowanego użytkownika.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Request body:
  - `sourceTarget` — `movie` albo `series`.
  - `sourceId` — ID filmu lub serialu.
- Odpowiedź: `WatchlistVisibilityView` z polem `visible` (`true`).

## `DELETE /watchlist`

Usuwa wpis z listy „do obejrzenia” (ustawia `visible = 0`) dla zalogowanego użytkownika.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Request body:
  - `sourceTarget` — `movie` albo `series`.
  - `sourceId` — ID filmu lub serialu.
- Odpowiedź: `WatchlistVisibilityView` z polem `visible` (`false`).

### Przykład payload

```json
{
  "sourceTarget": "movie",
  "sourceId": 123
}
```

## `GET /watchlist`

Zwraca listę wpisów „do obejrzenia” zalogowanego użytkownika.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Odpowiedź: `WatchlistListView` z podziałem na:
  - `movies` — lista filmów do obejrzenia,
  - `series` — lista seriali do obejrzenia.

### Zasady filtrowania

Endpoint zwraca wyłącznie rekordy:

- z tabeli `waiting` o `visible = 1`,
- oraz powiązane z widocznym rekordem docelowym (`movie.visible = 1` albo `series.visible = 1`).

### Przykładowa odpowiedź

```json
{
  "movies": [
    {
      "id": 101,
      "title": "Incepcja",
      "year": 2010
    }
  ],
  "series": [
    {
      "id": 202,
      "title": "Breaking Bad",
      "year": 2008
    }
  ]
}
```
