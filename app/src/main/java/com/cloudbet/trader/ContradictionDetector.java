package com.cloudbet.trader;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ContradictionDetector {
    
    private static final String TAG = "ContradictionDetector";
    private double minOdds;
    private double maxOdds;
    
    // Configuration Multi-Bet
    private boolean multiBetEnabled = true;
    private double minEVThreshold = -999; // MODIFIÉ: Désactivé (toujours vrai)
    private int maxBetsPerGroup = 2;      // Maximum 2 paris par groupe de marché
    private int maxBetsPerMatch = 5;      // Maximum 5 paris par match
    private boolean filterContradictions = true; // Filtrer les paris contradictoires
    
    // Liste finale des marchés conservés (28 marchés)
    private static final String[] MARKET_KEYS = {
        // Marchés principaux (6)
        "soccer.match_odds",
        "soccer.double_chance",
        "soccer.draw_no_bet",
        "soccer.both_teams_to_score",
        "soccer.total_goals",
        "soccer.asian_handicap",
        
        // Buteurs (2)
        "soccer.anytime_goalscorer",
        "soccer.last_goalscorer",
        
        // 1ère mi-temps (5)
        "soccer.asian_handicap_period_first_half",
        "soccer.both_teams_to_score_period_1h",
        "soccer.match_odds_period_first_half",
        "soccer.team_total_goals_period_first_half",
        "soccer.total_goals_period_first_half",
        
        // 2ème mi-temps (3)
        "soccer.asian_handicap_period_second_half",
        "soccer.match_odds_period_second_half",
        "soccer.total_goals_period_second_half",
        
        // Score exact (1)
        "soccer.correct_score",
        
        // Résultat HT/FT (1)
        "soccer.halftime_fulltime_result",
        
        // Cartons (3)
        "soccer.booking_match_odds",
        "soccer.booking_nr",
        "soccer.total_bookings",
        
        // Corners (4)
        "soccer.corner_match_odds",
        "soccer.corner_nr",
        "soccer.last_corner",
        "soccer.total_corners",
        
        // Statistiques équipes (3)
        "soccer.team_clean_sheet",
        "soccer.team_total_goals",
        "soccer.team_win_to_nil"
    };
    
    public ContradictionDetector(double minOdds, double maxOdds) {
        this.minOdds = minOdds;
        this.maxOdds = maxOdds;
    }
    
    // ============ CONFIGURATION MULTI-BET ============
    
    public void setMultiBetEnabled(boolean enabled) {
        this.multiBetEnabled = enabled;
        Log.d(TAG, "Multi-Bet " + (enabled ? "activé" : "désactivé"));
    }
    
    public void setMinEVThreshold(double threshold) {
        this.minEVThreshold = threshold;
        Log.d(TAG, "Seuil EV minimum: " + (threshold * 100) + "%");
    }
    
    public void setMaxBetsPerGroup(int max) {
        this.maxBetsPerGroup = max;
        Log.d(TAG, "Max paris par groupe: " + max);
    }
    
    public void setMaxBetsPerMatch(int max) {
        this.maxBetsPerMatch = max;
        Log.d(TAG, "Max paris par match: " + max);
    }
    
    public void setFilterContradictions(boolean filter) {
        this.filterContradictions = filter;
        Log.d(TAG, "Filtrage des contradictions " + (filter ? "activé" : "désactivé"));
    }
    
    // Configuration rapide selon la stratégie
    public void configureForStrategy(String strategyName) {
        switch(strategyName) {
            case "Conservative":
                multiBetEnabled = false;
                minEVThreshold = -999; // MODIFIÉ: Désactivé
                maxBetsPerGroup = 1;
                maxBetsPerMatch = 2;
                filterContradictions = true;
                Log.d(TAG, "Configuration Conservative: Multi-Bet désactivé, EV ignoré");
                break;
                
            case "Moderate":
                multiBetEnabled = true;
                minEVThreshold = -999; // MODIFIÉ: Désactivé
                maxBetsPerGroup = 2;
                maxBetsPerMatch = 4;
                filterContradictions = true;
                Log.d(TAG, "Configuration Moderate: Multi-Bet limité à 4 paris/match, EV ignoré");
                break;
                
            case "Aggressive":
                multiBetEnabled = true;
                minEVThreshold = -999; // MODIFIÉ: Désactivé
                maxBetsPerGroup = 3;
                maxBetsPerMatch = 8;
                filterContradictions = false;
                Log.d(TAG, "Configuration Aggressive: Multi-Bet complet, EV ignoré");
                break;
                
            case "Value":
                multiBetEnabled = true;
                minEVThreshold = -999; // MODIFIÉ: Désactivé
                maxBetsPerGroup = 2;
                maxBetsPerMatch = 6;
                filterContradictions = true;
                Log.d(TAG, "Configuration Value: Multi-Bet value hunting, EV ignoré");
                break;
                
            default:
                multiBetEnabled = true;
                minEVThreshold = -999; // MODIFIÉ: Désactivé
                maxBetsPerGroup = 2;
                maxBetsPerMatch = 4;
                filterContradictions = true;
                break;
        }
    }
    
    // ============ CALCULS ============
    
    // MODIFIÉ: Méthode conservée mais non utilisée pour le filtrage
    public static double calculateExpectedValue(double odds) {
        double estimatedProb = (1.0 / odds) * 0.95;
        return (odds * estimatedProb) - 1;
    }
    
    // ============ ANALYSE DES MARCHÉS ============
    
    public Map<String, List<BetOpportunity>> analyzeAllContradictions(JSONObject eventData, 
                                                                       String eventId, 
                                                                       String eventName) {
        Map<String, List<BetOpportunity>> groupOptions = new HashMap<>();
        
        if (!eventData.has("markets")) {
            return groupOptions;
        }
        
        try {
            JSONObject markets = eventData.getJSONObject("markets");
            
            for (String marketKey : MARKET_KEYS) {
                if (markets.has(marketKey)) {
                    JSONObject market = markets.getJSONObject(marketKey);
                    extractSelectionsFromMarket(market, marketKey, eventId, eventName, groupOptions);
                }
            }
            
        } catch (Exception e) {
            Log.e(TAG, "Error analyzing contradictions: " + e.getMessage(), e);
        }
        
        return groupOptions;
    }
    
    private void extractSelectionsFromMarket(JSONObject market, String marketKey,
                                              String eventId, String eventName,
                                              Map<String, List<BetOpportunity>> groupOptions) {
        try {
            if (!market.has("submarkets")) return;
            
            JSONObject submarkets = market.getJSONObject("submarkets");
            
            java.util.Iterator<String> subKeys = submarkets.keys();
            while (subKeys.hasNext()) {
                String subKey = subKeys.next();
                JSONObject submarket = submarkets.getJSONObject(subKey);
                
                if (!submarket.has("selections")) continue;
                
                JSONArray selections = submarket.getJSONArray("selections");
                
                for (int i = 0; i < selections.length(); i++) {
                    JSONObject selection = selections.getJSONObject(i);
                    
                    String outcome = selection.optString("outcome", "");
                    String params = selection.optString("params", "");
                    double price = selection.optDouble("price", 0);
                    String status = selection.optString("status", "");
                    
                    if (status.equals("SELECTION_DISABLED") || price <= 0 || outcome.isEmpty()) {
                        continue;
                    }
                    
                    BetOpportunity opp = new BetOpportunity();
                    opp.eventId = eventId;
                    opp.eventName = eventName;
                    opp.marketType = marketKey;
                    opp.outcome = outcome;
                    opp.params = params;
                    opp.odds = price;
                    opp.displayName = getDisplayName(marketKey, outcome, params);
                    
                    String group = marketKey;
                    if (marketKey.contains("total_goals") || marketKey.contains("total_booking") || 
                        marketKey.contains("total_corners")) {
                        String total = extractParamValue(params);
                        group = marketKey + "_" + total;
                    } else if (marketKey.contains("asian_handicap") && !params.isEmpty()) {
                        String handicap = extractParamValue(params);
                        group = marketKey + "_" + handicap;
                    } else if (marketKey.contains("period")) {
                        group = marketKey + "_" + subKey;
                    } else if (!params.isEmpty() && !marketKey.contains("period")) {
                        group = marketKey + "_" + extractParamKey(params);
                    }
                    
                    opp.group = group;
                    groupOptions.computeIfAbsent(group, k -> new ArrayList<>()).add(opp);
                }
            }
            
        } catch (Exception e) {
            Log.e(TAG, "Error extracting selections from " + marketKey + ": " + e.getMessage());
        }
    }
    
    // ============ SÉLECTION DES PARIS (MULTI-BET) ============
    
    /**
     * Sélectionne le meilleur pari d'un groupe (méthode originale)
     * MODIFIÉ: N'utilise plus l'EV pour la sélection, utilise la cote la plus élevée
     */
    public BetOpportunity selectBestBet(List<BetOpportunity> opportunities) {
        BetOpportunity best = null;
        double bestOdds = -1;
        
        for (BetOpportunity opp : opportunities) {
            if (opp.odds >= minOdds && opp.odds <= maxOdds) {
                // MODIFIÉ: Sélectionne la cote la plus élevée (meilleure value potentielle)
                if (opp.odds > bestOdds) {
                    bestOdds = opp.odds;
                    best = opp;
                }
            }
        }
        
        return best;
    }
    
    /**
     * Sélectionne tous les paris dans la plage de cotes (sans filtre EV)
     * MODIFIÉ: Plus de filtrage EV, prend toutes les cotes dans la plage
     */
    public List<BetOpportunity> selectAllValueBets(List<BetOpportunity> opportunities) {
        List<BetOpportunity> validBets = new ArrayList<>();
        
        for (BetOpportunity opp : opportunities) {
            if (opp.odds >= minOdds && opp.odds <= maxOdds) {
                validBets.add(opp);
            }
        }
        
        // Trier par cote décroissante (les plus hautes d'abord)
        Collections.sort(validBets, (a, b) -> Double.compare(b.odds, a.odds));
        
        return validBets;
    }
    
    /**
     * Sélectionne les N meilleurs paris d'un groupe
     * MODIFIÉ: Basé sur la cote la plus élevée, non sur l'EV
     */
    public List<BetOpportunity> selectTopBets(List<BetOpportunity> opportunities, int maxCount) {
        List<BetOpportunity> allValidBets = selectAllValueBets(opportunities);
        
        if (allValidBets.size() <= maxCount) {
            return allValidBets;
        }
        
        return allValidBets.subList(0, maxCount);
    }
    
    /**
     * Filtre les paris contradictoires (ex: Home et Away ne peuvent pas gagner tous les deux)
     */
    private List<BetOpportunity> filterContradictoryBets(List<BetOpportunity> bets) {
        if (!filterContradictions || bets.size() <= 1) {
            return bets;
        }
        
        List<BetOpportunity> filtered = new ArrayList<>();
        boolean hasHome = false;
        boolean hasAway = false;
        boolean hasOver = false;
        boolean hasUnder = false;
        boolean hasYes = false;
        boolean hasNo = false;
        
        // Premier passage : détecter les contradictions
        for (BetOpportunity bet : bets) {
            if (bet.marketType.contains("match_odds")) {
                if (bet.outcome.equals("home")) hasHome = true;
                if (bet.outcome.equals("away")) hasAway = true;
            }
            if (bet.marketType.contains("total_goals") || bet.marketType.contains("total_corners") ||
                bet.marketType.contains("total_bookings")) {
                if (bet.outcome.equals("over")) hasOver = true;
                if (bet.outcome.equals("under")) hasUnder = true;
            }
            if (bet.marketType.contains("both_teams_to_score")) {
                if (bet.outcome.equals("yes")) hasYes = true;
                if (bet.outcome.equals("no")) hasNo = true;
            }
        }
        
        // Second passage : filtrer
        for (BetOpportunity bet : bets) {
            boolean shouldAdd = true;
            
            if (bet.marketType.contains("match_odds")) {
                if (bet.outcome.equals("home") && hasAway) shouldAdd = false;
                if (bet.outcome.equals("away") && hasHome) shouldAdd = false;
            }
            else if (bet.marketType.contains("total_goals") || bet.marketType.contains("total_corners") ||
                     bet.marketType.contains("total_bookings")) {
                if (bet.outcome.equals("over") && hasUnder) shouldAdd = false;
                if (bet.outcome.equals("under") && hasOver) shouldAdd = false;
            }
            else if (bet.marketType.contains("both_teams_to_score")) {
                if (bet.outcome.equals("yes") && hasNo) shouldAdd = false;
                if (bet.outcome.equals("no") && hasYes) shouldAdd = false;
            }
            
            if (shouldAdd) {
                filtered.add(bet);
            }
        }
        
        if (filtered.size() < bets.size()) {
            Log.d(TAG, "Filtrage contradictions: " + bets.size() + " → " + filtered.size() + " paris");
        }
        
        return filtered;
    }
    
    /**
     * Méthode principale de sélection des paris (VERSION MULTI-BET)
     * MODIFIÉ: Logs modifiés pour ne plus afficher l'EV
     */
    public List<BetOpportunity> selectBestBets(Map<String, List<BetOpportunity>> groupOptions) {
        List<BetOpportunity> allSelectedBets = new ArrayList<>();
        
        if (!multiBetEnabled) {
            // Mode classique : 1 pari par groupe
            for (Map.Entry<String, List<BetOpportunity>> entry : groupOptions.entrySet()) {
                BetOpportunity best = selectBestBet(entry.getValue());
                if (best != null) {
                    allSelectedBets.add(best);
                    Log.d(TAG, "Mode classique: " + best.displayName + " @ " + best.odds);
                }
            }
        } else {
            // Mode MULTI-BET : plusieurs paris par groupe
            for (Map.Entry<String, List<BetOpportunity>> entry : groupOptions.entrySet()) {
                List<BetOpportunity> topBets = selectTopBets(entry.getValue(), maxBetsPerGroup);
                
                for (BetOpportunity bet : topBets) {
                    Log.d(TAG, "Multi-Bet: " + bet.displayName + " @ " + bet.odds);
                }
                
                allSelectedBets.addAll(topBets);
            }
            
            // Filtrer les contradictions
            int beforeFilter = allSelectedBets.size();
            allSelectedBets = filterContradictoryBets(allSelectedBets);
            
            if (beforeFilter > allSelectedBets.size()) {
                Log.d(TAG, "Contradictions filtrées: " + (beforeFilter - allSelectedBets.size()) + " paris retirés");
            }
            
            // Limiter le nombre total par match
            if (allSelectedBets.size() > maxBetsPerMatch) {
                Log.d(TAG, "Limite par match atteinte: " + allSelectedBets.size() + " → " + maxBetsPerMatch);
                allSelectedBets = allSelectedBets.subList(0, maxBetsPerMatch);
            }
        }
        
        Log.d(TAG, "Total paris sélectionnés pour ce match: " + allSelectedBets.size());
        return allSelectedBets;
    }
    
    // ============ MÉTHODES UTILITAIRES ============
    
    private String getDisplayName(String marketKey, String outcome, String params) {
        // Marchés principaux
        if (marketKey.contains("match_odds")) {
            Map<String, String> names = new HashMap<>();
            names.put("home", "Victoire Domicile");
            names.put("draw", "Match Nul");
            names.put("away", "Victoire Extérieur");
            if (marketKey.contains("period_first_half")) {
                return "1ère MT - " + names.getOrDefault(outcome, outcome);
            }
            if (marketKey.contains("period_second_half")) {
                return "2ème MT - " + names.getOrDefault(outcome, outcome);
            }
            return names.getOrDefault(outcome, outcome);
        }
        
        if (marketKey.contains("double_chance")) {
            Map<String, String> names = new HashMap<>();
            names.put("home_draw", "1N (Domicile ou Nul)");
            names.put("home_away", "12 (Domicile ou Extérieur)");
            names.put("draw_away", "N2 (Nul ou Extérieur)");
            names.put("home_or_draw", "1N (Domicile ou Nul)");
            names.put("home_or_away", "12 (Domicile ou Extérieur)");
            names.put("draw_or_away", "N2 (Nul ou Extérieur)");
            return names.getOrDefault(outcome, outcome);
        }
        
        if (marketKey.contains("draw_no_bet")) {
            return outcome.equals("home") ? "Domicile (DNB)" : "Extérieur (DNB)";
        }
        
        if (marketKey.contains("both_teams_to_score")) {
            if (marketKey.contains("period_1h")) {
                return "1ère MT - " + (outcome.equals("yes") ? "BTTS Oui" : "BTTS Non");
            }
            return outcome.equals("yes") ? "BTTS Oui" : "BTTS Non";
        }
        
        if (marketKey.contains("total_goals")) {
            String total = extractParamValue(params);
            String period = "";
            if (marketKey.contains("period_first_half")) period = "1ère MT ";
            if (marketKey.contains("period_second_half")) period = "2ème MT ";
            return period + (outcome.equals("over") ? "Plus de " : "Moins de ") + total + " buts";
        }
        
        if (marketKey.contains("asian_handicap")) {
            String handicap = extractParamValue(params);
            String period = "";
            if (marketKey.contains("period_first_half")) period = "1ère MT ";
            if (marketKey.contains("period_second_half")) period = "2ème MT ";
            String team = outcome.equals("home") ? "Domicile" : "Extérieur";
            return period + "Handicap Asiatique " + team + " " + handicap;
        }
        
        if (marketKey.contains("anytime_goalscorer")) {
            String player = extractPlayerName(outcome);
            return "Buteur à tout moment: " + player;
        }
        
        if (marketKey.contains("last_goalscorer")) {
            String player = extractPlayerName(outcome);
            return "Dernier buteur: " + player;
        }
        
        if (marketKey.contains("correct_score")) {
            if (outcome.startsWith("score=")) {
                String score = outcome.substring(6);
                return "Score exact: " + score;
            }
            if (outcome.equals("other")) return "Autre score";
            return "Score exact";
        }
        
        if (marketKey.contains("halftime_fulltime")) {
            Map<String, String> htft = new HashMap<>();
            htft.put("home_home", "1/1 (Domicile/Domicile)");
            htft.put("draw_home", "N/1 (Nul/Domicile)");
            htft.put("away_home", "2/1 (Extérieur/Domicile)");
            htft.put("home_draw", "1/N (Domicile/Nul)");
            htft.put("draw_draw", "N/N (Nul/Nul)");
            htft.put("away_draw", "2/N (Extérieur/Nul)");
            htft.put("home_away", "1/2 (Domicile/Extérieur)");
            htft.put("draw_away", "N/2 (Nul/Extérieur)");
            htft.put("away_away", "2/2 (Extérieur/Extérieur)");
            return htft.getOrDefault(outcome, outcome);
        }
        
        if (marketKey.contains("booking_match_odds")) {
            Map<String, String> bookings = new HashMap<>();
            bookings.put("home", "+ de cartons: Domicile");
            bookings.put("draw", "Égalité de cartons");
            bookings.put("away", "+ de cartons: Extérieur");
            return bookings.getOrDefault(outcome, outcome);
        }
        
        if (marketKey.contains("booking_nr")) {
            Map<String, String> nr = new HashMap<>();
            nr.put("none", "Aucun carton");
            nr.put("home", "Carton pour Domicile");
            nr.put("away", "Carton pour Extérieur");
            return nr.getOrDefault(outcome, outcome);
        }
        
        if (marketKey.contains("total_bookings")) {
            String total = extractParamValue(params);
            return (outcome.equals("over") ? "Plus de " : "Moins de ") + total + " cartons";
        }
        
        if (marketKey.contains("corner_match_odds")) {
            Map<String, String> corners = new HashMap<>();
            corners.put("home", "+ de corners: Domicile");
            corners.put("draw", "Égalité de corners");
            corners.put("away", "+ de corners: Extérieur");
            return corners.getOrDefault(outcome, outcome);
        }
        
        if (marketKey.contains("corner_nr")) {
            Map<String, String> nr = new HashMap<>();
            nr.put("none", "Aucun corner");
            nr.put("home", "Corner pour Domicile");
            nr.put("away", "Corner pour Extérieur");
            return nr.getOrDefault(outcome, outcome);
        }
        
        if (marketKey.contains("last_corner")) {
            Map<String, String> last = new HashMap<>();
            last.put("none", "Aucun corner");
            last.put("home", "Dernier corner: Domicile");
            last.put("away", "Dernier corner: Extérieur");
            return last.getOrDefault(outcome, outcome);
        }
        
        if (marketKey.contains("total_corners")) {
            String total = extractParamValue(params);
            return (outcome.equals("over") ? "Plus de " : "Moins de ") + total + " corners";
        }
        
        if (marketKey.contains("team_clean_sheet")) {
            String team = extractParamValue(params);
            String teamName = team.equals("home") ? "Domicile" : "Extérieur";
            return teamName + " garde sa cage inviolée: " + (outcome.equals("yes") ? "Oui" : "Non");
        }
        
        if (marketKey.contains("team_total_goals")) {
            String team = extractParamValue(params);
            String total = extractTotalFromParams(params);
            String teamName = team.equals("home") ? "Domicile" : "Extérieur";
            String period = "";
            if (marketKey.contains("period_first_half")) period = "1ère MT ";
            if (marketKey.contains("period_second_half")) period = "2ème MT ";
            return period + teamName + " - " + (outcome.equals("over") ? "Plus de " : "Moins de ") + total + " buts";
        }
        
        if (marketKey.contains("team_win_to_nil")) {
            String team = extractParamValue(params);
            String teamName = team.equals("home") ? "Domicile" : "Extérieur";
            return teamName + " gagne sans encaisser: " + (outcome.equals("yes") ? "Oui" : "Non");
        }
        
        return marketKey + "/" + outcome + (params.isEmpty() ? "" : "?" + params);
    }
    
    private String extractPlayerName(String outcome) {
        if (outcome == null) return "Inconnu";
        if (outcome.startsWith("player=")) {
            String playerKey = outcome.substring(7);
            int lastDash = playerKey.lastIndexOf("-");
            if (lastDash >= 0 && lastDash < playerKey.length() - 1) {
                String name = playerKey.substring(lastDash + 1);
                name = name.replace("-", " ");
                String[] parts = name.split(" ");
                StringBuilder capitalized = new StringBuilder();
                for (String part : parts) {
                    if (part.length() > 0) {
                        capitalized.append(Character.toUpperCase(part.charAt(0)))
                                  .append(part.substring(1)).append(" ");
                    }
                }
                return capitalized.toString().trim();
            }
            return playerKey;
        }
        return outcome;
    }
    
    private String extractParamValue(String params) {
        if (params == null || params.isEmpty()) return "";
        String[] pairs = params.split("&");
        for (String pair : pairs) {
            String[] kv = pair.split("=");
            if (kv.length == 2 && !kv[0].equals("team") && !kv[0].equals("period")) {
                String value = kv[1];
                if (value.equals("4%2B")) return "4+";
                if (value.equals("0%2C0.25")) return "0,0.25";
                if (value.equals("-0%2C-0.25")) return "-0,-0.25";
                return value;
            }
        }
        return "";
    }
    
    private String extractTotalFromParams(String params) {
        if (params == null || params.isEmpty()) return "";
        String[] pairs = params.split("&");
        for (String pair : pairs) {
            String[] kv = pair.split("=");
            if (kv.length == 2 && kv[0].equals("total")) {
                String value = kv[1];
                if (value.equals("4%2B")) return "4+";
                return value;
            }
        }
        return "";
    }
    
    private String extractParamKey(String params) {
        if (params == null || params.isEmpty()) return "";
        String[] pairs = params.split("&");
        for (String pair : pairs) {
            String[] kv = pair.split("=");
            if (kv.length == 2) {
                return kv[0] + "=" + kv[1];
            }
        }
        return params;
    }
    
    // ============ GETTERS ============
    
    public boolean isMultiBetEnabled() {
        return multiBetEnabled;
    }
    
    public double getMinEVThreshold() {
        return minEVThreshold;
    }
    
    public int getMaxBetsPerGroup() {
        return maxBetsPerGroup;
    }
    
    public int getMaxBetsPerMatch() {
        return maxBetsPerMatch;
    }
    
    public boolean isFilterContradictions() {
        return filterContradictions;
    }
    
    public double getMinOdds() {
        return minOdds;
    }
    
    public double getMaxOdds() {
        return maxOdds;
    }
}