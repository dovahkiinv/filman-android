# Model permissions

## Składnia

`Permission` wymaga wartości z kropką, np. `users.me.show`.

Reguły walidacji:
- segmenty: `a-z`, `0-9`, `_`, `-`
- wildcard `*` tylko jako ostatni segment

## Typy akcji (`PermissionType`)

Dopuszczalne akcje końcowe:
- `create`
- `show`
- `list`
- `update`
- `delete`

## Definicje domenowe (`PermissionDefinition`)

Aktualnie zdefiniowane:
- `users.me` z akcją `show` → finalnie `users.me.show`

## Grant candidates

Dla wymaganego permission wyliczani są kandydaci dopasowania.
Przykład dla `products.motorcycles.show`:

- `products.motorcycles.show`
- `products.motorcycles.*`
- `products.show`
- `products.*`

Voter uznaje dostęp, gdy którykolwiek kandydat istnieje w efektywnym zbiorze permissions.
