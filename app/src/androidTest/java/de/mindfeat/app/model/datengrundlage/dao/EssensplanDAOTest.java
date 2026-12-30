package de.mindfeat.app.model.datengrundlage.dao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertNotNull;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import de.mindfeat.app.model.datengrundlage.TestDatenbank;
import de.mindfeat.app.model.datengrundlage.entitaeten.Essensplan;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

@RunWith(AndroidJUnit4.class)
public class EssensplanDAOTest {

    private TestDatenbank testDatenbank;
    private EssensplanDAO essensplanDAO;

    // Vor jedem Test eine neue In-Memory-Datenbank erstellen
    @Before
    public void setUp() {
        testDatenbank = new TestDatenbank();
        essensplanDAO = testDatenbank.getDatenbank().essensplanDAO();
    }

    // Nach jedem Test die Datenbank schließen
    @After
    public void tearDown() {
        if (testDatenbank != null) {
            testDatenbank.schliessen();
        }
    }

    // Einen neuen Essensplan einfügen und anhand seiner ID abrufen
    @Test
    public void einfuegenUndNachIdAbrufen() {
        Essensplan essensplan = new Essensplan("2026-11-02", "2026-11-08", 1);
        long id = essensplanDAO.einfuegen(essensplan);
        Essensplan gespeichert = essensplanDAO.nachIdAbrufen((int) id);
        assertNotNull(gespeichert);
        assertEquals("2026-11-02", gespeichert.getStartDatum());
        assertEquals("2026-11-08", gespeichert.getEndDatum());
        assertEquals(1, gespeichert.getWochenstartTag());
    }

    // Einen vorhandenen Essensplan aktualisieren
    @Test
    public void aktualisieren() {
        Essensplan essensplan = new Essensplan("2026-11-02", "2026-11-08", 1);
        long id = essensplanDAO.einfuegen(essensplan);
        essensplan.setId((int) id);
        Essensplan aktualisiert = new Essensplan("2026-11-09", "2026-11-15", 2);
        aktualisiert.setId((int) id);
        int anzahl = essensplanDAO.aktualisieren(aktualisiert);
        Essensplan gespeichert = essensplanDAO.nachIdAbrufen((int) id);
        assertEquals(1, anzahl);
        assertEquals("2026-11-09", gespeichert.getStartDatum());
        assertEquals("2026-11-15", gespeichert.getEndDatum());
        assertEquals(2, gespeichert.getWochenstartTag());
    }

    // Einen vorhandenen Essensplan löschen
    @Test
    public void loeschen() {
        Essensplan essensplan = new Essensplan("2026-11-02", "2026-11-08", 1);
        long id = essensplanDAO.einfuegen(essensplan);
        essensplan.setId((int) id);
        int anzahl = essensplanDAO.loeschen(essensplan);
        assertEquals(1, anzahl);
        assertNull(essensplanDAO.nachIdAbrufen((int) id));
    }

    // Alle Essenspläne nach Startdatum absteigend abrufen
    @Test
    public void alleAbrufenSortiertNachStartdatumAbsteigend() {
        Essensplan planFrueher = new Essensplan("2026-11-02", "2026-11-08", 1);
        Essensplan planSpaeter = new Essensplan("2026-11-09", "2026-11-15", 1);
        essensplanDAO.einfuegen(planFrueher);
        essensplanDAO.einfuegen(planSpaeter);
        List<Essensplan> plaene = essensplanDAO.alleAbrufen();
        assertEquals(2, plaene.size());
        assertEquals("2026-11-09", plaene.get(0).getStartDatum());
        assertEquals("2026-11-02", plaene.get(1).getStartDatum());
    }

    // Bei einer nicht vorhandenen ID null zurückgeben
    @Test
    public void nachIdAbrufenNichtVorhanden() {
        Essensplan gespeichert = essensplanDAO.nachIdAbrufen(999);
        assertNull(gespeichert);
    }

    // Nur Essenspläne vor dem Stichtag als abgelaufen abrufen
    @Test
    public void vorEnddatumAbrufen() {
        Essensplan alterPlan = new Essensplan("2024-12-01", "2024-12-29", 1);
        Essensplan planAmStichtag = new Essensplan("2025-12-23", "2025-12-30", 1);
        Essensplan neuerPlan = new Essensplan("2025-12-24", "2025-12-31", 1);
        essensplanDAO.einfuegen(alterPlan);
        essensplanDAO.einfuegen(planAmStichtag);
        essensplanDAO.einfuegen(neuerPlan);
        List<Essensplan> abgelaufene = essensplanDAO.vorEnddatumAbrufen("2025-12-30");
        assertEquals(1, abgelaufene.size());
        assertEquals("2024-12-29", abgelaufene.get(0).getEndDatum());
    }
}
