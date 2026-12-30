package de.mindfeat.app.view.activities;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.View;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListPopupWindow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import de.mindfeat.app.MainActivity;
import de.mindfeat.app.R;
import de.mindfeat.app.controller.RezeptController;
import de.mindfeat.app.model.datengrundlage.ZentraleDatenbank;
import de.mindfeat.app.model.datengrundlage.entitaeten.Kategorie;
import de.mindfeat.app.model.datengrundlage.entitaeten.Rezept;
import de.mindfeat.app.model.datengrundlage.entitaeten.RezeptZutat;
import de.mindfeat.app.model.datengrundlage.entitaeten.Zubereitungsschritt;
import de.mindfeat.app.model.datengrundlage.entitaeten.Zutat;
import de.mindfeat.app.model.vermittler.RezeptVermittler;
import de.mindfeat.app.view.adapter.AutocompleteVorschlagAdapter;
import de.mindfeat.app.view.helfer.AutocompleteHelfer;
import de.mindfeat.app.view.helfer.BildHelfer;

public class RezeptErstellenActivity extends AppCompatActivity {

    private EditText etTitel;
    private AutoCompleteTextView etKategorien;
    private EditText etPortionen;
    private ImageView ivRezeptBild;
    private MaterialCardView cardRezeptVorschau;
    private ImageButton btnRezeptBildEntfernen;
    private LinearLayout layoutZutaten;
    private LinearLayout layoutArbeitsschritte;
    private Button btnSpeichern;
    private final List<EditText> mengenFelder = new ArrayList<>();
    private final List<EditText> einheitenFelder = new ArrayList<>();
    private final List<EditText> zutatenFelder = new ArrayList<>();
    private final List<EditText> schrittFelder = new ArrayList<>();
    private RezeptController rezeptController;
    private ExecutorService datenbankExecutor;
    private Uri kameraUri;
    private String bildPfad;
    private String urspruenglicherBildPfad;
    private final List<String> neuErstellteBildPfade = new ArrayList<>();
    private boolean speichernErfolgreich = false;
    private ActivityResultLauncher<String> galerieLauncher;
    private ActivityResultLauncher<Uri> kameraLauncher;
    private final List<String> vorhandeneEinheiten = new ArrayList<>();
    private final List<String> vorhandeneZutaten = new ArrayList<>();
    private final ExecutorService bildVorschauExecutor = Executors.newSingleThreadExecutor();
    private TextView tvFormularTitel;
    private int bearbeitungsRezeptId = -1; //-1 bedeutet: neues Rezept anlegen, eine positive ID bedeutet: vorhandenes Rezept bearbeiten
    private final List<String> vorhandeneKategorien = new ArrayList<>();
    private AutocompleteVorschlagAdapter kategorienAdapter;
    private ListPopupWindow kategorienPopup;
    private boolean kategorieWirdUebernommen = false;
    private int kategorienVorschlagStart = 0;
    private int kategorienVorschlagEnde = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_rezept_erstellen);
        ansichtenInitialisieren();
        controllerEinrichten();
        kategorienVorschlaegeLaden();
        einheitenVorschlaegeLaden();
        zutatenVorschlaegeLaden();
        bildLauncherEinrichten();
        eingabefelderEinrichten();
        klickaktionenEinrichten();
        fenstereinschuebeEinrichten();
        bearbeitungsmodusInitialisieren();
    }

    private void ansichtenInitialisieren() {
        etTitel = findViewById(R.id.etRezeptTitel);
        etKategorien = findViewById(R.id.etRezeptKategorien);
        etPortionen = findViewById(R.id.etRezeptPortionen);
        ivRezeptBild = findViewById(R.id.ivRezeptVorschau);
        cardRezeptVorschau = findViewById(R.id.cardRezeptVorschau);
        cardRezeptVorschau.setVisibility(View.GONE);
        btnRezeptBildEntfernen = findViewById(R.id.btnRezeptBildEntfernen);
        btnRezeptBildEntfernen.setVisibility(View.GONE);
        layoutZutaten = findViewById(R.id.layoutZutaten);
        layoutArbeitsschritte = findViewById(R.id.layoutArbeitsschritte);
        layoutZutaten.setClipChildren(false);
        layoutZutaten.setClipToPadding(false);
        layoutArbeitsschritte.setClipChildren(false);
        layoutArbeitsschritte.setClipToPadding(false);
        tvFormularTitel = findViewById(R.id.tvRezeptFormularTitel);
        btnSpeichern = findViewById(R.id.btnRezeptSpeichern);
    }

    private void controllerEinrichten() {
        datenbankExecutor = Executors.newSingleThreadExecutor();
        ZentraleDatenbank datenbank = ZentraleDatenbank.getInstance(getApplicationContext());
        RezeptVermittler vermittler = new RezeptVermittler(datenbank);
        rezeptController = new RezeptController(vermittler, datenbankExecutor, this::runOnUiThread);
    }

    // Bereits gespeicherte Kategorien aus Room laden
    private void kategorienVorschlaegeLaden() {
        rezeptController.alleKategorienAbrufen(new RezeptController.Callback<>() {
            @Override
            public void beiErfolg(List<Kategorie> kategorien) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                vorhandeneKategorien.clear();
                if (kategorien != null) {
                    for (Kategorie kategorie : kategorien) {
                        if (kategorie != null && kategorie.getName() != null && !kategorie.getName().trim().isEmpty()) {
                            vorhandeneKategorien.add(kategorie.getName());
                        }
                    }
                }
                kategorienAdapterEinrichten();
            }
            @Override
            public void beiFehler(Exception exception) {
            }
        });
    }
    private void kategorienAdapterEinrichten() {
        kategorienAdapter = new AutocompleteVorschlagAdapter(RezeptErstellenActivity.this, new ArrayList<>());
        kategorienPopup = new ListPopupWindow(this);
        kategorienPopup.setAnchorView(etKategorien);
        kategorienPopup.setAdapter(kategorienAdapter);
        kategorienPopup.setModal(false);
        kategorienPopup.setHeight(ListPopupWindow.WRAP_CONTENT);
        AutocompleteHelfer.dropdownEinrichten(etKategorien);
        kategorienPopup.setBackgroundDrawable(ContextCompat.getDrawable(this, R.drawable.bg_autocomplete_vorschlag));
        kategorienPopup.setOnItemClickListener((parent, view, position, id) -> {
            String ausgewaehlteKategorie = kategorienAdapter.getItem(position);
            if (ausgewaehlteKategorie != null) {
                kategorieUebernehmen(ausgewaehlteKategorie);
            }
        });
        etKategorien.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!kategorieWirdUebernommen) {
                    kategorienVorschlaegeAktualisieren();
                }
            }
            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    // Prüft, ob ein vorhandenes Rezept bearbeitet werden soll, ohne gültige Rezept-ID bleibt die Activity im Erstellungsmodus
    private void bearbeitungsmodusInitialisieren() {
        bearbeitungsRezeptId = getIntent().getIntExtra(RezeptDetailActivity.EXTRA_REZEPT_ID, -1);
        if (bearbeitungsRezeptId > 0) {
            tvFormularTitel.setText(R.string.rezept_bearbeiten);
            rezeptBearbeitungsdatenLaden();
        } else {
            tvFormularTitel.setText(R.string.rezept_erstellen);
        }
    }

    // Lädt ein vorhandenes Rezept einschließlich Zutaten, Kategorien und Zubereitungsschritten über den Controller
    private void rezeptBearbeitungsdatenLaden() {
        rezeptController.nachIdMitDetailsAbrufen(bearbeitungsRezeptId, new RezeptController.Callback<>() {
                    @Override
                    public void beiErfolg(RezeptVermittler.RezeptDetails details) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (details == null || details.getRezept() == null) {
                            Toast.makeText(RezeptErstellenActivity.this, R.string.rezept_fehler_nicht_gefunden, Toast.LENGTH_LONG).show();
                            finish();
                            return;
                        }
                        formularMitRezeptdatenFuellen(details);
                    }
                    @Override
                    public void beiFehler(Exception exception) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(RezeptErstellenActivity.this, R.string.rezept_fehler_laden, Toast.LENGTH_LONG).show();
                        finish();
                    }
                }
        );
    }

    // Überträgt die geladenen Rezeptdaten in die vorhandenen Formularfelder.
    private void formularMitRezeptdatenFuellen(RezeptVermittler.RezeptDetails details) {
        Rezept rezept = details.getRezept();
        etTitel.setText(rezept.getTitel());
        etPortionen.setText(String.valueOf(rezept.getPortionen()));
        StringBuilder kategorienText = new StringBuilder();
        for (Kategorie kategorie : details.getKategorien()) {
            if (kategorienText.length() > 0) {
                kategorienText.append(", ");
            }
            kategorienText.append(kategorie.getName());
        }
        etKategorien.setText(kategorienText.toString());
        bildPfad = rezept.getBildPfad();
        urspruenglicherBildPfad = bildPfad; // Ursprüngliches Bild merken, damit es erst nach erfolgreichem Speichern gelöscht werden kann
        if (bildPfad != null && !bildPfad.trim().isEmpty()) {
            rezeptBildVorschauLaden(bildPfad);
        }
        layoutZutaten.removeAllViews();
        mengenFelder.clear();
        einheitenFelder.clear();
        zutatenFelder.clear();
        layoutArbeitsschritte.removeAllViews();
        schrittFelder.clear();
        Map<Integer, Zutat> zutatenNachId = new HashMap<>();
        for (Zutat zutat : details.getZutaten()) {
            zutatenNachId.put(zutat.getId(), zutat);
        }
        DecimalFormat format = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.GERMANY));
        for (RezeptZutat rezeptZutat : details.getRezeptZutaten()) {
            Zutat zutat = zutatenNachId.get(rezeptZutat.getZutatId());
            if (zutat == null) {
                continue;
            }
            zutatHinzufuegen();
            int index = mengenFelder.size() - 1;
            mengenFelder.get(index).setText(format.format(rezeptZutat.getMenge()));
            einheitenFelder.get(index).setText(rezeptZutat.getEinheit());
            zutatenFelder.get(index).setText(zutat.getName());
        }
        if (mengenFelder.isEmpty()) {
            zutatHinzufuegen();
        }
        for (Zubereitungsschritt schritt : details.getZubereitungsschritte()) {
            schrittHinzufuegen();
            int index = schrittFelder.size() - 1;
            schrittFelder.get(index).setText(schritt.getBeschreibung());
        }
        if (schrittFelder.isEmpty()) {
            schrittHinzufuegen();
        }
    }

    // Lädt das bereits gespeicherte Rezeptbild asynchron in die Vorschau.
    private void rezeptBildVorschauLaden(String pfad) {
        cardRezeptVorschau.setVisibility(View.VISIBLE);
        btnRezeptBildEntfernen.setVisibility(View.VISIBLE);
        ivRezeptBild.setImageResource(android.R.drawable.ic_menu_gallery);
        bildVorschauExecutor.execute(() -> {
            int zielBreite = getResources().getDisplayMetrics().widthPixels;
            int zielHoehe = (int) (180 * getResources().getDisplayMetrics().density);
            Bitmap bitmap = BildHelfer.skaliertLaden(pfad, zielBreite, zielHoehe);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (bitmap != null && pfad.equals(bildPfad)) {
                    ivRezeptBild.setImageBitmap(bitmap);
                }
            });
        });
    }

    // Entfernt das aktuell ausgewählte Rezeptbild aus dem Formular.
    private void rezeptBildEntfernen() {
        bildPfad = null;
        ivRezeptBild.setImageDrawable(null);
        cardRezeptVorschau.setVisibility(View.GONE);
        btnRezeptBildEntfernen.setVisibility(View.GONE);
    }

    // Ermittelt den Kategorie-Abschnitt, in dem sich der Cursor befindet
    private int[] kategorienTokenBereichErmitteln(String text, int cursorPosition) {
        if (text == null) {
            return new int[]{0, 0};
        }
        cursorPosition = Math.max(0, Math.min(cursorPosition, text.length()));
        int start = text.lastIndexOf(",", Math.max(0, cursorPosition - 1)) + 1;
        int ende = text.indexOf(",", cursorPosition);
        if (ende == -1) {
            ende = text.length();
        }
        while (start < ende && Character.isWhitespace(text.charAt(start))) {
            start++;
        }
        while (ende > start && Character.isWhitespace(text.charAt(ende - 1))) {
            ende--;
        }
        return new int[]{start, ende};
    }

    // Vorschläge anhand des aktuell bearbeiteten Kategorie-Abschnitts aktualisieren
    private void kategorienVorschlaegeAktualisieren() {
        if (kategorienAdapter == null || kategorienPopup == null) {
            return;
        }
        String gesamterText = etKategorien.getText().toString();
        int cursorPosition = etKategorien.getSelectionStart();
        if (cursorPosition < 0) {
            cursorPosition = gesamterText.length();
        }
        int[] bereich = kategorienTokenBereichErmitteln(gesamterText, cursorPosition);
        kategorienVorschlagStart = bereich[0];
        kategorienVorschlagEnde = bereich[1];
        String suchtext = gesamterText.substring(kategorienVorschlagStart, kategorienVorschlagEnde).trim();
        kategorienAdapter.clear();
        if (suchtext.isEmpty()) {
            kategorienPopup.dismiss();
            return;
        }
        for (String kategorie : vorhandeneKategorien) {
            if (kategorie.toLowerCase(Locale.ROOT).contains(suchtext.toLowerCase(Locale.ROOT))) {
                kategorienAdapter.add(kategorie);
            }
        }
        kategorienAdapter.notifyDataSetChanged();
        if (kategorienAdapter.getCount() > 0) {
            int feldBreite = etKategorien.getWidth();
            if (feldBreite > 0) {
                kategorienPopup.setWidth(feldBreite);
            }
            kategorienPopup.show();
        } else {
            kategorienPopup.dismiss();
        }
    }

    // Ausgewählte Kategorie in den aktuellen Abschnitt übernehmen
    private void kategorieUebernehmen(String kategorie) {
        String bisherigerText = etKategorien.getText().toString();
        int start = Math.max(0, Math.min(kategorienVorschlagStart, bisherigerText.length()));
        int ende = Math.max(start, Math.min(kategorienVorschlagEnde, bisherigerText.length()));
        String textVorher = bisherigerText.substring(0, start);
        String textNachher = bisherigerText.substring(ende);
        String neuerText = textVorher + kategorie + textNachher;
        int neueCursorPosition = textVorher.length() + kategorie.length();
        if (textNachher.startsWith(",")) {
            neueCursorPosition++;
            while (neueCursorPosition < neuerText.length() && Character.isWhitespace(neuerText.charAt(neueCursorPosition))) {
                neueCursorPosition++;
            }
        } else {
            neuerText = textVorher + kategorie + ", " + textNachher;
            neueCursorPosition += 2;
        }
        kategorieWirdUebernommen = true;
        etKategorien.setText(neuerText, false);
        etKategorien.setSelection(Math.min(neueCursorPosition, neuerText.length()));
        kategorieWirdUebernommen = false;
        kategorienPopup.dismiss();
    }

    // Bereits verwendete Einheiten aus Room laden
    private void einheitenVorschlaegeLaden() {
        rezeptController.alleEinheitenAbrufen(new RezeptController.Callback<>() {
            @Override
            public void beiErfolg(List<String> einheiten) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                vorhandeneEinheiten.clear();
                if (einheiten != null) {
                    vorhandeneEinheiten.addAll(einheiten);
                }
                for (EditText feld : einheitenFelder) { // Bereits vorhandene Eingabefelder aktualisieren
                    if (feld instanceof AutoCompleteTextView) {
                        einheitenAdapterSetzen((AutoCompleteTextView) feld);
                    }
                }
            }
            @Override
            public void beiFehler(Exception exception) {
                // manuelle Eingabe bleibt weiterhin möglich.
            }
        }
        );
    }

    // Vorschlagsadapter für ein Einheitenfeld setzen
    private void einheitenAdapterSetzen(AutoCompleteTextView feld) {
        AutocompleteVorschlagAdapter adapter = new AutocompleteVorschlagAdapter(RezeptErstellenActivity.this, new ArrayList<>(vorhandeneEinheiten));
        feld.setAdapter(adapter);
        feld.setThreshold(1);
    }

    // Bereits gespeicherte Zutaten aus Room laden
    private void zutatenVorschlaegeLaden() {
        rezeptController.alleZutatenAbrufen(
                new RezeptController.Callback<>() {
                    @Override
                    public void beiErfolg(List<Zutat> zutaten) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        vorhandeneZutaten.clear();
                        if (zutaten != null) {
                            for (Zutat zutat : zutaten) {
                                if (zutat != null && zutat.getName() != null && !zutat.getName().trim().isEmpty()) {
                                    vorhandeneZutaten.add(zutat.getName());
                                }
                            }
                        }
                        for (EditText feld : zutatenFelder) {
                            if (feld instanceof AutoCompleteTextView) {
                                zutatenAdapterSetzen(
                                        (AutoCompleteTextView) feld
                                );
                            }
                        }
                    }
                    @Override
                    public void beiFehler(Exception exception) {
                        // Manuelle Eingabe bleibt weiterhin möglich.
                    }
                }
        );
    }
    // Vorschlagsadapter für ein Zutatenfeld setzen
    private void zutatenAdapterSetzen(AutoCompleteTextView feld) {
        AutocompleteVorschlagAdapter adapter = new AutocompleteVorschlagAdapter(RezeptErstellenActivity.this, new ArrayList<>(vorhandeneZutaten));
        feld.setAdapter(adapter);
        feld.setThreshold(1);
    }

    private void bildLauncherEinrichten() {
        galerieLauncher = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                    if (uri != null) {
                        bildSpeichern(uri);
                    }
                }
        );
        kameraLauncher = registerForActivityResult(new ActivityResultContracts.TakePicture(), erfolgreich -> {
                    if (Boolean.TRUE.equals(erfolgreich) && kameraUri != null) {
                        bildSpeichern(kameraUri);
                    }
                }
        );
    }

    private void eingabefelderEinrichten() {
        zutatHinzufuegen();
        schrittHinzufuegen();
    }

    private void klickaktionenEinrichten() {
        findViewById(R.id.btnRezeptAbbrechen).setOnClickListener(v -> finish());
        findViewById(R.id.btnBildGalerie).setOnClickListener(v -> galerieLauncher.launch("image/*"));
        findViewById(R.id.btnBildKamera).setOnClickListener(v -> kameraOeffnen());
        btnRezeptBildEntfernen.setOnClickListener(v -> rezeptBildEntfernen());
        findViewById(R.id.btnZutatHinzufuegen).setOnClickListener(v -> zutatHinzufuegen());
        findViewById(R.id.btnArbeitsschrittHinzufuegen).setOnClickListener(v -> schrittHinzufuegen());
        findViewById(R.id.btnRezeptErstellenZurueck).setOnClickListener(v -> finish());
        findViewById(R.id.btnRezeptErstellenStartseite).setOnClickListener(v -> {
            Intent intent = new Intent(RezeptErstellenActivity.this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();});
        btnSpeichern.setOnClickListener(v -> rezeptSpeichern());
    }

    // Eine neue Eingabezeile für eine Zutat erzeugen
    private void zutatHinzufuegen() {
        LinearLayout zeile = new LinearLayout(this);
        zeile.setOrientation(LinearLayout.HORIZONTAL);
        zeile.setGravity(Gravity.CENTER_VERTICAL);
        zeile.setClipChildren(false);
        zeile.setClipToPadding(false);
        zeile.setPadding(dp(3), 0, dp(3), 0);
        EditText menge = neuesEingabefeld("Menge", android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        menge.setKeyListener(DigitsKeyListener.getInstance("0123456789.,"));
        AutoCompleteTextView einheit = neuesAutoCompleteEingabefeld("Einheit", android.text.InputType.TYPE_CLASS_TEXT);
        einheitenAdapterSetzen(einheit);
        AutoCompleteTextView zutat = neuesAutoCompleteEingabefeld("Zutat", android.text.InputType.TYPE_CLASS_TEXT);
        zutatenAdapterSetzen(zutat);
        LinearLayout.LayoutParams pMenge = new LinearLayout.LayoutParams(0, dp(52), 1.5f);
        pMenge.rightMargin = dp(8);
        LinearLayout.LayoutParams pEinheit = new LinearLayout.LayoutParams(0, dp(52), 1.5f);
        pEinheit.rightMargin = dp(8);
        LinearLayout.LayoutParams pZutat = new LinearLayout.LayoutParams(0, dp(52), 2.5f);
        zeile.addView(eingabefeldContainer(menge), pMenge);
        zeile.addView(eingabefeldContainer(einheit), pEinheit);
        zeile.addView(eingabefeldContainer(zutat), pZutat);
        LinearLayout.LayoutParams zeilenParameter = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        zeilenParameter.bottomMargin = dp(8);
        layoutZutaten.addView(zeile, zeilenParameter);
        mengenFelder.add(menge);
        einheitenFelder.add(einheit);
        zutatenFelder.add(zutat);
    }

    // Eine neue Eingabezeile für einen Arbeitsschritt erzeugen
    private void schrittHinzufuegen() {
        EditText schritt = neuesEingabefeld("Arbeitsschritt beschreiben", android.text.InputType.TYPE_CLASS_TEXT);
        MaterialCardView container = eingabefeldContainer(schritt, false);
        LinearLayout.LayoutParams parameter = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        parameter.topMargin = dp(8);
        parameter.bottomMargin = dp(8);
        layoutArbeitsschritte.addView(container, parameter);
        schrittFelder.add(schritt);
    }

    // Hilfsmethode für Autocomplete-Eingabefelder
    private AutoCompleteTextView neuesAutoCompleteEingabefeld(String hinweis, int inputType) {
        AutoCompleteTextView feld = new AutoCompleteTextView(this, null, 0, R.style.Widget_Mindfeat_FeldEingabe);
        feld.setHint(hinweis);
        feld.setInputType(inputType);
        feld.setSingleLine(true);
        feld.setThreshold(1);
        AutocompleteHelfer.dropdownEinrichten(feld);
        return feld;
    }

    // Hilfsmethode: Eingabefeld errichten
    private EditText neuesEingabefeld(String hinweis, int inputType) {
        EditText feld = new EditText(this, null, 0, R.style.Widget_Mindfeat_FeldEingabe);
        feld.setHint(hinweis);
        feld.setInputType(inputType);
        feld.setSingleLine((inputType & android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0);
        return feld;
    }

    // Hilfsmethode: Eingabecontainer erstellen
    private MaterialCardView eingabefeldContainer(EditText feld) {
        return eingabefeldContainer(feld, false);
    }

    private MaterialCardView eingabefeldContainer(EditText feld, boolean wrapContent) {
        MaterialCardView container = new MaterialCardView(this);
        container.setRadius(dp(10));
        container.setCardElevation(dp(3));
        container.setStrokeWidth(0);
        int oberflaechenfarbe = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface, Color.WHITE);
        container.setCardBackgroundColor(oberflaechenfarbe);
        int height = wrapContent ? MaterialCardView.LayoutParams.WRAP_CONTENT : MaterialCardView.LayoutParams.MATCH_PARENT;
        container.addView(feld, new MaterialCardView.LayoutParams(MaterialCardView.LayoutParams.MATCH_PARENT, height));
        return container;
    }

    private int dp(int wert) {
        return Math.round(wert * getResources().getDisplayMetrics().density);
    }

    // Kameraaufnahme in eine temporäre Datei schreiben
    private void kameraOeffnen() {
        try {
            File kameraDatei = File.createTempFile(
                    "mindfeat_kamera_",
                    ".jpg",
                    getExternalCacheDir()
            );
            kameraUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    kameraDatei
            );
            kameraLauncher.launch(kameraUri);
        } catch (Exception exception) {
            Toast.makeText(this, R.string.rezept_fehler_kamera, Toast.LENGTH_LONG).show();
        }
    }

    // Bild aus Galerie oder Kamera in den privaten App-Speicher kopieren und mit EXIF korrekt ausrichten
    private void bildSpeichern(Uri quelle) {
        File bildOrdner = new File(getFilesDir(), "rezept_bilder");
        if (!bildOrdner.exists() && !bildOrdner.mkdirs()) {
            Toast.makeText(this, R.string.rezept_fehler_bild, Toast.LENGTH_LONG).show();
            return;
        }
        File zielDatei = new File(bildOrdner, "rezept_" + System.currentTimeMillis() + ".jpg");
        try (InputStream eingabe = getContentResolver().openInputStream(quelle);
             OutputStream ausgabe = new FileOutputStream(zielDatei)) {
            if (eingabe == null) {
                throw new IllegalStateException("Die Bilddatei konnte nicht geöffnet werden.");
            }
            byte[] puffer = new byte[8192];
            int anzahl;
            while ((anzahl = eingabe.read(puffer)) != -1) {
                ausgabe.write(puffer, 0, anzahl);
            }
            neuErstellteBildPfade.add(zielDatei.getAbsolutePath());
            bildPfad = zielDatei.getAbsolutePath();
            ivRezeptBild.setImageResource(android.R.drawable.ic_menu_gallery);
            ivRezeptBild.setVisibility(View.VISIBLE);
            cardRezeptVorschau.setVisibility(View.VISIBLE);
            btnRezeptBildEntfernen.setVisibility(View.VISIBLE);
            String aktuellerBildPfad = bildPfad;
            bildVorschauExecutor.execute(() -> {
                int zielBreite = getResources().getDisplayMetrics().widthPixels;
                int zielHoehe = (int) (180 * getResources().getDisplayMetrics().density);
                Bitmap bitmap = BildHelfer.skaliertLaden(aktuellerBildPfad, zielBreite, zielHoehe);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()
                            || !aktuellerBildPfad.equals(bildPfad)) {
                        return;
                    }
                    if (bitmap != null) {
                        ivRezeptBild.setImageBitmap(bitmap);
                    } else {
                        Toast.makeText(RezeptErstellenActivity.this, R.string.rezept_fehler_bild, Toast.LENGTH_LONG).show();
                    }
                });
            });
        } catch (Exception exception) { // unvollständige Dateien nicht behalten
            if (zielDatei.exists()) {
                zielDatei.delete();
            }
            Toast.makeText(this, R.string.rezept_fehler_bild, Toast.LENGTH_LONG).show();
        }
    }

    // Alle Eingaben prüfen und an den Controller übergeben (inkl. Prüfung ob AKtualisierung oder Neu)
    private void rezeptSpeichern() {
        String titel = etTitel.getText().toString().trim();
        if (titel.isEmpty()) {
            etTitel.setError(getString(R.string.rezept_fehler_titel));
            etTitel.requestFocus();
            return;
        }
        int portionen;
        try {
            portionen = Integer.parseInt(etPortionen.getText().toString().trim());
            if (portionen < 1) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException exception) {
            etPortionen.setError(getString(R.string.rezept_fehler_portionen));
            etPortionen.requestFocus();
            return;
        }
        List<RezeptVermittler.ZutatAngabe> zutaten = zutatenZusammenstellen();
        if (zutaten == null) {
            return;
        }
        if (zutaten.isEmpty()) {
            if (!zutatenFelder.isEmpty()) {
                zutatenFelder.get(0).setError(getString(R.string.rezept_fehler_zutaten_pflicht));
                zutatenFelder.get(0).requestFocus();
            }
            return;
        }
        List<String> kategorien = kategorienZusammenstellen();
        List<String> schritte = schritteZusammenstellen();
        Rezept rezept;
        try {
            rezept = new Rezept(titel, bildPfad, portionen);
            if (bearbeitungsRezeptId > 0) {
                rezept.setId(bearbeitungsRezeptId);
            }
        } catch (IllegalArgumentException exception) {
            Toast.makeText(this, exception.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        btnSpeichern.setEnabled(false);
        if (bearbeitungsRezeptId > 0) { // Vorhandenes Rezept aktualisieren
            rezeptController.bearbeiten(rezept, zutaten, kategorien, schritte, new RezeptController.Callback<>() {
                        @Override
                        public void beiErfolg(Void ergebnis) {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            nachErfolgreichemSpeichern();
                            Toast.makeText(RezeptErstellenActivity.this, R.string.rezept_erfolgreich_gespeichert, Toast.LENGTH_SHORT).show();
                            setResult(RESULT_OK);
                            finish();
                        }

                        @Override
                        public void beiFehler(Exception exception) {
                            rezeptSpeichernFehlgeschlagen(exception);
                        }
                    }
            );
        } else { // Neues Rezept anlegen
            rezeptController.anlegen(
                    rezept,
                    zutaten,
                    kategorien,
                    schritte,
                    new RezeptController.Callback<>() {
                        @Override
                        public void beiErfolg(Integer rezeptId) {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            nachErfolgreichemSpeichern();
                            Toast.makeText(RezeptErstellenActivity.this, R.string.rezept_erfolgreich_gespeichert, Toast.LENGTH_SHORT).show();
                            setResult(RESULT_OK);
                            finish();
                        }

                        @Override
                        public void beiFehler(Exception exception) {
                            rezeptSpeichernFehlgeschlagen(exception);
                        }
                    }
            );
        }
    }

    // Räumt nach erfolgreichem Speichern alle nicht mehr benötigten Bilddateien auf
    private void nachErfolgreichemSpeichern() {
        speichernErfolgreich = true;
        for (String pfad : neuErstellteBildPfade) {
            if (!pfad.equals(bildPfad)) {
                new File(pfad).delete();
            }
        }
        if (urspruenglicherBildPfad != null
                && !urspruenglicherBildPfad.equals(bildPfad)) {
            new File(urspruenglicherBildPfad).delete();
        }
        neuErstellteBildPfade.clear();
    }

    // Löscht alle während dieser Activity neu angelegten Bilder, wenn die Bearbeitung ohne erfolgreiches Speichern beendet wird
    private void neuErstellteBilddateienLoeschen() {
        for (String pfad : neuErstellteBildPfade) {
            new File(pfad).delete();
        }
        neuErstellteBildPfade.clear();
    }

    // Aktiviert den Speichern-Button nach einem fehlgeschlagenen Speichervorgang erneut und zeigt die Fehlermeldung an
    private void rezeptSpeichernFehlgeschlagen(Exception exception) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        btnSpeichern.setEnabled(true);
        Toast.makeText(RezeptErstellenActivity.this, getString(R.string.rezept_fehler_speichern) + " " + exception.getMessage(), Toast.LENGTH_LONG).show();
    }

    private List<RezeptVermittler.ZutatAngabe> zutatenZusammenstellen() {
        List<RezeptVermittler.ZutatAngabe> zutaten = new ArrayList<>();
        for (int i = 0; i < zutatenFelder.size(); i++) {
            String mengeText = mengenFelder.get(i).getText().toString().trim();
            String einheit = einheitenFelder.get(i).getText().toString().trim();
            String name = zutatenFelder.get(i).getText().toString().trim();
            if (mengeText.isEmpty() && einheit.isEmpty() && name.isEmpty()) { // Vollständig leere Zeilen ignorieren
                continue;
            }
            if (mengeText.isEmpty() || einheit.isEmpty() || name.isEmpty()) {
                Toast.makeText(this, R.string.rezept_fehler_zutat_unvollstaendig, Toast.LENGTH_LONG).show();
                return null;
            }
            try {
                double menge = Double.parseDouble(mengeText.replace(',', '.'));
                zutaten.add(new RezeptVermittler.ZutatAngabe(name, menge, einheit));
            } catch (IllegalArgumentException exception) {
                Toast.makeText(this, R.string.rezept_fehler_zutat_menge, Toast.LENGTH_LONG).show();
                return null;
            }
        }
        return zutaten;
    }

    private List<String> kategorienZusammenstellen() {
        List<String> kategorien = new ArrayList<>();
        String eingabe = etKategorien.getText().toString().trim();
        if (eingabe.isEmpty()) {
            return kategorien;
        }
        for (String name : eingabe.split(",")) {
            String bereinigt = name.trim();
            if (!bereinigt.isEmpty() && !kategorien.contains(bereinigt)) {
                kategorien.add(bereinigt);
            }
        }
        return kategorien;
    }

    private List<String> schritteZusammenstellen() {
        List<String> schritte = new ArrayList<>();
        for (EditText feld : schrittFelder) {
            String text = feld.getText().toString().trim();
            if (!text.isEmpty()) {
                schritte.add(text);
            }
        }
        return schritte;
    }

    private void fenstereinschuebeEinrichten() {
        View wurzel = findViewById(R.id.rezeptErstellen);
        ViewCompat.setOnApplyWindowInsetsListener(wurzel, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    @Override
    protected void onDestroy() {
        if (isFinishing() && !speichernErfolgreich) {
            neuErstellteBilddateienLoeschen();
        }
        if (datenbankExecutor != null) {
            datenbankExecutor.shutdown();
        }
        bildVorschauExecutor.shutdownNow();
        super.onDestroy();
    }
}
