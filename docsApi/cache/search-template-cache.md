# Search template cache

Dokument opisuje caly mechanizm Redis cache dla searchy: template cache oraz generic request cache dla wariantow nieobjetych template'em.
To jest glowna dokumentacja implementacyjna dla osob rozwijajacych cache, a nie tylko dokument zachowania endpointow.

## Spis tresci

- [Cel i zakres](#cel-i-zakres)
- [Architektura](#architektura)
- [Flow end-to-end](#flow-end-to-end)
- [SearchQueryNormalizer](#searchquerynormalizer)
- [Shared payload i overlay per-user](#shared-payload-i-overlay-per-user)
- [Klucz cache](#klucz-cache)
- [Katalog aktywnych templateow](#katalog-aktywnych-templateow)
- [Warmup i refresh](#warmup-i-refresh)
- [Paginacja i TTL](#paginacja-i-ttl)
- [Cookbook](#cookbook)
- [FAQ i debugging](#faq-i-debugging)
- [Checklist przy dodawaniu nowego cache](#checklist-przy-dodawaniu-nowego-cache)
- [Testy](#testy)

## Cel i zakres

Mechanizm ma przyspieszac kosztowne requesty search przez:

- dopasowanie requestu do jawnie zdefiniowanego template'u,
- fallback do generic cache requestowego dla pozostalych wariantow search,
- zapis shared payload do Redis,
- odczyt z Redis przy kolejnych requestach,
- oddzielenie danych wspolnych od danych per-user,
- wspieranie runtime backfill i scheduler warmupu.

Glowne zalozenia:

- template'y maja priorytet i definiuja warmup oraz specjalne zasady dopasowania,
- `movies/search`, `series/search` i `common/search` sa dodatkowo cache'owane on-demand nawet wtedy, gdy request nie pasuje do template'u, ale generic cache ma admission i krotki TTL,
- template moze byc standardowy albo niestandardowy,
- warmup schedulerem musi byc kontrolowany i nie moze generowac dowolnych wariantow z runtime.

### Aktywny zakres v1

Aktywna integracja runtime:

- `POST /movies/search`
- `POST /series/search`
- `POST /common/search`

Aktywne template'y:

- `homepage.trending_movies`
- `homepage.top_movies`
- `homepage.random_movies`
- `homepage.popular_series`
- `homepage.random_series`
- `movies.by_category`
- `series.by_category`
- `common.by_category`

## Architektura

Search cache korzysta ze wspolnego rdzenia opisanego w [Cache core](./cache-core.md).
Warstwa `SearchCache` odpowiada za to, czego wspolny runtime nie powinien znac:

- dopasowanie requestu do template'u,
- kanoniczna reprezentacje query,
- polityke refreshu,
- paginacje i parametryzacje query,
- warmup schedulerem.

Najwazniejsze katalogi:

- `src/Application/SearchCache/Model/`
- `src/Application/SearchCache/Query/`
- `src/Application/SearchCache/Runtime/`
- `src/Application/SearchCache/Template/`
- `src/Application/SearchCache/Payload/`
- `src/Application/SearchCache/Task/`

Najwazniejsze klasy:

- `SearchQueryNormalizer`
- `SearchCacheTemplateMatcher`
- `SearchTemplateCacheRuntime`
- `SearchCacheKeyFactory`
- `StaticSearchCacheTemplate`
- `CategorySearchCacheTemplate`
- `RollingWindowMovieSearchCacheTemplate`
- `TemplateRefreshJobBuilder`
- `SearchTemplateWarmupRunner`

## Flow end-to-end

Realny przeplyw dla requestu search wyglada tak:

1. request HTTP trafia do `MovieSearchProcessor`, `SeriesSearchProcessor` albo `CommonSearchProcessor`,
2. input DTO buduje `*SearchCriteria`,
3. `SearchQueryNormalizer` tworzy kanoniczny `SearchQuery`,
4. `SearchTemplateCacheRuntime` pyta `SearchCacheTemplateMatcher`, czy query pasuje do template'u,
5. jesli `match()` zwraca `TemplateMatchResult`, runtime probuje odczytac shared payload z Redis pod kluczem `search_template.{appVersion}.v1.*`,
6. jesli template nie pasuje, ale endpoint jest cache'owalnym search requestem, runtime probuje odczytac payload z `search_request.{appVersion}.v2.*`,
7. przy miss shared payload jest liczony przez odpowiedni `SearchSharedPayloadProviderInterface`,
8. payload template jest zapisywany od razu, a payload generic trafia do Redis dopiero po `3` identycznych missach w ciagu `10` minut,
9. processor dokleja overlay per-user,
10. odpowiedz wraca do klienta.

Jesli request nie pasuje do zadnego template'u:

- search nadal dziala normalnie,
- dla `movies`, `series` i `common` nadal moze korzystac z generic request cache,
- scheduler nie bierze wtedy udzialu,
- pojedynczy miss nie zapisuje juz od razu wpisu do Redis,
- po promocji generic wpis zyje `15` minut i po wygasnieciu znow odswieza sie dopiero przy kolejnym identycznym requestcie.

### Minimalny kodowy przeplyw

```php
$criteria = $data->toCriteria();
$query = $this->searchQueryNormalizer->fromMovieCriteria($criteria);

$payload = $this->searchTemplateCacheRuntime
    ->resolve($query, fn (): array => $this->movieSearchSharedPayloadProvider->buildSharedPayload($query))
    ->payload;
```

## `SearchQueryNormalizer`

Template nie powinien pracowac na surowym body HTTP.
Dlatego przed matcherem zawsze powstaje kanoniczny `SearchQuery`.

Normalizer robi trzy wazne rzeczy:

1. zamienia `*SearchCriteria` na `SearchQuery`,
2. normalizuje `filters`,
3. normalizuje `sorts`.

### Co dokladnie jest normalizowane

#### Filtry

Kazdy filtr jest mapowany do ksztaltu:

```php
[
    'type' => 'visible',
    'condition' => 'equals',
    'payload' => 1,
]
```

Potem filtry sa sortowane po:

- `type`,
- `condition`,
- zserializowanej wartosci `payload`.

To oznacza, ze dwa requesty z takimi samymi filtrami w innej kolejnosci dadza ten sam `SearchQuery`.

#### Payload filtrow

`normalizePayload()` zachowuje:

- `bool`,
- `null`,
- `int`,
- `float`,
- `string`.

Dla tablic:

- przy warunkach `in` i `not_in` lista jest sortowana,
- dla tablic asocjacyjnych klucze sa sortowane.

To eliminuje przypadkowe roznice tylko w kolejnosci danych.

#### Sorty

Sorty sa normalizowane do ksztaltu:

```php
[
    'type' => 'view_count',
    'direction' => 'DESC',
]
```

Sorty nie sa dodatkowo sortowane przez normalizer.
Ich kolejnosc jest czescia znaczenia biznesowego query.

### Przyklad normalizacji

Request:

```json
{
  "page": 1,
  "itemsPerPage": 20,
  "filters": [
    { "type": "visible", "condition": "equals", "value": 1 },
    { "type": "category", "condition": "equals", "value": 12 },
    { "type": "direct", "condition": "not_equals", "value": null }
  ],
  "sorts": [
    { "type": "view_count", "direction": "DESC" }
  ]
}
```

Kanoniczny `SearchQuery` po normalizacji:

```php
new SearchQuery(
    endpointType: 'movies',
    page: 1,
    itemsPerPage: 20,
    filters: [
        ['type' => 'category', 'condition' => 'equals', 'payload' => 12],
        ['type' => 'direct', 'condition' => 'not_equals', 'payload' => null],
        ['type' => 'visible', 'condition' => 'equals', 'payload' => 1],
    ],
    sorts: [
        ['type' => 'view_count', 'direction' => 'DESC'],
    ],
);
```

To jest wazne, bo template matchuje po tym kanonicznym ksztalcie, a nie po oryginalnym JSON-ie klienta.

## Shared payload i overlay per-user

Do Redis trafia tylko shared payload, czyli czesc wspolna dla wszystkich uzytkownikow.

### Co trafia do shared payload

#### Dla `movies/search`

- `generatedAt`
- `page`
- `itemsPerPage`
- `items[].id`
- `items[].title`
- `items[].description`
- `items[].available`
- `items[].year`
- `items[].rate`
- `items[].viewCount`
- `items[].posterUrl`
- `items[].bannerUrl`
- `items[].createdAt`
- `items[].categoryIds`
- `items[].commentIds`

#### Dla `series/search`

- `generatedAt`
- `page`
- `itemsPerPage`
- `items[].id`
- `items[].title`
- `items[].description`
- `items[].year`
- `items[].rate`
- `items[].viewCount`
- `items[].posterUrl`
- `items[].bannerUrl`
- `items[].createdAt`
- `items[].categoryIds`

#### Dla `common/search`

- `generatedAt`
- `page`
- `itemsPerPage`
- `items[].type`
- `items[].id`
- `items[].title`
- `items[].description`
- `items[].available`
- `items[].year`
- `items[].rate`
- `items[].viewCount`
- `items[].posterUrl`
- `items[].bannerUrl`
- `items[].createdAt`
- `items[].categoryIds`
- `items[].commentIds`

### Czego nie zapisujemy do Redis

- `playbackProgress`
- `activeEpisode`
- `activeEpisode.playbackProgress`
- danych zaleznych od tokena lub usera

### Gdzie overlay jest doklejany

- `MovieSearchProcessor` dokleja `playbackProgress`
- `SeriesSearchProcessor` dokleja `activeEpisode`
- `CommonSearchProcessor` dokleja `playbackProgress` dla filmow oraz `activeEpisode` dla seriali

### Przykladowy shared payload filmu

```php
[
    'generatedAt' => '2026-03-26T10:00:00+01:00',
    'page' => 1,
    'itemsPerPage' => 20,
    'items' => [
        [
            'id' => 15,
            'title' => 'Top Gun',
            'description' => '...',
            'available' => true,
            'year' => 2022,
            'rate' => 8.3,
            'viewCount' => 1200,
            'posterUrl' => 'https://...',
            'bannerUrl' => 'https://...',
            'createdAt' => '2024-01-10T12:00:00+00:00',
            'categoryIds' => [1, 5],
            'commentIds' => [101, 102],
        ],
    ],
]
```

### Przykladowy wynik po doklejeniu overlay

```php
[
    'id' => 15,
    'title' => 'Top Gun',
    'playbackProgress' => [
        'time' => 1200,
        'duration' => 3600,
        'percentage' => 33,
        'updatedAt' => '2026-03-26T10:05:00+01:00',
    ],
]
```

## Klucz cache

Klucz buduje `SearchCacheKeyFactory`.
Placeholder `{appVersion}` odpowiada parametrowi `app.cache_key.application_version`.

Rzeczywisty format z kodu:

`search_template.{appVersion}.v1.{templateId}.{parameterHash}.page.{page}.ipp.{itemsPerPage}`

Dla generic request cache:

- `search_request.{appVersion}.v2.{endpointType}.{queryHash}.page.{page}.ipp.{itemsPerPage}`
- `recommendation_request.{appVersion}.v1.{sourceType}.{sourceId}.{parameterHash}.page.{page}.ipp.{itemsPerPage}`
- liczniki admission dla generic search sa trzymane osobno pod kluczem `search_request_admission.{appVersion}.v1.{sha256(search_request_key)}`

Elementy:

- `templateId` identyfikuje klase biznesowa requestu,
- `appVersion` pozwala globalnie odciac wszystkie stare klucze cache po zmianie aplikacji,
- `parameterHash` zalezy tylko od `parameters` zwroconych przez template,
- `page` i `itemsPerPage` sa osobna czescia klucza,
- `v1` / `v2` pozwalaja bezpiecznie zmienic schemat konkretnej rodziny kluczy bez ruszania pozostalych.

Zasady:

- jesli `parameters = []`, to `parameterHash = base`,
- w pozostalych przypadkach `parameterHash = sha256(json_encode(parameters))`,
- JSON jest kodowany z `JSON_UNESCAPED_SLASHES`.

### Przyklady realnych kluczy

#### `homepage.top_movies`

Template statyczny:

- `parameters = []`
- `parameterHash = base`

Przyklady:

- `search_template.{appVersion}.v1.homepage.top_movies.base.page.1.ipp.10`
- `search_template.{appVersion}.v1.homepage.top_movies.base.page.5.ipp.20`

#### `homepage.random_series`

Template tez jest statyczny:

- `search_template.{appVersion}.v1.homepage.random_series.base.page.1.ipp.20`

#### `homepage.trending_movies`

Tutaj `parameters` zawiera:

```php
[
    'createdAtFrom' => '2026-03-20',
]
```

Przyklad `TemplateMatchResult`:

```php
new TemplateMatchResult(
    templateId: 'homepage.trending_movies',
    endpointType: 'movies',
    page: 1,
    itemsPerPage: 20,
    ttlSeconds: 600,
    parameters: ['createdAtFrom' => '2026-03-20'],
);
```

Przyklad klucza:

- `search_template.{appVersion}.v1.homepage.trending_movies.{sha256(parameters)}.page.1.ipp.20`

#### `movies.by_category`

Tutaj `parameters` zawiera:

```php
[
    'categoryId' => 12,
    'filters' => [
        ['type' => 'category', 'condition' => 'equals', 'payload' => 12],
        ['type' => 'direct', 'condition' => 'not_equals', 'payload' => null],
        ['type' => 'visible', 'condition' => 'equals', 'payload' => 1],
    ],
    'sorts' => [
        ['type' => 'view_count', 'direction' => 'DESC'],
    ],
]
```

Przyklad klucza:

- `search_template.{appVersion}.v1.movies.by_category.{sha256(parameters)}.page.1.ipp.20`

W praktyce hash trzeba traktowac jako wynik funkcji, a nie wartosc do recznego przewidywania.

## Katalog aktywnych templateow

Ponizsze sekcje wynikaja z aktualnego `config/services.yaml` i implementacji klas template'ow.

### `homepage.trending_movies`

Typ template'u:

- `RollingWindowMovieSearchCacheTemplate`

Endpoint:

- `movies`

Match:

- `itemsPerPage` musi byc jednym z `[10, 20]`
- `page` musi byc w `[1, 2, 3, 4, 5]`
- `sorts` musi byc dokladnie `view_legacy_count DESC`
- musza byc dokladnie 4 filtry:
  - `created_at gte {date}`
  - `direct not_equals null`
  - `view_legacy_count lte 12000`
  - `visible equals 1`

TTL i refresh:

- `ttlSeconds = 3600`
- scheduler wlaczony
- `refreshIntervalMinutes = 20`
- scheduler warmuje tylko `page = 1`
- `warmupItemsPerPage = 20`

Runtime pages:

- `[1, 2, 3, 4, 5]`

Scheduled pages:

- `[1]`

Parametry klucza:

- `createdAtFrom`

Wazna cecha:

- runtime match przyjmuje konkretna date z requestu,
- warmup nie bierze daty z parameter source,
- `buildRefreshQueries()` wylicza date dynamicznie jako `today - daysBack`.

Przyklad requestu:

```json
{
  "page": 1,
  "itemsPerPage": 20,
  "filters": [
    { "type": "created_at", "condition": "gte", "value": "2026-03-20" },
    { "type": "direct", "condition": "not_equals", "value": null },
    { "type": "view_legacy_count", "condition": "lte", "value": 12000 },
    { "type": "visible", "condition": "equals", "value": 1 }
  ],
  "sorts": [
    { "type": "view_legacy_count", "direction": "DESC" }
  ]
}
```

### `homepage.top_movies`

Typ template'u:

- `StaticSearchCacheTemplate`

Endpoint:

- `movies`

Filtry:

- `direct not_equals null`
- `view_date gte 3`
- `visible equals 1`
- `year gte 2018`

Sorty:

- `view_count DESC`

Pagination:

- `allowedItemsPerPage = [10, 20]`
- `runtimePages = [1, 2, 3, 4, 5]`
- `scheduledPages = [1]`
- `warmupItemsPerPage = 20`

Refresh:

- `ttlSeconds = 3600`
- `schedulerEnabled = true`
- `refreshIntervalMinutes = 20`

Parametry klucza:

- brak, `parameterHash = base`

Przykladowy klucz:

- `search_template.{appVersion}.v1.homepage.top_movies.base.page.1.ipp.20`

### `homepage.random_movies`

Typ template'u:

- `StaticSearchCacheTemplate`

Endpoint:

- `movies`

Filtry:

- `direct not_equals null`
- `slider equals 1`
- `visible equals 1`

Sorty:

- `random DESC`

Pagination:

- `allowedItemsPerPage = [10, 20]`
- `runtimePages = [1]`
- `scheduledPages = [1]`
- `warmupItemsPerPage = 20`

Refresh:

- `ttlSeconds = 3600`
- `schedulerEnabled = true`
- `refreshIntervalMinutes = 20`

Uwagi:

- runtime wpuszcza tylko `page = 1`,
- kolejne odswiezenia moga dawac inny zestaw rekordow, ale nadal pod tym samym kluczem dla danego `itemsPerPage`.

### `homepage.popular_series`

Typ template'u:

- `StaticSearchCacheTemplate`

Endpoint:

- `series`

Filtry:

- `direct not_equals null`
- `view_date gte 2`
- `visible equals 1`

Sorty:

- `view_count DESC`

Pagination:

- `allowedItemsPerPage = [10, 20]`
- `runtimePages = [1, 2, 3, 4, 5]`
- `scheduledPages = [1]`
- `warmupItemsPerPage = 20`

Refresh:

- `ttlSeconds = 3600`
- `schedulerEnabled = true`
- `refreshIntervalMinutes = 20`

### `homepage.random_series`

Typ template'u:

- `StaticSearchCacheTemplate`

Endpoint:

- `series`

Filtry:

- `direct not_equals null`
- `favourite equals 1`
- `visible equals 1`

Sorty:

- `random DESC`

Pagination:

- `allowedItemsPerPage = [10, 20]`
- `runtimePages = [1]`
- `scheduledPages = [1]`
- `warmupItemsPerPage = 20`

Refresh:

- `ttlSeconds = 3600`
- `schedulerEnabled = true`
- `refreshIntervalMinutes = 20`

### `movies.by_category`

Typ template'u:

- `CategorySearchCacheTemplate`

Endpoint:

- `movies`

Warunki match:

- `page` musi byc w zakresie `1..10`
- musi istniec filtr `category equals {int > 0}`
- `sorts` musi byc dokladnie jednym z:
  - `rate DESC`
  - `year DESC`
  - `view_count DESC`
  - `view_legacy_count DESC`
  - `rate_count DESC`
  - `imdb_rate DESC`
- wszystkie filtry musza miec `type` z listy:
  - `category`
  - `visible`
  - `direct`
  - `year`
  - `created_at`
  - `view_date`
  - `view_count`
  - `view_legacy_count`
  - `slider`

Refresh:

- `ttlSeconds = 86400`
- `schedulerEnabled = true`
- `refreshIntervalMinutes = 5`

Warmup schedulerem:

- strony `1..10`
- `itemsPerPage = 10`
- tylko sorty:
  - `rate DESC`
  - `year DESC`
  - `view_count DESC`
  - `view_legacy_count DESC`
  - `rate_count DESC`
  - `imdb_rate DESC`
- pojedynczy run bierze tylko czesc kategorii/sortow, a caly zestaw domyka sie w 24h
- pozostale warianty kategorii nadal korzystaja z runtime backfill lub generic request cache

Wazna cecha:

- template ogranicza `page`,
- template nie ma wlasnej listy `allowedItemsPerPage`,
- to znaczy, ze sam `CategorySearchCacheTemplate` nie ogranicza `itemsPerPage`; jesli query przejdzie przez reszte warunkow, `itemsPerPage` staje sie czescia klucza cache.

Parametry klucza:

- `categoryId`
- caly znormalizowany zestaw `filters`
- caly znormalizowany zestaw `sorts`

Przykladowy request:

```json
{
  "page": 2,
  "itemsPerPage": 20,
  "filters": [
    { "type": "category", "condition": "equals", "value": 12 },
    { "type": "direct", "condition": "not_equals", "value": null },
    { "type": "visible", "condition": "equals", "value": 1 }
  ],
  "sorts": [
    { "type": "view_count", "direction": "DESC" }
  ]
}
```

Przykladowy `TemplateMatchResult`:

```php
new TemplateMatchResult(
    templateId: 'movies.by_category',
    endpointType: 'movies',
    page: 2,
    itemsPerPage: 20,
    ttlSeconds: 600,
    parameters: [
        'categoryId' => 12,
        'filters' => [
            ['type' => 'category', 'condition' => 'equals', 'payload' => 12],
            ['type' => 'direct', 'condition' => 'not_equals', 'payload' => null],
            ['type' => 'visible', 'condition' => 'equals', 'payload' => 1],
        ],
        'sorts' => [
            ['type' => 'view_count', 'direction' => 'DESC'],
        ],
    ],
);
```

### `series.by_category`

Typ template'u:

- `CategorySearchCacheTemplate`

Endpoint:

- `series`

Warunki match:

- `page` musi byc w zakresie `1..10`
- musi istniec filtr `category equals {int > 0}`
- `sorts` musi byc dokladnie jednym z:
  - `rate DESC`
  - `year DESC`
  - `view_count DESC`
  - `view_legacy_count DESC`
  - `rate_count DESC`
  - `imdb_rate DESC`
- wszystkie filtry musza miec `type` z listy:
  - `category`
  - `visible`
  - `direct`
  - `year`
  - `created_at`
  - `view_date`
  - `view_count`
  - `view_legacy_count`
  - `favourite`

Refresh:

- `ttlSeconds = 86400`
- `schedulerEnabled = true`
- `refreshIntervalMinutes = 5`

### `common.by_category`

Typ template'u:

- `CategorySearchCacheTemplate`

Endpoint:

- `common`

Warunki match:

- `page` musi byc w zakresie `1..10`
- musi istniec filtr `category equals {int > 0}`
- `sorts` musi byc dokladnie jednym z:
  - `rate DESC`
  - `year DESC`
  - `view_count DESC`
  - `view_legacy_count DESC`
  - `rate_count DESC`
  - `imdb_rate DESC`
- wszystkie filtry musza miec `type` z listy:
  - `category`
  - `visible`
  - `direct`
  - `year`
  - `created_at`
  - `view_date`
  - `view_count`
  - `view_legacy_count`
  - `slider`
  - `favourite`
  - `favorite`

Refresh:

- `ttlSeconds = 86400`
- `schedulerEnabled = true`
- `refreshIntervalMinutes = 5`

## Warmup i refresh

Mechanizm odswiezania ma dwa tryby:

- runtime backfill,
- scheduler warmupu.

### Runtime backfill

To tryb domyslny.

1. request pasuje do template'u,
2. Redis nie ma wpisu,
3. backend buduje shared payload z bazy,
4. zapisuje go do Redis,
5. zwraca odpowiedz.

To dziala dla kazdego template'u, takze wtedy, gdy nie ma schedulera warmupu.

### Scheduler warmupu

Pelny przeplyw jest taki:

1. `WarmSearchCacheTemplatesTask` odpala sie co minute,
2. `SearchTemplateWarmupRunner` prosi `TemplateRefreshJobBuilder` o liste `due` jobow,
3. `TemplateRefreshJobBuilder` iteruje po wszystkich template'ach z registry,
4. dla kazdego template'u sprawdza `TemplateRefreshPolicy::isDue($now)`,
5. jesli template jest `due`, builder szuka `TemplateRefreshParameterSourceInterface`,
6. dla kazdego zestawu `parameters` uruchamia `buildRefreshQueries($parameters)`,
7. builder dodatkowo filtruje wyniki przez `match()`, zeby warmup nie produkowal nieprawidlowych query,
8. `SearchTemplateWarmupRunner` dla kazdego joba wola `SearchTemplateCacheRuntime::refresh()`,
9. `refresh()` nadpisuje wpis w Redis swiezym payloadem.

### Aktualny stan warmupu w projekcie

Homepage i kategorie maja aktywne `TemplateRefreshParameterSourceInterface`.

Konkretnie:

- `HomepageTemplateRefreshParameterSource` obsluguje:
  - `homepage.trending_movies`
  - `homepage.top_movies`
  - `homepage.random_movies`
  - `homepage.popular_series`
  - `homepage.random_series`
- `CategoryTemplateRefreshParameterSource` obsluguje:
  - `movies.by_category`
  - `series.by_category`
  - `common.by_category`

To znaczy, ze:

- homepage template'y same potrafia zbudowac refresh query bez dodatkowych parametrow runtime i ich source zwraca po prostu:

```php
yield [];
```

- template'y kategorii sa warmowane co `5` minut w malych porcjach,
- scheduler kategorii generuje tylko kontrolowany zestaw query: strony `1..10`, `itemsPerPage = 10` i standardowy zestaw 6 sortow `DESC`,
- caly zestaw kombinacji dla kategorii zamyka sie w ciagu 24h.

### `TemplateRefreshPolicy`

Kazdy template ma polityke:

```php
new TemplateRefreshPolicy(
    schedulerEnabled: bool,
    intervalMinutes: int,
);
```

`isDue()` zwraca `true`, gdy:

- scheduler jest wlaczony,
- `intervalMinutes >= 1`,
- liczba minut od polnocy dla `now` dzieli sie przez `intervalMinutes` bez reszty.

Przyklad:

- przy `intervalMinutes = 20` template jest `due` o `00`, `20`, `40`.
- przy `intervalMinutes = 5` template jest `due` co `5` minut.

### Programistyczny refresh

Jesli chcesz wymusic refresh z kodu:

```php
$searchTemplateCacheRuntime->refresh(
    $query,
    fn (): array => $provider->buildSharedPayload($query),
);
```

Jesli `query` nie przejdzie przez `match()`, metoda zwroci `false`.

### Komenda konsolowa

Jest tez dedykowana komenda do operacyjnego refreshu due jobow search cache:

```bash
php bin/console app:cache:refresh --search --no-interaction
```

To polecenie:

- uruchamia ten sam warmup co `WarmSearchCacheTemplatesTask`,
- odswieza tylko joby `due` wedlug `TemplateRefreshPolicy`,
- korzysta z locka, wiec drugi rownolegly run search warmupu jest pomijany,
- nie przerywa calego przebiegu po pojedynczym bledzie jednego joba,
- nadaje sie do podpniecia pod cron, jesli nie uruchamiasz worker'a schedulera.

Jesli korzystasz z Symfony Scheduler, worker nadal powinien byc uruchomiony osobno, np.:

```bash
php bin/console messenger:consume scheduler_default -vvv --no-interaction
```

### Czego dzisiaj nie ma

W aktualnej implementacji nie ma jeszcze:

- tagowania cache i kasowania po tagach,
- event-driven invalidation po zmianach danych,
- aktywnego refreshu schedulerem dla generic request cache.

## Paginacja i TTL

Paginacja jest czescia kontraktu cache i nie moze byc dopisana pozniej.

Zasady projektowe:

- `page` zawsze jest czescia klucza cache,
- `itemsPerPage` zawsze jest czescia klucza cache,
- template musi jawnie ograniczac zakres stron runtime,
- scheduler powinien miec mniejszy lub rowny zakres stron niz runtime.

### Aktualne wartosci

| Template | Runtime pages | Scheduled pages | TTL |
| --- | --- | --- | --- |
| `homepage.trending_movies` | `[1,2,3,4,5]` | `[1]` | `3600` |
| `homepage.top_movies` | `[1,2,3,4,5]` | `[1]` | `3600` |
| `homepage.random_movies` | `[1]` | `[1]` | `3600` |
| `homepage.popular_series` | `[1,2,3,4,5]` | `[1]` | `3600` |
| `homepage.random_series` | `[1]` | `[1]` | `3600` |
| `movies.by_category` | `1..10` | `1..10` dla `rate/year/view_count/view_legacy_count/rate_count/imdb_rate DESC` | `86400` |
| `series.by_category` | `1..10` | `1..10` dla `rate/year/view_count/view_legacy_count/rate_count/imdb_rate DESC` | `86400` |
| `common.by_category` | `1..10` | `1..10` dla `rate/year/view_count/view_legacy_count/rate_count/imdb_rate DESC` | `86400` |

Praktyczna uwaga:

- homepage ma scheduler co 20 minut i TTL 60 minut,
- daje to margines bezpieczenstwa na opoznienia taska,
- kategorie maja `TTL = 24h` i prewarm rozlozony na sloty co `5` minut tylko dla stron `1..10` i standardowego zestawu 6 sortow `DESC`,
- niestandardowe warianty kategorii i inne requesty search wpadaja do generic cache dopiero po `3` identycznych missach w ciagu `10` minut,
- generic request cache ma `TTL = 900` sekund.

## Cookbook

### Cookbook 1: nowa homepage collection

Najpierw sprawdz, czy wystarczy `StaticSearchCacheTemplate`.

Uzyj go, gdy:

- filtry sa stale,
- sortowanie jest stale,
- strony runtime sa jawnie ograniczone,
- refresh nie wymaga specjalnej logiki.

Checklist:

1. Ustal finalne filtry i sorty po normalizacji.
2. Dodaj definicje `StaticSearchCacheTemplate` do `config/services.yaml`.
3. Ustal `allowedItemsPerPage`, `runtimePages`, `scheduledPages`, `ttlSeconds`.
4. Jesli ma byc warmup, upewnij sie, ze template jest obslugiwany przez `TemplateRefreshParameterSourceInterface`.
5. Dodaj testy i dokumentacje.

### Cookbook 2: cache dla kategorii

Najpierw sprawdz, czy wystarczy `CategorySearchCacheTemplate`.

Dobrze pasuje, gdy:

- request ma jeden kluczowy filtr `category = X`,
- pozostale filtry mieszcza sie na bialej liscie,
- chcesz ograniczyc strony i dopuszczalne standardowe sorty,
- scheduler ma warmowac tylko scisle kontrolowany zestaw wariantow.

Rozszerzenie:

- warmup wymaga wlasnego `TemplateRefreshParameterSourceInterface`,
- samo wlaczenie `schedulerEnabled` nie wystarczy,
- jesli potrzebujesz wszystkich pozostalych wariantow, zostaw je generic request cache zamiast probowac warmowac wszystko.

### Cookbook 3: nowy niestandardowy template

Dodaj nowa klase implementujaca `SearchCacheTemplateInterface`, gdy:

- dopasowanie nie jest exact-match po prostych filtrach,
- filtr jest dynamicznie wyliczany,
- refresh wymaga specjalnej logiki odtwarzania query,
- `parameters` nie wynikaja wprost z prostego zestawu filtrow.

Pytania kontrolne:

- czy problemu nie da sie rozwiazac przez `StaticSearchCacheTemplate`,
- czy `parameters` sa jasno okreslone,
- czy warmup da sie bezpiecznie odtworzyc bez kopiowania losowych requestow runtime,
- czy scheduler nie wygeneruje zbyt wielu kombinacji.

### Cookbook 4: kiedy nie rozszerzac SearchCache

Jesli chcesz cache dla:

- `GET /movies/{id}`,
- `GET /series/{id}`,
- `GET /categories`,
- innego `detail` albo `list`,

to nie rozszerzaj na sile `SearchCacheTemplateInterface`.
To jest use case dla [Resource cache](./resource-cache.md).

## FAQ i debugging

### Dlaczego request nie wpada do cache?

Sprawdz po kolei:

1. Czy endpoint jest w ogole podpiety do `SearchTemplateCacheRuntime`.
2. Czy `SearchQueryNormalizer` zbudowal taki sam kanoniczny `SearchQuery`, jakiego oczekuje template.
3. Czy `endpointType` jest zgodny.
4. Czy `page` miesci sie w zakresie template'u.
5. Czy `itemsPerPage` jest dozwolone dla template'ow homepage.
6. Czy wszystkie filtry sa dokladnie takie, jakich oczekuje `match()`.
7. Czy kolejnosc sortow jest zgodna z template'em.
8. Czy template kategorii nie dostal filtra spoza `allowedFilterTypes`.
9. Czy request po prostu nie jest pierwszym miss po TTL.

### Dlaczego scheduler nic nie odswieza?

Sprawdz:

1. Czy task `WarmSearchCacheTemplatesTask` jest uruchamiany.
2. Czy `schedulerEnabled = true`.
3. Czy liczba minut od polnocy jest `due` wedlug `intervalMinutes`.
4. Czy template ma aktywny `TemplateRefreshParameterSourceInterface`.
5. Czy `buildRefreshQueries()` zwraca query przechodzace przez `match()`.

Najczestsza pulapka:

- ustawienie `refreshIntervalMinutes` bez `schedulerEnabled` nic nie daje,
- ustawienie `schedulerEnabled = true` bez parameter source tez nic nie da.

### Jak odroznic problem z matcherem od problemu z Redis?

Jesli request nie pasuje do template'u:

- dla `movies`, `series` i `common` Redis nadal moze brac udzial przez `search_request.{appVersion}.v2.*`,
- ale generic wpis pojawi sie dopiero po `3` identycznych missach w ciagu `10` minut,
- endpoint spoza zakresu albo request niespelniajacy admission faktycznie policzy payload bez hitu cache.

Jesli request pasuje, ale wpisu nie ma:

- pierwszy request robi miss i backfill,
- dopiero kolejny powinien byc kandydatem na hit.

### Czy template kategorii ogranicza `itemsPerPage`?

Nie.
Aktualny `CategorySearchCacheTemplate` ogranicza:

- `endpointType`,
- `page`,
- standardowe `sorts`,
- dozwolone typy filtrow,
- obecnosc poprawnego filtra kategorii.

Nie ma w nim osobnej listy `allowedItemsPerPage`.

### Co trafia do `parameters`, a co nie?

Do `parameters` wrzucamy tylko wartosci, ktore realnie zmieniaja wynik shared payload.

Dobre przyklady:

- `categoryId`,
- `filters`,
- `sorts`,
- `createdAtFrom` dla rolling window.

Zle przyklady:

- surowy JSON requestu,
- dane techniczne niezalezne od wyniku,
- dane per-user.

## Checklist przy dodawaniu nowego cache

1. Czy request jest naprawde wart cache?
2. Czy shared payload da sie oddzielic od overlay per-user?
3. Czy standardowy template wystarczy?
4. Jesli nie, czy nowy template ma jasno zdefiniowane `match()`?
5. Czy `parameters` zawieraja tylko wartosci zmieniajace wynik?
6. Czy strony sa ograniczone?
7. Czy TTL jest sensowny?
8. Czy runtime backfill wystarcza na start?
9. Jesli nie, czy warmup ma bezpieczne i jawne zrodlo parametrow?
10. Czy `buildRefreshQueries()` generuje query, ktore przechodzi przez `match()`?
11. Czy dodano testy i dokumentacje?

## Testy

Minimalny zestaw testow:

- request pasujacy do template'u trafia do cache,
- request niepasujacy do template'u trafia do generic request cache dopiero po przejsciu admission,
- rozne parametry daja rozne wpisy cache,
- dane per-user nie trafiaja do Redis,
- runtime miss zapisuje wpis,
- runtime hit omija kosztowny search SQL,
- scheduler warmuje tylko template'y z aktywnym refresh i parameter source,
- query z warmupu przechodza przez `match()`.

Istniejace testy, od ktorych warto zaczac:

- `tests/Application/SearchCache/Runtime/SearchTemplateCacheRuntimeTest.php`
- `tests/Application/SearchCache/Runtime/SearchCacheKeyFactoryTest.php`
- `tests/Application/SearchCache/Template/CategorySearchCacheTemplateTest.php`
- `tests/Application/SearchCache/Template/TemplateRefreshJobBuilderTest.php`
- `tests/UI/Http/Api/Movie/State/MovieSearchProcessorTest.php`
- `tests/UI/Http/Api/Series/State/SeriesSearchProcessorTest.php`
- `tests/UI/Http/Api/Common/State/CommonSearchProcessorTest.php`

## Powiazane pliki

- `config/services.yaml`
- `config/packages/cache.yaml`
- `src/Application/SearchCache/`
- `src/UI/Http/Api/Movie/State/MovieSearchProcessor.php`
- `src/UI/Http/Api/Series/State/SeriesSearchProcessor.php`

## Powiazane dokumenty

- [Cache README](./README.md)
- [Cache core](./cache-core.md)
- [Resource cache](./resource-cache.md)
- [API: Redis search cache](../api/search/redis-search-cache.md)
- [API: Homepage collections](../api/homepage-collections.md)
- [API: Common search payload](../api/search/common-search-payload.md)












