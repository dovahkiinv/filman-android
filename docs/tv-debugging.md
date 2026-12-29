# Debugowanie aplikacji Android TV

Aplikacja TV (`com.filman.player.tv`) da się uruchomić i diagnozować **bez fizycznego telewizora**.

## 1. Emulator TV w Android Studio (zalecane)

1. **Device Manager** → zakładka **TV** → wybierz obraz systemu:
   - *Android TV* (bez Google Play Services) — najbliższy testowi „TV bez GMS”,
   - *Google TV* (z Play Services) — bliższy testowi „TV z GMS”.
2. **Create Device** → wybierz profil (np. *TV 1080p*) → **Finish** → **Play**.
3. Zainstaluj APK:
   ```bash
   adb install -r artifacts/filman-tv-debug.apk
   # albo z katalogu projektu:
   ./gradlew :tv:installDebug
   ```
4. Emulator musi mieć launcher **LEANBACK** — aplikacja deklaruje:
   ```xml
   <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
   <uses-feature android:name="android.software.leanback" android:required="false" />
   ```

Emulator daje pełny `logcat`, więc każdy crash da się zdiagnozować bez TV.

## 2. Bezprzewodowy ADB do fizycznego TV (gdy TV jest w sieci, a Ty nie)

Telewizor musi być w tej samej sieci co komputer, ale **nie musisz być przy nim**:

```bash
# TV: Ustawienia -> O dewajlerze -> Debugowanie bezprzewodowe -> parowanie kodem
adb pair <IP-TV>:<port-parowania>
adb connect <IP-TV>:5555
adb shell am start -n com.filman.player.tv/.MainActivity
adb logcat -b crash -d        # ostatnie crashe
adb logcat | grep -i "filman\|AndroidRuntime"
```

## 3. Logcat — co wyciągnąć po crashu

```bash
adb logcat -b crash -d > crash.txt          # tylko crash buffer
adb logcat -d -v threadtime > full.txt      # cały log (duży)
adb bugreport tv-bugreport.zip              # wszystko (może być duży)
```

W logu szukaj:
```
AndroidRuntime: FATAL EXCEPTION: main
    at com.filman.player.tv...   <- pierwsza linia z `at com.filman` jest najważniejsza
```

## 4. Wbudowany ekran awarii

Aplikacja TV ma własny **ekran awarii**: `UncaughtExceptionHandler` zapisuje stack trace
i pokazuje go na ekranie (przyciski *Uruchom ponownie* / *Zamknij aplikację*).
Trace jest też zapisywany w SharedPreferences i pokazywany przy kolejnym uruchomieniu,
nawet jeśli błąd ubije proces zanim ekran awarii zdąży się otworzyć.

Kod: `tv/src/main/java/com/filman/player/tv/ui/crash/`.

## 5. APK z CI vs APK z Android Studio

| | Android Studio (lokalnie) | GitHub Actions (CI) |
|---|---|---|
| Wariant | `debug` | `debug` |
| Kod / zachowanie | identyczny | identyczny |
| Klucz podpisu | Twój `~/.android/debug.keystore` | tymczasowy, generowany na runnerze |
| R8 / minifikacja | wyłączona (`isMinifyEnabled = false`) | wyłączona |

**Jedyna praktyczna różnica to podpis** — APK z CI nie zainstaluje się *over* aplikacji
podpisanej Twoim kluczem (trzeba odinstalować), bo `applicationId` jest ten sam
(`com.filman.player.tv`).

Żeby APK z CI były zamienne z lokalnymi, potrzebne jest:
- `keystore.properties` w sekretach CI (`FILMAN_KEYSTORE_*`),
- podpisanie wariantu `release` tym samym kluczem,
- włączenie R8 (wymaga keep-rules dla `kotlinx.serialization`, Retrofit, Hilt, Media3/Cast).

## 6. Tryb testowy: nie wyrzucaj prawdziwego TV z sesji

Backend trzyma **maksymalnie 1 aktywną sesję `tv` i 1 aktywną sesję `app`** na konto.
Logowanie aplikacji TV (także przez kod parowania) **zawsze zajmuje slot `tv`** i natychmiast
wylogowuje poprzednie urządzenie z tego slotu. Test na emulatorze więc wyrzuciłby
prawdziwy telewizor.

Dlatego na ekranie logowania TV jest przełącznik **„Tryb testowy: nie zajmuj slotu TV”**:

- **domyślnie włączony na emulatorze/AVD** (rozpoznawany po `Build.FINGERPRINT`, `MODEL`,
  `PRODUCT`, `HARDWARE`, `BRAND` — wzorce `generic`, `emulator`, `sdk_gphone`, `sdk_x86`,
  `cutf`, `ranchu`, `goldfish`, `vbox`, `genymotion`),
- logowanie hasłem wtedy wysyła `deviceType = mobile` i wchodzi w slot `app`
  (prawdziwy TV zostaje zalogowany),
- **parowanie kodem jest w trybie testowym ukryte**, bo z definicji zajmuje slot `tv`,
- na prawdziwym telewizorze przełącznik jest domyślnie wyłączony — TV loguje się
  do slotu `tv` i wyrzuca poprzednie urządzenie z tego slotu (to jest poprawne),
- preferencja jest trwała (`SharedPreferences`), więc emulator pamięta wybór.

Uwaga: tryb testowy wchodzi w slot `app`, więc może wyrzucić aplikację mobilną
zainstalowaną na tym samym koncie.

### Zdalnie zakończona sesja

Jeżeli backend odpowie `401` z `reason: device_revoked` albo `device_not_found`
(urządzenie odwołane albo slot przejęty przez inne urządzenie), aplikacja:

1. usuwa tokeny i zapamiętuje **trwały powód** zdalnego wylogowania,
2. pokazuje banner „Twoje logowanie zostało zakończone, bo na to samo konto zalogowano
   się na innym urządzeniu” — także przy kolejnym otwarciu aplikacji.

## 7. Różnice emulator vs fizyczny TV (crash może się nie powtórzyć)

| Obszar | Emulator | Fizyczny TV |
|---|---|---|
| Google Play Services | zależy od obrazu (Android TV = brak, Google TV = są) | często **brak** (Android TV bez GMS) |
| Wersja Androida | API 30–35 | np. Android 9/10/11 na starszych TV |
| Kodeki wideo | standardowe x86 | dekodery producenta (Realtek/MediaTek/AMlogic) |
| DNS / sieć | standardowa | TV bywa za NAT, bez IPv6, z własnym DNS |
| Ekran / fokus | 1080p, idealne DPI | 720p/4K, inne odległości i DPI |

Najczęstsze różnice, które potrafią zmienić zachowanie:
1. **Play Services** — `CastPlayer` w `core/di/PlayerModule.kt` pada bez GMS i wraca do ExoPlayera
   (obsłużone przez `runCatching`), ale ścieżka kodu jest inna niż na TV z GMS.
2. **Wersja Androida** — `targetSdk = 36`, `minSdk = 23`; zachowanie `enableEdgeToEdge`,
   per-app locales i `registerDefaultNetworkCallback` różni się między API 23–25 a 26+.
3. **Kodeki** — Media3/ExoPlayer na emulatorze dekoduje inaczej niż sprzętowy TV.

## 8. „Odtwórz od nowa” a zapisany postęp w API

Przycisk **„Odtwórz od nowa”** (na ekranie szczegółów i w odtwarzaczu, mobile + TV)
startuje materiał od zera, ale **nie kasuje postępu zapisanego w API**:

- pozycja zapisana w API jest chroniona (`PlaybackProgressWriteGuard`) i zapis pozycji
  jest wstrzymany, dopóki użytkownik jej nie przekroczy,
- ochrona dotyczy tylko pozycji odtwarzania — oznaczenie „obejrzane” (próg 95%)
  jest od niej niezależne,
- po przekroczeniu zapisanej pozycji ochrona jest zdejmowana i zapis wraca do normy,
- zwykłe wznowienie odtwarzacza czy wyjście z niego czyści ochronę.

Dzięki temu test „odtwórz od nowa” nie zepsuje sobie postępu w aplikacji mobilnej
ani na drugim urządzeniu.
