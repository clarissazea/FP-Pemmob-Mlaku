package com.tripmind.app;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import com.tripmind.app.databinding.ActivityMainBinding;
import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements SensorEventListener, LocationListener {
    private ActivityMainBinding binding;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private TripStore store;
    private final List<GeoPoint> track=new ArrayList<>();
    private LocationManager locationManager;
    private SensorManager sensorManager;
    private MapView map;
    private String tab="Home", mapTarget="";
    private TripPlanner.Plan currentPlan;
    private Location currentLocation;
    private boolean tracking=false;
    private long trackStart=0;
    private float stepBase=-1, steps=0, totalDistance=0, heading=0, acceleration=0, rotation=0;
    private TextView activityReadout;

    @Override public void onCreate(Bundle b){super.onCreate(b);binding=ActivityMainBinding.inflate(getLayoutInflater());setContentView(binding.getRoot());store=new TripStore(this);
        Configuration.getInstance().setUserAgentValue("TripMind-StudentProject/1.0 (com.tripmind.app)");
        locationManager=(LocationManager)getSystemService(LOCATION_SERVICE);sensorManager=(SensorManager)getSystemService(SENSOR_SERVICE);
        show("Home");requestCorePermissions();}
    private void requestCorePermissions(){List<String> p=new ArrayList<>();
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)p.add(Manifest.permission.ACCESS_FINE_LOCATION);
        if(Build.VERSION.SDK_INT>=29 && checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)!=PackageManager.PERMISSION_GRANTED)p.add(Manifest.permission.ACTIVITY_RECOGNITION);
        if(!p.isEmpty())requestPermissions(p.toArray(new String[0]),10);else startLocation();}
    @Override public void onRequestPermissionsResult(int code,@NonNull String[] perms,@NonNull int[] grants){super.onRequestPermissionsResult(code,perms,grants);if(code==10){startLocation();registerSensors();}else if(code==11 && grants.length>0 && grants[0]==PackageManager.PERMISSION_GRANTED)openCamera();}
    @Override protected void onResume(){super.onResume();if(map!=null)map.onResume();registerSensors();startLocation();}
    @Override protected void onPause(){if(map!=null)map.onPause();sensorManager.unregisterListener(this);locationManager.removeUpdates(this);super.onPause();}
    @Override protected void onDestroy(){io.shutdownNow();store.close();super.onDestroy();}
    private void startLocation(){if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)return;
        try{Location last=locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);if(last==null)last=locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);if(last!=null)currentLocation=last;
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER,4000,3,this);locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER,6000,5,this);
        }catch(Exception ignored){}
    }
    private void registerSensors(){if(Build.VERSION.SDK_INT>=29&&checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)!=PackageManager.PERMISSION_GRANTED)return;
        for(int type:new int[]{Sensor.TYPE_STEP_COUNTER,Sensor.TYPE_STEP_DETECTOR,Sensor.TYPE_ACCELEROMETER,Sensor.TYPE_GYROSCOPE,Sensor.TYPE_MAGNETIC_FIELD}){
            Sensor s=sensorManager.getDefaultSensor(type);if(s!=null)sensorManager.registerListener(this,s,SensorManager.SENSOR_DELAY_UI);
        }
    }
    @Override public void onLocationChanged(@NonNull Location location){currentLocation=location;
        if(tracking){GeoPoint p=new GeoPoint(location.getLatitude(),location.getLongitude());if(!track.isEmpty()){
            GeoPoint prev=track.get(track.size()-1);float[] d=new float[1];Location.distanceBetween(prev.getLatitude(),prev.getLongitude(),p.getLatitude(),p.getLongitude(),d);
            if(location.getAccuracy()<=40 && d[0]>=3 && d[0]<100)totalDistance+=d[0];}
            track.add(p);updateActivityReadout();}
    }
    @Override public void onSensorChanged(SensorEvent e){int t=e.sensor.getType();
        if(t==Sensor.TYPE_STEP_COUNTER){if(tracking){if(stepBase<0)stepBase=e.values[0];steps=Math.max(0,e.values[0]-stepBase);}}
        else if(t==Sensor.TYPE_STEP_DETECTOR && tracking && stepBase<0)steps+=e.values[0];
        else if(t==Sensor.TYPE_ACCELEROMETER)acceleration=(float)Math.sqrt(e.values[0]*e.values[0]+e.values[1]*e.values[1]+e.values[2]*e.values[2]);
        else if(t==Sensor.TYPE_GYROSCOPE)rotation=e.values[2];
        else if(t==Sensor.TYPE_MAGNETIC_FIELD)heading=(float)((Math.toDegrees(Math.atan2(e.values[1],e.values[0]))+360)%360);
        updateActivityReadout();
    }
    @Override public void onAccuracyChanged(Sensor s,int a){}
    private void updateActivityReadout(){if(activityReadout!=null && tab.equals("Activity"))activityReadout.setText(String.format(Locale.getDefault(),"%.0f langkah  ·  %.2f km  ·  %d menit",steps,totalDistance/1000,tracking?(SystemClock.elapsedRealtime()-trackStart)/60000:0));}
    private void show(String next){tab=next;activityReadout=null;if(map!=null){map.onPause();map=null;}binding.content.removeAllViews();binding.bottomNav.removeAllViews();
        switch(tab){case "Explore":showExplore();break;case "Plan":showPlanner();break;case "Result":showResult();break;case "Trips":showTrips();break;case "Activity":showActivity();break;default:showHome();}
        nav();}
    private void nav(){String[] labels={"Home","Explore","Plan","Trips","Activity"};String[] icons={"⌂","⌕","+","▤","◉"};
        for(int i=0;i<labels.length;i++){final String destination=labels[i];boolean selected=tab.equals(destination)||(tab.equals("Result")&&destination.equals("Plan"));
            LinearLayout item=Ui.column(this);item.setGravity(Gravity.CENTER);item.setBackground(selected?Ui.shape(0xFFEAF8DD,18,this):null);
            TextView icon=Ui.text(this,icons[i],25,selected?Ui.TEAL:Ui.MUTED,true);icon.setGravity(Gravity.CENTER);item.addView(icon);
            TextView label=Ui.text(this,labels[i],10,selected?Ui.TEAL:Ui.MUTED,selected);label.setGravity(Gravity.CENTER);item.addView(label);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,Ui.dp(this,59),1);p.setMargins(Ui.dp(this,3),0,Ui.dp(this,3),0);binding.bottomNav.addView(item,p);
            item.setOnClickListener(v->show(destination));}
    }
    private void setPage(LinearLayout page){binding.content.addView(Ui.scroll(this,page));}
    private void section(LinearLayout page,String title,String action,Runnable click){LinearLayout row=Ui.row(this);
        TextView t=Ui.text(this,title,18,Ui.INK,true);row.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        if(action!=null){TextView a=Ui.text(this,action,12,Ui.TEAL,true);row.addView(a);a.setOnClickListener(v->click.run());}page.addView(row);}
    private void showHome(){LinearLayout page=Ui.page(this);
        TextView eyebrow=Ui.text(this,"SELAMAT DATANG DI SURABAYA",11,Ui.TEAL,true);page.addView(eyebrow);
        page.addView(Ui.gap(this,6));TextView greeting=Ui.title(this,"Petualanganmu dimulai di sini ✨");page.addView(greeting);
        page.addView(Ui.gap(this,8));page.addView(Ui.caption(this,"Rencanakan jalan-jalan sesuai budget dan suasana hatimu."));page.addView(Ui.gap(this,22));
        LinearLayout search=Ui.row(this);search.setPadding(Ui.dp(this,16),0,Ui.dp(this,16),0);search.setBackground(Ui.shape(Ui.WHITE,16,this));
        search.addView(Ui.text(this,"⌕",23,Ui.MUTED,false));TextView hint=Ui.text(this,"  Mau pergi ke mana hari ini?",14,Ui.MUTED,false);search.addView(hint);
        page.addView(search,Ui.lp(this,-1,54));search.setOnClickListener(v->show("Plan"));page.addView(Ui.gap(this,22));
        FrameLayout hero=imageCard(R.drawable.surabaya_hero,210);
        LinearLayout overlay=Ui.column(this);overlay.setGravity(Gravity.BOTTOM);overlay.setPadding(Ui.dp(this,20),0,Ui.dp(this,20),Ui.dp(this,20));
        TextView tag=Ui.text(this,"✦  TRIPMIND AI PLANNER",11,Ui.LIME,true);overlay.addView(tag);overlay.addView(Ui.gap(this,6));
        TextView title=Ui.text(this,"Jelajahi Surabaya,\nsesuai caramu.",25,Ui.WHITE,true);overlay.addView(title);
        TextView sub=Ui.text(this,"Rute seru, makan enak, budget tetap aman.",12,Ui.WHITE,false);overlay.addView(Ui.gap(this,7));overlay.addView(sub);
        hero.addView(overlay,new FrameLayout.LayoutParams(-1,-1));page.addView(hero);hero.setOnClickListener(v->show("Plan"));page.addView(Ui.gap(this,27));
        section(page,"Destinasi populer","Lihat peta →",()->show("Explore"));page.addView(Ui.gap(this,13));
        HorizontalScrollView sc=new HorizontalScrollView(this);sc.setHorizontalScrollBarEnabled(false);LinearLayout cards=Ui.row(this);
        addDestinationCard(cards,R.drawable.tugu_pahlawan,"Tugu Pahlawan","Sejarah · Krembangan");
        addDestinationCard(cards,R.drawable.surabaya_kuliner,"Kuliner Surabaya","Rasa lokal yang khas");
        sc.addView(cards);page.addView(sc);page.addView(Ui.gap(this,25));section(page,"Mulai dengan budgetmu",null,null);page.addView(Ui.gap(this,11));
        LinearLayout budget=Ui.card(this);budget.addView(Ui.text(this,"Punya Rp300.000?",19,Ui.INK,true));budget.addView(Ui.gap(this,5));
        budget.addView(Ui.caption(this,"Termasuk makan siang dan malam. Lihat rencana yang cocok untukmu."));budget.addView(Ui.gap(this,14));
        android.widget.Button start=Ui.button(this,"Buat rencana perjalanan  →",true);budget.addView(start,Ui.lp(this,-1,48));start.setOnClickListener(v->show("Plan"));page.addView(budget);
        setPage(page);
    }
    private FrameLayout imageCard(int res,int height){FrameLayout f=new FrameLayout(this);f.setBackground(Ui.shape(Ui.TEAL,20,this));f.setClipToOutline(true);
        ImageView image=new ImageView(this);image.setImageResource(res);image.setScaleType(ImageView.ScaleType.CENTER_CROP);f.addView(image,new FrameLayout.LayoutParams(-1,-1));
        View shade=new View(this);shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x00000000,0x170D2927,0xDA092A2A}));f.addView(shade,new FrameLayout.LayoutParams(-1,-1));
        f.setLayoutParams(Ui.lp(this,-1,height));return f;}
    private void addDestinationCard(LinearLayout parent,int image,String name,String detail){FrameLayout f=imageCard(image,175);
        LinearLayout.LayoutParams p=Ui.lp(this,170,175);p.rightMargin=Ui.dp(this,12);parent.addView(f,p);
        LinearLayout labels=Ui.column(this);labels.setGravity(Gravity.BOTTOM);labels.setPadding(Ui.dp(this,12),0,Ui.dp(this,12),Ui.dp(this,13));
        labels.addView(Ui.text(this,name,16,Ui.WHITE,true));labels.addView(Ui.text(this,detail,11,Ui.WHITE,false));f.addView(labels,new FrameLayout.LayoutParams(-1,-1));
        f.setOnClickListener(v->{mapTarget=name.equals("Tugu Pahlawan")?"tugu":"";show("Explore");});}

    private void showPlanner(){LinearLayout page=Ui.page(this);page.addView(Ui.text(this,"✦  AI TRAVEL PLANNER",11,Ui.TEAL,true));page.addView(Ui.gap(this,7));
        page.addView(Ui.title(this,"Buat perjalananmu"));page.addView(Ui.gap(this,7));page.addView(Ui.caption(this,"Ceritakan keinginanmu. Kami bantu hitung rute, waktu, dan biaya."));page.addView(Ui.gap(this,22));
        LinearLayout form=Ui.card(this);Ui.addLabel(form,this,"Apa yang ingin kamu lakukan?");
        EditText prompt=Ui.input(this,"Contoh: wisata sejarah dan kuliner satu hari","Aku punya uang 300 ribu termasuk makan siang dan malam, sebaiknya ke mana?");
        form.addView(prompt,Ui.lp(this,-1,94));form.addView(Ui.gap(this,16));
        Ui.addLabel(form,this,"Total budget (Rp)");EditText budget=Ui.input(this,"300000","300000");budget.setInputType(InputType.TYPE_CLASS_NUMBER);form.addView(budget,Ui.lp(this,-1,52));
        form.addView(Ui.gap(this,16));Ui.addLabel(form,this,"Jumlah peserta");EditText people=Ui.input(this,"1","1");people.setInputType(InputType.TYPE_CLASS_NUMBER);form.addView(people,Ui.lp(this,-1,52));
        form.addView(Ui.gap(this,14));CheckBox lunch=new CheckBox(this);lunch.setText("Termasuk makan siang");lunch.setChecked(true);lunch.setTextColor(Ui.INK);form.addView(lunch);
        CheckBox dinner=new CheckBox(this);dinner.setText("Termasuk makan malam");dinner.setChecked(true);dinner.setTextColor(Ui.INK);form.addView(dinner);
        page.addView(form);page.addView(Ui.gap(this,14));
        android.widget.Button create=Ui.button(this,"Buat rencana  →",true);page.addView(create,Ui.lp(this,-1,52));
        create.setOnClickListener(v->{try{int b=Integer.parseInt(budget.getText().toString().trim()),n=Integer.parseInt(people.getText().toString().trim());
            currentPlan=TripPlanner.make(prompt.getText().toString(),b,n,lunch.isChecked(),dinner.isChecked(),null);show("Result");}
            catch(Exception e){toast("Isi budget dan jumlah peserta dengan angka yang valid.");}});
        page.addView(Ui.gap(this,10));android.widget.Button ai=Ui.button(this,"Buat dengan AI ✦",false);page.addView(ai,Ui.lp(this,-1,50));
        ai.setOnClickListener(v->{try{int b=Integer.parseInt(budget.getText().toString().trim()),n=Integer.parseInt(people.getText().toString().trim());
            if(b<=0||n<=0){toast("Budget dan peserta harus lebih dari nol.");return;}ai.setEnabled(false);ai.setText("AI sedang menyusun...");
            AiClient.generate(getBackendUrl(),prompt.getText().toString(),b,n,(ids,insight,error)->runOnUiThread(()->{
                ai.setEnabled(true);ai.setText("Buat dengan AI ✦");if(error!=null){toast("AI belum tersedia: "+error);return;}
                currentPlan=TripPlanner.make(prompt.getText().toString(),b,n,lunch.isChecked(),dinner.isChecked(),ids);
                currentPlan.insight=insight+"\n\n"+currentPlan.insight;show("Result");}));
            }catch(Exception e){toast("Isi budget dan jumlah peserta dengan benar.");}});
        page.addView(Ui.gap(this,11));page.addView(Ui.caption(this,"Harga katalog masih simulasi. AI memerlukan backend dan GEMINI_API_KEY; pengaturannya ada di Aktivitas."));
        setPage(page);
    }
    private void showResult(){LinearLayout page=Ui.page(this);page.addView(Ui.text(this,"✦  TRIPMIND ITINERARY",11,Ui.TEAL,true));page.addView(Ui.gap(this,7));
        page.addView(Ui.title(this,"Perjalanan untukmu"));page.addView(Ui.gap(this,6));page.addView(Ui.caption(this,"Ini rencana awal yang bisa kamu periksa sebelum berangkat."));page.addView(Ui.gap(this,18));
        android.widget.Button again=Ui.button(this,"Buat rencana baru",false);page.addView(again,Ui.lp(this,-1,44));again.setOnClickListener(v->show("Plan"));page.addView(Ui.gap(this,22));
        if(currentPlan!=null)renderPlan(page,currentPlan);setPage(page);}
    private void renderPlan(LinearLayout page,TripPlanner.Plan p){section(page,"Rencana terbaru",null,null);page.addView(Ui.gap(this,12));
        LinearLayout summary=Ui.card(this);summary.setBackground(Ui.shape(Ui.TEAL,20,this));
        summary.addView(Ui.text(this,p.source.toUpperCase(Locale.ROOT),11,Ui.LIME,true));summary.addView(Ui.gap(this,5));
        summary.addView(Ui.text(this,p.title,22,Ui.WHITE,true));summary.addView(Ui.gap(this,13));
        summary.addView(Ui.text(this,TripPlanner.money(p.total)+" / "+TripPlanner.money(p.budget),20,Ui.WHITE,true));
        summary.addView(Ui.text(this,(p.total<=p.budget?"Sisa budget "+TripPlanner.money(p.budget-p.total):"Melebihi budget "+TripPlanner.money(p.total-p.budget)),13,Ui.LIME,true));page.addView(summary);
        page.addView(Ui.gap(this,14));LinearLayout cost=Ui.card(this);cost.addView(Ui.text(this,"Rincian estimasi",16,Ui.INK,true));cost.addView(Ui.gap(this,11));
        costRow(cost,"Tiket wisata",p.tickets);costRow(cost,"Makan",p.food);costRow(cost,"Transportasi",p.transport);costRow(cost,"Cadangan",p.reserve);page.addView(cost);
        page.addView(Ui.gap(this,15));if(p.stops.isEmpty()){LinearLayout warning=Ui.card(this);warning.addView(Ui.text(this,p.insight,14,Ui.INK,false));page.addView(warning);return;}
        section(page,"Itinerary",null,null);page.addView(Ui.gap(this,10));for(TripPlanner.Stop stop:p.stops){LinearLayout item=Ui.row(this);item.setPadding(Ui.dp(this,13),Ui.dp(this,12),Ui.dp(this,13),Ui.dp(this,12));item.setBackground(Ui.shape(Ui.WHITE,16,this));
            TextView time=Ui.text(this,stop.time,12,Ui.TEAL,true);item.addView(time,Ui.lp(this,49,-2));LinearLayout info=Ui.column(this);
            info.addView(Ui.text(this,stop.title,14,Ui.INK,true));info.addView(Ui.text(this,stop.detail,11,Ui.MUTED,false));item.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            TextView price=Ui.text(this,TripPlanner.money(stop.cost),11,Ui.INK,true);item.addView(price);page.addView(item);page.addView(Ui.gap(this,7));}
        TextView note=Ui.caption(this,p.insight);Ui.addText(page,note,7,this);page.addView(Ui.gap(this,14));
        android.widget.Button mapButton=Ui.button(this,"Lihat destinasi di peta",false);page.addView(mapButton,Ui.lp(this,-1,48));mapButton.setOnClickListener(v->show("Explore"));
        page.addView(Ui.gap(this,8));android.widget.Button save=Ui.button(this,"Simpan perjalanan",true);page.addView(save,Ui.lp(this,-1,48));
        save.setOnClickListener(v->{store.save(p);toast("Perjalanan disimpan.");show("Trips");});}
    private void costRow(LinearLayout box,String label,int amount){LinearLayout row=Ui.row(this);TextView l=Ui.caption(this,label);row.addView(l,new LinearLayout.LayoutParams(0,-2,1));row.addView(Ui.text(this,TripPlanner.money(amount),13,Ui.INK,true));box.addView(row);box.addView(Ui.gap(this,8));}
    private void showTrips(){LinearLayout page=Ui.page(this);page.addView(Ui.title(this,"My Trips"));page.addView(Ui.gap(this,8));page.addView(Ui.caption(this,"Semua rencana perjalananmu tersimpan di perangkat."));page.addView(Ui.gap(this,21));
        List<TripPlanner.Plan> plans=store.all();if(plans.isEmpty()){LinearLayout empty=Ui.card(this);empty.addView(Ui.text(this,"Belum ada perjalanan ✦",18,Ui.INK,true));empty.addView(Ui.gap(this,7));empty.addView(Ui.caption(this,"Buat rencana pertamamu dan simpan di sini."));empty.addView(Ui.gap(this,13));
            android.widget.Button start=Ui.button(this,"Buat rencana",true);empty.addView(start,Ui.lp(this,-1,48));start.setOnClickListener(v->show("Plan"));page.addView(empty);}
        for(int i=0;i<plans.size();i++){int index=i;TripPlanner.Plan p=plans.get(i);FrameLayout card=imageCard(i%2==0?R.drawable.tugu_pahlawan:R.drawable.surabaya_kuliner,175);
            LinearLayout labels=Ui.column(this);labels.setGravity(Gravity.BOTTOM);labels.setPadding(Ui.dp(this,16),0,Ui.dp(this,16),Ui.dp(this,15));
            labels.addView(Ui.text(this,"SAVED TRIP  ·  "+new SimpleDateFormat("dd MMM yyyy",new Locale("id","ID")).format(new Date(p.createdAt)),11,Ui.LIME,true));
            labels.addView(Ui.gap(this,4));labels.addView(Ui.text(this,p.title,20,Ui.WHITE,true));
            labels.addView(Ui.text(this,p.stops.size()+" kegiatan  ·  "+TripPlanner.money(p.total),12,Ui.WHITE,false));card.addView(labels,new FrameLayout.LayoutParams(-1,-1));
            page.addView(card);card.setOnClickListener(v->{currentPlan=p;show("Result");});card.setOnLongClickListener(v->{new AlertDialog.Builder(this).setMessage("Hapus perjalanan ini?").setNegativeButton("Batal",null).setPositiveButton("Hapus",(d,w)->{store.delete(index);show("Trips");}).show();return true;});
            page.addView(Ui.gap(this,12));}setPage(page);}

    private void showActivity(){LinearLayout page=Ui.page(this);page.addView(Ui.title(this,"Aktivitas & sensor"));page.addView(Ui.gap(this,7));page.addView(Ui.caption(this,"Catat perjalanan saat aplikasi terbuka."));page.addView(Ui.gap(this,21));
        LinearLayout stats=Ui.card(this);stats.setBackground(Ui.shape(Ui.TEAL,20,this));stats.addView(Ui.text(this,"PERJALANAN AKTIF",11,Ui.LIME,true));stats.addView(Ui.gap(this,8));
        activityReadout=Ui.text(this,"",20,Ui.WHITE,true);stats.addView(activityReadout);updateActivityReadout();page.addView(stats);page.addView(Ui.gap(this,11));
        android.widget.Button toggle=Ui.button(this,tracking?"Selesai perjalanan":"Mulai tracking",true);page.addView(toggle,Ui.lp(this,-1,50));
        toggle.setOnClickListener(v->{if(!tracking){tracking=true;trackStart=SystemClock.elapsedRealtime();stepBase=-1;steps=0;totalDistance=0;track.clear();toast("Tracking dimulai. Tetap buka aplikasi.");}
            else {tracking=false;toast("Tracking selesai: "+String.format(Locale.getDefault(),"%.2f km, %.0f langkah",totalDistance/1000,steps));}show("Activity");});
        page.addView(Ui.gap(this,22));section(page,"Sensor perangkat",null,null);page.addView(Ui.gap(this,11));
        LinearLayout sensors=Ui.card(this);sensorLine(sensors,"GPS",currentLocation==null?"Belum ada lokasi":String.format(Locale.US,"%.5f, %.5f",currentLocation.getLatitude(),currentLocation.getLongitude()));
        sensorLine(sensors,"Step counter",sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)==null?"Tidak tersedia":"Tersedia");
        sensorLine(sensors,"Step detector",sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)==null?"Tidak tersedia":"Tersedia");
        sensorLine(sensors,"Accelerometer",sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)==null?"Tidak tersedia":String.format(Locale.US,"%.1f m/s²",acceleration));
        sensorLine(sensors,"Gyroscope",sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)==null?"Tidak tersedia":String.format(Locale.US,"%.2f rad/s",rotation));
        sensorLine(sensors,"Magnetometer",sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)==null?"Tidak tersedia":String.format(Locale.US,"%.0f° (indikatif)",heading));page.addView(sensors);
        page.addView(Ui.gap(this,20));section(page,"Kamera",null,null);page.addView(Ui.gap(this,10));
        android.widget.Button camera=Ui.button(this,"Ambil foto perjalanan",false);page.addView(camera,Ui.lp(this,-1,48));camera.setOnClickListener(v->{if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.CAMERA},11);else openCamera();});
        page.addView(Ui.gap(this,21));section(page,"Pengaturan AI",null,null);page.addView(Ui.gap(this,10));
        LinearLayout config=Ui.card(this);config.addView(Ui.caption(this,"Alamat backend. Emulator Android Studio: http://10.0.2.2:8787"));config.addView(Ui.gap(this,10));
        EditText url=Ui.input(this,"http://10.0.2.2:8787",getBackendUrl());url.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);config.addView(url,Ui.lp(this,-1,50));config.addView(Ui.gap(this,10));
        android.widget.Button save=Ui.button(this,"Simpan alamat backend",false);config.addView(save,Ui.lp(this,-1,44));save.setOnClickListener(v->{getSharedPreferences("settings",MODE_PRIVATE).edit().putString("backend",url.getText().toString().trim()).apply();toast("Alamat backend disimpan.");});page.addView(config);
        setPage(page);
    }
    private void sensorLine(LinearLayout box,String name,String value){LinearLayout row=Ui.row(this);row.addView(Ui.text(this,name,13,Ui.INK,true),new LinearLayout.LayoutParams(0,-2,1));row.addView(Ui.text(this,value,12,Ui.MUTED,false));box.addView(row);box.addView(Ui.gap(this,11));}
    private String getBackendUrl(){return getSharedPreferences("settings",MODE_PRIVATE).getString("backend","http://10.0.2.2:8787");}
    private void openCamera(){try{Intent i=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);startActivityForResult(i,30);}catch(Exception e){toast("Aplikasi kamera tidak tersedia.");}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==30&&result==RESULT_OK&&data!=null){Object image=data.getExtras()==null?null:data.getExtras().get("data");
        if(image instanceof Bitmap){ImageView preview=new ImageView(this);preview.setImageBitmap((Bitmap)image);preview.setAdjustViewBounds(true);new AlertDialog.Builder(this).setTitle("Foto perjalanan").setView(preview).setPositiveButton("Selesai",null).show();}}}

    private void showExplore(){FrameLayout root=new FrameLayout(this);binding.content.addView(root);
        map=new MapView(this);map.setTileSource(new org.osmdroid.tileprovider.tilesource.XYTileSource("OpenStreetMap",0,19,256,".png",new String[]{"https://tile.openstreetmap.org/"}));
        map.setMultiTouchControls(true);map.getController().setZoom(12.5);map.getController().setCenter(new GeoPoint(-7.2575,112.7521));root.addView(map,new FrameLayout.LayoutParams(-1,-1));
        List<TripPlanner.Place> mapPlaces=new ArrayList<>(TripPlanner.PLACES);mapPlaces.add(TripPlanner.LUNCH);mapPlaces.add(TripPlanner.DINNER);
        for(TripPlanner.Place place:mapPlaces){Marker marker=new Marker(map);marker.setPosition(new GeoPoint(place.lat,place.lon));marker.setIcon(pin(Ui.LIME));marker.setTitle(place.name);marker.setSnippet(place.category+" · harga demo "+TripPlanner.money(place.estimatedPrice));
            marker.setOnMarkerClickListener((m,view)->{mapTarget=place.id;m.showInfoWindow();return true;});map.getOverlays().add(marker);}
        if(currentLocation!=null && locationNearSurabaya()){Marker self=new Marker(map);self.setPosition(new GeoPoint(currentLocation.getLatitude(),currentLocation.getLongitude()));self.setIcon(pin(Ui.TEAL));self.setTitle("Posisiku");map.getOverlays().add(self);map.getController().setCenter(self.getPosition());}
        LinearLayout top=Ui.column(this);top.setPadding(Ui.dp(this,18),Ui.dp(this,14),Ui.dp(this,18),Ui.dp(this,14));top.setBackground(Ui.shape(Ui.WHITE,20,this));top.setElevation(Ui.dp(this,3));
        top.addView(Ui.text(this,"Jelajahi Surabaya",20,Ui.INK,true));top.addView(Ui.caption(this,"Ketuk pin untuk melihat destinasi · © OpenStreetMap contributors"));
        FrameLayout.LayoutParams topLp=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);topLp.setMargins(Ui.dp(this,15),Ui.dp(this,15),Ui.dp(this,15),0);root.addView(top,topLp);
        LinearLayout bottom=Ui.column(this);bottom.setPadding(Ui.dp(this,14),Ui.dp(this,13),Ui.dp(this,14),Ui.dp(this,13));bottom.setBackground(Ui.shape(Ui.WHITE,18,this));bottom.setElevation(Ui.dp(this,4));
        TextView status=Ui.text(this,"Pilih pin, lalu tampilkan rute kendaraan dari lokasi GPS.",12,Ui.MUTED,false);bottom.addView(status);bottom.addView(Ui.gap(this,8));
        android.widget.Button route=Ui.button(this,"Tampilkan rute & jarak",true);bottom.addView(route,Ui.lp(this,-1,46));
        route.setOnClickListener(v->{TripPlanner.Place dest=TripPlanner.find(mapTarget);if(dest==null && currentPlan!=null)for(TripPlanner.Stop s:currentPlan.stops){dest=TripPlanner.find(s.placeId);if(dest!=null)break;}
            if(dest==null){toast("Ketuk salah satu pin destinasi.");return;}if(currentLocation==null){toast("Tunggu lokasi GPS atau aktifkan lokasi emulator.");return;}
            if(!locationNearSurabaya()){toast("Atur lokasi emulator/perangkat ke Surabaya untuk mencoba rute.");return;}
            TripPlanner.Place target=dest;status.setText("Mengambil rute...");requestRoute(target,status);});
        FrameLayout.LayoutParams bottomLp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);bottomLp.setMargins(Ui.dp(this,15),0,Ui.dp(this,15),Ui.dp(this,18));root.addView(bottom,bottomLp);
        map.onResume();}
    private boolean locationNearSurabaya(){if(currentLocation==null)return false;float[] distance=new float[1];Location.distanceBetween(currentLocation.getLatitude(),currentLocation.getLongitude(),-7.2575,112.7521,distance);return distance[0]<50000;}
    private BitmapDrawable pin(int color){int w=Ui.dp(this,32),h=Ui.dp(this,44);Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);paint.setColor(color);Path path=new Path();path.moveTo(w/2f,h-2);path.cubicTo(w*.31f,h*.68f,w*.08f,h*.46f,w*.08f,h*.30f);
        path.cubicTo(w*.08f,h*.03f,w*.92f,h*.03f,w*.92f,h*.30f);path.cubicTo(w*.92f,h*.46f,w*.69f,h*.68f,w/2f,h-2);path.close();canvas.drawPath(path,paint);
        paint.setColor(color==Ui.TEAL?Ui.LIME:Ui.TEAL);canvas.drawCircle(w/2f,h*.32f,w*.13f,paint);return new BitmapDrawable(getResources(),bitmap);}
    private void requestRoute(TripPlanner.Place target,TextView status){Location origin=currentLocation;
        io.execute(()->{try{String url=String.format(Locale.US,"https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",origin.getLongitude(),origin.getLatitude(),target.lon,target.lat);
            HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(10000);c.setReadTimeout(12000);c.setRequestProperty("User-Agent","TripMind-StudentProject/1.0");
            if(c.getResponseCode()!=200)throw new Exception("routing HTTP "+c.getResponseCode());StringBuilder raw=new StringBuilder();try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()))){String line;while((line=r.readLine())!=null)raw.append(line);}c.disconnect();
            JSONObject route=new JSONObject(raw.toString()).getJSONArray("routes").getJSONObject(0);double km=route.getDouble("distance")/1000, minutes=route.getDouble("duration")/60;
            JSONArray coordinates=route.getJSONObject("geometry").getJSONArray("coordinates");ArrayList<GeoPoint> points=new ArrayList<>();for(int i=0;i<coordinates.length();i++){JSONArray pair=coordinates.getJSONArray(i);points.add(new GeoPoint(pair.getDouble(1),pair.getDouble(0)));}
            runOnUiThread(()->{if(map==null||!tab.equals("Explore"))return;Polyline line=new Polyline();line.setPoints(points);line.getOutlinePaint().setColor(Ui.TEAL);line.getOutlinePaint().setStrokeWidth(Ui.dp(this,5));map.getOverlays().add(line);
                map.zoomToBoundingBox(org.osmdroid.util.BoundingBox.fromGeoPoints(points),true,Ui.dp(this,70));map.invalidate();status.setText(String.format(Locale.getDefault(),"Ke %s · %.1f km · %.0f menit (kendaraan)",target.name,km,minutes));});
        }catch(Exception e){runOnUiThread(()->status.setText("Rute tidak tersedia. Periksa koneksi internet."));}});}
    private void toast(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
}
