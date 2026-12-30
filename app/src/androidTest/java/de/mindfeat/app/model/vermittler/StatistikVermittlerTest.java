package de.mindfeat.app.model.vermittler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.util.List;

import de.mindfeat.app.model.datengrundlage.TestDatenbank;
import de.mindfeat.app.model.datengrundlage.dao.EssensplanDAO;
import de.mindfeat.app.model.datengrundlage.dao.InhaltEssensplanDAO;
import de.mindfeat.app.model.datengrundlage.dao.RezeptDAO;
import de.mindfeat.app.model.datengrundlage.entitaeten.Essensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.InhaltEssensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.Rezept;

@RunWith(AndroidJUnit4.class)
public class StatistikVermittlerTest {

    private TestDatenbank testDatenbank;
    private StatistikVermittler statistikVermittler;
    private EssensplanDAO essensplanDAO;
    private RezeptDAO rezeptDAO;
    private InhaltEssensplanDAO inhaltEssensplanDAO;

    @Before
    public void setUp() {
        testDatenbank = new TestDatenbank();
        essensplanDAO = testDatenbank.getDatenbank().essensplanDAO();
        rezeptDAO = testDatenbank.getDatenbank().rezeptDAO();
        inhaltEssensplanDAO = testDatenbank.getDatenbank().inhaltEssensplanDAO();
        statistikVermittler = new StatistikVermittler(testDatenbank.getDatenbank());
    }

    @After
    public void tearDown() {
        if (testDatenbank != null) {
            testDatenbank.schliessen();
        }
    }

    // Einen Essensplan für die Testdatenbank anlegen
    private int essensplanAnlegen(String startDatum, String endDatum) {
        Essensplan essensplan = new Essensplan(startDatum, endDatum, 1);
        return (int) essensplanDAO.einfuegen(essensplan);
    }

    // Ein Rezept oder einen freien Essenseintrag anlegen
    private int rezeptAnlegen(String titel) {
        Rezept rezept = new Rezept(titel);
        return (int) rezeptDAO.einfuegen(rezept);
    }

    // Einen Rezept-Eintrag für einen bestimmten Tag anlegen
    private void eintragAnlegen(int essensplanId, int rezeptId, String datum) {
        InhaltEssensplan inhalt = new InhaltEssensplan(essensplanId, rezeptId, datum, 1, 1);
        inhaltEssensplanDAO.einfuegen(inhalt);
    }

    // Der zuerst gespeicherte Essensplan bestimmt den Statistikbeginn
    @Test
    public void erstesStartdatumAbrufenVerwendetZuerstGespeichertenPlan() {
        essensplanAnlegen("2026-04-10", "2026-04-16");
        essensplanAnlegen("2025-01-01", "2025-01-07");
        String startdatum = statistikVermittler.erstesStartdatumAbrufen();
        assertEquals("2026-04-10", startdatum);
    }

    // Ohne gespeicherten Essensplan existiert noch kein Statistikbeginn
    @Test
    public void erstesStartdatumAbrufenOhneEssensplanLiefertNull() {
        assertNull(statistikVermittler.erstesStartdatumAbrufen());
    }

    // Ohne Statistikbeginn kann kein Zeitraum ermittelt werden
    @Test
    public void zeitraumErmittelnOhneStartdatumLiefertNull() {
        StatistikVermittler.StatistikZeitraum zeitraum = statistikVermittler.zeitraumErmitteln(null, LocalDate.of(2026, 6, 1));
        assertNull(zeitraum);
    }

    // Vor Ablauf der ersten 365 Tage läuft der erste Zeitraum
    @Test
    public void ersterZeitraumIstVorAblaufVon365TagenAktiv() {
        StatistikVermittler.StatistikZeitraum zeitraum = statistikVermittler.zeitraumErmitteln("2026-01-01", LocalDate.of(2026, 12, 31));
        assertFalse(zeitraum.isRueckblickAktiv());
        assertEquals(LocalDate.of(2026, 1, 1), zeitraum.getStartDatum());
        assertEquals(LocalDate.of(2027, 1, 1), zeitraum.getEndDatum());
        assertEquals(LocalDate.of(2027, 1, 1), zeitraum.getNaechsteStatistik());
    }

    // Am Tag nach Ablauf der ersten 365 Tage beginnt der Rückblick
    @Test
    public void rueckblickBeginntNachAblaufVon365Tagen() {
        StatistikVermittler.StatistikZeitraum zeitraum = statistikVermittler.zeitraumErmitteln("2026-01-01", LocalDate.of(2027, 1, 1));
        assertTrue(zeitraum.isRueckblickAktiv());
        assertEquals(LocalDate.of(2026, 1, 1), zeitraum.getStartDatum());
        assertEquals(LocalDate.of(2027, 1, 1), zeitraum.getEndDatum());
    }

    // Der Rückblick bleibt bis zum letzten Tag des Monats sichtbar
    @Test
    public void rueckblickIstBisZumLetztenTagDesMonatsSichtbar() {
        StatistikVermittler.StatistikZeitraum zeitraum = statistikVermittler.zeitraumErmitteln("2026-01-01", LocalDate.of(2027, 1, 31));
        assertTrue(zeitraum.isRueckblickAktiv());
    }

    // Nach dem Rückblickmonat läuft bereits der nächste Statistikzeitraum
    @Test
    public void nachRueckblickmonatBeginntNaechsterZeitraum() {
        StatistikVermittler.StatistikZeitraum zeitraum = statistikVermittler.zeitraumErmitteln("2026-01-01", LocalDate.of(2027, 2, 1));
        assertFalse(zeitraum.isRueckblickAktiv());
        assertEquals(LocalDate.of(2027, 1, 1), zeitraum.getStartDatum());
        assertEquals(LocalDate.of(2028, 1, 1), zeitraum.getEndDatum());
    }

    // Nach weiteren 365 Tagen wird die nächste Statistik angezeigt
    @Test
    public void zweiterRueckblickBeginntNachWeiteren365Tagen() {
        StatistikVermittler.StatistikZeitraum zeitraum = statistikVermittler.zeitraumErmitteln("2026-01-01", LocalDate.of(2028, 1, 1));
        assertTrue(zeitraum.isRueckblickAktiv());
        assertEquals(LocalDate.of(2027, 1, 1), zeitraum.getStartDatum());
        assertEquals(LocalDate.of(2028, 1, 1), zeitraum.getEndDatum());
    }

    // Einträge werden nach Häufigkeit sortiert und auf drei begrenzt
    @Test
    public void top3AbrufenZaehltEintraegeUndSortiertNachHaeufigkeit() {
        int essensplanId = essensplanAnlegen("2025-12-31", "2027-01-02");
        int kartoffelsuppeId = rezeptAnlegen("Kartoffelsuppe");
        int gulaschId = rezeptAnlegen("Gulasch");
        int essenGehenId = rezeptAnlegen("Essen gehen");
        int pizzaId = rezeptAnlegen("Pizza");
        eintragAnlegen(essensplanId, kartoffelsuppeId, "2026-01-02");
        eintragAnlegen(essensplanId, kartoffelsuppeId, "2026-03-10");
        eintragAnlegen(essensplanId, kartoffelsuppeId, "2026-08-15");
        eintragAnlegen(essensplanId, gulaschId, "2026-02-01");
        eintragAnlegen(essensplanId, gulaschId, "2026-05-01");
        eintragAnlegen(essensplanId, essenGehenId, "2026-06-01");
        eintragAnlegen(essensplanId, pizzaId, "2027-01-01");
        eintragAnlegen(essensplanId, pizzaId, "2025-12-31");
        List<InhaltEssensplanDAO.TopRezept> top3 = statistikVermittler.top3Abrufen(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1));
        assertEquals(3, top3.size());
        assertEquals("Kartoffelsuppe", top3.get(0).titel);
        assertEquals(3, top3.get(0).anzahl);
        assertEquals("Gulasch", top3.get(1).titel);
        assertEquals(2, top3.get(1).anzahl);
        assertEquals("Essen gehen", top3.get(2).titel);
        assertEquals(1, top3.get(2).anzahl);
    }

    // Bei gleicher Häufigkeit wird alphabetisch sortiert
    @Test
    public void top3AbrufenSortiertBeiGleicherHaeufigkeitAlphabetisch() {
        int essensplanId = essensplanAnlegen("2026-01-01", "2026-12-31");
        int gulaschId = rezeptAnlegen("Gulasch");
        int kartoffelsuppeId = rezeptAnlegen("Kartoffelsuppe");
        eintragAnlegen(essensplanId, gulaschId, "2026-02-01");
        eintragAnlegen(essensplanId, kartoffelsuppeId, "2026-02-02");
        List<InhaltEssensplanDAO.TopRezept> top3 = statistikVermittler.top3Abrufen(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1));
        assertEquals(2, top3.size());
        assertEquals("Gulasch", top3.get(0).titel);
        assertEquals("Kartoffelsuppe", top3.get(1).titel);
    }

    // Ein ungültiger Statistikzeitraum wird abgelehnt
    @Test
    public void top3AbrufenLehntUngueltigenZeitraumAb() {
        boolean fehlerAusgeloest = false;
        try {
            statistikVermittler.top3Abrufen(LocalDate.of(2027, 1, 1), LocalDate.of(2026, 1, 1));
        } catch (IllegalArgumentException exception) {
            fehlerAusgeloest = true;
        }
        assertTrue(fehlerAusgeloest);
    }
}
