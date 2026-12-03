# iOS Setup Checklist (Allertatore Hybrid)

Questa guida ti porta da zero a:
1) installare la build su iPhone
2) preparare account/capability per PushKit + CallKit + APNs

## 1) Cosa ti serve

- Mac con Xcode aggiornato
- iPhone aggiornato (con cavo o wireless debugging)
- Apple ID
- (Consigliato per il tuo caso) Apple Developer Program attivo

Nota: con Apple ID gratuito puoi fare test locali base, ma per flusso ibrido con push VoIP/APNs e` meglio il piano Developer.

---

## 2) Primo run su iPhone (anche con account gratuito)

1. Installa Xcode da App Store.
2. Apri Xcode e fai login:
   - `Xcode > Settings > Accounts`
   - aggiungi il tuo Apple ID.
3. Collega l'iPhone al Mac.
4. Sul telefono:
   - conferma "Trust this computer"
   - abilita `Developer Mode` (Impostazioni > Privacy e sicurezza > Developer Mode).
5. Apri il progetto iOS in Xcode.
6. In target app:
   - `Signing & Capabilities`
   - seleziona `Team` (il tuo account)
   - verifica che `Bundle Identifier` sia univoco.
7. Seleziona il tuo iPhone come device target.
8. Premi `Run` (triangolo play).

Se appare avviso "Untrusted Developer" sul telefono:
- `Settings > General > VPN & Device Management`
- approva il certificato del tuo Apple ID.

---

## 3) Perche ti conviene l'account Developer (99$/anno)

Per il tuo scenario call-first ibrido (backend -> VoIP push -> CallKit), serve setup affidabile di:

- App ID con capability corrette
- APNs key/cert
- provisioning profile stabile
- entitlements corretti su target

Con account gratuito, questi passaggi sono limitati o non stabili per test realistici end-to-end.

---

## 4) Setup Apple Developer per push VoIP/CallKit

### 4.1 Crea App ID

Nel portale Apple Developer:
- Certificates, IDs & Profiles > Identifiers > +
- Tipo: App IDs
- Bundle ID: es. `com.tuonome.allertatore`
- Abilita capability necessarie:
  - Push Notifications
  - (se previsto dal progetto) Background Modes con `Voice over IP`

### 4.2 Crea chiave APNs (p8)

- Certificates, IDs & Profiles > Keys > +
- Abilita Apple Push Notifications service (APNs)
- Scarica file `.p8` (una sola volta)
- Salva:
  - Key ID
  - Team ID
  - file `.p8` in posto sicuro

### 4.3 Provisioning Profile

- Profiles > +
- iOS App Development
- Seleziona App ID corretto
- Seleziona certificati e device
- Download e installa il profilo (o usa auto-signing Xcode se funziona bene)

---

## 5) Config Xcode del target app

In `Signing & Capabilities`:

- Team: il tuo team Developer
- Bundle Identifier: deve matchare App ID
- Aggiungi capability:
  - Push Notifications
  - Background Modes (abilita `Voice over IP` se usato)
- Verifica file entitlements generato da Xcode

In `Info`/target settings:
- allinea deployment target con iOS del tuo iPhone

---

## 6) Test locale base (prima del backend)

Obiettivo: verificare installazione stabile e permessi.

- Build e installazione senza errori di signing
- Apertura app su device reale
- Eventuali prompt permessi compaiono correttamente
- Re-run da Xcode funziona piu volte

---

## 7) Test push end-to-end (quando backend pronto)

Checklist:

1. App registra il token VoIP su startup
2. Token inviato al backend e salvato
3. Backend invia VoIP push a quel token
4. iPhone riceve push anche in background
5. App mostra UI CallKit incoming
6. Azioni accept/decline funzionano come previsto

---

## 8) Errori comuni e fix rapidi

- **No provisioning profile found**
  - controlla Team, Bundle ID e profili
- **Push non arriva**
  - token sbagliato, environment APNs (sandbox/prod) mismatch, key p8 errata
- **CallKit non appare**
  - payload push non conforme o integrazione PushKit incompleta
- **Build ok, app non parte su device**
  - Developer Mode non attivo o certificato non trusted sul telefono

---

## 9) Ordine consigliato per te (veloce)

1. Attiva account Developer
2. Crea App ID + APNs key
3. Configura signing in Xcode
4. Installa app su iPhone
5. Solo dopo integra backend push VoIP

Cosi eviti di perdere tempo in debug su una base di provisioning incompleta.
