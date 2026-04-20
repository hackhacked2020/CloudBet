package com.cloudbet.trader;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.TimeZone;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

// ==================== MainActivity2 ====================
public class MainActivity2 extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {
    
    // UI Components
    private DrawerLayout drawerLayout;
    private TextView tvBalance, tvBalanceUsd, tvRoi, tvBetsCount;
    private TextView tvInitialBankroll, tvNetProfit, tvEngaged, tvLastBet;
    private MaterialButton btnRefresh;
    
    // Betting UI Components
    private Spinner spinnerEvent, spinnerMarket, spinnerSelection;
    private TextInputEditText etStake;
    private TextView tvPotentialWin;
    private MaterialButton btnPlaceBet;
    private SwitchMaterial switchAutoBet;
    private LinearLayout autoBetSettings;
    private TextInputEditText etAutoInterval;
    private MaterialButton btnStartAuto;
    private LinearProgressIndicator autoProgress;
    private MaterialButton btnQuickBet1, btnQuickBet2, btnQuickBet3;
    
    // Data
    private SharedPreferences prefs;
    private OkHttpClient client;
    private String apiKey = "";
    private String currency = "SHIB";
    
    // Betting Lists
    private List<Event> events = new ArrayList<>();
    private List<Market> markets = new ArrayList<>();
    private List<Selection> selections = new ArrayList<>();
    private double selectedOdds = 0;
    private String selectedSelectionId = "";
    private String selectedMarketId = "";
    private String selectedEventId = "";
    
    // Auto Betting
    private AtomicBoolean isAutoBetting = new AtomicBoolean(false);
    private Handler autoBetHandler = new Handler(Looper.getMainLooper());
    private Runnable autoBetRunnable;
    
    // API Constants
    private static final String API_BASE = "https://sports-api.cloudbet.com";
    private static final int API_MIN_STAKE = 15215;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main2);
        
        // Initialize SharedPreferences
        prefs = getSharedPreferences("CloudBetPrefs", MODE_PRIVATE);
        
        // Initialize OkHttp Client
        client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build();
        
        // Load saved settings
        loadSettings();
        
        // Initialize UI
        initUI();
        
        // Check first launch
        checkFirstLaunch();
        
        // Load data
        loadDashboardData();
    }
    
    private void loadSettings() {
        apiKey = prefs.getString("api_key", "");
        currency = prefs.getString("currency", "SHIB");
    }
    
    private void initUI() {
        // Toolbar
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        
        // Drawer
        drawerLayout = findViewById(R.id.drawer_layout);
        NavigationView navigationView = findViewById(R.id.nav_view);
        navigationView.setNavigationItemSelectedListener(this);
        
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
            this, drawerLayout, toolbar, R.string.open, R.string.close);
        drawerLayout.addDrawerListener(toggle);
        toggle.syncState();
        
        // TextViews
        tvBalance = findViewById(R.id.tv_balance);
        tvBalanceUsd = findViewById(R.id.tv_balance_usd);
        tvRoi = findViewById(R.id.tv_roi);
        tvBetsCount = findViewById(R.id.tv_bets_count);
        tvInitialBankroll = findViewById(R.id.tv_initial_bankroll);
        tvNetProfit = findViewById(R.id.tv_net_profit);
        tvEngaged = findViewById(R.id.tv_engaged);
        tvLastBet = findViewById(R.id.tv_last_bet);
        
        // Button
        btnRefresh = findViewById(R.id.btn_refresh);
        btnRefresh.setOnClickListener(v -> loadDashboardData());
        
        // Betting UI Components
        spinnerEvent = findViewById(R.id.spinner_event);
        spinnerMarket = findViewById(R.id.spinner_market);
        spinnerSelection = findViewById(R.id.spinner_selection);
        etStake = findViewById(R.id.et_stake);
        tvPotentialWin = findViewById(R.id.tv_potential_win);
        btnPlaceBet = findViewById(R.id.btn_place_bet);
        switchAutoBet = findViewById(R.id.switch_auto_bet);
        autoBetSettings = findViewById(R.id.auto_bet_settings);
        etAutoInterval = findViewById(R.id.et_auto_interval);
        btnStartAuto = findViewById(R.id.btn_start_auto);
        autoProgress = findViewById(R.id.auto_progress);
        btnQuickBet1 = findViewById(R.id.btn_quick_bet_1);
        btnQuickBet2 = findViewById(R.id.btn_quick_bet_2);
        btnQuickBet3 = findViewById(R.id.btn_quick_bet_3);
        
        // Setup betting UI
        setupBettingUI();
    }
    
    private void setupBettingUI() {
        // Charger les événements
        loadEvents();
        
        // Listeners pour les spinners
        spinnerEvent.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position > 0) {
                    Event selectedEvent = events.get(position - 1);
                    selectedEventId = selectedEvent.id;
                    loadMarkets(selectedEvent.id);
                }
            }
            
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        
        spinnerMarket.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position > 0) {
                    Market selectedMarket = markets.get(position - 1);
                    selectedMarketId = selectedMarket.id;
                    loadSelections(selectedMarket.id);
                }
            }
            
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        
        spinnerSelection.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position > 0) {
                    Selection selectedSelection = selections.get(position - 1);
                    selectedSelectionId = selectedSelection.id;
                    selectedOdds = selectedSelection.odds;
                    calculatePotentialWin();
                }
            }
            
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        
        // Calculer gain potentiel quand la mise change
        etStake.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                calculatePotentialWin();
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });
        
        // Placer un pari
        btnPlaceBet.setOnClickListener(v -> placeBet());
        
        // Boutons de pari rapide
        btnQuickBet1.setOnClickListener(v -> etStake.setText("10000"));
        btnQuickBet2.setOnClickListener(v -> etStake.setText("50000"));
        btnQuickBet3.setOnClickListener(v -> etStake.setText("100000"));
        
        // Mode automatique
        switchAutoBet.setOnCheckedChangeListener((buttonView, isChecked) -> {
            autoBetSettings.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            if (!isChecked && isAutoBetting.get()) {
                stopAutoBetting();
            }
        });
        
        btnStartAuto.setOnClickListener(v -> {
            if (isAutoBetting.get()) {
                stopAutoBetting();
            } else {
                startAutoBetting();
            }
        });
    }
    
    private void calculatePotentialWin() {
        if (selectedOdds > 0) {
            String stakeStr = etStake.getText().toString();
            if (!stakeStr.isEmpty()) {
                try {
                    double stake = Double.parseDouble(stakeStr);
                    double potentialWin = stake * selectedOdds;
                    tvPotentialWin.setText(String.format(Locale.US, "%.0f %s", potentialWin, currency));
                } catch (NumberFormatException e) {
                    tvPotentialWin.setText("0 " + currency);
                }
            } else {
                tvPotentialWin.setText("0 " + currency);
            }
        }
    }
    
    private void loadEvents() {
        String url = API_BASE + "/pub/v1/events/in-play";
        
        Request request = new Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey)
            .build();
        
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    try {
                        JSONObject json = new JSONObject(jsonData);
                        JSONArray eventsArray = json.getJSONArray("events");
                        
                        events.clear();
                        List<String> eventNames = new ArrayList<>();
                        eventNames.add("Sélectionnez un événement");
                        
                        for (int i = 0; i < eventsArray.length(); i++) {
                            JSONObject eventObj = eventsArray.getJSONObject(i);
                            Event event = new Event();
                            event.id = eventObj.getString("id");
                            event.name = eventObj.getString("name");
                            events.add(event);
                            eventNames.add(event.name);
                        }
                        
                        runOnUiThread(() -> {
                            ArrayAdapter<String> adapter = new ArrayAdapter<>(MainActivity2.this, 
                                android.R.layout.simple_spinner_item, eventNames);
                            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                            spinnerEvent.setAdapter(adapter);
                        });
                    } catch (Exception e) {
                        Log.e("API", "Error parsing events", e);
                    }
                }
            }
            
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(MainActivity2.this, 
                    "Erreur chargement événements", Toast.LENGTH_SHORT).show());
            }
        });
    }
    
    private void loadMarkets(String eventId) {
        String url = API_BASE + "/pub/v1/events/" + eventId + "/markets";
        
        Request request = new Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey)
            .build();
        
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    try {
                        JSONObject json = new JSONObject(jsonData);
                        JSONArray marketsArray = json.getJSONArray("markets");
                        
                        markets.clear();
                        List<String> marketNames = new ArrayList<>();
                        marketNames.add("Sélectionnez un marché");
                        
                        for (int i = 0; i < marketsArray.length(); i++) {
                            JSONObject marketObj = marketsArray.getJSONObject(i);
                            Market market = new Market();
                            market.id = marketObj.getString("id");
                            market.name = marketObj.getString("name");
                            markets.add(market);
                            marketNames.add(market.name);
                        }
                        
                        runOnUiThread(() -> {
                            ArrayAdapter<String> adapter = new ArrayAdapter<>(MainActivity2.this, 
                                android.R.layout.simple_spinner_item, marketNames);
                            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                            spinnerMarket.setAdapter(adapter);
                        });
                    } catch (Exception e) {
                        Log.e("API", "Error parsing markets", e);
                    }
                }
            }
            
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(MainActivity2.this, 
                    "Erreur chargement marchés", Toast.LENGTH_SHORT).show());
            }
        });
    }
    
    private void loadSelections(String marketId) {
        String url = API_BASE + "/pub/v1/markets/" + marketId;
        
        Request request = new Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey)
            .build();
        
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    try {
                        JSONObject json = new JSONObject(jsonData);
                        JSONArray selectionsArray = json.getJSONArray("selections");
                        
                        selections.clear();
                        List<String> selectionNames = new ArrayList<>();
                        selectionNames.add("Sélectionnez une option");
                        
                        for (int i = 0; i < selectionsArray.length(); i++) {
                            JSONObject selectionObj = selectionsArray.getJSONObject(i);
                            Selection selection = new Selection();
                            selection.id = selectionObj.getString("id");
                            selection.name = selectionObj.getString("name");
                            selection.odds = selectionObj.getDouble("odds");
                            selections.add(selection);
                            selectionNames.add(selection.name + " (@" + selection.odds + ")");
                        }
                        
                        runOnUiThread(() -> {
                            ArrayAdapter<String> adapter = new ArrayAdapter<>(MainActivity2.this, 
                                android.R.layout.simple_spinner_item, selectionNames);
                            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                            spinnerSelection.setAdapter(adapter);
                        });
                    } catch (Exception e) {
                        Log.e("API", "Error parsing selections", e);
                    }
                }
            }
            
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(MainActivity2.this, 
                    "Erreur chargement sélections", Toast.LENGTH_SHORT).show());
            }
        });
    }
    
    private void placeBet() {
        if (selectedSelectionId.isEmpty()) {
            Toast.makeText(this, "Sélectionnez une option de pari", Toast.LENGTH_SHORT).show();
            return;
        }
        
        String stakeStr = etStake.getText().toString();
        if (stakeStr.isEmpty()) {
            Toast.makeText(this, "Entrez une mise", Toast.LENGTH_SHORT).show();
            return;
        }
        
        double stake = Double.parseDouble(stakeStr);
        if (stake < API_MIN_STAKE) {
            Toast.makeText(this, "Mise minimum: " + API_MIN_STAKE + " " + currency, Toast.LENGTH_SHORT).show();
            return;
        }
        
        // Créer la requête de pari
        JSONObject betRequest = new JSONObject();
        try {
            betRequest.put("selectionId", selectedSelectionId);
            betRequest.put("stake", stake);
            betRequest.put("currency", currency);
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        String url = API_BASE + "/pub/v1/bets/place";
        RequestBody body = RequestBody.create(
            MediaType.parse("application/json"),
            betRequest.toString()
        );
        
        Request request = new Request.Builder()
            .url(url)
            .post(body)
            .header("X-API-Key", apiKey)
            .build();
        
        btnPlaceBet.setEnabled(false);
        btnPlaceBet.setText("Placement...");
        
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                runOnUiThread(() -> {
                    btnPlaceBet.setEnabled(true);
                    btnPlaceBet.setText("Placer le pari");
                });
                
                if (response.isSuccessful()) {
                    runOnUiThread(() -> {
                        Toast.makeText(MainActivity2.this, "Pari placé avec succès!", Toast.LENGTH_SHORT).show();
                        etStake.setText("");
                        loadDashboardData(); // Rafraîchir les données
                    });
                } else {
                    runOnUiThread(() -> Toast.makeText(MainActivity2.this, 
                        "Erreur: " + response.code(), Toast.LENGTH_SHORT).show());
                }
            }
            
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    btnPlaceBet.setEnabled(true);
                    btnPlaceBet.setText("Placer le pari");
                    Toast.makeText(MainActivity2.this, "Erreur réseau", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void startAutoBetting() {
        String intervalStr = etAutoInterval.getText().toString();
        int interval = 30;
        try {
            interval = Integer.parseInt(intervalStr);
        } catch (NumberFormatException e) {}
        
        // Rendre la variable effectively final
        final int finalInterval = interval;
        
        isAutoBetting.set(true);
        btnStartAuto.setText("Arrêter");
        autoProgress.setVisibility(View.VISIBLE);
        
        autoBetRunnable = new Runnable() {
            @Override
            public void run() {
                if (isAutoBetting.get()) {
                    executeAutoBet();
                    autoBetHandler.postDelayed(this, finalInterval * 1000L);
                }
            }
        };
        autoBetHandler.post(autoBetRunnable);
    }
    
    private void stopAutoBetting() {
        isAutoBetting.set(false);
        autoBetHandler.removeCallbacks(autoBetRunnable);
        btnStartAuto.setText("Démarrer");
        autoProgress.setVisibility(View.GONE);
    }
    
    private void executeAutoBet() {
        // Implémentez votre logique de pari automatique ici
        // Par exemple, charger les événements et placer un pari basé sur des critères
        Toast.makeText(this, "Pari automatique en cours...", Toast.LENGTH_SHORT).show();
    }
    
    private void checkFirstLaunch() {
        boolean isFirstLaunch = prefs.getBoolean("first_launch", true);
        if (isFirstLaunch) {
            showApiKeyDialog();
        } else if (apiKey.isEmpty()) {
            showApiKeyDialog();
        }
    }
    
    private void showApiKeyDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Configuration API");
        builder.setMessage("Veuillez entrer votre clé API Cloudbet pour commencer");
        
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("Clé API");
        builder.setView(input);
        
        builder.setPositiveButton("Enregistrer", (dialog, which) -> {
            String key = input.getText().toString().trim();
            if (!key.isEmpty()) {
                prefs.edit().putString("api_key", key).apply();
                prefs.edit().putBoolean("first_launch", false).apply();
                apiKey = key;
                loadDashboardData();
                Toast.makeText(this, "Clé API enregistrée", Toast.LENGTH_SHORT).show();
            }
        });
        
        builder.setNegativeButton("Plus tard", (dialog, which) -> {
            if (apiKey.isEmpty()) {
                Toast.makeText(this, "Configurez la clé API dans les paramètres", Toast.LENGTH_LONG).show();
            }
        });
        
        builder.setCancelable(false);
        builder.show();
    }
    
    private void loadDashboardData() {
        if (apiKey.isEmpty()) {
            tvBalance.setText("0 " + currency);
            Toast.makeText(this, "Configurez votre clé API dans Paramètres", Toast.LENGTH_LONG).show();
            return;
        }
        
        // Load balance from API
        loadBalance();
        
        // Load local stats
        loadLocalStats();
    }
    
    private void loadBalance() {
        String url = API_BASE + "/pub/v1/account/currencies/" + currency + "/balance";
        
        Request request = new Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey)
            .build();
        
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    try {
                        JSONObject json = new JSONObject(jsonData);
                        final double balance = json.optDouble("amount", 0);
                        
                        runOnUiThread(() -> {
                            tvBalance.setText(String.format(Locale.US, "%.0f %s", balance, currency));
                            
                            // Update initial bankroll if not set
                            String initialKey = "initial_bankroll_" + getTodayDate();
                            if (!prefs.contains(initialKey)) {
                                prefs.edit().putString(initialKey, String.valueOf((long)balance)).apply();
                                tvInitialBankroll.setText(String.format("%.0f %s", balance, currency));
                            } else {
                                String saved = prefs.getString(initialKey, "0");
                                tvInitialBankroll.setText(saved + " " + currency);
                                calculateProfit(saved, balance);
                            }
                        });
                    } catch (Exception e) {
                        runOnUiThread(() -> Toast.makeText(MainActivity2.this, "Erreur parsing balance", Toast.LENGTH_SHORT).show());
                    }
                }
            }
            
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(MainActivity2.this, "Erreur réseau: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }
    
    private void calculateProfit(String initialStr, double currentBalance) {
        try {
            double initial = Double.parseDouble(initialStr);
            double profit = currentBalance - initial;
            double roi = (profit / initial) * 100;
            
            tvNetProfit.setText(String.format(Locale.US, "%.0f %s", profit, currency));
            
            if (profit >= 0) {
                tvNetProfit.setTextColor(getColor(R.color.success));
                tvRoi.setTextColor(getColor(R.color.success));
            } else {
                tvNetProfit.setTextColor(getColor(R.color.error));
                tvRoi.setTextColor(getColor(R.color.error));
            }
            
            tvRoi.setText(String.format(Locale.US, "%.1f%%", roi));
        } catch (Exception e) {
            // Handle error
        }
    }
    
    private void loadLocalStats() {
        try {
            String historyJson = prefs.getString("bets_history", "[]");
            JSONArray betsArray = new JSONArray(historyJson);
            
            int acceptedCount = 0;
            double totalStaked = 0;
            String lastBetText = "Aucun pari";
            
            for (int i = 0; i < betsArray.length(); i++) {
                JSONObject bet = betsArray.getJSONObject(i);
                if (bet.getString("status").equals("ACCEPTED")) {
                    acceptedCount++;
                    totalStaked += bet.optDouble("stake", 0);
                }
                if (i == betsArray.length() - 1) {
                    lastBetText = bet.optString("event_name", "Inconnu") + " @ " + bet.optDouble("odds", 0);
                }
            }
            
            tvBetsCount.setText(String.valueOf(acceptedCount));
            tvEngaged.setText(String.format("%.0f %s", totalStaked, currency));
            tvLastBet.setText(lastBetText);
            
        } catch (Exception e) {
            tvBetsCount.setText("0");
            tvEngaged.setText("0 " + currency);
        }
    }
    
    private String getTodayDate() {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
    }
    
    @Override
    public boolean onNavigationItemSelected(MenuItem item) {
        int id = item.getItemId();
        
        if (id == R.id.nav_dashboard) {
            // Already on dashboard
        } else if (id == R.id.nav_strategies) {
            startActivity(new Intent(this, StrategyActivity.class));
        } else if (id == R.id.nav_history) {
            startActivity(new Intent(this, HistoryActivity.class));
        } else if (id == R.id.nav_stats) {
            startActivity(new Intent(this, StatsActivity.class));
        } else if (id == R.id.nav_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
        } else if (id == R.id.nav_about) {
            showAboutDialog();
        }
        
        drawerLayout.closeDrawer(GravityCompat.START);
        return true;
    }
    
    private void showAboutDialog() {
        new AlertDialog.Builder(this)
            .setTitle("À propos")
            .setMessage("CloudBet Trader v1.0\n\nApplication de trading automatisé pour CloudBet\n\nDéveloppé avec ❤️")
            .setPositiveButton("OK", null)
            .show();
    }
    
    @Override
    public void onBackPressed() {
        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }
    
    // Classes internes
    class Event {
        String id;
        String name;
    }
    
    class Market {
        String id;
        String name;
    }
    
    class Selection {
        String id;
        String name;
        double odds;
    }
}