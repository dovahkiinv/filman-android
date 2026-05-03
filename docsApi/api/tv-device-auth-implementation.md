# Implementacja logowania TV przez aplikacje mobilna

Dokument opisuje, jak zaimplementowac logowanie aplikacji TV przy pomocy zalogowanej aplikacji na telefonie.

## Cel

Uzytkownik nie wpisuje loginu i hasla na TV.
Zamiast tego:
- TV generuje `device_code` i `user_code`,
- TV pokazuje QR i 6-cyfrowy kod,
- zalogowana aplikacja mobilna rozwiazuje pairing i zatwierdza logowanie,
- TV odbiera `JWT + refresh_token`.

## Pojecia

- `device_code` - techniczny identyfikator pairingu i urzadzenia; trafia do QR i do JWT.
- `user_code` - 6-cyfrowy kod wpisywany recznie przez uzytkownika na telefonie.
- `Device` - model backendowy reprezentujacy konkretne urzadzenie/sesje.
- `DeviceAuthorization` - krotkotrwaly rekord pairingu wazny 2 minuty.

## Route po stronie aplikacji mobilnej

Rekomendowany route klientowy:

`/auth/device/confirm`

To jest ekran aplikacji mobilnej, nie endpoint backendowy.

Ekran obsluguje dwa wejscia:
- z QR: `/auth/device/confirm?device_code={urlencoded(device_code)}`
- reczne wpisanie `user_code` na tym samym ekranie

## Backendowe endpointy wykorzystywane przez klientow

### TV

1. `POST /auth/device/authorizations`
2. `POST /auth/device/token`
3. `POST /auth/token/refresh`

### Mobile

1. `POST /auth/device/authorizations/resolve`
2. `POST /auth/device/authorizations/approve`
3. `POST /auth/device/authorizations/reject`

Wszystkie endpointy mobilne wymagaja zalogowanego uzytkownika przez JWT.

## Implementacja po stronie TV

### Krok 1. Utworzenie pairingu

Po wejsciu na ekran logowania TV wywoluje:

`POST /auth/device/authorizations`

Przyklad body:

```json
{
  "deviceName": "Samsung TV Living Room",
  "devicePlatform": "android_tv",
  "deviceType": "tv",
  "appVersion": "1.2.3"
}
```

Przykladowa odpowiedz:

```json
{
  "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo",
  "userCode": "123456",
  "expiresAt": 1774003200,
  "interval": 5
}
```

TV zapisuje:
- `deviceCode`
- `userCode`
- `expiresAt`
- `interval`

### Krok 2. Ekran logowania TV

TV pokazuje:
- 6-cyfrowy `user_code`,
- licznik do wygaśnięcia,
- QR wygenerowany po stronie klienta.

### Krok 3. Generowanie QR

QR musi zawierac link:

`<app-link-base>/auth/device/confirm?device_code={urlencoded(device_code)}`

Zasady:
- do QR trafia tylko `device_code`,
- `user_code` nie trafia do QR,
- QR otwiera ten sam ekran co reczne wpisanie kodu.

### Krok 4. Polling po tokeny

TV wywoluje cyklicznie:

`POST /auth/device/token`

Body:

```json
{
  "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo"
}
```

Jesli backend zwroci `409 device_slot_occupied`, aplikacja mobilna powinna pokazac, ze inny aktywny TV juz korzysta z konta, a po potwierdzeniu usera ponowic request `approve` z `takeOver: true`.

Polling nalezy wykonywac nie czesciej niz co `interval` sekund.

### Krok 5. Obsluga odpowiedzi na TV

- `200` - zapisujesz sesje i logujesz usera,
- `400 authorization_pending` - czekasz dalej,
- `403 access_denied` - pokazujesz, ze autoryzacja zostala odrzucona,
- `409 authorization_consumed` - przerywasz polling,
- `409 device_slot_occupied` - traktujesz jako konflikt slotu i prosisz usera o ponowne potwierdzenie w aplikacji mobilnej,
- `410 expired_token` - pokazujesz, ze kod wygasl i generujesz nowy,
- `429 slow_down` - zwiekszasz odstep miedzy requestami.

### Krok 6. Zapis sesji TV

Po sukcesie TV zapisuje:
- `token`,
- `refreshToken`,
- `refreshTokenExpiration`,
- `deviceCode`.

## Implementacja po stronie aplikacji mobilnej

### Jeden ekran dla QR i kodu recznego

Aplikacja mobilna powinna miec jeden ekran:

`/auth/device/confirm`

Ten ekran obsluguje:
- wejscie z `device_code` z QR,
- wpisanie `user_code` recznie.

### Wejscie z QR

Po otwarciu route z query `device_code`:
1. sprawdzasz, czy user jest zalogowany,
2. jesli nie, kierujesz go na login i wracasz na ten sam route,
3. wywolujesz backend:

`POST /auth/device/authorizations/resolve`

```json
{
  "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo"
}
```

### Wejscie reczne z kodu 6-cyfrowego

Na tym samym ekranie user moze wpisac `userCode`.
Po submit wywolujesz ten sam endpoint:

```json
{
  "userCode": "123456"
}
```

### Odpowiedz `resolve`

Przyklad:

```json
{
  "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo",
  "userCode": "123456",
  "status": "pending",
  "deviceName": "Samsung TV Living Room",
  "devicePlatform": "android_tv",
  "deviceType": "tv",
  "appVersion": "1.2.3",
  "expiresAt": 1774003200
}
```

Na ekranie potwierdzenia pokazujesz:
- nazwe urzadzenia,
- platforme,
- typ,
- wersje aplikacji,
- kod,
- informacje o wygaśnięciu.

### Zatwierdzenie

Po kliknieciu `Potwierdz` wywolujesz:

`POST /auth/device/authorizations/approve`

```json
{
  "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo"
}
```

### Odrzucenie

Po kliknieciu `Anuluj` wywolujesz:

`POST /auth/device/authorizations/reject`

```json
{
  "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo"
}
```

## Wspolny flow uzytkownika

### Scenariusz QR

1. TV generuje `device_code` i `user_code`.
2. TV pokazuje QR.
3. User skanuje QR.
4. Mobile otwiera `/auth/device/confirm?device_code=...`.
5. Mobile wywoluje `resolve`.
6. User widzi dane TV.
7. User klika `Potwierdz`.
8. Mobile wywoluje `approve`.
9. TV dostaje tokeny z `POST /auth/device/token`.

### Scenariusz reczny

1. TV pokazuje `user_code`.
2. User otwiera ekran `/auth/device/confirm`.
3. Wpisuje 6 cyfr.
4. Mobile wywoluje `resolve`.
5. User klika `Potwierdz`.
6. Mobile wywoluje `approve`.
7. TV dostaje tokeny przez polling.

## Wylogowanie i revokacja urzadzenia

### Logout biezacego urzadzenia

`POST /auth/logout`

Kontrakt:
- request jest wysylany z aktualnym `Bearer JWT`,
- backend dekoduje JWT,
- backend odczytuje claim `device_code`,
- backend revokuje cale `Device`,
- backend usuwa wszystkie refresh tokeny przypiete do tego `Device`,
- kolejne requesty z tym JWT sa odrzucane przez walidacje `device_code`.

### Zdalne wylogowanie innego urzadzenia

`DELETE /auth/devices/{deviceCode}`

Skutek jest identyczny jak przy logout biezacego urzadzenia:
- refresh tokeny urzadzenia przestaja dzialac,
- istniejacy JWT przestaje byc akceptowany przy kolejnym requestcie.

## Limity i zasady

- pairing wazny jest 2 minuty,
- generowanie pairingu: max `10` requestow na `8` minut per IP,
- reczne wpisanie `userCode` przez `resolve`: max `10` prob na `8` minut per IP,
- approve/reject: max `5` prob na `2` minuty per `device_code`,
- polling TV: max `1` request na `5` sekund per `device_code`.

## Minimalny pseudokod TV

```text
onLoginScreenOpen():
  auth = POST /auth/device/authorizations
  saveTemporary(auth.deviceCode, auth.userCode, auth.expiresAt, auth.interval)
  showUserCode(auth.userCode)
  showQr("<app-link-base>/auth/device/confirm?device_code=" + urlencode(auth.deviceCode))
  startPolling(auth.deviceCode, auth.interval)
```

```text
poll(device_code):
  response = POST /auth/device/token { deviceCode: device_code }

  if response == 200:
    saveSession(response.token, response.refreshToken, response.refreshTokenExpiration, response.deviceCode)
    goToHome()

  if response.error == authorization_pending:
    waitAndPollAgain()

  if response.error == slow_down:
    increaseDelayAndPollAgain()

  if response.error in [access_denied, expired_token, authorization_consumed]:
    stopPolling()
    showErrorAndRestartFlow()
```

## Minimalny pseudokod mobile

```text
onDeviceConfirmScreenOpen(device_code_from_link):
  if not loggedIn:
    redirectToLoginAndReturn()

  if device_code_from_link:
    pairing = POST /auth/device/authorizations/resolve { deviceCode: device_code_from_link }
    showConfirmation(pairing)
  else:
    showManualCodeInput()
```

```text
onManualCodeSubmit(user_code):
  pairing = POST /auth/device/authorizations/resolve { userCode: user_code }
  showConfirmation(pairing)
```

```text
onApprove(device_code):
  POST /auth/device/authorizations/approve { deviceCode: device_code }
  showSuccess()
```

```text
onReject(device_code):
  POST /auth/device/authorizations/reject { deviceCode: device_code }
  showRejected()
```
