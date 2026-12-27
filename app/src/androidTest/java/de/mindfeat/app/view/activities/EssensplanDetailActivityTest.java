package de.mindfeat.app.view.activities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Intent;
import android.os.SystemClock;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import de.mindfeat.app.R;
import de.mindfeat.app.model.datengrundlage.TestDatenbank;
import de.mindfeat.app.model.datengrundlage.entitaeten.Essensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.InhaltEssensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.Rezept;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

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
}
