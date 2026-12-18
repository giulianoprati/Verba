# Bottom sheet sulla condivisione: piano di implementazione

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Condividere un vocale con Sbobina apre un bottom sheet sopra l'app mittente (WhatsApp), la trascrizione parte da sola, il testo compare con un tic aptico per segmento, e a fine lavoro si può copiare, condividere o aprire l'app sul dettaglio.

**Architecture:** Una nuova `ShareSheetActivity` trasparente ospita un `ModalBottomSheet` Compose. L'unico `MainViewModel` passa in possesso di `SbobinaApp` (`ViewModelStoreOwner`), così sheet e `MainActivity` osservano lo stesso stato e il lavoro non viene più annullato alla chiusura di una schermata. `BusyService` resta il guardiano del processo e guadagna un'azione "Annulla" nella notifica.

**Tech Stack:** Kotlin, Jetpack Compose + Material3 (BOM 2024.10.01), coroutines, JUnit4 + kotlinx-coroutines-test (test JVM), minSdk 29 / targetSdk 35.

**Spec:** `docs/superpowers/specs/2026-12-18-share-sheet-design.md`

## Global Constraints

- `MainViewModel` resta la sola sede della logica di trascrizione; non se ne crea una seconda istanza.
- La guardia confused-deputy resta: si accettano solo URI `content://` e si rifiuta l'authority `<packageName>.logs`.
- Il testo trascritto non compare mai nelle notifiche (solo nome file e durata, come oggi).
- Un solo audio alla volta; una nuova condivisione durante un lavoro **non** lo sostituisce.
- Chiudere o nascondere sheet/app **non** annulla il lavoro; l'annullamento è solo esplicito.
- Stringhe utente in `res/values/strings.xml` (inglese) **e** `res/values-it/strings.xml` (italiano).
- Messaggi di commit in inglese, stile `feat: ...` / `refactor: ...` / `docs: ...`, chiusi con la riga `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.
- Ramo di lavoro: `feat/share-sheet` (da `master`).
- Comandi Gradle dalla radice: `./gradlew :app:testDebugUnitTest`, `./gradlew :app:installDebug`.

## Review Focus

1. **Condivisione durante un lavoro in corso:** il lavoro corrente non cambia e il sheet lo mostra con la riga "altro audio in lavorazione" (Task 2).
2. **Ricreazione dell'activity** (tema scuro, cambio font) con lo sheet aperto: lo stesso audio ricevuto di nuovo non deve produrre l'avviso "altro audio" né riavviare niente (Task 2, test sullo stesso handle).
3. **URI ostili:** `file://` o FileProvider interno non devono mai arrivare al decoder (Task 3).
4. **Vibrazione:** nessun tic con testo vuoto, con interruttore spento o a testo invariato (Task 4).
5. **"Apri nell'app" toccato subito dopo la fine**, prima che la voce sia in cronologia: il dettaglio con voce assente non deve andare in crash (Task 8, punto 10 della verifica manuale).

---

## File Structure

| File | Responsabilità |
|---|---|
| `ui/MainViewModel.kt` (modifica) | `onAudioShared`, `ShareOutcome`, `Done.entryId`, niente cancel in `onCleared` |
| `ui/Contracts.kt` (modifica) | `UiState.Done.entryId`, `enum ShareOutcome` |
| `SbobinaApp.kt` (modifica) | `ViewModelStoreOwner`, `mainViewModel()` |
| `ShareIntents.kt` (nuovo) | `isAcceptableShareUri`, lettura nome/durata di un audio condiviso |
| `ui/Haptics.kt` (nuovo) | `shouldTick`, `HapticPrefs`, composable `HapticOnNewText` |
| `ui/ShareSheet.kt` (nuovo) | composable `ShareSheetContent` (senza stato proprio) |
| `ShareSheetActivity.kt` (nuovo) | activity trasparente, collega intent, VM e sheet |
| `BusyService.kt` (modifica) | azione "Annulla" nella notifica |
| `MainActivity.kt` (modifica) | usa il VM di app, perde `handleShare` |
| `AndroidManifest.xml`, `res/values*/` (modifica) | activity, filtro, tema, stringhe |

---

### Task 1: Spike su dispositivo, lo sheet vuoto sopra WhatsApp

Verifica l'ipotesi principale del design prima di costruire il resto. Il risultato **decide gli attributi del manifest**.

**Files:**
- Create: `app/src/main/java/it/intesys/audiototext/ShareSheetActivity.kt` (scheletro)
- Modify: `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/themes.xml`

**Interfaces:**
- Produces: `ShareSheetActivity` (classe `ComponentActivity`), tema `Theme.AudioToText.Sheet`, e **la combinazione di attributi manifest verificata** (annotarla in cima al file del manifest come commento).

- [ ] **Step 1: Crea il ramo** `git checkout -b feat/share-sheet`.
- [ ] **Step 2: Tema `Theme.AudioToText.Sheet`** in `themes.xml`: genitore `Theme.AudioToText`, `android:windowIsTranslucent=true`, `android:windowBackground=@android:color/transparent`, `android:windowNoTitle=true`, `android:windowAnimationStyle=@null` non è richiesto: provare prima con le animazioni di default.
- [ ] **Step 3: Scheletro `ShareSheetActivity`** (`ComponentActivity`, `enableEdgeToEdge()`, `setContent` con `MaterialTheme` e un `ModalBottomSheet` aperto con il testo "Sbobina", `onDismissRequest = { finish() }`). Nessun collegamento al VM.
- [ ] **Step 4: Dichiara l'activity nel manifest:** `exported=true`, `launchMode=standard`, `screenOrientation=portrait`, `excludeFromRecents=true`, tema `Theme.AudioToText.Sheet`, filtro `ACTION_SEND` + `audio/*` + `DEFAULT`. **Lascia ancora il filtro su `MainActivity`** per ora.
- [ ] **Step 5: Installa e prova sul telefono:** `./gradlew :app:installDebug`; in WhatsApp condividi un vocale e scegli la nuova voce.
- [ ] **Step 6: Verifica i tre criteri**, annotando l'esito:
  1. WhatsApp resta visibile e parzialmente scoperto dietro lo sheet.
  2. Chiudendo lo sheet si torna **nella chat di WhatsApp** (non in una schermata Sbobina, non nella home).
  3. Sbobina non compare nei Recenti come task proprio.
- [ ] **Step 7: Se un criterio fallisce**, prova nell'ordine: `taskAffinity=""`; `documentLaunchMode=never`; flag `FLAG_ACTIVITY_NEW_TASK` assente; infine `allowTaskReparenting=false`. Annota quale combinazione funziona. **Se nessuna funziona, fermati e riferisci a Giuliano:** il design va rivisto.
- [ ] **Step 8: Commit** `feat: share sheet activity skeleton, verified over WhatsApp`, includendo nel messaggio la combinazione di attributi che ha funzionato.

---

### Task 2: Un solo `MainViewModel` per il processo, con `onAudioShared`

**Files:**
- Modify: `app/src/main/java/it/intesys/audiototext/ui/Contracts.kt`, `ui/MainViewModel.kt`, `SbobinaApp.kt`, `MainActivity.kt`
- Test: `app/src/test/java/it/intesys/audiototext/ui/MainViewModelTest.kt`

**Interfaces:**
- Produces:
  - `enum class ShareOutcome { STARTED, NEEDS_MODEL, BUSY_WITH_OTHER }` in `Contracts.kt`.
  - `UiState.Done` con nuovo ultimo campo `val entryId: String? = null`.
  - `MainViewModel.onAudioShared(audio: SharedAudio): ShareOutcome`.
  - `SbobinaApp : Application, ViewModelStoreOwner` con `fun mainViewModel(): MainViewModel`.

- [ ] **Step 1: Scrivi i test** in `MainViewModelTest`, nello stile dei test esistenti:
  - `shared_audio_starts_transcribing_at_once_when_the_model_is_ready`: `onAudioShared(sharedAudio)` ritorna `STARTED` e lo stato finale è `Done` con `text == "ciao a tutti"`.
  - `shared_audio_without_model_reports_NEEDS_MODEL_and_keeps_the_audio`: modello non pronto, ritorna `NEEDS_MODEL`, stato `NeedsModel`, `audio.value?.name == "vocale.opus"`.
  - `a_different_audio_shared_while_transcribing_is_BUSY_WITH_OTHER_and_changes_nothing`: transcriber che resta in attesa (come i test di cancel esistenti); secondo `SharedAudio(handle = "uri2", ...)` ritorna `BUSY_WITH_OTHER`, `audio.value?.name` resta quello del primo.
  - `the_same_audio_shared_again_while_transcribing_is_STARTED`: stesso `handle` due volte ritorna `STARTED` la seconda volta (caso ricreazione dell'activity).
  - `done_carries_the_id_of_the_saved_entry`: dopo il lavoro, `(state as Done).entryId == "id1"` e `history.entries.value.single().id == "id1"`.
- [ ] **Step 2: Esegui i test** `./gradlew :app:testDebugUnitTest --tests "*MainViewModelTest"`. Atteso: FAIL (simboli mancanti).
- [ ] **Step 3: Implementa in `Contracts.kt` e `MainViewModel.kt`:** `onAudioShared` ritorna `BUSY_WITH_OTHER` se occupato con un handle diverso, `STARTED` se occupato con lo stesso handle (senza toccare lo stato), altrimenti chiama `onAudioReceived`, poi `NEEDS_MODEL` se lo stato è `NeedsModel`, altrimenti chiama `onTranscribeClicked()` e ritorna `STARTED`. Il `Done` pubblicato riceve `entryId = entry.id`. Correggi i test esistenti che confrontano `UiState.Done` per uguaglianza.
- [ ] **Step 4: Elimina l'override `onCleared()`** di `MainViewModel` (il cancel dell'engine) e il suo commento. L'annullamento resta in `onCancelClicked`.
- [ ] **Step 5: `SbobinaApp` implementa `ViewModelStoreOwner`** (campo `override val viewModelStore = ViewModelStore()`), con `fun mainViewModel(): MainViewModel = ViewModelProvider(this, MainViewModel.Factory(this))[MainViewModel::class.java]`.
- [ ] **Step 6: `MainActivity`** ottiene `vm` da `(application as SbobinaApp).mainViewModel()` al posto di `by viewModels`. `HistoryViewModel` e `UpdateViewModel` restano come sono.
- [ ] **Step 7: Esegui tutta la suite** `./gradlew :app:testDebugUnitTest`. Atteso: PASS.
- [ ] **Step 8: Commit** `refactor: one process-wide MainViewModel; onAudioShared auto-starts a shared audio`.

---

### Task 3: Estrai la lettura sicura dell'audio condiviso

**Files:**
- Create: `app/src/main/java/it/intesys/audiototext/ShareIntents.kt`
- Modify: `MainActivity.kt` (rimozione di `handleShare`, `displayName`, `durationMs` più avanti, Task 7)
- Test: `app/src/test/java/it/intesys/audiototext/ShareIntentsTest.kt`

**Interfaces:**
- Produces:
  - `fun isAcceptableShareUri(scheme: String?, authority: String?, packageName: String): Boolean` (pura, testabile su JVM).
  - `fun readSharedAudio(context: Context, intent: Intent): SharedAudio?` ritorna `null` se manca l'URI o `isAcceptableShareUri` è falso; il `displayName` ricade su `R.string.shared_audio_default`.
  - `suspend fun sharedAudioDurationMs(context: Context, uri: Uri): Long?` (il codice di `MediaMetadataRetriever` oggi in `MainActivity.durationMs`, spostato).

- [ ] **Step 1: Test** `ShareIntentsTest`:
  - `content_uri_from_another_app_is_accepted`: `("content", "com.whatsapp.provider.media", "it.intesys.audiototext")` → `true`.
  - `file_uri_is_rejected`: `("file", null, pkg)` → `false`.
  - `our_own_file_provider_is_rejected`: `("content", "it.intesys.audiototext.logs", "it.intesys.audiototext")` → `false`.
  - `missing_scheme_is_rejected`: `(null, null, pkg)` → `false`.
- [ ] **Step 2: Esegui** `./gradlew :app:testDebugUnitTest --tests "*ShareIntentsTest"`. Atteso: FAIL.
- [ ] **Step 3: Implementa `ShareIntents.kt`** spostando la logica da `MainActivity` (`handleShare`, `displayName`, `durationMs`); `MainActivity` ne tiene copia finché il Task 7 non la rimuove, quindi per ora la nuova funzione è solo aggiunta, senza toccare `MainActivity`.
- [ ] **Step 4: Esegui** il test. Atteso: PASS.
- [ ] **Step 5: Commit** `refactor: extract the share URI guard and audio metadata reader`.

---

### Task 4: Vibrazione per segmento

**Files:**
- Create: `app/src/main/java/it/intesys/audiototext/ui/Haptics.kt`
- Modify: `ui/MainScreen.kt` (`TranscribingBlock` diventa `internal`, usa `HapticOnNewText`; riga con interruttore), `ui/MainViewModel.kt` e `MainActivity.kt` solo per passare `hapticsEnabled` e `onHapticsChanged` a `MainScreen`
- Test: `app/src/test/java/it/intesys/audiototext/ui/HapticsTest.kt`

**Interfaces:**
- Produces:
  - `fun shouldTick(previous: String, current: String, enabled: Boolean): Boolean`.
  - `class HapticPrefs(prefs: SharedPreferences) { var enabled: Boolean }` (chiave `"haptics"`, default `true`, file `"settings"`).
  - `@Composable fun HapticOnNewText(text: String, enabled: Boolean)`.

- [ ] **Step 1: Test** `HapticsTest`:
  - `no_tick_when_disabled`: `shouldTick("", "ciao", false) == false`.
  - `no_tick_for_empty_text`: `shouldTick("", "  ", true) == false`.
  - `tick_when_new_text_appears`: `shouldTick("ciao", "ciao a tutti", true) == true`.
  - `no_tick_when_text_is_unchanged`: `shouldTick("ciao", "ciao", true) == false`.
  - `first_text_ticks`: `shouldTick("", "ciao", true) == true`.
- [ ] **Step 2: Esegui** il test. Atteso: FAIL.
- [ ] **Step 3: Implementa `shouldTick`** (vero se abilitato, `current.isNotBlank()` e `current != previous`) e `HapticPrefs`.
- [ ] **Step 4: `HapticOnNewText`** usa `LocalView.current.performHapticFeedback` dentro un `LaunchedEffect(text)` che ricorda il testo precedente. Costante iniziale `HapticFeedbackConstants.CLOCK_TICK`; è un valore provvisorio da confermare sul telefono di Giuliano (Task 8).
- [ ] **Step 5: Collega:** `TranscribingBlock` chiama `HapticOnNewText(state.partialText, enabled)`. `MainScreen` mostra una riga con `Switch` e l'etichetta `haptics_label` ("Vibrazione durante la trascrizione" / "Haptic feedback while transcribing"), solo sulla schermata principale, sotto il blocco del modello.
- [ ] **Step 6: Esegui** `./gradlew :app:testDebugUnitTest`. Atteso: PASS.
- [ ] **Step 7: Commit** `feat: light haptic tick for each transcribed segment, with a setting`.

---

### Task 5: Contenuto del sheet (composable senza stato proprio)

**Files:**
- Create: `app/src/main/java/it/intesys/audiototext/ui/ShareSheet.kt`
- Modify: `res/values/strings.xml`, `res/values-it/strings.xml`
- Test: nessun test JVM (UI); la verifica è visiva, Task 8.

**Interfaces:**
- Consumes: `UiState`, `ShareOutcome`, `TranscribingBlock` (internal, Task 4), `ResultActions(text)`.
- Produces:
  ```kotlin
  @Composable
  fun ShareSheetContent(
      state: UiState,
      busyWithOther: Boolean,
      hapticsEnabled: Boolean,
      memoryWarning: UiText?,
      onCancel: () -> Unit,
      onRetry: () -> Unit,
      onOpenInApp: () -> Unit,
  )
  ```

- [ ] **Step 1: Implementa `ShareSheetContent`** con questi stati, uno per ramo di `when (state)`:
  - `Transcribing` e `Cancelling`: `TranscribingBlock` (con il suo pulsante Annulla).
  - `Done`: testo selezionabile e scorrevole, poi `ResultActions(text)`, poi un `Button` pieno "Apri nell'app" (`sheet_open_in_app`) che chiama `onOpenInApp`.
  - `NeedsModel`: testo `sheet_needs_model` e `Button` "Apri nell'app" (`onOpenInApp`).
  - `Error`: il messaggio dell'errore (come in `MainScreen`) e, per `Retry.TRANSCRIBE`, un pulsante "Riprova" che chiama `onRetry`.
  - `Idle`, `Ready`, `Downloading`, `Verifying`: `CircularProgressIndicator` centrale (stati transitori all'apertura).
  - `busyWithOther`: una riga `sheet_busy_other` sopra qualsiasi stato; `memoryWarning` come riga di testo secondario, mai bloccante.
- [ ] **Step 2: Stringhe** `sheet_open_in_app` ("Open in app" / "Apri nell'app"), `sheet_needs_model` ("Download the speech model in the app to transcribe" / "Scarica il modello vocale nell'app per trascrivere"), `sheet_busy_other` ("Another voice message is already being transcribed" / "Un altro vocale è già in lavorazione"), `haptics_label` (Task 4) in entrambe le lingue.
- [ ] **Step 3: Compila** `./gradlew :app:assembleDebug`. Atteso: BUILD SUCCESSFUL.
- [ ] **Step 4: Commit** `feat: share sheet content`.

---

### Task 6: Collega `ShareSheetActivity`

**Files:**
- Modify: `ShareSheetActivity.kt`, `AndroidManifest.xml`
- Test: nessun test JVM; verifica Task 8.

**Interfaces:**
- Consumes: `SbobinaApp.mainViewModel()`, `VM.onAudioShared`, `readSharedAudio`, `sharedAudioDurationMs`, `ShareSheetContent`, `ResultNotifier.ACTION_OPEN_ENTRY`/`EXTRA_ENTRY_ID`, `AppVisibility`, `HapticPrefs`.

- [ ] **Step 1: `onCreate`:** se `savedInstanceState == null`, `readSharedAudio(this, intent)`; se `null`, `finish()` senza altro. Altrimenti `vm.onAudioShared(audio)` e conserva l'esito in uno stato Compose (`busyWithOther = outcome == BUSY_WITH_OTHER`). Poi, in `lifecycleScope`, `sharedAudioDurationMs` → `vm.onAudioDurationKnown(audio.handle, durata)` come faceva `MainActivity`.
- [ ] **Step 2: `setContent`:** `ModalBottomSheet` con `sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)`, contenuto `ShareSheetContent` alimentato da `vm.state`, `vm.memoryWarning()`, `HapticPrefs.enabled`; `onDismissRequest = { finish() }` (nasconde senza annullare). `onRetry = vm::onTranscribeClicked`, `onCancel = vm::onCancelClicked`.
- [ ] **Step 3: `onOpenInApp`:** lancia `MainActivity` con `FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_CLEAR_TOP`; se lo stato è `Done` con `entryId != null`, aggiunge `action = ACTION_OPEN_ENTRY` e `EXTRA_ENTRY_ID`. Poi `finish()`.
- [ ] **Step 4: Visibilità:** `onStart` imposta `AppVisibility.visible = true` e chiama `ResultNotifier.cancelShown(this)`; `onStop` azzera se `!isChangingConfigurations`, identico a `MainActivity`.
- [ ] **Step 5: Schermo acceso:** come in `MainActivity`, `FLAG_KEEP_SCREEN_ON` solo mentre lo stato è `Transcribing`/`Downloading`/`Verifying`.
- [ ] **Step 6: Manifest:** applica gli attributi verificati nel Task 1. **Rimuovi il filtro `ACTION_SEND` da `MainActivity`.**
- [ ] **Step 7: Compila** `./gradlew :app:assembleDebug`. Atteso: BUILD SUCCESSFUL.
- [ ] **Step 8: Commit** `feat: share sheet over the sending app with auto-start, copy, share and open-in-app`.

---

### Task 7: Pulizia di `MainActivity` e "Annulla" nella notifica

**Files:**
- Modify: `MainActivity.kt`, `BusyService.kt`, `res/values*/strings.xml` (`notif_cancel`: "Cancel" / "Annulla")

**Interfaces:**
- Produces: `BusyService.ACTION_CANCEL = "it.intesys.audiototext.CANCEL_WORK"`.

- [ ] **Step 1: `MainActivity`:** elimina `handleShare`, `displayName`, `durationMs` e il ramo `ACTION_SEND` di `handleIntent`; resta il ramo `ACTION_OPEN_ENTRY`. Rimuovi gli import diventati inutili.
- [ ] **Step 2: `BusyService.onStartCommand`:** se `intent?.action == ACTION_CANCEL`, chiama `(application as SbobinaApp).mainViewModel().onCancelClicked()` e ritorna `START_NOT_STICKY` senza ripubblicare la notifica (il servizio si ferma quando `BusyState.busy` torna falso).
- [ ] **Step 3: La notifica di `BusyService`** aggiunge `.addAction(0, getString(R.string.notif_cancel), PendingIntent.getService(this, 0, Intent(this, BusyService::class.java).setAction(ACTION_CANCEL), FLAG_IMMUTABLE))`.
- [ ] **Step 4: Esegui tutta la suite** `./gradlew :app:testDebugUnitTest`. Atteso: PASS.
- [ ] **Step 5: Commit** `refactor: MainActivity no longer takes shares; cancel action on the busy notification`.

---

### Task 8: Verifica su dispositivo e documenti

**Files:**
- Modify: `docs/THREAT_MODEL.md`, `README.md` (sezione condivisione, se descrive l'apertura a schermo intero), `CHANGELOG.md`

- [ ] **Step 1: Installa** `./gradlew :app:installDebug` e percorri questa lista sul telefono con WhatsApp reale, annotando l'esito di ciascuna riga nel messaggio di commit finale:
  1. Condividi un vocale: lo sheet sale sopra WhatsApp e la trascrizione parte da sola.
  2. Il testo compare a segmenti, con un tic per segmento; scegli la costante aptica definitiva (`CLOCK_TICK`, `TEXT_HANDLE_MOVE`, altra) e aggiornala in `Haptics.kt`.
  3. Fine lavoro con sheet aperto: nessuna notifica; Copia e Condividi funzionano.
  4. "Apri nell'app" apre il dettaglio di quella trascrizione.
  5. Tocca fuori dallo sheet a lavoro in corso: torni in WhatsApp, il lavoro continua, a fine lavoro arriva la notifica che apre il dettaglio.
  6. "Annulla" nella notifica ferma il lavoro.
  7. Condividi un secondo vocale a lavoro in corso: lo sheet mostra il primo con la riga di avviso.
  8. Modello non scaricato: lo sheet propone "Apri nell'app" e il download funziona da lì.
  9. Passa al tema scuro con lo sheet aperto: nessun riavvio e nessun avviso spurio.
  10. Tocca "Apri nell'app" appena finisce il lavoro: nessun crash anche se la voce non è ancora in cronologia.
  11. Spegni l'interruttore: nessuna vibrazione; si riaccende senza riavviare.
  12. Chiudi lo sheet **durante** la decodifica iniziale (primi secondi): la trascrizione deve comunque completarsi; se no, riferisci a Giuliano.
- [ ] **Step 2: Aggiorna `THREAT_MODEL.md`:** nuova activity esportata (`ShareSheetActivity`, stessa guardia URI), il testo trascritto si mostra sopra un'altra app (rischio di screenshot/schermo condiviso, nessuna mitigazione nuova), il lavoro ora prosegue senza UI visibile (consumo batteria mitigato da `BusyService` e dall'azione Annulla).
- [ ] **Step 3: `CHANGELOG.md`:** voce "Unreleased" con sheet di condivisione, vibrazione, azione Annulla nella notifica. Il numero di versione e le note di rilascio **non** fanno parte di questo piano.
- [ ] **Step 4: Commit** `docs: threat model and changelog for the share sheet`.
