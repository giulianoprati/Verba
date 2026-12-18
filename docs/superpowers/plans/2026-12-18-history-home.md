# La cronologia come schermata iniziale — piano di implementazione

> **Per chi esegue:** usare superpowers:subagent-driven-development. I passi usano la sintassi `- [ ]`.

**Obiettivo:** all'avvio dall'icona, a riposo, si vede la lista delle trascrizioni (le più recenti in alto, con intestazioni di giorno e ricerca) invece della schermata vuota.

**Architettura:** `Screen.Main` mostra la lista quando `state is UiState.Idle && audio == null`, altrimenti la `MainScreen` di oggi. La lista è `HistoryListScreen` resa riusabile (con o senza freccia indietro). Il foglio Impostazioni diventa un composable condiviso che accoglie anche modello e versione. Un avvio dall'icona azzera un risultato `Done` rimasto in memoria, così non nasconde la lista.

**Stack:** Kotlin, Jetpack Compose Material 3 Expressive (1.5.0-alpha18, già nel progetto). Nessuna dipendenza nuova.

**Spec:** `docs/superpowers/specs/2026-12-18-history-home-design.md`

## Vincoli globali
- Nessuna dipendenza nuova; `compileSdk 35`, AGP 8.7.3, Kotlin 2.0.21 invariati.
- Ogni stringa nuova va in `res/values/strings.xml` (inglese) e `res/values-it/strings.xml` (italiano).
- Non si tocca: dettaglio, `PlayerCard`, statistiche, foglio di condivisione, logica di trascrizione/download, modello dati.
- Le API Expressive restano sperimentali: `@OptIn` per file, come negli altri file.
- Tutti i test unitari esistenti restano verdi (`./gradlew --offline :app:testDebugUnitTest`).
- I file di `docs/superpowers/specs/2026-12-18-sbobina-pro-design.md` e `.claude/` non si committano.

## Review Focus
- Lanciata dall'icona con un risultato `Done` in memoria: si vede la lista, non il vecchio risultato (task 1).
- Aperta dalla notifica "Apri risultato" con `Done`: si vede ancora il risultato (task 1, test sul solo percorso icona).
- Dettaglio aperto dalla home e poi indietro: si torna alla home, non a una seconda lista (task 1).
- Elimina l'ultima voce dal suo dettaglio e "Elimina tutto": si torna a dove si era, non a un dettaglio vuoto (task 1).
- Cronologia con voci a cavallo di mezzanotte o con il fuso orario diverso: la voce delle 23:59 e quella delle 00:01 stanno in giorni diversi (task 2).
- Cronologia vuota in home: stato vuoto con il fiore, senza barra di ricerca (task 4).
- Testo al 200%: titolo e icone della barra non si tagliano, le card sono leggibili (task 4).

---

### Task 1: Navigazione e azzeramento dal lancio

**File:**
- Modify: `app/src/main/java/it/intesys/audiototext/ui/Contracts.kt`, `ui/HistoryViewModel.kt`, `ui/MainViewModel.kt`, `MainActivity.kt`
- Test: `app/src/test/java/it/intesys/audiototext/ui/HistoryViewModelTest.kt`, `ui/MainViewModelTest.kt`

**Interfaces:**
- Produces: `Screen.Detail(val id: String, val from: Screen = Screen.History)`; `HistoryViewModel.openEntry(id)` apre il dettaglio ricordando la schermata di partenza (`Main` o `History`, mai `Stats` né `Detail`); `HistoryViewModel.back()` da `Detail` torna a `from`; `MainViewModel.onLaunchedFromLauncher()`.

- [ ] **Passo 1: scrivere i test che falliscono** in `HistoryViewModelTest`: `entry_opened_from_Main_goes_back_to_Main`, `entry_opened_from_History_goes_back_to_History`, `opening_unknown_entry_stays_on_the_current_list_screen` (da Main resta `Main`, da History resta `History`), `deleting_the_open_entry_returns_to_where_it_was_opened_from` e `clear_all_from_a_detail_returns_to_where_it_was_opened_from` (entrambi con origine `Main` e con origine `History`). Aggiornare i test esistenti che assumono `Detail("a")` e `back → History`. In `MainViewModelTest`: `onLaunchedFromLauncher_resets_a_finished_result_to_Idle` (stato `Done` → `Idle`, `audio` nullo), `onLaunchedFromLauncher_keeps_every_other_state` (`Ready`, `Transcribing`, `Error`, `NeedsModel` invariati). Seguire lo stile e i fake già presenti nei due file.
- [ ] **Passo 2: eseguirli e vedere che falliscono** — `./gradlew --offline :app:testDebugUnitTest --tests "*HistoryViewModelTest" --tests "*MainViewModelTest"`.
- [ ] **Passo 3: implementare.** In `HistoryViewModel`: `openEntry` calcola `from` (`Main` se la schermata corrente è `Main`, altrimenti `History`); voce sconosciuta → resta dov'è se `Main` o `History`, altrimenti `History`; `back()` da `Detail` va a `from`; `delete`/`clearAll` dal dettaglio vanno a `from`. In `MainViewModel`: `onLaunchedFromLauncher()` porta `Done` a `Idle`, azzera `shared` e `_audio`, e non fa nulla negli altri stati. In `MainActivity.handleIntent` aggiungere il ramo per `Intent.ACTION_MAIN` con `Intent.CATEGORY_LAUNCHER` che chiama `vm.onLaunchedFromLauncher()` (il filtro `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY` già presente resta davanti). `screenKey`/`depth` di `MainActivity` continuano a funzionare con la nuova firma.
- [ ] **Passo 4: test verdi** (tutta la suite) e commit `feat: detail remembers where it was opened from; a launcher start clears a finished result`.

### Task 2: Raggruppamento per giorno

**File:**
- Create: `app/src/main/java/it/intesys/audiototext/ui/HistoryGrouping.kt`
- Modify: `ui/Formatters.kt`, `res/values/strings.xml`, `res/values-it/strings.xml`
- Test: `app/src/test/java/it/intesys/audiototext/ui/HistoryGroupingTest.kt`, `FormattersTest.kt`

**Interfaces:**
- Produces: `data class DayGroup(val day: java.time.LocalDate, val entries: List<HistoryEntry>)`; `object HistoryGrouping { fun group(entries: List<HistoryEntry>, zone: ZoneId = ZoneId.systemDefault()): List<DayGroup> }` che raggruppa le voci consecutive con lo stesso giorno di `sharedAtMs`, mantenendo l'ordine ricevuto; `Formatters.day(day: LocalDate, locale: Locale = Locale.getDefault()): String` ("18 dic 2026" in italiano, "18 Dec 2026" in inglese); stringhe `history_today` ("Today" / "Oggi") e `history_yesterday` ("Yesterday" / "Ieri").

- [ ] **Passo 1: test che falliscono.** `HistoryGroupingTest`: due voci dello stesso giorno → un gruppo; voci alle 23:59 e alle 00:01 del giorno dopo, in zona `Europe/Rome`, → due gruppi; la stessa coppia in `UTC` può cadere nello stesso gruppo (il test fissa che conta la zona passata); lista vuota → nessun gruppo; l'ordine delle voci e dei gruppi è quello in ingresso. `FormattersTest`: `day(LocalDate.of(2026,12,18), Locale.ITALIAN)` e `Locale.ENGLISH`.
- [ ] **Passo 2: vedere i fallimenti.**
- [ ] **Passo 3: implementare** `HistoryGrouping.group` e `Formatters.day` (pattern `d MMM yyyy`, come `dateTime`); aggiungere le due stringhe in entrambe le lingue. L'etichetta "Oggi"/"Ieri"/data si decide nel composable (task 4), non qui.
- [ ] **Passo 4: test verdi e commit** `feat: group history entries by day`.

### Task 3: Foglio Impostazioni condiviso, con modello e versione

**File:**
- Modify: `ui/SettingsSection.kt`, `ui/MainScreen.kt`, `res/values/strings.xml`, `res/values-it/strings.xml`

**Interfaces:**
- Produces: `@Composable fun SettingsSheet(onDismiss: () -> Unit, hapticsEnabled: Boolean, onHapticsChanged: (Boolean) -> Unit, expireAudioEnabled: Boolean, onExpireAudioChange: (Boolean) -> Unit, models: List<ModelSpec>, selectedModel: ModelSpec, modelPickerEnabled: Boolean, onSelectModel: (ModelSpec) -> Unit, versionLabel: String)` (`internal`), che contiene l'attuale `ModalBottomSheet` e la sua struttura (titolo "Impostazioni" + `SettingsSection`), più: il selettore del modello quando `models.size > 1` (riusare `ModelPicker`, reso `internal`) e la riga della versione in fondo (stile `bodySmall`, colore `onSurfaceVariant`).

- [ ] **Passo 1: estrarre** il `ModalBottomSheet` oggi dentro `MainScreen` in `SettingsSheet`, senza cambiare l'aspetto di ciò che c'è già; `MainScreen` lo chiama con i suoi parametri esistenti (`pickerEnabled` già calcolato lì). Nessuna stringa nuova tranne un'eventuale etichetta per la versione (nessuna se basta `versionLabel`).
- [ ] **Passo 2: verifica** — `./gradlew --offline :app:testDebugUnitTest :app:assembleDebug` verdi; la schermata di lavoro resta identica (footer con versione e modello compreso).
- [ ] **Passo 3: commit** `refactor: shared settings sheet with model and version`.

### Task 4: La lista come schermata iniziale

**File:**
- Modify: `ui/HistoryScreens.kt`, `ui/MainScreen.kt` (solo `EmptyState` reso `internal`), `MainActivity.kt`, `res/values/strings.xml`, `res/values-it/strings.xml`

**Interfaces:**
- Consumes: `HistoryGrouping.group`, `Formatters.day`, `history_today`, `history_yesterday` (task 2); `SettingsSheet` (task 3); `Screen.Detail(id, from)` (task 1).
- Produces: `HistoryListScreen(entries, onOpen, onClearAll, onBack: (() -> Unit)? = null, home: HomeActions? = null)` con `class HomeActions(val onOpenStats: () -> Unit, val onOpenSettings: () -> Unit)` (o due parametri equivalenti): con `home` presente la schermata è la home.

- [ ] **Passo 1: `HistoryListScreen`.** Aggiungere le intestazioni di giorno (`stickyHeader` o elemento di testo `titleSmall`/`labelLarge`, scelta tua: "Oggi" se il giorno è oggi, "Ieri" se ieri, altrimenti `Formatters.day`) usando `HistoryGrouping.group` sulle voci filtrate. In modalità home: titolo "Sbobina" (non "Cronologia"), nessuna freccia indietro, azioni = icona statistiche (`ic_stats`, descrizione `R.string.statistics`) e menu ⋮ con "Impostazioni" e, se ci sono voci, "Elimina tutta la cronologia" (conferma di oggi). Senza `home` (arrivo dalle schermate di lavoro) il comportamento di oggi resta, ma con le intestazioni di giorno. Cronologia vuota in home: mostrare lo stato vuoto di `MainScreen` (fiore + "Condividi un vocale…") invece di `history_empty`, senza barra di ricerca.
- [ ] **Passo 2: `MainActivity`.** Nel ramo `Screen.Main`: se `state is UiState.Idle && audio == null` mostrare `HistoryListScreen` in modalità home (stesso `entries`, `onOpen = history::openEntry`, `onOpenStats = history::openStats`, impostazioni con `SettingsSheet` — aperto da uno stato `rememberSaveable` — alimentato dalle stesse preferenze di vibrazione/scadenza audio oggi passate a `MainScreen`); altrimenti `MainScreen` come oggi. Per non duplicare il blocco delle preferenze, estrarlo in variabili sopra al `if`. Il ramo `Screen.History` usa `HistoryListScreen` senza `home` e con `onBack`.
- [ ] **Passo 3: verifica.** Suite e `:app:assembleDebug` verdi. Controllare a mano che: stato `Ready`/`Transcribing`/`Done`/`Error`/`NeedsModel` mostrano la `MainScreen` di oggi (rileggere il ramo, nessun test UI nel progetto); l'icona cronologia con badge resta nelle schermate di lavoro.
- [ ] **Passo 4: commit** `feat: the history is the home screen at rest`.

### Task 5: Documentazione e checklist

**File:**
- Modify: `CHANGELOG.md`, `README.md` (solo se descrive la schermata iniziale), `docs/superpowers/plans/2026-12-18-player-device-checklist.md`

- [ ] **Passo 1:** voce nel CHANGELOG (stile delle voci esistenti, in italiano): la cronologia come schermata iniziale, intestazioni di giorno, modello e versione nelle Impostazioni.
- [ ] **Passo 2:** nuova sezione "Cronologia come home" nella checklist, con righe numerate di seguito alle esistenti (R33…): avvio dall'icona con cronologia piena e con cronologia vuota; avvio dall'icona dopo una trascrizione conclusa (si vede la lista, la voce nuova in cima); "Apri nell'app" dalla notifica (si vede ancora il risultato); dettaglio dalla home e indietro; elimina dal dettaglio e "Elimina tutto" dalla home; ricerca dalla home; Impostazioni con modello e versione; testo al 200% (titolo, icone e intestazioni di giorno); tema chiaro.
- [ ] **Passo 3: commit** `docs: history home changelog and device checklist`.
