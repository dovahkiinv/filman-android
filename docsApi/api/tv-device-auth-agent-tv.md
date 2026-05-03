# Instrukcja dla agenta: TV

Ten dokument jest gotowa instrukcja wykonawcza dla agenta, ktory ma zaimplementowac logowanie aplikacji TV przez QR albo 6-cyfrowy kod, korzystajac z istniejacego backendowego device flow.

## Cel

Agent ma wdrozyc po stronie aplikacji TV ekran i logike logowania urzadzenia bez wpisywania loginu i hasla na telewizorze.

Uzytkownik ma:
- zobaczyc 6-cyfrowy kod,
- zobaczyc kod QR,
- moc zeskanowac QR w aplikacji mobilnej albo recznie wpisac kod w aplikacji mobilnej,
- po zatwierdzeniu na telefonie zostac zalogowanym na TV.

## Kontekst backendowy

Backend jest juz gotowy. Nie wymyslaj nowego flow ani nowych endpointow. Korzystaj dokladnie z tych endpointow:

1. `POST /auth/device/authorizations`
2. `POST /auth/device/token`
3. `POST /auth/token/refresh`
4. `POST /auth/logout`

Szczegoly kontraktu sa opisane w:
- `docs/api/endpoints/auth.md`
- `docs/api/tv-device-auth-implementation.md`

## Zakres implementacji

Agent ma zaimplementowac:

1. Ekran logowania TV oparty o device flow.
2. Wywolanie `POST /auth/device/authorizations` przy wejsciu na ekran logowania.
3. Wyswietlanie `user_code`, czasu do wygasniecia i QR.
4. Generowanie QR po stronie klienta na podstawie:
   - `<app-link-base>/auth/device/confirm?device_code={urlencoded(device_code)}`
5. Polling `POST /auth/device/token` zgodnie z `interval`.
6. Zapis sesji po sukcesie:
   - `token`
   - `refresh_token`
   - `refresh_token_expiration`
   - `device_code`
7. Odswiezanie sesji przez `POST /auth/token/refresh`.
8. Wylogowanie biezacego urzadzenia przez `POST /auth/logout`.

## Wymagania implementacyjne

- Nie wysylaj loginu i hasla z aplikacji TV w tym flow.
- Nie generuj QR po stronie backendu.
- Do QR trafia tylko `device_code`.
- `user_code` sluzy tylko do pokazania na ekranie i recznego wpisania w aplikacji mobilnej.
- Polling nie moze byc czestszy niz `interval` z odpowiedzi backendu.
- Po `429 slow_down` zwieksz opoznienie kolejnych prob.
- Po `410 expired_token` zakoncz biezacy flow i wygeneruj nowy pairing.
- Po `403 access_denied` pokaz stan odrzucenia i pozwol wystartowac flow od nowa.
- Po `409 authorization_consumed` zatrzymaj polling i nie probuj wymieniac tego samego `device_code` ponownie.
- Po sukcesie przejdz do normalnie zalogowanego stanu aplikacji.

## Oczekiwany UX

Na ekranie logowania TV powinny byc jednoczesnie:
- duzy 6-cyfrowy kod,
- QR do zeskanowania,
- prosty opis: zeskanuj kod w aplikacji lub wpisz 6 cyfr recznie,
- licznik do wygasniecia kodu,
- stan oczekiwania na potwierdzenie.

Ekran powinien obslugiwac przynajmniej te stany:
- ladowanie pierwszego pairingu,
- gotowy kod i QR,
- oczekiwanie na potwierdzenie,
- autoryzacja odrzucona,
- kod wygasl,
- blad sieci,
- sukces i przejscie dalej.

## Kontrakt request/response

### 1. Start pairingu

Request:

```json
{
  "deviceName": "Samsung TV Living Room",
  "devicePlatform": "android_tv",
  "deviceType": "tv",
  "appVersion": "1.2.3"
}
```

Response:

```json
{
  "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo",
  "userCode": "123456",
  "expiresAt": 1774003200,
  "interval": 5
}
```

### 2. Polling po token

Request:

```json
{
  "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo"
}
```

Mozliwe odpowiedzi:
- `200` z `token`, `refreshToken`, `refreshTokenExpiration`, `deviceCode`
- `400` z `error=authorization_pending`
- `403` z `error=access_denied`
- `409` z `error=authorization_consumed`
- `410` z `error=expired_token`
- `429` z `error=slow_down`

## Algorytm, ktory agent ma wdrozyc

```text
1. User otwiera ekran logowania TV.
2. TV wywoluje POST /auth/device/authorizations.
3. TV zapisuje device_code, user_code, expires_at, interval.
4. TV renderuje user_code i QR.
5. TV rozpoczyna polling POST /auth/device/token co interval sekund.
6. Gdy backend zwroci authorization_pending, TV czeka i pyta ponownie.
7. Gdy backend zwroci success, TV zapisuje tokeny i przechodzi do ekranu glownego.
8. Gdy backend zwroci access_denied albo expired_token, TV pokazuje odpowiedni stan i umozliwia restart flow.
```

## Ograniczenia i edge case'y

- Jesli ekran zostanie opuszczony, agent ma zatrzymac polling i zwolnic timery.
- Jesli user wroci na ekran logowania, agent ma utworzyc nowy pairing zamiast probowac wznawiac stary po wygasnieciu.
- Jesli aplikacja zostanie ubita w trakcie oczekiwania, po ponownym otwarciu nalezy bezpiecznie odtworzyc albo od nowa utworzyc pairing, zalezne od architektury klienta.
- QR ma byc aktualizowany razem z nowym `device_code`.
- Wszystkie komunikaty dla usera maja byc czytelne i nie powinny pokazywac surowych kodow bledow backendu.

## Definition of done

Agent konczy zadanie dopiero gdy:

1. TV potrafi wygenerowac pairing i pokazac jednoczesnie QR oraz kod 6-cyfrowy.
2. TV potrafi zalogowac usera po zatwierdzeniu na telefonie.
3. TV poprawnie obsluguje wygasniecie, odrzucenie i rate limit pollingu.
4. Sesja jest zapisywana i odnawiana przez refresh token.
5. Wylogowanie revokuje biezace urzadzenie zgodnie z backendem.
6. Kod jest spojny z architektura projektu i nie duplikuje warstw sieciowych ani storage.
7. Agent aktualizuje dokumentacje klienta, jesli projekt ja prowadzi.

## Czego nie robic

- Nie zmieniaj backendowego kontraktu bez wyraznego polecenia.
- Nie dodawaj nowego endpointu typu `verify qr`.
- Nie wysylaj `user_code` z TV do backendu w pollingu.
- Nie obchodz throttlingu agresywniejszym pollingiem.
- Nie zapisuj sesji czesciowo; zapis tokenow ma byc atomowy na tyle, na ile pozwala architektura klienta.
