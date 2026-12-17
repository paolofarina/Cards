# Cards

App Android ("Tessere") per tenere le tessere fedeltà sul telefono: leggera, senza account, senza pubblicità, tutto in locale.

## Cosa fa

- Aggiunta di una tessera con scansione del codice dalla fotocamera, oppure a mano.
- Elenco a riquadri colorati, con le tessere più usate di recente in cima.
- Codice a tutto schermo con luminosità al massimo, pronto per la cassa.
- Modifica ed eliminazione.
- Esportazione e importazione su file, per cambiare telefono o condividere le tessere.

## Come si installa

Ogni push avvia la compilazione su GitHub Actions. L'APK finisce nella pagina **Releases** del repository: si scarica dal telefono e si installa.

## Firma

Perché un aggiornamento si installi sopra la versione precedente, tutti gli APK devono essere firmati con la stessa chiave. Il workflow la legge da due secret del repository:

- `SIGNING_KEYSTORE_B64`: il keystore PKCS12 codificato in base64 (alias `cards`).
- `SIGNING_PASSWORD`: la password del keystore.

Se i secret mancano, la build usa una chiave temporanea: l'APK funziona, ma quello successivo non si installerà sopra.

## Struttura

- Kotlin e Jetpack Compose, minSdk 26.
- Una sola libreria esterna: ZXing (scansione e generazione dei codici).
- Dati in `cards.json` nella memoria privata dell'app.
