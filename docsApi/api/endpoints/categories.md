# Endpointy: Category

## `GET /categories`

Zwraca pełną listę kategorii z bazy Filman.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Paginacja: wyłączona (`paginationEnabled: false`).
- Odpowiedź: lista `CategoryView`.

## Dane zwracane

Każdy element zawiera:
- `id`
- `name`
