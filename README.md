# MobilePlayer 🎵

Un lettore musicale moderno, leggero e fluido per Android, sviluppato seguendo i principi della **Clean Architecture** e le più recenti linee guida di **Jetpack Compose** e **Material 3**.

---

## ✨ Funzionalità Principali

### 📁 Scansione e Gestione Libreria
- **Selezione Cartella**: Supporto a Storage Access Framework (SAF) per selezionare e scansionare cartelle locali specifiche o tutti i brani del dispositivo.
- **Estrazione Metadati & Cover**: Estrazione accurata di tag ID3 (titolo, artista, album, durata, anno) e copertine incorporate dai file MP3.
- **Normalizzazione Artisti & Collaborazioni**: Suddivisione intelligente dei brani in collaborazione (`feat.`, `ft.`, `&`, `,`, `with`, `prod.`) attribuendo la canzone a ciascun artista separatamente, con gestione non case-sensitive.
- **Filtro Artisti e Album Sconosciuti**: I brani senza metadati non generano entità "sconosciute" nelle schede di panoramica, mantenendo la libreria pulita.

### 🎶 Riproduzione Audio & Controlli
- **Riproduzione in Background**: Basato su **Jetpack Media3 (ExoPlayer)** e `MediaSessionService` con notifiche di sistema personalizzate e supporto controlli multimediali.
- **Rilascio Risorse alla Chiusura**: Chiudendo l'app o rimuovendola dalle recenti, la riproduzione si arresta istantaneamente e tutte le risorse audio vengono liberate.
- **Mini Player Persistente**: Barra rapida sempre visibile con barra di progresso, copertina, titolo, artista e comandi play/pausa e avanti/indietro.
- **Player Ingrandito (Modal Bottom Sheet)**:
  - Toccando il mini-player si apre la schermata a tutto schermo.
  - Copertina del brano ingrandita ad alta definizione.
  - Timeline interattiva: cursore scorrevole con scrubbing libero e indicazione minuti/secondi.
  - Pulsanti rapidi cumulabili **-10s** e **+10s** per salti temporali immediati.
  - Modalità Casuale (**Shuffle**) e Ripetizione (**Repeat**: Off, Uno, Tutti).
  - Tasto preferiti rapido.

### 📑 Playlist Personalizzate
- Creazione, rinomina ed eliminazione di playlist.
- Aggiunta e rimozione rapida di brani multipli tramite comode checklist interattive (**+** e **-**).
- Selezione di un'immagine personalizzata per la playlist dalla galleria, oppure fallback automatico sulla copertina del primo brano presente.

### 🎨 UI & UX Moderna
- **Jetpack Compose & Material 3**: Tema scuro rifinito, animazioni fluide e componenti coerenti.
- **Supporto Gesture Android**: Navigazione indietro integrata con le gesture predittive di Android.
- **Edge-to-Edge**: Layout a tutto schermo con gestione dinamica degli insets di sistema.

---

## 🏛️ Architettura

Il progetto adotta un'architettura multi-modulo pulita basata su **Ports and Adapters (Hexagonal / Clean Architecture)**:

```
mobilePlayer/
├── app/                  # Presentazione UI (Jetpack Compose, ViewModels, Material 3)
├── domain/               # Core di business puro in Kotlin (Modelli, Use Cases, Ports)
└── data-playback/        # Implementazioni infrastrutturali (Media3 ExoPlayer, Room DB, Scanner)
```

- **`:domain`**: Modulo Kotlin puro indipendente da qualsiasi framework Android. Definisce le entità (`Track`, `Album`, `Artist`, `Playlist`, `PlaybackState`) e le interfacce delle porte in entrata e uscita.
- **`:data-playback`**: Implementa l'architettura di riproduzione audio con Media3, il database locale SQLite con **Room** per preferiti e playlist, e la scansione dei file audio locali.
- **`:app`**: Interfaccia utente dichiarativa in Compose, gestita tramite `StateFlow` e `collectAsStateWithLifecycle`.

---

## 🚀 Requisiti e Build

- **Android Studio**: Ladybug / Meerkat o versioni successive
- **JDK**: Java 17 o superiore
- **Compile SDK**: 36
- **Min SDK**: 26 (Android 8.0 Oreo)
- **Target SDK**: 36

### Compilazione ed Esecuzione
Per compilare l'APK di debug da terminale:
```bash
./gradlew assembleDebug
```
Per installare ed eseguire l'app su un dispositivo connesso via ADB:
```bash
./gradlew installDebug
```

---

## 📜 Licenza
Questo progetto è sviluppato per uso personale e di laboratorio.
