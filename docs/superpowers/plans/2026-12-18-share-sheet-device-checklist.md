# Share sheet: verifiche manuali su dispositivo

Controlli da eseguire a mano su un telefono reale con WhatsApp (`./gradlew :app:installDebug`). Annotare l'esito di ogni riga. Nessuno di questi controlli è ancora stato eseguito.

0. Spike del Task 1: lo sheet compare sopra WhatsApp, "indietro" torna alla chat, Sbobina non compare nei Recenti (altrimenti ritoccare `launchMode`/`taskAffinity` di `ShareSheetActivity` nel manifest).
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
13. "Apri nell'app" dallo sheet con modello non scaricato → download → Trascrivi: riesce (il permesso di lettura dell'URI viene inoltrato).
14. "Annulla" dallo sheet o dalla notifica: lo sheet mostra "Trascrizione annullata" con il pulsante Trascrivi, non uno spinner.
15. "Apri nell'app" durante una trascrizione: se il lavoro finisce con MainActivity a schermo, nessuna notifica "Trascrizione pronta".

Nota: la costante aptica in `ui/Haptics.kt` (`CLOCK_TICK`) è provvisoria e va confermata o cambiata sul telefono (punto 2).
