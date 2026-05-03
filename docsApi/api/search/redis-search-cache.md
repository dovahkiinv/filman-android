# Redis search cache

To jest dokument API-facing dla cache search.
Opisuje, jak cache wplywa na publiczne endpointy, ale nie wchodzi w szczegoly implementacyjne klasy po klasie.

Pelna dokumentacja implementacyjna mechanizmu znajduje sie w:

- [Cache: Search template cache](../../cache/search-template-cache.md)
- [Cache: Cache core](../../cache/cache-core.md)

## Zakres API

Cache dotyczy wszystkich glownych requestow search:

- `POST /movies/search`
- `POST /series/search`
- `POST /common/search`
- `POST /recommendations/{sourceType}/{sourceId}`

## Jak to wplywa na API

Publiczny kontrakt endpointow sie nie zmienia.

Backend:

- normalizuje request do kanonicznego `SearchQuery`,
- probuje dopasowac request do jednego z aktywnych template'ow,
- dla requestow pasujacych do template'u czyta `search_template.{appVersion}.v1.*`,
- dla pozostalych wariantow `movies/search`, `series/search` i `common/search` czyta `search_request.{appVersion}.v2.*`,
- dla recommendations czyta `recommendation_request.{appVersion}.v1.*`,
- przy miss template zapisuje payload do Redis zgodnie z TTL template'u,
- przy miss generic request cache liczy payload od razu, ale zapisuje go dopiero po `3` identycznych missach w ciagu `10` minut,
- generic request cache ma `TTL = 15` minut,
- nadal dokleja dane per-user po odczycie shared payload.

`{appVersion}` pochodzi z parametru `app.cache_key.application_version` i pozwala globalnie odciac stare klucze cache po zmianach aplikacji.

To oznacza, ze odpowiedzi nadal zawieraja na przyklad:

- dla filmow `playbackProgress`,
- dla seriali `activeEpisode` i `activeEpisode.playbackProgress`,

ale te pola nie sa czescia shared cache i nie trafiaja do wspolnego wpisu Redis.

Wazna roznica operacyjna:

- template cache moze byc warmowany schedulerem,
- generic request cache jest tylko on-demand i admission-controlled,
- pojedynczy nietypowy request nie zostawia juz od razu dlugiego wpisu w Redis,
- po wygasnieciu `15` minut wpis generic odswieza sie dopiero przy kolejnym identycznym requestcie, znow po przejsciu admission.

## Aktywne template'y

- `homepage.trending_movies`
- `homepage.top_movies`
- `homepage.random_movies`
- `homepage.popular_series`
- `homepage.random_series`
- `movies.by_category`
- `series.by_category`
- `common.by_category`

## Co jest warmowane schedulerem

Scheduler warmuje wybrane template'y homepage oraz template'y kategorii:

- `homepage.trending_movies`
- `homepage.top_movies`
- `homepage.random_movies`
- `homepage.popular_series`
- `homepage.random_series`
- `movies.by_category`
- `series.by_category`
- `common.by_category`

Template'y kategorii:

- maja `TTL = 24h`,
- sa warmowane porcjami co `5` minut dla stron `1..10`, `itemsPerPage = 10` i sortow:
  - `rate DESC`
  - `year DESC`
  - `view_count DESC`
  - `view_legacy_count DESC`
  - `rate_count DESC`
  - `imdb_rate DESC`
- caly zestaw kombinacji zamyka sie w ciagu 24h, ale pojedynczy run bierze tylko czesc pracy,
- strony `11+` i sortowania kategorii spoza tego standardowego zestawu nie sa juz standardowym template cache,
- te niestandardowe warianty nadal moga wpasc do generic cache, ale dopiero po `3` identycznych hitach w ciagu `10` minut.

## Gdzie czytac dalej

- [Cache: Search template cache](../../cache/search-template-cache.md) - normalizacja query, klucze Redis, katalog template'ow, warmup, FAQ.
- [Homepage collections](../homepage-collections.md) - gotowe requesty API dla homepage.
- [Common search payload](./common-search-payload.md) - kontrakt filtrow, sortowania i paginacji.
