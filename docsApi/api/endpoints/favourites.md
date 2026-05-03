# Endpointy: Favourite

## `PUT /favourites`

Dodaje wpis do ulubionych (ustawia `visible = 1`) dla zalogowanego użytkownika.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Request body:
  - `sourceTarget` — `movie` albo `series`.
  - `sourceId` — ID filmu lub serialu.
- Odpowiedź: `FavouriteVisibilityView` z polem `visible` (`true`).

## `DELETE /favourites`

Usuwa wpis z ulubionych (ustawia `visible = 0`) dla zalogowanego użytkownika.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Request body:
  - `sourceTarget` — `movie` albo `series`.
  - `sourceId` — ID filmu lub serialu.
- Odpowiedź: `FavouriteVisibilityView` z polem `visible` (`false`).

### Przykład payload

```json
{
  "sourceTarget": "movie",
  "sourceId": 123
}
```

## `GET /favourites`

Zwraca listę ulubionych wpisów zalogowanego użytkownika.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Odpowiedź: `FavouriteListView` z podziałem na:
  - `movies` — lista ulubionych filmów,
  - `series` — lista ulubionych seriali.

### Zasady filtrowania

Endpoint zwraca wyłącznie rekordy:

- z tabeli `favourite` o `visible = 1`,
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
