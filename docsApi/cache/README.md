# Cache

Ta sekcja zawiera dokumentacje mechanizmow cache niezaleznie od warstwy HTTP.
To jest glowny punkt startowy, jesli chcesz zrozumiec:

- co jest cache'owane dzisiaj,
- jak wyglada przeplyw `request -> cache -> overlay per-user`,
- jak dziala Redis, warmup schedulerem i hot resources,
- gdzie szukac szczegolow implementacyjnych dla search i resource cache.

## Spis tresci

- [Na jakie pytania odpowiada ta sekcja](#na-jakie-pytania-odpowiada-ta-sekcja)
- [Mapa pojec](#mapa-pojec)
- [Aktywne mechanizmy cache](#aktywne-mechanizmy-cache)
- [Kto odswieza cache](#kto-odswieza-cache)
- [Search cache vs resource cache](#search-cache-vs-resource-cache)
- [Ktory dokument czytac w jakim przypadku](#ktory-dokument-czytac-w-jakim-przypadku)
- [Kiedy aktualizowac te sekcje](#kiedy-aktualizowac-te-sekcje)

## Na jakie pytania odpowiada ta sekcja

Ta czesc dokumentacji odpowiada na pytania:

- jak dziala wspolny rdzen cache w projekcie,
- kiedy request wpada do cache, a kiedy jest liczony z bazy,
- co trafia do shared payload w Redis, a co jest doklejane per-user,
- jakie sa aktywne template'y search cache,
- jakie zasoby sa objete resource cache,
- jak dzialaja runtime backfill, scheduler warmupu i hot resources,
- jak bezpiecznie dodac nowy wariant cache i jak go debugowac.

## Mapa pojec

### `shared payload`

To czesc odpowiedzi wspolna dla wszystkich uzytkownikow.
To wlasnie ona jest zapisywana do Redis.

Przyklady:

- lista filmow z `id`, `title`, `posterUrl`, `categoryIds`,
- szczegoly filmu bez `playbackProgress`,
- szczegoly serialu bez `watched`, `playbackProgress` i `activeEpisode`.

### `overlay per-user`

To dane zalezne od konkretnego uzytkownika, doklejane po odczycie shared payload.
Te dane nie powinny trafic do wspolnego cache.

Przyklady:

- `playbackProgress` dla filmu,
- `activeEpisode` dla serialu,
- `watched` i `playbackProgress` dla odcinkow serialu.

### `runtime backfill`

To standardowy tryb pracy cache:

1. request trafia do backendu,
2. backend probuje odczytac shared payload z Redis,
3. jesli wpisu nie ma, liczy go z bazy,
4. zapisuje do Redis,
5. zwraca odpowiedz.

To dziala nawet wtedy, gdy dany wariant cache nie jest warmowany schedulerem.

### `refresh`

`refresh()` oznacza wymuszone nadpisanie wpisu cache swiezym payloadem.
W przeciwienstwie do `resolve()` nie probuje najpierw czytac z Redis.

### `warmup`

Warmup to schedulerowe odswiezanie wpisow cache zanim przyjdzie request runtime.
W projekcie dotyczy dzisiaj:

- search template cache dla wybranych template'ow homepage,
- resource cache dla zasobow oznaczonych jako `hot`.

### `hot resource`

To zasob resource cache, ktory dostal odpowiednio duzo ruchu w zadanym oknie czasowym.
Po przekroczeniu progu jest wpisywany do indeksu hot resources i moze byc okresowo odswiezany przez scheduler.

## Aktywne mechanizmy cache

Ponizsza tabela zbiera wszystkie aktywne warianty cache na podstawie aktualnego kodu i konfiguracji.
Wzorce kluczy uzywaja placeholdera `{appVersion}`, ktory odpowiada parametrowi `app.cache_key.application_version`.

| Typ | ID / resourceType | Endpoint / zasob | Key pattern | TTL | Scheduler | Source of truth |
| --- | --- | --- | --- | --- | --- | --- |
| Search template | `homepage.trending_movies` | `POST /movies/search` | `search_template.{appVersion}.v1.homepage.trending_movies.{parameterHash}.page.{page}.ipp.{itemsPerPage}` | `3600s` | tak, co `20` min, strony `1` | `config/services.yaml`, `RollingWindowMovieSearchCacheTemplate` |
| Search template | `homepage.top_movies` | `POST /movies/search` | `search_template.{appVersion}.v1.homepage.top_movies.base.page.{page}.ipp.{itemsPerPage}` | `3600s` | tak, co `20` min, strony `1` | `config/services.yaml`, `StaticSearchCacheTemplate` |
| Search template | `homepage.random_movies` | `POST /movies/search` | `search_template.{appVersion}.v1.homepage.random_movies.base.page.{page}.ipp.{itemsPerPage}` | `3600s` | tak, co `20` min, strony `1` | `config/services.yaml`, `StaticSearchCacheTemplate` |
| Search template | `homepage.popular_series` | `POST /series/search` | `search_template.{appVersion}.v1.homepage.popular_series.base.page.{page}.ipp.{itemsPerPage}` | `3600s` | tak, co `20` min, strony `1` | `config/services.yaml`, `StaticSearchCacheTemplate` |
| Search template | `homepage.random_series` | `POST /series/search` | `search_template.{appVersion}.v1.homepage.random_series.base.page.{page}.ipp.{itemsPerPage}` | `3600s` | tak, co `20` min, strony `1` | `config/services.yaml`, `StaticSearchCacheTemplate` |
| Search template | `movies.by_category` | `POST /movies/search` | `search_template.{appVersion}.v1.movies.by_category.{parameterHash}.page.{page}.ipp.{itemsPerPage}` | `86400s` | tak, co `5` min dla stron `1..10` i sortow `rate/year/view_count/view_legacy_count/rate_count/imdb_rate DESC` | `config/services.yaml`, `CategorySearchCacheTemplate` |
| Search template | `series.by_category` | `POST /series/search` | `search_template.{appVersion}.v1.series.by_category.{parameterHash}.page.{page}.ipp.{itemsPerPage}` | `86400s` | tak, co `5` min dla stron `1..10` i sortow `rate/year/view_count/view_legacy_count/rate_count/imdb_rate DESC` | `config/services.yaml`, `CategorySearchCacheTemplate` |
| Search template | `common.by_category` | `POST /common/search` | `search_template.{appVersion}.v1.common.by_category.{parameterHash}.page.{page}.ipp.{itemsPerPage}` | `86400s` | tak, co `5` min dla stron `1..10` i sortow `rate/year/view_count/view_legacy_count/rate_count/imdb_rate DESC` | `config/services.yaml`, `CategorySearchCacheTemplate` |
| Resource cache | `categories.list` | `GET /categories` | `resource_cache.{appVersion}.v1.categories.list.base` | `3600s` | nie | `CategoryListCacheDescriptorFactory` |
| Resource cache | `movie.detail` | `GET /movies/{id}` | `resource_cache.{appVersion}.v1.movie.detail.id.{id}.base` | `3600s` | tak, tylko gdy zasob stanie sie `hot`, refresh co `20` min | `MovieDetailCacheDescriptorFactory`, `SymfonyHotResourceTracker` |
| Resource cache | `series.detail` | `GET /series/{id}` | `resource_cache.{appVersion}.v1.series.detail.id.{id}.base` | `3600s` | tak, tylko gdy zasob stanie sie `hot`, refresh co `20` min | `SeriesDetailCacheDescriptorFactory`, `SymfonyHotResourceTracker` |

### Backend Redis

Aktualnie wszystkie pule cache korzystaja z tego samego DSN:

- `app.search_profile_cache_pool`
- `app.search_request_admission_pool`
- `app.resource_cache_pool`
- `app.resource_hot_tracking_pool`

Konfiguracja jest zdefiniowana w `config/packages/cache.yaml` i wskazuje na `%env(resolve:REDIS_SEARCH_DSN)%`.

To oznacza, ze:

- search payloady,
- liczniki admission dla generic search cache,
- resource payloady,
- indeks i liczniki hot resources

sa przechowywane w tym samym backendzie Redis, ale pod innymi kluczami logicznymi.

### Timeout i fail-open

Redis dla cache jest celowo skonfigurowany jako warstwa opcjonalna dla requestu.

Praktycznie oznacza to dwie rzeczy:

- polaczenie korzysta z krotkich timeoutow sterowanych przez `REDIS_SEARCH_TIMEOUT_SECONDS` oraz `REDIS_SEARCH_READ_TIMEOUT_SECONDS`,
- jesli odczyt albo zapis do puli cache rzuci wyjatek, aplikacja traktuje to jak `cache miss` albo no-op i kontynuuje obsluge requestu bez wkladu Redis.

Efekt operacyjny:

- request nie powinien wisiec dlugo na niedostepnym Redis,
- search i resource cache w razie problemu wracaja do sciezki liczacej payload z bazy,
- trackery pomocnicze, takie jak generic admission i hot resources, przestaja zapisywac stan, ale nie powinny przerywac odpowiedzi HTTP.

## Kto odswieza cache

Aktualnie wpis cache moze zostac odswiezony przez cztery zrodla:

- request runtime przy `cache miss`, czyli standardowy runtime backfill,
- `WarmSearchCacheTemplatesTask`, ktory uruchamia due warmup dla homepage search template'ow,
- `WarmHotResourceCacheTask`, ktory odswieza due hot resources dla `movie.detail` i `series.detail`,
- `php bin/console app:cache:refresh`, ktore uruchamia te same due refresh'e recznie albo z crona.

Operacyjnie sa tu dwa warianty:

- jesli korzystasz z Symfony Scheduler, uruchom worker `php bin/console messenger:consume scheduler_default -vvv --no-interaction`,
- jesli wolisz cron, mozesz odpalac `php bin/console app:cache:refresh --no-interaction` co wybrany interwal.

Wazne doprecyzowanie:

- `GET /categories` nie ma schedulera ani hot trackingu, wiec odswieza sie przez TTL + runtime backfill albo explicit refresh z kodu,
- `movies.by_category`, `series.by_category` i `common.by_category` maja `TTL = 24h` i warmup schedulerem rozlozony na male porcje co `5` minut dla stron `1..10`, `itemsPerPage = 10` oraz standardowego zestawu 6 sortow `DESC` (`rate`, `year`, `view_count`, `view_legacy_count`, `rate_count`, `imdb_rate`); pozostale warianty dalej korzystaja z runtime backfill albo z admission-controlled generic request cache.

## Search cache vs resource cache

### Kiedy to jest `SearchCache`

Uzyj search cache, gdy klucz biznesowo wynika z:

- `endpointType`,
- filtrow,
- sortowania,
- paginacji,
- ewentualnych parametrow template'u.

Typowe przyklady:

- homepage collection,
- lista filmow w kategorii,
- lista seriali w kategorii.

### Kiedy to jest `ResourceCache`

Uzyj resource cache, gdy klucz biznesowo wynika z:

- `resourceType`,
- opcjonalnego `resourceId`,
- opcjonalnego malego zestawu `parameters`.

Typowe przyklady:

- lista kategorii,
- szczegoly filmu,
- szczegoly serialu.

### Najkrotsza regula

- jesli cache'ujesz wynik wyszukiwania zalezny od filtrow i paginacji, to zwykle jest `SearchCache`,
- jesli cache'ujesz konkretny zasob typu `detail` albo `list`, to zwykle jest `ResourceCache`.

## Ktory dokument czytac w jakim przypadku

### Chcesz zrozumiec wspolny schemat cache

Przejdz do:

- [Cache core](./cache-core.md)

Tam znajdziesz:

- wspolne kontrakty,
- `read-through cache`,
- sekwencje hit/miss/refresh,
- granice odpowiedzialnosci miedzy warstwami.

### Pracujesz nad search cache

Przejdz do:

- [Search template cache](./search-template-cache.md)

Tam znajdziesz:

- pelny katalog aktywnych template'ow,
- normalizacje requestu,
- klucze Redis,
- warmup schedulerem,
- cookbook i debugging.

### Pracujesz nad cache zasobow

Przejdz do:

- [Resource cache](./resource-cache.md)

Tam znajdziesz:

- aktywne deskryptory zasobow,
- payload shapes,
- hot tracking,
- cykl zycia `hot resource`,
- przyklady integracji dla nowych zasobow.

### Pracujesz nad zachowaniem endpointow HTTP

Przejdz do:

- [API: Redis search cache](../api/search/redis-search-cache.md)
- [API: Homepage collections](../api/homepage-collections.md)

Te dokumenty sa API-facing.
Sekcja `docs/cache/` jest implementacyjna i operacyjna.

## Kiedy aktualizowac te sekcje

Zaktualizuj dokumentacje w tym katalogu, gdy:

- dodajesz nowy mechanizm cache,
- dodajesz nowy template search cache,
- zmieniasz `ttlSeconds`, `runtimePages`, `scheduledPages` albo `refreshIntervalMinutes`,
- zmieniasz zasady budowania klucza cache,
- zmieniasz zakres shared payload albo overlay per-user,
- dodajesz nowy descriptor resource cache,
- zmieniasz hot tracking albo warunki promocji do `hot`,
- zmieniasz scheduler warmupu albo parameter source,
- zmieniasz wspolny kontrakt `CacheDescriptorInterface`, `CacheStoreInterface`, `CacheRuntime` albo `CacheRuntimeResult`.





