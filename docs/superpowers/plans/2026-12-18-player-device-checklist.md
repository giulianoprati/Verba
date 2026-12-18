| 4b | Con una registrazione a campionamento basso (es. WAV a 22 kHz) scegliere 2x: la riproduzione continua, ricade a 1x e il chip velocità mostra 1x. | |
# Player: verifiche manuali su dispositivo

Controlli da eseguire a mano su un Pixel con la build di `feat/player` (`./gradlew :app:installDebug`). Annotare l'esito di ogni riga nella colonna "Esito". Nessuno di questi controlli è ancora stato eseguito.

I punti 5, 6 e 7 richiedono il sensore di prossimità reale: **da fare a mano con il telefono all'orecchio**. I punti 10, 11, 12, 14 usano `adb` (pacchetto `it.intesys.audiototext`, build debug).

Comandi utili:

```
adb shell run-as it.intesys.audiototext ls -la files/audio
adb shell run-as it.intesys.audiototext rm files/audio/<id>.audio
adb shell run-as it.intesys.audiototext cat files/history.json
```

Per modificare `history.json` (punto 12): chiudere prima l'app con `adb shell am force-stop it.intesys.audiototext`, poi copiare il file sul PC (`adb exec-out run-as it.intesys.audiototext cat files/history.json > history.json`), cambiare `transcribed` della voce con un valore di più di 30 giorni fa (millisecondi Unix), e rimetterlo (`adb push history.json /data/local/tmp/h.json` seguito da `adb shell run-as it.intesys.audiototext cp /data/local/tmp/h.json files/history.json`). Riaprire poi l'app.

| # | Controllo | Esito |
|---|---|---|
| 1 | Condividi un vocale da WhatsApp: a trascrizione finita il dettaglio della voce nuova ha il player. | |
| 2 | Una voce vecchia (fatta prima di questa versione) non ha il player e il suo testo è intatto. | |
| 3 | Play/pausa funzionano, la barra si trascina, a fine file il player torna a 00:00 in pausa. | |
| 4 | Le cinque velocità (0.75, 1, 1.25, 1.5, 2) funzionano, il tono non cambia, la scelta resta dopo aver chiuso e riaperto il dettaglio. | |
| 5 | **Da fare a mano con il telefono all'orecchio.** Durante la riproduzione, telefono all'orecchio: l'audio esce dalla capsula e lo schermo si spegne. Telefono allontanato: altoparlante e schermo acceso. | |
| 6 | **Da fare a mano con il telefono all'orecchio.** Lo schermo spento dalla prossimità **non** ferma l'audio. | |
| 7 | **Da fare a mano con il telefono all'orecchio.** Con cuffie o Bluetooth collegati non c'è passaggio alla capsula, anche all'orecchio. | |
| 8 | Con il telefono lontano dall'orecchio, il tasto di accensione e il tasto home fermano la riproduzione. Limite noto e accettato: con il telefono vicino, uno schermo spento col tasto di accensione non è distinguibile da uno spento dalla prossimità, quindi la riproduzione continua. Uscire dal dettaglio con Indietro, o col tasto Elimina, ferma la riproduzione. | |
| 9 | Una chiamata in arrivo mette in pausa. | |
| 10 | Con `adb shell run-as it.intesys.audiototext rm files/audio/<id>.audio` rimuovere il file di una voce, poi aprire il suo dettaglio: nessun crash. | |
| 11 | "Elimina" una voce: il suo file in `files/audio` sparisce. "Cancella cronologia": la cartella `files/audio` è vuota (`adb shell run-as it.intesys.audiototext ls files/audio`). | |
| 12 | Interruttore "Elimina gli audio dopo 30 giorni" spento: nessun audio viene cancellato per età. Acceso: compare il dialogo di conferma, poi spariscono solo gli audio vecchi e il testo resta. Simulare l'età con `transcribed` modificato in `history.json` (app chiusa con `force-stop`, vedi sopra). | |
| 13 | Annullare una trascrizione non lascia nessun file in `files/audio`. | |
| 14 | Dopo aver forzato la chiusura e riavviato l'app, `files/audio` non contiene file `.part` (né file `.audio` senza voce corrispondente). | |
| 15 | Sheet sopra WhatsApp chiuso a metà lavoro: la voce finale ha comunque il suo audio e il player. | |

Limiti noti da tenere presenti (non sono difetti da segnalare): (a) schermo spento con il tasto di accensione a telefono vicino non ferma l'audio (punto 8); (b) a disco pieno il testo viene salvato ma l'audio può non essere conservato, e la voce resta senza player.

## Redesign Material 3 Expressive — verifiche su dispositivo

Controlli da eseguire a mano con la build di `feat/m3-expressive` (`./gradlew :app:installDebug`). Annotare l'esito di ogni riga nella colonna "Esito". Nessuno di questi controlli è ancora stato eseguito. Le impostazioni (vibrazione, scadenza audio) ora si aprono da ⋮ → Impostazioni, un tocco più in profondità di prima.

| # | Controllo | Esito |
|---|---|---|
| R1 | L'app si avvia e tutte le schermate sono leggibili con tema chiaro e con tema scuro (cambiare il tema di sistema anche ad app aperta). | |
| R2 | Android < 12 (senza colori dinamici): si usa la palette di ripiego, i contrasti restano buoni, nessun crash. Con Android 12+ i colori seguono lo sfondo. | |
| R3 | Dimensione carattere di sistema al 200%, schermata principale: nulla è tagliato, Trascrivi / Copia / Condividi / Annulla restano sempre raggiungibili (scorrendo se serve). | |
| R4 | Dimensione carattere al 200%, player (nel dettaglio): play/pausa, ±10 s, pulsante della velocità (apre un menu) e barra restano utilizzabili e visibili. | |
| R5 | Dimensione carattere al 200%, dettaglio: testo, azioni Copia/Condividi/Elimina raggiungibili. | |
| R6 | Dimensione carattere al 200%, sheet di condivisione: nulla è tagliato; nei vari stati restano raggiungibili Annulla (durante la trascrizione), Copia / Condividi (a risultato pronto), Riprova e "Apri nell'app". | |
| R7 | Animazioni di sistema disattivate (Opzioni sviluppatore o "Rimuovi animazioni"): l'onda del player e gli indicatori di avanzamento non danno problemi, le transizioni tra schermate non si rompono, nessuna schermata resta a metà. | |
| R8 | Trascrizione lunghissima: la scheda del risultato e il testo in streaming non spingono mai le azioni fuori dallo schermo; il testo scorre dentro la scheda. | |
| R9 | Gesto indietro predittivo (Android 14+): Dettaglio → Cronologia → Principale. Il testo di ricerca e la posizione di scorrimento della cronologia sono conservati. L'anteprima con riduzione di scala ("scale-down") durante il gesto è attesa. | |
| R10 | Schermata principale, stato inattivo senza audio (stato vuoto): il messaggio che invita a condividere un audio verso l'app è chiaro (è solo un testo, non c'è un pulsante per scegliere il file). | |
| R11 | Stato pronto (audio scelto): il pulsante principale Trascrivi è nella barra in basso ed è attivo. | |
| R12 | Stato modello da scaricare: indicazione e pulsante di download. | |
| R13 | Stato download in corso: percentuale e barra ondulata visibili, con l'avviso di tenere l'app aperta (non esiste un'azione per annullare il download). | |
| R14 | Stato verifica del modello. | |
| R15 | Stato trascrizione in corso: avanzamento ondulato, testo in streaming, Annulla disponibile. | |
| R16 | Stato annullamento in corso. | |
| R17 | Stato risultato: Copia e Condividi funzionano, il testo si può selezionare. | |
| R18 | Ogni tipo di errore mostra il suo messaggio e, dove previsto, il pulsante Riprova che funziona. | |
| R19 | Impostazioni raggiungibili da ⋮ → Impostazioni; interruttore vibrazione funzionante. | |
| R20 | Interruttore "Elimina gli audio dopo 30 giorni": quando lo si ACCENDE compare il dialogo di conferma (Annulla lo lascia spento); spegnerlo non chiede conferma. | |
| R21 | Cronologia: ricerca, apertura di una voce, elimina una voce, elimina tutto con dialogo di conferma, barra superiore che si comprime scorrendo. | |
| R22 | Dettaglio: play/pausa, trascinamento della barra, ±10 s, la velocità scelta dal menu resta dopo aver chiuso e riaperto il dettaglio. | |
| R23 | Dettaglio con file audio mancante: compare "audio non disponibile" senza crash. | |
| R24 | Dettaglio: copia, condividi, elimina funzionano. | |
| R25 | Statistiche con 0 voci e con molte voci: layout corretto, nessun valore tagliato. | |
| R26 | Condividere un audio da un'altra app: lo sheet si apre sopra l'app mittente (traslucido, maniglia di trascinamento, scheda del file). Si può avviare e annullare la trascrizione; compaiono risultato ed errore correttamente. | |
| R27 | Dialogo di aggiornamento forzato: tutti gli stati (disponibile, download, errore, installazione) sono leggibili e ben formattati. | |
| R28 | Dialogo di segnalazione crash: si apre e si chiude correttamente. | |
| R29 | TalkBack: il tasto play/pausa annuncia "Play/Pausa, pulsante"; il valore della barra è leggibile; tutti i pulsanti con sola icona hanno un'etichetta. | |
| R30 | Sheet di condivisione, risultato lungo con testo selezionabile: lo scorrimento annidato della scheda risultato funziona (si scorre il testo, non lo sheet per errore). | |
| R31 | Dettaglio con file audio presente, telefono normale: la scheda del player è intera (riga play/pausa e pulsante velocità visibili) senza scorrere. Al 200% di carattere la scheda dei metadati scorre al suo interno ma il player resta intero. | |
| R32 | Dettaglio: eliminare la voce non mostra mai, nemmeno per un istante, il testo "Questa trascrizione non esiste più." durante il ritorno alla cronologia. | |

## Cronologia come home — verifiche su dispositivo

Controlli da eseguire a mano con la build di `feat/history-home` (`./gradlew :app:installDebug`). Annotare l'esito di ogni riga nella colonna "Esito". Nessuno di questi controlli è ancora stato eseguito.

| # | Controllo | Esito |
|---|---|---|
| R33 | Avvio dall'icona con cronologia piena: si vede subito la lista delle voci (barra superiore con statistiche e ⋮), senza passare da altre schermate. | |
| R34 | Avvio dall'icona con cronologia vuota: compaiono il fiore e il messaggio di invito, senza barra di ricerca. | |
| R35 | Avvio dall'icona dopo una trascrizione conclusa (risultato non ancora chiuso): si vede la lista, con la voce nuova in cima. | |
| R36 | Dalla notifica di risultato o da "Apri nell'app" del foglio di condivisione si apre il dettaglio della voce, e Indietro porta alla home (non a un risultato vecchio). | |
| R37 | Dettaglio aperto dalla home, poi freccia indietro: si torna alla home. Ripetere con il gesto indietro. | |
| R38 | Dalla home: eliminare una voce dal dettaglio (si torna alla home, la voce non c'è più) e "Elimina tutta la cronologia" da ⋮ (dialogo di conferma, poi stato vuoto con fiore e messaggio). | |
| R39 | Ricerca dalla home: filtra le voci (senza distinzione di accenti e maiuscole), il testo si può cancellare, nessun risultato mostra un messaggio chiaro. | |
| R40 | ⋮ → Impostazioni: il foglio contiene la scelta del modello e la versione dell'app, oltre a vibrazione e scadenza audio; cambiare modello funziona. | |
| R41 | Intestazioni di giorno "Oggi", "Ieri" e data per i giorni precedenti. Lasciare l'app in background oltre la mezzanotte e riaprirla: le etichette si aggiornano (le voci di "Oggi" diventano "Ieri"). | |
| R42 | **Da verificare.** Toccare l'icona dell'app già in esecuzione in background (con un risultato concluso o una trascrizione in corso): dovrebbe mostrare la home con il suo stato attuale. L'azzeramento del risultato concluso avviene solo con un nuovo intent di lancio, quindi il comportamento qui potrebbe differire: annotare cosa si vede. Tornando da Recenti (non dall'icona) si vede per scelta il risultato dell'ultima condivisione. | |
| R43 | Dimensione carattere al 200% sulla home: titolo, icone della barra e intestazioni di giorno non sono tagliati; la lista scorre. | |
| R44 | Tema chiaro: home, intestazioni di giorno, stato vuoto e foglio Impostazioni sono leggibili e con buon contrasto. | |
| R45 | Condividere un vocale, annullarlo nel foglio, poi aprire l'app dall'icona: si vede la home (nessuna scheda "Trascrivi" rimasta). Lo stesso dopo una condivisione in cui non si trova parlato. | |
