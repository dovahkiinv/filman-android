# Dokumentacja Filman API

Ten katalog zawiera dokumentacje techniczna API oraz mechanizmow bezpieczenstwa.
Dokumenty sa podzielone tematycznie, aby latwo przejsc od ogolnego opisu do szczegolow implementacyjnych.

## Spis tresci

- [Jak korzystac z dokumentacji](#jak-korzystac-z-dokumentacji)
- [Menu dokumentacji](#menu-dokumentacji)
- [Szybki start dla dewelopera](#szybki-start-dla-dewelopera)

## Jak korzystac z dokumentacji

1. Zacznij od sekcji **API**, jesli pracujesz nad kontraktem HTTP, payloadami i wyszukiwaniem.
2. Przejdz do sekcji **Cache**, jesli pracujesz nad Redis, template'ami cache, resource cache, warmupem, hot resources albo debuggingiem cache hit/miss.
3. Przejdz do sekcji **Security**, jesli wdrazasz uwierzytelnianie, role lub autoryzacje uprawnien.
4. W kazdej podsekcji korzystaj z lokalnych README, ktore prowadza do bardziej szczegolowych dokumentow.

## Menu dokumentacji

- [API (`docs/api/`)](./api/README.md) - dokumentacja warstwy HTTP: endpointy, formaty payloadow, filtrowanie, sortowanie oraz paginacja.
  - [Auth](./api/endpoints/auth.md) - logowanie, odswiezanie tokena, device flow TV, `me`, logout i lista urzadzen.
  - [TV device auth implementation](./api/tv-device-auth-implementation.md) - implementacja logowania aplikacji TV przez zalogowana aplikacje mobilna.
  - [Agent instruction: TV](./api/tv-device-auth-agent-tv.md) - instrukcja wykonawcza dla agenta implementujacego klienta TV.
  - [Agent instruction: App](./api/tv-device-auth-agent-app.md) - instrukcja wykonawcza dla agenta implementujacego klienta mobilnego.
  - [Categories](./api/endpoints/categories.md) - endpoint kategorii.
  - [Movies](./api/endpoints/movies.md) - pobranie filmu, komentarze filmu i wyszukiwanie filmow.
  - [Series](./api/endpoints/series.md) - pobranie serialu, odcinka, komentarzy, aktywnego odcinka i wyszukiwanie seriali.
  - [Common](./api/endpoints/common.md) - wspolne wyszukiwanie filmow i seriali.
  - [Comments](./api/endpoints/comments.md) - pobranie pojedynczego komentarza po ID.
  - [Recommendations](./api/endpoints/recommendations.md) - kolekcje rekomendacji dla filmu lub serialu.
  - [Favourites](./api/endpoints/favourites.md) - dodawanie/usuwanie ulubionych i lista wpisow.
  - [Watchlist](./api/endpoints/watchlist.md) - dodawanie/usuwanie listy "do obejrzenia" i lista wpisow.
  - [Playback progress](./api/endpoints/playback-progress.md) - odczyt i aktualizacja postepu odtwarzania dla filmu i odcinka.
  - [Homepage collections](./api/homepage-collections.md) - gotowe payloady dla kolekcji filmow i seriali.
  - [Signed links](./api/endpoints/signed-links.md) - generowanie i weryfikacja podpisow linkow.
  - [Common search payload](./api/search/common-search-payload.md) - wspolna specyfikacja filtrow, sortowania i paginacji.
  - [Redis search cache](./api/search/redis-search-cache.md) - API-facing opis tego, kiedy search korzysta z cache Redis i jakie template'y sa aktywne.

- [Cache (`docs/cache/`)](./cache/README.md) - dokumentacja mechanizmow cache, template'ow, kluczy Redis, payloadow, refreshu, warmupu, hot resources i troubleshootingu.
  - [Cache core](./cache/cache-core.md) - wspolny kontrakt `CacheDescriptorInterface`, `CacheStoreInterface`, `CacheRuntime` i `CacheRuntimeResult`.
  - [Resource cache](./cache/resource-cache.md) - cache dla categories, movie detail, series detail oraz hot resources z payload shapes i cyklem zycia wpisow.
  - [Search template cache](./cache/search-template-cache.md) - pelny katalog template'ow search, normalizacja query, klucze Redis, warmup schedulerem, FAQ i cookbook.

- [Security (`docs/security/`)](./security/README.md) - dokumentacja bezpieczenstwa: uwierzytelnianie, autoryzacja i model uprawnien.
  - [Authentication](./security/authentication.md) - mechanizmy uwierzytelniania i praca z tokenami oraz sesjami.
  - [Permissions](./security/permissions/README.md) - szczegolowy opis systemu uprawnien.

- [Deployment (`docs/deployment/`)](./deployment/README.md) - warianty produkcyjne Compose, zewnetrzny Nginx, produkcyjny obraz PHP oraz wskazowki dla wdrozen i testow wydajnosciowych.

## Szybki start dla dewelopera

- Dodajesz nowy endpoint? Zacznij od `docs/api/README.md`, a nastepnie uzupelnij plik w `docs/api/endpoints/`.
- Dodajesz nowy mechanizm cache albo nowy template cache? Zacznij od `docs/cache/README.md`, potem przeczytaj `docs/cache/cache-core.md`, a na koncu odpowiedni dokument `search` albo `resource`.
- Modyfikujesz klucze Redis, TTL, warmup, shared payload albo overlay per-user? Zaktualizuj dokumenty w `docs/cache/` i API-facing odsylacze w `docs/api/`.
- Dodajesz lub zmieniasz flow logowania TV/mobile? Zaktualizuj `docs/api/tv-device-auth-implementation.md` oraz `docs/api/endpoints/auth.md`.
- Modyfikujesz uwierzytelnianie lub logout urzadzen? Zaktualizuj `docs/security/authentication.md`.
- Zmieniasz infrastrukture Dockera, wdrozenie albo reverse proxy? Zaktualizuj `docs/deployment/README.md`.
