# Permissions - overview

Model permissions opiera sie na polaczeniu rol, uprawnien bezposrednich uzytkownika oraz opcjonalnych uprawnien z API tokenu.
Decyzje dostepu podejmuje `PermissionVoter`, ktory porownuje wymagane uprawnienie z efektywnym zbiorem permissions.

## Spis tresci

- [Zrodla uprawnien](#zrodla-uprawnien)
- [Proces autoryzacji w skrocie](#proces-autoryzacji-w-skrocie)
- [Wazne ograniczenie](#wazne-ograniczenie)
- [Stan runtime](#stan-runtime)
- [Dalsza lektura](#dalsza-lektura)

## Zrodla uprawnien

Efektywny zestaw uprawnien moze pochodzic z kilku miejsc:

- role (`ROLE_*`) ladowane z konfiguracji
- bezposrednie permissions uzytkownika
- opcjonalne permissions przypisane do API tokenu

## Proces autoryzacji w skrocie

1. System agreguje uprawnienia z rol i zrodel bezposrednich.
2. Jesli request dostarcza `_api_token_permissions`, voter uwzglednia permissions tokenu zamiast rol usera.
3. `PermissionVoter` porownuje wymagane uprawnienie z wyliczonym zbiorem efektywnym.
4. Wynik glosowania decyduje o przyznaniu lub odmowie dostepu.

## Wazne ograniczenie

`ApiToken` dopuszcza wylacznie permissions zdefiniowane explicite w `PermissionDefinition::allPermissions()`.
Oznacza to, ze wildcardy (np. `users.me.*`) nie przejda walidacji podczas tworzenia tokena API.

## Stan runtime

Kod `PermissionVoter` wspiera tryb oparty o `ApiToken`, ale w obecnym runtime nie jest on osiagalny przez HTTP, dopoki `ApiTokenAuthenticator` nie zostanie podpiety do firewalla `api`.

To oznacza, ze dzis:
- zwykle requesty HTTP korzystaja z roli i direct permissions usera
- galaz z `_api_token_permissions` pozostaje przygotowana pod przyszle wlaczenie `ApiToken`
- dokumentacja runtime nie powinna sugerowac, ze `ApiToken` jest aktywnym mechanizmem logowania

## Dalsza lektura

- [Model](./model.md) - szczegoly slownika uprawnien i dopasowania wildcardow.
- [Roles](./roles.md) - mapowanie rol na zestawy permissions.
- [Voter](./voter.md) - pelna logika podejmowania decyzji dostepu.
