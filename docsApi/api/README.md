# API HTTP

Sekcja opisuje publiczne endpointy API Platform zdefiniowane w warstwie `UI/Http/Api`.
Znajdziesz tutaj liste zasobow i aktualne kontrakty endpointow auth, content i signed linkow.

## Spis tresci

- [Zakres](#zakres)
- [Mapa dokumentacji API](#mapa-dokumentacji-api)
- [Kiedy zaktualizowac ten obszar](#kiedy-zaktualizowac-ten-obszar)

## Zakres

Ta czesc dokumentacji odpowiada na pytania:

- jakie endpointy sa dostepne i jakie operacje realizuja,
- jakie parametry i payloady sa akceptowane,
- jak zachowuje sie logowanie, device flow i zarzadzanie urzadzeniami,
- jak zaimplementowac logowanie TV przez aplikacje mobilna,
- jak dziala wyszukiwanie i paginacja.

## Mapa dokumentacji API

- [Auth](./endpoints/auth.md) - logowanie, odswiezanie tokena, device flow TV, `me`, logout i lista urzadzen.
- [TV device auth implementation](./tv-device-auth-implementation.md) - implementacja flow logowania TV przez zalogowana aplikacje mobilna.
- [Agent instruction: TV](./tv-device-auth-agent-tv.md) - instrukcja wykonawcza dla agenta implementujacego klienta TV.
- [Agent instruction: App](./tv-device-auth-agent-app.md) - instrukcja wykonawcza dla agenta implementujacego klienta mobilnego.
- [Movies](./endpoints/movies.md) - pobranie filmu po ID i wyszukiwanie filmow.
- [Series](./endpoints/series.md) - pobranie serialu po ID, pobranie odcinka, ustawianie aktywnego odcinka i wyszukiwanie seriali.
- [Common](./endpoints/common.md) - wspolne wyszukiwanie filmow i seriali.
- [Comments](./endpoints/comments.md) - pobranie pojedynczego komentarza po ID.
- [Recommendations](./endpoints/recommendations.md) - kolekcje rekomendacji dla filmu lub serialu.
- [Continue watching](./endpoints/continue-watching.md) - lista filmow i seriali ostatnio ogladanych przez biezacego uzytkownika.
- [Homepage collections](./homepage-collections.md) - 5 gotowych requestow dla kolekcji filmow i seriali.
- [Categories](./endpoints/categories.md) - lista kategorii.
- [Favourites](./endpoints/favourites.md) - dodawanie/usuwanie ulubionych i lista ulubionych (movies/series).
- [Watchlist](./endpoints/watchlist.md) - dodawanie/usuwanie listy "do obejrzenia" i lista wpisow (movies/series).
- [Playback progress](./endpoints/playback-progress.md) - odczyt i aktualizacja postepu odtwarzania dla filmu i odcinka.
- [Signed links](./endpoints/signed-links.md) - generowanie i weryfikacja podpisow linkow do zasobow.
- [Common search payload](./search/common-search-payload.md) - wspolna specyfikacja filtrow, sortowania i paginacji.
- [Redis search cache](./search/redis-search-cache.md) - template'y cache Redis, runtime backfill i scheduler warmup.
- [Cache internals](../cache/README.md) - dokumentacja wspolnego rdzenia cache oraz wariantow search/resource.

## Kiedy zaktualizowac ten obszar

Zaktualizuj dokumentacje w tym katalogu, gdy:

- dodajesz lub usuwasz endpoint,
- zmieniasz kontrakt request/response,
- modyfikujesz zasady auth, device flow albo zarzadzania urzadzeniami,
- modyfikujesz klientowy flow logowania TV/mobile,
- modyfikujesz zasady filtrowania, sortowania albo paginacji.
