# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

---

## REGRA OBRIGATÓRIA — nenhuma versão sai sem os dois scripts

Sempre que for **gerar uma nova versão do app** (bump de `versionCode`/`versionName`,
`bundleRelease`/`assembleRelease`, ou qualquer build destinado à Play Store), os dois
scripts abaixo **devem ser executados e passar**, nesta ordem, antes de entregar o
artefato ou dizer que está pronto:

```bash
# 1. Obrigatório — testes, versão, assinatura e AAB conferido
sh scripts/pre-release-check.sh --bundle

# 2. Obrigatório — valida a UI de ponta a ponta NA BUILD DE RELEASE (R8) (precisa de um emulador rodando)
powershell -File scripts/smoke-test-emulator.ps1 -Release
```

> O release roda com R8 (`isMinifyEnabled`/`isShrinkResources`): classe removida ou renomeada
> só quebra na build de release. Por isso, ao gerar versão, o smoke test vale com `-Release`.
> Sem a flag ele testa o debug, que serve para o dia a dia, mas não vale para liberar versão.

Regras de execução:

- **Não entregue o AAB/APK antes dos dois terminarem verdes.** Se qualquer verificação
  falhar, corrija a causa e rode de novo — nunca contorne o script nem publique assim
  mesmo.
- **Não vale substituir por inspeção manual, "olhei o código" ou teste via IA.** O ponto
  dos scripts é justamente não depender disso.
- Se o smoke test não puder rodar (nenhum emulador disponível e o usuário não quer subir
  um), **diga isso explicitamente ao entregar** — "o smoke test de UI não rodou porque
  não havia emulador" — em vez de omitir. Nunca dê a etapa como feita sem ter rodado.
- Ao relatar, informe o resultado real de cada script (nº de testes, verificações que
  passaram). Não afirme que passaram sem ter visto a saída.

Detalhes do que cada script cobre estão em [Antes de subir na Play Store](#antes-de-subir-na-play-store).

---

## Build

This project uses the Gradle wrapper. If JDK is not in PATH, point `JAVA_HOME` to the JBR bundled with Android Studio before running:

```bash
# Linux/macOS
export JAVA_HOME="/path/to/android-studio/jbr"
./gradlew :app:assembleDebug --console=plain --no-daemon

# Windows (PowerShell)
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug --console=plain --no-daemon
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

> `gradle.properties` contains `kotlin.compiler.execution.strategy=in-process` — do not remove it; it works around Kotlin daemon connectivity issues on some machines.

### Install and run on emulator

```bash
./gradlew :app:installDebug --console=plain --no-daemon

# Wake emulator before screenshotting (display may be in Doze — screenshots come back black)
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell am start -W -n com.dollarblock/.MainActivity
```

**Screenshots** — do NOT redirect with `>` in PowerShell (corrupts PNG):
```bash
adb shell screencap -p /sdcard/s.png
adb pull /sdcard/s.png local.png
```

**Accessibility service** (required for blocking to work):
```bash
adb shell settings put secure enabled_accessibility_services \
  com.dollarblock/com.dollarblock.service.accessibility.DollarBlockAccessibilityService
adb shell settings put secure accessibility_enabled 1
```
Run these after the app is installed and registered; re-run if the value reverts to `null`.

**UI interaction via adb:**
- Find composable bounds: `adb shell uiautomator dump /sdcard/ui.xml` then pull and parse `text="..." bounds="[x1,y1][x2,y2]"`.
- Open an app without knowing the Activity: `adb shell monkey -p <pkg> -c android.intent.category.LAUNCHER 1`.
- After `am start` on a freshly built Home, Flows (apps/blocked/events) take ~2–4 s to emit — wait before taking validation screenshots.

### Testar o R8 num celular real sem perder dados

O build type `minified` é o release (R8, `BuildConfig.DEBUG = false`) assinado com a chave de
**debug**: instala por cima do app de debug sem `pm clear` nem desinstalar.

```bash
./gradlew :app:assembleMinified --console=plain --no-daemon
adb -s <serial> install -r app/build/outputs/apk/minified/app-minified.apk
```

> Nunca rode o smoke test num celular real: ele apaga os dados do app (o script recusa
> serial que não seja `emulator-*`). Em Samsung, `am force-stop com.dollarblock` desliga o
> serviço de acessibilidade — reabra o app com `am start`, sem force-stop.

### Run tests

```bash
./gradlew :app:testDebugUnitTest --console=plain --no-daemon
```

### Antes de subir na Play Store

> **Obrigatório** ao gerar qualquer versão — ver [a regra no topo deste arquivo](#regra-obrigatória--nenhuma-versão-sai-sem-os-dois-scripts).

Um comando roda tudo o que precisa estar verde — testes unitários, versão, assinatura
e (opcional) o AAB — sem emulador e sem teste manual:

```bash
sh scripts/pre-release-check.sh            # testes + checagens (~15 s)
sh scripts/pre-release-check.sh --bundle   # + AAB assinado e verificado
```

Falha com status != 0 em: teste quebrado, `versionName` já publicado (compara com a
última tag `v*`), chaves de assinatura ausentes, `local.properties` versionado por engano,
ou AAB gerado sem assinatura.

**Smoke test de UI** (~4 min, precisa de um emulador rodando; obrigatório ao gerar
versão, opcional durante o desenvolvimento) — instala o app,
configura um limite, estoura o limite e valida a tela de bloqueio, a saída de cortesia
(E17) e o extrato, tudo por `adb`:

```bash
powershell -File scripts/smoke-test-emulator.ps1            # debug (dia a dia)
powershell -File scripts/smoke-test-emulator.ps1 -Release   # release com R8 — o que vale para gerar versão
```

> No emulador não existe Play Store, então o Billing nunca fica pronto — é exatamente o
> cenário de falha que o E17 cobre, o que torna o emulador o melhor lugar para testar a
> cortesia. O script religa o serviço de acessibilidade após o `pm clear`: sem isso o
> Android o marca como *crashed service* e o bloqueio nunca dispara.

---

## Architecture

Single Gradle module (`:app`) with Clean Architecture packages. Dependency rule: `feature/service` → `domain` ← `data`. The `domain` package has no Android or Room imports.

### Key packages

| Package | Role |
|---|---|
| `core/designsystem` | DollarBlock theme, color tokens, typography, shared Compose components |
| `core/navigation` | `DollarBlockNavHost`, `DollarBlockBottomBar`, `TopLevelDestination` routes |
| `domain/model` | Pure Kotlin data models (`RecentEvent`, `MonitoredAppUsage`) |
| `domain/repository` | Repository interfaces (`EventsRepository`, `MonitoredAppRepository`) |
| `data/local/db` | Room: `DollarBlockDatabase`, DAOs, `@Entity` classes |
| `data/local/prefs` | `BlockPreferences` (blocked-app set + unlock windows) and `OnboardingPreferences` (onboarding-completed flag) — both DataStore |
| `data/permissions` | `PermissionsProvider` — checks + builds intents for the 4 permissions (Usage Access, Accessibility, Overlay, Notifications) |
| `data/repository` | Repository implementations injected via Hilt modules in `di/` |
| `data/usage` | `UsageStatsProvider` wrapping `UsageStatsManager` |
| `data/apps` | `InstalledAppsProvider` wrapping `PackageManager` |
| `service/accessibility` | `DollarBlockAccessibilityService` — detects foreground app, fires blocking |
| `service/monitoring` | `UsageSyncWorker` + `UsageSyncScheduler` — periodic usage sync via WorkManager |
| `feature/onboarding` | `OnboardingScreen` (concept pager + guided permission requests) + `OnboardingViewModel` |
| `feature/blocking` | `BlockActivity` (blocking UI) + `payment/` (Google Pay + Stripe charge via AWS backend) |
| `feature/home` | Dashboard: Daily Score, Time Saved, Active Limits, Recent Events |
| `feature/apps` | App list with monitoring toggle, limit config, usage bar |
| `feature/statistics` | Extrato (E24): calendar of days colored by outcome (`StatementCalendar`, pure + tested), period chips Semana/Mês/Tudo, day sheet; reuses Home visuals from `core/designsystem/components/HomeStyle.kt` |
| `feature/profile` | Real permission status + today's stats header; `HistoryScreen` (full block/unlock timeline) on a nested `HISTORY_ROUTE` |

### Blocking mechanism (ADR-001)

`UsageStatsManager` measures daily usage; `DollarBlockAccessibilityService` detects the foreground app in real time and calls `startActivity(BlockActivity)` when a limit is reached. To survive the target app's cold-start re-raise (~40 ms), the service re-asserts the block on every `TYPE_WINDOW_STATE_CHANGED` event with an additional delayed re-assertion (~500 ms). Debounce only the *registration* of the event, not the launch.

### Payment (E16 — Google Play Billing; E9 Stripe path kept but disabled)

Since E16 the day pass is charged through the **Google Play Billing Library** (consumable
product `day_pass`, billing-ktx 8.0.0) — required by the Play Payments Policy for in-app
feature unlocks (see `docs/specs/E16-compliance-play-store-pagamentos.md`).
`PaymentConfig.PROVIDER` selects the provider: `PLAY_BILLING` (active) or
`STRIPE_GOOGLE_PAY` (the whole E9 flow below, kept compilable for reuse but never executed).
`PlayBillingManager` handles connection, product/price loading, purchase launch and
consumption; unlock is granted only on `PURCHASED`. The Play Console product must exist
with ID `day_pass` and its price kept in sync with `GooglePayConfig.DEFAULT_PRICE`.

The disabled E9 flow: `feature/blocking/payment/` wires a **real Stripe charge through an AWS backend**, in Stripe *test* mode:
- `GooglePayConfig.kt` — `ENVIRONMENT_TEST`, gateway `"stripe"` with a `pk_test_` publishable key. `PRICE = "1.00"` BRL (**day pass** — E11); the amount actually charged is fixed in the `unlock-charge` Lambda and must be kept in sync.
- `BlockActivity.handlePaymentData` extracts the Google Pay token, isolates the Stripe token `id` via `StripeToken.extractId`, and calls `PaymentApiClient.charge()` → `POST /unlock-charge` (live API Gateway + Lambda + Stripe). Unlock is granted **only** on `status == "succeeded"`; idempotency via a per-request UUID.
- On success, `BlockPreferences.grantUnlockForToday(pkg)` frees the app until **local midnight** (wall-clock `unlockUntilMs`; at most one payment per app per day by construction); the unlock is logged through `EventsRepository.recordUnlock`.
- A debug-only "Simulate payment" fallback bypasses the charge.
- Brand voice (E11): deadpan "time-bank manager" tone — conta/fatura/extrato/recibos vocabulary (the running "conta" — EN "tab" — replaced "taxímetro": nothing taxi-related); see MANIFESTO.md "Como falamos" before writing any user-facing string.

Production (`pk_live_`/`sk_live_`, `ENVIRONMENT_PRODUCTION`, merchantId, key out of source) is not yet activated. See `docs/PAYMENTS_SETUP.md` and `docs/BACKEND_STRIPE.md`.

### Room schema

`DollarBlockDatabase` is at **version 5** (`MonitoredAppEntity` gained `createdAt` in v2, `usageBaselineMillis` was added in v2 and dropped again in v4 — usage is always 100% of the device's raw `UsageStatsManager`/`UsageEvents` measurement, no DollarBlock-side baseline/adjustment; v5 added the `ledger_events` ledger, E28). Schemas are exported to `app/schemas/` — a new version needs a migration plus a case in `DatabaseMigrationTest`.

| Entity | PK | Notes |
|---|---|---|
| `MonitoredAppEntity` | `packageName` | App name + monitoring flag + `dailyLimitMinutes?` + `createdAt` |
| `DailyUsageEntity` | `id` | Unique index on `(packageName, epochDay)` |
| `BlockEventEntity` | `id` | One row per blocking trigger |
| `UnlockEventEntity` | `id` | FK to `BlockEvent`; holds `penaltyAmount` (simulated) + `unlockUntil` |
| `LedgerEventEntity` | `id` | **Append-only** ledger (E28): every config change and block-screen decision. Never UPDATE/DELETE. Read through `ConfigTimeline`/`AppConfigHistory` (domain/ledger) — e.g. the Statement judges each day by *that day's* limit |

**Ledger rule (E28):** any new user-facing setting that changes how the past is judged (limits, monitoring, price inputs) must record a `LedgerEvent` via `LedgerRepository` in the same write path. The DB (only the DB) is in Android Auto Backup, client-side encrypted; "Apagar meus dados" (`UserDataEraser`) is the user-facing reset.

### Usage metrics (E22)

`core/analytics` is the only place that talks to Firebase. Log through `Analytics.log(AnalyticsEvent…)`;
`AnalyticsEvent` is closed on purpose (enums/booleans/buckets) — never add a free-text parameter, app
name, minutes, limit or salary. Ledger events become metrics in `analyticsEventFor`, so a new
`LedgerType` must decide there. `service/` must not import `core.analytics` (enforced by
`pre-release-check.sh`). Collection is on by default only after the notice was shown
(`AnalyticsConsent`), and can be turned off in Profile. Debug builds only log to logcat
(`DollarBlockMetrics`). `app/google-services.json` is gitignored: download it from the Firebase
project `dollarblock-app`; without it the app builds but sends nothing.

### Hilt modules

Split **per feature** in `di/` to minimize merge conflicts between parallel devs (see `docs/MERGE_HOTSPOTS.md`): `DatabaseModule` provides only the `DollarBlockDatabase`; `EventsModule` provides `EventDao` + binds `EventsRepository`; `MonitoredAppModule` provides `MonitoredAppDao`/`DailyUsageDao` + binds `MonitoredAppRepository`. Add a new feature's DI in its own module file — don't edit another feature's module.

### Navigation (tabs pager + per-feature sub-screens)

The four top-level tabs (`TopLevelDestination`: Home, Apps, Statement, Profile) live in a
`HorizontalPager` inside a single NavHost destination, `TABS_ROUTE`, so the user can **swipe
left/right between tabs** as well as tap the bottom bar. The `PagerState` is hoisted in
`MainActivity.MainTabs` and shared by `DollarBlockNavHost` and `DollarBlockBottomBar`; switch
tabs from code with `pagerState.goToTab(TopLevelDestination.X)` (adjacent tabs animate; farther
ones jump next to the target first so the tabs in between aren't composed). Back on a non-Home
tab returns to Home. Each feature keeps its route constant in `feature/<name>/<Name>Navigation.kt`
(`HOME_ROUTE`…, used as the page key). Tab ViewModels are scoped to the `TABS_ROUTE` entry and
survive tab switches. Adding a tab means adding it to `TopLevelDestination` and to the `when` in
`DollarBlockNavHost`. Non-top-level (detail) screens stay regular NavHost destinations registered
by a feature extension, e.g. `historyScreen(onBack)` on `HISTORY_ROUTE`, opened from Profile; the
bottom bar doesn't highlight while there and tapping a tab pops back to the pager.

### Parallel-dev workflow

Two devs work in parallel. `CONTRIBUTING.md` defines the workflow (feature-vertical ownership, rebase-before-PR, shared-file etiquette); `.github/CODEOWNERS` maps owners; `docs/MERGE_HOTSPOTS.md` lists conflict-prone files and anti-conflict techniques. A versioned `.githooks/pre-push` runs `:app:testDebugUnitTest` before every push (activate with `git config core.hooksPath .githooks`). Put business logic in pure functions (e.g. `feature/home/HomeMetrics.kt`) with JVM unit tests — not inside ViewModel `combine {}` or Composables.

---

## Epics status (as of E8)

- **E0** Foundation + Design System ✅
- **E0.5** Navigable shell with mock data ✅
- **E1** Data layer — events history slice ✅; remaining entities (`UserStats`) + DAO tests pending
- **E2** Onboarding & permissions ✅ — concept pager + guided requests for the 4 permissions; first-run routing via `OnboardingPreferences` flag (replaces the old Usage Access gate)
- **E3** Apps — list, monitoring toggle, daily-limit dialog, name search ✅
- **E4** Monitoring — `UsageStatsManager` reads + periodic sync to `DailyUsageEntity` ✅
- **E5** Blocking engine ✅ — manual on/off per app + usage-triggered blocking (foreground polling)
- **E6** Home dashboard ✅ — Daily Score / Time Saved / Active Limits over monitored apps with limits
- **E7** Statistics ✅ — daily/weekly/monthly aggregation + per-app weekly score over `DailyUsageEntity` (raw usage, no baseline — see E12)
- **E8** Profile & History ✅ — real permission status (re-checked on resume) + real today's stats header + `HistoryScreen` (full block/unlock timeline, grouped by day) on a nested `HISTORY_ROUTE`
- **E9** Google Pay + **real Stripe charge via AWS backend** ✅ (test mode); production keys/env pending
- **E10** Quality (transversal) — parallel-dev workflow + per-feature DI/Navigation + unit-test
  scaffolding (`HomeMetrics`) + pre-push test gate ✅; DAO/ViewModel tests + CI pending
- **E12** Uso = 100% da métrica do celular ✅ — `usageBaselineMillis` removido (Room v3→v4); limite
  diário, UI e Statistics comparam/exibem uso bruto do `UsageStatsManager`/`UsageEvents` desde a
  meia-noite, sem baseline por app. Ver `docs/specs/E12-uso-100-porcento-real.md`.
- **E24** Extrato calendário ✅ — dias coloridos pelo desfecho (dentro/aguentou/passe livre/pagou),
  backfill de 7 dias ao monitorar um app (`MonitoredAppRepositoryImpl.backfillPastDays`) e passe livre
  do 1º dia (`PaymentMethod.FREE_PASS`). Ver `docs/specs/E24-extrato-calendario.md`.

Docs: `docs/ROADMAP.md` (epics + acceptance criteria), `docs/ARCHITECTURE.md` (ADRs + data model).

---

## Project State (leia antes de implementar)

- **Status dos épicos:** `docs/ROADMAP.md`
- **Specs detalhados de pendências:** `docs/specs/` — um arquivo por épico/tarefa não-trivial pendente
- **Log de mudanças funcionais:** `docs/CHANGELOG.md` — atualize sempre que entregar algo significativo
- **Template de spec:** `docs/specs/TEMPLATE.md`
- **Próximo passo sugerido:** E8 está ✅ segundo o CLAUDE.md acima; verificar specs em `docs/specs/` para pendências reais de E1, E5, E7, E10

> Antes de implementar qualquer feature ou mudança de regra não-trivial: crie ou atualize o spec em `docs/specs/`. Ao concluir: marque tarefas no spec, atualize o status para `done` e adicione entrada no `docs/CHANGELOG.md`.
