# Security

Sekcja opisuje uwierzytelnianie i autoryzacje: od mechanizmow logowania po model permissions oraz role.
To glowny punkt wejscia dla zmian zwiazanych z bezpieczenstwem API.

## Spis tresci

- [Zakres](#zakres)
- [Mapa dokumentacji bezpieczenstwa](#mapa-dokumentacji-bezpieczenstwa)
- [Jak czytac te sekcje](#jak-czytac-te-sekcje)

## Zakres

Ta czesc dokumentacji obejmuje:

- **authentication** - aktualnie aktywne mechanizmy JWT i refresh token; kod dla `ApiToken` istnieje, ale nie jest podpiety do firewalla `api`
- **permissions** - model uprawnien, role i proces podejmowania decyzji dostepu

## Mapa dokumentacji bezpieczenstwa

- [Authentication](./authentication.md) - mechanizmy JWT, refresh token i ograniczenia runtime.
- [Permissions overview](./permissions/README.md) - przeglad modelu permissions.
- [Permissions model](./permissions/model.md) - slownik, wildcardy i kandydaci grantow.
- [Permissions roles](./permissions/roles.md) - role z konfiguracji i dziedziczenie.
- [Permissions voter](./permissions/voter.md) - logika glosowania `PermissionVoter`.

## Jak czytac te sekcje

1. Zacznij od `authentication.md`, aby zrozumiec tozsamosc i zrodlo uprawnien.
2. Nastepnie przeczytaj `permissions/README.md` oraz `permissions/model.md`.
3. Na koncu przejdz do `roles.md` i `voter.md`, aby zobaczyc pelny przeplyw autoryzacji.
