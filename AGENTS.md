# Agent Instructions for FleX

## Task Delegation Strategy

Für komplexe Aufgaben wird folgende Strategie verwendet:

### 1️⃣ Komplexe Tasks (Planung & Review)
**Wann:** Komplexe Probleme, Architektur-Entscheidungen, Code-Review
- Codebase analysieren
- Implementierungs-Plan erstellen mit gezielter Aufteilung für mehrere Subagents
- Aufgaben in klar abgegrenzte, delegierbare Arbeitspakete schneiden (z. B. Recherche, Domain/Model, Data/Room, UI/Compose, Tests)
- Teilaufgaben an spezialisierte Subagents delegieren
- Ergebnisse reviewen, integrieren und korrigieren

### 2️⃣ Mittlere Tasks (Implementierung mittlerer Komplexität)
**Wann:** Klare Anforderungen, mehrere zusammenhängende Änderungen, >10 Zeilen Code
- Kann als eigenständiger Subagent-Task delegiert werden
- UI-Komponenten erweitern
- Repository/DAO Änderungen
- Use Cases implementieren
- Tests schreiben

### 3️⃣ Einfache Tasks
**Wann:** Trivial, klar abgegrenzt, <10 Zeilen Code
- Einzelne Felder hinzufügen
- Simple Bug-Fixes
- Textänderungen
- Dependency-Updates
- Triviales Refactoring

## Workflow

### 1. Plan erstellen
- Bei komplexen Aufgaben immer erst einen Plan (`/plan`) erstellen, bevor Code geschrieben wird.
- **Subagent-Aufteilung:** Die Planung muss Aufgaben explizit in Teilaufgaben für mehrere Subagents aufteilen (mit klarem Scope, Schnittstellen und Akzeptanzkriterien), damit diese gezielt und effizient delegiert werden können.

### 2. Implementierung
- TDD: Tests zuerst schreiben, dann implementieren
- Arbeitspakete an Subagents delegieren
- Code-Review nach größeren Änderungen

### 3. Git & Commit
- **Keine automatischen Commits!** Es werden **keine** Commits mehr automatisch erstellt.
- `git commit` wird **nur** ausgeführt, wenn der User ausdrücklich anweist, jetzt einen Commit zu erstellen (z. B. "erstelle jetzt einen commit").
- Wenn ein Commit vom User beauftragt wurde:
  - Conventional Commits verwenden (siehe unten)
  - `git add` + `git commit` ausführen
- `git push` → **niemals ausführen** – der User pusht immer selbst

### 4. Verifikation
- Detekt: `./gradlew detekt --no-daemon`
- Unit Tests & Wall-Clock-Checks: `./gradlew testDebugUnitTest checkTestWallClock checkMainWallClock --no-daemon`
- Android Tests kompilieren: `./gradlew compileDebugAndroidTestKotlin`
- Debug Build: `./gradlew assembleDebug`

## Projektspezifisch

### Tech Stack
- **Language:** Kotlin 2.4.21
- **UI:** Jetpack Compose + Material 3
- **Architecture:** MVVM + Clean Architecture
- **Database:** Room 2.8.5
- **DI:** Hilt 2.60.1
- **Build:** Gradle 9.9.3, AGP 9.5.3, `compileSdk` 37.1 (`minorApiLevel = 1`)
- **Version Catalog:** `gradle/libs.versions.toml`

### Key Patterns
- **UI Layer:** `*Screen.kt` (Composables) + `*ViewModel.kt` (StateFlow, Hilt)
- **Domain Layer:** `model/` (data classes) + `usecase/` (Injected, call-only)
- **Data Layer:** `entity/` (Room) → `repository/` (impl + mapping)
- **DI:** `di/AppModule.kt` mit Migrations + Singletons

### Build & Release
- Debug: `./gradlew assembleDebug`
- Release: `./gradlew assembleRelease` (signiert mit Keystore)
- PR-Check (`.github/workflows/pr-check.yml`): Unit Tests und Debug-Build
- Build-Workflow (`.github/workflows/build.yml`): path-gefilterter Push zu `main`, Detekt, Unit Tests + Wall-Clock-Checks und Release-APK als Artifact
- GitHub Release (`.github/workflows/release.yml`): nur bei `v*`-Tag oder manuellem Workflow-Start

### Beta-Releases

Beta-Updates sind in der App opt-in (Einstellungen → Info → Beta-Updates, gespeichert in `BetaPreferences`). Es gibt keinen separaten Beta-Branch; Beta-Versionen werden von `main` getaggt.

1. In `app/build.gradle.kts`:
   - `versionName` auf eine SemVer-Prerelease setzen, z. B. `2.0.4-beta.1`
   - `versionCode` monoton erhöhen und **größer als die aktuelle stabile Version** setzen (z. B. stabil `25` → Beta `26`)
2. Änderungen committen.
3. Tag erstellen und pushen – **der User pusht, Agents führen niemals `git push` aus**:
   ```bash
   git tag v2.0.4-beta.1
   git push origin v2.0.4-beta.1
   ```
4. Der Release-Workflow erkennt `-beta` im Versionsnamen oder Tag und erstellt ein GitHub-Prerelease. Im Gist-Manifest (`version.json`) wird **nur der `beta`-Block** ersetzt; der stabile Kanal bleibt unverändert.
5. Ein reguläres Release entfernt den Beta-Eintrag automatisch, sobald dessen `versionCode` nicht mehr größer als der stabile ist.

Wichtig:
- `UpdateChecker` bietet nur Versionen mit höherer `versionCode` an. Eine zu niedrige Beta-`versionCode` wird nie ausgeliefert.
- `UpdateChecker` akzeptiert im Release ausschließlich `downloadUrl`-Werte mit Präfix `https://github.com/alxndrbauer/FleX/` (`http://127.0.0.1:` / `http://localhost:` nur in Debug-Builds).
- Bei aktivem Beta-Opt-in gewinnt die höchste `versionCode`; eine neuere stabile Version hat Vorrang vor einer älteren Beta.
- `app/src/main/assets/changelog.md` wird in CI von git-cliff aus Conventional Commits erzeugt und nicht manuell gepflegt.
- Lokaler Test des Update-Flows:
  ```bash
  python3 -m http.server 8080 --directory /tmp/flex-manifest
  adb reverse tcp:8080 tcp:8080
  ./gradlew assembleDebug -PflexUpdateManifestUrl=http://127.0.0.1:8080/version.json
  ```

### Important Files
- `gradle/libs.versions.toml` - Version Catalog (alle Dependency-Versionen zentral)
- `app/build.gradle.kts` - App-Dependencies, Signing Config
- `app/src/main/java/com/flex/data/local/FlexDatabase.kt` - DB-Version & Migrations
- `.github/workflows/build.yml` - Release Workflow
- `.github/workflows/pr-check.yml` - PR Validation
- `.github/dependabot.yml` - Auto-Updates (monthly)
- `gradle.properties` - Headless Mode für KSP

## Commit-Konvention

Format:
```
<type>(<scope>): <subject>

<description>
```

**Types:** `feat`, `fix`, `refactor`, `chore`, `ci`, `docs`
**Scopes:** `domain`, `data`, `ui`, `deps`, `build`, `ci`, `test`

Beispiele:
```
feat(domain): Add workDays per week to WorkTimeRule

Allows configuring which weekdays count as working days.
4-day weeks (e.g. Mon–Thu) are now supported.
```

```
fix(ui): Delete button now appears in month view dialog
```

## Regeln

✅ **DO**
- Komplexe Tasks in Subtasks aufteilen und für mehrere Subagents strukturieren
- TDD: Tests vor der Implementierung schreiben
- Tests für neue Features schreiben
- **Tests lesen nie die Systemuhr.** Datum/Uhrzeit kommen aus `fixedClock()` bzw. `TestDates` (`app/src/test/java/com/flex/support/TestClock.kt`); Produktionsklassen bekommen einen injizierten `java.time.Clock`. `./gradlew checkTestWallClock` erzwingt das.
- Code-Review nach größeren Änderungen
- Descriptive Commit Messages (Conventional Commits) – *nur wenn vom User ausdrücklich beauftragt*
- Gradle Tasks dürfen ohne Nachfragen ausgeführt werden
- **Niemals `git push` ausführen** – der User pusht immer selbst
- Bei neuen Room-Feldern: immer Migration hinzufügen + DB-Version erhöhen
- Bei Konstruktor-Änderungen: alle Aufrufe in androidTest prüfen
- **Gradle-Wrapper-Updates:** Nach `./gradlew wrapper --gradle-version <version>` immer ein zweites `./gradlew wrapper --no-daemon` ausführen, damit auch `gradle/wrapper/gradle-wrapper.jar` auf die neue Version aktualisiert wird.
- **Detekt Baseline & `@OptIn`:** Kein `@OptIn(...)` direkt an `@Composable`-Funktionen setzen, die in `config/detekt/baseline.xml` stehen (ändert die Signatur für das Baseline-Matching); stattdessen `@file:OptIn(...)` verwenden.
- **Material 3 / Compose (BOM 2026.11.01+) & Test-Warnungen:**
  - `ListItem` mit trailing `content`-Lambda statt `headlineContent = { ... }` verwenden.
  - `rememberBottomSheetState(initialValue = SheetValue.Hidden, ...)` statt `rememberModalBottomSheetState(...)`.
  - `rememberSliderState(...)` + `Slider(state = ...)` statt `Slider(value = ...)`.
  - In `androidTest/` `androidx.compose.ui.test.junit4.v2.createComposeRule` verwenden.
  - In Unit Tests typisierte `slot<...>()` (MockK) bzw. `invocation.getArgument<T>(...)` (Mockito) statt `as`-Casts nutzen.

❌ **DON'T**
- Automatische Commits erstellen (`git commit` ist verboten, außer der User verlangt ausdrücklich die Erstellung eines Commits)
- Force-Push zu main
- Unsigned Releases pushen
- `.env`, `*.jks`, `local.properties` committen
- Deprecation-Warnungen ignorieren (fix oder dokumentieren)
- Multiple simultane Builds (concurrency aktiv)

## Debugging

### Build-Fehler
- Headless-Mode: `JAVA_TOOL_OPTIONS=-Djava.awt.headless=true`
- Gradle Cache: `rm -rf .gradle`
- Android SDK: `ANDROID_HOME=/Users/abauer/Library/Android/sdk`

### Runtime-Fehler
- Room Migrations: `FlexDatabase.kt` – Version prüfen, alle Migrations registriert?
- Hilt: Alle Custom Classes müssen `@Inject` oder im `AppModule` sein
- Compose: `@Composable` und State-Management prüfen
- Android Tests: Konstruktor-Änderungen in `androidTest/` nachziehen


## Kontakt & Fragen

Bei Fragen zur Architektur oder unklaren Anforderungen → **Plan schreiben** vor Implementierung (`/plan`)!
