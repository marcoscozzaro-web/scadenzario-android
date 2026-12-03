# Scadenzario: prototipo Android

Prototipo dell'MVP descritto nel documento di progetto: fotografi o condividi un documento,
Gemini ne estrae i dati, tu li confermi e l'app ti avvisa prima della scadenza.

## Cosa fa

| Funzione | Requisito | Dove |
| --- | --- | --- |
| Scansione con ritaglio automatico (ML Kit Document Scanner) | R1 | `ui/screens/AggiungiScreen.kt` |
| Importazione di PDF e immagini, anche dal menu "Condividi" di altre app | R2 | `AggiungiScreen.kt`, `ui/MainActivity.kt` |
| Estrazione con Gemini e output JSON vincolato da uno schema | R3 | `ai/GeminiExtractor.kt` |
| Schermata di conferma con i campi incerti evidenziati | R4 | `ui/screens/ConfermaScreen.kt` |
| Scadenzario raggruppato (scadute, settimana, mese, più avanti) e totale a 30 giorni | R5 | `ui/screens/HomeScreen.kt` |
| Promemoria a 30, 7, 1 e 0 giorni, alle 9:00 | R6 | `reminders/Promemoria.kt` |
| Garanzia legale di 24 mesi dallo scontrino (regola nel prompt) | R7 | `ai/GeminiExtractor.kt` |
| Ricerca nell'archivio (titolo, ente, note, testo del documento) | R8 | `ui/AppViewModel.kt` |
| Lettera di disdetta generata, da copiare o inviare | R9 | `ui/screens/DettaglioScreen.kt` |
| Scadenze ricorrenti: "Segna come fatto" crea la successiva | | `ui/AppViewModel.kt` |

Stack: Kotlin, Jetpack Compose (Material 3), Room, WorkManager, Firebase AI Logic. minSdk 29 (Android 10).

## Come farlo partire

1. **Android Studio** recente (Narwhal o successivo) con JDK 17+.
2. **Progetto Firebase** (gratuito):
   - vai su <https://console.firebase.google.com> e crea un progetto;
   - aggiungi un'app Android con package `it.scadenzario`;
   - scarica `google-services.json` e mettilo in `app/`;
   - nel menu **AI Logic** attiva la **Gemini Developer API** (ha un piano gratuito).
3. Apri la cartella in Android Studio, attendi il sync di Gradle e premi **Run** su un telefono
   o un emulatore con Google Play (lo scanner ML Kit richiede i Google Play Services).

Il nome del modello sta in `app/build.gradle.kts` (`GEMINI_MODEL`). I modelli Gemini vengono aggiornati
spesso: controlla nella console Firebase quale modello "Flash" è attuale e aggiorna la stringa se serve.

## Limiti noti del prototipo

- Compilato con successo (`assembleDebug`, Android SDK 35) ma non ancora provato su un telefono reale.
- Solo Gemini nel cloud: i documenti vengono inviati a Google per l'analisi.
- Il database non è ancora cifrato (SQLCipher è previsto).
- I promemoria usano WorkManager: su alcuni telefoni con risparmio energetico aggressivo possono arrivare in ritardo.
- Niente lettura automatica di Gmail, pagamenti PagoPA o condivisione familiare (fase 2).

## Prossimi passi

1. **Gemini Nano sul dispositivo**: aggiungere una seconda implementazione di `DocumentExtractor`
   con le API GenAI di ML Kit (Prompt API) e scegliere quale usare in `ScadenzarioApp`,
   in base alla disponibilità sul telefono e alla preferenza dell'utente.
2. Cifratura del database con SQLCipher e chiave nel Keystore.
3. Allarmi esatti (`AlarmManager`) per le scadenze critiche.
4. Test di precisione: 50 documenti reali e misura della percentuale di date corrette (obiettivo ≥ 90%).
