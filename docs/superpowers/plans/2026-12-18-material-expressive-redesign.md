# Ridisegno Material 3 Expressive: piano di implementazione

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Portare tutte le schermate di Sbobina a Material 3 Expressive, con un player curato (play grande, cursore ondulato, salto ±10 s, velocità in un menu), senza cambiare il comportamento dell'app.

**Architecture:** Si cambia solo il livello UI Compose. Un unico `SbobinaTheme` (basato su `MaterialExpressiveTheme`) è usato da `MainActivity` e `ShareSheetActivity`. La navigazione resta la macchina a stati `Screen` in `HistoryViewModel`; cambia solo come viene mostrata (`Scaffold`, barre, transizioni, gesto indietro con anteprima). L'unica aggiunta alla logica è `PlayerController.skipBy`.

**Tech Stack:** Kotlin, Jetpack Compose Material 3 (versione con componenti Expressive, da scegliere nel Task 1), AGP/Gradle del progetto (da aggiornare solo se la libreria lo richiede).

**Spec:** `docs/superpowers/specs/2026-12-18-material-expressive-redesign-design.md`

## Global Constraints

- `minSdk 29`: colori dinamici solo da API 31, sotto si usano `lightColorScheme()`/`darkColorScheme()`.
- Nessun `material-icons-extended` (il minify è disattivo, l'APK crescerebbe). Solo `material-icons-core` più drawable vettoriali in `res/drawable`.
- Ogni dipendenza nuova o aggiornata richiede di rigenerare `gradle/verification-metadata.xml` e rivederne il diff.
- Nessun cambiamento a `PlayerController`, `MediaPlayerEngine`, `MainViewModel`, `HistoryViewModel` e al dominio, salvo `skipBy` (Task 3) e i nuovi stringhe.
- Le animazioni rispettano "rimuovi animazioni" di sistema.
- Accessibilità: ruoli (`RadioButton`, `Switch`), testo selezionabile, `contentDescription` su ogni icona cliccabile, bersagli ≥ 48 dp.
- Stringhe in `values/strings.xml` e `values-it/strings.xml` (entrambe, stesse chiavi).
- Gli unit test esistenti restano verdi dopo ogni task: `./gradlew :app:testDebugUnitTest`.
- I commit non includono mai i file altrui già modificati (vedi Task 1 Step 1).

## Review Focus

1. Testo di sistema al 200 % su schermata principale, player e dettaglio: nessun pulsante tagliato o fuori schermo (verifica manuale, Task 8).
2. Trascrizione lunghissima: le azioni (copia, condividi, Trascrivi) restano visibili, come oggi (verifica manuale in Task 5 e 6).
3. Gesto indietro da Dettaglio → Cronologia → Principale: testo di ricerca e posizione di scorrimento si conservano (Task 2 e 6).
4. Player con file mancante, durata 0 o stato `Failed`: la card mostra il messaggio "Audio non disponibile" e nessun pulsante attivo (Task 4).
5. `skipBy` agli estremi: dopo `skipBy(-10_000)` all'inizio resta 0, dopo `skipBy(+10_000)` vicino alla fine resta la durata, e non fa nulla in `Loading`/`Failed` (test in Task 3).

---

### Task 1: Toolchain e librerie

**Files:**
- Modify: `build.gradle.kts`, `app/build.gradle.kts`, `gradle/wrapper/gradle-wrapper.properties` (solo se serve), `gradle/verification-metadata.xml`

**Interfaces:**
- Consumes: nulla.
- Produces: `androidx.compose.material3:material3` con `MaterialExpressiveTheme`, `MotionScheme.expressive()`, `LinearWavyProgressIndicator`, `LoadingIndicator`, `FloatingToolbar` disponibili. Un modulo `material-icons-core` dichiarato.

- [ ] **Step 1:** Il working tree ha modifiche non committate non tue (`MediaPlayerEngine.kt`, `PlayerController.kt`, `PlayerControllerTest.kt`, CHANGELOG, README, checklist, spec `sbobina-pro-design`). Chiedi a Giuliano di committarle o accantonarle prima di iniziare; non toccarle e non includerle nei commit di questo piano.
- [ ] **Step 2:** Leggi le note di rilascio di Compose Material 3 e scegli la versione stabile più recente con i componenti Expressive. Annota nel messaggio di commit la versione e i requisiti (AGP, Kotlin, `compileSdk`).
- [ ] **Step 3:** Aggiorna BOM o versione diretta di `material3`, aggiungi `androidx.compose.material:material-icons-core`, e solo se la libreria lo richiede aggiorna AGP, Kotlin, plugin Compose, Gradle e `compileSdk`. `targetSdk` non cambia.
- [ ] **Step 4:** Rigenera i checksum: `./gradlew --write-verification-metadata sha256 :app:assembleDebug`. Rivedi il diff di `verification-metadata.xml`: devono comparire solo componenti `androidx`/`org.jetbrains`/`com.android` attesi.
- [ ] **Step 5:** Run `./gradlew :app:testDebugUnitTest :app:assembleDebug`. Expected: BUILD SUCCESSFUL, tutti i test esistenti verdi.
- [ ] **Step 6: Commit** `build: update Compose Material 3 to the Expressive release`

---

### Task 2: Tema, predictive back, navigazione animata

**Files:**
- Create: `app/src/main/java/it/intesys/audiototext/ui/theme/SbobinaTheme.kt`
- Modify: `app/src/main/res/values/themes.xml`, `app/src/main/AndroidManifest.xml`, `MainActivity.kt`, `ShareSheetActivity.kt`

**Interfaces:**
- Consumes: Task 1.
- Produces: `@Composable fun SbobinaTheme(content: @Composable () -> Unit)` in `it.intesys.audiototext.ui.theme`. Dichiara una sola volta l'opt-in `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`. Usa `MaterialExpressiveTheme(colorScheme, motionScheme = MotionScheme.expressive(), content)`; colori dinamici da API 31 in chiaro/scuro, altrimenti `lightColorScheme()`/`darkColorScheme()`.

- [ ] **Step 1:** Crea `SbobinaTheme` come sopra, spostandoci la scelta dello schema colori oggi duplicata in `MainActivity.kt:77-84` e `ShareSheetActivity.kt:72-79`.
- [ ] **Step 2:** Sostituisci in entrambe le activity `MaterialTheme(colorScheme = scheme) { … }` con `SbobinaTheme { … }`.
- [ ] **Step 3:** `themes.xml`: il genitore di `Theme.AudioToText` diventa un tema Material 3 DayNight senza barra (verifica che esista nella libreria XML già a bordo; se il progetto non ha la dipendenza `com.google.android.material`, lascia `android:Theme.Material.DayNight.NoActionBar` e non aggiungere dipendenze). Il tema `.Sheet` resta traslucido.
- [ ] **Step 4:** Manifest: aggiungi `android:enableOnBackInvokedCallback="true"` all'elemento `<application>`.
- [ ] **Step 5:** In `MainActivity`, avvolgi lo switch su `screen` in `AnimatedContent` (o `NavDisplay`-equivalente senza nuove dipendenze) con transizioni coerenti con il movimento Expressive; il `SaveableStateProvider` per chiave resta, così ricerca e scorrimento si conservano. Il `BackHandler` esistente resta come fonte di verità e, dove serve, usa `PredictiveBackHandler`.
- [ ] **Step 6:** Run `./gradlew :app:testDebugUnitTest :app:assembleDebug`. Expected: SUCCESS. Verifica a mano su dispositivo/emulatore: l'app si apre, chiaro/scuro funzionano, il gesto indietro da Cronologia mostra l'anteprima.
- [ ] **Step 7: Commit** `feat: single Expressive theme and predictive back`

---

### Task 3: `PlayerController.skipBy`

**Files:**
- Modify: `app/src/main/java/it/intesys/audiototext/player/PlayerController.kt`
- Test: `app/src/test/java/it/intesys/audiototext/player/PlayerControllerTest.kt`

**Interfaces:**
- Consumes: i fake già presenti nel file di test (`FakeEngine`, `FakeProximity`, `FakeFocus`, `FakeOutput`).
- Produces: `fun skipBy(deltaMs: Long)` su `PlayerController`: sposta la posizione di `deltaMs` dalla posizione corrente (`engine.positionMs` se in riproduzione, altrimenti `state.positionMs`), la limita a `0..durationMs` e delega a `seekTo`. Non fa nulla in `Loading`/`Failed` (come `seekTo`).

- [ ] **Step 1:** Scrivi i test (stesso stile dei test esistenti, con i fake del file): `skipBy forward moves position`, `skipBy backward clamps at zero`, `skipBy forward clamps at duration` (durata 60_000, posizione 55_000, `skipBy(10_000)` → 60_000), `skipBy while playing uses engine position` (engine a 30_000, `skipBy(10_000)` → engine riceve `seek:40000`), `skipBy does nothing when failed`.
- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests "*PlayerControllerTest*"`. Expected: FAIL (compilazione: `skipBy` non esiste).
- [ ] **Step 3:** Implementa `skipBy` come descritto; riusa `seekTo` per limiti e gestione errori.
- [ ] **Step 4:** Run lo stesso comando. Expected: PASS.
- [ ] **Step 5: Commit** `feat(player): skipBy for the ±10 s buttons`

---

### Task 4: Icone, stringhe e `PlayerCard`

**Files:**
- Create: `app/src/main/res/drawable/ic_play.xml`, `ic_pause.xml`, `ic_replay_10.xml`, `ic_forward_10.xml`, `ic_history.xml`, `ic_stats.xml`, `ic_share.xml`, `ic_copy.xml`, `ic_delete.xml`, `ic_back.xml`, `ic_more.xml` (vettori Material Symbols, 24 dp, `fillColor` tinto dal tema)
- Create: `app/src/main/java/it/intesys/audiototext/ui/PlayerCard.kt`
- Modify: `ui/HistoryScreens.kt` (usa `PlayerCard`), `app/src/main/res/values/strings.xml`, `values-it/strings.xml`
- Delete: `ui/PlayerBar.kt` (la logica di creazione del controller e del ciclo di vita passa in `PlayerCard`)

**Interfaces:**
- Consumes: `PlayerController` (`state`, `togglePlay`, `seekTo`, `skipBy`, `setSpeed`, `refreshPosition`, `onHostStopped`, `release`), `PlayerSpeeds.ALL`, `PlayerSpeeds.label(v, Locale)`, `Formatters.duration(ms)`.
- Produces: `@Composable fun PlayerCard(file: File, modifier: Modifier = Modifier)`. Stringhe nuove: `player_skip_back`, `player_skip_forward`, `player_position` (descrizione del cursore), `player_speed_menu` (descrizione del pulsante velocità). Le esistenti `player_play`, `player_pause`, `player_speed`, `player_unavailable` restano.

- [ ] **Step 1:** Aggiungi i drawable e le quattro stringhe in inglese e italiano.
- [ ] **Step 2:** Crea `PlayerCard`: stesso setup di `PlayerBar` (controller creato con `remember(file)`, rilasciato in `DisposableEffect`, `ON_STOP` → `onHostStopped`, ciclo `refreshPosition` ogni 250 ms in riproduzione). Layout: `ElevatedCard` o `Card` con contenitore tonale; sopra il cursore ondulato (`Slider` Expressive con track ondulata o `WavyProgressIndicator` con trascinamento, mantenendo `onValueChange`/`onValueChangeFinished` come oggi), sotto i tempi, poi una riga con `IconButton` ⏪10, `FilledIconButton` grande per play/pausa (forma che cambia tra play e pausa), `IconButton` 10⏩, e un `FilledTonalButton` con la velocità che apre un `DropdownMenu` con `PlayerSpeeds.ALL`. Stati: `Loading` → `LoadingIndicator` e controlli disattivati; `Failed` → card con `player_unavailable`, nessun pulsante.
- [ ] **Step 3:** In `HistoryScreens.kt` sostituisci `PlayerBar(audioFile)` con `PlayerCard(audioFile)` ed elimina `PlayerBar.kt`.
- [ ] **Step 4:** Run `./gradlew :app:testDebugUnitTest :app:assembleDebug`. Expected: SUCCESS.
- [ ] **Step 5:** Verifica a mano su dispositivo con una voce in cronologia: play/pausa, trascinamento, ±10 s, cambio velocità (e che la scelta persiste riaprendo), file mancante, testo al 200 %, animazioni disattivate.
- [ ] **Step 6: Commit** `feat: Expressive player card`

---

### Task 5: Schermata principale

**Files:**
- Modify: `ui/MainScreen.kt`, `MainActivity.kt` (solo i parametri passati, se cambiano), `values*/strings.xml`
- Create: `ui/SettingsSection.kt` (righe con interruttore per vibrazione e scadenza audio, con il dialog di conferma oggi dentro `MainScreen`)

**Interfaces:**
- Consumes: `UiState`, `AudioInfo`, `ModelSpec`, `TranscribingBlock`, `ResultActions`, `Formatters`, icone del Task 4.
- Produces: `MainScreen` con la **stessa firma di oggi** (nessun cambio nei chiamanti). `@Composable internal fun SettingsSection(hapticsEnabled, onHapticsChanged, expireAudioEnabled, onExpireAudioChange)`.

- [ ] **Step 1:** Struttura `Scaffold` con `TopAppBar` (titolo "Sbobina", `IconButton` cronologia con badge del conteggio, `IconButton` statistiche, menu "altro"). Il pulsante principale (Trascrivi, Annulla, Scarica modello) è un `ExtendedFloatingActionButton` o un `Button` a tutta larghezza, in coerenza con lo stato corrente.
- [ ] **Step 2:** Card "file condiviso" con nome, durata, data (da `audioLine`). Selezione modello: righe selezionabili in una card, mantenendo `selectableGroup`, ruolo `RadioButton` e la regola `pickerEnabled`.
- [ ] **Step 3:** Stati: scaricamento e verifica con indicatore ondulato; trascrizione con `TranscribingBlock` ridisegnato (indicatore ondulato, testo che scorre in card, pulsante annulla); risultato in card con testo selezionabile e `ResultActions`; errore in card con colore `errorContainer` e azione di riprova. Mantieni l'invariante: il testo lungo non spinge fuori i pulsanti (il `Box` con `weight`).
- [ ] **Step 4:** Sposta vibrazione e scadenza audio in `SettingsSection` (stessa logica, stesso `AlertDialog` di conferma); versione/build in fondo, discreta.
- [ ] **Step 5:** Run `./gradlew :app:testDebugUnitTest :app:assembleDebug`. Expected: SUCCESS (i test `MainViewModelTest` restano verdi: il ViewModel non cambia).
- [ ] **Step 6:** Verifica a mano: ogni stato (idle, pronto, da scaricare, download, trascrizione, risultato lungo, errore), chiaro/scuro, testo al 200 %.
- [ ] **Step 7: Commit** `feat: Expressive main screen`

---

### Task 6: Cronologia, dettaglio, statistiche

**Files:**
- Modify: `ui/HistoryScreens.kt`, `ui/StatsScreen.kt`, `ui/ResultActions.kt`, `values*/strings.xml`

**Interfaces:**
- Consumes: `HistoryEntry`, `HistoryFilter.filter`, `HistoryStats.from`, `PlayerCard` (Task 4), icone.
- Produces: `HistoryListScreen`, `HistoryDetailScreen`, `StatsScreen` con **le stesse firme di oggi**. `ResultActions(text, modifier)` mantiene la firma; ora usa `FilledTonalButton` con icona.

- [ ] **Step 1:** Cronologia: `LargeTopAppBar` con scorrimento che la comprime, `SearchBar` di Material (query in `rememberSaveable` come oggi), voci come `Card` con data, nome/durata e anteprima di due righe. "Cancella tutto" nel menu della barra, con il dialog di conferma esistente. Stati vuoto e senza risultati con testo centrato.
- [ ] **Step 2:** Dettaglio: `TopAppBar` con indietro e azioni (copia, condividi, elimina con conferma). Metadati (condivisione, trascrizione, durata, statistiche) in `AssistChip`/righe tonali. `PlayerCard` sopra il testo. Testo selezionabile che riempie lo spazio, con la stessa invariante del `weight`. Lascia nella barra un punto per azioni future senza aggiungerne.
- [ ] **Step 3:** Statistiche: card con i numeri principali in tipografia grande; nota a piè di pagina invariata.
- [ ] **Step 4:** Run `./gradlew :app:testDebugUnitTest :app:assembleDebug`. Expected: SUCCESS (`HistoryViewModelTest`, `HistoryStatsTest` verdi).
- [ ] **Step 5:** Verifica a mano: cerca, apri una voce, torna con il gesto (ricerca e scorrimento conservati), elimina una voce, cancella tutto, statistiche con 0 e con molte voci.
- [ ] **Step 6: Commit** `feat: Expressive history, detail and stats`

---

### Task 7: Dialog, aggiornamenti e share sheet

**Files:**
- Modify: `update/UpdateDialog.kt`, `ui/ShareSheet.kt`, `ShareSheetActivity.kt`, il dialog del crash report in `MainActivity.kt`

**Interfaces:**
- Consumes: `SbobinaTheme`, componenti del Task 4–6.
- Produces: stesse firme di oggi (`UpdateDialog`, `ShareSheetContent`).

- [ ] **Step 1:** `AlertDialog` e `UpdateDialog` con icona, titolo e pulsanti tonali; progresso del download con indicatore ondulato.
- [ ] **Step 2:** `ShareSheetContent` nel `ModalBottomSheet`: maniglia, card con nome e durata del file, pulsanti principali coerenti con la schermata principale. Il tema `.Sheet` resta traslucido e il foglio si vede sopra l'app che condivide.
- [ ] **Step 3:** Run `./gradlew :app:testDebugUnitTest :app:assembleDebug`. Expected: SUCCESS.
- [ ] **Step 4:** Verifica a mano: condividi un audio da un'altra app, apri il foglio, avvia la trascrizione; forza un aggiornamento disponibile e un crash report.
- [ ] **Step 5: Commit** `feat: Expressive dialogs and share sheet`

---

### Task 8: Rifinitura, checklist e documentazione

**Files:**
- Modify: `docs/superpowers/plans/2026-12-18-player-device-checklist.md` (aggiungi voci), `README.md`, `CHANGELOG.md`

**Interfaces:**
- Consumes: tutto.
- Produces: voce di CHANGELOG e checklist di verifica su dispositivo.

- [ ] **Step 1:** Aggiungi alla checklist le verifiche del Review Focus (testo al 200 %, animazioni disattivate, trascrizione lunghissima, gesto indietro con stato conservato, player con file mancante, Android < 12 senza colori dinamici, chiaro/scuro).
- [ ] **Step 2:** README: aggiorna screenshot/descrizioni dell'interfaccia se presenti; CHANGELOG: voce "Interfaccia ridisegnata in Material 3 Expressive; il player ha salto di 10 secondi".
- [ ] **Step 3:** Run `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease`. Expected: SUCCESS.
- [ ] **Step 4:** Percorri tutta la checklist su dispositivo/emulatore e segna l'esito.
- [ ] **Step 5: Commit** `docs: redesign changelog and device checklist`
