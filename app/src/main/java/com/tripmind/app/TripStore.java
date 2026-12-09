package com.tripmind.app;

import android.content.Context;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public final class TripStore extends SQLiteOpenHelper {
    private static final int DB_VERSION=2;
    public TripStore(Context c){super(c,"tripmind.db",null,DB_VERSION);}
    @Override public void onCreate(SQLiteDatabase db){db.execSQL("CREATE TABLE trips (id INTEGER PRIMARY KEY AUTOINCREMENT, created_at INTEGER NOT NULL, data TEXT NOT NULL)");db.execSQL("CREATE TABLE favorites (place_id TEXT PRIMARY KEY, created_at INTEGER NOT NULL)");}
    @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){if(oldVersion<2)db.execSQL("CREATE TABLE IF NOT EXISTS favorites (place_id TEXT PRIMARY KEY, created_at INTEGER NOT NULL)");}
    public List<TripPlanner.Plan> all(){List<TripPlanner.Plan> result=new ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT data FROM trips ORDER BY id DESC",null)){
            while(c.moveToNext())try{result.add(TripPlanner.Plan.fromJson(new JSONObject(c.getString(0))));}catch(Exception ignored){}
        }return result;}
    public void save(TripPlanner.Plan plan){try{ContentValues values=new ContentValues();values.put("created_at",plan.createdAt);values.put("data",plan.toJson().toString());getWritableDatabase().insertOrThrow("trips",null,values);}catch(Exception ignored){}}
    public void delete(int index){try(Cursor c=getReadableDatabase().rawQuery("SELECT id FROM trips ORDER BY id DESC LIMIT 1 OFFSET ?",new String[]{String.valueOf(index)})){
            if(c.moveToFirst())getWritableDatabase().delete("trips","id=?",new String[]{String.valueOf(c.getLong(0))});}}
    public void saveFavorite(String placeId){ContentValues values=new ContentValues();values.put("place_id",placeId);values.put("created_at",System.currentTimeMillis());getWritableDatabase().insertWithOnConflict("favorites",null,values,SQLiteDatabase.CONFLICT_REPLACE);}
    public void removeFavorite(String placeId){getWritableDatabase().delete("favorites","place_id=?",new String[]{placeId});}
    public boolean isFavorite(String placeId){try(Cursor c=getReadableDatabase().rawQuery("SELECT 1 FROM favorites WHERE place_id=?",new String[]{placeId})){return c.moveToFirst();}}
    public List<String> favoriteIds(){List<String> ids=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT place_id FROM favorites ORDER BY created_at DESC",null)){while(c.moveToNext())ids.add(c.getString(0));}return ids;}
}
