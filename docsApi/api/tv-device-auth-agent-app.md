# Instrukcja dla agenta: App

Ten dokument jest gotowa instrukcja wykonawcza dla agenta, ktory ma zaimplementowac w aplikacji mobilnej obsluge zatwierdzania logowania TV przez QR albo 6-cyfrowy kod.

## Cel

Agent ma wdrozyc po stronie aplikacji mobilnej jeden ekran potwierdzenia urzadzenia TV, ktory obsluguje dwa wejscia:
- zeskanowanie QR z `device_code`,
- reczne wpisanie 6-cyfrowego `user_code`.

Po zatwierdzeniu aplikacja mobilna ma powiazac TV z aktualnie zalogowanym uzytkownikiem.

## Kontekst backendowy

Backend jest juz gotowy. Nie zmieniaj flow i nie tworz alternatywnego mechanizmu.

Korzystaj dokladnie z tych endpointow:

1. `POST /auth/device/authorizations/resolve`
2. `POST /auth/device/authorizations/approve`
3. `POST /auth/device/authorizations/reject`

Wszystkie powyzsze endpointy wymagaja zalogowanego uzytkownika i `Bearer JWT`.

Szczegoly kontraktu sa opisane w:
- `docs/api/endpoints/auth.md`
- `docs/api/tv-device-auth-implementation.md`

## Zakres implementacji

Agent ma zaimplementowac:

1. Jeden ekran klientowy pod route:
   - `/auth/device/confirm`
2. Obsluge deeplinku:
   - `/auth/device/confirm?device_code={urlencoded(device_code)}`
3. Fallback w postaci recznego wpisania `user_code` na tym samym ekranie.
4. Wymuszenie logowania przed `resolve`, `approve` i `reject`.
5. Powrot na route potwierdzenia po ewentualnym loginie.
6. Widok danych urzadzenia po `resolve`.
7. Akcje:
   - `Potwierdz` -> `approve`
   - `Anuluj` -> `reject`

## Wymagania implementacyjne

- Ma istniec jeden wspolny ekran dla QR i kodu recznego.
- Jesli user wszedl z QR i nie jest zalogowany, aplikacja ma przekierowac go na login, a po sukcesie wrocic do `/auth/device/confirm` z tym samym `device_code`.
- Jesli user wpisuje kod recznie, waliduj lokalnie format 6 cyfr przed requestem.
- Do backendu dla `resolve` wysylaj albo pole `deviceCode`, albo `userCode`, nigdy oba naraz.
- Po `resolve` pokaz userowi dane urzadzenia, ktore zatwierdza.
- Po `approve` pokaz sukces i zamknij flow w sposob zgodny z architektura aplikacji.
- Po `reject` pokaz potwierdzenie odrzucenia i zakoncz flow.

## Oczekiwany UX

Ekran `/auth/device/confirm` powinien obslugiwac dwa tryby:

### Tryb 1: wejscie z QR

- route zawiera `device_code`,
- ekran moze od razu przejsc do ladowania `resolve`,
- po sukcesie pokazuje dane TV i przyciski `Potwierdz` / `Anuluj`.

### Tryb 2: wpisanie kodu recznie

- route otwarty bez query,
- ekran pokazuje pole na 6 cyfr,
- po submit robi `resolve`,
- po sukcesie pokazuje ten sam widok potwierdzenia co przy QR.

Widok potwierdzenia powinien pokazywac co najmniej:
- `device_name`,
- `device_platform`,
- `device_type`,
- `app_version`,
- `user_code`,
- informacje o wygasnieciu.

## Kontrakt request/response

### 1. Resolve po QR

Request:

```json
{
  "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo"
}
```

### 2. Resolve po kodzie 6-cyfrowym

Request:

```json
{
  "userCode": "123456"
}
```

Response `resolve`:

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

### 3. Approve

Request:

```json
{
  "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo"
}
```

### 4. Reject

Request:

```json
{
  "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo"
}
```

## Algorytm, ktory agent ma wdrozyc

```text
1. User otwiera /auth/device/confirm.
2. Jesli w query jest device_code:
   - sprawdz czy user jest zalogowany,
   - jesli nie, przekieruj na login i wroc na ten sam route,
   - po loginie wywolaj resolve z `deviceCode`.
3. Jesli query nie ma:
   - pokaz formularz 6-cyfrowego kodu,
   - po submit wywolaj resolve z `userCode`.
4. Po resolve pokaz dane TV i przyciski Potwierdz / Anuluj.
5. Po Potwierdz wywolaj approve.
6. Po Anuluj wywolaj reject.
7. Pokaz finalny stan flow i zakoncz ekran.
```

## Ograniczenia i edge case'y

- Obsluz wygasly pairing: jesli backend zwroci blad wygasniecia albo `status=expired`, pokaz komunikat i pozwol userowi zamknac flow.
- Obsluz nieprawidlowy lub nieistniejacy kod: pokaz czytelny komunikat, bez surowego payloadu backendu.
- Obsluz `429 Too Many Requests` przy zbyt czestych probach wpisywania `userCode` i pokaz komunikat o chwilowej blokadzie kolejnych prob.
- Obsluz przypadek, w ktorym pairing zostal juz zuzyty albo odrzucony.
- Nie pozwalaj na wielokrotne klikniecia `Potwierdz` / `Anuluj` podczas pending requestu.
- Jesli deeplink otworzy ekran wielokrotnie, zadbaj o idempotentne odswiezenie stanu widoku.

## Definition of done

Agent konczy zadanie dopiero gdy:

1. Dziala wejscie z QR przez `device_code`.
2. Dziala fallback przez reczne wpisanie `user_code`.
3. Flow wymaga zalogowanego usera i poprawnie wraca po loginie.
4. Po `resolve` user widzi dane urzadzenia przed decyzja.
5. `approve` i `reject` dzialaja i maja poprawne stany ladowania/sukcesu/bledu.
6. Implementacja jest spojna z routingiem, deeplinkami, nawigacja i warstwa API projektu.
7. Agent aktualizuje dokumentacje klienta, jesli projekt ja prowadzi.

## Czego nie robic

- Nie tworz osobnych flow dla QR i kodu recznego, jesli jeden ekran moze obsluzyc oba przypadki.
- Nie probuj autoryzowac TV bez zalogowanego usera w aplikacji mobilnej.
- Nie przesylaj jednoczesnie `deviceCode` i `userCode` do `resolve`.
- Nie pokazuj userowi samego `device_code` jako glownego identyfikatora do wpisywania.
- Nie zmieniaj backendowego kontraktu bez wyraznego polecenia.
