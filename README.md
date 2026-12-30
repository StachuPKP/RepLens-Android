# RepLens — Native Android Strength, Body & AI Nutrition Tracker

![Android](https://img.shields.io/badge/Android_8.0%2B_(API_26--35)-3DDC84?style=for-the-badge&logo=android&logoColor=black)
![Kotlin](https://img.shields.io/badge/Kotlin_2.1-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose_M3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Supabase](https://img.shields.io/badge/Supabase_Postgres_%2B_Edge-3ECF8E?style=for-the-badge&logo=supabase&logoColor=black)
![CameraX + ML Kit](https://img.shields.io/badge/CameraX_%2B_ML_Kit-FF6F00?style=for-the-badge&logo=google&logoColor=white)
![GitHub Actions](https://img.shields.io/badge/GitHub_Actions_.apk-2088FF?style=for-the-badge&logo=githubactions&logoColor=white)

**RepLens** to kompletna, prywatna, w 100% **natywna aplikacja na Androida (Kotlin + Jetpack Compose)** z backendem **Supabase**, zaprojektowana w architekturze **Zero-Cost Production (0 zł / mies.)** — bez Expo, bez React Native i bez Node.js.

Łączy ergonomiczny dziennik siłowy (`kg` / `sztabki` / `BW + kg`, **Ghost Data**, haptyczny auto-stoper przerw, zapis offline), inteligentny moduł żywieniowy napędzany **Google Gemini AI** (analiza posiłków ze zdjęć z kompresją `1024px` JPEG, doradca *„Na co masz dziś ochotę?”*, natywny skaner kodów kreskowych **CameraX + ML Kit + Open Food Facts**), kalkulatory składu ciała (**WHtR, US Navy BF%, LBM, FFMI**, 7-dniowa średnia krocząca wagi), **interaktywną 18-strefową Heatmapę Mięśni (Przód + Tył)** oraz **Tygodniowy Raport Trenera AI**.

> **Nota o pochodzeniu projektu:** Niniejsze repozytorium jest pełnym natywnym portem na system Android (Kotlin + Jetpack Compose) aplikacji RepLens pierwotnie stworzonej pod iOS. Oryginalny stan wersji iOS został zachowany w repozytorium pod tagiem/gałęzią `ios-original-backup`.

---

## Stack technologiczny

| Warstwa | Technologia |
| :--- | :--- |
| **Platforma & UI** | Native Android (`minSdk 26`, `targetSdk 35`), **Kotlin 2.1**, **Jetpack Compose (Material 3)**, Edge-to-Edge Dark + Neon Lime (`#09090B` / `#A3E635`) |
| **Nawigacja & Architektura** | Navigation Compose, MVVM (`ViewModel` + Kotlin Coroutines / `StateFlow`) |
| **Wykresy & Heatmapa** | Natywny Compose `Canvas` + Android `Region` hit-testing (interaktywna anatomiczna sylwetka Przód + Tył, wykresy trendu wagi, słupkowe i e1RM) |
| **Kamera, Wizja & Obrazy** | **CameraX** + **Google ML Kit Barcode Scanning** (`EAN-13`, `EAN-8`, `UPC-A`, `UPC-E` + latarka), `FileProvider` + Photo Picker + kompresja `Bitmap` z obsługą EXIF (`1024px`, JPEG `70%`) |
| **Backend, DB, Storage & Auth** | **Supabase** (`supabase-kt` BOM + Ktor 3 `OkHttp` + `kotlinx.serialization`): PostgreSQL 17, Row Level Security (RLS), RPC `get_previous_sets`, Storage bucket `meal-photos` |
| **Bezpieczeństwo & Offline** | **Android Keystore (`EncryptedSharedPreferences` AES256-GCM)** dla sesji Auth + **Jetpack DataStore** dla trwającego treningu i stopera przerw offline |
| **AI & Żywienie** | Supabase Edge Function (`ai-nutrition` w Deno) + **Google Gemini API** (Structured Outputs JSON) + **Open Food Facts API v2** |
| **Build & CI/CD** | Gradle `8.11.1` Wrapper (`./gradlew assembleDebug` bezpośrednio z głównego katalogu) + JUnit 4 + GitHub Actions (`.apk` artifact) |

---

## Główne funkcje aplikacji

### 1. Trening siłowy i szablony
- **Jednostki obciążenia dopasowane do siłowni:** wolne ciężary (`kg`), maszyny/wyciągi bez podziałki (`szt.` z obsługą połówek sztabek np. `6,5`) oraz masa własna z dociążeniem (`BW + kg`).
- **Polska baza 43 ćwiczeń + własne ćwiczenia:** wyszukiwarka, filtry po grupach mięśniowych i jednostkach, notatki o ustawieniu maszyny oraz przypisanie mięśni głównych (waga `1.0`) i pomocniczych (`0.5`).
- **Szablony treningowe + generator 1-Click:** gotowe plany startowe **`Upper A`**, **`Lower A`** oraz **`FBW`**, a także pełny edytor własnych szablonów.
- **Aktywny trening z Ghost Data i auto-stoperem:** podgląd poprzedniej sesji z RPC `get_previous_sets` (dotknięcie lub odhaczenie `✓` automatycznie uzupełnia ciężar/powtórzenia), serie rozgrzewkowe (`W`), RIR, stoper sesji, pływający `ActiveBanner`, auto-stoper przerw (`60 / 90 / 120 / 180s`, `±15s`) z podwójną wibracją oraz automatyczny zapis offline w `DataStore`.

### 2. Dieta, Gemini AI i skaner kodów EAN
- **Bilans dnia:** pasek kalorii oraz paski Białka, Węglowodanów i Tłuszczów z nawigacją po dniach.
- **Analiza posiłków AI (`analyze_meal`):** zdjęcie z aparatu lub galerii (kompresowane lokalnie na telefonie do `<= 1024px` JPEG ~120–180 KB i zapisywane w prywatnym buckecie `meal-photos`) + nadrzędny kontekst tekstowy, ekran weryfikacji ze składnikami i mnożnikiem porcji `0,5x–1,5x`.
- **Doradca „Na co masz dziś ochotę?” (`suggest_meals`):** 3 przepisy wygenerowane pod pozostały budżet makro z uwzględnieniem sprzętu kuchennego (np. Air Fryer), alergii i nielubianych produktów.
- **Natywny skaner CameraX + ML Kit:** błyskawiczne skanowanie kodów `EAN-13 / EAN-8 / UPC` z latarką, pobieranie makro z **Open Food Facts** i przelicznik gramatury (`1 porcja`, `50g–250g`).
- **Ulubione 1-Click & „Z wczoraj”:** szablony ulubionych posiłków oraz kopiowanie pojedynczych dań lub całego poprzedniego dnia.

### 3. Pomiary ciała i analityka
- **Waga i pełne obwody:** szybki wpis dzisiejszej wagi, pomiary talii, szyi, bioder, klatki, bicepsa i uda oraz edycja tygodniowego celu treningów.
- **Wskaźniki składu ciała (zamiast BMI):** wykres masy ciała z **7-dniową średnią kroczącą** i trendem tygodniowym, **WHtR**, **US Navy BF%**, masa beztłuszczowa **LBM** oraz znormalizowane **FFMI**.
- **Eksport kopii zapasowej JSON:** natywne udostępnianie (`Intent.ACTION_SEND` + `FileProvider`) pełnej historii konta do pliku `.json`.
- **Statystyki (`7d` / `30d` / `365d`) i Trener AI:** interaktywna **Heatmapa Mięśni (Przód + Tył)** z rozbiciem na ćwiczenia, ujednolicony tonaż `kg` (uwzględniający masę ciała w ćwiczeniach `BW + kg`), wykres progresji siły **e1RM (wzór Epleya)** / sztabek z rekordem **All-Time PR**, korelacja spożytych kalorii ze zmianą wagi oraz **Tygodniowy Raport Trenera AI** (`weekly_report`) zapisywany w bazie.

---

## Struktura repozytorium

```text
RepLens-Android/
├── .github/
│   ├── ISSUE_TEMPLATE/bug_report.md        # Szablon zgłoszenia błędu Android (API, telefon, Logcat)
│   ├── PULL_REQUEST_TEMPLATE.md            # Szablon Pull Requesta
│   └── workflows/build-android-apk.yml     # CI: testy JUnit + budowanie app-debug.apk
├── app/
│   ├── build.gradle.kts                    # Konfiguracja modułu Android, BuildConfig z local.properties
│   ├── proguard-rules.pro                  # Reguły R8/ProGuard dla Kotlin Serialization, Supabase i Ktor
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml         # Uprawnienia (INTERNET, CAMERA, VIBRATE), FileProvider
│       │   ├── java/com/local/replens/
│       │   │   ├── core/                   # Formatters (PL), Muscles (18 partii), Haptics, ImageCompressor
│       │   │   ├── data/                   # Modele @Serializable, EncryptedSessionManager, DataStore, Supabase, API
│       │   │   ├── domain/                 # BodyMetricsCalculator (WHtR/Navy/FFMI) i AnalyticsEngine (Heatmapa/e1RM)
│       │   │   └── ui/                     # Motyw M3, wykresy Canvas, Heatmapa, ViewModele i wszystkie ekrany Compose
│       │   └── res/                        # Ikony adaptacyjne (mipmap-anydpi-v26), strings.xml, kolory, motywy
│       └── test/java/com/local/replens/    # Testy jednostkowe JUnit 4 (Formatters, BodyMetrics, AnalyticsEngine)
├── gradle/
│   ├── libs.versions.toml                  # Katalog wersji zależności Gradle
│   └── wrapper/                            # Gradle Wrapper 8.11.1
├── supabase/
│   ├── config.toml                         # Konfiguracja Edge Function
│   ├── functions/ai-nutrition/index.ts     # Funkcja Deno: analyze_meal, suggest_meals, weekly_report
│   └── migrations/001_initial_schema.sql   # Kompletny schemat PostgreSQL + GRANT + RLS + Storage + 43 ćwiczenia
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat
└── local.properties.example                # Wzór lokalnej konfiguracji bez sekretów
```

---

## Konfiguracja Supabase

### 1. Schemat bazy danych, RLS i Storage
W panelu **Supabase Dashboard → SQL Editor** wklej i uruchom zawartość pliku [`supabase/migrations/001_initial_schema.sql`](./supabase/migrations/001_initial_schema.sql) (lub użyj `npx supabase db push`).

Skrypt jest w pełni idempotentny i tworzy:
- 11 tabel z kluczami obcymi, indeksami, triggerami oraz jawnymi uprawnieniami `GRANT` pod Supabase Data API,
- **Row Level Security (RLS)** na wszystkich tabelach (`to authenticated` + `(select auth.uid()) = user_id`),
- funkcję RPC `get_previous_sets` (Ghost Data) oraz widok `latest_body_weight` (`security_invoker = true`),
- prywatny bucket Storage **`meal-photos`** z politykami dostępu izolującymi pliki w folderze `{user_id}/`,
- polską bibliotekę startową **43 ćwiczeń siłowych**.

### 2. Funkcja Edge `ai-nutrition` (Google Gemini)
Klucz `GEMINI_API_KEY` jest przechowywany **wyłącznie po stronie serwera** w sekretach Supabase Edge Functions (nigdy nie trafia do pliku `.apk`):

```bash
npx supabase login
npx supabase link --project-ref TWOJ_PROJECT_REF
npx supabase secrets set GEMINI_API_KEY=AIzaSy...TwojKluczZGoogleAIStudio
# Opcjonalnie możesz wymusić konkretny model Gemini:
# npx supabase secrets set GEMINI_MODEL=gemini-2.5-flash-lite
npx supabase functions deploy ai-nutrition --no-verify-jwt
```

---

## Konfiguracja lokalna i budowanie pliku `.apk`

### Wymagania
- **JDK 17** (np. Eclipse Temurin 17 lub JBR z Android Studio)
- **Android SDK** (`compileSdk 35`, `build-tools 35.0.0`)

### 1. Uzupełnienie `local.properties`
Skopiuj plik wzorcowy w głównym katalogu repozytorium:

```bash
cp local.properties.example local.properties
```

Uzupełnij w `local.properties` adres swojego projektu Supabase oraz klucz publiczny (`publishable` lub `anon`) z zakładki **Project Settings → API / Connect** (plik `local.properties` jest ignorowany przez Git):

```properties
sdk.dir=/sciezka/do/Android/Sdk
SUPABASE_URL=https://TWOJ_PROJECT_REF.supabase.co
SUPABASE_PUBLISHABLE_KEY=sb_publishable_TWOJ_KLUCZ_PUBLICZNY
```

> **Bezpieczeństwo:** Nigdy nie wpisuj do `local.properties` klucza `service_role` / `secret` ani `GEMINI_API_KEY`.

### 2. Testy jednostkowe i kompilacja Debug `.apk`
Z głównego katalogu repozytorium uruchom:

```bash
# Linux / macOS:
./gradlew testDebugUnitTest assembleDebug

# Windows (PowerShell / CMD):
.\gradlew.bat testDebugUnitTest assembleDebug
```

Gotowy plik instalacyjny `.apk` znajdziesz pod ścieżką:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### 3. Instalacja `.apk` na telefonie z Androidem
- **Przez USB (`adb`):** włącz *Debugowanie USB* w opcjach programistycznych telefonu i wykonaj:
  ```bash
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```
- **Bezpośrednio na telefonie:** prześlij plik `app-debug.apk` na telefon (np. kablem USB, przez Quick Share / Dysk) i otwórz go w menedżerze plików, zezwalając na instalację.

---

## Budowanie i podpisywanie wersji Release `.apk`

Aby zbudować zoptymalizowany (R8/ProGuard) i podpisany własnym kluczem plik `app-release.apk`:

1. **Wygeneruj prywatny klucz `keystore` (jednorazowo, poza repozytorium lub w pliku ignorowanym przez `.gitignore`):**
   ```bash
   keytool -genkeypair -v \
     -keystore replens-release.jks \
     -keyalg RSA -keysize 2048 -validity 10000 \
     -alias replens
   ```
2. **Zbuduj niepodpisany pakiet release:**
   ```bash
   ./gradlew assembleRelease
   ```
3. **Wyrównaj (`zipalign`) i podpisz pakiet narzędziem `apksigner` z Android SDK Build-Tools:**
   ```bash
   zipalign -v -p 4 \
     app/build/outputs/apk/release/app-release-unsigned.apk \
     app/build/outputs/apk/release/app-release-aligned.apk

   apksigner sign \
     --ks replens-release.jks \
     --ks-key-alias replens \
     --out app/build/outputs/apk/release/RepLens-release.apk \
     app/build/outputs/apk/release/app-release-aligned.apk

   apksigner verify --verbose app/build/outputs/apk/release/RepLens-release.apk
   ```

---

## Licencja

Projekt udostępniany na licencji **MIT** — szczegóły w pliku [LICENSE](./LICENSE).
