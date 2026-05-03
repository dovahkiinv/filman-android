# Endpointy: Signed links

## Strategia domyslna

Domyslny `code` dla podpisow: `hmac_sha256_v1`.

Dostepne strategie:

- `hmac_sha256_v1`
  - Algorytm: `HMAC-SHA256`
  - Sekret: `SIGNED_LINK_SECRET` (zmienna srodowiskowa)
  - Bazowy URL dla finalnego linku: `SIGNED_LINK_BASE_URL` (np. `https://storage.filman.cc/`)
  - `data`: obsluguje tylko opcjonalne pole `quality` z wartosciami `auto` (domyslnie), `1080p`, `720p`; `srv` i `direct` nigdy nie sa przyjmowane z requestu, tylko zawsze pobierane automatycznie z bazy Filman na podstawie `sourceTarget` i `sourceId` (`movie` -> tabela `movie`, `series` -> tabela `episode`)
  - Finalny `url`: `SIGNED_LINK_BASE_URL/?srv=...&direct=...&expiresAt=...&signature=...`
- `meganta_md5_v1`
  - Algorytm: binarne `MD5` kodowane jako `base64url` bez paddingu, liczone z ciagu `{expiresAtUnix}{direct} {secret_phrase}`
  - Konfiguracja YAML: `config/packages/signed_links.yaml`
  - Sekret: `SIGNED_LINK_MEGANTA_SECRET_PHRASE` (zmienna srodowiskowa uzywana przez YAML)
  - `data.quality`: dziala tak samo jak dla `hmac_sha256_v1`
  - Normalizacja `direct`: dla `.urlset` backend najpierw wybiera odpowiedni wariant pliku (`auto`/`1080p` -> bazowy plik, `720p` -> wariant z sufiksem `-2`), a dopiero potem przycina koncowy `/` i wymusza poczatkowy `/`, zeby wynik byl stabilny
  - `srv` i `direct`: nigdy nie sa przyjmowane z requestu, tylko zawsze pobierane z bazy Filman
  - Finalny `url`: host jest dobierany z mapy `host_map[sourceTarget][srv]`, a wynik ma postac `https://.../{signature}/{expiresAtUnix}{direct}`

Budowanie finalnego `url` dziala per strategia (`code`) i nie jest ograniczone wylacznie do doklejania query stringu. Strategia moze zbudowac URL w dowolny sposob na bazie `SIGNED_LINK_BASE_URL` albo calkowicie go pominac, jak robi to `meganta_md5_v1`.

Utrwalona unikalnosc podpisow jest scoped per uzytkownik: baza wymusza unikalnosc pary (`user_id`, `signature`), a nie samego `signature`. To pozwala dwom roznych uzytkownikom otrzymac ten sam podpis w tej samej sekundzie bez konfliktu zapisu, co jest istotne zwlaszcza dla `meganta_md5_v1`, gdzie sam algorytm nie uwzglednia `userId`.

## `POST /signed-links`

Generuje podpis i zapisuje rekord podpisanego linku. `userId` zawsze jest pobierany z aktualnie uwierzytelnionego uzytkownika.

- Wymagane uwierzytelnienie: aktualny runtime akceptuje `Bearer JWT` (`IS_AUTHENTICATED_FULLY`).
- Infrastruktura `ApiToken` istnieje w kodzie, ale nie jest obecnie podpieta do firewalla `api`, wiec nie sluzy do autoryzacji tego endpointu.
- Cache HTTP odpowiedzi jest jawnie wylaczony. Endpoint zwraca `Cache-Control: private, no-store, no-cache, must-revalidate`, `Pragma: no-cache` oraz `Expires: 0`.
- Request body (`SignedLinkCreateInput`):
  - `sourceTarget`: `movie` lub `series`
  - `sourceId`: ID filmu, a dla `sourceTarget=series` ID odcinka
  - `code`: kod strategii (`hmac_sha256_v1` albo `meganta_md5_v1`)
  - `data`: obsluguje tylko opcjonalne pole `quality`
    - `auto` - wartosc domyslna; dla `.urlset` wybiera wariant bazowy, a bez `.urlset` pozostaje jedyna dozwolona opcja
    - `1080p` - wybiera wariant bazowy dla `.urlset`
    - `720p` - wybiera wariant z sufiksem `-2` dla `.urlset`
- Odpowiedz (`SignedLinkView`):
  - `id`, `sourceTarget`, `sourceId`, `code`, `data`, `signature`, `url`, `userId`, `createdAt`, `expiresAt`
  - `url` to gotowy czasowy odnosnik zbudowany przez `SignedLinkUrlBuilder` z uzyciem strategii przypietej do `code`
  - dla `hmac_sha256_v1` query zawiera: `srv`, `direct`, `expiresAt`, `signature`
  - `expiresAt` jest ustawiane automatycznie na `+3h` od momentu wygenerowania linku
  - jesli ten sam uwierzytelniony uzytkownik wygeneruje drugi raz identyczny podpis, endpoint zwroci juz istniejacy rekord zamiast zglaszac blad unikalnosci
- Event aplikacyjny:
  - po zapisaniu rekordu i wykonaniu `flush()` dispatchowany jest `App\Application\SignedLink\Event\SignedLinkGeneratedEvent`
  - event udostepnia `signedLink()` (utrwalona encja `SignedLink`) oraz `url()` (finalny wygenerowany URL)
  - listener `App\Infrastructure\SignedLink\EventListener\SignedLinkGeneratedViewListener` publikuje asynchroniczna wiadomosc `App\Application\SignedLink\Message\RecordSignedLinkViewMessage` do transportu Messengera `async`
  - handler `App\Application\SignedLink\MessageHandler\RecordSignedLinkViewMessageHandler` tworzy rekord w `view_movie` dla `movie` albo w `view_series` dla `series`; przy `series` `sourceId` jest traktowane jako `episode_id`, `series_id` jest rozwiazywane z tabeli `episode`, a `page_id` zapisuje `episode_id`

## `POST /signed-links/verify`

Weryfikuje, czy podpis istnieje dla aktualnie uwierzytelnionego uzytkownika i jest nadal wazny.

- Wymagane uwierzytelnienie: aktualny runtime akceptuje `Bearer JWT` (`IS_AUTHENTICATED_FULLY`).
- Cache HTTP odpowiedzi jest jawnie wylaczony tak samo jak dla `POST /signed-links`.
- Request body (`SignedLinkVerifyInput`):
  - `signature`
- Odpowiedzi:
  - `200 OK`:
    - `{"valid": true}`
  - `404 Not Found`:
    - `{"valid": false, "reason": "signature_not_found"}`
    - ten sam status jest zwracany takze wtedy, gdy podpis istnieje, ale nalezy do innego uzytkownika
  - `410 Gone`:
    - `{"valid": false, "reason": "signature_expired"}`
  - `422 Unprocessable Entity`:
    - `{"valid": false, "reason": "strategy_not_found"}`
    - `{"valid": false, "reason": "signature_mismatch"}`

## Utrzymanie rekordow signed linkow

Scheduler backendu uruchamia co godzine cleanup tabeli `signed_link` i usuwa rekordy, ktorych `expires_at` minelo co najmniej `24` godziny temu.

- weryfikacja linku dalej zwraca `410 Gone` od razu po wygasnieciu; cleanup dotyczy tylko fizycznego usuniecia starszych rekordow z bazy
- wymaga uruchomionego worker'a `php bin/console messenger:consume scheduler_default -vvv --no-interaction`
- ten sam cleanup mozna wywolac recznie komenda `php bin/console app:signed-links:cleanup`
