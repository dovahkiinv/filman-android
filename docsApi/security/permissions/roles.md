# Role i dziedziczenie

Role są konfigurowane parametrem `app.permissions.roles` i ładowane przez `InMemoryRoleRepository`.

## Aktualna konfiguracja

### `ROLE_USER`

- dziedziczy: brak
- permissions:
  - `auth.*`
  - `users.me.*`

### `ROLE_ADMIN`

- dziedziczy:
  - `ROLE_USER`
- permissions:
  - `users.*`

## Rozwiązywanie efektywnych permissions

`EffectivePermissionsResolver`:
1. zaczyna od direct permissions użytkownika,
2. dodaje permissions roli,
3. przechodzi rekurencyjnie po `inherits`.

Wynik ma postać mapy (`array<string,true>`) dla szybkiego lookupu.
