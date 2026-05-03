# Cache core

Ten dokument opisuje wspolny rdzen cache uzywany przez wszystkie mechanizmy cache w projekcie.
Od tej warstwy zaczynamy, gdy chcemy zrozumiec, co jest wspolne dla search cache i resource cache.

## Spis tresci

- [Cel](#cel)
- [Najwazniejsze klasy](#najwazniejsze-klasy)
- [Pelny flow end-to-end](#pelny-flow-end-to-end)
- [Kontrakty i odpowiedzialnosci](#kontrakty-i-odpowiedzialnosci)
- [Sekwencje hit miss refresh](#sekwencje-hit-miss-refresh)
- [Granice odpowiedzialnosci](#granice-odpowiedzialnosci)
- [Jak search korzysta z cache core](#jak-search-korzysta-z-cache-core)
- [Jak resource korzysta z cache core](#jak-resource-korzysta-z-cache-core)
- [Jak dodac nowy mechanizm cache na tym rdzeniu](#jak-dodac-nowy-mechanizm-cache-na-tym-rdzeniu)

## Cel

Wspolny rdzen rozwiazuje jeden konkretny problem:

- jak wykonac ten sam schemat `read-through cache` bez duplikowania logiki dla search i resource.

Rdzen nie probuje ujednolicac wszystkiego na sile.
Search i resource maja osobne:

- dopasowanie requestu do cache,
- budowanie descriptorow,
- strategie warmupu i refreshu,
- dopinanie overlay per-user.

Wspolne sa tylko te elementy, ktore naprawde sa identyczne:

- opis wpisu cache przez descriptor,
- adapter store do backendu cache,
- silnik `resolve()` i `refresh()`,
- wynik z informacja `cacheHit`.

## Najwazniejsze klasy

- `src/Application/Cache/Model/CacheDescriptorInterface.php`
- `src/Application/Cache/Model/CacheRuntimeResult.php`
- `src/Application/Cache/Runtime/CacheStoreInterface.php`
- `src/Application/Cache/Runtime/CacheRuntime.php`
- `src/Application/Cache/Runtime/CacheKeyVersionProvider.php`

Implementacje po stronie search/resource:

- `src/Application/SearchCache/Runtime/SymfonyProfiledSearchCache.php`
- `src/Application/ResourceCache/Runtime/SymfonyResourceCache.php`

## Pelny flow end-to-end

W projekcie realny przeplyw prawie zawsze wyglada tak:

1. request trafia do warstwy `UI/Http/Api`,
2. warstwa specyficzna dla use case'u buduje descriptor:
   - search: przez normalizacje requestu i matcher template'ow,
   - resource: przez factory descriptorow,
3. descriptor trafia do `CacheRuntime`,
4. store buduje klucz i pyta Redis o shared payload,
5. przy `hit` payload wraca od razu,
6. przy `miss` callback liczy payload z bazy i zapisuje go do Redis,
7. warstwa endpointu dokleja overlay per-user,
8. odpowiedz wraca do klienta.

To jest kluczowa obserwacja:

- `CacheRuntime` pracuje tylko na shared payload,
- overlay per-user dzieje sie juz poza wspolnym rdzeniem.

### Flow dla search cache

```text
HTTP request
-> Input DTO / Criteria
-> SearchQueryNormalizer
-> SearchCacheTemplateMatcher
-> TemplateMatchResult
-> CacheRuntime(resolve/refresh)
-> SymfonyProfiledSearchCache
-> Redis
-> shared payload
-> MovieSearchProcessor / SeriesSearchProcessor
-> overlay per-user
-> response
```

### Flow dla resource cache

```text
HTTP request
-> Descriptor factory
-> ResourceCacheDescriptor
-> CacheRuntime(resolve/refresh)
-> SymfonyResourceCache
-> Redis
-> shared payload
-> CategoryCollectionProvider / MovieItemProvider / SeriesItemProvider
-> overlay per-user
-> response
```

## Kontrakty i odpowiedzialnosci

### `CacheDescriptorInterface`

Kazdy mechanizm cache musi umiec opisac jeden konkretny wpis cache jako descriptor.
Minimalny kontrakt jest celowo maly.

```php
interface CacheDescriptorInterface
{
    public function cacheTtlSeconds(): int;
}
```

To znaczy, ze descriptor odpowiada za:

- identyfikacje jednego wpisu cache,
- dostarczenie TTL,
- przeniesienie wszystkich danych potrzebnych store'owi do zbudowania klucza.

Obecne implementacje:

- `TemplateMatchResult` dla search cache,
- `ResourceCacheDescriptor` dla resource cache.

### `TemplateMatchResult`

Search descriptor przenosi:

- `templateId`,
- `endpointType`,
- `page`,
- `itemsPerPage`,
- `ttlSeconds`,
- `parameters`.

To wystarcza do zbudowania klucza `search_template.{appVersion}.v1...`.

### `ResourceCacheDescriptor`

Resource descriptor przenosi:

- `resourceType`,
- `resourceId`,
- `ttlSeconds`,
- `parameters`,
- flagi i progi hot tracking.

To wystarcza do zbudowania klucza `resource_cache.{appVersion}.v1...` oraz do decyzji, czy zasob moze trafic do hot indexu.

### `CacheStoreInterface`

Store odpowiada tylko za komunikacje z backendem cache.

```php
interface CacheStoreInterface
{
    public function get(CacheDescriptorInterface $descriptor): ?array;

    public function save(CacheDescriptorInterface $descriptor, array $payload): void;
}
```

Store nie powinien znac:

- SQL,
- filtrow search,
- business rules endpointu,
- overlay per-user.

Store powinien znac:

- jak zweryfikowac typ descriptora,
- jak z descriptora zbudowac klucz,
- jak odczytac i zapisac payload z TTL.

Aktualne implementacje:

- `SymfonyProfiledSearchCache`
- `SymfonyResourceCache`

Obie implementacje:

- korzystaja z `CacheItemPoolInterface`,
- buduja klucz przez osobna `*KeyFactory`,
- ustawiaja `expiresAfter($descriptor->cacheTtlSeconds())`.

### `CacheRuntime`

`CacheRuntime` to wspolny silnik `read-through cache`.
Nie zna searchy, resource'ow, schedulerow ani hot resources.
Dostaje tylko:

- store,
- descriptor,
- callback budujacy payload przy miss albo refresh.

```php
final class CacheRuntime
{
    public function resolve(CacheStoreInterface $cacheStore, CacheDescriptorInterface $descriptor, callable $computePayload): CacheRuntimeResult
    {
        $cachedPayload = $cacheStore->get($descriptor);
        if (null !== $cachedPayload) {
            return new CacheRuntimeResult($cachedPayload, true);
        }

        $payload = $computePayload();
        $cacheStore->save($descriptor, $payload);

        return new CacheRuntimeResult($payload, false);
    }

    public function refresh(CacheStoreInterface $cacheStore, CacheDescriptorInterface $descriptor, callable $computePayload): void
    {
        $cacheStore->save($descriptor, $computePayload());
    }
}
```

Najwazniejsze cechy:

- `resolve()` robi odczyt z cache i fallback do callbacka,
- `refresh()` nie probuje czytac z cache, tylko zawsze nadpisuje wpis,
- `CacheRuntime` zwraca tylko shared payload i flage `cacheHit`.

### `CacheRuntimeResult`

To prosty obiekt wynikowy:

```php
final readonly class CacheRuntimeResult
{
    public function __construct(
        public array $payload,
        public bool $cacheHit,
    ) {
    }
}
```

Jego odpowiedzialnosc jest mala, ale wazna:

- przenosi payload,
- rozroznia `hit` od `miss`,
- pozwala warstwom wyzej podjac dodatkowe akcje, np. telemetryczne albo operacyjne.

## Sekwencje hit miss refresh

### `resolve()` przy cache hit

1. store probuje odczytac payload z Redis,
2. wpis istnieje,
3. `CacheRuntime` zwraca payload i `cacheHit = true`,
4. warstwa wyzej dokleja overlay per-user.

### `resolve()` przy cache miss

1. store probuje odczytac payload z Redis,
2. wpis nie istnieje albo nie ma poprawnej tablicy,
3. callback buduje shared payload,
4. store zapisuje payload do Redis z TTL,
5. `CacheRuntime` zwraca payload i `cacheHit = false`,
6. warstwa wyzej dokleja overlay per-user.

### `refresh()`

1. callback zawsze buduje swiezy shared payload,
2. store zawsze nadpisuje wpis w Redis,
3. warstwa wyzej moze potem oznaczyc wpis jako odswiezony, np. dla hot resources.

## Granice odpowiedzialnosci

To jest krytyczne przy dalszej rozbudowie systemu.

### Wspolne w `Application/Cache`

- kontrakt descriptora,
- kontrakt store,
- `read-through` runtime,
- wynik `cacheHit` vs `cacheMiss`.

### Search-specific i niewspolne

- `SearchQueryNormalizer`,
- `SearchCacheTemplateMatcher`,
- `SearchCacheTemplateInterface`,
- `TemplateRefreshPolicy`,
- `TemplateRefreshParameterSourceInterface`,
- scheduler warmupu template'ow,
- logika `match()` i `buildRefreshQueries()`.

### Resource-specific i niewspolne

- `ResourceCacheDescriptor` factory,
- `ResourcePayloadProviderInterface`,
- `HotResourceTrackerInterface`,
- hot index i okno ruchu,
- scheduler dla hot resources.

### Overlay per-user tez nie nalezy do cache core

Przyklady:

- `MovieSearchProcessor` dokleja `playbackProgress`,
- `SeriesSearchProcessor` dokleja `activeEpisode`,
- `MovieItemProvider` dokleja `playbackProgress`,
- `SeriesItemProvider` dokleja `watched`, `playbackProgress` i `activeEpisode`.

To jest swiadoma granica.
Gdyby wrzucic overlay do wspolnego runtime, rdzen cache musialby znac uzytkownika i przestalby byc wspolnym cache shared payload.

## Jak search korzysta z cache core

1. input DTO buduje `MovieSearchCriteria` albo `SeriesSearchCriteria`,
2. `SearchQueryNormalizer` tworzy kanoniczny `SearchQuery`,
3. `SearchCacheTemplateMatcher` probuje dopasowac query do template'u,
4. matcher zwraca `TemplateMatchResult`,
5. `SearchTemplateCacheRuntime` przekazuje descriptor do `CacheRuntime`,
6. `SymfonyProfiledSearchCache` buduje klucz search i rozmawia z Redis,
7. processor dokleja overlay per-user.

Jesli matcher zwroci `null`:

- request nie wchodzi do cache,
- payload jest liczony bezposrednio przez provider shared payload,
- `SearchRuntimeResult` zwraca `cacheable = false`.

## Jak resource korzysta z cache core

1. factory buduje `ResourceCacheDescriptor`,
2. `ResourceCacheRuntime` przekazuje descriptor do `CacheRuntime`,
3. `SymfonyResourceCache` buduje klucz resource i rozmawia z Redis,
4. `ResourcePayloadProviderRegistry` wybiera provider po `resourceType`,
5. provider buduje shared payload przy miss albo refresh,
6. `ResourceCacheRuntime` rejestruje hit w `HotResourceTrackerInterface`,
7. provider endpointu dokleja overlay per-user.

W resource cache dodatkowa warstwa operacyjna to hot tracking:

- po kazdym `resolve()` rejestrowany jest hit,
- po `miss` i po `refresh()` wpis moze zostac oznaczony jako `lastRefreshedAt`.

## Jak dodac nowy mechanizm cache na tym rdzeniu

Przyklad myslenia:

1. Okresl, czy use case jest search-like czy resource-like.
2. Zaprojektuj descriptor implementujacy `CacheDescriptorInterface`.
3. Dodaj store, jesli potrzebny jest nowy sposob generowania klucza.
4. Dodaj provider payloadu przy miss.
5. Podepnij wspolny `CacheRuntime`.
6. Dopiero potem dodaj warstwy specyficzne, np. matcher, scheduler, hot tracking albo overlay.

Minimalny przyklad uzycia:

```php
$result = $cacheRuntime->resolve(
    $cacheStore,
    $descriptor,
    fn (): array => $sharedPayloadProvider->buildSharedPayload($descriptor),
);
```

Pytania kontrolne przed dodaniem nowej abstrakcji do cache core:

- czy logika jest identyczna dla search i resource,
- czy nowa abstrakcja nie wymaga znajomosci filtrow albo hot tracking,
- czy element da sie sensownie przetestowac bez wiedzy o konkretnym typie cache.

Dobre kandydaty:

- wspolny wynik runtime,
- wspolny kontrakt descriptora,
- wspolny kontrakt store,
- wspolna telemetria hit/miss.

Zli kandydaci:

- `SearchQuery`,
- `TemplateRefreshParameterSourceInterface`,
- `HotResourceTrackerInterface`,
- search-specific matcher,
- resource-specific descriptor factory.

## Powiazane dokumenty

- [Cache README](./README.md)
- [Search template cache](./search-template-cache.md)
- [Resource cache](./resource-cache.md)
