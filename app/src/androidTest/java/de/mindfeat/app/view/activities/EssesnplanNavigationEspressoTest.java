package de.mindfeat.app.view.activities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.SystemClock;
import android.widget.EditText;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import de.mindfeat.app.R;
import de.mindfeat.app.model.datengrundlage.TestDatenbank;
import de.mindfeat.app.model.datengrundlage.entitaeten.Essensplan;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)

public class EssesnplanNavigationEspressoTest {

    private TestDatenbank testDatenbank;
    private int essensplanId;

    @Before
    public void setUp() {
        testDatenbank = new TestDatenbank();
        Essensplan essensplan = new Essensplan("2027-01-04", "2027-01-05", 1);
        essensplanId = (int) testDatenbank.getDatenbank().essensplanDAO().einfuegen(essensplan);
    }

    @After
    public void tearDown() {
        if (testDatenbank != null) {
            testDatenbank.schliessen();
        }
    }

    // Wartet, bis die Essensplanübersicht ihren Eintrag geladen hat
    private void wartenAufEssensplan(ActivityScenario<EssensplanUebersichtActivity> scenario) {
        long zeitlimit = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < zeitlimit) {
            final boolean[] vorhanden = {false};
            scenario.onActivity(activity -> {
                RecyclerView liste = activity.findViewById(R.id.rvEssensplaene);
                vorhanden[0] = liste.getAdapter() != null && liste.getAdapter().getItemCount() == 1 && liste.getChildCount() > 0;});
            if (vorhanden[0]) {
                return;
            }
            SystemClock.sleep(50);
        }
        throw new AssertionError("Der Essensplan wurde nicht in der Übersicht angezeigt.");
    }

    // Ein Essensplan lässt sich aus der Übersicht öffnen
    @Test
    public void essensplanKannAusUebersichtGeoeffnetWerden() {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Instrumentation.ActivityMonitor monitor = instrumentation.addMonitor(EssensplanDetailActivity.class.getName(), null, false);
        try (ActivityScenario<EssensplanUebersichtActivity> scenario = ActivityScenario.launch(EssensplanUebersichtActivity.class)) {
            wartenAufEssensplan(scenario);
            scenario.onActivity(activity -> {
                RecyclerView liste = activity.findViewById(R.id.rvEssensplaene);
                assertNotNull(liste.getChildAt(0));
                liste.getChildAt(0).performClick();
            });
            Activity gestarteteActivity = instrumentation.waitForMonitorWithTimeout(monitor, 5000);
            assertNotNull("Die Detailansicht wurde nicht geöffnet.", gestarteteActivity);
            assertEquals(essensplanId, gestarteteActivity.getIntent().getIntExtra(EssensplanDetailActivity.EXTRA_ESSENSPLAN_ID, -1));
            gestarteteActivity.finish();
        } finally {
            instrumentation.removeMonitor(monitor);
        }
    }

    // Die Zurück-Schaltfläche beendet die Detailansicht
    @Test
    public void zurueckSchaltflaecheFuehrtZurUebersicht() {
        android.content.Intent intent = new android.content.Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), EssensplanDetailActivity.class);
        intent.putExtra(EssensplanDetailActivity.EXTRA_ESSENSPLAN_ID, essensplanId);
        try (ActivityScenario<EssensplanDetailActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                activity.findViewById(R.id.btnEssensplanDetailZurueck).performClick();
                assertTrue(activity.isFinishing());
            });
        }
    }

    // Die Suche filtert Essenspläne nach ihrem Zeitraum
    @Test
    public void essensplaeneKoennenNachZeitraumGefiltertWerden() {
        Essensplan weitererPlan = new Essensplan("2027-02-01", "2027-02-03", 1);
        testDatenbank.getDatenbank().essensplanDAO().einfuegen(weitererPlan);
        try (ActivityScenario<EssensplanUebersichtActivity> scenario = ActivityScenario.launch(EssensplanUebersichtActivity.class)) {
            long zeitlimit = System.currentTimeMillis() + 5000;
            while (System.currentTimeMillis() < zeitlimit) {
                final int[] anzahl = {0};
                scenario.onActivity(activity -> {
                    RecyclerView liste = activity.findViewById(R.id.rvEssensplaene);
                    if (liste.getAdapter() != null) {
                        anzahl[0] = liste.getAdapter().getItemCount();
                    }
                });
                if (anzahl[0] == 2) {
                    break;
                }
                SystemClock.sleep(50);
            }
            scenario.onActivity(activity -> {
                EditText suche = activity.findViewById(R.id.etEssensplanSuche);
                RecyclerView liste = activity.findViewById(R.id.rvEssensplaene);
                suche.setText("2027-02");
                assertEquals(1, liste.getAdapter().getItemCount());
                suche.setText("");
                assertEquals(2, liste.getAdapter().getItemCount());
            });
        }
    }
}
