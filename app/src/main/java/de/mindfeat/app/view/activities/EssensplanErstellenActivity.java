package de.mindfeat.app.view.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Log;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListPopupWindow;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatAutoCompleteTextView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import de.mindfeat.app.MainActivity;
import de.mindfeat.app.R;
import de.mindfeat.app.controller.EssensplanController;
import de.mindfeat.app.controller.RezeptController;
import de.mindfeat.app.model.datengrundlage.ZentraleDatenbank;
import de.mindfeat.app.model.datengrundlage.entitaeten.Essensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.Kategorie;
import de.mindfeat.app.model.datengrundlage.entitaeten.Rezept;
import de.mindfeat.app.model.vermittler.EinkaufslisteVermittler;
import de.mindfeat.app.model.vermittler.EssensplanVermittler;
import de.mindfeat.app.model.vermittler.RezeptVermittler;
import de.mindfeat.app.view.adapter.AutocompleteVorschlagAdapter;
import de.mindfeat.app.view.helfer.AutocompleteHelfer;

public class EssensplanErstellenActivity extends AppCompatActivity {

    private EditText tvStartDatum;
    private EditText tvEndDatum;
    private TextView tvDauer;
    private LinearLayout layoutTagesEintraege;
    private LocalDate startDatum;
    private LocalDate endDatum;
    private final DateTimeFormatter datumsFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMANY);
    private EssensplanController essensplanController;
    private ExecutorService datenbankExecutor;
    private final List<TagesEintrag> tagesEintraege = new ArrayList<>();
    private PopupWindow essensplanAktionsPopup;
    private PopupWindow tagesplanAktionsPopup;
    private RezeptController rezeptController;
    private LinearLayout layoutVorschlagsBloecke;
    private final List<String> vorhandeneKategorien = new ArrayList<>();
    private final List<VorschlagsBlock> vorschlagsBloecke = new ArrayList<>();
    private final Map<String, Integer> kategorienIds = new HashMap<>();
    private LocalDate zielDatumVorschlagsGenerierung;
    private int essensplanId = -1;
    private boolean bearbeitungsmodus = false;
    private boolean datenWerdenGeladen = false;
    private final Map<LocalDate, String> zwischengespeicherteTagesEingaben = new HashMap<>();
    private final Map<String, Integer> portionswerte = new HashMap<>();
    private final Map<String, Integer> standardPortionen = new HashMap<>();
    private EinkaufslisteVermittler einkaufslisteVermittler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_essensplan_erstellen);
        ansichtenInitialisieren();
        datenverbindungEinrichten();
        vorschlagsDialogAnsichtenInitialisieren();
        vorschlagsKategorienLaden();
        datumsEingabeEinrichten(tvStartDatum, true);
        datumsEingabeEinrichten(tvEndDatum, false);
        klickaktionenEinrichten();
        fenstereinschuebeEinrichten();
        essensplanId = getIntent().getIntExtra(EssensplanDetailActivity.EXTRA_ESSENSPLAN_ID, -1);
        bearbeitungsmodus = essensplanId > 0;
        if (bearbeitungsmodus) {
            bearbeitungsmodusEinrichten();
            essensplanBearbeitungsdatenLaden();
        }
    }

    // Passt die Oberfläche an den Bearbeitungsmodus an
    private void bearbeitungsmodusEinrichten() {
        TextView titel = findViewById(R.id.tvEssensplanErstellenTitel);
        titel.setText(R.string.essensplan_bearbeiten);
        TextView speichernButton = findViewById(R.id.btnEssensplanSpeichern);
        speichernButton.setText(R.string.speichern);
    }

    // Lädt einen vorhandenen Essensplan zur Bearbeitung
    private void essensplanBearbeitungsdatenLaden() {
        View speichernButton = findViewById(R.id.btnEssensplanSpeichern);
        speichernButton.setEnabled(false);
        essensplanController.nachIdMitDetailsAbrufen(essensplanId, new EssensplanController.Callback<>() {
                    @Override
                    public void beiErfolg(EssensplanVermittler.EssensplanDetails details) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (details == null) {
                            Toast.makeText(EssensplanErstellenActivity.this, "Der Essensplan wurde nicht gefunden.", Toast.LENGTH_LONG).show();
                            finish();
                            return;
                        }
                        Essensplan essensplan = details.getEssensplan();
                        datenWerdenGeladen = true;
                        startDatum = LocalDate.parse(essensplan.getStartDatum());
                        endDatum = LocalDate.parse(essensplan.getEndDatum());
                        tvStartDatum.setText(startDatum.format(datumsFormat));
                        tvEndDatum.setText(endDatum.format(datumsFormat));
                        datenWerdenGeladen = false;
                        zeitraumAktualisieren();
                        Map<LocalDate, List<String>> titelNachDatum = new HashMap<>();
                        for (EssensplanVermittler.InhaltMitRezept eintrag : details.getEintraege()) {
                            LocalDate datum = LocalDate.parse(eintrag.getEintrag().getDatum());
                            String titel = eintrag.getRezeptDetails().getRezept().getTitel();
                            String schluessel = portionsSchluessel(datum, titel);
                            portionswerte.put(schluessel, eintrag.getEintrag().getPortionen());
                            standardPortionen.put(schluessel, eintrag.getEintrag().getRezeptPortionen());
                            List<String> titelAmTag = titelNachDatum.get(datum);
                            if (titelAmTag == null) {
                                titelAmTag = new ArrayList<>();
                                titelNachDatum.put(datum, titelAmTag);
                            }
                            titelAmTag.add(titel);
                        }
                        for (TagesEintrag tagesEintrag : tagesEintraege) {
                            List<String> titelAmTag = titelNachDatum.get(tagesEintrag.datum);
                            if (titelAmTag == null || titelAmTag.isEmpty()) {
                                continue;
                            }
                            StringBuilder eingabetext = new StringBuilder();
                            for (String titel : titelAmTag) {
                                if (eingabetext.length() > 0) {
                                    eingabetext.append(", ");
                                }
                                eingabetext.append(titel);
                            }
                            tagesEintrag.auswahlWirdUebernommen = true;
                            tagesEintrag.eingabe.setText(eingabetext.toString(), false);
                            tagesEintrag.eingabe.setSelection(tagesEintrag.eingabe.length());
                            zwischengespeicherteTagesEingaben.put(tagesEintrag.datum, eingabetext.toString());
                        }
                        speichernButton.setEnabled(true);
                    }
                    @Override
                    public void beiFehler(Exception exception) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(EssensplanErstellenActivity.this, "Der Essensplan konnte nicht geladen werden: " + exception.getMessage(), Toast.LENGTH_LONG).show();
                        finish();
                    }
                }
        );
    }

    // Verknüpfung der UI-Elemente
    private void ansichtenInitialisieren() {
        tvStartDatum = findViewById(R.id.tvEssensplanStartDatum);
        tvEndDatum = findViewById(R.id.tvEssensplanEndDatum);
        tvDauer = findViewById(R.id.tvEssensplanDauer);
        layoutTagesEintraege = findViewById(R.id.layoutEssensplanTage);
        if (layoutTagesEintraege != null) {
            layoutTagesEintraege.setClipChildren(false);
            layoutTagesEintraege.setClipToPadding(false);
        }
    }

    // Verbindung zwischen Activity, Controllern und Datenbank herstellen
    private void datenverbindungEinrichten() {
        datenbankExecutor = Executors.newSingleThreadExecutor();
        ZentraleDatenbank datenbank = ZentraleDatenbank.getInstance(getApplicationContext());
        EssensplanVermittler essensplanVermittler = new EssensplanVermittler(datenbank);
        essensplanController = new EssensplanController(essensplanVermittler, datenbankExecutor, this::runOnUiThread);
        RezeptVermittler rezeptVermittler = new RezeptVermittler(datenbank);
        rezeptController = new RezeptController(rezeptVermittler, datenbankExecutor, this::runOnUiThread);
        einkaufslisteVermittler = new EinkaufslisteVermittler(datenbank);
    }

    // Klickaktionen der statischen UI-Elemente
    private void klickaktionenEinrichten() {
        findViewById(R.id.btnStartDatumWaehlen).setOnClickListener(v -> datumWaehlen(true));
        findViewById(R.id.btnEndDatumWaehlen).setOnClickListener(v -> datumWaehlen(false));
        findViewById(R.id.btnEssensplanErstellenZurueck).setOnClickListener(v -> finish());
        findViewById(R.id.btnEssensplanErstellenStartseite).setOnClickListener(v -> {
                    Intent intent = new Intent(EssensplanErstellenActivity.this, MainActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(intent);
                    finish();
                });
        findViewById(R.id.btnEssensplanAbbrechen).setOnClickListener(v -> finish());
        findViewById(R.id.btnEssensplanSpeichern).setOnClickListener(v -> essensplanSpeichern());
        findViewById(R.id.btnEssensplanAktionen).setOnClickListener(v -> {
            if (essensplanAktionsPopup != null && essensplanAktionsPopup.isShowing()) {
                essensplanAktionsPopup.dismiss();
            } else {
                zeigeEssensplanAktionsmenue(v);
            }
        });
    }

    // Ermöglicht die Datumseingabe mit automatischen Punkten
    private void datumsEingabeEinrichten(EditText feld, boolean startdatum) {
        feld.addTextChangedListener(new TextWatcher() {
            private boolean bearbeitungLaeuft = false;
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
            @Override
            public void afterTextChanged(Editable editable) {
                if (bearbeitungLaeuft) {
                    return;
                }
                bearbeitungLaeuft = true;
                String zahlen = editable.toString().replaceAll("[^0-9]", "");
                if (zahlen.length() > 8) {
                    zahlen = zahlen.substring(0, 8);
                }
                StringBuilder formatiert = new StringBuilder();
                for (int i = 0; i < zahlen.length(); i++) {
                    if (i == 2 || i == 4) {
                        formatiert.append(".");
                    }
                    formatiert.append(zahlen.charAt(i));
                }
                String neuerText = formatiert.toString();
                if (!editable.toString().equals(neuerText)) {
                    feld.setText(neuerText);
                    feld.setSelection(neuerText.length());
                }
                bearbeitungLaeuft = false;
                LocalDate eingegebenesDatum = null;
                if (zahlen.length() == 8) {
                    try {
                        eingegebenesDatum = LocalDate.parse(formatiert.toString(), datumsFormat);
                    } catch (Exception e) {
                        eingegebenesDatum = null;
                    }
                }
                if (startdatum) {
                    startDatum = eingegebenesDatum;
                    if (startDatum != null && endDatum != null && startDatum.isAfter(endDatum)) {
                        endDatum = null;
                        tvEndDatum.setText("");
                    }
                } else {
                    endDatum = eingegebenesDatum;
                    if (endDatum != null && startDatum != null && endDatum.isBefore(startDatum)) {
                        endDatum = null;
                        feld.setError("Das Enddatum darf nicht vor dem Startdatum liegen.");
                    } else {
                        feld.setError(null);
                    }
                }
                if (!datenWerdenGeladen) {
                    zeitraumAktualisieren();
                }
            }
        });
    }

    // Öffnet den Datumsauswahldialog für Start- oder Enddatum
    private void datumWaehlen(boolean startdatumWaehlen) {
        LocalDate vorbelegung;
        if (startdatumWaehlen) {
            vorbelegung = startDatum != null ? startDatum : LocalDate.now();
        } else {
            vorbelegung = endDatum != null ? endDatum : (startDatum != null ? startDatum : LocalDate.now());
        }
        long auswahlMillis = vorbelegung.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        CalendarConstraints.Builder constraintsBuilder = new CalendarConstraints.Builder();
        if (!startdatumWaehlen && startDatum != null) {
            long minDatumMillis = startDatum.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
            constraintsBuilder.setStart(minDatumMillis);
            constraintsBuilder.setValidator(DateValidatorPointForward.from(minDatumMillis));
        }
        MaterialDatePicker.Builder<Long> builder = MaterialDatePicker.Builder.datePicker();
        builder.setSelection(auswahlMillis);
        builder.setCalendarConstraints(constraintsBuilder.build());
        builder.setTitleText(startdatumWaehlen ? "Startdatum auswählen" : "Enddatum auswählen");
        builder.setTheme(R.style.ThemeOverlay_Mindfeat_MaterialCalendar);
        MaterialDatePicker<Long> datePicker = builder.build();
        datePicker.addOnPositiveButtonClickListener(selection -> {
            LocalDate ausgewaehltesDatum = Instant.ofEpochMilli(selection).atZone(ZoneOffset.UTC).toLocalDate();
            if (startdatumWaehlen) {
                startDatum = ausgewaehltesDatum;
                tvStartDatum.setText(startDatum.format(datumsFormat));
                if (endDatum != null && endDatum.isBefore(startDatum)) {
                    endDatum = null;
                    tvEndDatum.setText("");
                }
            } else {
                if (startDatum != null && ausgewaehltesDatum.isBefore(startDatum)) {
                    Toast.makeText(this, "Das Enddatum darf nicht vor dem Startdatum liegen.", Toast.LENGTH_SHORT).show();
                    return;
                }
                endDatum = ausgewaehltesDatum;
                tvEndDatum.setText(endDatum.format(datumsFormat));
            }
            zeitraumAktualisieren();
        });
        datePicker.show(getSupportFragmentManager(), "MINDFEAT_DATE_PICKER");
    }

    // Aktualisiert Dauer und Tagesliste nach einer Datumsänderung
    private void zeitraumAktualisieren() {
        if (startDatum == null || endDatum == null) {
            for (TagesEintrag tagesEintrag : tagesEintraege) {
                zwischengespeicherteTagesEingaben.put(tagesEintrag.datum, tagesEintrag.eingabe.getText().toString());
            }
            tvDauer.setText("");
            layoutTagesEintraege.removeAllViews();
            tagesEintraege.clear();
            return;
        }
        long anzahlTage = ChronoUnit.DAYS.between(startDatum, endDatum) + 1;
        tvDauer.setText(getResources().getQuantityString(R.plurals.essensplan_dauer_tage, (int) anzahlTage, anzahlTage));
        tagesEintraegeErstellen();
    }

    // Erzeugt für jeden Tag des Zeitraums eine Zeile
    private void tagesEintraegeErstellen() {
        for (TagesEintrag tagesEintrag : tagesEintraege) {
            zwischengespeicherteTagesEingaben.put(tagesEintrag.datum, tagesEintrag.eingabe.getText().toString());
        }
        layoutTagesEintraege.removeAllViews();
        tagesEintraege.clear();
        if (startDatum == null || endDatum == null) {
            return;
        }
        LocalDate datum = startDatum;
        while (!datum.isAfter(endDatum)) {
            tagesEintragHinzufuegen(datum);
            TagesEintrag tagesEintrag = tagesEintraege.get(tagesEintraege.size() - 1);
            String gespeicherterText = zwischengespeicherteTagesEingaben.get(datum);
            if (gespeicherterText != null && !gespeicherterText.isEmpty()) {
                tagesEintrag.auswahlWirdUebernommen = true;
                tagesEintrag.eingabe.setText(gespeicherterText, false);
                tagesEintrag.eingabe.setSelection(tagesEintrag.eingabe.length());
            }
            datum = datum.plusDays(1);
        }
    }

    // Erstellt eine einzelne Tageszeile mit Autovervollständigung
    private void tagesEintragHinzufuegen(LocalDate datum) {
        LinearLayout zeile = new LinearLayout(this);
        zeile.setOrientation(LinearLayout.HORIZONTAL);
        zeile.setGravity(Gravity.CENTER_VERTICAL);
        zeile.setPadding(0, dpZuPixel(6), 0, dpZuPixel(6));
        zeile.setClipChildren(false);
        zeile.setClipToPadding(false);
        LinearLayout.LayoutParams zeilenParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        zeile.setLayoutParams(zeilenParams);
        String kuerzel;
        switch (datum.getDayOfWeek()) {
            case MONDAY:
                kuerzel = "Mo";
                break;
            case TUESDAY:
                kuerzel = "Di";
                break;
            case WEDNESDAY:
                kuerzel = "Mi";
                break;
            case THURSDAY:
                kuerzel = "Do";
                break;
            case FRIDAY:
                kuerzel = "Fr";
                break;
            case SATURDAY:
                kuerzel = "Sa";
                break;
            case SUNDAY:
                kuerzel = "So";
                break;
            default:
                kuerzel = "";
                break;
        }
        FrameLayout tagAnsicht = (FrameLayout) LayoutInflater.from(this).inflate(R.layout.dynamische_buttons, zeile, false);
        tagAnsicht.setForegroundGravity(Gravity.CENTER);
        tagAnsicht.setForeground(null);
        tagAnsicht.addView(erstelleTagText(kuerzel));
        LinearLayout.LayoutParams tagParams = new LinearLayout.LayoutParams(dpZuPixel(44), dpZuPixel(44));
        tagParams.setMargins(0, 0, dpZuPixel(12), 0);
        tagAnsicht.setLayoutParams(tagParams);
        ContextThemeWrapper styledContext = new ContextThemeWrapper(
                this,
                R.style.Widget_Mindfeat_FeldEingabe
        );
        AutoCompleteTextView rezeptEingabefeld =
                new AppCompatAutoCompleteTextView(styledContext, null, 0) {
            @Override
            public void performFiltering(CharSequence text, int keyCode) {
            }
            @Override
            protected void replaceText(CharSequence text) {
            }};
        rezeptEingabefeld.setHint(R.string.rezept_auswaehlen);
        rezeptEingabefeld.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        rezeptEingabefeld.setSingleLine(true);
        rezeptEingabefeld.setThreshold(1);
        rezeptEingabefeld.setFocusable(true);
        rezeptEingabefeld.setFocusableInTouchMode(true);
        rezeptEingabefeld.setCursorVisible(true);
        rezeptEingabefeld.setPadding(dpZuPixel(12), 0, dpZuPixel(12), 0);
        AutocompleteVorschlagAdapter adapter = new AutocompleteVorschlagAdapter(this, new ArrayList<>());
        rezeptEingabefeld.setAdapter(adapter);
        AutocompleteHelfer.dropdownEinrichten(rezeptEingabefeld);
        TagesEintrag tagesEintrag = new TagesEintrag(datum, rezeptEingabefeld, adapter);
        rezeptEingabefeld.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (tagesEintrag.auswahlWirdUebernommen) {
                    tagesEintrag.auswahlWirdUebernommen = false;
                    return;
                }
                rezeptVorschlaegeAbrufen(tagesEintrag);
            }
            @Override
            public void afterTextChanged(Editable editable) {
            }
        });
        rezeptEingabefeld.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= tagesEintrag.vorschlaege.size()) {
                return;
            }
            Rezept ausgewaehlt = tagesEintrag.vorschlaege.get(position);
            String schluessel = portionsSchluessel(tagesEintrag.datum, ausgewaehlt.getTitel());
            standardPortionen.put(schluessel, ausgewaehlt.getPortionen());
            portionswerte.putIfAbsent(schluessel, ausgewaehlt.getPortionen());
            String bisherigerText = rezeptEingabefeld.getText().toString();
            int start = tagesEintrag.vorschlagStart;
            int ende = tagesEintrag.vorschlagEnde;
            Log.d("MINDFEAT_AUTOCOMPLETE",
                    "KLICK | Text: [" + bisherigerText + "]"
                            + " | Auswahl: [" + ausgewaehlt.getTitel() + "]"
                            + " | Start: " + start
                            + " | Ende: " + ende
                            + " | Ersetzter Text: ["
                            + (start >= 0 && ende >= start && ende <= bisherigerText.length()
                            ? bisherigerText.substring(start, ende)
                            : "UNGÜLTIG")
                            + "]");
            if (start < 0 || ende < start || ende > bisherigerText.length()) {
                rezeptEingabefeld.dismissDropDown();
                return;
            }
            String textVorToken = bisherigerText.substring(0, start);
            String textNachToken = bisherigerText.substring(ende);
            int naechstesZeichen = 0;
            while (naechstesZeichen < textNachToken.length() && Character.isWhitespace(textNachToken.charAt(naechstesZeichen))) {
                naechstesZeichen++;
            }
            boolean kommaVorhanden = naechstesZeichen < textNachToken.length() && textNachToken.charAt(naechstesZeichen) == ',';
            String neuerText = textVorToken + ausgewaehlt.getTitel();
            if (kommaVorhanden) {
                neuerText += textNachToken;
            } else {
                neuerText += ", " + textNachToken;
            }
            tagesEintrag.auswahlWirdUebernommen = true;
            rezeptEingabefeld.setText(neuerText, false);
            int cursorPosition = textVorToken.length() + ausgewaehlt.getTitel().length();
            if (kommaVorhanden) {
                cursorPosition += naechstesZeichen + 1;
                while (cursorPosition < neuerText.length() && Character.isWhitespace(neuerText.charAt(cursorPosition))) {
                    cursorPosition++;
                }
            } else {
                cursorPosition += 2;
            }
            rezeptEingabefeld.setSelection(Math.min(cursorPosition, neuerText.length())
            );
            rezeptEingabefeld.dismissDropDown();
        });
        MaterialCardView rezeptFeld = new MaterialCardView(this);
        rezeptFeld.setRadius(dpZuPixel(10));
        rezeptFeld.setCardElevation(dpZuPixel(3));
        rezeptFeld.setStrokeWidth(0);
        rezeptFeld.setCardBackgroundColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface, Color.WHITE));
        rezeptFeld.addView(rezeptEingabefeld, new MaterialCardView.LayoutParams(MaterialCardView.LayoutParams.MATCH_PARENT, MaterialCardView.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams rezeptParams = new LinearLayout.LayoutParams(0, dpZuPixel(52), 1f);
        rezeptParams.setMargins(dpZuPixel(2), dpZuPixel(4), dpZuPixel(2), dpZuPixel(4));
        rezeptFeld.setLayoutParams(rezeptParams);
        ImageButton btnTagesplanAktionen = new ImageButton(this);
        btnTagesplanAktionen.setImageResource(R.drawable.ic_punkte);
        btnTagesplanAktionen.setScaleType(ImageView.ScaleType.FIT_CENTER);
        btnTagesplanAktionen.setPadding(dpZuPixel(0), dpZuPixel(0), dpZuPixel(0), dpZuPixel(0));
        TypedValue hintergrundWert = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, hintergrundWert, true);
        btnTagesplanAktionen.setBackgroundResource(hintergrundWert.resourceId);
        btnTagesplanAktionen.setImageTintList(ColorStateList.valueOf(MaterialColors.getColor(this, R.attr.colorPrimary, Color.BLACK)));
        btnTagesplanAktionen.setContentDescription(getString(R.string.alternativtext_tagesplan_aktion));
        LinearLayout.LayoutParams aktionsParameter = new LinearLayout.LayoutParams(dpZuPixel(48), dpZuPixel(52));
        aktionsParameter.setMargins(dpZuPixel(0), 0, 0, 0);
        btnTagesplanAktionen.setLayoutParams(aktionsParameter);
        btnTagesplanAktionen.setOnClickListener(v -> {
            if (tagesplanAktionsPopup != null && tagesplanAktionsPopup.isShowing()) {
                tagesplanAktionsPopup.dismiss();
            }
            zeigeTagesplanAktionsmenue(v, tagesEintrag);
        });
        zeile.addView(tagAnsicht);
        zeile.addView(rezeptFeld);
        zeile.addView(btnTagesplanAktionen);
        layoutTagesEintraege.addView(zeile);
        tagesEintraege.add(tagesEintrag);
    }

    // Zeigt das Aktionsmenü für einen einzelnen Tagesplan-Eintrag an
    private void zeigeTagesplanAktionsmenue(View anker, TagesEintrag tagesEintrag) {
        View popupView = LayoutInflater.from(this).inflate(R.layout.popup_tagesplan_aktionen, null, false);
        PopupWindow popupWindow = new PopupWindow(popupView, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popupWindow.setBackgroundDrawable(getDrawable(R.drawable.bg_popup_aktionen));
        popupWindow.setOutsideTouchable(true);
        popupWindow.setTouchable(true);
        float dichte = getResources().getDisplayMetrics().density;
        popupWindow.setElevation(8 * dichte);
        popupWindow.setOnDismissListener(() -> {
            if (tagesplanAktionsPopup == popupWindow) {
                tagesplanAktionsPopup = null;
            }
        });
        View neuerVorschlag = popupView.findViewById(R.id.zeileNeuerVorschlag);
        neuerVorschlag.setOnClickListener(v -> {
            popupWindow.dismiss();
            zielDatumVorschlagsGenerierung = tagesEintrag.datum;
            vorschlagsDialogOeffnen();
        });
        View portionenAnpassen = popupView.findViewById(R.id.zeilePortionenAnpassen);
        portionenAnpassen.setOnClickListener(v -> {
            popupWindow.dismiss();
            portionsDialogOeffnen(tagesEintrag);
        });
        tagesplanAktionsPopup = popupWindow;
        popupWindow.showAsDropDown(anker, 0, 0, Gravity.END);
    }

    // Passende Rezepte und freie Einträge für den aktuell bearbeiteten Abschnitt suchen
    private void rezeptVorschlaegeAbrufen(TagesEintrag tagesEintrag) {
        String gesamterText = tagesEintrag.eingabe.getText().toString();
        int cursorPosition = tagesEintrag.eingabe.getSelectionStart();
        int[] bereich = tokenBereichErmitteln(gesamterText, cursorPosition);
        Log.d("MINDFEAT_AUTOCOMPLETE",
                "SUCHE | Text: [" + gesamterText + "]"
                        + " | Cursor: " + cursorPosition
                        + " | Start: " + bereich[0]
                        + " | Ende: " + bereich[1]
                        + " | Token: ["
                        + gesamterText.substring(bereich[0], bereich[1]).trim()
                        + "]");
        tagesEintrag.vorschlagStart = bereich[0];
        tagesEintrag.vorschlagEnde = bereich[1];
        String suchtext = gesamterText.substring(bereich[0], bereich[1]).trim();
        if (suchtext.isEmpty()) {
            tagesEintrag.suchAnfrage++;
            tagesEintrag.vorschlaege.clear();
            tagesEintrag.adapter.clear();
            tagesEintrag.eingabe.dismissDropDown();
            return;
        }
        int startPosition = bereich[0];
        int endPosition = bereich[1];
        long anfrageNummer = ++tagesEintrag.suchAnfrage;
        essensplanController.essensplanEintraegeAbrufen(suchtext, new EssensplanController.Callback<>() {
                    @Override
                    public void beiErfolg(List<Rezept> rezepte) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (anfrageNummer != tagesEintrag.suchAnfrage) {
                            return;
                        }
                        String aktuellerText = tagesEintrag.eingabe.getText().toString();
                        int aktuellerCursor = tagesEintrag.eingabe.getSelectionStart();
                        int[] aktuellerBereich = tokenBereichErmitteln(aktuellerText, aktuellerCursor);
                        String aktuellerSuchtext = aktuellerText.substring(aktuellerBereich[0], aktuellerBereich[1]).trim();
                        if (!aktuellerSuchtext.equals(suchtext) || aktuellerBereich[0] != startPosition || aktuellerBereich[1] != endPosition) {
                            return;
                        }
                        tagesEintrag.vorschlaege.clear();
                        tagesEintrag.vorschlaege.addAll(rezepte);
                        tagesEintrag.adapter.clear();
                        for (Rezept rezept : rezepte) {
                            tagesEintrag.adapter.add(rezept.getTitel());
                        }
                        tagesEintrag.adapter.notifyDataSetChanged();
                        if (rezepte.isEmpty()) {
                            tagesEintrag.eingabe.dismissDropDown();
                        } else if (tagesEintrag.eingabe.hasFocus()) {
                            tagesEintrag.eingabe.showDropDown();
                        }
                    }
                    @Override
                    public void beiFehler(Exception exception) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(EssensplanErstellenActivity.this, "Die Rezeptvorschläge konnten nicht geladen werden.", Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    // Hilfsmethode: ermittelt den Textbereich zwischen den Kommas an der Cursorposition
    private int[] tokenBereichErmitteln(String text, int cursorPosition) {
        if (text == null) {
            return new int[]{0, 0};
        }
        if (cursorPosition < 0) {
            cursorPosition = text.length();
        }
        cursorPosition = Math.min(cursorPosition, text.length());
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

    private TextView erstelleTagText(String kuerzel) {
        TextView tagText = new TextView(this);
        tagText.setText(kuerzel);
        tagText.setTextAppearance(R.style.TextAppearance_Mindfeat_DetailNummer);
        tagText.setGravity(Gravity.CENTER);
        tagText.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return tagText;
    }

    private int dpZuPixel(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density + 0.5f);
    }

    // Berücksichtigung der Systemleisten bei Edge-to-Edge
    private void fenstereinschuebeEinrichten() {
        View root = findViewById(R.id.essensplanErstellen);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    // Hilfsmethode: Schlüssel für die Portionsangabe
    private String portionsSchluessel(LocalDate datum, String titel) {
        return datum.toString() + "#" + titel.trim();
    }

    // Essensplan einschließlich aller ausgewählten Mahlzeiten speichern
    private void essensplanSpeichern() {
        if (startDatum == null || endDatum == null) {
            Toast.makeText(this, "Bitte wähle einen gültigen Zeitraum aus.", Toast.LENGTH_SHORT).show();
            return;
        }
        List<EssensplanVermittler.EintragAngabe> eintraege = new ArrayList<>();
        for (TagesEintrag tagesEintrag : tagesEintraege) {
            String eingabe = tagesEintrag.eingabe.getText().toString();
            String[] titel = eingabe.split(",");
            for (String einzelnerTitel : titel) {
                String bereinigterTitel = einzelnerTitel.trim();
                if (bereinigterTitel.isEmpty()) {
                    continue;
                }
                String schluessel = portionsSchluessel(tagesEintrag.datum, bereinigterTitel);
                Integer portionen = portionswerte.get(schluessel);
                eintraege.add(new EssensplanVermittler.EintragAngabe(tagesEintrag.datum.toString(), null, bereinigterTitel, portionen));
            }
        }
        Essensplan essensplan = new Essensplan(startDatum.toString(), endDatum.toString(), 1);
        if (bearbeitungsmodus) {
            essensplan.setId(essensplanId);
        }
        View speichernButton = findViewById(R.id.btnEssensplanSpeichern);
        speichernButton.setEnabled(false);
        if (bearbeitungsmodus) {
            essensplanController.bearbeitenMitEintraegen(essensplan, eintraege, new EssensplanController.Callback<>() {
                        @Override
                        public void beiErfolg(Void ergebnis) {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            einkaufslisteNachPlanSpeichern(essensplanId, speichernButton, "Essensplan und Einkaufsliste wurden aktualisiert.");
                        }
                        @Override
                        public void beiFehler(Exception exception) {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            speichernButton.setEnabled(true);
                            Toast.makeText(EssensplanErstellenActivity.this, "Der Essensplan konnte nicht aktualisiert werden: " + exception.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    }
            );
        } else {
            essensplanController.anlegenMitEintraegen(essensplan, eintraege, new EssensplanController.Callback<>() {
                        @Override
                        public void beiErfolg(Long neueEssensplanId) {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            einkaufslisteNachPlanSpeichern(neueEssensplanId.intValue(), speichernButton, "Essensplan gespeichert und Einkaufsliste aktualisiert.");
                        }
                        @Override
                        public void beiFehler(Exception exception) {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            speichernButton.setEnabled(true);
                            Toast.makeText(EssensplanErstellenActivity.this, "Der Essensplan konnte nicht gespeichert werden: " + exception.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    }
            );
        }
    }

    // Übernimmt die gespeicherten Zutaten automatisch in die Einkaufsliste
    private void einkaufslisteNachPlanSpeichern(int gespeicherteEssensplanId, View speichernButton, String erfolgsmeldung) {
        datenbankExecutor.execute(() -> {
            Exception fehler = null;
            try {
                einkaufslisteVermittler.ausEssensplanHinzufuegen(gespeicherteEssensplanId);
            } catch (Exception exception) {
                fehler = exception;
            }
            Exception endgueltigerFehler = fehler;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (endgueltigerFehler != null) {
                    speichernButton.setEnabled(true);
                    Toast.makeText(EssensplanErstellenActivity.this, "Der Essensplan wurde gespeichert, " + "aber die Einkaufsliste konnte nicht " + "aktualisiert werden: " + endgueltigerFehler.getMessage(), Toast.LENGTH_LONG).show();
                    return;
                }
                Toast.makeText(EssensplanErstellenActivity.this, erfolgsmeldung, Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            });
        });
    }

    // Speichert die Eingabedaten und Vorschläge eines einzelnen Tages
    private static class TagesEintrag {
        private final LocalDate datum;
        private final AutoCompleteTextView eingabe;
        private final ArrayAdapter<String> adapter;
        private final List<Rezept> vorschlaege = new ArrayList<>();
        private long suchAnfrage = 0;
        private boolean auswahlWirdUebernommen = false;
        private int vorschlagStart = 0;
        private int vorschlagEnde = 0;
        private TagesEintrag(LocalDate datum, AutoCompleteTextView eingabe, ArrayAdapter<String> adapter) {
            this.datum = datum;
            this.eingabe = eingabe;
            this.adapter = adapter;
        }
    }

    // Verwaltet die temporären Eingaben eines einzelnen Vorschlagsblocks
    private static class VorschlagsBlock {
        private final View ansicht;
        private final TextView titel;
        private final ImageButton btnEntfernen;
        private final AutoCompleteTextView kategorienEingabe;
        private final ViewGroup kategorienChips;
        private final CompoundButton cbNachhaltig;
        private final List<String> ausgewaehlteKategorien = new ArrayList<>();
        private final AutocompleteVorschlagAdapter adapter;
        private final ListPopupWindow popup;
        private boolean kategorieWirdUebernommen = false;
        private VorschlagsBlock(View ansicht, TextView titel, ImageButton btnEntfernen, AutoCompleteTextView kategorienEingabe, ViewGroup kategorienChips, CompoundButton cbNachhaltig, AutocompleteVorschlagAdapter adapter, ListPopupWindow popup) {
            this.ansicht = ansicht;
            this.titel = titel;
            this.btnEntfernen = btnEntfernen;
            this.kategorienEingabe = kategorienEingabe;
            this.kategorienChips = kategorienChips;
            this.cbNachhaltig = cbNachhaltig;
            this.adapter = adapter;
            this.popup = popup;
        }
    }

    // Zeigt das Aktionsmenü des Essensplans an
    private void zeigeEssensplanAktionsmenue(View anker) {
        View popupView = LayoutInflater.from(this).inflate(R.layout.popup_essensplan_aktionen, null, false);
        PopupWindow popupWindow = new PopupWindow(popupView, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popupWindow.setBackgroundDrawable(getDrawable(R.drawable.bg_popup_aktionen));
        popupWindow.setOutsideTouchable(true);
        popupWindow.setTouchable(true);
        float dichte = getResources().getDisplayMetrics().density;
        popupWindow.setElevation(8 * dichte);
        popupWindow.setOnDismissListener(() -> essensplanAktionsPopup = null);
        View vorschlagGenerieren = popupView.findViewById(R.id.zeileVorschlagGenerieren);
        vorschlagGenerieren.setOnClickListener(v -> {
            popupWindow.dismiss();
            zielDatumVorschlagsGenerierung = null;
            vorschlagsDialogOeffnen();
        });
        essensplanAktionsPopup = popupWindow;
        popupWindow.showAsDropDown(anker, 0, 0, Gravity.END);
    }

    // Verknüpft den Vorschlagsdialog und initialisiert den festen ersten Rezeptblock
    private void vorschlagsDialogAnsichtenInitialisieren() {
        View dialog = findViewById(R.id.layoutVorschlaegeDialog);
        layoutVorschlagsBloecke = dialog.findViewById(R.id.layoutVorschlagsBloecke);
        layoutVorschlagsBloecke.setClipChildren(false);
        layoutVorschlagsBloecke.setClipToPadding(false);
        View ersterBlock = layoutVorschlagsBloecke.getChildAt(0);
        if (ersterBlock != null) {
            vorschlagsBlockEinrichten(ersterBlock, false);
        }
        dialog.findViewById(R.id.btnVorschlagsKriteriumHinzufuegen).setOnClickListener(v -> vorschlagsBlockHinzufuegen());
        dialog.findViewById(R.id.btnAbbrechen).setOnClickListener(v -> vorschlagsDialogSchliessen());
        dialog.findViewById(R.id.btnErstellen).setOnClickListener(v -> vorschlaegeGenerieren());
    }

    // Liest die Kriterien aus und generiert Vorschläge für den gesamten Zeitraum oder einen einzelnen Tag
    private void vorschlaegeGenerieren() {
        LocalDate zielDatum = zielDatumVorschlagsGenerierung;
        if (tagesEintraege.isEmpty()) {
            Toast.makeText(this, "Es sind keine Tage für die Vorschlagsgenerierung vorhanden.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (zielDatum == null && (startDatum == null || endDatum == null)) {
            Toast.makeText(this, "Bitte wähle zuerst einen gültigen Zeitraum aus.", Toast.LENGTH_SHORT).show();
            return;
        }
        int zielTagIndex = -1;
        if (zielDatum != null) {
            for (int i = 0; i < tagesEintraege.size(); i++) {
                if (tagesEintraege.get(i).datum.equals(zielDatum)) {
                    zielTagIndex = i;
                    break;
                }
            }
            if (zielTagIndex == -1) {
                Toast.makeText(this, "Der ausgewählte Tag konnte nicht gefunden werden.", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        final int zielTagIndexFuerCallback = zielTagIndex;
        if (vorschlagsBloecke.isEmpty()) {
            Toast.makeText(this, "Es ist kein Vorschlagsblock vorhanden.", Toast.LENGTH_SHORT).show();
            return;
        }
        List<List<Integer>> kategorienProBlock = new ArrayList<>();
        List<Boolean> nachhaltigkeitProBlock = new ArrayList<>();
        for (VorschlagsBlock block : vorschlagsBloecke) {
            List<Integer> blockKategorien = new ArrayList<>();
            for (String kategorienName : block.ausgewaehlteKategorien) {
                Integer kategorieId = kategorienIds.get(kategorienName.trim().toLowerCase(Locale.ROOT));
                if (kategorieId != null) {
                    blockKategorien.add(kategorieId);
                }
            }
            kategorienProBlock.add(blockKategorien);
            nachhaltigkeitProBlock.add(block.cbNachhaltig.isChecked());
        }
        List<List<String>> vorhandeneTitelProTag = new ArrayList<>();
        List<String> alleVorhandenenTitel = new ArrayList<>();
        for (TagesEintrag tagesEintrag : tagesEintraege) {
            List<String> vorhandeneTitel = new ArrayList<>();
            String eingabe = tagesEintrag.eingabe.getText().toString();
            if (!eingabe.trim().isEmpty()) {
                String[] titel = eingabe.split(",", -1);
                for (String einzelnerTitel : titel) {
                    String bereinigterTitel = einzelnerTitel.trim();
                    if (!bereinigterTitel.isEmpty()) {
                        vorhandeneTitel.add(bereinigterTitel);
                        alleVorhandenenTitel.add(bereinigterTitel);
                    }
                }
            }
            vorhandeneTitelProTag.add(vorhandeneTitel);
        }
        View erstellenButton = findViewById(R.id.btnErstellen);
        erstellenButton.setEnabled(false);
        EssensplanController.Callback<List<List<String>>> callback = new EssensplanController.Callback<>() {
                    @Override
                    public void beiErfolg(List<List<String>> ergebnis) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        erstellenButton.setEnabled(true);
                        int erwarteteAnzahlTage = zielDatum == null ? tagesEintraege.size() : 1;
                        if (ergebnis == null || ergebnis.size() != erwarteteAnzahlTage) {
                            Toast.makeText(EssensplanErstellenActivity.this, "Die Vorschläge konnten nicht korrekt erstellt werden.", Toast.LENGTH_LONG).show();
                            return;
                        }
                        int neueVorschlaege = 0;
                        for (int i = 0; i < ergebnis.size(); i++) {
                            int tagIndex = zielDatum == null ? i : zielTagIndexFuerCallback;
                            TagesEintrag tagesEintrag = tagesEintraege.get(tagIndex);
                            List<String> tagesTitel = ergebnis.get(i);
                            StringBuilder neuerEingabetext = new StringBuilder();
                            for (int j = 0; j < tagesTitel.size(); j++) {
                                if (j > 0) {
                                    neuerEingabetext.append(", ");
                                }
                                String titel = tagesTitel.get(j);
                                if (titel != null) {
                                    neuerEingabetext.append(titel.trim());
                                }
                            }
                            String bisherigerText = tagesEintrag.eingabe.getText().toString().trim();
                            String neuerText = neuerEingabetext.toString();
                            if (!neuerText.equals(bisherigerText)) {
                                if (!neuerText.isEmpty()) {
                                    neueVorschlaege++;
                                }
                                tagesEintrag.auswahlWirdUebernommen = true;
                                tagesEintrag.eingabe.setText(neuerText, false);
                                tagesEintrag.auswahlWirdUebernommen = false;
                            }
                        }
                        vorschlagsDialogSchliessen();
                        if (neueVorschlaege > 0) {
                            Toast.makeText(EssensplanErstellenActivity.this, "Die Rezeptvorschläge wurden in den Essensplan übernommen.", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(EssensplanErstellenActivity.this, "Es konnten keine zusätzlichen passenden Rezepte gefunden werden.", Toast.LENGTH_LONG).show();
                        }
                    }
                    @Override
                    public void beiFehler(Exception exception) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        erstellenButton.setEnabled(true);
                        Log.e("MINDFEAT_VORSCHLAEGE", "Die Rezeptvorschläge konnten nicht generiert werden.", exception);
                        Toast.makeText(EssensplanErstellenActivity.this, "Die Rezeptvorschläge konnten nicht erstellt werden.", Toast.LENGTH_LONG).show();
                    }
                };
        if (zielDatum == null) {
            essensplanController.vorschlaegeFuerZeitraumErmitteln(kategorienProBlock, nachhaltigkeitProBlock, vorhandeneTitelProTag, callback);
        } else {
            List<String> vorhandeneTitelAmZielTag = vorhandeneTitelProTag.get(zielTagIndexFuerCallback);
            essensplanController.vorschlaegeFuerTagErmitteln(kategorienProBlock, nachhaltigkeitProBlock, vorhandeneTitelAmZielTag, alleVorhandenenTitel, callback);
        }
    }

    // Lädt alle vorhandenen Kategorien einschließlich ihrer IDs
    private void vorschlagsKategorienLaden() {
        rezeptController.alleKategorienAbrufen(new RezeptController.Callback<>() {
            @Override
            public void beiErfolg(List<Kategorie> kategorien) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                vorhandeneKategorien.clear();
                kategorienIds.clear();
                if (kategorien != null) {
                    for (Kategorie kategorie : kategorien) {
                        if (kategorie == null
                                || kategorie.getName() == null
                                || kategorie.getName().trim().isEmpty()) {
                            continue;
                        }
                        String name = kategorie.getName().trim();
                        vorhandeneKategorien.add(name);
                        kategorienIds.put(name.toLowerCase(Locale.ROOT), kategorie.getId());
                    }
                }
            }
            @Override
            public void beiFehler(Exception exception) {
                Log.e("MINDFEAT_KATEGORIEN", "Die vorhandenen Kategorien konnten nicht geladen werden.", exception);
            }
        });
    }

    // Aktualisiert die Kategorie-Vorschläge für den jeweiligen Rezeptblock
    private void kategorienVorschlaegeAktualisieren(VorschlagsBlock block) {
        String suchtext = block.kategorienEingabe.getText().toString().trim();
        block.adapter.clear();
        if (suchtext.isEmpty()) {
            block.popup.dismiss();
            return;
        }
        for (String kategorie : vorhandeneKategorien) {
            boolean passtZurSuche = kategorie.toLowerCase(Locale.ROOT).contains(suchtext.toLowerCase(Locale.ROOT));
            boolean bereitsAusgewaehlt = kategorieIstAusgewaehlt(block, kategorie);
            if (passtZurSuche && !bereitsAusgewaehlt) {
                block.adapter.add(kategorie);
            }
        }
        block.adapter.notifyDataSetChanged();
        if (block.adapter.getCount() > 0 && block.kategorienEingabe.hasFocus()) {
            int feldBreite = block.kategorienEingabe.getWidth();
            if (feldBreite > 0) {
                block.popup.setWidth(feldBreite);
            }
            block.popup.show();
        } else {
            block.popup.dismiss();
        }
    }

    // Prüft die Kategorieauswahl innerhalb eines einzelnen Rezeptblocks
    private boolean kategorieIstAusgewaehlt(VorschlagsBlock block, String kategorie) {
        for (String ausgewaehlt : block.ausgewaehlteKategorien) {
            if (ausgewaehlt.equalsIgnoreCase(kategorie)) {
                return true;
            }
        }
        return false;
    }

    // Übernimmt eine Kategorie für einen bestimmten Rezeptblock
    private void kategorieAuswaehlen(VorschlagsBlock block, String kategorie) {
        if (kategorieIstAusgewaehlt(block, kategorie)) {
            return;
        }
        block.ausgewaehlteKategorien.add(kategorie);
        kategorieChipHinzufuegen(block, kategorie);
        block.kategorieWirdUebernommen = true;
        block.kategorienEingabe.setText("", false);
        block.kategorieWirdUebernommen = false;
        block.popup.dismiss();
    }

    // Erzeugt einen Kategorie-Chip im Stil der Rezeptdetailansicht
    private void kategorieChipHinzufuegen(VorschlagsBlock block, String kategorie) {
        Chip chip = new Chip(this);
        chip.setText(kategorie);
        chip.setTextAppearance(R.style.TextAppearance_Mindfeat_Body);
        int primaerFarbe = MaterialColors.getColor(this, R.attr.colorPrimary, Color.WHITE);
        int textFarbe = MaterialColors.getColor(this, R.attr.colorOnPrimary, Color.BLACK);
        chip.setChipBackgroundColor(ColorStateList.valueOf(primaerFarbe));
        chip.setTextColor(textFarbe);
        chip.setChipStrokeWidth(0f);
        chip.setChipCornerRadius(dpZuPixel(50));
        chip.setChipMinHeight(dpZuPixel(36));
        chip.setChipStartPadding(dpZuPixel(8));
        chip.setChipEndPadding(dpZuPixel(8));
        chip.setEnsureMinTouchTargetSize(false);
        chip.setCloseIconVisible(true);
        chip.setCloseIconTint(ColorStateList.valueOf(textFarbe));
        chip.setOnCloseIconClickListener(v -> {
            block.ausgewaehlteKategorien.remove(kategorie);
            block.kategorienChips.removeView(chip);
        });
        block.kategorienChips.addView(chip);
    }

    // Öffnet den Dialog zur Anpassung der Vorschläge
    private void vorschlagsDialogOeffnen() {
        View dialog = findViewById(R.id.layoutVorschlaegeDialog);
        dialog.setVisibility(View.VISIBLE);
    }

    // Schließt den Dialog und verwirft alle temporären Kriterien
    private void vorschlagsDialogSchliessen() {
        for (int i = vorschlagsBloecke.size() - 1; i > 0; i--) {
            VorschlagsBlock block = vorschlagsBloecke.get(i);
            block.popup.dismiss();
            layoutVorschlagsBloecke.removeView(block.ansicht);
            vorschlagsBloecke.remove(i);
        }
        if (!vorschlagsBloecke.isEmpty()) {
            VorschlagsBlock ersterBlock = vorschlagsBloecke.get(0);
            ersterBlock.popup.dismiss();
            ersterBlock.kategorieWirdUebernommen = true;
            ersterBlock.kategorienEingabe.setText("", false);
            ersterBlock.kategorieWirdUebernommen = false;
            ersterBlock.ausgewaehlteKategorien.clear();
            ersterBlock.kategorienChips.removeAllViews();
            ersterBlock.cbNachhaltig.setChecked(false);
            ersterBlock.btnEntfernen.setVisibility(View.GONE);
        }
        vorschlagsBloeckeNummerieren();
        zielDatumVorschlagsGenerierung = null;
        findViewById(R.id.layoutVorschlaegeDialog).setVisibility(View.GONE);
    }

    // Richtet die Eingabeelemente und Kategorieauswahl eines Rezeptblocks ein
    private void vorschlagsBlockEinrichten(View blockAnsicht, boolean entfernbar) {
        TextView titel = blockAnsicht.findViewById(R.id.tvVorschlagsKriteriumTitel);
        ImageButton btnEntfernen = blockAnsicht.findViewById(R.id.btnVorschlagsKriteriumEntfernen);
        AutoCompleteTextView kategorienEingabe = blockAnsicht.findViewById(R.id.etVorschlagsKategorien);
        ViewGroup kategorienChips = blockAnsicht.findViewById(R.id.cgVorschlagsKategorien);
        CompoundButton cbNachhaltig = blockAnsicht.findViewById(R.id.cbNachhaltig);
        kategorienChips.setClipChildren(false);
        kategorienChips.setClipToPadding(false);
        AutocompleteVorschlagAdapter adapter = new AutocompleteVorschlagAdapter(this, new ArrayList<>());
        ListPopupWindow popup = new ListPopupWindow(this);
        popup.setAnchorView(kategorienEingabe);
        popup.setAdapter(adapter);
        popup.setModal(false);
        popup.setHeight(ListPopupWindow.WRAP_CONTENT);
        popup.setBackgroundDrawable(androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.bg_autocomplete_vorschlag));
        AutocompleteHelfer.dropdownEinrichten(kategorienEingabe);
        VorschlagsBlock block = new VorschlagsBlock(blockAnsicht, titel, btnEntfernen, kategorienEingabe, kategorienChips, cbNachhaltig, adapter, popup);
        vorschlagsBloecke.add(block);
        btnEntfernen.setVisibility(entfernbar ? View.VISIBLE : View.GONE);
        btnEntfernen.setOnClickListener(v -> vorschlagsBlockEntfernen(block));
        popup.setOnItemClickListener((parent, view, position, id) -> {
            String ausgewaehlteKategorie = adapter.getItem(position);
            if (ausgewaehlteKategorie != null) {
                kategorieAuswaehlen(block, ausgewaehlteKategorie);
            }
        });
        kategorienEingabe.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after) {
            }
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!block.kategorieWirdUebernommen) {
                    kategorienVorschlaegeAktualisieren(block);
                }
            }
            @Override
            public void afterTextChanged(Editable editable) {
            }
        });
        vorschlagsBloeckeNummerieren();
    }

    // Fügt einen weiteren Rezeptblock hinzu
    private void vorschlagsBlockHinzufuegen() {
        View neuerBlock = LayoutInflater.from(this).inflate(R.layout.vorschlagskriterium, layoutVorschlagsBloecke, false);
        layoutVorschlagsBloecke.addView(neuerBlock);
        vorschlagsBlockEinrichten(neuerBlock, true);
    }

    // Entfernt einen zusätzlichen Rezeptblock
    private void vorschlagsBlockEntfernen(VorschlagsBlock block) {
        if (vorschlagsBloecke.indexOf(block) == 0) {
            return;
        }
        block.popup.dismiss();
        layoutVorschlagsBloecke.removeView(block.ansicht);
        vorschlagsBloecke.remove(block);
        vorschlagsBloeckeNummerieren();
    }

    // Aktualisiert die Nummerierung aller Rezeptblöcke
    private void vorschlagsBloeckeNummerieren() {
        for (int i = 0; i < vorschlagsBloecke.size(); i++) {
            vorschlagsBloecke.get(i).titel.setText("Rezept " + (i + 1));
        }
    }

    // Öffnet den Portionsdialog und lädt zunächst die Standardportionen der Titel
    private void portionsDialogOeffnen(TagesEintrag tagesEintrag) {
        List<String> rezepteAmTag = new ArrayList<>();
        String[] titel = tagesEintrag.eingabe.getText().toString().split(",");
        for (String einzelnerTitel : titel) {
            String bereinigterTitel = einzelnerTitel.trim();
            if (!bereinigterTitel.isEmpty()) {
                rezepteAmTag.add(bereinigterTitel);
            }
        }
        if (rezepteAmTag.isEmpty()) {
            Toast.makeText(this, "Bitte füge zuerst einen Eintrag hinzu.", Toast.LENGTH_SHORT).show();
            return;
        }
        essensplanController.standardPortionenFuerTitelAbrufen(rezepteAmTag, new EssensplanController.Callback<>() {
                    @Override
                    public void beiErfolg(Map<String, Integer> standardwerte) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        for (String rezeptTitel : rezepteAmTag) {
                            String schluessel = portionsSchluessel(tagesEintrag.datum, rezeptTitel);
                            String normalisierterTitel = rezeptTitel.trim().toLowerCase(Locale.ROOT);
                            int standard = standardwerte.getOrDefault(normalisierterTitel, 1);
                            standardPortionen.put(schluessel, standard);
                            portionswerte.putIfAbsent(schluessel, standard);
                        }
                        portionsDialogAnzeigen(tagesEintrag, rezepteAmTag);
                    }
                    @Override
                    public void beiFehler(Exception exception) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(EssensplanErstellenActivity.this, "Die Portionsgrößen konnten nicht geladen werden.", Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }


    // Zeigt die Portionsgrößen eines Tages im MINDFEAT-Dialog an
    private void portionsDialogAnzeigen(TagesEintrag tagesEintrag, List<String> rezepteAmTag) {
        View dialog = findViewById(R.id.layoutPortionenDialog);
        LinearLayout layoutEintraege = dialog.findViewById(R.id.layoutPortionenEintraege);
        layoutEintraege.removeAllViews();
        List<EditText> portionsEingaben = new ArrayList<>();
        for (String rezeptTitel : rezepteAmTag) {
            String schluessel = portionsSchluessel(tagesEintrag.datum, rezeptTitel);
            int aktuellePortionen = portionswerte.getOrDefault(schluessel, standardPortionen.getOrDefault(schluessel, 1));
            View rezeptZeile = LayoutInflater.from(this).inflate(R.layout.portionen_eintrag, layoutEintraege, false);
            TextView rezeptName = rezeptZeile.findViewById(R.id.tvPortionenRezeptname);
            EditText portionenEingabe = rezeptZeile.findViewById(R.id.etPortionenAnzahl);
            rezeptName.setText(rezeptTitel);
            portionenEingabe.setText(String.valueOf(aktuellePortionen));
            layoutEintraege.addView(rezeptZeile);
            portionsEingaben.add(portionenEingabe);
        }
        dialog.findViewById(R.id.btnPortionenAbbrechen).setOnClickListener(v ->
                dialog.setVisibility(View.GONE));
        dialog.findViewById(R.id.btnPortionenSpeichern).setOnClickListener(v -> {
            List<Integer> neuePortionen = new ArrayList<>();
            for (EditText eingabe : portionsEingaben) {
                String wert = eingabe.getText().toString().trim();
                if (wert.isEmpty()) {
                    eingabe.setError("Bitte gib eine Anzahl an.");
                    return;
                }
                int anzahl;
                try {
                    anzahl = Integer.parseInt(wert);
                } catch (NumberFormatException exception) {
                    eingabe.setError("Ungültige Anzahl.");
                    return;
                }
                if (anzahl < 1) {
                    eingabe.setError("Mindestens 1 Portion erforderlich.");
                    return;
                }
                neuePortionen.add(anzahl);
            }
            for (int i = 0; i < rezepteAmTag.size(); i++) {
                String schluessel = portionsSchluessel(tagesEintrag.datum, rezepteAmTag.get(i));
                portionswerte.put(schluessel, neuePortionen.get(i));
            }
            dialog.setVisibility(View.GONE);
        });
        dialog.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onDestroy() {
        if (tagesplanAktionsPopup != null && tagesplanAktionsPopup.isShowing()) {
            tagesplanAktionsPopup.dismiss();
        }
        if (essensplanAktionsPopup != null && essensplanAktionsPopup.isShowing()) {
            essensplanAktionsPopup.dismiss();
        }
        for (VorschlagsBlock block : vorschlagsBloecke) {
            if (block.popup != null && block.popup.isShowing()) {
                block.popup.dismiss();
            }
        }
        if (datenbankExecutor != null) {
            datenbankExecutor.shutdown();
        }
        super.onDestroy();
    }
}
