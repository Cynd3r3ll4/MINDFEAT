package de.mindfeat.app.view.activities;

import android.graphics.Rect;
import android.os.Bundle;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import de.mindfeat.app.R;
import de.mindfeat.app.controller.EinkaufslisteController;
import de.mindfeat.app.controller.RezeptController;
import de.mindfeat.app.model.datengrundlage.ZentraleDatenbank;
import de.mindfeat.app.model.vermittler.EinkaufslisteVermittler;
import de.mindfeat.app.model.vermittler.RezeptVermittler;
import de.mindfeat.app.view.adapter.AutocompleteVorschlagAdapter;
import de.mindfeat.app.view.helfer.AutocompleteHelfer;


public class EinkaufslisteActivity extends AppCompatActivity {

    private AutoCompleteTextView etNeuesElement;
    private ViewGroup layoutOffeneElemente;
    private ViewGroup layoutErledigteElemente;
    private EinkaufslisteController einkaufslisteController;
    private ExecutorService datenbankExecutor;
    private boolean ladevorgangAktiv;
    private RezeptController rezeptController;
    private final List<String> vorhandeneEinheiten = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_einkaufsliste);
        ansichtenInitialisieren();
        findViewById(R.id.einkaufsliste).setFocusableInTouchMode(true);
        datenverbindungEinrichten();
        einheitenVorschlaegeLaden();
        navigationEinrichten();
        eingabeEinrichten();
        fenstereinschuebeEinrichten();
        einkaufslisteAbrufen();
    }

    // Verknüpfung der UI-Elemente
    private void ansichtenInitialisieren() {
        etNeuesElement = findViewById(R.id.etEinkaufslisteNeuesElement);
        layoutOffeneElemente = findViewById(R.id.layoutEinkaufslisteOffen);
        layoutErledigteElemente = findViewById(R.id.layoutEinkaufslisteErledigt);
    }

    // Verbindung zwischen Activity, Controller und Datenbank herstellen
    private void datenverbindungEinrichten() {
        datenbankExecutor = Executors.newSingleThreadExecutor();
        ZentraleDatenbank datenbank = ZentraleDatenbank.getInstance(getApplicationContext());
        EinkaufslisteVermittler einkaufslisteVermittler = new EinkaufslisteVermittler(datenbank);
        einkaufslisteController = new EinkaufslisteController(einkaufslisteVermittler, datenbankExecutor, this::runOnUiThread, getSharedPreferences("einkaufsliste_einstellungen", MODE_PRIVATE));
        RezeptVermittler rezeptVermittler = new RezeptVermittler(datenbank);
        rezeptController = new RezeptController(rezeptVermittler, datenbankExecutor, this::runOnUiThread);
    }

    // Navigation über die Kopfzeile
    private void navigationEinrichten() {
        findViewById(R.id.btnEinkaufslisteStartseite).setOnClickListener(v -> finish());
        findViewById(R.id.btnEinkaufslisteZurueck).setOnClickListener(v -> finish());
    }

    // Manuelle Eingabe eines neuen Einkaufslistenelements
    private void eingabeEinrichten() {
        findViewById(R.id.btnEinkaufslisteHinzufuegen).setOnClickListener(v -> elementHinzufuegen());
        etNeuesElement.setSingleLine(true);
        etNeuesElement.setImeOptions(EditorInfo.IME_ACTION_DONE);
        etNeuesElement.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                elementHinzufuegen();
                return true;
            }
            return false;
        });
    }

    // Ein neues Element ohne vorgegebene Menge und Einheit hinzufügen
    private void elementHinzufuegen() {
        String name = etNeuesElement.getText().toString().trim();
        if (name.isEmpty()) {
            etNeuesElement.setError(getString(R.string.einkaufsliste_fehler_name));
            return;
        }
        einkaufslisteController.manuellHinzufuegen(name, null, null, new EinkaufslisteController.Callback<>() {
                    @Override
                    public void beiErfolg(Integer elementId) {
                        if (!activityIstAktiv()) {
                            return;
                        }
                        etNeuesElement.setText("");
                        einkaufslisteAbrufen();
                    }

            @Override
                    public void beiFehler(Exception exception) {
                        if (!activityIstAktiv()) {
                            return;
                        }
                        Toast.makeText(EinkaufslisteActivity.this, R.string.einkaufsliste_fehler_hinzufuegen, Toast.LENGTH_LONG).show();
                    }
                }
        );
    }

    // Einkaufsliste über den Controller laden
    private void einkaufslisteAbrufen() {
        if (ladevorgangAktiv || einkaufslisteController == null) {
            return;
        }
        ladevorgangAktiv = true;
        einkaufslisteController.alleAbrufen(new EinkaufslisteController.Callback<>() {
                                                @Override
                                                public void beiErfolg(List<EinkaufslisteVermittler.EinkaufslistenDetails> eintraege) {
                                                    ladevorgangAktiv = false;
                                                    if (!activityIstAktiv()) {
                                                        return;
                                                    }
                                                    listeAnzeigen(eintraege);
                                                }

                                                @Override
                                                public void beiFehler(Exception exception) {
                                                    ladevorgangAktiv = false;
                                                    if (!activityIstAktiv()) {
                                                        return;
                                                    }
                                                    Toast.makeText(EinkaufslisteActivity.this, R.string.einkaufsliste_fehler_laden, Toast.LENGTH_LONG).show();
                                                }
                                            }
        );
    }

    // Einträge auf offene und erledigte Elemente verteilen
    private void listeAnzeigen(List<EinkaufslisteVermittler.EinkaufslistenDetails> eintraege) {
        layoutOffeneElemente.removeAllViews();
        layoutErledigteElemente.removeAllViews();
        for (EinkaufslisteVermittler.EinkaufslistenDetails details : eintraege) {
            if (details.getElement().isErledigt()) {
                eintragAnzeigen(details, layoutErledigteElemente);
            } else {
                eintragAnzeigen(details, layoutOffeneElemente);
            }
        }
    }

    // Einzelnen Einkaufslisteneintrag dynamisch erzeugen
    private void eintragAnzeigen(EinkaufslisteVermittler.EinkaufslistenDetails details, ViewGroup zielLayout) {
        View eintrag = LayoutInflater.from(this).inflate(R.layout.einkaufslisteneintrag, zielLayout, false);
        int elementId = details.getElement().getId();
        ImageButton btnErledigt = eintrag.findViewById(R.id.btnEinkaufslistenelementErledigt);
        TextView tvName = eintrag.findViewById(R.id.tvEinkaufslistenelementName);
        EditText etMenge = eintrag.findViewById(R.id.etEinkaufslistenelementMenge);
        AutoCompleteTextView etEinheit = eintrag.findViewById(R.id.etEinkaufslistenelementEinheit);
        tvName.setText(details.getZutat().getName());
        einheitenAdapterSetzen(etEinheit);
        Double menge = details.getElement().getMenge();
        etMenge.setText(menge == null ? "" : mengeFormatieren(menge));
        etEinheit.setText(details.getElement().getEinheit() == null ? "" : details.getElement().getEinheit());
        etMenge.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        etEinheit.setInputType(InputType.TYPE_CLASS_TEXT);
        etMenge.setSingleLine(true);
        etEinheit.setSingleLine(true);
        etMenge.setImeOptions(EditorInfo.IME_ACTION_DONE);
        etEinheit.setImeOptions(EditorInfo.IME_ACTION_DONE);
        erledigtSymbolSetzen(btnErledigt, details.getElement().isErledigt());
        btnErledigt.setOnClickListener(v -> {
            btnErledigt.setEnabled(false);
            einkaufslisteController.erledigtSetzen(elementId, !details.getElement().isErledigt(), new EinkaufslisteController.Callback<>() {
                        @Override
                        public void beiErfolg(Void ergebnis) {
                            if (!activityIstAktiv()) {
                                return;
                            }
                            einkaufslisteAbrufen();
                        }
                @Override
                        public void beiFehler(Exception exception) {
                            if (!activityIstAktiv()) {
                                return;
                            }
                            btnErledigt.setEnabled(true);
                            Toast.makeText(EinkaufslisteActivity.this, R.string.einkaufsliste_fehler_status, Toast.LENGTH_LONG).show();
                        }
                    }
            );
        });
        View.OnFocusChangeListener aenderungSpeichern = (view, hatFokus) -> {
            if (!hatFokus) {
                elementAnpassen(elementId, etMenge, etEinheit);
            }
        };
        etMenge.setOnFocusChangeListener(aenderungSpeichern);
        etEinheit.setOnFocusChangeListener(aenderungSpeichern);
        etMenge.setImeOptions(EditorInfo.IME_ACTION_DONE);
        // Enter im Mengenfeld abfangen
        etMenge.setOnEditorActionListener((v, actionId, event) -> {
            boolean bestaetigt = actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null
                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_UP);

            if (bestaetigt) {
                eingabeBeenden(etMenge);
                return true;
            }

            return false;
        });
        etEinheit.setOnEditorActionListener((v, actionId, event) -> {
            Toast.makeText(this, "Enter erkannt: actionId=" + actionId, Toast.LENGTH_LONG).show();
            etEinheit.dismissDropDown();
            eingabeBeenden(etEinheit);
            return true;
        });
        etEinheit.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN) {
                if (etEinheit.isPopupShowing()) {
                    return false;
                }
                eingabeBeenden(etEinheit);
                return true;
            }
            return false;
        });
        zielLayout.addView(eintrag);
    }

    // Geänderte Menge und Einheit über den Controller speichern
    private void elementAnpassen(int elementId, EditText etMenge, EditText etEinheit) {
        String mengenText = etMenge.getText().toString().trim();
        String einheit = etEinheit.getText().toString().trim();
        Double menge = null;
        if (!mengenText.isEmpty()) {
            try {
                menge = Double.parseDouble(mengenText.replace(',', '.'));

                if (!Double.isFinite(menge) || menge <= 0) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException exception) {
                etMenge.setError(getString(R.string.einkaufsliste_fehler_menge));
                return;
            }
        }
        einkaufslisteController.elementAnpassen(elementId, menge, einheit.isEmpty() ? null : einheit, new EinkaufslisteController.Callback<>() {
                    @Override
                    public void beiErfolg(Void ergebnis) {
                        if (!activityIstAktiv()) {
                            return;
                        }
                    }

            @Override
                    public void beiFehler(Exception exception) {
                        if (!activityIstAktiv()) {
                            return;
                        }
                        Toast.makeText(EinkaufslisteActivity.this, R.string.einkaufsliste_fehler_anpassen, Toast.LENGTH_LONG).show();
                        einkaufslisteAbrufen();
                    }
                }
        );
    }

    // Eingabe bestätigen, Tastatur schließen und Fokus entfernen
    private void eingabeBeenden(EditText feld) {
        feld.clearFocus();
        InputMethodManager tastatur = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (tastatur != null) {
            tastatur.hideSoftInputFromWindow(feld.getWindowToken(), 0);
        }
        findViewById(R.id.einkaufsliste).requestFocus();
    }

    // Passendes Symbol für den Erledigt-Status anzeigen
    private void erledigtSymbolSetzen(ImageButton button, boolean erledigt) {
        button.setImageResource(erledigt ? R.drawable.ic_checkbox_checked : R.drawable.ic_checkbox_unchecked);
        button.setContentDescription(getString(R.string.einkaufsliste_status_aendern));
    }

    // Dezimalzahl ohne unnötige Nachkommastellen darstellen
    private String mengeFormatieren(double menge) {
        return BigDecimal.valueOf(menge).stripTrailingZeros().toPlainString().replace('.', ',');
    }

    // Berücksichtigung der Systemleisten bei Edge-to-Edge
    private void fenstereinschuebeEinrichten() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.einkaufsliste), (v, insets) -> {
                    Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                    return insets;
                }
        );
    }

    // Bereits verwendete Einheiten aus der Datenbank laden
    private void einheitenVorschlaegeLaden() {
        rezeptController.alleEinheitenAbrufen(
                new RezeptController.Callback<>() {
                    @Override
                    public void beiErfolg(List<String> einheiten) {
                        if (!activityIstAktiv()) {
                            return;
                        }
                        vorhandeneEinheiten.clear();
                        if (einheiten != null) {
                            vorhandeneEinheiten.addAll(einheiten);
                        }
                        vorhandeneFelderAktualisieren(layoutOffeneElemente);
                        vorhandeneFelderAktualisieren(layoutErledigteElemente);
                    }

                    @Override
                    public void beiFehler(Exception exception) {
                        // Freie Eingabe bleibt weiterhin möglich.
                    }
                }
        );
    }

    // Vorschlagsadapter für ein Einheitenfeld setzen
    private void einheitenAdapterSetzen(AutoCompleteTextView feld) {
        AutocompleteVorschlagAdapter adapter = new AutocompleteVorschlagAdapter(EinkaufslisteActivity.this, new ArrayList<>(vorhandeneEinheiten));
        feld.setAdapter(adapter);
        feld.setThreshold(1);
        AutocompleteHelfer.dropdownEinrichten(feld);
    }

    // Bereits vorhandene dynamische Einträge aktualisieren
    private void vorhandeneFelderAktualisieren(ViewGroup layout) {
        for (int i = 0; i < layout.getChildCount(); i++) {
            View eintrag = layout.getChildAt(i);
            AutoCompleteTextView feld = eintrag.findViewById(R.id.etEinkaufslistenelementEinheit);
            if (feld != null) {
                einheitenAdapterSetzen(feld);
            }
        }
    }

    // Eingabe speichern, wenn außerhalb des aktiven Feldes getippt wird
    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            View fokussiertesFeld = getCurrentFocus();
            if (fokussiertesFeld instanceof EditText) {
                if (fokussiertesFeld instanceof AutoCompleteTextView && ((AutoCompleteTextView) fokussiertesFeld).isPopupShowing()) {
                    return super.dispatchTouchEvent(event);
                }
                Rect feldGrenzen = new Rect();
                fokussiertesFeld.getGlobalVisibleRect(feldGrenzen);
                boolean klickImFeld = feldGrenzen.contains((int) event.getRawX(), (int) event.getRawY());
                if (!klickImFeld) {
                    eingabeBeenden((EditText) fokussiertesFeld);
                }
            }
        }
        return super.dispatchTouchEvent(event);
    }

    private boolean activityIstAktiv() {
        return !isFinishing() && !isDestroyed();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (einkaufslisteController != null) {
            einkaufslisteAbrufen();
        }
    }

    @Override
    protected void onDestroy() {
        if (datenbankExecutor != null) {
            datenbankExecutor.shutdown();
        }
        super.onDestroy();
    }
}
