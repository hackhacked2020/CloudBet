package com.cloudbet.trader;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.AdapterView;
import android.widget.LinearLayout;
import androidx.core.widget.NestedScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.atomic.AtomicInteger;

public class StrategyActivity extends AppCompatActivity {
    
    private static final String TAG = "StrategyActivity";
    
    // UI Components
    private Spinner spinnerStrategy;
    private TextView tvMinOdds, tvMaxOdds;
    private MaterialButton btnExecute;
    private LinearProgressIndicator progressIndicator;
    private TextView tvProgressStatus;
    private NestedScrollView scrollLogs;
    private LinearLayout logsContainer;
    private SwipeRefreshLayout swipeRefreshLayout;
    
    // Core Components
    private CloudBetAPI api;
    private BankrollManager bankrollManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean isExecuting = false;
    
    // Strategy Parameters
    private int maxBets = 1000;
    private double currentMinOdds = 1.8;
    private double currentMaxOdds = 2.5;
    private long currentBudgetPerBet = 15215;
    private static final int RATE_LIMIT_DELAY = 500; // ms
    private ContradictionDetector contradictionDetector;
    
    // Predefined Strategies
    private final Strategy[] STRATEGIES = {
        new Strategy("Conservative", 1.3, 1.8, "Risque faible, rendement stable"),
        new Strategy("Moderate", 1.8, 2.5, "Équilibre risque/rendement"),
        new Strategy("Aggressive", 2.5, 5.0, "Risque élevé, gros gains potentiels"),
        new Strategy("Value", 2.0, 3.5, "Recherche de valeur optimale")
    };
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_strategy);
        
        initializeComponents();
        setupUI();
        loadBankrollStats();
    }
    
    private void initializeComponents() {
        api = new CloudBetAPI(this);
        bankrollManager = new BankrollManager(this);
        contradictionDetector = new ContradictionDetector(currentMinOdds, currentMaxOdds);
    }
    
    private void setupUI() {
        initViews();
        setupToolbar();
        setupSpinner();
        setupSwipeRefresh();
        setupClickListeners();
        applyTheme();
    }
    
    private void initViews() {
        spinnerStrategy = findViewById(R.id.spinner_strategy);
        tvMinOdds = findViewById(R.id.tv_min_odds);
        tvMaxOdds = findViewById(R.id.tv_max_odds);
        btnExecute = findViewById(R.id.btn_execute);
        progressIndicator = findViewById(R.id.progress_indicator);
        tvProgressStatus = findViewById(R.id.tv_progress_status);
        scrollLogs = findViewById(R.id.scroll_logs);
        logsContainer = findViewById(R.id.logs_container);
        swipeRefreshLayout = findViewById(R.id.swipe_refresh);
    }
    
    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.strategy_title);
        }
    }
    
    private void setupSpinner() {
        StrategySpinnerAdapter adapter = new StrategySpinnerAdapter(this, STRATEGIES);
        spinnerStrategy.setAdapter(adapter);
        
        spinnerStrategy.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position < STRATEGIES.length) {
                    Strategy strategy = STRATEGIES[position];
                    currentMinOdds = strategy.minOdds;
                    currentMaxOdds = strategy.maxOdds;
                    tvMinOdds.setText(String.valueOf(strategy.minOdds));
                    tvMaxOdds.setText(String.valueOf(strategy.maxOdds));
                    showStrategyInfo(strategy);
                }
            }
            
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }
    
    private void setupSwipeRefresh() {
        swipeRefreshLayout.setOnRefreshListener(this::refreshData);
        swipeRefreshLayout.setColorSchemeColors(
            ContextCompat.getColor(this, R.color.primary),
            ContextCompat.getColor(this, R.color.accent)
        );
    }
    
    private void setupClickListeners() {
        btnExecute.setOnClickListener(v -> executeStrategy());
        findViewById(R.id.btn_reset_logs).setOnClickListener(v -> clearLogs());
        findViewById(R.id.btn_export_logs).setOnClickListener(v -> exportLogs());
    }
    
    private void applyTheme() {
        getWindow().setStatusBarColor(ContextCompat.getColor(this, R.color.primary_dark));
    }
    
    private void loadBankrollStats() {
        bankrollManager.getBankrollStats(new BankrollManager.StatsCallback() {
            @Override
            public void onSuccess(int totalBets, double totalProfit, double winRate) {
                updateStatsDisplay(totalBets, totalProfit, winRate);
            }
            
            @Override
            public void onError(String error) {
                addLog("⚠️ Impossible de charger les statistiques: " + error, LogType.WARNING);
            }
        });
    }
    
    private void updateStatsDisplay(int totalBets, double totalProfit, double winRate) {
        TextView tvStats = findViewById(R.id.tv_bankroll_stats);
        if (tvStats != null) {
            String stats = String.format(Locale.getDefault(),
                "Paris: %d | Profit: %.2f SHIB | Win Rate: %.1f%%",
                totalBets, totalProfit, winRate);
            tvStats.setText(stats);
        }
    }
    
    private void showStrategyInfo(Strategy strategy) {
        Snackbar.make(findViewById(android.R.id.content), 
            strategy.description, Snackbar.LENGTH_SHORT).show();
    }
    
    private void refreshData() {
        if (!isExecuting) {
            loadBankrollStats();
            swipeRefreshLayout.setRefreshing(false);
            addLog("🔄 Données rafraîchies", LogType.INFO);
        } else {
            swipeRefreshLayout.setRefreshing(false);
            Toast.makeText(this, "Analyse en cours, veuillez patienter", Toast.LENGTH_SHORT).show();
        }
    }
    
    private void executeStrategy() {
        if (isExecuting) {
            showWarning("Analyse déjà en cours");
            return;
        }
        
        if (!api.isConfigured()) {
            showConfigurationDialog();
            return;
        }
        
        if (!validateOdds()) {
            return;
        }
        
        // Configuration du détecteur selon la stratégie
        int position = spinnerStrategy.getSelectedItemPosition();
        String strategyName = STRATEGIES[position].name;
        
        contradictionDetector.configureForStrategy(strategyName);
        
        addLog("📊 Multi-Bet " + (position != 0 ? "ACTIVÉ" : "désactivé") + " pour stratégie " + strategyName, LogType.STRATEGY);
        
        if (position != 0) {
            addLog("📊 Max paris par match: " + contradictionDetector.getMaxBetsPerMatch(), LogType.STRATEGY);
            addLog("📊 Seuil EV minimum: " + (contradictionDetector.getMinEVThreshold() * 100) + "%", LogType.STRATEGY);
        }
        
        startStrategyExecution();
    }
    
    private boolean validateOdds() {
        try {
            if (currentMinOdds >= currentMaxOdds) {
                showError("La cote minimum doit être inférieure à la cote maximum");
                return false;
            }
            
            if (currentMinOdds < 1.01) {
                showError("La cote minimum doit être supérieure à 1.01");
                return false;
            }
            
            return true;
            
        } catch (NumberFormatException e) {
            showError("Cotes invalides");
            return false;
        }
    }
    
    private void startStrategyExecution() {
        isExecuting = true;
        btnExecute.setEnabled(false);
        progressIndicator.setVisibility(View.VISIBLE);
        progressIndicator.setProgressCompat(0, true);
        tvProgressStatus.setText(R.string.analysis_starting);
        clearLogs();
        
        addLog("=== LOG DU " + new SimpleDateFormat("EEE MMM dd HH:mm:ss z yyyy", Locale.US).format(new Date()) + " ===", LogType.INFO);
        
        api.getBalance(new CloudBetAPI.BalanceCallback() {
            @Override
            public void onSuccess(double balance) {
                addLog("✅ Solde initial: " + String.format("%.8f", balance) + " SHIB", LogType.SUCCESS);
                calculateBudgetAndStart(balance);
            }
            
            @Override
            public void onError(String error) {
                handleError("Erreur récupération solde: " + error);
            }
        });
    }
    
    private void calculateBudgetAndStart(double balance) {
        currentBudgetPerBet = bankrollManager.calculateBudgetPerBet(balance, maxBets);
        int acceptedBets = bankrollManager.getAcceptedBetsCount();
        int rejectedBets = bankrollManager.getRejectedBetsCount();
        int remainingBets = maxBets - acceptedBets;
        long totalStaked = bankrollManager.getTotalStaked();
        long initialBankroll = bankrollManager.getInitialBankroll(balance);
        long availableBankroll = (long)(initialBankroll * 0.9);
        
        addLog("🔵 💰 Budget réel utilisé précédemment: " + totalStaked + " SHIB/pari", LogType.INFO);
        addLog("🎯 ═══════════════════════════════════════════════════════", LogType.STRATEGY);
        addLog("🎯   STRATÉGIE LIVE: " + getCurrentStrategyName(), LogType.STRATEGY);
        addLog("🎯   PLAGE DE COTES: " + currentMinOdds + " - " + currentMaxOdds, LogType.STRATEGY);
        addLog("🎯 ═══════════════════════════════════════════════════════", LogType.STRATEGY);
        
        // Afficher les paris déjà placés
        showPlacedBets();
        
        addLog("🔵 📋 Bankroll initiale chargée: " + initialBankroll + " SHIB", LogType.INFO);
        addLog("🔵 🏦 Bankroll INITIALE (début session): " + initialBankroll + " SHIB", LogType.INFO);
        addLog("🔵 💰 Bankroll disponible (90%): " + availableBankroll + " SHIB", LogType.INFO);
        addLog("🔵 💵 Bankroll ACTUELLE: " + String.format("%.8f", balance) + " SHIB", LogType.INFO);
        addLog("🔵 💸 Argent engagé dans les paris: " + totalStaked + " SHIB", LogType.INFO);
        addLog("🔵 💰 Budget PAR PARI: " + currentBudgetPerBet + " SHIB (fixe sur toute la session)", LogType.INFO);
        addLog("🔵 ✅ Paris ACCEPTÉS: " + acceptedBets + "/" + maxBets, LogType.INFO);
        addLog("🔵 ❌ Paris REJETÉS: " + rejectedBets, LogType.INFO);
        addLog("🔵 📊 Tentatives TOTALES: " + (acceptedBets + rejectedBets), LogType.INFO);
        addLog("🔵 🎯 Paris RESTANTS possibles: " + remainingBets, LogType.INFO);
        
        long budgetUsed = totalStaked;
        long budgetRemaining = availableBankroll - budgetUsed;
        
        addLog("🔵 💰 Budget UTILISÉ: " + budgetUsed + " SHIB", LogType.INFO);
        addLog("🔵 💰 Budget RESTANT théorique: " + budgetRemaining + " SHIB", LogType.INFO);
        
        if (remainingBets <= 0) {
            addLog("⚠️ Nombre maximum de paris acceptés déjà atteint (" + maxBets + ")", LogType.WARNING);
            finishAnalysis(0);
            return;
        }
        
        if (budgetRemaining < currentBudgetPerBet && acceptedBets < maxBets) {
            addLog("⚠️ Budget restant insuffisant pour un nouveau pari (" + budgetRemaining + " < " + currentBudgetPerBet + ")", LogType.WARNING);
            finishAnalysis(0);
            return;
        }
        
        startAnalysis(currentMinOdds, currentMaxOdds, currentBudgetPerBet, remainingBets);
    }
    
    private String getCurrentStrategyName() {
        int pos = spinnerStrategy.getSelectedItemPosition();
        if (pos >= 0 && pos < STRATEGIES.length) {
            return STRATEGIES[pos].name;
        }
        return "Aggressive";
    }
    
    private void showPlacedBets() {
        addLog("🔵 Paris déjà placés aujourd'hui:", LogType.INFO);
        
        List<BankrollManager.BetHistoryItem> bets = bankrollManager.getTodayBets();
        if (bets.isEmpty()) {
            addLog("🔵 Aucun pari placé aujourd'hui", LogType.INFO);
        } else {
            for (BankrollManager.BetHistoryItem bet : bets) {
                String displayName = bet.eventName.length() > 28 ? 
                    bet.eventName.substring(0, 28) + "..." : bet.eventName;
                addLog(String.format("  %s - %s @ %.2f (%s)", 
                    bet.timestamp, displayName, bet.odds, bet.status), LogType.INFO);
            }
        }
        addLog("🔵 Total paris placés aujourd'hui: " + bets.size(), LogType.INFO);
    }
    
    private void startAnalysis(double minOdds, double maxOdds, long budgetPerBet, int remainingBets) {
        addLog("🔵 📡 Récupération des compétitions...", LogType.INFO);
        
        api.getCompetitions(new CloudBetAPI.EventsCallback() {
            @Override
            public void onSuccess(JSONArray competitions) {
                addLog(String.format("✅ %d compétitions récupérées", competitions.length()), LogType.SUCCESS);
                analyzeCompetitions(competitions, minOdds, maxOdds, budgetPerBet, remainingBets);
            }
            
            @Override
            public void onError(String error) {
                handleError("Erreur API: " + error);
            }
        });
    }
    
    private void analyzeCompetitions(JSONArray competitions, double minOdds, double maxOdds,
                                  long budgetPerBet, int remainingBets) {
        AtomicInteger totalPlaced = new AtomicInteger(0);
        AtomicInteger eventsAnalyzed = new AtomicInteger(0);
        
        // Filtrer les compétitions avec événements
        List<JSONObject> validCompetitions = new ArrayList<>();
        for (int i = 0; i < competitions.length(); i++) {
            try {
                JSONObject comp = competitions.getJSONObject(i);
                if (comp.optInt("eventCount", 0) > 0) {
                    validCompetitions.add(comp);
                }
            } catch (Exception e) {
                // Ignore
            }
        }
        
        addLog("🔵 " + validCompetitions.size() + " compétitions avec événements", LogType.INFO);
        
        processNextCompetition(validCompetitions, 0, minOdds, maxOdds, budgetPerBet, 
                              remainingBets, totalPlaced, eventsAnalyzed);
    }
    
    private void processNextCompetition(List<JSONObject> competitions, int index,
                                       double minOdds, double maxOdds, long budgetPerBet,
                                       int remainingBets, AtomicInteger totalPlaced,
                                       AtomicInteger eventsAnalyzed) {
        if (index >= competitions.size() || totalPlaced.get() >= remainingBets) {
            finishAnalysisWithStats(eventsAnalyzed.get(), totalPlaced.get(), remainingBets);
            return;
        }
        
        try {
            JSONObject comp = competitions.get(index);
            String compKey = comp.getString("key");
            String compName = comp.optString("name", compKey);
            
            addLog("🔵 📁 Analyse compétition: " + compKey, LogType.INFO);
            
            api.getCompetitionEvents(compKey, new CloudBetAPI.EventsCallback() {
                @Override
                public void onSuccess(JSONArray events) {
                    processEvents(events, minOdds, maxOdds, budgetPerBet, 
                                 remainingBets, totalPlaced, eventsAnalyzed, 
                                 () -> processNextCompetition(competitions, index + 1, 
                                     minOdds, maxOdds, budgetPerBet, remainingBets, 
                                     totalPlaced, eventsAnalyzed));
                }
                
                @Override
                public void onError(String error) {
                    addLog("❌ Erreur compétition " + compName + ": " + error, LogType.ERROR);
                    mainHandler.postDelayed(() -> 
                        processNextCompetition(competitions, index + 1, minOdds, maxOdds, 
                            budgetPerBet, remainingBets, totalPlaced, eventsAnalyzed), 
                        300);
                }
            });
            
        } catch (Exception e) {
            addLog("❌ Exception: " + e.getMessage(), LogType.ERROR);
            mainHandler.postDelayed(() -> 
                processNextCompetition(competitions, index + 1, minOdds, maxOdds, 
                    budgetPerBet, remainingBets, totalPlaced, eventsAnalyzed), 
                300);
        }
    }
    
    private void processEvents(JSONArray events, double minOdds, double maxOdds,
                              long budgetPerBet, int remainingBets, AtomicInteger totalPlaced,
                              AtomicInteger eventsAnalyzed, Runnable onComplete) {
        processNextEvent(events, 0, minOdds, maxOdds, budgetPerBet, remainingBets, 
                        totalPlaced, eventsAnalyzed, onComplete);
    }
    
    private void processNextEvent(JSONArray events, int index, double minOdds, double maxOdds,
                                 long budgetPerBet, int remainingBets, AtomicInteger totalPlaced,
                                 AtomicInteger eventsAnalyzed, Runnable onComplete) {
        if (index >= events.length() || totalPlaced.get() >= remainingBets) {
            onComplete.run();
            return;
        }
        
        try {
            JSONObject event = events.getJSONObject(index);
            String eventId = event.getString("id");
            String eventName = event.optString("name", "Inconnu");
            String status = event.optString("status", "");
            String cutoffTime = event.optString("cutoffTime", "");
            
            if (!isValidMatch(eventName, status, cutoffTime)) {
                mainHandler.postDelayed(() -> 
                    processNextEvent(events, index + 1, minOdds, maxOdds, budgetPerBet, 
                        remainingBets, totalPlaced, eventsAnalyzed, onComplete), 
                    50);
                return;
            }
            
            eventsAnalyzed.incrementAndGet();
            addLog("🔵 🔍 Analyse: " + eventName, LogType.INFO);
            
            api.getEventDetails(eventId, new CloudBetAPI.EventsCallback() {
                @Override
                public void onSuccess(JSONArray eventDetails) {
                    if (eventDetails != null && eventDetails.length() > 0) {
                        try {
                            JSONObject detail = eventDetails.getJSONObject(0);
                            if (detail.has("markets")) {
                                analyzeAndPlaceBestBet(eventId, eventName, detail, minOdds, maxOdds,
                                                      budgetPerBet, totalPlaced, remainingBets);
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error parsing " + eventName + ": " + e.getMessage());
                        }
                    }
                    
                    mainHandler.postDelayed(() -> 
                        processNextEvent(events, index + 1, minOdds, maxOdds, budgetPerBet, 
                            remainingBets, totalPlaced, eventsAnalyzed, onComplete), 
                        RATE_LIMIT_DELAY);
                }
                
                @Override
                public void onError(String error) {
                    mainHandler.postDelayed(() -> 
                        processNextEvent(events, index + 1, minOdds, maxOdds, budgetPerBet, 
                            remainingBets, totalPlaced, eventsAnalyzed, onComplete), 
                        RATE_LIMIT_DELAY);
                }
            });
            
        } catch (Exception e) {
            addLog("❌ Erreur événement: " + e.getMessage(), LogType.ERROR);
            mainHandler.postDelayed(() -> 
                processNextEvent(events, index + 1, minOdds, maxOdds, budgetPerBet, 
                    remainingBets, totalPlaced, eventsAnalyzed, onComplete), 
                100);
        }
    }
    
    private boolean isValidMatch(String eventName, String status, String cutoffTime) {
    if (!eventName.contains(" v ") && !eventName.contains(" vs ")) {
        return false;
    }
    
    if (!"TRADING".equals(status)) {
        return false;
    }

    // 1. Vérification de la date (Correction principale)
    try {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        
        String cutoffDateStr = cutoffTime.split("T")[0];
        String todayDateStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        
        if (!cutoffDateStr.equals(todayDateStr)) {
            // Log optionnel : 
            Log.d(TAG, "Skipping match on different date: " + eventName + " (" + cutoffDateStr + ")");
            return false;
        }
    } catch (Exception e) {
        return false;
    }

    // 2. Vérification du délai (Minimum 30 minutes avant le match)
    // On retire la limite maxMinutes si on filtre déjà par date, ou on la garde pour éviter les matchs trop éloignés dans la même journée
    return isMatchInTimeRange(cutoffTime, 30, 1440); 
}
    
    private boolean isMatchInTimeRange(String cutoffTime, int minMinutes, int maxMinutes) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
            sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date cutoff = sdf.parse(cutoffTime);
            Date now = new Date();
            long diffMinutes = (cutoff.getTime() - now.getTime()) / (60 * 1000);
            return diffMinutes >= minMinutes && diffMinutes <= maxMinutes;
        } catch (ParseException e) {
            return false;
        }
    }
    
    // MODIFICATION 1: Utilisation de l'instance membre contradictionDetector
    private void analyzeAndPlaceBestBet(String eventId, String eventName, JSONObject eventData,
                                         double minOdds, double maxOdds, long budgetPerBet,
                                         AtomicInteger totalPlaced, int remainingBets) {
        // Utilisation de l'instance membre au lieu d'en créer une nouvelle
        Map<String, List<BetOpportunity>> groupOptions = 
            contradictionDetector.analyzeAllContradictions(eventData, eventId, eventName);
        
        if (groupOptions == null || groupOptions.isEmpty()) {
            return;
        }
        
        List<BetOpportunity> bestBets = contradictionDetector.selectBestBets(groupOptions);
        
        if (bestBets == null || bestBets.isEmpty()) {
            return;
        }
        
        for (BetOpportunity best : bestBets) {
            if (totalPlaced.get() >= remainingBets) {
                break;
            }
            
            // Vérifier si déjà placé
            if (api.isBetAlreadyPlaced(eventId, best.getFullMarketUrl(), best.odds)) {
                continue;
            }
            
            addLog("🔵 🎯 Opportunité (live): " + eventName + " - " + best.displayName + 
                   " @ " + String.format("%.2f", best.odds) + " (était " + String.format("%.2f", best.odds) + ")", 
                   LogType.INFO);
            
            refreshAndPlaceBet(best, budgetPerBet, totalPlaced, remainingBets);
        }
    }
    
    private void refreshAndPlaceBet(BetOpportunity best, long budgetPerBet,
                                     AtomicInteger totalPlaced, int remainingBets) {
        api.getFreshOdds(best.eventId, new CloudBetAPI.EventsCallback() {
            @Override
            public void onSuccess(JSONArray freshData) {
                if (freshData.length() == 0) {
                    addLog("⚠️ Cote fraîche invalide pour " + best.displayName, LogType.WARNING);
                    return;
                }
                
                try {
                    JSONObject freshEvent = freshData.getJSONObject(0);
                    double freshOdds = getFreshOddsFromEvent(freshEvent, best);
                    
                    if (freshOdds <= 0) {
                        addLog("⚠️ Cote fraîche invalide pour " + best.displayName, LogType.WARNING);
                        return;
                    }
                    
                    // Vérifier si déjà placé avec la cote fraîche
                    if (api.isBetAlreadyPlaced(best.eventId, best.getFullMarketUrl(), freshOdds)) {
                        addLog("⏭️ Pari déjà placé (fresh) - " + best.eventName + " - " + best.displayName, LogType.INFO);
                        return;
                    }
                    
                    if (freshOdds >= currentMinOdds && freshOdds <= currentMaxOdds) {
                        addLog("🔵 Placement: " + best.eventName + " - " + best.getFullMarketUrl() + 
                               " @ " + String.format("%.2f", freshOdds), LogType.INFO);
                        
                        api.placeBetWithRetry(best.eventId, best.eventName, best.getFullMarketUrl(),
                            best.outcome, freshOdds, budgetPerBet,
                            new CloudBetAPI.BetCallback() {
                                @Override
                                public void onSuccess(String name, double placedOdds, long placedStake) {
                                    addLog("✅ ✅ Pari placé! " + name + " @ " + String.format("%.2f", placedOdds), LogType.SUCCESS);
                                    
                                    String logEntry = new SimpleDateFormat("EEE MMM dd HH:mm:ss z yyyy", Locale.US).format(new Date()) +
                                        ": PLACED - " + name + " - " + best.getFullMarketUrl() + 
                                        " - " + String.format("%.2f", placedOdds) + " - " + placedStake;
                                    addLog(logEntry, LogType.INFO);
                                    
                                    totalPlaced.incrementAndGet();
                                    updateProgress(totalPlaced.get(), remainingBets);
                                }
                                
                                @Override
                                public void onPriceTooHigh(double marketPrice) {
                                    addLog("⚠️ Cote trop basse (" + String.format("%.2f", best.odds) + 
                                           "), re-tentative avec la cote du marché: " + String.format("%.2f", marketPrice), LogType.WARNING);
                                }
                                
                                @Override
                                public void onMarketSuspended() {
                                    addLog("⚠️ Marché suspendu", LogType.WARNING);
                                }
                                
                                @Override
                                public void onError(String error) {
                                    addLog("❌ Échec: " + error, LogType.ERROR);
                                }
                                
                                @Override
                                public void onDuplicate() {
                                    addLog("⏭️ Pari déjà placé", LogType.INFO);
                                }
                            }, 2);
                    } else {
                        addLog("⏭️ Cote fraîche hors plage [" + currentMinOdds + "-" + currentMaxOdds + "]", LogType.INFO);
                    }
                } catch (Exception e) {
                    addLog("❌ Erreur: " + e.getMessage(), LogType.ERROR);
                }
            }
            
            @Override
            public void onError(String error) {
                addLog("⚠️ Erreur refresh cotes: " + error, LogType.WARNING);
            }
        });
    }
    
    // MODIFICATION 2: Ajout d'un log quand le marché n'est pas trouvé
    private double getFreshOddsFromEvent(JSONObject event, BetOpportunity best) {
        try {
            if (!event.has("markets")) return 0;
            
            JSONObject markets = event.getJSONObject("markets");
            
            // Parcourir tous les marchés
            java.util.Iterator<String> marketKeys = markets.keys();
            while (marketKeys.hasNext()) {
                String marketKey = marketKeys.next();
                JSONObject market = markets.getJSONObject(marketKey);
                
                if (!market.has("submarkets")) continue;
                
                JSONObject submarkets = market.getJSONObject("submarkets");
                java.util.Iterator<String> subKeys = submarkets.keys();
                
                while (subKeys.hasNext()) {
                    String subKey = subKeys.next();
                    JSONObject submarket = submarkets.getJSONObject(subKey);
                    
                    if (!submarket.has("selections")) continue;
                    
                    JSONArray selections = submarket.getJSONArray("selections");
                    
                    for (int i = 0; i < selections.length(); i++) {
                        JSONObject selection = selections.getJSONObject(i);
                        String outcome = selection.getString("outcome");
                        String params = selection.optString("params", "");
                        
                        // Construire l'URL complète
                        String fullUrl = marketKey + "/" + outcome;
                        if (!params.isEmpty()) {
                            fullUrl += "?" + params;
                        }
                        
                        // Comparer avec l'URL stockée
                        if (fullUrl.equals(best.getFullMarketUrl())) {
                            return selection.getDouble("price");
                        }
                    }
                }
            }
            
            // Log ajouté quand le marché n'est pas trouvé
            addLog("⚠️ Marché non trouvé dans les données fraîches: " + best.getFullMarketUrl() + 
                   " pour l'événement " + best.eventName, LogType.WARNING);
                   
        } catch (Exception e) {
            Log.e(TAG, "Error getting fresh odds: " + e.getMessage());
            addLog("❌ Erreur lors de la récupération de la cote fraîche pour " + 
                   best.getFullMarketUrl() + ": " + e.getMessage(), LogType.ERROR);
        }
        return 0;
    }
    
    private void addLog(String message, LogType type) {
        mainHandler.post(() -> {
            TextView logView = new TextView(this);
            logView.setText(message);
            logView.setPadding(0, 8, 0, 8);
            logView.setTextSize(13);
            
            switch (type) {
                case SUCCESS:
                    logView.setTextColor(ContextCompat.getColor(this, R.color.success));
                    break;
                case ERROR:
                    logView.setTextColor(ContextCompat.getColor(this, R.color.error));
                    break;
                case WARNING:
                    logView.setTextColor(ContextCompat.getColor(this, R.color.warning));
                    break;
                case STRATEGY:
                    logView.setTextColor(ContextCompat.getColor(this, R.color.strategy));
                    break;
                case INFO:
                default:
                    logView.setTextColor(ContextCompat.getColor(this, R.color.info));
                    break;
            }
            
            if (message.contains("🏆") || message.contains("✅")) {
                logView.setTypeface(null, android.graphics.Typeface.BOLD);
            }
            
            logsContainer.addView(logView);
            scrollLogs.post(() -> scrollLogs.fullScroll(View.FOCUS_DOWN));
        });
    }
    
    private void clearLogs() {
        logsContainer.removeAllViews();
    }
    
    private void exportLogs() {
        StringBuilder logs = new StringBuilder();
        for (int i = 0; i < logsContainer.getChildCount(); i++) {
            TextView logView = (TextView) logsContainer.getChildAt(i);
            logs.append(logView.getText()).append("\n");
        }
        
        Toast.makeText(this, "Logs exportés (" + logsContainer.getChildCount() + " lignes)", Toast.LENGTH_SHORT).show();
    }
    
    private void updateProgress(int current, int total) {
        int percent = Math.min((int) ((double) current / total * 100), 100);
        mainHandler.post(() -> {
            progressIndicator.setProgressCompat(percent, true);
            tvProgressStatus.setText(String.format("Analyse: %d/%d paris", current, total));
        });
    }
    
    private void finishAnalysisWithStats(int eventsAnalyzed, int totalPlaced, int maxBets) {
        int acceptedBets = bankrollManager.getAcceptedBetsCount();
        int rejectedBets = bankrollManager.getRejectedBetsCount();
        
        mainHandler.post(() -> {
            addLog("📊 ═══════════════════════════════════════════════════════", LogType.SUCCESS);
            addLog("📊 ANALYSE TERMINÉE!", LogType.SUCCESS);
            addLog("📊 ═══════════════════════════════════════════════════════", LogType.SUCCESS);
            addLog("📊 Matchs analysés: " + eventsAnalyzed, LogType.SUCCESS);
            addLog("📊 ✅ Paris acceptés cette session: " + totalPlaced, LogType.SUCCESS);
            addLog("📊 📊 Total acceptés aujourd'hui: " + acceptedBets + "/" + maxBets, LogType.SUCCESS);
            addLog("📊 ❌ Total rejetés: " + rejectedBets, LogType.SUCCESS);
            
            showPlacedBets();
            
            isExecuting = false;
            btnExecute.setEnabled(true);
            progressIndicator.setVisibility(View.GONE);
            tvProgressStatus.setText(String.format("Analyse terminée - %d pari(s) placé(s)", totalPlaced));
        });
    }
    
    private void finishAnalysis(int totalPlaced) {
        finishAnalysisWithStats(0, totalPlaced, maxBets);
    }
    
    private void showWarning(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
    
    private void showError(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        addLog("❌ " + message, LogType.ERROR);
    }
    
    private void handleError(String error) {
        addLog("💥 ERREUR: " + error, LogType.ERROR);
        finishAnalysis(0);
    }
    
    private void showConfigurationDialog() {
        new MaterialAlertDialogBuilder(this)
            .setTitle("Configuration requise")
            .setMessage("Veuillez configurer votre clé API dans les paramètres avant d'exécuter une stratégie.")
            .setPositiveButton("Configurer", (dialog, which) -> {})
            .setNegativeButton("Annuler", null)
            .show();
    }
    
    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
    
    // Helper Classes
    public static class Strategy {
        public final String name;
        public final double minOdds;
        public final double maxOdds;
        public final String description;
        
        public Strategy(String name, double minOdds, double maxOdds, String description) {
            this.name = name;
            this.minOdds = minOdds;
            this.maxOdds = maxOdds;
            this.description = description;
        }
    }
    
    private enum LogType {
        SUCCESS, ERROR, WARNING, INFO, STRATEGY
    }
}