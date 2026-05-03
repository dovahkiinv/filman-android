# Endpointy: Comment

## `GET /comments/{id}`

Zwraca pojedynczy komentarz po identyfikatorze.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Parametry:
  - `id` - liczba calkowita (`\d+`).
- Odpowiedz: `CommentView`.
- Blad `404`: gdy komentarz o podanym ID nie istnieje.

## Dane zwracane w `CommentView`

- `id`
- `userId`
- `movieId`
- `seriesId`
- `episodeId`
- `comment`
- `parentId`
- `spoiler`
- `up`
- `down`
- `modifiedAt`
- `createdAt`

## Uwagi

- Pole `movieId`, `seriesId` albo `episodeId` wskazuje, z jakim typem tresci powiazany jest komentarz.
- Dla komentarza glownego `parentId` ma wartosc `null`.
