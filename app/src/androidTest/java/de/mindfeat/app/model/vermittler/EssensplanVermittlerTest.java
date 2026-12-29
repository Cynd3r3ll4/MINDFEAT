package de.mindfeat.app.model.vermittler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import de.mindfeat.app.model.datengrundlage.TestDatenbank;
import de.mindfeat.app.model.datengrundlage.dao.EssensplanDAO;
import de.mindfeat.app.model.datengrundlage.dao.InhaltEssensplanDAO;
import de.mindfeat.app.model.datengrundlage.dao.KategorieDAO;
import de.mindfeat.app.model.datengrundlage.entitaeten.Essensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.InhaltEssensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.Kategorie;
import de.mindfeat.app.model.datengrundlage.entitaeten.Rezept;

@RunWith(AndroidJUnit4.class)
public class EssensplanVermittlerTest {

    private TestDatenbank testDatenbank;
    private EssensplanVermittler essensplanVermittler;
    private RezeptVermittler rezeptVermittler;

    private EssensplanDAO essensplanDAO;
    private InhaltEssensplanDAO inhaltEssensplanDAO;
    private KategorieDAO kategorieDAO;

    // Eine Testdatenbank für die Tests erstellen
    @Before
    public void setUp() {
        testDatenbank = new TestDatenbank();
        essensplanVermittler = new EssensplanVermittler(testDatenbank.getDatenbank());
        rezeptVermittler = new RezeptVermittler(testDatenbank.getDatenbank());
        essensplanDAO = testDatenbank.getDatenbank().essensplanDAO();
        inhaltEssensplanDAO = testDatenbank.getDatenbank().inhaltEssensplanDAO();
        kategorieDAO = testDatenbank.getDatenbank().kategorieDAO();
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

    // Hilfsmethode: ein einfaches vollständiges Rezept anlegen
    private int rezeptAnlegen(String titel) {
        List<RezeptVermittler.ZutatAngabe> zutaten = Collections.singletonList(new RezeptVermittler.ZutatAngabe("Testzutat", 1, "Stück"));
        Rezept rezept = new Rezept(titel, null, 2);
        return rezeptVermittler.anlegen(rezept, zutaten, Collections.emptyList(), Collections.emptyList());
    }

    // Hilfsmethode: ein Rezept mit Zutaten und Kategorien anlegen
    private int rezeptAnlegen(String titel, List<RezeptVermittler.ZutatAngabe> zutaten, List<String> kategorien) {
        if (zutaten == null || zutaten.isEmpty()) {
            zutaten = Collections.singletonList(new RezeptVermittler.ZutatAngabe("Testzutat", 1, "Stück"));
        }
        Rezept rezept = new Rezept(titel, null, 2);
        return rezeptVermittler.anlegen(rezept, zutaten, kategorien, Collections.emptyList());
    }

    // Hilfsmethode: ein Rezept mit einer bestimmten Standard-Portionszahl anlegen
    private int rezeptAnlegen(String titel, int portionen) {
        List<RezeptVermittler.ZutatAngabe> zutaten = Collections.singletonList(new RezeptVermittler.ZutatAngabe("Testzutat", 1, "Stück"));
        Rezept rezept = new Rezept(titel, null, portionen);
        return rezeptVermittler.anlegen(rezept, zutaten, Collections.emptyList(), Collections.emptyList());
    }

    // Vorhandensein einer Rezept-ID in den Vorschlägen
    private boolean vorschlaegeEnthaltenRezept(List<RezeptVermittler.RezeptDetails> vorschlaege, int rezeptId) {
        for (RezeptVermittler.RezeptDetails details : vorschlaege) {
            if (details.getRezept().getId() == rezeptId) {
                return true;
            }
        }
        return false;
    }

    // Hilfsmethode: eine IllegalArgumentException erwarten
    private void erwarteIllegalArgumentException(Runnable aktion) {
        boolean fehlerAusgeloest = false;
        try {
            aktion.run();
        } catch (IllegalArgumentException e) {
            fehlerAusgeloest = true;
        }
        assertTrue("Es wurde eine IllegalArgumentException erwartet.", fehlerAusgeloest);
    }


    // Einen Essensplan anlegen und abrufen
    @Test
    public void essensplanAnlegenUndAbrufen() {
        int essensplanId = essensplanAnlegen();
        assertTrue(essensplanId > 0);
        assertNotNull(essensplanDAO.nachIdAbrufen(essensplanId));
        assertEquals(1, essensplanVermittler.alleAbrufen().size());
    }

    // Einen erstellten Essensplan bearbeiten
    @Test
    public void essensplanBearbeiten() {
        int essensplanId = essensplanAnlegen();
        Essensplan essensplan = essensplanDAO.nachIdAbrufen(essensplanId);
        essensplan.setWochenstartTag(2);
        essensplanVermittler.bearbeiten(essensplan);
        Essensplan gespeicherterPlan = essensplanDAO.nachIdAbrufen(essensplanId);
        assertNotNull(gespeicherterPlan);
        assertEquals(2, gespeicherterPlan.getWochenstartTag());
    }

    // Unveränderte Rezepte behalten bei der Bearbeitung ihre individuellen Portionen
    @Test
    public void bearbeitenMitEintraegenBehaeltIndividuellePortionenUnveraenderterRezepte() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe");
        long eintragId = essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        essensplanVermittler.portionenAendern((int) eintragId, 4);
        Essensplan essensplan = essensplanDAO.nachIdAbrufen(essensplanId);
        List<EssensplanVermittler.EintragAngabe> neueEintraege = Collections.singletonList(new EssensplanVermittler.EintragAngabe("2026-11-03", rezeptId, null));
        essensplanVermittler.bearbeitenMitEintraegen(essensplan, neueEintraege);
        List<InhaltEssensplan> gespeicherteEintraege = inhaltEssensplanDAO.nachEssensplanIdAbrufen(essensplanId);
        assertEquals(1, gespeicherteEintraege.size());
        InhaltEssensplan gespeicherterEintrag = gespeicherteEintraege.get(0);
        assertEquals((int) eintragId, gespeicherterEintrag.getId());
        assertEquals(4, gespeicherterEintrag.getPortionen());
        assertEquals(2, gespeicherterEintrag.getRezeptPortionen());
    }

    // Bei einem Rezeptwechsel werden die Standardportionen des neuen Rezepts übernommen
    @Test
    public void rezeptwechselUebernimmtStandardportionenUndEntferntAltenEintrag() {
        int essensplanId = essensplanAnlegen();
        int altesRezeptId = rezeptAnlegen("Kartoffelsuppe");
        int neuesRezeptId = rezeptAnlegen("Gemüseeintopf", 5);
        long alterEintragId = essensplanVermittler.inhaltHinzufuegen(essensplanId, altesRezeptId, "2026-11-03");
        essensplanVermittler.portionenAendern((int) alterEintragId, 4);
        Essensplan essensplan = essensplanDAO.nachIdAbrufen(essensplanId);
        List<EssensplanVermittler.EintragAngabe> neueEintraege = Collections.singletonList(new EssensplanVermittler.EintragAngabe("2026-11-03", neuesRezeptId, null));
        essensplanVermittler.bearbeitenMitEintraegen(essensplan, neueEintraege);
        List<InhaltEssensplan> gespeicherteEintraege = inhaltEssensplanDAO.nachEssensplanIdAbrufen(essensplanId);
        assertEquals(1, gespeicherteEintraege.size());
        InhaltEssensplan neuerEintrag = gespeicherteEintraege.get(0);
        assertEquals(neuesRezeptId, neuerEintrag.getRezeptId());
        assertEquals(5, neuerEintrag.getPortionen());
        assertEquals(5, neuerEintrag.getRezeptPortionen());
        assertNull(inhaltEssensplanDAO.nachIdAbrufen((int) alterEintragId));
    }

    // Ein Plan-Zeitraum kann nicht geändert werden, wenn dabei bereits geplante Tage außerhalb des neuen Zeitraums liegen
    @Test
    public void essensplanZeitraumNichtUeberBestehendeEintraegeHinausVerkleinern() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe");
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-05");
        Essensplan essensplan = essensplanDAO.nachIdAbrufen(essensplanId);
        essensplan.setEndDatum("2026-11-03");
        erwarteIllegalArgumentException(() -> essensplanVermittler.bearbeiten(essensplan));
        assertEquals("2026-11-07", essensplanDAO.nachIdAbrufen(essensplanId).getEndDatum());
    }


    // Einen Essensplan mit Einträgen abrufen
    @Test
    public void essensplanMitEintraegenUndRezeptdetailsAbrufen() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe");
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        EssensplanVermittler.EssensplanDetails details = essensplanVermittler.nachIdMitDetailsAbrufen(essensplanId);
        assertNotNull(details);
        assertEquals(essensplanId, details.getEssensplan().getId());
        assertEquals(1, details.getEintraege().size());
        assertEquals("Kartoffelsuppe", details.getEintraege().get(0).getRezeptDetails().getRezept().getTitel());
    }

    // nicht-vorhandenen Plan abrufen
    @Test
    public void nichtVorhandenenEssensplanMitDetailsAbrufenLiefertNull() {
        assertNull(essensplanVermittler.nachIdMitDetailsAbrufen(999));
    }

    // Rezept zum Plan hinzufügen (an bestimmtem Tag)
    @Test
    public void rezeptZumEssensplanHinzufuegen() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe");
        long eintragId = essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        assertTrue(eintragId > 0);
        InhaltEssensplan eintrag = inhaltEssensplanDAO.nachIdAbrufen((int) eintragId);
        assertNotNull(eintrag);
        assertEquals(essensplanId, eintrag.getEssensplanId());
        assertEquals(rezeptId, eintrag.getRezeptId());
        assertEquals("2026-11-03", eintrag.getDatum());
    }

    // Rezept zum Plan hinzufügen an einem Tag außerhalb des Plan-Zeitraums
    @Test
    public void rezeptAusserhalbDesPlanzeitraumsNichtHinzufuegen() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe");
        erwarteIllegalArgumentException(() -> essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-10"));
        assertEquals(0, inhaltEssensplanDAO.nachEssensplanIdAbrufen(essensplanId).size());
    }


    // nicht-vorhandenes Rezept hinzufügen (wird nicht akzeptiert)
    @Test
    public void nichtVorhandenesRezeptNichtHinzufuegen() {
        int essensplanId = essensplanAnlegen();
        erwarteIllegalArgumentException(() -> essensplanVermittler.inhaltHinzufuegen(essensplanId, 999, "2026-11-03"));
    }

    // Einen einzelnen Eintrag aus einem Plan entfernen
    @Test
    public void einzelnenEssensplaneintragEntfernen() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe");
        long eintragId = essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        essensplanVermittler.inhaltEntfernen((int) eintragId);
        assertNull(inhaltEssensplanDAO.nachIdAbrufen((int) eintragId));
        assertEquals(0, inhaltEssensplanDAO.nachEssensplanIdAbrufen(essensplanId).size());
    }


    // Gesamten Plan inkl. Zugehörigkeiten löschen
    @Test
    public void essensplanMitZugehoerigenEintraegenLoeschen() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe");
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        essensplanVermittler.loeschen(essensplanId);
        assertNull(essensplanDAO.nachIdAbrufen(essensplanId));
        assertEquals(0, inhaltEssensplanDAO.nachEssensplanIdAbrufen(essensplanId).size());
    }

    // Einen random Vorschlag für einen Essensplan generieren
    @Test
    public void vorschlaegeOhneFilterBeruecksichtigenAlleRezepte() {
        int essensplanId = essensplanAnlegen();
        int rezept1 = rezeptAnlegen("Kartoffelsuppe");
        int rezept2 = rezeptAnlegen("Gulasch");
        int rezept3 = rezeptAnlegen("Schmorbraten");
        List<RezeptVermittler.RezeptDetails> vorschlaege = essensplanVermittler.vorschlaegeErmitteln(essensplanId, Collections.emptyList(), false);
        assertEquals(3, vorschlaege.size());
        assertTrue(vorschlaegeEnthaltenRezept(vorschlaege, rezept1));
        assertTrue(vorschlaegeEnthaltenRezept(vorschlaege, rezept2));
        assertTrue(vorschlaegeEnthaltenRezept(vorschlaege, rezept3));
    }

    // Einen Vorschlag nach Kategorien gefiltert generieren (mehrere mit ODER verknüpft)
    @Test
    public void kategoriefilterVerknuepftMehrereKategorienMitOder() {
        int essensplanId = essensplanAnlegen();
        int rezeptHauptgericht = rezeptAnlegen("Kartoffelsuppe", Collections.emptyList(), Collections.singletonList("Hauptgericht"));
        int rezeptHerbstlich = rezeptAnlegen("Gulasch", Collections.emptyList(), Collections.singletonList("Herbstlich"));
        int rezeptDessert = rezeptAnlegen("Tiramisu", Collections.emptyList(), Collections.singletonList("Dessert"));
        int hauptgerichtId = kategorieDAO.nachNameAbrufen("Hauptgericht").getId();
        int herbstlichId = kategorieDAO.nachNameAbrufen("Herbstlich").getId();
        List<RezeptVermittler.RezeptDetails> vorschlaege = essensplanVermittler.vorschlaegeErmitteln(essensplanId, Arrays.asList(hauptgerichtId, herbstlichId), false);
        assertEquals(2, vorschlaege.size());
        assertTrue(vorschlaegeEnthaltenRezept(vorschlaege, rezeptHauptgericht));
        assertTrue(vorschlaegeEnthaltenRezept(vorschlaege, rezeptHerbstlich));
        assertFalse(vorschlaegeEnthaltenRezept(vorschlaege, rezeptDessert));
    }

    // Bei den Vorschlägen die Nachhaltigkeit berücksichtigen (Vorschläge mit wiederverwendeten Zutaten)
    @Test
    public void nachhaltigkeitsfilterBeruecksichtigtWiederverwendeteZutaten() {
        int essensplanId = essensplanAnlegen();
        int rezeptImPlan = rezeptAnlegen("Kartoffelsuppe",
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500, "g")),
                Collections.emptyList());
        int rezeptMitGemeinsamerZutat = rezeptAnlegen("Kartoffelsalat",
                Arrays.asList(
                        new RezeptVermittler.ZutatAngabe("Kartoffeln", 600, "g"),
                        new RezeptVermittler.ZutatAngabe("Mayonnaise", 200, "g")),
                Collections.emptyList());
        int rezeptOhneGemeinsameZutat = rezeptAnlegen("Gulasch",
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Zwiebeln", 400, "g")),
                Collections.emptyList());
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptImPlan, "2026-11-03");
        List<RezeptVermittler.RezeptDetails> vorschlaege = essensplanVermittler.vorschlaegeErmitteln(essensplanId, Collections.emptyList(), true);
        assertTrue(vorschlaegeEnthaltenRezept(vorschlaege, rezeptMitGemeinsamerZutat));
        assertFalse(vorschlaegeEnthaltenRezept(vorschlaege, rezeptOhneGemeinsameZutat));
    }

    // Bei den Vorschlägen die Nachhaltigkeit und Kategorien berücksichtigen
    @Test
    public void kategorieUndNachhaltigkeitsfilterWerdenKombiniert() {
        int essensplanId = essensplanAnlegen();
        int rezeptImPlan = rezeptAnlegen("Kartoffelsuppe",
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500, "g")),
                Collections.singletonList("Hauptgericht"));
        int rezeptPassend = rezeptAnlegen("Kartoffelsalat",
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 600, "g")),
                Collections.singletonList("Hauptgericht"));
        int rezeptFalscheKategorie = rezeptAnlegen("Kartoffel-Krapfen", // Sir, das ist ein Krapfen, Sir
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 200, "g")),
                Collections.singletonList("Dessert"));
        int rezeptFalscheZutat = rezeptAnlegen("Graupeneintopf",
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Graupen", 300, "g")),
                Collections.singletonList("Hauptgericht"));
        essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptImPlan, "2026-11-03");
        int hauptgerichtId = kategorieDAO.nachNameAbrufen("Hauptgericht").getId();
        List<RezeptVermittler.RezeptDetails> vorschlaege = essensplanVermittler.vorschlaegeErmitteln(essensplanId, Collections.singletonList(hauptgerichtId), true);
        assertTrue(vorschlaegeEnthaltenRezept(vorschlaege, rezeptPassend));
        assertFalse(vorschlaegeEnthaltenRezept(vorschlaege, rezeptFalscheKategorie));
        assertFalse(vorschlaegeEnthaltenRezept(vorschlaege, rezeptFalscheZutat));
    }

    // Wenn noch keine Rezepte vorhanden sind, der Nachhaltigkeitsfilter aber aktiv ist, werden keine Vorschläge gemacht
    @Test
    public void nachhaltigkeitsfilterOhneBisherigeEintraegeLiefertKeineVorschlaege() {
        int essensplanId = essensplanAnlegen();
        rezeptAnlegen("Kartoffelsuppe",
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500, "g")),
                Collections.emptyList());
        List<RezeptVermittler.RezeptDetails> vorschlaege = essensplanVermittler.vorschlaegeErmitteln(essensplanId, Collections.emptyList(), true);
        assertTrue(vorschlaege.isEmpty());
    }

    // Einen einzelnen random Vorschlag ermitteln
    @Test
    public void zufaelligenVorschlagErmitteln() {
        int essensplanId = essensplanAnlegen();
        rezeptAnlegen("Kartoffelsuppe");
        RezeptVermittler.RezeptDetails vorschlag = essensplanVermittler.zufaelligenVorschlagErmitteln(essensplanId, Collections.emptyList(), false);
        assertNotNull(vorschlag);
        assertEquals("Kartoffelsuppe", vorschlag.getRezept().getTitel());
    }


    // Wenn noch keine Rezepte vorhanden sind, werden keine Vorschläge gemacht
    @Test
    public void zufaelligenVorschlagOhnePassendeRezepteLiefertNull() {
        int essensplanId = essensplanAnlegen();
        RezeptVermittler.RezeptDetails vorschlag = essensplanVermittler.zufaelligenVorschlagErmitteln(essensplanId, Collections.emptyList(), false);
        assertNull(vorschlag);
    }

    // Standardmäßige Übernahme der Portionsgröße aus dem Rezept und Änderung dieser im Plan
    @Test
    public void portionenWerdenAusRezeptUebernommenUndKoennenGeaendertWerden() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe");
        long eintragId = essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        InhaltEssensplan eintrag = inhaltEssensplanDAO.nachIdAbrufen((int) eintragId);
        assertEquals(2, eintrag.getPortionen());
        essensplanVermittler.portionenAendern((int) eintragId, 4);
        eintrag = inhaltEssensplanDAO.nachIdAbrufen((int) eintragId);
        assertEquals(4, eintrag.getPortionen());
    }

    // Die Vorschlagsblöcke verwenden ihre Kategorien unabhängig voneinander
    @Test
    public void vorschlagsbloeckeVerwendenUnabhaengigeKategorien() {
        rezeptAnlegen("Haferflocken", Collections.emptyList(), Collections.singletonList("Frühstück"));
        rezeptAnlegen("Kartoffelsuppe", Collections.emptyList(), Collections.singletonList("Mittagessen"));
        int fruehstueckId = kategorieDAO.nachNameAbrufen("Frühstück").getId();
        int mittagessenId = kategorieDAO.nachNameAbrufen("Mittagessen").getId();
        List<List<Integer>> kategorienProBlock = Arrays.asList(Collections.singletonList(fruehstueckId), Collections.singletonList(mittagessenId));
        List<Boolean> nachhaltigkeitProBlock = Arrays.asList(true, false);
        List<List<String>> vorhandeneTitelProTag = Arrays.asList(Collections.emptyList(), Collections.emptyList());
        List<List<String>> ergebnis = essensplanVermittler.vorschlaegeFuerZeitraumErmitteln(kategorienProBlock, nachhaltigkeitProBlock, vorhandeneTitelProTag);
        assertEquals(2, ergebnis.size());
        assertEquals("Haferflocken", ergebnis.get(0).get(0));
        assertEquals("Haferflocken", ergebnis.get(1).get(0));
        assertEquals("Kartoffelsuppe", ergebnis.get(0).get(1));
        assertEquals("Kartoffelsuppe", ergebnis.get(1).get(1));
    }

    // Der erste nachhaltige Vorschlag funktioniert auch ohne vorherige Zutaten
    @Test
    public void ersterNachhaltigerVorschlagWirdAuchOhneZutatenbasisErstellt() {
        essensplanAnlegen();
        rezeptAnlegen("Kartoffelsuppe", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500, "g")), Collections.emptyList());
        List<List<Integer>> kategorienProBlock = Collections.singletonList(Collections.emptyList());
        List<Boolean> nachhaltigkeitProBlock = Collections.singletonList(true);
        List<List<String>> vorhandeneTitelProTag = Arrays.asList(Collections.emptyList(), Collections.emptyList());
        List<List<String>> ergebnis = essensplanVermittler.vorschlaegeFuerZeitraumErmitteln(kategorienProBlock, nachhaltigkeitProBlock, vorhandeneTitelProTag);
        assertEquals(2, ergebnis.size());
        assertEquals("Kartoffelsuppe", ergebnis.get(0).get(0));
        assertEquals("Kartoffelsuppe", ergebnis.get(1).get(0));
    }

    // Bereits vorhandene manuelle Eingaben bleiben erhalten
    @Test
    public void vorhandeneEintraegeWerdenNichtUeberschrieben() {
        essensplanAnlegen();
        rezeptAnlegen("Manuell eingetragenes Gericht");
        rezeptAnlegen("Neues Gericht");
        List<List<Integer>> kategorienProBlock = Collections.singletonList(Collections.emptyList());
        List<Boolean> nachhaltigkeitProBlock = Collections.singletonList(false);
        List<List<String>> vorhandeneTitelProTag = Collections.singletonList(Collections.singletonList("Manuell eingetragenes Gericht"));
        List<List<String>> ergebnis = essensplanVermittler.vorschlaegeFuerZeitraumErmitteln(kategorienProBlock, nachhaltigkeitProBlock, vorhandeneTitelProTag);
        assertEquals("Manuell eingetragenes Gericht", ergebnis.get(0).get(0));
    }

    // Nachhaltigkeit schließt Rezepte ohne gemeinsame Zutaten nicht aus
    @Test
    public void nachhaltigkeitSchliesstRezepteOhneGemeinsameZutatenNichtAus() {
        essensplanAnlegen();
        rezeptAnlegen("Kartoffelsuppe", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500, "g")), Collections.emptyList());
        rezeptAnlegen("Gulasch", Collections.singletonList(new RezeptVermittler.ZutatAngabe("Zwiebeln", 300, "g")), Collections.singletonList("Hauptgericht"));
        int hauptgerichtId = kategorieDAO.nachNameAbrufen("Hauptgericht").getId();
        List<List<Integer>> kategorienProBlock = Collections.singletonList(Collections.singletonList(hauptgerichtId));
        List<Boolean> nachhaltigkeitProBlock = Collections.singletonList(true);
        List<List<String>> vorhandeneTitelProTag = Arrays.asList(Collections.singletonList("Kartoffelsuppe"), Collections.emptyList());
        List<List<String>> ergebnis = essensplanVermittler.vorschlaegeFuerZeitraumErmitteln(kategorienProBlock, nachhaltigkeitProBlock, vorhandeneTitelProTag);
        assertEquals("Gulasch", ergebnis.get(1).get(0));
    }

    // Nachhaltigkeitslogik prüft Zutaten anderer Tage auch bei Tagesgenerierung
    @Test
    public void tagesvorschlaegeBeruecksichtigenZutatenAusAllenTagen() {
        essensplanAnlegen();
        rezeptAnlegen("Kartoffelsuppe",
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 500, "g")),
                Collections.singletonList("Suppe"));
        rezeptAnlegen("Kartoffelsalat",
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Kartoffeln", 300, "g")),
                Collections.singletonList("Mittagessen"));
        int mittagessenId = kategorieDAO.nachNameAbrufen("Mittagessen").getId();
        List<List<Integer>> kategorienProBlock = Collections.singletonList(Collections.singletonList(mittagessenId));
        List<Boolean> nachhaltigkeitProBlock = Collections.singletonList(true);
        List<String> vorhandeneTitelAmTag = Collections.emptyList();
        List<String> alleVorhandenenTitel = Collections.singletonList("Kartoffelsuppe");
        List<List<String>> ergebnis = essensplanVermittler.vorschlaegeFuerTagErmitteln(kategorienProBlock, nachhaltigkeitProBlock, vorhandeneTitelAmTag, alleVorhandenenTitel);
        assertEquals(1, ergebnis.size());
        assertEquals(1, ergebnis.get(0).size());
        assertEquals("Kartoffelsalat", ergebnis.get(0).get(0));
    }

    // Vorhandene Einträge bleiben bei Tagesvorschlägen erhalten
    @Test
    public void tagesvorschlaegeUeberschreibenKeineVorhandenenEintraege() {
        essensplanAnlegen();
        rezeptAnlegen("Kartoffelsuppe");
        rezeptAnlegen("Gulasch");
        List<List<Integer>> kategorienProBlock = Arrays.asList(Collections.emptyList(), Collections.emptyList());
        List<Boolean> nachhaltigkeitProBlock = Arrays.asList(false, false);
        List<String> vorhandeneTitelAmTag = Collections.singletonList("Essen gehen");
        List<String> alleVorhandenenTitel = Collections.singletonList("Essen gehen");
        List<List<String>> ergebnis = essensplanVermittler.vorschlaegeFuerTagErmitteln(kategorienProBlock, nachhaltigkeitProBlock, vorhandeneTitelAmTag, alleVorhandenenTitel);
        assertEquals(1, ergebnis.size());
        assertEquals(2, ergebnis.get(0).size());
        assertEquals("Essen gehen", ergebnis.get(0).get(0));
        assertFalse(ergebnis.get(0).get(1).isEmpty());
    }

    // Ein nicht erfüllbarer Block verhindert keine anderen Blockvorschläge
    @Test
    public void nichtErfuellbarerVorschlagsblockBlockiertKeineAnderenBloecke() {
        essensplanAnlegen();
        rezeptAnlegen("Kartoffelsuppe", Collections.emptyList(), Collections.singletonList("Mittagessen"));
        Kategorie dessert = new Kategorie("Dessert");
        int dessertId = (int) kategorieDAO.einfuegen(dessert);
        int mittagessenId = kategorieDAO.nachNameAbrufen("Mittagessen").getId();
        List<List<Integer>> kategorienProBlock = Arrays.asList(Collections.singletonList(dessertId), Collections.singletonList(mittagessenId));
        List<Boolean> nachhaltigkeitProBlock = Arrays.asList(false, false);
        List<List<String>> vorhandeneTitelProTag = Arrays.asList(Collections.emptyList(), Collections.emptyList());
        List<List<String>> ergebnis = essensplanVermittler.vorschlaegeFuerZeitraumErmitteln(kategorienProBlock, nachhaltigkeitProBlock, vorhandeneTitelProTag);
        assertEquals(2, ergebnis.size());
        for (List<String> tag : ergebnis) {
            assertEquals(2, tag.size());
            assertEquals("", tag.get(0));
            assertEquals("Kartoffelsuppe", tag.get(1));
        }
    }

    // Ungültige Vorschlagskriterien ablehnen
    @Test
    public void unvollstaendigeVorschlagskriterienWerdenAbgelehnt() {
        erwarteIllegalArgumentException(() -> essensplanVermittler.vorschlaegeFuerZeitraumErmitteln(null, Collections.emptyList(), Collections.emptyList()));
        erwarteIllegalArgumentException(() -> essensplanVermittler.vorschlaegeFuerZeitraumErmitteln(Collections.singletonList(Collections.emptyList()), Collections.emptyList(), Collections.emptyList()));
    }

    // Freie Essenseinträge werden beim Speichern wiederverwendet
    @Test
    public void essensplanMitEintraegenSpeichertUndWiederverwendetFreieEintraege() {
        int rezeptId = rezeptAnlegen("Kartoffelsuppe");
        Essensplan essensplan = new Essensplan("2026-11-01", "2026-11-07", 1);
        List<EssensplanVermittler.EintragAngabe> eintraege =
                Arrays.asList(new EssensplanVermittler.EintragAngabe("2026-11-01", rezeptId, null),
                        new EssensplanVermittler.EintragAngabe("2026-11-02", null, "Essen gehen"),
                        new EssensplanVermittler.EintragAngabe("2026-11-03", null, "Essen gehen"));
        long essensplanId = essensplanVermittler.anlegenMitEintraegen(essensplan, eintraege);
        assertTrue(essensplanId > 0);
        List<InhaltEssensplan> gespeicherteEintraege = inhaltEssensplanDAO.nachEssensplanIdAbrufen((int) essensplanId);
        assertEquals(3, gespeicherteEintraege.size());
        assertEquals(rezeptId, gespeicherteEintraege.get(0).getRezeptId());
        assertEquals(gespeicherteEintraege.get(1).getRezeptId(), gespeicherteEintraege.get(2).getRezeptId());
        Rezept freierEintrag = rezeptVermittler.nachIdMitDetailsAbrufen(gespeicherteEintraege.get(1).getRezeptId()).getRezept();
        assertEquals("Essen gehen", freierEintrag.getTitel());
        assertEquals(1, freierEintrag.getPortionen());
    }

    // Freie Rezepte werden bei der Suche berücksichtigt
    @Test
    public void essensplanEintraegeAbrufenFindetRezepteUndFreieEintraege() {
        rezeptAnlegen("Kartoffelsuppe");
        Rezept freierEintrag = rezeptVermittler.freienEintragNachTitelAbrufenOderAnlegen("Essen gehen");
        assertNotNull(freierEintrag);
        List<Rezept> alle = essensplanVermittler.essensplanEintraegeAbrufen("");
        assertEquals(2, alle.size());
        List<Rezept> gefiltert = essensplanVermittler.essensplanEintraegeAbrufen("gehen");
        assertEquals(1, gefiltert.size());
        assertEquals("Essen gehen", gefiltert.get(0).getTitel());
    }

    // Individuelle Portionszahlen werden beim Anlegen eines Essensplans gespeichert
    @Test
    public void essensplanAnlegenSpeichertIndividuellePortionen() {
        int rezeptId = rezeptAnlegen("Kartoffelsuppe", 2);
        Essensplan essensplan = new Essensplan("2026-11-01", "2026-11-07", 6);
        List<EssensplanVermittler.EintragAngabe> eintraege = Collections.singletonList(new EssensplanVermittler.EintragAngabe("2026-11-03", rezeptId, null, 4));
        int essensplanId = (int) essensplanVermittler.anlegenMitEintraegen(essensplan, eintraege);
        List<InhaltEssensplan> gespeicherteEintraege = inhaltEssensplanDAO.nachEssensplanIdAbrufen(essensplanId);
        assertEquals(1, gespeicherteEintraege.size());
        assertEquals(4, gespeicherteEintraege.get(0).getPortionen());
        assertEquals(2, gespeicherteEintraege.get(0).getRezeptPortionen());
    }

    // Individuelle Portionszahlen können bei der Planbearbeitung geändert werden
    @Test
    public void bearbeitenMitEintraegenAendertIndividuellePortionen() {
        int essensplanId = essensplanAnlegen();
        int rezeptId = rezeptAnlegen("Kartoffelsuppe", 2);
        long eintragId = essensplanVermittler.inhaltHinzufuegen(essensplanId, rezeptId, "2026-11-03");
        Essensplan essensplan = essensplanDAO.nachIdAbrufen(essensplanId);
        List<EssensplanVermittler.EintragAngabe> neueEintraege = Collections.singletonList(new EssensplanVermittler.EintragAngabe("2026-11-03", rezeptId, null, 5));
        essensplanVermittler.bearbeitenMitEintraegen(essensplan, neueEintraege);
        InhaltEssensplan gespeicherterEintrag = inhaltEssensplanDAO.nachIdAbrufen((int) eintragId);
        assertNotNull(gespeicherterEintrag);
        assertEquals(5, gespeicherterEintrag.getPortionen());
        assertEquals(2, gespeicherterEintrag.getRezeptPortionen());
    }

    // Ein neues Rezept erhält bei der Bearbeitung zunächst seine Standardportionen
    @Test
    public void neuesRezeptUebernimmtStandardportionenTrotzIndividuellerAlterPortionen() {
        int essensplanId = essensplanAnlegen();
        int altesRezeptId = rezeptAnlegen("Kartoffelsuppe", 2);
        int neuesRezeptId = rezeptAnlegen("Gemüseeintopf", 5);
        long alterEintragId = essensplanVermittler.inhaltHinzufuegen(essensplanId, altesRezeptId, "2026-11-03");
        essensplanVermittler.portionenAendern((int) alterEintragId, 4);
        Essensplan essensplan = essensplanDAO.nachIdAbrufen(essensplanId);
        List<EssensplanVermittler.EintragAngabe> neueEintraege = Collections.singletonList(new EssensplanVermittler.EintragAngabe("2026-11-03", neuesRezeptId, null));
        essensplanVermittler.bearbeitenMitEintraegen(essensplan, neueEintraege);
        List<InhaltEssensplan> gespeicherteEintraege = inhaltEssensplanDAO.nachEssensplanIdAbrufen(essensplanId);
        assertEquals(1, gespeicherteEintraege.size());
        InhaltEssensplan neuerEintrag = gespeicherteEintraege.get(0);
        assertEquals(neuesRezeptId, neuerEintrag.getRezeptId());
        assertEquals(5, neuerEintrag.getPortionen());
        assertEquals(5, neuerEintrag.getRezeptPortionen());
    }

    // Eine individuelle Portionszahl muss mindestens 1 betragen
    @Test
    public void eintragAngabeLehntUngueltigePortionszahlAb() {
        boolean fehlerAusgeloest = false;
        try {
            new EssensplanVermittler.EintragAngabe("2026-11-03", 1, null, 0);
        } catch (IllegalArgumentException exception) {
            fehlerAusgeloest = true;
        }
        assertTrue("Eine Portionszahl unter 1 muss abgelehnt werden.", fehlerAusgeloest);
    }

    // Vollständige Rezepte erhalten ihre Standardportionen, freie Einträge eine Portion
    @Test
    public void standardPortionenWerdenAnhandDerTitelErmittelt() {
        rezeptAnlegen("Kartoffelsuppe", 2);

        Map<String, Integer> portionen =
                essensplanVermittler.standardPortionenFuerTitelAbrufen(
                        Arrays.asList(
                                "Kartoffelsuppe",
                                "Essen gehen"
                        )
                );

        assertEquals(Integer.valueOf(2), portionen.get("kartoffelsuppe"));
        assertEquals(Integer.valueOf(1), portionen.get("essen gehen"));
    }
}
