# MINDFEAT

> Smartes Rezeptmanagement, digitale Essensplanung und automatisierte Einkaufsliste für ein bewusstes Ernährungsverhalten.

MINDFEAT ist eine native Android App zur nachhaltigen Unterstützung bewussten Essens. Das Projekt entstand im Rahmen des Moduls **Projekt Software Development** an der **IU Internationalen Hochschule**.

<br />

## 📌 Inhaltsverzeichnis

* [Über das Projekt](#ueber)
* [Hauptfunktionen](#funktionen)
* [Architektur und Software Design](#architektur)
* [Technologie Stack](#technologien)
* [Projektstruktur](#struktur)
* [Installation und Einrichtung](#installation)
* [Qualitätssicherung und Tests](#qualitaet)
* [Projektkontext](#kontext)

<br />

<a id="ueber"></a>
## 🌟 Über das Projekt

In einer hektischen Alltagsumgebung geht der Bezug zur bewussten Ernährungsplanung häufig verloren. MINDFEAT adressiert diese Herausforderung durch die digitale Verknüpfung von eigenen Rezeptsammlungen, strukturierter Wochenplanung und intelligenter Einkaufslistenverwaltung.

Die Anwendung arbeitet vollständig lokal auf dem Endgerät. Dies garantiert eine hohe Performance, kontinuierliche Verfügbarkeit ohne Internetverbindung sowie maximalen Schutz der persönlichen Daten.

<br />

<a id="funktionen"></a>
## ✨ Hauptfunktionen

### 🍲 Rezeptverwaltung
* Erfassung eigener Gerichte mit Zutaten, Mengenangaben und Einheiten
* Erstellung strukturierter Zubereitungsschritte für jede Mahlzeit
* Zuordnung zu individuellen Kategorien zur schnellen Auffindbarkeit
* Dynamischer Portionsrechner zur automatischen Mengenanpassung
* Hinzufügen von eigenen Rezeptfotos über Kamera oder Galerie

### 📅 Essensplanung
* Flexible Wochenplanung für Mahlzeiten
* Übersichtliche Kalenderdarstellung der geplanten Tage
* Schnelle Zuweisung von Rezepten zu spezifischen Plänen
* Einblick in vergangene und aktive Essenspläne

### 🛒 Intelligente Einkaufsliste
* Automatische Übernahme aller Zutaten aus aktiven Essensplänen
* Manuelles Hinzufügen individueller Einkaufspositionen
* Integrierte Autocomplete Vorschläge zur schnellen Dateneingabe
* Komfortables Abhaken erledigter Positionen direkt beim Einkauf
* Übersichtliche Trennung zwischen offenen und abgehakten Elementen

### 📊 Statistiken und Auswertungen
* Erfassung und Auswertung des Koch und Essverhaltens
* Automatische Ermittlung der beliebtesten Gerichte (Top 3)
* Automatisch berechnete Zeitraumbildung und jährlicher Rückblick zur Reflexion

<br />

<a id="architektur"></a>
## 🏗 Architektur und Software Design

Die Softwarearchitektur von MINDFEAT folgt dem klassischen **Model View Controller (MVC)** Designmuster, erweitert um eine dedizierte **Vermittler Schicht (Mediator Pattern)** zur sauberen Trennung von Geschäftslogik und Datenzugriff.

<table>
  <thead>
    <tr>
      <th>Schicht</th>
      <th>Komponente</th>
      <th>Beschreibung</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td><b>View</b></td>
      <td><code>de.mindfeat.app.view</code></td>
      <td>Benutzeroberfläche mit Activities, Adapters und Hilfsklassen wie BildHelfer</td>
    </tr>
    <tr>
      <td><b>Controller</b></td>
      <td><code>de.mindfeat.app.controller</code></td>
      <td>Verarbeitung von Benutzereingaben und Steuerung der Anwendungsfälle</td>
    </tr>
    <tr>
      <td><b>Vermittler</b></td>
      <td><code>de.mindfeat.app.model.vermittler</code></td>
      <td>Mediator Schicht für Geschäftslogik und Datenfluss Orchestrierung</td>
    </tr>
    <tr>
      <td><b>Model</b></td>
      <td><code>de.mindfeat.app.model.datengrundlage</code></td>
      <td>Room Persistence Library mit Entitäten, DAOs und SQLite Datenbank</td>
    </tr>
  </tbody>
</table>

<br />

### Schichtenbeschreibung

* **View Layer**
  Enthält die Benutzeroberfläche inklusive Activities wie `RezeptErstellenActivity` oder `EinkaufslisteActivity`, RecyclerView Adapter und grafische Hilfsklassen.

* **Controller Layer**
  Nimmt Benutzereingaben aus den Activities entgegen, validiert diese und leitet die Anfragen an die Vermittler Schicht weiter.

* **Vermittler Layer**
  Setzt das Mediator Entwurfsmuster um. Die Vermittler Klassen bündeln die komplexe Geschäftslogik und steuern den Zugriff auf unterschiedliche Data Access Objects.

* **Model Layer**
  Basiert auf der Android Room Persistence Library. Die `ZentraleDatenbank` verwaltet alle relationalen Tabellen entitätenbasierter Objekte wie Rezepte, Zutaten, Kategorien, Essenspläne und Einkaufslistenelemente.

<br />

<a id="technologien"></a>
## 🛠 Technologie Stack

* **Programmiersprache**: Java 11
* **Mindest SDK Version**: API Level 26 (Android 8.0 Oreo)
* **Ziel SDK Version**: API Level 37 (Android 15)
* **Persistenz**: Android Room Persistence Library
* **UI Komponenten**: Material Design Components, ConstraintLayout, RecyclerView
* **Build System**: Gradle mit Kotlin DSL
* **Testing Frameworks**: JUnit 4, AndroidX Test, Espresso

<br />

<a id="struktur"></a>
## 📁 Projektstruktur

```
app/src/main/java/de/mindfeat/app/

  MainActivity.java                    (Hauptmenü und App Einstieg)

  controller/                          (Steuerung der Anwendungsfälle)
    EinkaufslisteController.java
    EssensplanController.java
    RezeptController.java
    StatistikController.java

  model/                               (Datenbasis und Logik)
    datengrundlage/
      ZentraleDatenbank.java           (Room Database Hauptklasse)
      dao/                             (Data Access Objects)
      entitaeten/                      (Room Tabellendefinitionen)
    vermittler/                        (Geschäftslogik und Mediatioren)
      EinkaufslisteVermittler.java
      EssensplanVermittler.java
      RezeptVermittler.java
      StatistikVermittler.java

  view/                                (Präsentationsschicht)
    activities/                        (Screens und Benutzeroberflächen)
    adapter/                           (RecyclerView Adapter)
    helfer/                            (Bildverarbeitung und Autocomplete)
```

<br />

<a id="installation"></a>
## 🚀 Installation und Einrichtung

### Voraussetzungen

1. **Android Studio**: Stabile Version (z. B. Ladybug oder neuer)
2. **JDK**: Java Development Kit Version 11 oder höher
3. **Android SDK**: Installiertes SDK für API Level 37 (mindestens API Level 26)
4. **Gerät oder Emulator**: Android Emulator oder physisches Gerät mit aktiviertem USB Debugging

### Schritte zur Ausführung

1. **Repository klonen**
   ```bash
   git clone https://github.com/Cynd3r3ll4/MINDFEAT.git
   ```

2. **Projekt in Android Studio öffnen**
   Starten Sie Android Studio und wählen Sie `Open`. Navigieren Sie anschließend zum geklonten Projektverzeichnis.

3. **Gradle Synchronisation**
   Warten Sie, bis Android Studio alle erforderlichen Abhängigkeiten automatisch heruntergeladen und das Projekt gebaut hat.

4. **App starten**
   Wählen Sie ein Zielgerät in der oberen Symbolleiste aus und klicken Sie auf den `Run` Button.

<br />

<a id="qualitaet"></a>
## 🧪 Qualitätssicherung und Tests

Die Qualitätssicherung erfolgt durch automatisierte Tests auf mehreren Ebenen. Dabei werden sowohl einzelne Datenmodelle und Hilfsfunktionen als auch das Zusammenspiel der Anwendungskomponenten überprüft.

* **Lokale Unit Tests (`app/src/test/java`)**
  Prüfung der Datenklassen, Entitäten und isolierter Hilfsfunktionen, beispielsweise der Validierung von Rezepten, Zutaten, Mengen und Datumsangaben.

* **Instrumentierte Android Tests (`app/src/androidTest/java`)**
  Überprüfung der Controller und Vermittlerlogik sowie der Room Datenbank und ihrer DAOs unter Verwendung einer flüchtigen In Memory Testdatenbank.

* **UI und Espresso Tests (`app/src/androidTest/java`)**
  Überprüfung ausgewählter Benutzerabläufe, insbesondere der Navigation, Rezeptverwaltung und Essensplanung.

Die Tests bieten eine breite Testabdeckung der zentralen Komponenten und Kernfunktionalitäten der Rezeptverwaltung, Essensplanung, Einkaufslistenverwaltung und Statistik.

### Tests ausführen

* **Lokale Unit Tests**: `app/src/test/java`
* **Instrumentierte Android Tests**: `app/src/androidTest/java`

<br />

<a id="kontext"></a>
## 🎓 Projektkontext

Dieses Projekt wurde im Rahmen des Studiums an der **IU Internationalen Hochschule** im Kurs **Projekt Software Development** konzipiert und umgesetzt.

* **Hochschule**: IU Internationale Hochschule
* **Modul**: Projekt Software Development
* **Zielsetzung**: Praxisnahe Anwendung objektorientierter Softwarearchitektur, robuster Datenhaltung und gewissenhafter Qualitätssicherung in einer nativen Android Anwendung.
