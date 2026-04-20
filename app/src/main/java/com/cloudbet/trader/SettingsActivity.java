package com.cloudbet.trader;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.FileProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

/**
 * ============================================================
 *  SettingsActivity — Unified Professional Control Center
 * ------------------------------------------------------------
 *  - Editable configuration (API, profile, preferences, limits,
 *    strategy defaults).
 *  - Data management: CSV / JSON / full backup export + share.
 *  - Danger zone: clear history, reset bankroll, full reset.
 * ============================================================
 */
public class SettingsActivity extends AppCompatActivity {

    // ---- API configuration ----
    private TextInputEditText etApiKey;
    private TextInputEditText etApiUrl;
    private Spinner spinnerCurrency;
    private MaterialButton btnTestApi;
    private MaterialButton btnPasteApi;

    // ---- Profile ----
    private TextInputEditText etUserName;
    private TextInputEditText etUserEmail;

    // ---- Preferences ----
    private SwitchCompat switchNotifications;
    private SwitchCompat switchDarkTheme;
    private SwitchCompat switchSounds;
    private SwitchCompat switchKeepAwake;
    private SwitchCompat switchConfirmBets;

    // ---- Limits & bankroll ----
    private TextInputEditText etMaxBudget;
    private TextInputEditText etRateLimit;
    private TextInputEditText etMinStake;
    private TextInputEditText etMaxStake;
    private TextInputEditText etMaxDailyLoss;

    // ---- Strategy defaults ----
    private TextInputEditText etMinOdds;
    private TextInputEditText etMaxOdds;
    private Spinner spinnerDefaultStrategy;
    private TextInputEditText etAutoInterval;
    private SwitchCompat switchMultiBet;

    // ---- Summary card ----
    private TextView tvAccountStatus;
    private View statusDot;
    private TextView tvSummaryBets;
    private TextView tvSummaryCurrency;
    private TextView tvSummaryVersion;

    // ---- Data management ----
    private MaterialButton btnExportCsv;
    private MaterialButton btnExportJson;
    private MaterialButton btnExportBackup;
    private MaterialButton btnShareStats;
    private TextView tvExportPath;
    private TextView tvLastExport;

    // ---- Danger zone ----
    private MaterialButton btnClearHistory;
    private MaterialButton btnResetBankroll;
    private MaterialButton btnReset;

    // ---- Save ----
    private ExtendedFloatingActionButton btnSave;

    // ---- Data ----
    private SharedPreferences prefs;
    private static final String PREFS = "CloudBetPrefs";
    private static final String[] CURRENCIES = {"SHIB", "USDT", "BTC", "ETH", "USDC", "DOGE"};
    private static final String[] STRATEGIES = {
            "Conservative", "Modérée", "Agressive", "Value", "Contradiction"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.settings);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        bindViews();
        setupToolbar();
        setupSpinners();
        loadSettings();
        updateSummary();
        wireActions();
    }

    // ------------------------------------------------------------------
    //  VIEW BINDING
    // ------------------------------------------------------------------
    private void bindViews() {
        // API
        etApiKey = findViewById(R.id.et_api_key);
        etApiUrl = findViewById(R.id.et_api_url);
        spinnerCurrency = findViewById(R.id.spinner_currency);
        btnTestApi = findViewById(R.id.btn_test_api);
        btnPasteApi = findViewById(R.id.btn_paste_api);

        // Profile
        etUserName = findViewById(R.id.et_user_name);
        etUserEmail = findViewById(R.id.et_user_email);

        // Preferences
        switchNotifications = findViewById(R.id.switch_notifications);
        switchDarkTheme = findViewById(R.id.switch_dark_theme);
        switchSounds = findViewById(R.id.switch_sounds);
        switchKeepAwake = findViewById(R.id.switch_keep_awake);
        switchConfirmBets = findViewById(R.id.switch_confirm_bets);

        // Limits
        etMaxBudget = findViewById(R.id.et_max_budget);
        etRateLimit = findViewById(R.id.et_rate_limit);
        etMinStake = findViewById(R.id.et_min_stake);
        etMaxStake = findViewById(R.id.et_max_stake);
        etMaxDailyLoss = findViewById(R.id.et_max_daily_loss);

        // Strategy
        etMinOdds = findViewById(R.id.et_min_odds);
        etMaxOdds = findViewById(R.id.et_max_odds);
        spinnerDefaultStrategy = findViewById(R.id.spinner_default_strategy);
        etAutoInterval = findViewById(R.id.et_auto_interval);
        switchMultiBet = findViewById(R.id.switch_multi_bet);

        // Summary
        tvAccountStatus = findViewById(R.id.tv_account_status);
        statusDot = findViewById(R.id.status_dot);
        tvSummaryBets = findViewById(R.id.tv_summary_bets);
        tvSummaryCurrency = findViewById(R.id.tv_summary_currency);
        tvSummaryVersion = findViewById(R.id.tv_summary_version);

        // Data management
        btnExportCsv = findViewById(R.id.btn_export_csv);
        btnExportJson = findViewById(R.id.btn_export_json);
        btnExportBackup = findViewById(R.id.btn_export_backup);
        btnShareStats = findViewById(R.id.btn_share_stats);
        tvExportPath = findViewById(R.id.tv_export_path);
        tvLastExport = findViewById(R.id.tv_last_export);

        // Danger zone
        btnClearHistory = findViewById(R.id.btn_clear_history);
        btnResetBankroll = findViewById(R.id.btn_reset_bankroll);
        btnReset = findViewById(R.id.btn_reset);

        // Save
        btnSave = findViewById(R.id.btn_save);
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Paramètres");
        }
    }

    private void setupSpinners() {
        ArrayAdapter<String> currencyAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, CURRENCIES);
        currencyAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCurrency.setAdapter(currencyAdapter);

        ArrayAdapter<String> strategyAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, STRATEGIES);
        strategyAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerDefaultStrategy.setAdapter(strategyAdapter);
    }

    // ------------------------------------------------------------------
    //  LOAD / SAVE
    // ------------------------------------------------------------------
    private void loadSettings() {
        // API
        etApiKey.setText(prefs.getString("api_key", ""));
        etApiUrl.setText(prefs.getString("api_url", ""));
        selectSpinner(spinnerCurrency, CURRENCIES, prefs.getString("currency", "SHIB"));

        // Profile
        etUserName.setText(prefs.getString("user_name", ""));
        etUserEmail.setText(prefs.getString("user_email", ""));

        // Preferences
        switchNotifications.setChecked(prefs.getBoolean("notifications_enabled", true));
        switchDarkTheme.setChecked(prefs.getBoolean("dark_theme", false));
        switchSounds.setChecked(prefs.getBoolean("sounds_enabled", true));
        switchKeepAwake.setChecked(prefs.getBoolean("keep_awake", true));
        switchConfirmBets.setChecked(prefs.getBoolean("confirm_bets", true));

        // Limits
        etMaxBudget.setText(prefs.getString("max_budget", "30"));
        etRateLimit.setText(prefs.getString("rate_limit", "2"));
        etMinStake.setText(prefs.getString("min_stake", "15215"));
        etMaxStake.setText(prefs.getString("max_stake", "1000000"));
        etMaxDailyLoss.setText(prefs.getString("max_daily_loss", "10"));

        // Strategy
        etMinOdds.setText(prefs.getString("min_odds", "1.50"));
        etMaxOdds.setText(prefs.getString("max_odds", "3.50"));
        selectSpinner(spinnerDefaultStrategy, STRATEGIES,
                prefs.getString("default_strategy", "Modérée"));
        etAutoInterval.setText(prefs.getString("auto_interval", "30"));
        switchMultiBet.setChecked(prefs.getBoolean("multi_bet", true));

        // Export path display
        String exportDir = getExportDirectory().getAbsolutePath();
        tvExportPath.setText("Dossier : " + exportDir);
        long lastExport = prefs.getLong("last_export_ts", 0L);
        if (lastExport > 0) {
            String date = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
                    .format(new Date(lastExport));
            tvLastExport.setText("Dernier export : " + date);
        }
    }

    private void saveSettings() {
        SharedPreferences.Editor editor = prefs.edit();

        // API
        editor.putString("api_key", textOf(etApiKey));
        editor.putString("api_url", textOf(etApiUrl));
        editor.putString("currency", (String) spinnerCurrency.getSelectedItem());

        // Profile
        editor.putString("user_name", textOf(etUserName));
        editor.putString("user_email", textOf(etUserEmail));

        // Preferences
        editor.putBoolean("notifications_enabled", switchNotifications.isChecked());
        editor.putBoolean("dark_theme", switchDarkTheme.isChecked());
        editor.putBoolean("sounds_enabled", switchSounds.isChecked());
        editor.putBoolean("keep_awake", switchKeepAwake.isChecked());
        editor.putBoolean("confirm_bets", switchConfirmBets.isChecked());

        // Limits (with defaults)
        editor.putString("max_budget", defaultIfEmpty(etMaxBudget, "30"));
        editor.putString("rate_limit", defaultIfEmpty(etRateLimit, "2"));
        editor.putString("min_stake", defaultIfEmpty(etMinStake, "15215"));
        editor.putString("max_stake", defaultIfEmpty(etMaxStake, "1000000"));
        editor.putString("max_daily_loss", defaultIfEmpty(etMaxDailyLoss, "10"));

        // Strategy
        editor.putString("min_odds", defaultIfEmpty(etMinOdds, "1.50"));
        editor.putString("max_odds", defaultIfEmpty(etMaxOdds, "3.50"));
        editor.putString("default_strategy", (String) spinnerDefaultStrategy.getSelectedItem());
        editor.putString("auto_interval", defaultIfEmpty(etAutoInterval, "30"));
        editor.putBoolean("multi_bet", switchMultiBet.isChecked());

        editor.apply();

        updateSummary();
        Snackbar.make(btnSave, "Paramètres enregistrés ✓", Snackbar.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------------------
    //  UI WIRING
    // ------------------------------------------------------------------
    private void wireActions() {
        btnSave.setOnClickListener(v -> saveSettings());

        // Dark theme toggle — apply immediately
        switchDarkTheme.setOnCheckedChangeListener((btn, isChecked) -> {
            AppCompatDelegate.setDefaultNightMode(
                    isChecked ? AppCompatDelegate.MODE_NIGHT_YES
                              : AppCompatDelegate.MODE_NIGHT_NO);
            prefs.edit().putBoolean("dark_theme", isChecked).apply();
        });

        btnTestApi.setOnClickListener(v -> testApiKey());
        btnPasteApi.setOnClickListener(v -> pasteApiKey());

        btnExportCsv.setOnClickListener(v -> exportHistoryCsv());
        btnExportJson.setOnClickListener(v -> exportHistoryJson());
        btnExportBackup.setOnClickListener(v -> exportFullBackup());
        btnShareStats.setOnClickListener(v -> shareSummary());

        btnClearHistory.setOnClickListener(v -> confirmClearHistory());
        btnResetBankroll.setOnClickListener(v -> confirmResetBankroll());
        btnReset.setOnClickListener(v -> confirmReset());
    }

    // ------------------------------------------------------------------
    //  SUMMARY CARD
    // ------------------------------------------------------------------
    private void updateSummary() {
        String apiKey = prefs.getString("api_key", "");
        String currency = prefs.getString("currency", "SHIB");

        tvSummaryCurrency.setText(currency);
        tvSummaryVersion.setText("v1.0");

        int bets = 0;
        try {
            JSONArray arr = new JSONArray(prefs.getString("bets_history", "[]"));
            bets = arr.length();
        } catch (Exception ignored) {}
        tvSummaryBets.setText(String.valueOf(bets));

        if (apiKey.isEmpty()) {
            tvAccountStatus.setText("Clé API non configurée");
            statusDot.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(getColor(R.color.warning)));
        } else {
            String masked = apiKey.length() > 6
                    ? apiKey.substring(0, 3) + "••••" + apiKey.substring(apiKey.length() - 3)
                    : "••••••";
            tvAccountStatus.setText("Connecté · " + masked);
            statusDot.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(getColor(R.color.success)));
        }
    }

    // ------------------------------------------------------------------
    //  API HELPERS
    // ------------------------------------------------------------------
    private void testApiKey() {
        String key = textOf(etApiKey);
        if (key.isEmpty()) {
            Snackbar.make(btnSave, "Entrez une clé API à tester", Snackbar.LENGTH_SHORT).show();
            return;
        }
        // We don't touch CloudBetAPI.java — do a lightweight format validation only.
        if (key.length() < 20) {
            Snackbar.make(btnSave, "⚠ Clé trop courte (min 20 car.)", Snackbar.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Clé API")
                .setMessage("Format valide ✓\n\nLongueur : " + key.length() + " caractères\n"
                        + "La validation finale se fera lors du premier appel API.")
                .setPositiveButton("OK", null)
                .show();
    }

    private void pasteApiKey() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null
                && cm.getPrimaryClip().getItemCount() > 0) {
            CharSequence text = cm.getPrimaryClip().getItemAt(0).getText();
            if (text != null && text.length() > 0) {
                etApiKey.setText(text.toString().trim());
                Snackbar.make(btnSave, "Clé collée depuis le presse-papier",
                        Snackbar.LENGTH_SHORT).show();
                return;
            }
        }
        Snackbar.make(btnSave, "Presse-papier vide", Snackbar.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------------------
    //  EXPORT : CSV
    // ------------------------------------------------------------------
    private void exportHistoryCsv() {
        try {
            JSONArray bets = new JSONArray(prefs.getString("bets_history", "[]"));
            if (bets.length() == 0) {
                Snackbar.make(btnSave, "Aucun pari à exporter", Snackbar.LENGTH_SHORT).show();
                return;
            }

            StringBuilder sb = new StringBuilder();
            sb.append("Date;Event;Market;Odds;Stake;Currency;Status;Profit\n");

            String currency = prefs.getString("currency", "SHIB");
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);

            for (int i = 0; i < bets.length(); i++) {
                JSONObject bet = bets.getJSONObject(i);
                String date = fmt.format(new Date(bet.optLong("timestamp", 0L)));
                sb.append(csv(date)).append(";")
                        .append(csv(bet.optString("event_name", ""))).append(";")
                        .append(csv(bet.optString("market_url", ""))).append(";")
                        .append(bet.optDouble("odds", 0)).append(";")
                        .append(bet.optLong("stake", 0)).append(";")
                        .append(currency).append(";")
                        .append(csv(bet.optString("status", ""))).append(";")
                        .append(bet.optDouble("profit", 0)).append("\n");
            }

            File out = writeExportFile("bets_" + timestamp() + ".csv", sb.toString());
            onExportDone(out, "text/csv");
        } catch (Exception e) {
            showError("Erreur export CSV : " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    //  EXPORT : JSON (history only)
    // ------------------------------------------------------------------
    private void exportHistoryJson() {
        try {
            String history = prefs.getString("bets_history", "[]");
            // Re-indent for readability.
            String pretty = new JSONArray(history).toString(2);
            File out = writeExportFile("bets_" + timestamp() + ".json", pretty);
            onExportDone(out, "application/json");
        } catch (Exception e) {
            showError("Erreur export JSON : " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    //  EXPORT : FULL BACKUP (every preference + history)
    // ------------------------------------------------------------------
    private void exportFullBackup() {
        try {
            JSONObject root = new JSONObject();
            root.put("app", "CloudBet Trader");
            root.put("version", "1.0");
            root.put("exported_at", new SimpleDateFormat(
                    "yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(new Date()));

            JSONObject settings = new JSONObject();
            Map<String, ?> all = prefs.getAll();
            for (Map.Entry<String, ?> e : all.entrySet()) {
                // Mask the API key in backups.
                if ("api_key".equals(e.getKey())) {
                    String k = String.valueOf(e.getValue());
                    settings.put(e.getKey(),
                            k.isEmpty() ? "" : ("***MASKED***(len=" + k.length() + ")"));
                } else if ("bets_history".equals(e.getKey())) {
                    settings.put(e.getKey(), new JSONArray(String.valueOf(e.getValue())));
                } else {
                    settings.put(e.getKey(), e.getValue());
                }
            }
            root.put("settings", settings);

            File out = writeExportFile("backup_" + timestamp() + ".json", root.toString(2));
            onExportDone(out, "application/json");
        } catch (Exception e) {
            showError("Erreur sauvegarde : " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    //  SHARE SUMMARY
    // ------------------------------------------------------------------
    private void shareSummary() {
        try {
            JSONArray bets = new JSONArray(prefs.getString("bets_history", "[]"));
            int total = bets.length();
            int accepted = 0;
            double totalStake = 0;
            double avgOdds = 0;
            for (int i = 0; i < total; i++) {
                JSONObject b = bets.getJSONObject(i);
                if ("ACCEPTED".equals(b.optString("status"))
                        || "PLACED".equals(b.optString("status"))) accepted++;
                totalStake += b.optLong("stake", 0);
                avgOdds += b.optDouble("odds", 0);
            }
            if (total > 0) avgOdds /= total;

            String currency = prefs.getString("currency", "SHIB");
            String text = "📊 CloudBet Trader — Résumé\n\n"
                    + "• Paris totaux : " + total + "\n"
                    + "• Paris acceptés : " + accepted + "\n"
                    + "• Cote moyenne : " + String.format(Locale.US, "%.2f", avgOdds) + "\n"
                    + "• Mise totale : " + String.format(Locale.US, "%.0f %s", totalStake, currency) + "\n"
                    + "• Devise : " + currency + "\n";

            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_SUBJECT, "CloudBet Trader — Résumé");
            share.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(share, "Partager le résumé"));
        } catch (Exception e) {
            showError("Impossible de partager : " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    //  DANGER ZONE
    // ------------------------------------------------------------------
    private void confirmClearHistory() {
        new AlertDialog.Builder(this)
                .setTitle("Effacer l'historique")
                .setMessage("Voulez-vous vraiment effacer tout l'historique des paris ?\n\n"
                        + "Cette action est irréversible.")
                .setPositiveButton("Effacer", (d, w) -> {
                    prefs.edit().putString("bets_history", "[]").apply();
                    updateSummary();
                    Snackbar.make(btnSave, "Historique effacé", Snackbar.LENGTH_SHORT).show();
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void confirmResetBankroll() {
        new AlertDialog.Builder(this)
                .setTitle("Réinitialiser la bankroll")
                .setMessage("Réinitialiser les données de bankroll du jour ?\n\n"
                        + "Vos paris restent conservés.")
                .setPositiveButton("Réinitialiser", (d, w) -> {
                    SharedPreferences.Editor ed = prefs.edit();
                    for (String k : prefs.getAll().keySet()) {
                        if (k.startsWith("initial_bankroll_")) ed.remove(k);
                    }
                    ed.apply();
                    Snackbar.make(btnSave, "Bankroll réinitialisée", Snackbar.LENGTH_SHORT).show();
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void confirmReset() {
        new AlertDialog.Builder(this)
                .setTitle("Tout réinitialiser")
                .setMessage("Cette action supprimera :\n\n"
                        + "• La clé API\n"
                        + "• L'historique des paris\n"
                        + "• La bankroll enregistrée\n"
                        + "• Tous les réglages\n\n"
                        + "Voulez-vous continuer ?")
                .setPositiveButton("Réinitialiser", (d, w) -> resetAllData())
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void resetAllData() {
        prefs.edit().clear().apply();
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        Toast.makeText(this, "Toutes les données ont été réinitialisées",
                Toast.LENGTH_LONG).show();
        loadSettings();
        updateSummary();
    }

    // ------------------------------------------------------------------
    //  EXPORT I/O UTILITIES
    // ------------------------------------------------------------------
    private File getExportDirectory() {
        File dir;
        try {
            dir = new File(getExternalFilesDir(null), "exports");
        } catch (Throwable t) {
            dir = new File(getFilesDir(), "exports");
        }
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private File writeExportFile(String filename, String content) {
        File dir = getExportDirectory();
        File file = new File(dir, filename);
        FileUtil.writeFile(file.getAbsolutePath(), content);
        return file;
    }

    private void onExportDone(File file, String mime) {
        prefs.edit().putLong("last_export_ts", System.currentTimeMillis()).apply();
        String date = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
                .format(new Date());
        tvLastExport.setText("Dernier export : " + date);

        View.OnClickListener openAction = v -> openExport(file, mime);
        Snackbar.make(btnSave, "Exporté : " + file.getName(), Snackbar.LENGTH_LONG)
                .setAction("Ouvrir", openAction)
                .show();
    }

    private void openExport(File file, String mime) {
        try {
            Uri uri;
            try {
                uri = FileProvider.getUriForFile(this,
                        getPackageName() + ".fileprovider", file);
            } catch (Throwable t) {
                uri = Uri.fromFile(file);
            }
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType(mime);
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Partager l'export"));
        } catch (Exception e) {
            showError("Ouverture impossible : " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    //  MINOR UTILITIES
    // ------------------------------------------------------------------
    private static String textOf(TextInputEditText v) {
        return v.getText() == null ? "" : v.getText().toString().trim();
    }

    private static String defaultIfEmpty(TextInputEditText v, String def) {
        String s = textOf(v);
        return s.isEmpty() ? def : s;
    }

    private static void selectSpinner(Spinner spinner, String[] values, String value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equalsIgnoreCase(value)) {
                spinner.setSelection(i);
                return;
            }
        }
    }

    private static String timestamp() {
        return new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
    }

    private static String csv(String s) {
        if (s == null) return "";
        String v = s.replace("\"", "\"\"").replace("\n", " ").replace(";", ",");
        return "\"" + v + "\"";
    }

    private void showError(String msg) {
        new AlertDialog.Builder(this)
                .setTitle("Erreur")
                .setMessage(msg)
                .setPositiveButton("OK", null)
                .show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
