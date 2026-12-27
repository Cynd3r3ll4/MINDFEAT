package de.mindfeat.app.view.activities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.matcher.RootMatchers.isPlatformPopup;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.CoreMatchers.allOf;
import static org.hamcrest.CoreMatchers.is;

import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.AdapterView;
import android.widget.AutoCompleteTextView;
import android.widget.ImageButton;
import android.widget.LinearLayout;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.card.MaterialCardView;

import de.mindfeat.app.R;
import de.mindfeat.app.model.datengrundlage.TestDatenbank;
import de.mindfeat.app.model.datengrundlage.entitaeten.Essensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.InhaltEssensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.Rezept;
import de.mindfeat.app.model.vermittler.RezeptVermittler;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.Matchers;
import org.hamcrest.TypeSafeMatcher;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class EssensplanErstellenEspressoTest {

    private TestDatenbank testDatenbank;
    private ActivityScenario<EssensplanErstellenActivity> scenario;

    @Before
    public void setUp() {
        testDatenbank = new TestDatenbank();
        scenario = ActivityScenario.launch(EssensplanErstellenActivity.class);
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

    // Legt ein vollständiges Rezept mit mindestens einer Zutat an
    private int rezeptAnlegen(String titel) {
        Rezept rezept = new Rezept(titel, null, 2);
        RezeptVermittler vermittler = new RezeptVermittler(testDatenbank.getDatenbank());
        return vermittler.anlegen(rezept,
                Collections.singletonList(new RezeptVermittler.ZutatAngabe("Zutat " + titel, 1, "Stück")),
                Collections.emptyList(),
                Collections.emptyList());
    }

    // Erzeugt einen Zeitraum über die Datumseingabefelder
    private void zeitraumEinrichten(String start, String ende) {
        onView(withId(R.id.tvEssensplanStartDatum)).perform(replaceText(start));
        onView(withId(R.id.tvEssensplanEndDatum)).perform(replaceText(ende));
    }

    // Matcher für das dynamische Eingabefeld eines bestimmten Tages
    private Matcher<View> tagesEingabefeld(int tagesIndex) {
        return new TypeSafeMatcher<>() {
            @Override
            protected boolean matchesSafely(View view) {
                if (!(view instanceof AutoCompleteTextView)) {
                    return false;
                }
                ViewParent cardParent = view.getParent();
                if (!(cardParent instanceof MaterialCardView)) {
                    return false;
                }
                ViewParent zeilenParent = cardParent.getParent();
                if (!(zeilenParent instanceof LinearLayout)) {
                    return false;
                }
                ViewParent tageParent = zeilenParent.getParent();
                if (!(tageParent instanceof LinearLayout)) {
                    return false;
                }
                LinearLayout tageLayout = (LinearLayout) tageParent;
                return tageLayout.getId() == R.id.layoutEssensplanTage
                        && tageLayout.indexOfChild((View) zeilenParent)
                        == tagesIndex
                        && view.isShown();
            }

            @Override
            public void describeTo(Description description) {
                description.appendText("dynamisches Eingabefeld des Tages " + tagesIndex);
            }
        };
    }

    // Matcher für den Aktionsbutton eines bestimmten Tages
    private Matcher<View> tagesAktionsButton(int tagesIndex) {
        return new TypeSafeMatcher<>() {
            @Override
            protected boolean matchesSafely(View view) {
                if (!(view instanceof ImageButton)) {
                    return false;
                }
                CharSequence beschreibung = view.getContentDescription();
                if (beschreibung == null || !beschreibung.toString().equals(view.getContext().getString(R.string.alternativtext_tagesplan_aktion))) {
                    return false;
                }
                ViewParent zeilenParent = view.getParent();
                if (!(zeilenParent instanceof LinearLayout)) {
                    return false;
                }
                ViewParent tageParent = zeilenParent.getParent();
                if (!(tageParent instanceof LinearLayout)) {
                    return false;
                }
                LinearLayout tageLayout = (LinearLayout) tageParent;
                return tageLayout.getId() == R.id.layoutEssensplanTage
                        && tageLayout.indexOfChild((View) zeilenParent)
                        == tagesIndex
                        && view.isShown();
            }

            @Override
            public void describeTo(Description description) {
                description.appendText(
                        "Aktionsbutton des Tages " + tagesIndex
                );
            }
        };
    }

    // Prüft die Anzahl der dynamisch erzeugten Kinder eines Layouts
    private Matcher<View> mitKinderAnzahl(int anzahl) {
        return new TypeSafeMatcher<>() {
            @Override
            protected boolean matchesSafely(View view) {
                return view instanceof ViewGroup && ((ViewGroup) view).getChildCount() == anzahl;
            }

            @Override
            public void describeTo(Description description) {
                description.appendText("ViewGroup mit " + anzahl + " Kindern");
            }
        };
    }

    // Ruft den Text eines dynamischen Tagesfeldes ab
    private String tagesTextAbrufen(int index) {
        AtomicReference<String> text = new AtomicReference<>("");
        scenario.onActivity(activity -> {
            LinearLayout tageLayout = activity.findViewById(R.id.layoutEssensplanTage);
            LinearLayout zeile = (LinearLayout) tageLayout.getChildAt(index);
            MaterialCardView karte = (MaterialCardView) zeile.getChildAt(1);
            AutoCompleteTextView eingabe = (AutoCompleteTextView) karte.getChildAt(0);
            text.set(eingabe.getText().toString());
        });
        return text.get();
    }

    // Prüft, ob der asynchron geladene Vorschlag im Adapter vorhanden ist
    private boolean adapterEnthaelt(int index, String titel) {
        AtomicBoolean vorhanden = new AtomicBoolean(false);
        scenario.onActivity(activity -> {
            LinearLayout tageLayout = activity.findViewById(R.id.layoutEssensplanTage);
            LinearLayout zeile = (LinearLayout) tageLayout.getChildAt(index);
            MaterialCardView karte = (MaterialCardView) zeile.getChildAt(1);
            AutoCompleteTextView eingabe = (AutoCompleteTextView) karte.getChildAt(0);
            if (eingabe.getAdapter() != null) {
                for (int i = 0; i < eingabe.getAdapter().getCount(); i++) {
                    Object eintrag = eingabe.getAdapter().getItem(i);
                    if (eintrag != null
                            && titel.contentEquals(eintrag.toString())) {
                        vorhanden.set(true);
                        break;
                    }
                }
            }
        });
        return vorhanden.get();
    }

    // Wartet begrenzt auf asynchrone Datenbank- und UI-Aktualisierungen
    private void wartenBis(Bedingung bedingung, String fehlermeldung) {
        long zeitlimit = System.currentTimeMillis() + 7000;
        while (System.currentTimeMillis() < zeitlimit) {
            if (bedingung.istErfuellt()) {
                return;
            }
            SystemClock.sleep(50);
        }
        fail(fehlermeldung);
    }
    private interface Bedingung {
        boolean istErfuellt();
    }

    // Ein ausgewählter Rezeptvorschlag wird in das Tagesfeld übernommen
    @Test
    public void rezeptvorschlagWirdInTagesfeldUebernommen() {
        rezeptAnlegen("Gemüsesuppe");
        zeitraumEinrichten("04012027", "04012027");
        onView(tagesEingabefeld(0)).perform(click(), replaceText("Gem"));
        wartenBis(() -> adapterEnthaelt(0, "Gemüsesuppe"), "Der Rezeptvorschlag wurde nicht geladen.");
        onData(is("Gemüsesuppe")).inRoot(isPlatformPopup()).perform(adapterEintragDirektAuswaehlen());
        assertEquals("Gemüsesuppe, ", tagesTextAbrufen(0));
    }

    // Mehrere Rezeptvorschläge können nacheinander in ein Tagesfeld übernommen werden
    @Test
    public void mehrereRezepteKoennenInEinTagesfeldUebernommenWerden() {
        rezeptAnlegen("Gemüsesuppe");
        rezeptAnlegen("Kartoffelsalat");
        zeitraumEinrichten("04012027", "04012027");
        onView(tagesEingabefeld(0)).perform(click(), replaceText("Gem"));
        wartenBis(() -> adapterEnthaelt(0, "Gemüsesuppe"), "Der erste Rezeptvorschlag wurde nicht geladen.");
        onData(is("Gemüsesuppe")).inRoot(isPlatformPopup()).perform(adapterEintragDirektAuswaehlen());
        assertEquals("Gemüsesuppe, ", tagesTextAbrufen(0));
        onView(tagesEingabefeld(0)).perform(new ViewAction() {
                    @Override
                    public Matcher<View> getConstraints() {
                        return isAssignableFrom(AutoCompleteTextView.class);
                    }
                    @Override
                    public String getDescription() {
                        return "Cursor ans Ende des Eingabefeldes setzen";
                    }
                    @Override
                    public void perform(UiController uiController, View view) {
                        AutoCompleteTextView eingabefeld = (AutoCompleteTextView) view;
                        eingabefeld.requestFocus();
                        eingabefeld.setSelection(eingabefeld.getText().length());
                    }
                });
        onView(tagesEingabefeld(0)).perform(replaceText("Gemüsesuppe, Kart"));
        assertEquals("Gemüsesuppe, Kart", tagesTextAbrufen(0));
    }

    // Zusätzliche Vorschlagsblöcke lassen sich hinzufügen und wieder entfernen
    @Test
    public void vorschlagsbloeckeKoennenHinzugefuegtUndEntferntWerden() {
        zeitraumEinrichten("04012027", "04012027");
        onView(withId(R.id.btnEssensplanAktionen)).perform(click());
        onView(withId(R.id.zeileVorschlagGenerieren)).perform(click());
        onView(withId(R.id.layoutVorschlagsBloecke)).check(matches(mitKinderAnzahl(1)));
        onView(withId(R.id.btnVorschlagsKriteriumHinzufuegen)).perform(click());
        onView(withId(R.id.layoutVorschlagsBloecke)).check(matches(mitKinderAnzahl(2)));
        onView(allOf(withId(R.id.btnVorschlagsKriteriumEntfernen), isDisplayed())).perform(click());
        onView(withId(R.id.layoutVorschlagsBloecke)).check(matches(mitKinderAnzahl(1)));
        onView(withId(R.id.btnAbbrechen)).perform(click());
        onView(withId(R.id.btnEssensplanAktionen)).perform(click());
        onView(withId(R.id.zeileVorschlagGenerieren)).perform(click());
        onView(withId(R.id.layoutVorschlagsBloecke)).check(matches(mitKinderAnzahl(1)));
    }

    // Die Vorschlagsgenerierung über das Tagesmenü betrifft nur den ausgewählten Tag
    @Test
    public void tagesbezogenerVorschlagWirdNurInAusgewaehltenTagUebernommen() {
        rezeptAnlegen("Gemüsesuppe");
        zeitraumEinrichten("04012027", "05012027");
        onView(tagesAktionsButton(0)).perform(click());
        onView(withId(R.id.zeileNeuerVorschlag)).perform(click());
        onView(withId(R.id.layoutVorschlaegeDialog)).check(matches(isDisplayed()));
        onView(withId(R.id.btnErstellen)).perform(click());
        wartenBis(() -> "Gemüsesuppe".equals(tagesTextAbrufen(0)) && tagesTextAbrufen(1).isEmpty(), "Der Vorschlag wurde nicht ausschließlich für den ausgewählten Tag übernommen.");
        assertEquals("Gemüsesuppe", tagesTextAbrufen(0));
        assertEquals("", tagesTextAbrufen(1));
    }

    // Die Vorschlagsgenerierung über das Essensplanmenü betrifft den gesamten Zeitraum
    @Test
    public void vorschlaegeFuerGesamtenZeitraumWerdenUebernommen() {
        rezeptAnlegen("Gemüsesuppe");
        zeitraumEinrichten("04012027", "05012027");
        onView(withId(R.id.btnEssensplanAktionen)).perform(click());
        onView(withId(R.id.zeileVorschlagGenerieren)).perform(click());
        onView(withId(R.id.btnErstellen)).perform(click());
        wartenBis(() -> "Gemüsesuppe".equals(tagesTextAbrufen(0)) && "Gemüsesuppe".equals(tagesTextAbrufen(1)), "Die Vorschläge wurden nicht für alle Tage des Zeitraums übernommen.");
        assertEquals("Gemüsesuppe", tagesTextAbrufen(0));
        assertEquals("Gemüsesuppe", tagesTextAbrufen(1));
    }

    // Ein vollständiger Essensplan mit mehreren Einträgen wird über die Activity gespeichert
    @Test
    public void vollstaendigerEssensplanWirdGespeichert() {
        zeitraumEinrichten("04012027", "05012027");
        onView(tagesEingabefeld(0)).perform(replaceText("Frühstück, Mittagessen"));
        onView(tagesEingabefeld(1)).perform(replaceText("Abendessen"));
        onView(withId(R.id.btnEssensplanSpeichern)).perform(click());
        long zeitlimit = System.currentTimeMillis() + 7000;
        while (System.currentTimeMillis() < zeitlimit && scenario.getState() != Lifecycle.State.DESTROYED) {
            SystemClock.sleep(50);
        }
        assertEquals("Die Activity wurde nach dem Speichern nicht beendet.", Lifecycle.State.DESTROYED, scenario.getState());
        List<Essensplan> essensplaene = testDatenbank.getDatenbank().essensplanDAO().alleAbrufen();
        assertEquals(1, essensplaene.size());
        Essensplan gespeicherterPlan = essensplaene.get(0);
        assertEquals("2027-01-04", gespeicherterPlan.getStartDatum());
        assertEquals("2027-01-05", gespeicherterPlan.getEndDatum());
        List<InhaltEssensplan> inhalte = testDatenbank.getDatenbank().inhaltEssensplanDAO().nachEssensplanIdAbrufen(gespeicherterPlan.getId());
        assertEquals(3, inhalte.size());
        assertEquals("2027-01-04", inhalte.get(0).getDatum());
        assertEquals("2027-01-04", inhalte.get(1).getDatum());
        assertEquals("2027-01-05", inhalte.get(2).getDatum());
        assertEquals("Frühstück", testDatenbank.getDatenbank().rezeptDAO().nachIdAbrufen(inhalte.get(0).getRezeptId()).getTitel());
        assertEquals("Mittagessen", testDatenbank.getDatenbank().rezeptDAO().nachIdAbrufen(inhalte.get(1).getRezeptId()).getTitel());
        assertEquals("Abendessen", testDatenbank.getDatenbank().rezeptDAO().nachIdAbrufen(inhalte.get(2).getRezeptId()).getTitel());
    }

    // Hilfsmethode um den Adaptereintrag direkt auszuwählen
    private ViewAction adapterEintragDirektAuswaehlen() {
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return Matchers.any(View.class);
            }
            @Override
            public String getDescription() {
                return "Adaptereintrag direkt auswählen";
            }
            @Override
            public void perform(androidx.test.espresso.UiController uiController, View view) {
                ViewParent parent = view.getParent();
                while (parent != null && !(parent instanceof AdapterView)) {
                    parent = parent.getParent();
                }
                if (parent == null) {
                    throw new AssertionError("Der Vorschlag befindet sich nicht innerhalb eines AdapterView.");
                }
                AdapterView<?> adapterView = (AdapterView<?>) parent;
                int position = adapterView.getPositionForView(view);
                if (position < 0) {
                    throw new AssertionError("Die Position des ausgewählten Vorschlags konnte nicht ermittelt werden.");
                }
                adapterView.performItemClick(view, position, adapterView.getAdapter().getItemId(position));
            }
        };
    }

    // Ein vorhandener Essensplan kann über die Activity bearbeitet und gespeichert werden
    @Test
    public void vorhandenerEssensplanKannBearbeitetUndGespeichertWerden() {
        int rezeptId = rezeptAnlegen("Gemüsesuppe");
        Essensplan essensplan = new Essensplan("2027-01-04", "2027-01-04", 1);
        int essensplanId = (int) testDatenbank.getDatenbank().essensplanDAO().einfuegen(essensplan);
        testDatenbank.getDatenbank().inhaltEssensplanDAO().einfuegen(new InhaltEssensplan(essensplanId, rezeptId, "2027-01-04", 2, 2));
        scenario.close();
        android.content.Intent intent = new android.content.Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), EssensplanErstellenActivity.class);
        intent.putExtra(EssensplanDetailActivity.EXTRA_ESSENSPLAN_ID, essensplanId);
        scenario = ActivityScenario.launch(intent);
        wartenBis(() -> "Gemüsesuppe".equals(tagesTextAbrufen(0)), "Der vorhandene Essensplaneintrag wurde nicht geladen.");
        onView(tagesEingabefeld(0)).perform(replaceText("Neues Gericht"));
        onView(withId(R.id.btnEssensplanSpeichern)).perform(click());
        long zeitlimit = System.currentTimeMillis() + 7000;
        while (System.currentTimeMillis() < zeitlimit
                && scenario.getState() != Lifecycle.State.DESTROYED) {
            SystemClock.sleep(50);
        }
        assertEquals(Lifecycle.State.DESTROYED, scenario.getState());
        List<InhaltEssensplan> gespeicherteEintraege = testDatenbank.getDatenbank().inhaltEssensplanDAO().nachEssensplanIdAbrufen(essensplanId);
        assertEquals(1, gespeicherteEintraege.size());
        Rezept gespeichertesRezept = testDatenbank.getDatenbank().rezeptDAO().nachIdAbrufen(gespeicherteEintraege.get(0).getRezeptId());
        assertEquals("Neues Gericht", gespeichertesRezept.getTitel());
        assertEquals("2027-01-04", gespeicherteEintraege.get(0).getDatum());
    }
}
