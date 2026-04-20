package com.cloudbet.trader;

public class BetOpportunity {
    public String eventId;
    public String eventName;
    public String marketType;     // ex: "soccer.double_chance"
    public String outcome;        // ex: "home_draw"
    public String params;         // ex: "total=2.5" ou ""
    public double odds;
    public String displayName;
    public String group;
    
    public String getFullMarketUrl() {
        String url = marketType + "/" + outcome;
        if (params != null && !params.isEmpty()) {
            url += "?" + params;
        }
        return url;
    }
}