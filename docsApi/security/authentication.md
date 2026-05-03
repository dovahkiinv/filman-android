# Uwierzytelnianie

## Firewall API

Aplikacja dziala ze stateless firewallem `api` i glownym entry pointem JWT.
Aktywne sa tylko mechanizmy `jwt` oraz `refresh_jwt`.

Publicznie dopuszczone w `access_control`:
- `/_profiler`
- `/_wdt`
- `/auth/login`
- `/auth/token/refresh`
- `/auth/device/authorizations`
- `/auth/device/token`
- `/docs`

Trasy debugowe Symfony sa dostepne bez JWT tylko w srodowisku developerskim, zeby toolbar/profiler nie wpadal w `401 JWT Token not found`.

Wszystkie pozostale endpointy API wymagaja `IS_AUTHENTICATED_FULLY`.

## ApiToken w obecnym runtime

W repozytorium istnieje `ApiTokenAuthenticator` oraz model `ApiToken`, ale ten authenticator nie jest obecnie skonfigurowany pod firewallem `api`.

Praktyczny skutek:
- requesty z `Authorization: ApiToken ...` nie sa akceptowane przez aktualny runtime,
- requesty z naglowkiem `X-API-Token` tez nie sa akceptowane,
- dokumentacja endpointow powinna traktowac `Bearer JWT` jako jedyny aktywny mechanizm auth dla endpointow chronionych.

## JWT (`Bearer`)

- Login tworzy JWT i refresh token przypiete do `Device`.
- Login wykonuje premium gate i przy braku aktywnego premium zwraca `401` z `reason: premium_required`.
- Warstwa requestu normalizuje naglowek `Authorization` do pojedynczego stringa i poprawnej postaci `Bearer ...`, co zabezpiecza runtime przed bledami typu zduplikowany/proxyjowany naglowek przekazany jako tablica.
- Claim identyfikujacy usera w JWT jest jawnie oparty o `email`, zgodnie z providerem `app_user_provider`.
- Dla nowych sesji payload JWT zawiera claim `device_code`.
- `GET /auth/me` zwraca `device_code` aktualnego tokena.
- Kazde poprawnie uwierzytelnione wywolanie z JWT odswieza `last_activity_at` aktualnego `Device`.
  - zapis do DB jest ograniczony do maksymalnie jednego update'u na `60` sekund per urzadzenie
- Listener `JWTDecodedEvent` odrzuca token, jesli `device_code` wskazuje usuniete lub zrevokowane urzadzenie.
- Gdy JWT zostanie odrzucony przez walidacje `device_code`, odpowiedz `401` zawiera diagnostyczne `reason`: `device_not_found` albo `device_revoked`.

## Premium gate (`UserChecker`)

Premium gate jest wykonywany podczas `POST /auth/login` oraz `POST /auth/token/refresh`.

- `POST /auth/login` sprawdza premium.
- Dalsze requesty z access tokenem JWT nie odswiezaja ani nie egzekwuja premium przez `UserChecker`.
- Brak aktywnego premium konczy sie `401` przy probie logowania albo odswiezenia access tokena przez refresh token.
- Dla obu tych przypadkow API zwraca jednoznaczne `reason: premium_required`, zebys klient mogl obsluzyc ten przypadek bez parsowania ogolnego komunikatu.
- `UserChecker` moze odswiezyc lokalne `premiumUntil` na podstawie danych z Filman DB, ale nie zapisuje juz statusu premium z powrotem do zewnetrznej bazy.

## Refresh token

- Refresh token moze byc powiazany z `device_id`.
- `POST /auth/token/refresh` uruchamia premium gate przez `UserChecker`.
- `POST /auth/token/refresh` jest obslugiwany przez authenticator refresh tokena, nie przez standardowy token `Bearer JWT`; aktywnosc `Device` dla tego flow jest aktualizowana w dedykowanym subscriberze refresh tokena.
- Gdy `Device` zostaje zrevokowany, refresh tokeny przypiete do tego urzadzenia sa usuwane.
- Refresh dla zrevokowanego urzadzenia konczy sie `401 Unauthorized`.

## Device model

`Device` reprezentuje konkretna sesje/instalacje klienta i jest tworzony dla nowych logowan JWT oraz dla udanego TV device flow.

Przechowywane sa m.in.:
- `device_code`
- `slot_type` (`app` albo `tv`)
- metadata klienta (`name`, `platform`, `type`, `app_version`)
- `created_at`
- `last_seen_at`
- `last_activity_at`
- `revoked_at`

Reguly slotow:
- konto moze miec maksymalnie `1` aktywne `app` i `1` aktywne `tv`
- aktywne oznacza `revoked_at IS NULL` oraz `last_activity_at` z ostatnich `5` minut
- takeover slotu nie ma cooldownu i moze od razu wylogowac poprzednie aktywne urzadzenie w tym samym slocie

## Device authorization flow (TV)

- TV pobiera `device_code` i `user_code` przez `POST /auth/device/authorizations`.
- Telefon zalogowany przez JWT rozwiazuje kod przez `resolve` i zatwierdza pairing przez `approve`.
- TV polluje `POST /auth/device/token` do czasu otrzymania `JWT + refresh_token`.
- Kody parowania sa wazne 2 minuty (`expires_at` jako unix timestamp).

## Natychmiastowe wylogowanie urzadzenia

Revokacja `Device` powoduje:
1. usuniecie refresh tokenow urzadzenia,
2. odrzucenie kolejnych requestow z istniejacym JWT tego urzadzenia przez walidacje `device_code` podczas dekodowania JWT.

### `POST /auth/logout`

- endpoint wymaga aktualnego `Bearer JWT`,
- request body nie jest wymagany, wiec pusty `POST /auth/logout` nie powinien konczyc sie bledem deserializacji,
- backend probuje odczytac `device_code` z payloadu JWT,
- jesli token nie niesie tego claimu, klient moze przekazac `deviceCode` jawnie w body albo przez `X-Device-Code`,
- revokowane jest cale biezace `Device`, a nie pojedynczy refresh token,
- wszystkie refresh tokeny przypiete do tego urzadzenia sa usuwane,
- kolejne requesty z tym JWT sa odrzucane przy nastepnym requestcie.

Ten sam mechanizm obsluguje tez `DELETE /auth/devices/{deviceCode}` dla zdalnego wylogowania dowolnego urzadzenia uzytkownika.
