# Endpointy: Auth

Wszystkie endpointy `api_auth_*` maja jawnie wylaczony cache HTTP. Odpowiedzi zwracaja `Cache-Control: private, no-store, no-cache, must-revalidate`, `Pragma: no-cache` oraz `Expires: 0`.

## `POST /auth/login`

Logowanie uzytkownika na podstawie poswiadczen zewnetrznych (WordPress/Filman). Kazda nowa sesja jest przypisana do modelu `Device`.

- Auth endpointu: publiczny.
- Login wykonuje premium gate. Przy braku aktywnego premium endpoint zwraca `401 Unauthorized` z `reason: premium_required`.
- Request body (`LoginInput`):
  - `username`
  - `password`
  - opcjonalnie: `deviceName`, `devicePlatform`, `deviceType`, `appVersion`, `takeOver`
- Odpowiedz (`LoginView`):
  - `token` (JWT)
  - `refreshToken`
  - `refreshTokenExpiration` (timestamp)
  - `deviceCode`
- Backend mapuje sesje do slotu `app` albo `tv`.
  - `deviceType = tv` zajmuje slot `tv`
  - wszystkie pozostale logowania zajmuja slot `app`
- Slot jest aktywny tylko wtedy, gdy `Device` wykonal poprawnie uwierzytelniony request w ostatnich `5` minutach.
- Gdy aktywny slot jest zajety i `takeOver = false`, endpoint zwraca `409 Conflict` z:
  - `reason: device_slot_occupied`
  - `slotType`
  - `canTakeOver`
  - `occupiedDevice`
- Przykladowa odpowiedz:

```json
{
  "reason": "device_slot_occupied",
  "message": "An active app device is already using this account.",
  "slotType": "app",
  "canTakeOver": true,
  "occupiedDevice": {
    "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo",
    "name": "Pixel 8",
    "platform": "android",
    "type": "mobile",
    "slotType": "app",
    "appVersion": "1.4.2",
    "createdAt": "2026-03-30T22:14:03+02:00",
    "lastSeenAt": "2026-03-30T23:27:40+02:00",
    "lastActivityAt": "2026-03-30T23:27:40+02:00"
  }
}
```
- Gdy `takeOver = true`, backend moze od razu przejac aktywny slot i wylogowac poprzednie urzadzenie.

## `POST /auth/token/refresh`

Odswiezenie JWT przez refresh token bundle, z zachowaniem tego samego `device_code` dla sesji powiazanych z `Device`.

- Auth endpointu: publiczny.
- To jedno z miejsc, w ktorych wykonywany jest premium gate przez `UserChecker`.
- Request body (`TokenRefreshInput`):
  - `refreshToken`
- Odpowiedz (`TokenRefreshView`):
  - `token`
  - `deviceCode` dla sesji device-bound

Jesli urzadzenie zostalo zrevokowane albo konto nie ma aktywnego premium, refresh konczy sie `401 Unauthorized`.
Przy braku premium odpowiedz zawiera jawne `reason: premium_required` oraz komunikat mozliwy do pokazania userowi.

## `POST /auth/logout`

Wylogowanie biezacego urzadzenia na podstawie aktualnego `Bearer JWT`.

- Wymagane uwierzytelnienie: `IS_AUTHENTICATED_FULLY`.
- Request body nie jest wymagany. Pusty `POST /auth/logout` jest poprawny.
- Backend w pierwszej kolejnosci dekoduje aktualny JWT, odczytuje z payloadu claim `device_code` i na tej podstawie identyfikuje biezace `Device`.
- Gdy aktualny JWT nie niesie `device_code`, klient moze przekazac identyfikator jawnie:
  - w body jako `deviceCode`,
  - albo w naglowku `X-Device-Code`.
- Dzialanie:
  - ustawia `revoked_at` na biezacym `Device`,
  - usuwa wszystkie refresh tokeny przypiete do tego urzadzenia,
  - powoduje odrzucanie kolejnych requestow z JWT tego urzadzenia przez walidacje `device_code` przy kazdym requestcie.
- Endpoint pozostaje dostepny takze po wygasnieciu premium, aby user mogl wylogowac biezace urzadzenie.

## `GET /auth/me`

Zwraca dane aktualnie zalogowanego uzytkownika oraz `deviceCode` powiazany z biezacym access tokenem.

## `GET /auth/devices`

Lista urzadzen biezacego uzytkownika.

- Wymagane uwierzytelnienie: `IS_AUTHENTICATED_FULLY`.
- Kazdy wpis zawiera m.in. `deviceCode`, metadata urzadzenia, `slotType`, `lastActivityAt`, daty oraz flage `isCurrent`.
- Endpoint pozostaje dostepny takze po wygasnieciu premium, aby user mogl zarzadzac sesjami.

## `DELETE /auth/devices/{deviceCode}`

Zdalne wylogowanie wskazanego urzadzenia.

- Wymagane uwierzytelnienie: `IS_AUTHENTICATED_FULLY`.
- Dzialanie:
  - ustawia `revoked_at` dla wskazanego `Device`,
  - usuwa wszystkie refresh tokeny przypiete do tego urzadzenia,
  - powoduje odrzucanie kolejnych requestow z JWT tego urzadzenia.
- Endpoint pozostaje dostepny takze po wygasnieciu premium, aby user mogl zdalnie zrevokowac sesje.

## `POST /auth/device/authorizations`

Tworzy kody do sparowania aplikacji TV.

- Auth endpointu: publiczny.
- Request body:
  - opcjonalnie `deviceName`, `devicePlatform`, `deviceType`, `appVersion`
- Pairing utworzony tym endpointem zawsze jest traktowany jako slot `tv`, nawet jesli klient nie poda `deviceType`.
- Odpowiedz:
  - `deviceCode`
  - `userCode` (6 cyfr)
  - `expiresAt` (unix timestamp w sekundach)
  - `interval` (sekundy pomiedzy kolejnymi probami pollingu)
- IP do throttlingu jest odczytywane jako realny adres klienta zza zaufanego proxy (`X-Forwarded-For`).
- Throttling:
  - max `10` wywolan na `8` minut per IP.

## `POST /auth/device/authorizations/resolve`

Rozwiazuje pairing po `userCode` albo `deviceCode` dla zalogowanej aplikacji mobilnej. To jest backendowy endpoint obslugujacy ten sam ekran/aplikacyjny flow, na ktory trafia uzytkownik po zeskanowaniu QR albo po recznym wpisaniu 6-cyfrowego kodu.

- Wymagane uwierzytelnienie: `IS_AUTHENTICATED_FULLY`.
- Request body:
  - jedno z: `userCode` albo `deviceCode`
- Odpowiedz:
  - `deviceCode`
  - `userCode`
  - `status`
  - metadata urzadzenia
  - `expiresAt`
- IP do throttlingu dla `userCode` jest odczytywane jako realny adres klienta zza zaufanego proxy (`X-Forwarded-For`).
- Throttling:
  - dla recznego wpisania `userCode`: max `10` prob na `8` minut per IP,
  - dla `deviceCode` z QR: brak dodatkowego limitera na tym endpointcie.

## `POST /auth/device/authorizations/approve`

Zatwierdza pairing TV z telefonu.

- Wymagane uwierzytelnienie: `IS_AUTHENTICATED_FULLY`.
- Request body:
  - `deviceCode`
  - opcjonalnie: `takeOver`
- Throttling:
  - max `5` prob na `2` minuty per `device_code`.
- Gdy aktywny slot `tv` jest zajety i `takeOver = false`, endpoint zwraca `409 Conflict` z `reason: device_slot_occupied`.
- Gdy `takeOver = true`, backend od razu przejmuje slot `tv` i wylogowuje poprzednie aktywne urzadzenie.

## `POST /auth/device/authorizations/reject`

Odrzuca pairing TV z telefonu.

- Wymagane uwierzytelnienie: `IS_AUTHENTICATED_FULLY`.
- Request body:
  - `deviceCode`
- Throttling:
  - max `5` prob na `2` minuty per `device_code`.

## `POST /auth/device/token`

TV polluje po tokeny sesji.

- Auth endpointu: publiczny.
- Request body:
  - `deviceCode`
- Sukces:
  - `token`
  - `refreshToken`
  - `refreshTokenExpiration`
  - `deviceCode`
- Bledy:
  - `invalid_device_code`
  - `authorization_pending`
  - `access_denied`
  - `authorization_consumed`
  - `expired_token`
  - `slow_down`
  - `device_slot_occupied`
- Throttling:
  - max `1` request na `5` sekund per `device_code`.

## Utrzymanie kodow autoryzacji TV

Scheduler backendu uruchamia co godzine cleanup tabeli `device_authorization` i usuwa nieaktywne wpisy, czyli:

- kody wygasniete,
- kody odrzucone,
- kody juz zuzyte.
- wymaga uruchomionego worker'a `php bin/console messenger:consume scheduler_default -vvv --no-interaction`.
- ten sam cleanup mozna wywolac recznie komenda `php bin/console app:auth:device-authorizations:cleanup`.

## Generowanie linku QR po stronie aplikacji

Backend nie zwraca URL do QR. Klient generuje go samodzielnie na podstawie `device_code`.

Wzorzec linku do zakodowania w QR:

`<app-link-base>/auth/device/confirm?device_code={urlencoded(device_code)}`

Zasady:
- do QR trafia tylko `device_code`,
- link QR ma otwierac ten sam ekran/aplikacyjny endpoint `/auth/device/confirm`, na ktorym uzytkownik moze tez recznie wpisac `user_code`,
- po otwarciu tego ekranu klient wywoluje ten sam backendowy endpoint `POST /auth/device/authorizations/resolve`, przekazujac albo `deviceCode` z QR, albo `userCode` z formularza,
- `user_code` sluzy jako fallback do recznego wpisania,
- po rozwiazaniu kodu aplikacja mobilna powinna wywolac `approve` albo `reject`.


