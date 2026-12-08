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
    public TripStore(Context c){super(c,"tripmind.db",null,1);}
    @Override public void onCreate(SQLiteDatabase db){db.execSQL("CREATE TABLE trips (id INTEGER PRIMARY KEY AUTOINCREMENT, created_at INTEGER NOT NULL, data TEXT NOT NULL)");}
    @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){}
    public List<TripPlanner.Plan> all(){List<TripPlanner.Plan> result=new ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT data FROM trips ORDER BY id DESC",null)){
            while(c.moveToNext())try{result.add(TripPlanner.Plan.fromJson(new JSONObject(c.getString(0))));}catch(Exception ignored){}
        }return result;}
    public void save(TripPlanner.Plan plan){try{ContentValues values=new ContentValues();values.put("created_at",plan.createdAt);values.put("data",plan.toJson().toString());getWritableDatabase().insertOrThrow("trips",null,values);}catch(Exception ignored){}}
    public void delete(int index){try(Cursor c=getReadableDatabase().rawQuery("SELECT id FROM trips ORDER BY id DESC LIMIT 1 OFFSET ?",new String[]{String.valueOf(index)})){
            if(c.moveToFirst())getWritableDatabase().delete("trips","id=?",new String[]{String.valueOf(c.getLong(0))});}}
}
