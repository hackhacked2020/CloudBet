package com.cloudbet.trader;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;
import androidx.appcompat.widget.Toolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

// ==================== SettingsActivity ====================
public class SettingsActivity extends AppCompatActivity {
    
    private TextInputEditText etApiKey;
    private Spinner spinnerCurrency;
    private SwitchCompat switchNotifications;  // Changé de Switch à SwitchCompat
    private SwitchCompat switchDarkTheme;      // Changé de Switch à SwitchCompat
    private TextInputEditText etMaxBudget;
    private TextInputEditText etRateLimit;
    private MaterialButton btnSave;
    private MaterialButton btnReset;
    
    private SharedPreferences prefs;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.settings);
        
        prefs = getSharedPreferences("CloudBetPrefs", MODE_PRIVATE);
        
        initUI();
        setupToolbar();
        loadSettings();
        setupCurrencySpinner();
    }
    
    private void initUI() {
        etApiKey = findViewById(R.id.et_api_key);
        spinnerCurrency = findViewById(R.id.spinner_currency);
        switchNotifications = findViewById(R.id.switch_notifications);
        switchDarkTheme = findViewById(R.id.switch_dark_theme);
        etMaxBudget = findViewById(R.id.et_max_budget);
        etRateLimit = findViewById(R.id.et_rate_limit);
        btnSave = findViewById(R.id.btn_save);
        btnReset = findViewById(R.id.btn_reset);
        
        btnSave.setOnClickListener(v -> saveSettings());
        btnReset.setOnClickListener(v -> confirmReset());
        
        switchDarkTheme.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
            } else {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
            }
            // Sauvegarder immédiatement le choix du thème
            prefs.edit().putBoolean("dark_theme", isChecked).apply();
        });
    }
    
    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Paramètres");
        }
    }
    
    private void setupCurrencySpinner() {
        String[] currencies = {"SHIB", "USDT", "BTC", "ETH"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, 
            android.R.layout.simple_spinner_item, currencies);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCurrency.setAdapter(adapter);
    }
    
    private void loadSettings() {
        String apiKey = prefs.getString("api_key", "");
        String currency = prefs.getString("currency", "SHIB");
        boolean notifications = prefs.getBoolean("notifications_enabled", true);
        boolean darkTheme = prefs.getBoolean("dark_theme", false);
        String maxBudget = prefs.getString("max_budget", "30");
        String rateLimit = prefs.getString("rate_limit", "2");
        
        etApiKey.setText(apiKey);
        switchNotifications.setChecked(notifications);
        switchDarkTheme.setChecked(darkTheme);
        etMaxBudget.setText(maxBudget);
        etRateLimit.setText(rateLimit);
        
        // Set spinner selection
        String[] currencies = {"SHIB", "USDT", "BTC", "ETH"};
        for (int i = 0; i < currencies.length; i++) {
            if (currencies[i].equals(currency)) {
                spinnerCurrency.setSelection(i);
                break;
            }
        }
    }
    
    private void saveSettings() {
        String apiKey = etApiKey.getText().toString().trim();
        String currency = spinnerCurrency.getSelectedItem().toString();
        boolean notifications = switchNotifications.isChecked();
        boolean darkTheme = switchDarkTheme.isChecked();
        
        String maxBudget = etMaxBudget.getText().toString().trim();
        String rateLimit = etRateLimit.getText().toString().trim();
        
        if (maxBudget.isEmpty()) maxBudget = "30";
        if (rateLimit.isEmpty()) rateLimit = "2";
        
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString("api_key", apiKey);
        editor.putString("currency", currency);
        editor.putBoolean("notifications_enabled", notifications);
        editor.putBoolean("dark_theme", darkTheme);
        editor.putString("max_budget", maxBudget);
        editor.putString("rate_limit", rateLimit);
        editor.apply();
        
        Toast.makeText(this, "Paramètres enregistrés", Toast.LENGTH_SHORT).show();
        finish();
    }
    
    private void confirmReset() {
        new AlertDialog.Builder(this)
            .setTitle("Réinitialisation")
            .setMessage("Voulez-vous vraiment réinitialiser toutes les données ?\n\nCette action supprimera :\n- La clé API\n- L'historique des paris\n- La bankroll enregistrée\n- Tous les réglages")
            .setPositiveButton("Réinitialiser", (dialog, which) -> resetAllData())
            .setNegativeButton("Annuler", null)
            .show();
    }
    
    private void resetAllData() {
        prefs.edit().clear().apply();
        
        // Reset theme to light
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        
        Toast.makeText(this, "Toutes les données ont été réinitialisées", Toast.LENGTH_LONG).show();
        finish();
    }
    
    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}