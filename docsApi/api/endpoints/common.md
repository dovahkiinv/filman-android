# Endpointy: Common

## `POST /common/search`

Zwraca jedna paginowana liste, w ktorej wspolnie znajduja sie filmy i seriale.

- Auth: wymagane uwierzytelnienie (`IS_AUTHENTICATED_FULLY` zgodnie z `access_control`).
- Request body: zgodny z `docs/api/search/common-search-payload.md`.
- Odpowiedz: `CommonSearchView` (items, page, itemsPerPage).
- Cache: requesty pasujace do template'u `common.by_category` korzystaja z Redis template cache z `TTL = 24h`; pozostale warianty `POST /common/search` nadal sa cache'owane on-demand na `24h`, ale bez schedulera warmupu.
- Uwaga: `itemsPerPage` mozna nadal przekazac w body dla kompatybilnosci, ale backend zawsze wymusza wartosc `10`.

## Zasady filtrowania i sortowania

- Wspierany jest ten sam format payloadu co dla `POST /movies/search` i `POST /series/search`.
- Filtrowanie, sortowanie i paginacja sa liczone wspolnie w SQL dla obu typow rekordow.
- Filtry wspolne, takie jak `title`, `category`, `created_at`, `year`, `quality`, `version`, `imdb.rate`, `imdb.votes`, `view_date`, `view_count`, `view_legacy_count`, `visible` i `direct`, dzialaja jednoczesnie dla filmow i seriali.
- Backend nie dokleja filtra `visible` automatycznie; jezeli wynik ma byc ograniczony do widocznych rekordow, trzeba przekazac filtr `visible = 1`.
- Filtr `slider` ogranicza wynik do filmow.
- Filtr `favourite` ogranicza wynik do seriali.
- Sortowania `id`, `title`, `rate`, `rate_count`, `imdb_rate`, `year`, `created_at`, `view_count`, `view_legacy_count` i `random` dzialaja na polaczonej liscie rekordow.

## Dodatkowe uwagi o filtrach `quality` i `version`

- `quality` wspiera `equals`, `not_equals`, `in`, `not_in`
- `version` wspiera `equals`, `not_equals`, `in`, `not_in`
- dla filmow filtry dzialaja bezposrednio po `movie.quality` i `movie.version`
- dla seriali filtry dzialaja relacyjnie po widocznych odcinkach (`episode.quality`, `episode.version`, `episode.visible = 1`)
- rekomendowane wartosci to stringi zgodne z API:
  - `quality`: `360p`, `480p`, `720p`, `HD`
  - `version`: `PL`, `Dubbing`, `Lektor`, `Napisy`, `ENG`, `Dubbing_Kino`, `Lektor_IVO`, `Napisy_Tansl`, `Lektor_AI`
- dla kompatybilnosci backend akceptuje tez legacy wartosci liczbowe z bazy

## Dodatkowe uwagi o filtrach `imdb.rate` i `imdb.votes`

- `imdb.rate` wspiera `equals`, `not_equals`, `gte`, `lte`, `between`
- `imdb.votes` wspiera `equals`, `not_equals`, `gte`, `lte`, `between`

## Dane zwracane w `CommonSearchItemView`

Kazdy element w `items` zawiera:

- `type` (`movie` albo `series`)
- `id`
- `title`
- `description`
- `available`
  - dla filmu: `true`, gdy `movie.direct IS NOT NULL`
  - dla serialu: `true`, gdy istnieje przynajmniej jeden widoczny odcinek z `episode.direct IS NOT NULL`
- `quality`
  - `360p`, `480p`, `720p`, `HD` albo `null`
  - dla filmu mapowane z `movie.quality`
  - dla serialu mapowane z aktywnego odcinka (`episode.quality`)
  - dla serialu `null`, gdy aktywny odcinek nie istnieje
- `version`
  - `PL`, `Dubbing`, `Lektor`, `Napisy`, `ENG`, `Dubbing_Kino`, `Lektor_IVO`, `Napisy_Tansl`, `Lektor_AI` albo `null`
  - dla filmu mapowane z `movie.version`
  - dla serialu mapowane z aktywnego odcinka (`episode.version`)
  - dla serialu `null`, gdy aktywny odcinek nie istnieje
- `imdb`
  - `rate` (`float` albo `null`)
  - `votes` (`int` albo `null`)
  - dla filmu mapowane z `movie.imdb_rate` / `movie.imdb_votes`
  - dla serialu mapowane z `series.imdb_rate` / `series.imdb_votes`
- `year`
- `rate`
- `viewCount`
- `posterUrl`
- `bannerUrl`
- `createdAt`
- `categoryIds`
- `commentIds`
  - lista ID komentarzy dla filmu
  - `null` dla serialu
- `playbackProgress`
  - obiekt `PlaybackProgressView` albo `null` dla filmu
  - `null` dla serialu
- `activeEpisode`
  - obiekt `SeriesActiveEpisodeView` albo `null` dla serialu
  - gdy istnieje, zawiera takze `quality` i `version` aktywnego odcinka
  - `null` dla filmu

## Uwaga o serialach w search

Wyniki `POST /common/search` nie zwracaja listy `seasons` dla seriali. Szczegoly odcinkow sa dostepne w `GET /series/{id}` i `GET /series/{seriesId}/episode/{episodeId}`.


