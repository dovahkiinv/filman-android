# PermissionVoter

## Co wspiera voter

`supports()` akceptuje atrybuty, które:
- nie zaczynają się od `ROLE_`,
- mają format z co najmniej jedną kropką,
- kończą się akcją z `PermissionType` lub wildcardem `*`.

## Źródło permissions

W `voteOnAttribute()`:
- jeśli request ma `_api_token_permissions`, voter używa ich jako direct permissions i pomija role,
- w innym przypadku bierze:
  - role z użytkownika,
  - permissions użytkownika.

## Przebieg decyzji

1. Zbuduj efektywny zbiór permissions (`resolver`).
2. Zbuduj `Permission` z wymaganego atrybutu.
3. Sprawdź `grantCandidates()`.
4. Jeśli któryś kandydat pasuje:
   - zbuduj `PermissionContext`,
   - uruchom wszystkie `PermissionConditionInterface`, które `supports()` dany atrybut.
5. Jeśli żadna condition nie zablokuje, dostęp jest przyznany.

## Conditions

Interfejs warunków istnieje, ale aktualnie brak implementacji w kodzie.
To oznacza, że obecnie decyduje głównie matching permission + wildcard.
