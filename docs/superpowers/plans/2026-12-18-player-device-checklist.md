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
