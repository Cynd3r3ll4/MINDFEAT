package de.mindfeat.app.model.datengrundlage.dao;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import de.mindfeat.app.model.datengrundlage.TestDatenbank;
import de.mindfeat.app.model.datengrundlage.entitaeten.Rezept;
import de.mindfeat.app.model.datengrundlage.entitaeten.RezeptZutat;
import de.mindfeat.app.model.datengrundlage.entitaeten.Zutat;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)

public class RezeptDAOTest {

    private TestDatenbank testDatenbank;
    private RezeptDAO rezeptDAO;
    private RezeptZutatDAO rezeptZutatDAO;
    private ZutatDAO zutatDAO;

    // Eine In-Memory-Datenbank für die Tests erstellen
    @Before
    public void setUp() {
        testDatenbank = new TestDatenbank();
        rezeptDAO = testDatenbank.getDatenbank().rezeptDAO();
        zutatDAO = testDatenbank.getDatenbank().zutatDAO();
        rezeptZutatDAO = testDatenbank.getDatenbank().rezeptZutatDAO();
    }

    // Die Datenbank nach jedem Test schließen
    @After
    public void tearDown() {
        if (testDatenbank != null) {
            testDatenbank.schliessen();
        }
    }

    // Hilfsmethode: Ein vollständiges Testrezept mit Zutatenzuordnung anlegen
    private void rezeptMitZutatAnlegen(String titel, String zutatenName) {
        Rezept rezept = new Rezept(titel, null, 2);
        long rezeptId = rezeptDAO.einfuegen(rezept);
        Zutat zutat = new Zutat(zutatenName);
        long zutatId = zutatDAO.einfuegen(zutat);
        rezeptZutatDAO.einfuegen(new RezeptZutat((int) rezeptId, (int) zutatId, 1.0, "Stück"));
    }

    // Ein Rezept wird gespeichert und kann anhand seiner ID abgerufen werden
    @Test
    public void rezeptEinfuegenUndAbrufen() {
        Rezept rezept = new Rezept("Graupeneintopf", null, 4);
        long id = rezeptDAO.einfuegen(rezept);
        Rezept gespeichertesRezept = rezeptDAO.nachIdAbrufen((int) id);
        assertNotNull(gespeichertesRezept);
        assertEquals("Graupeneintopf", gespeichertesRezept.getTitel());
        assertEquals(4, gespeichertesRezept.getPortionen());
    }

    // Ein vorhandenes Rezept wird aktualisiert
    @Test
    public void rezeptAktualisieren() {
        Rezept rezept = new Rezept("Graupeneintopf", null, 4);
        long id = rezeptDAO.einfuegen(rezept);
        rezept.setId((int) id);
        rezept.setTitel("Gerstensuppe");
        rezept.setPortionen(2);
        int anzahlAktualisierterRezepte = rezeptDAO.aktualisieren(rezept);
        Rezept aktualisiertesRezept = rezeptDAO.nachIdAbrufen((int) id);
        assertEquals(1, anzahlAktualisierterRezepte);
        assertEquals("Gerstensuppe", aktualisiertesRezept.getTitel());
        assertEquals(2, aktualisiertesRezept.getPortionen());
    }

    // Ein vorhandenes Rezept wird gelöscht
    @Test
    public void rezeptLoeschen() {
        Rezept rezept = new Rezept("Graupeneintopf", null, 4);
        long id = rezeptDAO.einfuegen(rezept);
        rezept.setId((int) id);
        int anzahlGeloeschterRezepte = rezeptDAO.loeschen(rezept);
        assertEquals(1, anzahlGeloeschterRezepte);
        assertNull(rezeptDAO.nachIdAbrufen((int) id));
    }

    // Nur Rezepte mit mindestens einer Zutat werden regulär abgerufen
    @Test
    public void alleRezepteAbrufen() {
        rezeptMitZutatAnlegen("Schnitzel", "Fleisch");
        rezeptMitZutatAnlegen("Graupeneintopf", "Graupen");
        rezeptMitZutatAnlegen("Apfelpfannkuchen", "Äpfel");
        List<Rezept> rezepte = rezeptDAO.alleAbrufen();
        assertEquals(3, rezepte.size());
        assertEquals("Apfelpfannkuchen", rezepte.get(0).getTitel());
        assertEquals("Graupeneintopf", rezepte.get(1).getTitel());
        assertEquals("Schnitzel", rezepte.get(2).getTitel());
    }


    // Freie Essenseinträge erscheinen nicht in der normalen Rezeptsammlung
    @Test
    public void freieEintraegeWerdenAusRezeptsammlungAusgeschlossen() {
        rezeptDAO.einfuegen(new Rezept("Bei Mama essen"));
        assertTrue(rezeptDAO.alleAbrufen().isEmpty());
        assertTrue(rezeptDAO.nachSuchtextAbrufen("Mama").isEmpty());
        assertEquals(1, rezeptDAO.alleFuerEssensplanAbrufen().size());
    }

    // Eine nicht vorhandene Rezept-ID liefert kein Ergebnis
    @Test
    public void nichtVorhandenesRezeptAbrufen() {
        Rezept rezept = rezeptDAO.nachIdAbrufen(999);
        assertNull(rezept);
    }
}
