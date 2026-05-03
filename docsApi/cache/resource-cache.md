# Resource cache

Dokument opisuje ogolny cache dla endpointow zasobowych, ktore nie sa searchami.
To jest mechanizm dla przypadkow typu:

- lista kategorii,
- pojedynczy film,
- pojedynczy serial,
- przyszlosciowo inne zasoby typu `show by id` albo `list`.

## Spis tresci

- [Zakres](#zakres)
- [Architektura](#architektura)
- [Flow end-to-end](#flow-end-to-end)
- [Aktywne deskryptory i payloady](#aktywne-deskryptory-i-payloady)
- [Shared payload vs overlay per-user](#shared-payload-vs-overlay-per-user)
- [Klucze cache](#klucze-cache)
- [Runtime backfill i refresh](#runtime-backfill-i-refresh)
- [Hot resources](#hot-resources)
- [TTL i interwaly](#ttl-i-interwaly)
- [Cookbook](#cookbook)
- [FAQ i debugging](#faq-i-debugging)

## Zakres

Aktualnie mechanizm obsluguje:

- `GET /categories`
- `GET /movies/{id}`
- `GET /series/{id}`

Search ma nadal swoj osobny mechanizm i dokumentacje:

- [Search template cache](./search-template-cache.md)

## Architektura

Resource cache korzysta ze wspolnego rdzenia opisanego w [Cache core](./cache-core.md).
Warstwa `ResourceCache` odpowiada za:

- descriptor factory dla zasobow,
- providery shared payload,
- budowanie kluczy resource cache,
- hot tracking,
- scheduler refreshu dla popularnych zasobow.

Mechanizm sklada sie z pieciu glownych elementow:

1. `ResourceCacheDescriptor` opisuje cache'owany zasob.
2. `ResourceCacheRuntime`:
   - odczytuje wpis z Redis,
   - przy miss buduje payload z providera,
   - zapisuje payload do Redis,
   - rejestruje hit dla hot tracking.
3. `ResourcePayloadProviderInterface` buduje shared payload dla konkretnego typu zasobu.
4. `ResourceCacheKeyFactory` buduje klucz.
5. `HotResourceTrackerInterface` i scheduler warmuja czesto odwiedzane zasoby.

Najwazniejsze katalogi:

- `src/Application/ResourceCache/Model/`
- `src/Application/ResourceCache/Runtime/`
- `src/Application/ResourceCache/Payload/`
- `src/Application/ResourceCache/Factory/`
- `src/Application/ResourceCache/Task/`

## Flow end-to-end

Typowy przeplyw dla resource cache:

1. provider endpointu buduje descriptor przez factory,
2. `ResourceCacheRuntime` wywoluje `CacheRuntime::resolve()`,
3. `SymfonyResourceCache` buduje klucz i pyta Redis o shared payload,
4. przy miss registry wybiera `ResourcePayloadProviderInterface` po `resourceType`,
5. provider buduje shared payload,
6. payload jest zapisywany do Redis,
7. `ResourceCacheRuntime` wywoluje `recordHit()` na `HotResourceTrackerInterface`,
8. provider endpointu dokleja overlay per-user.

### Minimalny kodowy przyklad

```php
$payload = $this->resourceCacheRuntime
    ->resolve($this->movieDetailCacheDescriptorFactory->create($movieId))
    ->payload;
```

## Aktywne deskryptory i payloady

### `categories.list`

Descriptor:

- `resourceType = categories.list`
- `resourceId = null`
- `ttlSeconds = 3600`
- `parameters = []`
- `popularityTrackingEnabled = false`

Shared payload z `CategoryListSharedPayloadProvider`:

```php
[
    'generatedAt' => '2026-03-26T10:00:00+01:00',
    'items' => [
        ['id' => 1, 'name' => 'Akcja'],
        ['id' => 2, 'name' => 'Dramat'],
    ],
]
```

Wazna cecha:

- brak overlay per-user,
- brak hot tracking,
- to najprostszy wariant resource cache.

### `movie.detail`

Descriptor z `MovieDetailCacheDescriptorFactory`:

- `resourceType = movie.detail`
- `resourceId = {movieId}`
- `ttlSeconds = 3600`
- `parameters = []`
- `popularityTrackingEnabled = true`
- `hotThreshold = 3`
- `hotWindowMinutes = 15`
- `hotRefreshIntervalMinutes = 20`

Shared payload z `MovieDetailSharedPayloadProvider`:

```php
[
    'generatedAt' => '2026-03-26T10:00:00+01:00',
    'id' => 15,
    'title' => 'Film',
    'description' => 'Opis',
    'available' => true,
    'year' => 2024,
    'rate' => 7.8,
    'viewCount' => 120,
    'posterUrl' => 'https://...',
    'bannerUrl' => 'https://...',
    'createdAt' => '2024-01-01T10:00:00+00:00',
    'categoryIds' => [1, 4],
    'commentIds' => [100, 101],
]
```

Overlay po odczycie z cache:

- `playbackProgress`

Przykladowy wynik po overlay:

```php
new MovieDetailView(
    id: 15,
    title: 'Film',
    playbackProgress: PlaybackProgressView::fromData(...),
);
```

### `series.detail`

Descriptor z `SeriesDetailCacheDescriptorFactory`:

- `resourceType = series.detail`
- `resourceId = {seriesId}`
- `ttlSeconds = 3600`
- `parameters = []`
- `popularityTrackingEnabled = true`
- `hotThreshold = 3`
- `hotWindowMinutes = 15`
- `hotRefreshIntervalMinutes = 20`

Shared payload z `SeriesDetailSharedPayloadProvider`:

```php
[
    'generatedAt' => '2026-03-26T10:00:00+01:00',
    'id' => 33,
    'title' => 'Serial',
    'description' => 'Opis',
    'year' => 2024,
    'rate' => 8.2,
    'viewCount' => 220,
    'posterUrl' => 'https://...',
    'bannerUrl' => 'https://...',
    'createdAt' => '2024-01-01T10:00:00+00:00',
    'categoryIds' => [2, 5],
    'seasons' => [
        '1' => [
            [
                'id' => 1201,
                'title' => 'Pilot',
                'description' => '...',
                'available' => true,
                'episode' => 1,
                'season' => 1,
                'createdAt' => '2024-01-01T10:00:00+00:00',
                'commentIds' => [101, 102],
            ],
        ],
    ],
]
```

Wazna korekta wzgledem starszych uproszczen:

- `commentIds` sa na poziomie odcinkow,
- shared payload serialu nie ma top-level `commentIds` dla calego serialu.

Overlay po odczycie z cache:

- `seasons[*][*].watched`
- `seasons[*][*].playbackProgress`
- `activeEpisode`

## Shared payload vs overlay per-user

Zasada jest taka sama jak w search cache:

- do Redis trafia tylko czesc wspolna odpowiedzi,
- dane zalezne od usera sa doklejane pozniej.

### `movie.detail`

W cache:

- `id`
- `title`
- `description`
- `available`
- `year`
- `rate`
- `viewCount`
- `posterUrl`
- `bannerUrl`
- `createdAt`
- `categoryIds`
- `commentIds`

Po odczycie z cache:

- `playbackProgress`

### `series.detail`

W cache:

- dane serialu,
- sezony i odcinki,
- `commentIds` dla odcinkow,
- bez informacji o stanie konkretnego usera.

Po odczycie z cache:

- `watched`
- `playbackProgress`
- `activeEpisode`

To jest bardzo wazne:

- `SeriesItemProvider` bierze `episodeIds` z shared payload,
- potem osobno doczytuje watched/progress dla aktualnego usera,
- na koncu buduje `SeriesDetailView`.

## Klucze cache

Klucz buduje `ResourceCacheKeyFactory`.
Placeholder `{appVersion}` odpowiada parametrowi `app.cache_key.application_version`.

Logika:

1. baza: `resource_cache.{appVersion}.v1.{resourceType}`
2. jesli jest `resourceId`, to dopisujemy `.id.{resourceId}`
3. jesli `parameters = []`, dopisujemy `.base`
4. jesli `parameters` nie jest puste, dopisujemy `.{sha256(json_encode(parameters))}`

### Przyklady realnych kluczy

#### Kategorie

`resource_cache.{appVersion}.v1.categories.list.base`

#### Film o ID `15`

`resource_cache.{appVersion}.v1.movie.detail.id.15.base`

#### Serial o ID `33`

`resource_cache.{appVersion}.v1.series.detail.id.33.base`

#### Zasob z parametrami

Jesli w przyszlosci dodasz:

```php
new ResourceCacheDescriptor(
    resourceType: 'landing.section',
    resourceId: 10,
    ttlSeconds: 900,
    parameters: ['variant' => 'mobile'],
)
```

to klucz bedzie mial ksztalt:

`resource_cache.{appVersion}.v1.landing.section.id.10.{sha256(parameters)}`

## Runtime backfill i refresh

Sa cztery sposoby odswiezania resource cache.

### 1. Runtime backfill

To tryb domyslny.

Przebieg:

1. endpoint dostaje request,
2. runtime sprawdza Redis,
3. przy miss provider buduje shared payload,
4. payload jest zapisywany do Redis,
5. request dostaje swieza odpowiedz.

To dziala dla:

- `categories.list`
- `movie.detail`
- `series.detail`

### 2. Scheduler hot resources

Dotyczy tylko:

- `movie.detail`
- `series.detail`

Przebieg:

1. kazde wejscie na film lub serial rejestruje hit,
2. po przekroczeniu progu zasob staje sie `hot`,
3. scheduler sprawdza hot zasoby co minute,
4. jesli zasob jest `due`, runtime robi `refresh()`.

### 3. Programistycznie z kodu

Mozna wymusic refresh przez:

```php
$resourceCacheRuntime->refresh(
    $movieDetailCacheDescriptorFactory->create(15),
);
```

Analogicznie dla serialu i kategorii.

### 4. Komenda konsolowa

Do operacyjnego refreshu due hot resources sluzy tez komenda:

```bash
php bin/console app:cache:refresh --resources --no-interaction
```

To polecenie:

- uruchamia ten sam warmup co `WarmHotResourceCacheTask`,
- odswieza tylko deskryptory oznaczone jako `due`,
- nadaje sie do podpniecia pod cron, jesli nie uruchamiasz worker'a schedulera.

Wazne ograniczenie:

- komenda nie odswieza proaktywnie `categories.list`, bo ten zasob nie korzysta z hot tracking,
- `categories.list` nadal polega na runtime backfill albo explicit `refresh()` z kodu.

## Hot resources

To mechanizm automatycznego utrzymywania w cache czesto odwiedzanych filmow i seriali.

### Jak dziala `SymfonyHotResourceTracker`

Tracker utrzymuje dwa rodzaje danych:

- licznik hitow w oknie czasowym per zasob,
- indeks hot resources.

### Licznik hitow

Dla zasobu z hot tracking tracker:

1. buduje klucz `resource_hot_hits.{appVersion}.v1.{sha256(resourceCacheKey)}`
2. odczytuje aktualny licznik i `windowStartedAt`
3. jesli okno wygaslo, zeruje licznik
4. zwieksza licznik
5. zapisuje licznik z TTL rownym `hotWindowMinutes * 60`

### Indeks hot resources

Po przekroczeniu progu `hotThreshold` tracker zapisuje wpis do indeksu:

- klucz indeksu: `resource_hot_index.{appVersion}.v1`
- wartosc per wpis zawiera:
  - `descriptor`
  - `lastHitAt`
  - `lastRefreshedAt`
  - `expiresAt`

`expiresAt` jest ustawiane na:

- `now + hotWindowMinutes`

To oznacza, ze zasob wypada z indeksu, jesli przestanie dostawac ruch.

### Kiedy zasob jest `due`

`findDueDescriptors()`:

1. czyta `resource_hot_index.{appVersion}.v1`,
2. usuwa wpisy, ktorym minelo `expiresAt`,
3. odtwarza `ResourceCacheDescriptor`,
4. ignoruje wpisy bez poprawnego hot tracking,
5. porownuje `lastRefreshedAt` z `hotRefreshIntervalMinutes`,
6. zwraca tylko te deskryptory, ktore wymagaja odswiezenia.

Zasob jest `due`, gdy:

- nie ma `lastRefreshedAt`,
- albo ostatni refresh byl dawniej niz `hotRefreshIntervalMinutes`.

### `markRefreshed()`

Po runtime miss albo po explicit `refresh()` runtime oznacza wpis jako odswiezony:

- `lastRefreshedAt = now`

To zapobiega nadmiernemu odswiezaniu tego samego zasobu przez scheduler.

### Przyklad cyklu zycia hot resource

Dla `movie.detail.id.15`:

1. pierwszy request robi `resolve()`, moze byc miss, zapisuje payload i rejestruje hit `1/3`,
2. drugi request podnosi licznik do `2/3`,
3. trzeci request podnosi licznik do `3/3` i promuje zasob do hot indexu,
4. `WarmHotResourceCacheTask` uruchamiany co minute pyta `HotResourceWarmupRunner` o due descriptors,
5. po okolo `20` minutach zasob staje sie `due`,
6. `ResourceCacheRuntime::refresh()` nadpisuje wpis w Redis,
7. `markRefreshed()` zapisuje nowy `lastRefreshedAt`,
8. jesli ruch ustanie na dluzej niz `15` minut, wpis wypadnie z hot indexu.

## TTL i interwaly

### `categories.list`

- TTL: `3600` sekund
- hot tracking: nie
- scheduler explicit warmup: nie

### `movie.detail`

- TTL: `3600` sekund
- hot threshold: `3`
- hot window: `15` minut
- hot refresh interval: `20` minut

### `series.detail`

- TTL: `3600` sekund
- hot threshold: `3`
- hot window: `15` minut
- hot refresh interval: `20` minut

### Scheduler

`WarmHotResourceCacheTask` ma:

`#[AsCronTask('* * * * *')]`

Czyli:

- task uruchamia sie co minute,
- ale sam zasob jest `due` wedlug `hotRefreshIntervalMinutes`,
- dla filmu i serialu w v1 jest to `20` minut.

## Cookbook

### Jak dodac nowy standardowy resource cache

Nowy standardowy zasob to taki, ktory da sie opisac przez:

- `resourceType`
- opcjonalne `resourceId`
- opcjonalne `parameters`
- shared payload budowany przez jednego providera

Kroki:

1. Dodaj factory tworzace `ResourceCacheDescriptor`.
2. Dodaj `ResourcePayloadProviderInterface`.
3. Podepnij runtime w providerze albo processorze endpointu.
4. Zdecyduj:
   - TTL,
   - czy zasob ma miec hot tracking,
   - jaki ma byc prog hot,
   - jaki ma byc refresh interval.
5. Zaktualizuj dokumentacje.

### Przyklad: nowy zasob `movie.recommendations`

```php
final class MovieRecommendationsCacheDescriptorFactory
{
    public function create(int $movieId): ResourceCacheDescriptor
    {
        return new ResourceCacheDescriptor(
            resourceType: 'movie.recommendations',
            resourceId: $movieId,
            ttlSeconds: 900,
        );
    }
}
```

```php
final readonly class MovieRecommendationsSharedPayloadProvider implements ResourcePayloadProviderInterface
{
    public function supportsResourceType(string $resourceType): bool
    {
        return 'movie.recommendations' === $resourceType;
    }

    public function buildSharedPayload(ResourceCacheDescriptor $descriptor): array
    {
        return [
            'items' => [
                ['id' => 10, 'title' => 'Polecany film'],
            ],
        ];
    }
}
```

### Jak dodac niestandardowy resource cache

To potrzebne, gdy sam model `resourceType + resourceId + parameters` nie wystarcza do prostego opisu zachowania.

Przyklady:

- kilka wariantow payloadu tego samego zasobu,
- rozne polityki hot cache dla jednego typu zasobu,
- zewnetrzne warunki biznesowe decydujace o TTL albo refreshu.

Wtedy zrob:

1. osobny factory,
2. osobny provider,
3. opcjonalnie osobny wrapper serwisowy nad runtime,
4. udokumentuj dokladnie klucz, TTL i refresh.

## FAQ i debugging

### Dlaczego resource cache nie trafia w hit?

Sprawdz:

1. Czy descriptor ma te same `resourceType`, `resourceId` i `parameters`.
2. Czy nie wygasl TTL.
3. Czy provider zwraca tablice, bo tylko tablica jest traktowana jako poprawna wartosc cache.
4. Czy pierwszy request po prostu nie byl miss.

### Dlaczego zasob nie staje sie hot?

Sprawdz:

1. Czy `supportsHotTracking()` zwraca `true`.
2. Czy descriptor ma `popularityTrackingEnabled = true`.
3. Czy `hotThreshold > 0`, `hotWindowMinutes > 0`, `hotRefreshIntervalMinutes > 0`.
4. Czy w oknie `hotWindowMinutes` rzeczywiscie byly co najmniej `hotThreshold` requesty.

### Dlaczego scheduler hot nic nie robi?

Sprawdz:

1. Czy task `WarmHotResourceCacheTask` jest uruchamiany.
2. Czy zasob jest obecny w `resource_hot_index.{appVersion}.v1`.
3. Czy `expiresAt` nie minelo.
4. Czy `lastRefreshedAt` jest starsze niz `hotRefreshIntervalMinutes`.

### Czy `categories.list` moze byc hot?

Nie.
Factory kategorii nie wlacza hot tracking i descriptor nie przechodzi `supportsHotTracking()`.

### Gdzie mechanizm jest podpiety

Aktualne punkty wejscia:

- `src/UI/Http/Api/Category/State/CategoryCollectionProvider.php`
- `src/UI/Http/Api/Movie/State/MovieItemProvider.php`
- `src/UI/Http/Api/Series/State/SeriesItemProvider.php`

Najwazniejsze klasy zaplecza:

- `src/Application/ResourceCache/Runtime/ResourceCacheRuntime.php`
- `src/Application/ResourceCache/Runtime/ResourceCacheKeyFactory.php`
- `src/Application/ResourceCache/Runtime/SymfonyHotResourceTracker.php`
- `src/Application/ResourceCache/Runtime/HotResourceWarmupRunner.php`
- `src/Application/ResourceCache/Task/WarmHotResourceCacheTask.php`

## Powiazane dokumenty

- [Cache README](./README.md)
- [Cache core](./cache-core.md)
- [Search template cache](./search-template-cache.md)



