package de.mindfeat.app.view.activities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import de.mindfeat.app.R;
import de.mindfeat.app.model.datengrundlage.TestDatenbank;
import de.mindfeat.app.model.datengrundlage.entitaeten.Essensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.InhaltEssensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.Rezept;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class EssensplanDetailActivityTest {

    private TestDatenbank testDatenbank;
    private ActivityScenario<EssensplanDetailActivity> scenario;
    private int essensplanId;

    @Before
    public void setUp() {
        testDatenbank = new TestDatenbank();
    }

    @After
    public void tearDown() {
        if (scenario != null) {
            scenario.close();
        }
        if (testDatenbank != null) {
            testDatenbank.schliessen();
        }
    }

    // Legt einen Essensplan mit zwei Tagen und zwei Rezepten an
    private void essensplanAnlegen() {
        int rezeptId1 = (int) testDatenbank.getDatenbank().rezeptDAO().einfuegen(new Rezept("Gemüsesuppe", null, 2));
        int rezeptId2 = (int) testDatenbank.getDatenbank().rezeptDAO().einfuegen(new Rezept("Kartoffelsalat", null, 2));
        Essensplan essensplan = new Essensplan("2027-01-04", "2027-01-05", 1);
        essensplanId = (int) testDatenbank.getDatenbank().essensplanDAO().einfuegen(essensplan);
        testDatenbank.getDatenbank().inhaltEssensplanDAO().einfuegen(new InhaltEssensplan(essensplanId, rezeptId1, "2027-01-04", 2, 2));
        testDatenbank.getDatenbank().inhaltEssensplanDAO().einfuegen(new InhaltEssensplan(essensplanId, rezeptId2, "2027-01-05", 2, 2));
    }

    // Öffnet die Detailansicht mit der übergebenen Essensplan-ID
    private void detailansichtStarten(int id) {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), EssensplanDetailActivity.class);
        intent.putExtra(EssensplanDetailActivity.EXTRA_ESSENSPLAN_ID, id);
        scenario = ActivityScenario.launch(intent);
    }

    // Wartet auf das asynchrone Laden der Essensplandaten
    private void wartenBisGeladen() {
        long zeitlimit = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < zeitlimit) {
            final boolean[] geladen = {false};
            scenario.onActivity(activity -> {
                TextView zeitraum = activity.findViewById(R.id.tvEssensplanDetailZeitraum);
                geladen[0] = zeitraum.getText().toString().equals("04.01.2027\n– 05.01.2027");
            });
            if (geladen[0]) {
                return;
            }
            SystemClock.sleep(50);
        }
        throw new AssertionError("Die Essensplandaten wurden nicht rechtzeitig geladen.");
    }

    // Die Detailansicht stellt alle benötigten Ansichten bereit
    @Test
    public void essensplanDetailansichtWirdKorrektGestartet() {
        essensplanAnlegen();
        detailansichtStarten(essensplanId);
        scenario.onActivity(activity -> {
            assertNotNull(activity.findViewById(R.id.tvEssensplanDetailZeitraum));
            assertNotNull(activity.findViewById(R.id.tvEssensplanDetailDauer));
            assertNotNull(activity.findViewById(R.id.layoutEssensplanDetailTage));
            assertNotNull(activity.findViewById(R.id.btnEssensplanDetailAktionen));
        });
    }

    // Zeitraum und gespeicherte Rezepte werden korrekt angezeigt
    @Test
    public void essensplanDetailsWerdenVollstaendigAngezeigt() {
        essensplanAnlegen();
        detailansichtStarten(essensplanId);
        wartenBisGeladen();
        scenario.onActivity(activity -> {
            TextView zeitraum = activity.findViewById(R.id.tvEssensplanDetailZeitraum);
            assertEquals("04.01.2027\n– 05.01.2027", zeitraum.getText().toString());
            LinearLayout tage = activity.findViewById(R.id.layoutEssensplanDetailTage);
            assertEquals(2, tage.getChildCount());
            LinearLayout ersterTag = (LinearLayout) tage.getChildAt(0);
            LinearLayout zweiterTag = (LinearLayout) tage.getChildAt(1);
            assertEquals("Mo", ((TextView) ((android.widget.FrameLayout) ersterTag.getChildAt(0)).findViewById(R.id.tvSchrittNummer)).getText().toString());
            assertEquals("Gemüsesuppe", ((TextView) ersterTag.getChildAt(1)).getText().toString());
            assertEquals("Kartoffelsalat", ((TextView) zweiterTag.getChildAt(1)).getText().toString());
        });
    }

    // Wartet, bis die Detailansicht beendet wurde
    private void wartenBisActivityBeendet() {
        long zeitlimit = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < zeitlimit) {
            if (scenario.getState() == Lifecycle.State.DESTROYED) {
                return;
            }
            SystemClock.sleep(50);
        }
        throw new AssertionError("Die Detailansicht wurde nicht beendet.");
    }

    // Öffnet das Aktionsmenü und liefert das Popup zurück
    private PopupWindow aktionsmenueOeffnen() {
        AtomicReference<PopupWindow> popupReferenz = new AtomicReference<>();
        scenario.onActivity(activity -> {
            activity.findViewById(R.id.btnEssensplanDetailAktionen).performClick();
            try {
                Field feld = EssensplanDetailActivity.class.getDeclaredField("essensplanAktionsPopup");
                feld.setAccessible(true);
                PopupWindow popup = (PopupWindow) feld.get(activity);
                assertNotNull(popup);
                assertTrue(popup.isShowing());
                popupReferenz.set(popup);
            } catch (ReflectiveOperationException exception) {
                throw new AssertionError(exception);
            }
        });
        return popupReferenz.get();
    }

    // Die Menüaktion Bearbeiten öffnet das Formular mit der richtigen Essensplan-ID
    @Test
    public void menueaktionBearbeitenOeffnetBearbeitungsformular() {
        essensplanAnlegen();
        detailansichtStarten(essensplanId);
        wartenBisGeladen();
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Instrumentation.ActivityMonitor monitor = instrumentation.addMonitor(EssensplanErstellenActivity.class.getName(), null, false);

        try {
            PopupWindow popup = aktionsmenueOeffnen();
            scenario.onActivity(activity ->
                    popup.getContentView().findViewById(R.id.zeileBearbeiten).performClick());
            Activity gestarteteActivity = instrumentation.waitForMonitorWithTimeout(monitor, 5000);
            assertNotNull("Das Bearbeitungsformular wurde nicht geöffnet.", gestarteteActivity);
            assertEquals(essensplanId, gestarteteActivity.getIntent().getIntExtra(EssensplanDetailActivity.EXTRA_ESSENSPLAN_ID, -1));
            gestarteteActivity.finish();
        } finally {
            instrumentation.removeMonitor(monitor);
        }
    }

    // Die Menüaktion Löschen blendet den eigenen Löschdialog ein
    @Test
    public void menueaktionLoeschenZeigtEigenenLoeschdialog() {
        essensplanAnlegen();
        detailansichtStarten(essensplanId);
        wartenBisGeladen();
        PopupWindow popup = aktionsmenueOeffnen();
        scenario.onActivity(activity ->
                popup.getContentView().findViewById(R.id.zeileLoeschen).performClick());
        long zeitlimit = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < zeitlimit) {
            final boolean[] sichtbar = {false};
            scenario.onActivity(activity ->
                    sichtbar[0] = activity.findViewById(R.id.layoutEssensplanLoeschDialog).getVisibility() == View.VISIBLE);
            if (sichtbar[0]) {
                break;
            }
            SystemClock.sleep(50);
        }
        scenario.onActivity(activity -> {
            assertEquals(View.VISIBLE, activity.findViewById(R.id.layoutEssensplanLoeschDialog).getVisibility());
            assertNotNull(activity.findViewById(R.id.btnAbbrechen));
            assertNotNull(activity.findViewById(R.id.btnLoeschen));
        });
    }

    // Abbrechen schließt den Löschdialog, ohne den Essensplan zu löschen
    @Test
    public void loeschdialogKannAbgebrochenWerden() {
        essensplanAnlegen();
        detailansichtStarten(essensplanId);
        wartenBisGeladen();
        PopupWindow popup = aktionsmenueOeffnen();
        scenario.onActivity(activity -> popup.getContentView().findViewById(R.id.zeileLoeschen).performClick());
        scenario.onActivity(activity -> activity.findViewById(R.id.btnAbbrechen).performClick());
        scenario.onActivity(activity -> assertEquals(View.GONE, activity.findViewById(R.id.layoutEssensplanLoeschDialog).getVisibility()));
        assertNotNull(testDatenbank.getDatenbank().essensplanDAO().nachIdAbrufen(essensplanId));
    }

    // Die Bestätigung löscht den Essensplan und beendet die Detailansicht
    @Test
    public void loeschdialogBestaetigungLoeschtEssensplan() {
        essensplanAnlegen();
        detailansichtStarten(essensplanId);
        wartenBisGeladen();
        PopupWindow popup = aktionsmenueOeffnen();
        scenario.onActivity(activity -> popup.getContentView().findViewById(R.id.zeileLoeschen).performClick());
        scenario.onActivity(activity -> activity.findViewById(R.id.btnLoeschen).performClick());
        wartenBisActivityBeendet();
        assertNull(testDatenbank.getDatenbank().essensplanDAO().nachIdAbrufen(essensplanId));
    }
}
