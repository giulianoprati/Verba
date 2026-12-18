# Sbobina: player con velocità e sensore di prossimità (blocco 2)

Data: 2026-12-18. Stato: bozza da approvare. È il blocco 2 della coda concordata (blocco 1 = share sheet, fatto; blocco 3 = karaoke, da progettare dopo).

## Intento e perché

Giuliano vuole che chi trascrive un vocale possa anche **riascoltarlo dentro l'app**: avviarlo, scegliere la velocità di riproduzione, e quando avvicina il telefono all'orecchio sentirlo dalla capsula auricolare e non dall'altoparlante, per riservatezza (spesso è la voce di terzi). È una funzione che i prodotti concorrenti hanno, e serve ad allinearsi. È anche la base del blocco 3 (evidenziare il testo a tempo di riproduzione).

Per riascoltare bisogna **conservare l'audio**, cosa che oggi l'app non fa e che il README e il threat model (requisito R1) promettono di non fare. Giuliano ha deciso: l'audio viene conservato; un'opzione, scelta dall'utente, cancella gli audio più vecchi di 30 giorni; se l'opzione non è attiva, gli audio restano.

## Obiettivi

- Nel dettaglio di una trascrizione nuova c'è un player: avvio e pausa, barra di avanzamento con posizione e durata, scelta della velocità.
- Con il telefono avvicinato all'orecchio durante la riproduzione, l'audio passa dalla capsula e lo schermo si spegne; allontanandolo torna all'altoparlante.
- L'audio di ogni nuova trascrizione riuscita viene conservato nella memoria privata dell'app, e solo lì.
- Un'opzione "elimina gli audio dopo 30 giorni", spenta di default.
- Il README, il threat model e il changelog dicono la verità sul nuovo comportamento.

## Non-obiettivi (valutati e lasciati fuori)

- Riproduzione in background, notifica multimediale, controlli sulla schermata di blocco.
- Player nello sheet sopra WhatsApp (per ora solo nel dettaglio dell'app).
- Audio per le voci già in cronologia: sono senza audio e restano senza.
- Un'altra durata di scadenza diversa da 30 giorni, o un'impostazione per voce.
- Mostrare lo spazio occupato dagli audio.
- Evidenziazione del testo a tempo (blocco 3).
- Libreria esterna per la riproduzione (Media3/ExoPlayer, valutata e scartata).

## Anti-obiettivi (sarebbe un fallimento anche se "funziona")

- L'audio, che spesso è la voce di terzi, finisce fuori dalla memoria privata: nei backup, in cartelle pubbliche, condiviso, o letto da altre app.
- Una trascrizione annullata, fallita o mai salvata lascia un audio orfano sul telefono.
- Il salvataggio dell'audio (disco pieno, errore di scrittura) fa perdere all'utente il testo che ha aspettato.
- La cancellazione a 30 giorni elimina anche il testo, oppure agisce con l'opzione spenta.
- L'audio esce dalla capsula quando ci sono cuffie o Bluetooth collegati, o lo schermo resta spento e il telefono sembra bloccato.
- Il player crasha o resta muto su un file corrotto o su un audio non riproducibile.
- Una nuova autorizzazione chiesta all'utente a runtime.

## Stato attuale (verificato sul codice)

- `AudioDecoder.decode(uri, isCancelled)` copia l'audio condiviso in `cacheDir` (`share*.audio`), lo decodifica a PCM 16 kHz mono e **cancella la copia nel `finally`**, prima che parta la trascrizione. `SbobinaApp.onCreate` cancella eventuali copie rimaste se il processo muore.
- `MainViewModel` costruisce la `HistoryEntry` a trascrizione finita e la tiene in `pending`; la scrive nella cronologia solo quando il risultato è davvero pubblicato (`published`). Una trascrizione annullata non lascia traccia. Un salvataggio fallito non deve far perdere il testo (`runCatching`).
- `HistoryEntry` è `id, fileName, audioDurationMs, sharedAtMs, transcribedAtMs, text, stats, elapsedMs`. `HistoryStore` ha `add`, `delete(id)`, `clear()`, e `JsonHistoryStore` scrive `history.json` in modo atomico in `filesDir`. `HistoryStores.get(context)` è il singleton di processo.
- `HistoryDetailScreen` (in `ui/HistoryScreens.kt`) mostra nome, date, durata, il testo in un `Box` con `weight(1f)`, poi Copia/Condividi e Elimina con conferma.
- Le preferenze semplici stanno nel file `settings` (`HapticPrefs`); l'interruttore delle vibrazioni è nella schermata principale (`MainScreen`).
- Manifest: `allowBackup="false"`, `fullBackupContent="false"`, `dataExtractionRules` presenti. Permessi dichiarati: INTERNET, FOREGROUND_SERVICE, FOREGROUND_SERVICE_DATA_SYNC, POST_NOTIFICATIONS, REQUEST_INSTALL_PACKAGES. Non c'è `WAKE_LOCK`. minSdk 29, targetSdk 35. Il progetto non ha nessun codice di riproduzione.
- `docs/THREAT_MODEL.md`: **R1 "l'audio non viene mai salvato"**, flussi F3/F4 (copia in cache e decodifica), minaccia T13 (copia in cache se il processo muore). Il README (sezione sulla privacy) ripete la promessa.

## Approcci considerati

- **A. `MediaPlayer` di Android. Scelto da Giuliano.** Nessuna dipendenza nuova. Supporta la velocità senza alterare il tono della voce e i file Opus dei vocali WhatsApp. Per la capsula si cambia l'uso audio e si ricostruisce il player sulla stessa posizione. Costo: le transizioni (posizione, pausa, fine file, cambio uscita) le gestiamo noi, con test.
- **B. Media3 / ExoPlayer.** Più robusto, ma aggiunge una libreria di qualche MB a un'app da 21 MB per un player con play, barra, velocità e capsula. Scartato.
- **C. `AudioTrack` sul PCM già decodificato.** Velocità con un algoritmo nostro e audio conservati molto più grandi. Scartato.

Sulla conservazione dell'audio Giuliano ha scelto: conservare, con scadenza **opzionale** a 30 giorni (opzione C del confronto con "sempre" e "su richiesta").

## Design

### 1. Conservare l'audio

L'audio di una trascrizione **riuscita e salvata in cronologia** viene conservato come file nella memoria privata dell'app (`filesDir`, in una cartella dedicata), identificato dall'`id` della voce. Il file è una copia dei byte condivisi, non il PCM decodificato (i vocali WhatsApp pesano circa 100-150 KB al minuto).

Invarianti:
- **Il file esiste solo se la voce esiste.** Annullamento, errore, "nessun parlato" e salvataggio fallito della cronologia non lasciano file. **Mia scelta:** la copia di lavoro non sta più in `cacheDir`: viene scritta con un nome temporaneo nella cartella degli audio e, solo quando la voce è salvata, rinominata con l'`id` della voce. Se il processo muore a metà, nessuna voce viene salvata (come oggi) e il file temporaneo viene cancellato al prossimo avvio insieme agli orfani. Se l'utente chiude lo sheet o l'app, la trascrizione continua nel servizio e il salvataggio avviene normalmente, audio compreso.
- **Eliminare una voce elimina il suo audio; "Cancella tutta la cronologia" elimina tutti gli audio.**
- **Orfani:** all'avvio dell'app, i file audio senza una voce corrispondente vengono cancellati (come già avviene per le copie in cache).
- **Il testo non dipende dall'audio.** Se la scrittura del file fallisce (disco pieno), la voce viene salvata comunque, senza audio, e il testo resta. Non si mostra un errore per questo.
- **La presenza dell'audio si deduce dal file.** Non serve un nuovo campo in `history.json`, quindi nessuna migrazione e le voci vecchie restano valide.
- **Funziona anche dallo sheet.** Una trascrizione avviata dallo sheet sopra WhatsApp e chiusa prima della fine passa dallo stesso percorso di salvataggio.

### 2. Cancellazione a 30 giorni (opzionale)

Un interruttore "Elimina gli audio dopo 30 giorni", **spento di default**, accanto a quello delle vibrazioni nella schermata principale, persistito nelle preferenze `settings`.
- Spento: non si cancella mai nulla.
- Acceso: si cancellano gli **audio** (non le voci né il testo) con `transcribedAtMs` più vecchio di 30 giorni, a ogni avvio dell'app e subito dopo aver acceso l'interruttore. Attivarlo chiede conferma, perché cancella subito gli audio già vecchi e non si torna indietro ("Gli audio più vecchi di 30 giorni verranno eliminati ora. Le trascrizioni restano.").
- Dopo la cancellazione, il dettaglio di quella voce non mostra il player e basta.
- L'età si misura con l'orologio del telefono (`transcribedAtMs`); chi cambia la data può anticipare o ritardare la cancellazione, ed è accettato.
- La pulizia gira all'avvio e dalla schermata principale, mai mentre il player del dettaglio sta suonando; se un file sparisce comunque sotto il player, il player si ferma senza crash.

### 3. Il player

Nel dettaglio, sopra il testo e sotto i metadati, solo se il file audio esiste: pulsante play/pausa, barra con posizione e durata (m:ss), scelta della velocità.

- **Velocità:** 0,75×, 1×, 1,25×, 1,5×, 2×, senza alterare il tono. L'ultima scelta viene ricordata (preferenze `settings`) e vale per tutte le voci. Cambiare velocità durante la riproduzione è immediato e non perde la posizione.
- **Barra:** trascinabile; a fine file il player torna all'inizio, in pausa.
- **Ciclo di vita:** un solo player alla volta. La riproduzione si ferma quando si esce dal dettaglio o l'app va in secondo piano (nessuna riproduzione in background). Si richiede il focus audio e si mette in pausa se lo si perde (chiamata, altra app).
- **File non riproducibile:** il player non compare o mostra un messaggio breve; nessun crash.
- **Testo e player coesistono:** il layout non spinge fuori schermo Copia/Condividi (come nel dettaglio di oggi, il testo ha il peso e scorre).

### 4. Sensore di prossimità

Attivo solo mentre l'audio **sta suonando** nel dettaglio.
- **Vicino all'orecchio:** l'audio passa dalla capsula auricolare e lo schermo si spegne con il blocco di prossimità del sistema (`PROXIMITY_SCREEN_OFF_WAKE_LOCK`), così le guance non toccano i pulsanti.
- **Lontano:** torna all'altoparlante e lo schermo si riaccende.
- **Posizione mantenuta** nel passaggio; una breve interruzione (fino a circa mezzo secondo) è accettabile.
- **Cuffie, Bluetooth o USB collegati:** non si cambia nulla, l'audio resta dove sta.
- **Pausa, fine file, uscita dal dettaglio, app in background:** sensore e blocco vengono sempre rilasciati.
- **Schermo spento dalla prossimità non è "app in background":** lo spegnimento causato dal blocco di prossimità non deve fermare la riproduzione né rilasciare il sensore. Si ferma solo se l'utente esce davvero dal dettaglio, va alla home, o spegne lo schermo con il tasto di accensione. Va verificato sul telefono che il sistema non consegni `onStop` in quel caso.
- **Già vicino quando si preme play:** si parte dalla capsula (mia scelta: per premere play serve toccare lo schermo, quindi il telefono non è in tasca).
- **Telefoni senza sensore di prossimità:** il player funziona normalmente, senza questa funzione.

### 5. Permessi e documenti

- Nessuna autorizzazione chiesta all'utente a runtime. Per spegnere lo schermo serve però il permesso `WAKE_LOCK`, di tipo normale (concesso all'installazione, senza richiesta). È il primo permesso di questo tipo che l'app dichiara; va scritto nel README. **Mia scelta:** la alternativa senza permesso (coprire lo schermo con un livello nero che ignora i tocchi) è più fragile e non spegne davvero il display. Se il cambio uscita richiedesse anche `MODIFY_AUDIO_SETTINGS` (normale), vale lo stesso e va dichiarato.
- `README.md`: la promessa "audio mai conservato" diventa: l'audio resta solo nella memoria privata, mai nei backup, mai in rete; si cancella con la voce, con la cronologia o, se attivata, dopo 30 giorni.
- `docs/THREAT_MODEL.md`: R1 va riformulato, F3/F4 aggiornati, T13 rivisto (la copia ora può durare), e va aggiunta la minaccia "audio di terzi a riposo nella memoria dell'app" con le sue mitigazioni (cartella privata, nessun backup, nessun accesso esterno, cancellazione con la voce, opzione a 30 giorni, cancellazione degli orfani).
- `CHANGELOG.md`: voce Unreleased.

## Cosa resta al costruttore

- Dove e come viene tenuta la copia tra decodifica e salvataggio, e il nome del file.
- Il meccanismo esatto per far passare `MediaPlayer` dalla capsula (attributi d'uso audio, modo audio, route) e il rilevamento di cuffie/Bluetooth.
- Se estrarre il controllo del player in una classe testabile con JVM (stati, posizione, cambio uscita) e come fare la cancellazione dei file con orologio finto nei test.
- Aspetto della barra e della scelta velocità, nel tema esistente.
- Le stringhe in italiano e in inglese.

## Verifica

- Test JVM: invarianti di conservazione (nessun file senza voce, orfani, cancellazione con la voce e con "cancella tutto", salvataggio fallito senza perdere il testo), cancellazione a 30 giorni (opzione spenta non cancella, accesa cancella solo audio vecchi e non il testo), lista delle velocità e preferenza ricordata, macchina a stati del player.
- Sul telefono (a mano o via adb): riproduzione, velocità, barra, uscita dalla capsula con il telefono all'orecchio, schermo che si spegne e si riaccende, cuffie collegate, voce senza audio (vecchia), file audio rimosso a mano, chiamata che interrompe.
- Il blocco di prossimità e l'uscita dalla capsula con il sensore reale non si provano con i test JVM; la prova è sul telefono.

## Rischi

- **Cambio uscita audio:** su alcuni telefoni il passaggio capsula/altoparlante ha comportamenti diversi. Va provato sul Pixel; su altri dispositivi resta un'ipotesi.
- **Disco pieno:** gestito senza perdere il testo, ma l'utente non sa che l'audio non è stato conservato.
- **Voci con audio già conservato da versioni di sviluppo:** non esistono, la funzione è nuova.
