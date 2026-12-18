# Sbobina: bottom sheet sulla condivisione (blocco 1)

Data: 2026-12-18. Stato: da approvare.

Primo di quattro blocchi di lavoro, nell'ordine deciso con Giuliano:

1. **Bottom sheet sopra WhatsApp, con vibrazione per segmento** (questo documento)
2. Player con velocità e sensore di prossimità, con conservazione dell'audio
3. Karaoke per frase (tempi dei segmenti salvati in cronologia)

Ciascun blocco ha il suo design e il suo piano. I blocchi 2 e 3 non sono progettati qui.

## Intento e perché

Oggi, condividendo un vocale con Sbobina, l'app si apre a schermo intero e porta l'utente fuori da WhatsApp: deve poi premere "Trascrivi" e tornare indietro a mano. Giuliano vuole che la trascrizione sia **percepita come un tutt'uno con WhatsApp**: l'utente condivide il vocale, vede un pannello salire dal basso sopra la chat (WhatsApp resta parzialmente visibile), la trascrizione parte da sola e il testo compare man mano. È la funzionalità a più alto impatto e quella che posiziona Sbobina rispetto ai concorrenti (riferimento: screenshot di un'app concorrente con pannello sopra WhatsApp).

## Obiettivi

- Ogni condivisione `audio/*` apre un pannello (bottom sheet) sopra l'app mittente, senza portare l'utente fuori da essa.
- La trascrizione parte da sola all'apertura del pannello, se il modello è già scaricato.
- Il testo compare nel pannello man mano che arrivano i segmenti, con un leggero feedback aptico a ogni nuovo segmento.
- A trascrizione finita l'utente può: **copiare** il testo, **condividerlo**, **aprire l'app a schermo intero sul dettaglio** di quella trascrizione.
- Se l'utente chiude il pannello a lavoro in corso, il lavoro continua e a fine lavoro arriva la notifica già esistente, che apre il dettaglio.

## Non obiettivi

- Riassunto ("In poche parole…") e traduzione, presenti nello screenshot concorrente. Fuori da questo blocco.
- Player, velocità, prossimità, karaoke (blocchi 2 e 3).
- Una finestra flottante con permesso "mostra sopra altre app".
- Trascrivere più audio in parallelo.

## Anti-obiettivi (sarebbe un fallimento anche se "funziona")

- Il pannello porta l'utente a schermo intero in Sbobina, o lo fa uscire dalla chat di WhatsApp.
- Sheet e app completa mostrano stati diversi della stessa trascrizione.
- Una trascrizione già pagata in tempo e batteria viene persa perché l'utente ha chiuso il pannello.
- Vibrazione fastidiosa (continua, troppo frequente) o non spegnibile.

## Stato attuale (verificato sul codice)

- `MainActivity` è `singleTask`, portrait, e riceve `ACTION_SEND` `audio/*`. In `handleShare` applica una guardia confused-deputy (accetta solo `content://`, rifiuta l'authority `<package>.logs`) che va mantenuta.
- Tutto lo stato di trascrizione è in `MainViewModel` (`ui/MainViewModel.kt`), creato con `by viewModels` e quindi legato a `MainActivity`. Il suo `onCleared()` **annulla** la trascrizione nativa. Un secondo `MainViewModel` creato da un'altra activity sarebbe una trascrizione separata, con proprio stato e propria RAM.
- Il lavoro gira in `viewModelScope`; il solo modello di "lavoro in corso" a livello di processo è `BusyState.busy` e `BusyService` (foreground service `dataSync`), che tiene vivo il processo e si ferma da solo.
- `ResultNotifier.notifyIfInBackground` notifica solo se `AppVisibility.visible` è falso (impostato in `onStart`/`onStop` di `MainActivity`). La notifica apre `MainActivity` con `ACTION_OPEN_ENTRY` + id voce, che il codice già gestisce in `handleIntent`.
- `onSegment(text, endMs)` arriva dal motore a ogni frase chiusa e aggiorna `UiState.Transcribing.partialText`.
- Oggi la trascrizione parte con un tap su "Trascrivi" (stato `Ready`); `onAudioReceived` viene ignorato se l'app è occupata.
- Compose + Material3 già in uso (BOM 2024.10.01). Tema `Theme.AudioToText` non trasparente. minSdk 29, targetSdk 35.
- `docs/THREAT_MODEL.md` è l'analisi di sicurezza dell'app. Requisito **R1: l'audio non viene mai salvato** (copia temporanea in cache, cancellata dopo la decodifica). Questo blocco non lo tocca; il blocco 2 sì (vedi Questioni aperte).

## Approcci considerati

- **A. Activity trasparente separata + trascrizione a livello di app. Scelto.** Nuova `ShareSheetActivity` con tema trasparente, in task proprio, che mostra un `ModalBottomSheet`. La trascrizione si sposta fuori dall'activity, a livello di processo; sheet e app completa osservano lo stesso stato. "Apri nell'app" lancia `MainActivity` sul dettaglio. Costo: modifica strutturale di `MainViewModel`. Vantaggio: una sola fonte di verità, e il lavoro sopravvive alla chiusura di qualsiasi schermata.
- **B. Stessa `MainActivity`, resa trasparente.** Scartato: `singleTask` + task principale la riportano comunque a schermo intero fuori da WhatsApp; è il comportamento da evitare.
- **C. Overlay con `SYSTEM_ALERT_WINDOW`.** Scartato: permesso invasivo, problemi di Play Store, e dà l'effetto "corpo estraneo" opposto al tutt'uno voluto.

Giuliano ha scelto A.

## Design

### 1. Trascrizione a livello di app

La logica di `MainViewModel` resta com'è; cambia **chi la possiede**. Tecnica consigliata (scelta del progettista, il costruttore può proporre altro): `SbobinaApp` implementa `ViewModelStoreOwner` e le due activity ottengono l'**unica** istanza con `ViewModelProvider(app, MainViewModel.Factory(app))`. In questo modo `viewModelScope` vive quanto il processo, `onCleared()` non scatta più, e `MainViewModelTest` resta quasi invariato.

Conseguenze volute:
- Chiudere sheet o app **non annulla** più la trascrizione. Va rimosso o disinnescato il commento/comportamento "Activity gone: stop the blocking native call". L'annullamento resta solo esplicito (pulsante "Annulla").
- Il processo resta vivo grazie a `BusyService` (invariato). **Scelta del progettista:** aggiungere un'azione "Annulla" alla notifica del foreground service, perché a sheet e app chiusi non c'è altra UI per fermare il lavoro.
- Una nuova condivisione mentre il lavoro è in corso **non** lo sostituisce (comportamento attuale di `onAudioReceived`). Il pannello mostra lo stato del lavoro in corso, con una riga che dice che un altro audio è già in elaborazione.

### 2. `ShareSheetActivity`

- Dichiarata nel manifest con `exported=true`, il filtro `ACTION_SEND` + `audio/*` (che **si toglie** da `MainActivity`, altrimenti nel selettore di Android compare Sbobina due volte; ogni condivisione va così al pannello), tema trasparente senza animazioni di finestra a schermo intero, portrait, `excludeFromRecents`.
- **Da verificare con uno spike su dispositivo reale con WhatsApp, come primo passo del piano:** quale combinazione di `launchMode` (standard), `taskAffinity` e flag fa sì che l'activity compaia **sopra WhatsApp senza portare un task Sbobina in primo piano**. L'ipotesi è che un'activity standard con tema traslucido lanciata da selettore di condivisione resti nel task del mittente; non è stata provata. Se l'ipotesi è falsa, questo è il rischio principale del blocco: va riferito a Giuliano prima di proseguire.
- Applica la stessa guardia confused-deputy di `MainActivity.handleShare`. Estrarla in una funzione condivisa, non duplicarla.
- All'arrivo dell'intent: legge nome e durata, chiama `onAudioReceived`, e se il modello è pronto chiama subito `onTranscribeClicked`. Non c'è più il tap su "Trascrivi" nel flusso da condivisione.
- Visibilità: `AppVisibility.visible` deve essere vera anche con lo sheet in primo piano, così la notifica di fine lavoro non compare se l'utente sta guardando il risultato.
- Il permesso di lettura dell'URI condiviso dura finché l'activity ricevente vive. Quindi la lettura dell'audio (oggi la decodifica copia in cache e legge all'avvio) deve cominciare **prima** che l'utente possa chiudere il pannello; il costruttore verifichi cosa succede se il pannello è chiuso durante la decodifica.

### 3. Contenuto del pannello

Il pannello ha, dall'alto: titolo "Sbobina" (stile dello screenshot di riferimento), area del testo, barra di azioni. Stati:

| Stato | Cosa si vede |
|---|---|
| Trascrizione in corso | Avanzamento (indeterminato finché non esiste un valore), testo parziale che cresce, pulsante "Annulla" |
| Finito | Testo completo scorrevole; azioni: Copia, Condividi, "Apri nell'app" |
| Modello non scaricato | Messaggio e pulsante che apre `MainActivity` dove avviene il download (il download resta nell'app; non lo si fa dal pannello) |
| Errore / nessun parlato | Messaggio già esistente (`UiState.Error`) e, se previsto, "Riprova" |
| Altro audio già in lavorazione | Riga informativa sopra lo stato in corso |

Altezza: il pannello si apre a circa due terzi dello schermo (WhatsApp visibile sopra) e non a tutto schermo; l'utente può trascinarlo. Un tocco fuori o il gesto di chiusura **nascondono** il pannello senza annullare (il lavoro continua, notifica a fine lavoro).

Dimensioni, spaziature e colori seguono lo screenshot di riferimento ma il tema è quello già in uso nell'app (colori dinamici Material You). Qualsiasi avviso di memoria (`memoryWarning()`) si mostra come riga, ma non blocca mai l'avvio, come oggi.

Il testo mostrato nel pannello non è nella notifica (come oggi: la notifica non contiene mai il testo).

### 4. "Apri nell'app"

Lancia `MainActivity` con `ACTION_OPEN_ENTRY` + id voce (percorso già esistente per la notifica) e chiude il pannello. Se la trascrizione è ancora in corso e la voce non esiste, `MainActivity` apre la schermata principale che mostra lo stato in corso (lo stato è condiviso, quindi coerente).

### 5. Vibrazione per segmento

- Un tic leggero a ogni `onSegment` (una frase, ogni pochi secondi), **non** a ogni carattere né a ogni parola.
- Implementazione: `View.performHapticFeedback` (nessun permesso, rispetta le impostazioni dell'utente), nel composable che mostra il testo parziale, quindi vale per pannello **e** per la schermata principale.
- Interruttore "Vibrazione durante la trascrizione" nelle impostazioni, **attivo di default**. Dove viva l'interruttore lo decide il costruttore secondo la UI delle impostazioni esistente; se non ce n'è una adatta, un semplice interruttore nella schermata principale.
- La costante aptica (`CLOCK_TICK`, `TEXT_HANDLE_MOVE` o altra) va scelta provando sul telefono di Giuliano; su motori deboli può essere quasi impercettibile.

### 6. Test e verifica

- JVM: `MainViewModelTest` aggiornato al nuovo possesso; test della scelta "parte da solo se il modello è pronto, mostra l'azione download altrimenti"; test che la chiusura della UI non annulla il lavoro.
- Il comportamento sopra WhatsApp (traslucenza, task, notifica) non è verificabile con test JVM: lo si verifica a mano su dispositivo e lo si dichiara nel resoconto.
- Aggiornare `docs/THREAT_MODEL.md` per la nuova activity esportata e per il fatto che il testo si mostra sopra un'altra app (screenshot/schermo condiviso).

## Cosa resta al costruttore

- Tecnica esatta per spostare la trascrizione a livello di processo (quella consigliata o altra).
- Combinazione precisa di launch mode / affinity / flag / tema (dopo lo spike).
- Layout, animazioni e costante aptica.
- Posizione dell'interruttore della vibrazione.
- Testo dei messaggi nuovi (italiano, con le stringhe localizzate esistenti).

## Questioni aperte (per i blocchi successivi)

- **Blocco 2 e requisito R1 del threat model ("l'audio non viene mai salvato")**: per riascoltare l'audio nel player va conservato nella memoria dell'app. Questo contraddice una promessa scritta nel README e nel threat model. Va deciso se l'audio si conserva sempre, solo su richiesta, o con scadenza, e il README va riformulato. Non si decide qui.
- Eventuale riassunto e traduzione nel pannello: valutazione futura.
