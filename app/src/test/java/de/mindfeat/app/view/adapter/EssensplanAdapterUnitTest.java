package de.mindfeat.app.view.adapter;

import static org.junit.Assert.assertEquals;
import org.junit.Test;
import de.mindfeat.app.model.datengrundlage.entitaeten.Essensplan;

public class EssensplanAdapterUnitTest {

    // Ein mehrtägiger Zeitraum wird korrekt formatiert
    @Test
    public void mehrtaegigerZeitraumWirdFormatiert() {
        Essensplan essensplan = new Essensplan("2026-11-01", "2026-11-07", 1);
        assertEquals("01.11.2026 – 07.11.2026", EssensplanAdapter.zeitraumFormatieren(essensplan));
    }

    // Ein einzelner Tag wird ohne doppeltes Datum dargestellt
    @Test
    public void einTagesZeitraumWirdFormatiert() {
        Essensplan essensplan = new Essensplan("2026-11-01", "2026-11-01", 1);
        assertEquals("01.11.2026", EssensplanAdapter.zeitraumFormatieren(essensplan));
    }
}
