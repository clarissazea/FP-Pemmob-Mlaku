package com.tripmind.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class TripPlanner {
    public static final class Place {
        public final String id, name, category, area;
        public final double lat, lon;
        public final int estimatedPrice;
        public Place(String id, String name, String category, String area, double lat, double lon, int estimatedPrice) {
            this.id=id; this.name=name; this.category=category; this.area=area;
            this.lat=lat; this.lon=lon; this.estimatedPrice=estimatedPrice;
        }
    }
    // Sebagian harga adalah simulasi; tarif Museum Sepuluh Nopember mengikuti sumber resmi yang dicatat di README.
    public static final List<Place> PLACES = Collections.unmodifiableList(Arrays.asList(
        new Place("tugu", "Tugu Pahlawan", "Sejarah", "Krembangan", -7.2456, 112.7378, 0),
        new Place("museum10", "Museum Sepuluh Nopember", "Sejarah", "Krembangan", -7.2452, 112.7384, 8000),
        new Place("monkasel", "Monumen Kapal Selam", "Sejarah", "Genteng", -7.2656, 112.7502, 20000),
        new Place("balai", "Balai Pemuda", "Budaya", "Genteng", -7.2649, 112.7442, 0),
        new Place("taman", "Taman Bungkul", "Alam", "Wonokromo", -7.2914, 112.7392, 0),
        new Place("suroboyo", "Patung Suro dan Boyo", "Ikon kota", "Wonokromo", -7.2966, 112.7483, 0),
        new Place("zoo", "Kebun Binatang Surabaya", "Alam", "Wonokromo", -7.2957, 112.7368, 25000),
        new Place("ampel", "Kawasan Wisata Ampel", "Budaya", "Semampir", -7.2314, 112.7420, 0)
    ));
    public static final Place LUNCH=new Place("sateklopo","Sate Klopo Ondomohen Bu Asih","Makan siang","Genteng",-7.2572,112.7469,35000);
    public static final Place DINNER=new Place("rawonsetan","Rawon Setan","Makan malam","Embong Malang",-7.2597,112.7369,40000);
    public static final class Stop {
        public String time, title, detail, placeId;
        public int cost;
        public Stop(String time,String title,String detail,String placeId,int cost) {
            this.time=time;this.title=title;this.detail=detail;this.placeId=placeId;this.cost=cost;
        }
        JSONObject toJson() throws JSONException { JSONObject j=new JSONObject(); j.put("time",time);j.put("title",title);j.put("detail",detail);j.put("placeId",placeId);j.put("cost",cost);return j; }
        static Stop fromJson(JSONObject j) { return new Stop(j.optString("time"),j.optString("title"),j.optString("detail"),j.optString("placeId"),j.optInt("cost")); }
    }
    public static final class Plan {
        public String title, prompt, source, insight;
        public int budget, people, total, food, transport, tickets, reserve;
        public long createdAt;
        public final List<Stop> stops=new ArrayList<>();
        public JSONObject toJson() throws JSONException {
            JSONObject j=new JSONObject(); j.put("title",title);j.put("prompt",prompt);j.put("source",source);j.put("insight",insight);
            j.put("budget",budget);j.put("people",people);j.put("total",total);j.put("food",food);j.put("transport",transport);j.put("tickets",tickets);j.put("reserve",reserve);j.put("createdAt",createdAt);
            JSONArray a=new JSONArray(); for(Stop s:stops)a.put(s.toJson());j.put("stops",a);return j;
        }
        public static Plan fromJson(JSONObject j) {
            Plan p=new Plan();p.title=j.optString("title");p.prompt=j.optString("prompt");p.source=j.optString("source");p.insight=j.optString("insight");
            p.budget=j.optInt("budget");p.people=j.optInt("people");p.total=j.optInt("total");p.food=j.optInt("food");p.transport=j.optInt("transport");p.tickets=j.optInt("tickets");p.reserve=j.optInt("reserve");p.createdAt=j.optLong("createdAt");
            JSONArray a=j.optJSONArray("stops");if(a!=null)for(int i=0;i<a.length();i++)p.stops.add(Stop.fromJson(a.optJSONObject(i)));return p;
        }
    }
    public static String money(int amount) { return NumberFormat.getCurrencyInstance(new Locale("id","ID")).format(amount).replace(",00", ""); }
    public static Place find(String id) { for(Place p:PLACES)if(p.id.equals(id))return p;if(LUNCH.id.equals(id))return LUNCH;if(DINNER.id.equals(id))return DINNER;return null; }

    public static Plan make(String prompt,int budget,int people,boolean lunch,boolean dinner,List<String> preferredIds) {
        if(people<1 || budget<0)throw new IllegalArgumentException("Budget dan jumlah peserta tidak valid.");
        Plan plan=new Plan();plan.prompt=prompt;plan.budget=budget;plan.people=people;plan.createdAt=System.currentTimeMillis();
        plan.title="Sehari di Surabaya";plan.source=preferredIds==null?"Rencana lokal":"Rekomendasi AI + validasi budget";
        int lunchCost=lunch?35000*people:0, dinnerCost=dinner?40000*people:0;
        plan.transport=25000*people;plan.reserve=Math.min(30000,Math.max(0,budget/10));
        plan.food=lunchCost+dinnerCost;
        int available=budget-plan.food-plan.transport-plan.reserve;
        if(available<0) {
            plan.insight="Budget belum cukup untuk estimasi makan, transportasi, dan cadangan. Kurangi jumlah peserta atau naikkan budget.";
            plan.total=plan.food+plan.transport+plan.reserve;
            return plan;
        }
        List<Place> candidates=new ArrayList<>();
        if(preferredIds!=null) for(String id:preferredIds) { Place p=find(id);if(p!=null && !candidates.contains(p))candidates.add(p); }
        String q=prompt.toLowerCase(Locale.ROOT);
        List<Place> rest=new ArrayList<>(PLACES);
        rest.sort(Comparator.comparingInt(p -> score(p,q)));
        for(Place p:rest)if(!candidates.contains(p))candidates.add(p);
        int chosen=0;
        for(Place p:candidates) {
            if(chosen>=3)break;
            int cost=p.estimatedPrice*people;
            if(cost>available)continue;
            String time=chosen==0?"09.00":chosen==1?"10.30":"15.30";
            plan.stops.add(new Stop(time,p.name,p.category+" · "+p.area+" · tiket estimasi",p.id,cost));
            plan.tickets+=cost;available-=cost;chosen++;
        }
        if(lunch)plan.stops.add(new Stop("12.30",LUNCH.name,"Makan siang · estimasi Rp35.000/orang",LUNCH.id,lunchCost));
        if(dinner)plan.stops.add(new Stop("18.30",DINNER.name,"Makan malam · estimasi Rp40.000/orang",DINNER.id,dinnerCost));
        plan.stops.sort(Comparator.comparing(s -> s.time));
        plan.total=plan.food+plan.transport+plan.tickets+plan.reserve;
        plan.insight="Rencana ini memakai harga simulasi. Cek tiket, menu, jam buka, dan biaya transportasi sebelum berangkat.";
        return plan;
    }
    private static int score(Place p,String q) {
        if((q.contains("sejarah")||q.contains("museum"))&&p.category.equals("Sejarah"))return 0;
        if((q.contains("wisata alam")||q.contains(" taman")||q.startsWith("alam"))&&p.category.equals("Alam"))return 0;
        if((q.contains("budaya")||q.contains("religi"))&&p.category.equals("Budaya"))return 0;
        return PLACES.indexOf(p)+1;
    }
}
