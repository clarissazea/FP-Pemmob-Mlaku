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
    private Polyline routeLine;
    private int routeRequest=0;
    private String tab="Home", mapTarget="";
    private TripPlanner.Plan currentPlan;
    private final List<TripPlanner.Plan> generatedPlans=new ArrayList<>();
    private final List<TripPlanner.Plan> alternatives=new ArrayList<>();
    private String budgetMode="Maksimalkan Budget";
    private Location currentLocation;
    private boolean tracking=false;
    private long trackStart=0;
    private float stepBase=-1, steps=0, totalDistance=0, heading=0, acceleration=0, rotation=0;
    private TextView activityReadout;

    @Override public void onCreate(Bundle b){super.onCreate(b);binding=ActivityMainBinding.inflate(getLayoutInflater());setContentView(binding.getRoot());store=new TripStore(this);restoreGenerated();
        Configuration.getInstance().setUserAgentValue("Mlaku-StudentProject/1.0 (com.tripmind.app)");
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
    private void show(String next){tab=next;activityReadout=null;if(map!=null){map.onPause();map=null;routeLine=null;routeRequest++;}binding.content.removeAllViews();binding.bottomNav.removeAllViews();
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
        TextView tag=Ui.text(this,"✦  MLAKU AI PLANNER",11,Ui.LIME,true);overlay.addView(tag);overlay.addView(Ui.gap(this,6));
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
        EditText prompt=Ui.input(this,"Contoh: Aku punya uang 300 include makan siang dan malam, aku sebaiknya ke mana?","");
        if(currentPlan!=null)prompt.setText(currentPlan.prompt);form.addView(prompt,Ui.lp(this,-1,94));form.addView(Ui.gap(this,16));
        Ui.addLabel(form,this,"Total budget (Rp)");EditText budget=Ui.input(this,"300000","300000");if(currentPlan!=null)budget.setText(String.valueOf(currentPlan.budget));budget.setInputType(InputType.TYPE_CLASS_NUMBER);form.addView(budget,Ui.lp(this,-1,52));
        form.addView(Ui.gap(this,16));Ui.addLabel(form,this,"Jumlah peserta");EditText people=Ui.input(this,"1","1");if(currentPlan!=null)people.setText(String.valueOf(currentPlan.people));people.setInputType(InputType.TYPE_CLASS_NUMBER);form.addView(people,Ui.lp(this,-1,52));
        form.addView(Ui.gap(this,14));CheckBox lunch=new CheckBox(this);lunch.setText("Termasuk makan siang");lunch.setChecked(currentPlan==null||currentPlan.stops.isEmpty()||TripPlanner.hasMeal(currentPlan,"Makan siang"));lunch.setTextColor(Ui.INK);form.addView(lunch);
        CheckBox dinner=new CheckBox(this);dinner.setText("Termasuk makan malam");dinner.setChecked(currentPlan==null||currentPlan.stops.isEmpty()||TripPlanner.hasMeal(currentPlan,"Makan malam"));dinner.setTextColor(Ui.INK);form.addView(dinner);
        form.addView(Ui.gap(this,12));Ui.addLabel(form,this,"Kategori wisata (boleh lebih dari satu)");
        form.addView(Ui.caption(this,"Kosongkan untuk rekomendasi bebas. Kategori terpilih wajib masuk rencana jika memungkinkan."));
        final TripSchedule.Options prior=currentPlan==null?new TripSchedule.Options():currentPlan.options;
        final List<CheckBox> categoryChecks=new ArrayList<>();
        for(String category:TripSchedule.CATEGORIES){CheckBox cb=new CheckBox(this);cb.setText(category);cb.setTextColor(Ui.INK);cb.setChecked(prior.categories.contains(category));form.addView(cb);categoryChecks.add(cb);}
        Ui.addLabel(form,this,"Jam mulai dan selesai (HH:mm)");
        LinearLayout hours=Ui.row(this);EditText start=Ui.input(this,"09:00",TripSchedule.clock(prior.start));EditText end=Ui.input(this,"21:00",TripSchedule.clock(prior.end));hours.addView(start,new LinearLayout.LayoutParams(0,Ui.dp(this,52),1));hours.addView(end,new LinearLayout.LayoutParams(0,Ui.dp(this,52),1));form.addView(hours);
        Ui.addLabel(form,this,"Lokasi awal");android.widget.Spinner origin=new android.widget.Spinner(this);List<String> originNames=new ArrayList<>();originNames.add("Pusat Surabaya (asumsi)");originNames.add("GPS saat ini");for(TripPlanner.Place place:TripPlanner.PLACES)originNames.add(place.name);origin.setAdapter(new android.widget.ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,originNames));int oi=originNames.indexOf(prior.origin);origin.setSelection(Math.max(0,oi));form.addView(origin,Ui.lp(this,-1,48));
        Ui.addLabel(form,this,"Transportasi");android.widget.Spinner transport=new android.widget.Spinner(this);transport.setAdapter(new android.widget.ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,TripSchedule.TRANSPORT));transport.setSelection(Math.max(0,java.util.Arrays.asList(TripSchedule.TRANSPORT).indexOf(prior.transport)));form.addView(transport,Ui.lp(this,-1,48));
        java.util.function.Supplier<TripSchedule.Options> options=()->{TripSchedule.Options o=new TripSchedule.Options();for(CheckBox cb:categoryChecks)if(cb.isChecked())o.categories.add(cb.getText().toString());if(o.categories.isEmpty())o.categories.addAll(TripSchedule.infer(prompt.getText().toString()).categories);o.start=TripSchedule.parse(start.getText().toString());o.end=TripSchedule.parse(end.getText().toString());if(o.end<=o.start)throw new IllegalArgumentException("Jam selesai harus setelah jam mulai.");o.transport=transport.getSelectedItem().toString();int idx=origin.getSelectedItemPosition();o.origin=originNames.get(idx);if(idx==1){if(!locationNearSurabaya())throw new IllegalArgumentException("GPS belum tersedia di Surabaya. Pilih lokasi awal lain.");o.lat=currentLocation.getLatitude();o.lon=currentLocation.getLongitude();}else if(idx>=2){TripPlanner.Place place=TripPlanner.PLACES.get(idx-2);o.lat=place.lat;o.lon=place.lon;}return o;};
        Ui.addLabel(form,this,"Gaya penggunaan anggaran");
        android.widget.Spinner mode=new android.widget.Spinner(this);String[] modes={"Maksimalkan Budget","Seimbang","Hemat"};
        mode.setAdapter(new android.widget.ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,modes));
        mode.setSelection(budgetMode.equals("Hemat")?2:budgetMode.equals("Seimbang")?1:0);form.addView(mode,Ui.lp(this,-1,48));
        android.widget.Button readPrompt=Ui.button(this,"Ambil budget dari cerita",false);form.addView(readPrompt,Ui.lp(this,-1,44));form.addView(Ui.caption(this,"Budget total dan centang makan pada form menjadi acuan akhir. Ubah sesuai kebutuhan."));
        readPrompt.setOnClickListener(v->{try{int b=TripPlanner.parseBudget(prompt.getText().toString(),Integer.parseInt(budget.getText().toString().trim()));budget.setText(String.valueOf(b));toast("Budget diisi dari cerita jika ditemukan.");}catch(Exception e){toast("Isi angka budget yang valid.");}});
        prompt.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){}public void afterTextChanged(android.text.Editable text){try{int prior=Integer.parseInt(budget.getText().toString().trim());int parsed=TripPlanner.parseBudget(text.toString(),prior);if(parsed!=prior)budget.setText(String.valueOf(parsed));}catch(Exception ignored){}}});
        page.addView(form);page.addView(Ui.gap(this,14));
        android.widget.Button create=Ui.button(this,"Buat rencana  →",true);page.addView(create,Ui.lp(this,-1,52));
        create.setOnClickListener(v->{try{int b=Integer.parseInt(budget.getText().toString().trim()),n=Integer.parseInt(people.getText().toString().trim());
            budgetMode=mode.getSelectedItem().toString();generatePlans(prompt.getText().toString(),b,n,lunch.isChecked(),dinner.isChecked(),null,budgetMode,options.get());}
            catch(Exception e){toast(e.getMessage()==null?"Periksa budget, peserta, jam dan lokasi.":e.getMessage());}});
        page.addView(Ui.gap(this,10));android.widget.Button ai=Ui.button(this,"Buat dengan AI ✦",false);page.addView(ai,Ui.lp(this,-1,50));
        ai.setOnClickListener(v->{try{int b=Integer.parseInt(budget.getText().toString().trim()),n=Integer.parseInt(people.getText().toString().trim());
            if(b<=0||n<=0||b>100000000||n>100){toast("Budget atau peserta di luar batas.");return;}final TripSchedule.Options selectedOptions=options.get();final String request=prompt.getText().toString();final boolean includeLunch=lunch.isChecked(),includeDinner=dinner.isChecked();final String chosenMode=mode.getSelectedItem().toString();ai.setEnabled(false);ai.setText("AI sedang menyusun...");
            AiClient.generate(getBackendUrl(),request,b,n,(ids,insight,error)->runOnUiThread(()->{
                ai.setEnabled(true);ai.setText("Buat dengan AI ✦");if(error!=null)toast("AI belum tersedia, memakai perencana lokal.");
                budgetMode=chosenMode;generatePlans(request,b,n,includeLunch,includeDinner,error==null?ids:null,chosenMode,selectedOptions);}));
            }catch(Exception e){toast(e.getMessage()==null?"Periksa input perjalanan.":e.getMessage());}});
        page.addView(Ui.gap(this,11));page.addView(Ui.caption(this,"Harga katalog masih simulasi. AI memerlukan backend dan GEMINI_API_KEY; pengaturannya ada di Aktivitas."));
        setPage(page);
    }
    private void restoreGenerated(){try{JSONArray arr=new JSONArray(getSharedPreferences("planner_history",MODE_PRIVATE).getString("plans","[]"));for(int i=0;i<arr.length();i++)generatedPlans.add(TripPlanner.Plan.fromJson(arr.getJSONObject(i)));}catch(Exception ignored){}}
    private void rememberPlan(TripPlanner.Plan p){if(!p.stops.isEmpty()){try{generatedPlans.add(TripPlanner.Plan.fromJson(p.toJson()));while(generatedPlans.size()>40)generatedPlans.remove(0);JSONArray arr=new JSONArray();for(TripPlanner.Plan old:generatedPlans)arr.put(old.toJson());getSharedPreferences("planner_history",MODE_PRIVATE).edit().putString("plans",arr.toString()).apply();}catch(Exception ignored){}}}
    private List<TripPlanner.Plan> recentPlans(){List<TripPlanner.Plan> h=new ArrayList<>(generatedPlans);h.addAll(store.all());return h;}
    private void generatePlans(String prompt,int b,int n,boolean lunch,boolean dinner,List<String> ids,String mode,TripSchedule.Options options){
        if(b<=0||b>100000000||n<=0||n>100){toast("Budget atau peserta di luar batas.");return;}
        final List<TripPlanner.Plan> h=recentPlans();
        AlertDialog loading=new AlertDialog.Builder(this).setTitle("Menyusun itinerary").setMessage("Mencari kombinasi destinasi dan anggaran yang sesuai...").setCancelable(false).create();loading.show();
        io.execute(()->{try{TripPlanner.Plan primary=TripPlanner.make(prompt,b,n,lunch,dinner,ids,mode,h,options);List<TripPlanner.Plan> result=new ArrayList<>();h.add(primary);
            if(!primary.stops.isEmpty())for(String other:new String[]{"Hemat","Seimbang","Maksimalkan Budget"})if(!other.equals(mode)){TripPlanner.Plan alt=TripPlanner.make(prompt,b,n,lunch,dinner,ids,other,h,options);boolean duplicate=false;for(TripPlanner.Plan old:result)if(TripPlanner.signature(old).equals(TripPlanner.signature(alt)))duplicate=true;if(!alt.stops.isEmpty()&&!duplicate&&!TripPlanner.signature(alt).equals(TripPlanner.signature(primary))){result.add(alt);h.add(alt);}}
            runOnUiThread(()->{if(isFinishing()||isDestroyed())return;loading.dismiss();alternatives.clear();alternatives.addAll(result);currentPlan=primary;rememberPlan(primary);for(TripPlanner.Plan alt:result)rememberPlan(alt);show("Result");});
        }catch(Exception e){runOnUiThread(()->{if(isFinishing()||isDestroyed())return;loading.dismiss();toast("Rencana gagal dibuat. Periksa input.");});}});
    }
    private void regenerate(TripPlanner.Plan p,String mode){generatePlans(p.prompt,p.budget,p.people,TripPlanner.hasMeal(p,"Makan siang"),TripPlanner.hasMeal(p,"Makan malam"),null,mode,p.options);}
    private void changeStop(TripPlanner.Plan plan,TripPlanner.Stop stop){List<TripPlanner.Place> choices=TripPlanner.replacements(plan,stop);if(choices.isEmpty()){toast("Belum ada alternatif dalam budget.");return;}
        String[] names=new String[choices.size()];for(int i=0;i<choices.size();i++){TripPlanner.Place place=choices.get(i);names[i]=place.name+" · "+TripPlanner.money(place.estimatedPrice*plan.people)+" (est.)";}
        new AlertDialog.Builder(this).setTitle(TripPlanner.meal(stop)?"Ganti tempat makan":"Ganti destinasi").setItems(names,(dialog,index)->{TripPlanner.replace(plan,stop,choices.get(index));rememberPlan(plan);show("Result");}).setNegativeButton("Batal",null).show();
    }
    private void addStop(TripPlanner.Plan plan){List<TripPlanner.Place> choices=TripPlanner.additions(plan);if(choices.isEmpty()){toast("Tidak ada slot atau budget tambahan.");return;}String[] names=new String[choices.size()];for(int i=0;i<choices.size();i++)names[i]=choices.get(i).name+" · "+TripPlanner.money(choices.get(i).estimatedPrice*plan.people);new AlertDialog.Builder(this).setTitle("Tambah destinasi").setItems(names,(d,i)->{TripPlanner.add(plan,choices.get(i));rememberPlan(plan);show("Result");}).setNegativeButton("Batal",null).show();}
    private void showResult(){LinearLayout page=Ui.page(this);page.addView(Ui.text(this,"✦  MLAKU ITINERARY",11,Ui.TEAL,true));page.addView(Ui.gap(this,7));
        page.addView(Ui.title(this,"Perjalanan untukmu"));page.addView(Ui.gap(this,6));page.addView(Ui.caption(this,"Jadwal, lokasi, dan biaya per kunjungan. Scroll untuk rincian serta alternatif."));page.addView(Ui.gap(this,18));
        android.widget.Button again=Ui.button(this,"Buat rencana baru",false);page.addView(again,Ui.lp(this,-1,44));again.setOnClickListener(v->show("Plan"));page.addView(Ui.gap(this,22));
        if(currentPlan!=null){
            renderPlan(page,currentPlan);
            if(!currentPlan.stops.isEmpty()){
                TripPlanner.Plan active=currentPlan;
                page.addView(Ui.gap(this,12));android.widget.Button add=Ui.button(this,"Tambah destinasi",false);page.addView(add,Ui.lp(this,-1,46));add.setOnClickListener(v->addStop(active));
                if(!alternatives.isEmpty()){page.addView(Ui.gap(this,18));section(page,"Alternatif perjalanan",null,null);for(TripPlanner.Plan alt:new ArrayList<>(alternatives))if(alt!=active){page.addView(Ui.gap(this,8));LinearLayout preview=Ui.card(this);preview.addView(Ui.text(this,alt.mode+" · "+TripPlanner.money(alt.total),16,Ui.INK,true));preview.addView(Ui.caption(this,"Sisa "+TripPlanner.money(alt.budget-alt.total)+" · "+alt.stops.size()+" kegiatan"));StringBuilder destinations=new StringBuilder();for(TripPlanner.Stop st:alt.stops){if(destinations.length()>0)destinations.append("\n");destinations.append(st.time).append(" – ").append(st.endTime).append(" · ").append(st.title).append(" · ").append(TripPlanner.money(st.cost));}preview.addView(Ui.caption(this,destinations.toString()));android.widget.Button choice=Ui.button(this,"Pilih rencana ini",false);preview.addView(choice,Ui.lp(this,-1,42));page.addView(preview);choice.setOnClickListener(v->{alternatives.remove(alt);alternatives.add(active);currentPlan=alt;show("Result");});}}
            }
        }setPage(page);}
    private void renderPlan(LinearLayout page,TripPlanner.Plan p){section(page,"Rencana terbaru",null,null);page.addView(Ui.gap(this,12));
        LinearLayout summary=Ui.card(this);summary.setBackground(Ui.shape(Ui.TEAL,20,this));
        summary.addView(Ui.text(this,p.source.toUpperCase(Locale.ROOT),11,Ui.LIME,true));summary.addView(Ui.gap(this,5));
        summary.addView(Ui.text(this,p.title,22,Ui.WHITE,true));summary.addView(Ui.text(this,p.mode,12,Ui.LIME,true));summary.addView(Ui.gap(this,13));
        summary.addView(Ui.text(this,TripPlanner.money(p.total)+" / "+TripPlanner.money(p.budget),20,Ui.WHITE,true));
        summary.addView(Ui.text(this,(p.total<=p.budget?"Sisa budget "+TripPlanner.money(p.budget-p.total):"Melebihi budget "+TripPlanner.money(p.total-p.budget)),13,Ui.LIME,true));android.widget.ProgressBar bar=new android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);int percent=p.budget>0?(int)Math.round(100.0*p.total/p.budget):0;bar.setProgress(Math.min(100,percent));bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.LIME));summary.addView(bar,Ui.lp(this,-1,12));summary.addView(Ui.text(this,percent+"% dialokasikan (termasuk cadangan)",12,Ui.WHITE,false));page.addView(summary);
        page.addView(Ui.gap(this,15));if(p.stops.isEmpty()){LinearLayout warning=Ui.card(this);warning.addView(Ui.text(this,p.insight,14,Ui.INK,false));page.addView(warning);return;}
        section(page,"Jadwal perjalanan",null,null);page.addView(Ui.caption(this,"Berangkat "+TripSchedule.clock(p.options.start)+" • "+p.options.origin+" • "+p.options.transport+" • selesai paling lambat "+TripSchedule.clock(p.options.end)));page.addView(Ui.caption(this,"Ketuk untuk mengganti; tekan lama destinasi untuk menghapus. Kebutuhan makan tetap dipertahankan."));page.addView(Ui.gap(this,10));for(TripPlanner.Stop stop:p.stops){LinearLayout item=Ui.row(this);item.setPadding(Ui.dp(this,13),Ui.dp(this,12),Ui.dp(this,13),Ui.dp(this,12));item.setBackground(Ui.shape(Ui.WHITE,16,this));
            TextView time=Ui.text(this,stop.time+(stop.endTime.isEmpty()?"":"\n– "+stop.endTime),13,Ui.TEAL,true);item.addView(time,Ui.lp(this,65,-2));LinearLayout info=Ui.column(this);
            info.addView(Ui.text(this,stop.title,14,Ui.INK,true));TripPlanner.Place place=TripPlanner.find(stop.placeId);info.addView(Ui.text(this,stop.detail,12,Ui.MUTED,false));if(place!=null)info.addView(Ui.caption(this,"Lokasi: "+place.area+", Surabaya"));info.addView(Ui.caption(this,TripSchedule.activity(stop)));if(stop.durationMinutes>0)info.addView(Ui.caption(this,stop.durationMinutes+" menit kunjungan · perjalanan ±"+stop.travelMinutes+" menit (estimasi)"));info.addView(Ui.text(this,TripPlanner.money(stop.cost)+" · estimasi total",13,Ui.TEAL,true));item.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            item.setOnClickListener(v->changeStop(p,stop));item.setContentDescription(stop.title+", ketuk untuk mengganti");item.setOnLongClickListener(v->{if(TripPlanner.meal(stop)){toast("Ubah kebutuhan makan di form rencana.");return true;}new AlertDialog.Builder(this).setTitle("Hapus destinasi?").setMessage(stop.title).setPositiveButton("Hapus",(d,w)->{if(TripPlanner.remove(p,stop)){rememberPlan(p);show("Result");}else toast("Destinasi diperlukan untuk memenuhi kategori atau jadwal.");}).setNegativeButton("Batal",null).show();return true;});page.addView(item);page.addView(Ui.gap(this,7));}
        {TripPlanner.Plan active=p;android.widget.Button next=Ui.button(this,"Cari rencana lain",false);page.addView(next,Ui.lp(this,-1,46));next.setOnClickListener(v->regenerate(active,active.mode));page.addView(Ui.gap(this,8));android.widget.Button optimize=Ui.button(this,"Optimalkan budget",false);page.addView(optimize,Ui.lp(this,-1,46));optimize.setOnClickListener(v->regenerate(active,"Maksimalkan Budget"));page.addView(Ui.gap(this,15));}
        page.addView(Ui.gap(this,14));LinearLayout cost=Ui.card(this);cost.addView(Ui.text(this,"Rincian estimasi",16,Ui.INK,true));cost.addView(Ui.gap(this,11));
        costRow(cost,"Tiket / aktivitas wisata",p.tickets);if(p.shoppingAllowance>0){costRow(cost,"Belanja opsional (alokasi)",p.shoppingAllowance);cost.addView(Ui.caption(this,"Boleh tidak dibelanjakan. Bukan tarif tiket atau harga produk."));}int lunchCost=0,dinnerCost=0;for(TripPlanner.Stop st:p.stops){if(st.detail.startsWith("Makan siang"))lunchCost+=st.cost;else if(st.detail.startsWith("Makan malam"))dinnerCost+=st.cost;}costRow(cost,"Makan siang",lunchCost);costRow(cost,"Makan malam",dinnerCost);if(p.food!=lunchCost+dinnerCost)costRow(cost,"Makan lainnya",p.food-lunchCost-dinnerCost);costRow(cost,"Transportasi",p.transport);costRow(cost,"Cadangan (bukan belanja)",p.reserve);costRow(cost,"Estimasi pengeluaran dasar",p.total-p.reserve-p.shoppingAllowance);page.addView(cost);
        TextView note=Ui.caption(this,p.insight+(p.shoppingAllowance>0?" Alokasi belanja tambahan bersifat opsional.":"")+" Waktu perpindahan memakai perkiraan jarak dan moda, bukan ETA live. Jam buka belum diverifikasi.");Ui.addText(page,note,7,this);page.addView(Ui.gap(this,14));
        android.widget.Button mapButton=Ui.button(this,"Lihat peta & rute itinerary",false);page.addView(mapButton,Ui.lp(this,-1,48));mapButton.setOnClickListener(v->{mapTarget=p.stops.get(0).placeId;show("Explore");});
        page.addView(Ui.gap(this,8));android.widget.Button startTrip=Ui.button(this,"Mulai perjalanan",false);page.addView(startTrip,Ui.lp(this,-1,48));startTrip.setOnClickListener(v->{if(!tracking){tracking=true;trackStart=SystemClock.elapsedRealtime();stepBase=-1;steps=0;totalDistance=0;track.clear();}show("Activity");toast("Tracking perjalanan dimulai.");});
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
            page.addView(card);card.setOnClickListener(v->{alternatives.clear();currentPlan=p;budgetMode=p.mode;show("Result");});card.setOnLongClickListener(v->{new AlertDialog.Builder(this).setMessage("Hapus perjalanan ini?").setNegativeButton("Batal",null).setPositiveButton("Hapus",(d,w)->{store.delete(index);show("Trips");}).show();return true;});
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
        List<TripPlanner.Place> mapPlaces=new ArrayList<>(TripPlanner.PLACES);mapPlaces.addAll(TripPlanner.MEALS);
        for(TripPlanner.Place place:mapPlaces){Marker marker=new Marker(map);marker.setPosition(new GeoPoint(place.lat,place.lon));boolean selected=currentPlan!=null&&currentPlan.stops.stream().anyMatch(st->st.placeId.equals(place.id));marker.setIcon(pin(selected?Ui.TEAL:Ui.LIME));marker.setTitle(place.name);marker.setSnippet((selected?"Itinerary · ":"")+place.category+" · biaya demo "+TripPlanner.money(place.estimatedPrice)+" · titik perkiraan");
            marker.setOnMarkerClickListener((m,view)->{mapTarget=place.id;m.showInfoWindow();return true;});map.getOverlays().add(marker);}
        if(currentLocation!=null && locationNearSurabaya()){Marker self=new Marker(map);self.setPosition(new GeoPoint(currentLocation.getLatitude(),currentLocation.getLongitude()));self.setIcon(pin(Ui.TEAL));self.setTitle("Posisiku");map.getOverlays().add(self);map.getController().setCenter(self.getPosition());}
        LinearLayout top=Ui.column(this);top.setPadding(Ui.dp(this,18),Ui.dp(this,14),Ui.dp(this,18),Ui.dp(this,14));top.setBackground(Ui.shape(Ui.WHITE,20,this));top.setElevation(Ui.dp(this,3));
        top.addView(Ui.text(this,"Jelajahi Surabaya",20,Ui.INK,true));top.addView(Ui.caption(this,"Pin hijau tua: itinerary aktif · titik perkiraan · © OpenStreetMap contributors"));
        FrameLayout.LayoutParams topLp=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);topLp.setMargins(Ui.dp(this,15),Ui.dp(this,15),Ui.dp(this,15),0);root.addView(top,topLp);
        LinearLayout bottom=Ui.column(this);bottom.setPadding(Ui.dp(this,14),Ui.dp(this,13),Ui.dp(this,14),Ui.dp(this,13));bottom.setBackground(Ui.shape(Ui.WHITE,18,this));bottom.setElevation(Ui.dp(this,4));
        TextView status=Ui.text(this,"Pilih pin, lalu tampilkan rute kendaraan dari lokasi GPS.",12,Ui.MUTED,false);bottom.addView(status);bottom.addView(Ui.gap(this,8));
        android.widget.Button route=Ui.button(this,"Tampilkan rute & jarak",true);bottom.addView(route,Ui.lp(this,-1,46));
        route.setOnClickListener(v->{TripPlanner.Place dest=TripPlanner.find(mapTarget);if(dest==null && currentPlan!=null)for(TripPlanner.Stop s:currentPlan.stops){dest=TripPlanner.find(s.placeId);if(dest!=null)break;}
            if(dest==null){toast("Ketuk salah satu pin destinasi.");return;}if(currentLocation==null){toast("Tunggu lokasi GPS atau aktifkan lokasi emulator.");return;}
            if(!locationNearSurabaya()){toast("Atur lokasi emulator/perangkat ke Surabaya untuk mencoba rute.");return;}
            TripPlanner.Place target=dest;status.setText("Mengambil rute...");requestRoute(target,status);});
        if(currentPlan!=null&&!currentPlan.stops.isEmpty()){bottom.addView(Ui.gap(this,7));android.widget.Button allRoute=Ui.button(this,"Rute seluruh itinerary (kendaraan)",false);bottom.addView(allRoute,Ui.lp(this,-1,46));allRoute.setOnClickListener(v->{List<TripPlanner.Place> places=new ArrayList<>();for(TripPlanner.Stop st:currentPlan.stops){TripPlanner.Place place=TripPlanner.find(st.placeId);if(place!=null)places.add(place);}StringBuilder coords=new StringBuilder();coords.append(String.format(Locale.US,"%.6f,%.6f",currentPlan.options.lon,currentPlan.options.lat));for(TripPlanner.Place place:places){if(coords.length()>0)coords.append(';');coords.append(String.format(Locale.US,"%.6f,%.6f",place.lon,place.lat));}if(coords.indexOf(";")<0){toast("Rute membutuhkan minimal dua titik atau GPS.");return;}requestRouteCoordinates(coords.toString(),"Itinerary",status);});}
        FrameLayout.LayoutParams bottomLp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);bottomLp.setMargins(Ui.dp(this,15),0,Ui.dp(this,15),Ui.dp(this,18));root.addView(bottom,bottomLp);
        map.onResume();}
    private boolean locationNearSurabaya(){if(currentLocation==null)return false;float[] distance=new float[1];Location.distanceBetween(currentLocation.getLatitude(),currentLocation.getLongitude(),-7.2575,112.7521,distance);return distance[0]<50000;}
    private BitmapDrawable pin(int color){int w=Ui.dp(this,32),h=Ui.dp(this,44);Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);paint.setColor(color);Path path=new Path();path.moveTo(w/2f,h-2);path.cubicTo(w*.31f,h*.68f,w*.08f,h*.46f,w*.08f,h*.30f);
        path.cubicTo(w*.08f,h*.03f,w*.92f,h*.03f,w*.92f,h*.30f);path.cubicTo(w*.92f,h*.46f,w*.69f,h*.68f,w/2f,h-2);path.close();canvas.drawPath(path,paint);
        paint.setColor(color==Ui.TEAL?Ui.LIME:Ui.TEAL);canvas.drawCircle(w/2f,h*.32f,w*.13f,paint);return new BitmapDrawable(getResources(),bitmap);}
    private void requestRoute(TripPlanner.Place target,TextView status){Location origin=currentLocation;if(origin==null)return;requestRouteCoordinates(String.format(Locale.US,"%.6f,%.6f;%.6f,%.6f",origin.getLongitude(),origin.getLatitude(),target.lon,target.lat),"Ke "+target.name,status);}
    private void requestRouteCoordinates(String coords,String label,TextView status){final int request=++routeRequest;final MapView requestedMap=map;status.setText("Mengambil rute kendaraan...");
        io.execute(()->{try{String url="https://router.project-osrm.org/route/v1/driving/"+coords+"?overview=full&geometries=geojson";
            HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(10000);c.setReadTimeout(12000);c.setRequestProperty("User-Agent","Mlaku-StudentProject/1.0");
            if(c.getResponseCode()!=200)throw new Exception("routing HTTP "+c.getResponseCode());StringBuilder raw=new StringBuilder();try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()))){String line;while((line=r.readLine())!=null)raw.append(line);}c.disconnect();
            JSONObject route=new JSONObject(raw.toString()).getJSONArray("routes").getJSONObject(0);double km=route.getDouble("distance")/1000, minutes=route.getDouble("duration")/60;
            JSONArray coordinates=route.getJSONObject("geometry").getJSONArray("coordinates");ArrayList<GeoPoint> points=new ArrayList<>();for(int i=0;i<coordinates.length();i++){JSONArray pair=coordinates.getJSONArray(i);points.add(new GeoPoint(pair.getDouble(1),pair.getDouble(0)));}
            runOnUiThread(()->{if(map==null||map!=requestedMap||request!=routeRequest||!tab.equals("Explore"))return;if(routeLine!=null)map.getOverlays().remove(routeLine);Polyline line=new Polyline();routeLine=line;line.setPoints(points);line.getOutlinePaint().setColor(Ui.TEAL);line.getOutlinePaint().setStrokeWidth(Ui.dp(this,5));map.getOverlays().add(line);
                map.zoomToBoundingBox(org.osmdroid.util.BoundingBox.fromGeoPoints(points),true,Ui.dp(this,70));map.invalidate();status.setText(String.format(Locale.getDefault(),"%s · %.1f km · %.0f menit (kendaraan, titik estimasi)",label,km,minutes));});
        }catch(Exception e){runOnUiThread(()->{if(request==routeRequest&&map==requestedMap)status.setText("Rute tidak tersedia. Periksa koneksi internet.");});}});}
    private void toast(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
}
