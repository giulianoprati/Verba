# Sbobina: ridisegno completo in Material 3 Expressive

Data: 2026-12-18. Stato: bozza da approvare.

## Intento e perché

Giuliano trova l'interfaccia "grezza e semplice" e il player brutto da vedere. Vuole "una vera esperienza Android 17". Nella documentazione non ho trovato nulla di specifico su Android 17: Giuliano ha confermato che intende **Material 3 Expressive**, il linguaggio visivo corrente di Android (forme, movimento e colori più marcati, componenti nuovi).

Oggi l'app usa Compose con Material 3, ma solo come componenti grezzi. Verificato nel codice: nessun `Scaffold`, nessuna `TopAppBar`, nessuna `Card`, nessuna icona; il menu "⋮" e "Indietro" sono `TextButton` con testo; il tema XML parte da `android:Theme.DeviceDefault`; il player (`PlayerBar.kt`) ha play come pulsante di testo, `Slider` di default e una riga di `FilterChip` per la velocità.

## Obiettivi

- Tutte le schermate seguono Material 3 Expressive: struttura (barre, superfici), forme, movimento, tipografia e colore.
- Il player diventa il pezzo più curato: pulsante play grande, cursore ondulato, salto ±10 s, velocità in un selettore.
- Colori dinamici dallo sfondo del telefono (già presenti, da mantenere), tema chiaro/scuro.
- Gesto indietro con anteprima (predictive back).
- Nessun cambiamento di comportamento: trascrizione, cronologia, player (logica), aggiornamenti, share sheet e notifiche funzionano come oggi.

## Non-obiettivi

- Nuove funzioni. Export, traduzione e pulizia del testo (spec `sbobina-pro-design`) restano a parte: questa spec deve solo lasciare nel dettaglio un posto naturale per le loro azioni.
- Riscrittura della navigazione con `Navigation Compose`. Resta la macchina a stati `Screen` in `HistoryViewModel` (approccio C scartato: costa molto e si vede poco in un'app di poche schermate).
- Layout per tablet e schermi pieghevoli. Si tiene un layout che non si rompe, senza progettazione dedicata.
- Cambiare logica del player (`PlayerController`, `MediaPlayerEngine`) o del dominio.
- Nuovo logo o nuova icona dell'app.

## Anti-obiettivi (fallimento anche se "funziona")

- Regressioni di comportamento (stato di trascrizione, schermo sempre acceso durante il lavoro, notifiche, apertura dalla share sheet).
- Nuove dipendenze non verificate o che indeboliscono il controllo delle dipendenze (`gradle/verification-metadata.xml`).
- APK molto più pesante.
- Animazioni che non si possono ridurre: devono rispettare "rimuovi animazioni" di sistema.
- Perdita di accessibilità oggi presente (ruoli `RadioButton`, testo selezionabile, `contentDescription` sulle icone).

## Vincoli verificati

- Stack attuale: AGP 8.7.3, Kotlin 2.0.21, Gradle 8.10.2, `compileSdk 35`, Compose BOM 2024.10.01, `minSdk 29`.
- `isMinifyEnabled = false` anche in release: ogni libreria entra intera nell'APK.
- `gradle/verification-metadata.xml` elenca 354 componenti con checksum: ogni dipendenza nuova o aggiornata richiede di rigenerarlo e rivederlo.
- Le schermate sono `MainScreen`, `HistoryListScreen`, `HistoryDetailScreen`, `StatsScreen`, `UpdateDialog`, `ShareSheetContent` (dentro `ShareSheetActivity`) e il dialog del crash report in `MainActivity`.
- Navigazione: stato `Screen` (Main, History, Stats, Detail) in `HistoryViewModel` più `BackHandler`.
- Il file `docs/superpowers/specs/2026-12-18-sbobina-pro-design.md` è in lavorazione e non ancora committato. Su `feat/player` ci sono modifiche non committate a `MediaPlayerEngine.kt`, `PlayerController.kt` e `PlayerControllerTest.kt`.

## Approcci considerati

- **A. Ritocco** (tema, Card, icone, struttura invariata): rapido, ma l'impianto resta semplice. Scartato.
- **B. Ridisegno completo in M3 Expressive** su navigazione esistente. **Scelto da Giuliano.**
- **C. B più `Navigation Compose` e layout adattivi**: costo alto, effetto visibile piccolo. Scartato.

## Design

### Fondamenta

1. **Toolchain e librerie.** Aggiornare Compose/Material 3 a una versione che include i componenti Expressive (la 1.5.0 risulta stabile nelle note di rilascio). Questo può richiedere `compileSdk` più alto e AGP/Kotlin più recenti: il builder lo verifica per prima cosa, in un passo isolato con build e test verdi, prima di toccare la UI. Rigenerare `verification-metadata.xml` e rivedere il diff.
2. **Tema.** `MaterialExpressiveTheme` con `MotionScheme.expressive()`, colori dinamici come oggi (fallback chiaro/scuro), forme e tipografia dal tema. Un solo `SbobinaTheme` usato da `MainActivity` e `ShareSheetActivity` (oggi duplicano la costruzione dello schema colori). Tema XML con genitore Material, così lo splash e lo sfondo di avvio sono coerenti.
3. **Icone.** Niente `material-icons-extended` (senza minify gonfia l'APK). Si usa `material-icons-core` più circa 15 vettori importati come drawable per quelle che mancano (play, pausa, ±10 s, cronologia, statistiche, condividi, copia, elimina, indietro, ecc.). *Scelta mia.*
4. **Predictive back.** `android:enableOnBackInvokedCallback="true"` e transizioni tra schermate guidate dal gesto, al posto del solo `BackHandler`.
5. **Edge-to-edge** già attivo: gli spazi (insets) passano al `Scaffold`, non più a `safeDrawingPadding()` sparso.

### Schermate

- **Principale.** `Scaffold` con barra superiore (titolo "Sbobina", azioni cronologia e statistiche come `IconButton`, il resto in un menu). Il file condiviso è una card con nome, durata e data. La trascrizione in corso mostra un indicatore ondulato di avanzamento e il testo che scorre in una card; il pulsante principale (Trascrivi / Annulla) è un grande `Button` o FAB esteso, coerente con lo stato. Download del modello, verifica ed errori usano card con stato e azione. Selezione modello con righe selezionabili in una card. Impostazioni (vibrazione, scadenza audio) come righe con interruttore, in una sezione dedicata e non sotto la trascrizione. Versione e build restano visibili ma discrete.
- **Cronologia.** Barra superiore che si comprime allo scorrimento, `SearchBar` di Material, voci come card con data, durata e anteprima. "Cancella tutto" in un menu con conferma, non come pulsante a piena larghezza.
- **Dettaglio.** Barra superiore con indietro e azioni (copia, condividi, elimina). Intestazione con metadati in chip. Player in card (sotto). Testo selezionabile a tutta altezza. Posto previsto per le azioni future (export, traduzione).
- **Statistiche.** Card con i numeri principali, tipografia grande, nessun elenco di righe di testo.
- **Dialog e share sheet.** `AlertDialog`, `UpdateDialog` e il foglio di condivisione con forme, pulsanti e indicatori del nuovo tema.

### Player (cuore del ridisegno)

Componente `PlayerCard`, stessa API pubblica di `PlayerBar(file, modifier)` e stessa logica (`PlayerController` invariato).

```
┌──────────────────────────────────┐
│ ～～～～～●─────────────────       │  cursore ondulato (parte già riprodotta)
│ 00:12                     03:40  │
│                                  │
│   ⏪10     ( ▶ / ⏸ )     10⏩      │  play grande, forma che cambia da play a pausa
│                         [1.5x ▾] │  velocità: pulsante che apre un menu
└──────────────────────────────────┘
```

- Salto ±10 s: richiede due metodi nuovi sul controller (`skipBy(ms)`), con test; è l'unica aggiunta alla logica.
- Velocità: un `FilledTonalButton` con menu a tendina al posto della fila di chip.
- Stati: caricamento (indicatore), pronto, in riproduzione, non disponibile (messaggio dentro la card, come oggi).
- Accessibilità: descrizioni per ogni pulsante, cursore con valore letto a voce, bersagli ≥ 48 dp.

## Cosa resta al builder

- Versione esatta di Compose/Material 3, e le conseguenze su AGP, Kotlin e `compileSdk`. Se il salto è grande, farlo in un passo separato con test verdi.
- Se un componente Expressive è ancora sperimentale (`@ExperimentalMaterial3ExpressiveApi`), usarlo con l'opt-in dichiarato in un solo punto.
- Dettagli di spaziatura, colori dei container, durata delle animazioni.
- Test: gli unit test esistenti restano verdi. Nuovo test per `skipBy`. Verifica visiva su dispositivo o emulatore in chiaro/scuro, con testo grande e animazioni disattivate; l'elenco va aggiunto alla checklist `docs/superpowers/plans/2026-12-18-player-device-checklist.md`.
- Aggiornare README e CHANGELOG.

## Da verificare

- Che la versione di Material 3 con i componenti Expressive sia compatibile con l'attuale toolchain: non ancora provato.

## Ordine di lavoro proposto

1. Aggiornamento toolchain e librerie (nessun cambio visivo, test verdi).
2. Tema, icone, predictive back.
3. Player.
4. Schermata principale.
5. Cronologia, dettaglio, statistiche.
6. Dialog, share sheet, rifinitura, documentazione.
