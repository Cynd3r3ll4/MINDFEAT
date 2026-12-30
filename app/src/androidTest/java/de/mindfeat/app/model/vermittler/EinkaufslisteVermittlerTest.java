package de.mindfeat.app.model.vermittler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import de.mindfeat.app.model.datengrundlage.TestDatenbank;
import de.mindfeat.app.model.datengrundlage.dao.EinkaufslistenbeitragDAO;
import de.mindfeat.app.model.datengrundlage.dao.EinkaufslistenelementDAO;
import de.mindfeat.app.model.datengrundlage.dao.EssensplanDAO;
import de.mindfeat.app.model.datengrundlage.dao.RezeptZutatDAO;
import de.mindfeat.app.model.datengrundlage.dao.ZutatDAO;

import de.mindfeat.app.model.datengrundlage.entitaeten.Einkaufslistenbeitrag;
import de.mindfeat.app.model.datengrundlage.entitaeten.Einkaufslistenelement;
import de.mindfeat.app.model.datengrundlage.entitaeten.Essensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.Rezept;
import de.mindfeat.app.model.datengrundlage.entitaeten.RezeptZutat;

@RunWith(AndroidJUnit4.class)
public class EinkaufslisteVermittlerTest {

    private TestDatenbank testDatenbank;
    private EinkaufslisteVermittler einkaufslisteVermittler;
    private EssensplanVermittler essensplanVermittler;
    private RezeptVermittler rezeptVermittler;
    private EinkaufslistenbeitragDAO beitragDAO;
    private EinkaufslistenelementDAO elementDAO;
    private EssensplanDAO essensplanDAO;
    private ZutatDAO zutatDAO;
    private RezeptZutatDAO rezeptZutatDAO;

    // Eine Testdatenbank für die Tests erstellen
    @Before
    public void setUp() {
        testDatenbank = new TestDatenbank();
        einkaufslisteVermittler = new EinkaufslisteVermittler(testDatenbank.getDatenbank());
        essensplanVermittler = new EssensplanVermittler(testDatenbank.getDatenbank());
        rezeptVermittler = new RezeptVermittler(testDatenbank.getDatenbank());
        beitragDAO = testDatenbank.getDatenbank().einkaufslistenbeitragDAO();
        elementDAO = testDatenbank.getDatenbank().einkaufslistenelementDAO();
        essensplanDAO = testDatenbank.getDatenbank().essensplanDAO();
        zutatDAO = testDatenbank.getDatenbank().zutatDAO();
        rezeptZutatDAO = testDatenbank.getDatenbank().rezeptZutatDAO();
    }

    // Die Testdatenbank nach den Tests schließen
    @After
    public void tearDown() {
        if (testDatenbank != null) {
            testDatenbank.schliessen();
        }
    }

    // Hilfsmethode: einen Essensplan für Tests anlegen
    private int essensplanAnlegen() {
        Essensplan essensplan = new Essensplan("2026-11-01", "2026-11-07", 6);
        return (int) essensplanVermittler.anlegen(essensplan);
    }

    // Hilfsmethode: ein Rezept mit Zutaten anlegen
    private int rezeptAnlegen(String titel, List<RezeptVermittler.ZutatAngabe> zutaten, int portionen) {
        Rezept rezept = new Rezept(titel, null, portionen);
        return rezeptVermittler.anlegen(rezept, zutaten, Collections.emptyList(), Collections.emptyList());
    }

    // Hilfsmethode: ein Einkaufslistenelement anhand von Zutat und Einheit abrufen
    private Einkaufslistenelement elementAbrufen(String zutatName, String einheit) {
        de.mindfeat.app.model.datengrundlage.entitaeten.Zutat zutat = zutatDAO.nachNameAbrufen(zutatName);
        assertNotNull("Bitte gib eine Zutat an.", zutat);
        List<Einkaufslistenelement> elemente = elementDAO.nachZutatIdUndEinheitAbrufen(zutat.getId(), einheit);
        assertEquals(1, elemente.size());
        return elemente.get(0);
    }

    // Einen manuellen Einkaufslisteneintrag anlegen
    @Test
    public void manuellenEintragHinzufuegen() {
        einkaufslisteVermittler.manuellHinzufuegen("Kartoffeln", 500.0, "g");
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        assertEquals(Double.valueOf(500.0), element.getMenge());
        assertFalse(element.isErledigt());
        List<Einkaufslistenbeitrag> beitraege = beitragDAO.nachEinkaufslistenelementIdAbrufen(element.getId());
        assertEquals(1, beitraege.size());
        assertNull(beitraege.get(0).getEssensplanId());
        assertEquals(Double.valueOf(500.0), beitraege.get(0).getMenge());
    }

    // Gleiche Zutat und Einheit werden in einem Element zusammengeführt
    @Test
    public void gleicheZutatUndEinheitZusammenfuehren() {
        einkaufslisteVermittler.manuellHinzufuegen("Kartoffeln", 500.0, "g");
        einkaufslisteVermittler.manuellHinzufuegen("Kartoffeln", 250.0, "g");
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        assertEquals(Double.valueOf(750.0), element.getMenge());
        List<Einkaufslistenbeitrag> beitraege = beitragDAO.nachEinkaufslistenelementIdAbrufen(element.getId());
        assertEquals(1, beitraege.size()); // Manuelle Beiträge werden zu einem Beitrag zusammengeführt
        assertNull(beitraege.get(0).getEssensplanId());
    }

    // Unterschiedliche Einheiten bleiben getrennte Einkaufslistenelemente
    @Test
    public void gleicheZutatMitUnterschiedlichenEinheitenGetrenntHalten() {
        einkaufslisteVermittler.manuellHinzufuegen("Kartoffeln", 500.0, "g");
        einkaufslisteVermittler.manuellHinzufuegen("Kartoffeln", 2.0, "Stück");
        de.mindfeat.app.model.datengrundlage.entitaeten.Zutat zutat = zutatDAO.nachNameAbrufen("Kartoffeln");
        assertEquals(2, elementDAO.nachZutatIdAbrufen(zutat.getId()).size());
    }

    // Zutaten eines Essensplans in die Einkaufsliste übernehmen
    @Test
    public void zutatenAusEssensplanUebernehmen() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe", Arrays.asList(
                new RezeptVermittler.ZutatAngabe("Kartoffeln", 500.0, "g"),
                new RezeptVermittler.ZutatAngabe("Möhren", 200.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        Einkaufslistenelement kartoffeln = elementAbrufen("Kartoffeln", "g");
        Einkaufslistenelement moehren = elementAbrufen("Möhren", "g");
        assertEquals(Double.valueOf(500.0), kartoffeln.getMenge());
        assertEquals(Double.valueOf(200.0), moehren.getMenge());
        assertEquals(2, beitragDAO.nachEssensplanIdAbrufen(essensplanId).size());
    }

    // Die erneute Übernahme desselben Plans darf keine doppelten Beiträge erzeugen
    @Test
    public void essensplanMehrfachUebernehmenErzeugtKeineDoppeltenBeitraege() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        assertEquals(Double.valueOf(500.0), element.getMenge());
        assertEquals(1, beitragDAO.nachEssensplanIdAbrufen(essensplanId).size());
    }

    // Beim Entfernen eines Plans bleiben die manuellen Beiträge erhalten
    @Test
    public void essensplanEntfernenErhaeltManuelleBeitraege() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        einkaufslisteVermittler.manuellHinzufuegen("Kartoffeln", 200.0, "g");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        assertEquals(Double.valueOf(700.0), element.getMenge());
        einkaufslisteVermittler.ausEssensplanEntfernen(essensplanId);
        element = elementAbrufen("Kartoffeln", "g");
        assertEquals(Double.valueOf(200.0), element.getMenge());
        List<Einkaufslistenbeitrag> beitraege = beitragDAO.nachEinkaufslistenelementIdAbrufen(element.getId());
        assertEquals(1, beitraege.size());
        assertNull(beitraege.get(0).getEssensplanId());
    }

    // Einen Einkaufslisteneintrag als erledigt markieren
    @Test
    public void eintragAlsErledigtMarkieren() {
        einkaufslisteVermittler.manuellHinzufuegen("Kartoffeln", 500.0, "g");
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        einkaufslisteVermittler.erledigtSetzen(element.getId(), true);
        assertTrue(elementDAO.nachIdAbrufen(element.getId()).isErledigt());
    }

    // Einen Einkaufslisteneintrag vollständig löschen
    @Test
    public void eintragLoeschenEntferntAuchSeineBeitraege() {
        einkaufslisteVermittler.manuellHinzufuegen("Kartoffeln", 500.0, "g");
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        einkaufslisteVermittler.loeschen(element.getId());
        assertNull(elementDAO.nachIdAbrufen(element.getId()));
        assertTrue(beitragDAO.nachEinkaufslistenelementIdAbrufen(element.getId()).isEmpty());
    }

    // Beim Entfernen des letzten Beitrags wird das Einkaufslistenelement gelöscht
    @Test
    public void letzterBeitragEntfernenLoeschtEinkaufslistenelement() {
        einkaufslisteVermittler.manuellHinzufuegen("Kartoffeln", 500.0, "g");
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        Einkaufslistenbeitrag beitrag = beitragDAO.nachEinkaufslistenelementIdAbrufen(element.getId()).get(0);
        einkaufslisteVermittler.beitragEntfernen(beitrag.getId());
        assertNull(elementDAO.nachIdAbrufen(element.getId()));
    }

    // Einen Essensplan und seine Einkaufslistenbeiträge vollständig entfernen
    @Test
    public void essensplanLoeschenBereinigtAuchEinkaufslistenelemente() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        einkaufslisteVermittler.essensplanLoeschen(essensplanId);
        assertNull(essensplanDAO.nachIdAbrufen(essensplanId));
        assertNull(elementDAO.nachIdAbrufen(element.getId()));
        assertTrue(beitragDAO.nachEssensplanIdAbrufen(essensplanId).isEmpty());
    }

    // Skalierung der Portionsgröße
    @Test
    public void mengenWerdenAnPlanportionenAngepasst() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe", Collections.singletonList
                        (new RezeptVermittler.ZutatAngabe("Kartoffeln", 500.0, "g")), 2);
        long eintragId = essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        essensplanVermittler.portionenAendern((int) eintragId, 4);
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        assertEquals(Double.valueOf(1000.0), element.getMenge());
    }

    // Eine erneute Übernahme aktualisiert geänderte Zutatenmengen
    @Test
    public void essensplanErneutUebernehmenAktualisiertGeaenderteMengen() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe", Collections.singletonList(
                        new RezeptVermittler.ZutatAngabe("Kartoffeln", 500.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        RezeptZutat rezeptZutat = rezeptZutatDAO.nachRezeptIdAbrufen(rezeptId).get(0);
        rezeptZutat.setMenge(750.0);
        rezeptZutatDAO.aktualisieren(rezeptZutat);
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        assertEquals(Double.valueOf(750.0), element.getMenge());
        assertEquals(1, beitragDAO.nachEssensplanIdAbrufen(essensplanId).size());
    }

    // Zutaten, die ein Rezept nicht mehr benötigt, werden entfernt
    @Test
    public void entfernteRezeptzutatenWerdenAusEinkaufslisteEntfernt() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Gemüsesuppe", Arrays.asList(
                        new RezeptVermittler.ZutatAngabe("Kartoffeln", 500.0, "g"),
                        new RezeptVermittler.ZutatAngabe("Möhren", 200.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        List<RezeptZutat> rezeptZutaten = rezeptZutatDAO.nachRezeptIdAbrufen(rezeptId);
        RezeptZutat moehrenZuordnung = null;
        for (RezeptZutat rezeptZutat : rezeptZutaten) {
            de.mindfeat.app.model.datengrundlage.entitaeten.Zutat zutat = zutatDAO.nachIdAbrufen(rezeptZutat.getZutatId());
            if (zutat != null && "Möhren".equals(zutat.getName())) {
                moehrenZuordnung = rezeptZutat;
                break;
            }
        }
        assertNotNull(moehrenZuordnung);
        rezeptZutatDAO.loeschen(moehrenZuordnung);
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        de.mindfeat.app.model.datengrundlage.entitaeten.Zutat moehren = zutatDAO.nachNameAbrufen("Möhren");
        assertNotNull(moehren);
        assertTrue(elementDAO.nachZutatIdAbrufen(moehren.getId()).isEmpty());
        assertEquals(Double.valueOf(500.0), elementAbrufen("Kartoffeln", "g").getMenge());
    }

    // Dieselbe Zutat aus mehreren Rezepten eines Plans wird zusammengeführt
    @Test
    public void gleicheZutatAusMehrerenRezeptenZusammenfuehren() {
        int essensplanId = essensplanAnlegen();
        int rezeptId1 = rezeptAnlegen("Kartoffelsuppe",
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500.0, "g")), 2);
        int rezeptId2 = rezeptAnlegen("Kartoffelauflauf",
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 250.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId1, "2026-11-03");
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId2, "2026-11-04");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        assertEquals(Double.valueOf(750.0), element.getMenge());
        List<Einkaufslistenbeitrag> beitraege = beitragDAO.nachEssensplanIdAbrufen(essensplanId);
        assertEquals(1, beitraege.size());
        assertEquals(element.getId(), beitraege.get(0).getEinkaufslistenelementId());
    }

    // Beim Entfernen eines Plans bleiben Beiträge anderer Pläne erhalten
    @Test
    public void beimEntfernenEinesPlansBleibenAnderePlanbeitraegeErhalten() {
        int essensplanId1 = essensplanAnlegen();
        int essensplanId2 = essensplanAnlegen();
        int rezeptId1 = rezeptAnlegen("Kartoffelsuppe",
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500.0, "g")), 2);
        int rezeptId2 = rezeptAnlegen("Kartoffelauflauf",
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 300.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(essensplanId1, rezeptId1, "2026-11-03");
        essensplanVermittler.inhaltHinzufuegen(essensplanId2, rezeptId2, "2026-11-04");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId1);
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId2);
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        assertEquals(Double.valueOf(800.0), element.getMenge());
        einkaufslisteVermittler.ausEssensplanEntfernen(essensplanId1);
        Einkaufslistenelement aktualisiertesElement = elementAbrufen("Kartoffeln", "g");
        assertEquals(Double.valueOf(300.0), aktualisiertesElement.getMenge());
        List<Einkaufslistenbeitrag> verbleibendeBeitraege = beitragDAO.nachEinkaufslistenelementIdAbrufen(aktualisiertesElement.getId());
        assertEquals(1, verbleibendeBeitraege.size());
        assertEquals(Integer.valueOf(essensplanId2), verbleibendeBeitraege.get(0).getEssensplanId());
    }

    // Eine unbekannte Menge macht auch die Gesamtmenge unbekannt
    @Test
    public void unbekannteMengeMachtGesamtmengeUnbekannt() {
        einkaufslisteVermittler.manuellHinzufuegen("Milch", 300.0, "ml");
        einkaufslisteVermittler.manuellHinzufuegen("Milch", null, "ml");
        Einkaufslistenelement element = elementAbrufen("Milch", "ml");
        assertNull(element.getMenge());
        List<Einkaufslistenbeitrag> beitraege = beitragDAO.nachEinkaufslistenelementIdAbrufen(element.getId());
        assertEquals(1, beitraege.size());
        assertNull(beitraege.get(0).getMenge());
    }
    // Ein neuer Essensplan öffnet einen erledigten Artikel und übernimmt nur die neu benötigte Menge
    @Test
    public void neuerEssensplanOeffnetErledigtenEintragMitNeuerMenge() {
        int ersterEssensplanId = essensplanAnlegen();
        int zweiterEssensplanId = essensplanAnlegen();
        int erstesRezeptId = rezeptAnlegen("Kartoffelsuppe", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500.0, "g")), 2);
        int zweitesRezeptId = rezeptAnlegen("Kartoffelauflauf", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 300.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(ersterEssensplanId, erstesRezeptId, "2026-11-03");
        essensplanVermittler.inhaltHinzufuegen(zweiterEssensplanId, zweitesRezeptId, "2026-11-04");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(ersterEssensplanId);
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        einkaufslisteVermittler.erledigtSetzen(element.getId(), true);
        einkaufslisteVermittler.ausEssensplanHinzufuegen(zweiterEssensplanId);
        Einkaufslistenelement aktualisiertesElement = elementAbrufen("Kartoffeln", "g");
        assertFalse(aktualisiertesElement.isErledigt());
        assertEquals(Double.valueOf(300.0), aktualisiertesElement.getMenge());
        List<Einkaufslistenbeitrag> beitraege = beitragDAO.nachEinkaufslistenelementIdAbrufen(aktualisiertesElement.getId());
        assertEquals(1, beitraege.size());
        assertEquals(Integer.valueOf(zweiterEssensplanId), beitraege.get(0).getEssensplanId());
    }

    // Die erneute Übernahme desselben unveränderten Essensplans öffnet einen erledigten Artikel nicht wieder
    @Test
    public void unveraenderterEssensplanLaesstEintragErledigt() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        einkaufslisteVermittler.erledigtSetzen(element.getId(), true);
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        Einkaufslistenelement aktualisiertesElement = elementAbrufen("Kartoffeln", "g");
        assertTrue(aktualisiertesElement.isErledigt());
        assertEquals(Double.valueOf(500.0), aktualisiertesElement.getMenge());
    }

    // Beim manuellen Wiederöffnen werden Menge und Einheit zurückgesetzt
    @Test
    public void erledigtenEintragManuellWiederOeffnenSetztAngabenZurueck() {
        einkaufslisteVermittler.manuellHinzufuegen("Kartoffeln", 500.0, "g");
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        einkaufslisteVermittler.erledigtSetzen(element.getId(), true);
        einkaufslisteVermittler.erledigtSetzen(element.getId(), false);
        Einkaufslistenelement aktualisiertesElement = elementDAO.nachIdAbrufen(element.getId());
        assertNotNull(aktualisiertesElement);
        assertFalse(aktualisiertesElement.isErledigt());
        assertNull(aktualisiertesElement.getMenge());
        assertNull(aktualisiertesElement.getEinheit());
        List<Einkaufslistenbeitrag> beitraege = beitragDAO.nachEinkaufslistenelementIdAbrufen(aktualisiertesElement.getId());
        assertEquals(1, beitraege.size());
        assertNull(beitraege.get(0).getEssensplanId());
        assertNull(beitraege.get(0).getMenge());
    }

    // Der gewünschte Gesamtwert kann über oder unter der vom Essensplan benötigten Menge liegen
    @Test
    public void mengenanpassungSpeichertPositiveUndNegativeDifferenz() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 1000.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        einkaufslisteVermittler.elementAnpassen(element.getId(), 1500.0, "g");
        List<Einkaufslistenbeitrag> beitraege = beitragDAO.nachEinkaufslistenelementIdAbrufen(element.getId());
        assertEquals(2, beitraege.size());
        assertEquals(Double.valueOf(1500.0), elementDAO.nachIdAbrufen(element.getId()).getMenge());
        Einkaufslistenbeitrag manuellerBeitrag = null;
        for (Einkaufslistenbeitrag beitrag : beitraege) {
            if (beitrag.getEssensplanId() == null) {
                manuellerBeitrag = beitrag;
                break;
            }
        }
        assertNotNull(manuellerBeitrag);
        assertEquals(Double.valueOf(500.0), manuellerBeitrag.getMenge());
        einkaufslisteVermittler.elementAnpassen(element.getId(), 800.0, "g");
        Einkaufslistenelement angepasstesElement = elementDAO.nachIdAbrufen(element.getId());
        assertEquals(Double.valueOf(800.0), angepasstesElement.getMenge());
        beitraege = beitragDAO.nachEinkaufslistenelementIdAbrufen(element.getId());
        manuellerBeitrag = null;
        for (Einkaufslistenbeitrag beitrag : beitraege) {
            if (beitrag.getEssensplanId() == null) {
                manuellerBeitrag = beitrag;
                break;
            }
        }
        assertNotNull(manuellerBeitrag);
        assertEquals(Double.valueOf(-200.0), manuellerBeitrag.getMenge());
    }

    // Manuelle Anpassungen bleiben bestehen, auch bei Aktualisierung der Essensplan-Mengen
    @Test
    public void manuelleMengendifferenzBleibtBeiPlanaktualisierungErhalten() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 1000.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        einkaufslisteVermittler.elementAnpassen(element.getId(), 800.0, "g");
        RezeptZutat rezeptZutat = rezeptZutatDAO.nachRezeptIdAbrufen(rezeptId).get(0);
        rezeptZutat.setMenge(1200.0);
        rezeptZutatDAO.aktualisieren(rezeptZutat);
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        Einkaufslistenelement aktualisiertesElement = elementDAO.nachIdAbrufen(element.getId());
        assertEquals(Double.valueOf(1000.0), aktualisiertesElement.getMenge());
        List<Einkaufslistenbeitrag> beitraege = beitragDAO.nachEinkaufslistenelementIdAbrufen(element.getId());
        assertEquals(2, beitraege.size());
        boolean manuellerBeitragVorhanden = false;
        for (Einkaufslistenbeitrag beitrag : beitraege) {
            if (beitrag.getEssensplanId() == null) {
                manuellerBeitragVorhanden = true;
                assertEquals(Double.valueOf(-200.0), beitrag.getMenge());
            } else {
                assertEquals(Integer.valueOf(essensplanId), beitrag.getEssensplanId());
                assertEquals(Double.valueOf(1200.0), beitrag.getMenge());
            }
        }
        assertTrue(manuellerBeitragVorhanden);
    }

    // Korrekte Umrechnung und Ergänzung
    @Test
    public void einheitenumrechnungUndWeitererEssensplanWerdenKorrektVerarbeitet() {
        int ersterEssensplanId = essensplanAnlegen();
        int ersterRezeptId = rezeptAnlegen("Kartoffelsuppe", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 1000.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(ersterEssensplanId, ersterRezeptId, "2026-11-03");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(ersterEssensplanId);
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        einkaufslisteVermittler.elementAnpassen(element.getId(), 1.5, "kg");
        Einkaufslistenelement umgerechnetesElement = elementDAO.nachIdAbrufen(element.getId());
        assertEquals("kg", umgerechnetesElement.getEinheit());
        assertEquals(Double.valueOf(1.5), umgerechnetesElement.getMenge());
        int zweiterEssensplanId = essensplanAnlegen();
        int zweiterRezeptId = rezeptAnlegen("Kartoffelauflauf", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(zweiterEssensplanId, zweiterRezeptId, "2026-11-04");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(zweiterEssensplanId);
        List<Einkaufslistenelement> elemente = elementDAO.nachZutatIdAbrufen(umgerechnetesElement.getZutatId());
        assertEquals(1, elemente.size());
        Einkaufslistenelement endgueltigesElement = elemente.get(0);
        assertEquals("kg", endgueltigesElement.getEinheit());
        assertEquals(Double.valueOf(2.0), endgueltigesElement.getMenge());
        List<Einkaufslistenbeitrag> beitraege = beitragDAO.nachEinkaufslistenelementIdAbrufen(endgueltigesElement.getId());
        assertEquals(3, beitraege.size());
    }

    // keine Umrechnung ungleicher Einheiten
    @Test
    public void inkompatibleEinheitenWerdenNichtUmgerechnet() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 1000.0, "g")), 2);
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);
        Einkaufslistenelement element = elementAbrufen("Kartoffeln", "g");
        try {
            einkaufslisteVermittler.elementAnpassen(element.getId(), 1.0, "ml");
            fail("Eine Umrechnung von g in ml muss abgelehnt werden.");
        } catch (IllegalArgumentException erwartet) {
            // Erwartetes Verhalten
        }
        Einkaufslistenelement unveraendertesElement = elementDAO.nachIdAbrufen(element.getId());
        assertNotNull(unveraendertesElement);
        assertEquals("g", unveraendertesElement.getEinheit());
        assertEquals(Double.valueOf(1000.0), unveraendertesElement.getMenge());
        List<Einkaufslistenbeitrag> beitraege = beitragDAO.nachEinkaufslistenelementIdAbrufen(element.getId());
        assertEquals(1, beitraege.size());
        assertEquals(Double.valueOf(1000.0), beitraege.get(0).getMenge());
    }
}
