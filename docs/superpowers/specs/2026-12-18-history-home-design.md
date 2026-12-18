# La cronologia come schermata iniziale — design

## Perché
Aprendo l'app dall'icona oggi si vede una schermata quasi vuota ("Condividi un vocale con questa app").
Il lavoro di trascrizione parte dal foglio di condivisione, quindi chi apre l'app a mano lo fa quasi sempre
per **rileggere le trascrizioni recenti**. Oggi servono due tocchi (icona cronologia, poi la voce).
Obiettivo: all'avvio si vedono subito le trascrizioni più recenti, a un tocco dalla lettura.

## Obiettivi / non obiettivi
- Obiettivo: lista delle trascrizioni come schermata iniziale, le più recenti in alto, con ricerca.
- Non obiettivo: cambiare il dettaglio (player, testo), le statistiche, il foglio di condivisione, la logica
  di trascrizione/download o il modello dati.
- Anti-obiettivo: perdere uno stato che oggi la schermata principale mostra (audio pronto, trascrizione in
  corso, risultato, errore, download del modello).

## Approcci considerati
- **A. Cronologia come home (scelto, proposto):** la lista sostituisce la schermata vuota.
- B. Schermata attuale più le ultime 5 voci: due schermate simili e un tocco in più per vedere tutto.
- C. Barra di navigazione in basso (Cronologia / Statistiche / Impostazioni): troppo per tre voci.

## Design
**Quando si vede la lista.** La schermata principale resta quella di oggi in ogni stato di lavoro (audio
pronto, trascrizione in corso, risultato, errore, download/verifica del modello, modello mancante). Cambia
solo lo stato a riposo (`UiState.Idle`, nessun audio): invece dello stato vuoto compare la lista.

**La lista (stato a riposo).**
- Titolo "Sbobina" nella barra in alto che si comprime allo scorrimento; sotto, la barra di ricerca.
- Le card di oggi (data, file · durata, anteprima di 2 righe), dalla più recente, con intestazioni di
  giorno ("Oggi", "Ieri", poi la data) per rendere evidente il "recente".
- Tocco su una card: dettaglio come oggi; il tasto indietro torna alla lista (il suo stato di ricerca e
  scorrimento si conserva, come oggi).
- Cronologia vuota: resta lo stato vuoto attuale (fiore + "Condividi un vocale…").

**Barra in alto.** Statistiche e menu ⋮. Il menu contiene Impostazioni ed "Elimina tutta la cronologia" (con la
conferma di oggi). Scompare l'icona cronologia con il badge, e con lei la schermata `Screen.History` separata.

**Piè di pagina.** Versione e "Modello: …" non stanno più in fondo a una lista: passano nel foglio
Impostazioni (riga "Modello" che apre il selettore, versione in fondo). Questa è una mia scelta.

**Indietro.** Dalla lista l'app si chiude. Da dettaglio e statistiche si torna alla lista.

## Lasciato a chi costruisce
Come mostrare, sopra la lista, un eventuale audio pronto o una trascrizione in corso quando si torna
all'app senza passare dallo stato a riposo; il raggruppamento per giorno (formato esatto delle date);
l'aggiornamento di test e checklist su dispositivo.
