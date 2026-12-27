package de.mindfeat.app.view.activities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import de.mindfeat.app.R;
import de.mindfeat.app.model.datengrundlage.TestDatenbank;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class EssensplanErstellenActivityTest {

    private TestDatenbank testDatenbank;

    @Before
    public void datenbankEinrichten() {
        testDatenbank = new TestDatenbank();
    }

    @After
    public void datenbankSchliessen() {
        if (testDatenbank != null) {
            testDatenbank.schliessen();
        }
    }

    // Die Activity stellt alle benötigten Eingabefelder bereit
    @Test
    public void essensplanErstellenActivityWirdKorrektGestartet() {
        try (ActivityScenario<EssensplanErstellenActivity> scenario = ActivityScenario.launch(EssensplanErstellenActivity.class)) {
            scenario.onActivity(activity -> {
                assertNotNull(activity.findViewById(R.id.tvEssensplanStartDatum));
                assertNotNull(activity.findViewById(R.id.tvEssensplanEndDatum));
                assertNotNull(activity.findViewById(R.id.tvEssensplanDauer));
                assertNotNull(activity.findViewById(R.id.layoutEssensplanTage));
                assertNotNull(activity.findViewById(R.id.btnEssensplanSpeichern));
            });
        }
    }

    // Für jeden Tag des gewählten Zeitraums wird ein Eingabefeld erzeugt
    @Test
    public void zeitraumErzeugtKorrekteAnzahlAnTagesEintraegen() {
        try (ActivityScenario<EssensplanErstellenActivity> scenario = ActivityScenario.launch(EssensplanErstellenActivity.class)) {

            scenario.onActivity(activity -> {
                EditText startDatum = activity.findViewById(R.id.tvEssensplanStartDatum);
                EditText endDatum = activity.findViewById(R.id.tvEssensplanEndDatum);
                startDatum.setText("01112026");
                endDatum.setText("03112026");
                LinearLayout tagesEintraege = activity.findViewById(R.id.layoutEssensplanTage);
                TextView dauer = activity.findViewById(R.id.tvEssensplanDauer);
                assertEquals(3, tagesEintraege.getChildCount());
                assertTrue(dauer.getText().length() > 0);
                assertEquals("01.11.2026", startDatum.getText().toString());
                assertEquals("03.11.2026", endDatum.getText().toString());
            });
        }
    }

    // Ein Enddatum vor dem Startdatum wird abgelehnt
    @Test
    public void enddatumVorStartdatumWirdAbgelehnt() {
        try (ActivityScenario<EssensplanErstellenActivity> scenario = ActivityScenario.launch(EssensplanErstellenActivity.class)) {
            scenario.onActivity(activity -> {
                EditText startDatum = activity.findViewById(R.id.tvEssensplanStartDatum);
                EditText endDatum = activity.findViewById(R.id.tvEssensplanEndDatum);
                startDatum.setText("03112026");
                endDatum.setText("01112026");
                assertNotNull(endDatum.getError());
                TextView dauer = activity.findViewById(R.id.tvEssensplanDauer);
                assertEquals("", dauer.getText().toString());
                LinearLayout tagesEintraege = activity.findViewById(R.id.layoutEssensplanTage);
                assertEquals(0, tagesEintraege.getChildCount());
            });
        }
    }

    // Wird der Starttermin hinter das Enddatum verschoben, werden die bisherigen Tagesfelder entfernt
    @Test
    public void startdatumNachEnddatumSetzenSetztZeitraumZurueck() {
        try (ActivityScenario<EssensplanErstellenActivity> scenario = ActivityScenario.launch(EssensplanErstellenActivity.class)) {
            scenario.onActivity(activity -> {
                EditText startDatum = activity.findViewById(R.id.tvEssensplanStartDatum);
                EditText endDatum = activity.findViewById(R.id.tvEssensplanEndDatum);
                startDatum.setText("01112026");
                endDatum.setText("03112026");
                LinearLayout tagesEintraege = activity.findViewById(R.id.layoutEssensplanTage);
                assertEquals(3, tagesEintraege.getChildCount());
                startDatum.setText("04112026");
                assertEquals("", endDatum.getText().toString());
                assertEquals(0, tagesEintraege.getChildCount());
            });
        }
    }
}
