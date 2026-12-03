# Allertatore Android (nativo)

App Java sul Samsung: allarmi exact e SMS verso l’iPhone. Niente Capacitor, niente Twilio.

## Cosa ti serve

- Android Studio (Otter / recente)
- JDK 17 o 21
- Il Samsung, con la SIM USA e USB debugging

## Build e installazione

1. Apri la cartella `android-app/android` in Android Studio.
2. Collega il Samsung, accetta il debug USB.
3. Run sull’device, oppure da terminale:

```
cd android-app/android
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Se l’installazione da APK è bloccata: Impostazioni → sicurezza → installa app sconosciute.

## Prima prova

1. Impostazioni → numero iPhone in E.164 (`+39...`)
2. Scegli la SIM USA
3. Concedi SMS, allarmi exact, esclusione batteria
4. One UI: avvio automatico + “app mai in sleep” per Allertatore
5. Invio SMS di prova
6. Salva il numero Samsung in Rubrica iPhone, così iOS non lo tratta da junk

## Permessi One UI

Senza questi l’allarme a 6 mesi può sparire:

- Allarmi e reminder (exact)
- Ottimizzazione batteria disattivata
- Avvio automatico
- Rete cellulare (l’SMS non parte solo su Wi‑Fi, salvo IMS dell’operatore)

## Uso

Ogni evento ha N reminder con offset in minuti, ore o giorni. Esempio esame con digiuno: 1 giorno prima + 1 ora prima. Una nota opzionale entra nel testo dell’SMS.
