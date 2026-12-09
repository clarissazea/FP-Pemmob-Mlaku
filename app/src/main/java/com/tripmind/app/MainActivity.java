package com.tripmind.app;

import android.Manifest;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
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
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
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
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.BoundingBox;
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
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements SensorEventListener, LocationListener {
    private static final double DEFAULT_MAP_LAT = -7.2575;
    private static final double DEFAULT_MAP_LON = 112.7521;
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
    private Bitmap selectedPhoto;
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
        if(checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED)p.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        if(Build.VERSION.SDK_INT>=29 && checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)!=PackageManager.PERMISSION_GRANTED)p.add(Manifest.permission.ACTIVITY_RECOGNITION);
        if(!p.isEmpty())requestPermissions(p.toArray(new String[0]),10);else startLocation();}
    @Override public void onRequestPermissionsResult(int code,@NonNull String[] perms,@NonNull int[] grants){super.onRequestPermissionsResult(code,perms,grants);if(code==10){startLocation();registerSensors();}else if(code==11 && grants.length>0 && grants[0]==PackageManager.PERMISSION_GRANTED)openCamera();}
    @Override protected void onResume(){super.onResume();if(map!=null)map.onResume();registerSensors();startLocation();}
    @Override protected void onPause(){if(map!=null)map.onPause();sensorManager.unregisterListener(this);locationManager.removeUpdates(this);super.onPause();}
    @Override protected void onDestroy(){io.shutdownNow();store.close();super.onDestroy();}
    private void startLocation(){if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED)return;
        try{Location last=locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);if(last==null)last=locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);if(last!=null)currentLocation=last;
            if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER,4000,3,this);
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER,6000,5,this);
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
            LinearLayout item=Ui.column(this);item.setGravity(Gravity.CENTER);item.setBackground(selected?Ui.shape(0xD8EBE0,20,this):null);
            TextView icon=Ui.text(this,icons[i],22,selected?Ui.TEAL:Ui.MUTED,true);icon.setGravity(Gravity.CENTER);item.addView(icon);
            TextView label=Ui.text(this,labels[i],10,selected?Ui.TEAL:Ui.MUTED,selected);label.setGravity(Gravity.CENTER);item.addView(label);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,Ui.dp(this,64),1);p.setMargins(Ui.dp(this,4),0,Ui.dp(this,4),0);binding.bottomNav.addView(item,p);
            item.setOnClickListener(v->show(destination));}
    }
    private void setPage(LinearLayout page){binding.content.addView(Ui.scroll(this,page));}
    private void section(LinearLayout page,String title,String action,Runnable click){LinearLayout row=Ui.row(this);
        TextView t=Ui.text(this,title,18,Ui.INK,true);row.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        if(action!=null){TextView a=Ui.text(this,action,12,Ui.TEAL,true);row.addView(a);a.setOnClickListener(v->click.run());}page.addView(row);}
    private void showHome(){LinearLayout page=Ui.page(this);
        TextView eyebrow=Ui.text(this,"✦  TRIPMIND AI TRAVEL",11,Ui.TEAL,true);page.addView(eyebrow);
        page.addView(Ui.gap(this,6));TextView greeting=Ui.title(this,"Your Journey,\nIntelligently Planned.");page.addView(greeting);
        page.addView(Ui.gap(this,8));page.addView(Ui.caption(this,"AI-powered travel planning made effortless."));page.addView(Ui.gap(this,20));
        
        LinearLayout search=Ui.row(this);search.setPadding(Ui.dp(this,16),0,Ui.dp(this,16),0);search.setBackground(Ui.shape(Ui.WHITE,24,this));search.setElevation(Ui.dp(this,2));
        search.addView(Ui.text(this,"⌕",22,Ui.MUTED,false));TextView hint=Ui.text(this,"  Where do you want to go?",14,Ui.MUTED,false);search.addView(hint,new LinearLayout.LayoutParams(0,-2,1));
        TextView mic=Ui.text(this,"🎙",18,Ui.WHITE,false);mic.setGravity(Gravity.CENTER);
        FrameLayout micBox=new FrameLayout(this);micBox.setBackground(Ui.shape(Ui.TEAL,18,this));micBox.addView(mic,Ui.lp(this,36,36));search.addView(micBox);
        page.addView(search,Ui.lp(this,-1,56));search.setOnClickListener(v->show("Plan"));page.addView(Ui.gap(this,20));
        
        FrameLayout hero=imageCard(R.drawable.surabaya_hero,210);
        LinearLayout overlay=Ui.column(this);overlay.setGravity(Gravity.BOTTOM);overlay.setPadding(Ui.dp(this,20),0,Ui.dp(this,20),Ui.dp(this,20));
        TextView tag=Ui.text(this,"✦  AI ROUTE OPTIMIZED",11,Ui.LIME,true);overlay.addView(tag);overlay.addView(Ui.gap(this,6));
        TextView title=Ui.text(this,"Explore Surabaya,\nYour Way.",24,Ui.WHITE,true);overlay.addView(title);
        TextView sub=Ui.text(this,"Scenic routes, local culinary, budget friendly.",12,Ui.WHITE,false);overlay.addView(Ui.gap(this,6));overlay.addView(sub);
        hero.addView(overlay,new FrameLayout.LayoutParams(-1,-1));page.addView(hero);hero.setOnClickListener(v->show("Plan"));page.addView(Ui.gap(this,24));
        
        section(page,"Inspiring Destinations","See all",()->show("Explore"));page.addView(Ui.gap(this,12));
        HorizontalScrollView sc=new HorizontalScrollView(this);sc.setHorizontalScrollBarEnabled(false);LinearLayout cards=Ui.row(this);
        addDestinationCard(cards,R.drawable.tugu_pahlawan,"Tugu Pahlawan","History · Krembangan");
        addDestinationCard(cards,R.drawable.surabaya_kuliner,"Surabaya Culinary","Authentic local taste");
        sc.addView(cards);page.addView(sc);page.addView(Ui.gap(this,24));
        
        section(page,"Quick Actions",null,null);page.addView(Ui.gap(this,12));
        LinearLayout actionsRow=Ui.row(this);
        addActionItem(actionsRow,"AI Itinerary","✨",()->show("Plan"));
        addActionItem(actionsRow,"Smart Route","📍",()->show("Explore"));
        addActionItem(actionsRow,"Budget Plan","💳",()->show("Plan"));
        addActionItem(actionsRow,"Travel Guide","📖",()->show("Trips"));
        page.addView(actionsRow);page.addView(Ui.gap(this,24));

        LinearLayout aiBanner=Ui.card(this);aiBanner.setBackground(Ui.shape(Ui.TEAL,24,this));
        aiBanner.addView(Ui.text(this,"✦  Let AI craft your perfect trip",14,Ui.LIME,true));aiBanner.addView(Ui.gap(this,6));
        aiBanner.addView(Ui.text(this,"Personalized. Optimized. Unforgettable.",12,Ui.WHITE,false));
        page.addView(aiBanner);aiBanner.setOnClickListener(v->show("Plan"));

        setPage(page);
    }
    
    private void addActionItem(LinearLayout parent,String label,String icon,Runnable click){
        LinearLayout item=Ui.card(this);item.setGravity(Gravity.CENTER);item.setPadding(Ui.dp(this,12),Ui.dp(this,14),Ui.dp(this,12),Ui.dp(this,14));
        TextView ic=Ui.text(this,icon,20,Ui.TEAL,true);ic.setGravity(Gravity.CENTER);item.addView(ic);
        item.addView(Ui.gap(this,6));
        TextView lbl=Ui.text(this,label,11,Ui.INK,true);lbl.setGravity(Gravity.CENTER);item.addView(lbl);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.rightMargin=Ui.dp(this,8);parent.addView(item,p);
        item.setOnClickListener(v->click.run());
    }

    private FrameLayout imageCard(int res,int height){FrameLayout f=new FrameLayout(this);f.setBackground(Ui.shape(Ui.TEAL,24,this));f.setClipToOutline(true);
        ImageView image=new ImageView(this);image.setImageResource(res);image.setScaleType(ImageView.ScaleType.CENTER_CROP);f.addView(image,new FrameLayout.LayoutParams(-1,-1));
        View shade=new View(this);shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x00000000,0x220D2927,0xEE092A2A}));f.addView(shade,new FrameLayout.LayoutParams(-1,-1));
        f.setLayoutParams(Ui.lp(this,-1,height));return f;}
    private void addDestinationCard(LinearLayout parent,int image,String name,String detail){FrameLayout f=imageCard(image,185);
        LinearLayout.LayoutParams p=Ui.lp(this,175,185);p.rightMargin=Ui.dp(this,12);parent.addView(f,p);
        LinearLayout labels=Ui.column(this);labels.setGravity(Gravity.BOTTOM);labels.setPadding(Ui.dp(this,14),0,Ui.dp(this,14),Ui.dp(this,14));
        labels.addView(Ui.text(this,name,15,Ui.WHITE,true));labels.addView(Ui.text(this,detail,11,Ui.WHITE,false));f.addView(labels,new FrameLayout.LayoutParams(-1,-1));
        f.setOnClickListener(v->{mapTarget=name.equals("Tugu Pahlawan")?"tugu":"";show("Explore");});}

    private void showPlanner(){LinearLayout page=Ui.page(this);page.addView(Ui.text(this,"✦  AI TRAVEL PLANNER",11,Ui.TEAL,true));page.addView(Ui.gap(this,6));
        page.addView(Ui.title(this,"Craft Your Itinerary"));page.addView(Ui.gap(this,6));page.addView(Ui.caption(this,"Tell us your preferences. AI handles routes, timing, and budget."));page.addView(Ui.gap(this,20));
        LinearLayout form=Ui.card(this);Ui.addLabel(form,this,"What do you want to experience?");
        EditText prompt=Ui.input(this,"e.g., historical tour and culinary day trip","I have a budget of 300,000 IDR including lunch and dinner, suggest the best spots.");
        form.addView(prompt,Ui.lp(this,-1,100));form.addView(Ui.gap(this,16));
        Ui.addLabel(form,this,"Total Budget (IDR)");EditText budget=Ui.input(this,"300000","300000");budget.setInputType(InputType.TYPE_CLASS_NUMBER);form.addView(budget,Ui.lp(this,-1,52));
        form.addView(Ui.gap(this,16));Ui.addLabel(form,this,"Number of Travelers");EditText people=Ui.input(this,"1","1");people.setInputType(InputType.TYPE_CLASS_NUMBER);form.addView(people,Ui.lp(this,-1,52));
        form.addView(Ui.gap(this,14));CheckBox lunch=new CheckBox(this);lunch.setText("Include Lunch");lunch.setChecked(true);lunch.setTextColor(Ui.INK);form.addView(lunch);
        CheckBox dinner=new CheckBox(this);dinner.setText("Include Dinner");dinner.setChecked(true);dinner.setTextColor(Ui.INK);form.addView(dinner);
        Ui.addLabel(form,this,"Budget type");LinearLayout budgetType=Ui.column(this);
        RadioButton totalBudget=new RadioButton(this);totalBudget.setText("Total seluruh peserta");totalBudget.setChecked(true);totalBudget.setTextColor(Ui.INK);
        RadioButton personBudget=new RadioButton(this);personBudget.setText("Budget per orang");personBudget.setTextColor(Ui.INK);
        totalBudget.setOnClickListener(v->{totalBudget.setChecked(true);personBudget.setChecked(false);});
        personBudget.setOnClickListener(v->{personBudget.setChecked(true);totalBudget.setChecked(false);});
        LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(-1,-2);rlp.bottomMargin=Ui.dp(this,8);
        budgetType.addView(totalBudget,rlp);budgetType.addView(personBudget);form.addView(budgetType);
        form.addView(Ui.gap(this,16));
        
        Ui.addLabel(form,this,"Mode budget");LinearLayout modeGroup=Ui.column(this);
        List<RadioButton> modeButtons=new ArrayList<>();
        for(String mode:new String[]{"Hemat","Seimbang","Maksimalkan Budget"}){
            RadioButton option=new RadioButton(this);option.setText(mode);option.setTag(mode);option.setTextColor(Ui.INK);option.setChecked(mode.equals("Maksimalkan Budget"));
            option.setOnClickListener(v->{for(RadioButton rb:modeButtons)rb.setChecked(rb==option);});
            modeButtons.add(option);
            LinearLayout.LayoutParams mrp=new LinearLayout.LayoutParams(-1,-2);mrp.bottomMargin=Ui.dp(this,8);
            modeGroup.addView(option,mrp);
        }
        form.addView(modeGroup);
        form.addView(Ui.gap(this,16));
        
        Ui.addLabel(form,this,"Kategori wisata");List<String> categories=new ArrayList<>();HorizontalScrollView categoryScroll=new HorizontalScrollView(this);categoryScroll.setHorizontalScrollBarEnabled(false);LinearLayout categoryRow=Ui.row(this);for(String category:TripSchedule.CATEGORIES){TextView chip=Ui.chip(this,category,false);chip.setOnClickListener(v->{boolean sel=chip.getTag()!=null&&(Boolean)chip.getTag();sel=!sel;chip.setTag(sel);if(sel){categories.add(category);chip.setBackground(Ui.shape(Ui.TEAL,30,this));chip.setTextColor(Ui.WHITE);}else{categories.remove(category);chip.setBackground(Ui.stroke(Ui.WHITE,0xD8E2DC,30,this));chip.setTextColor(Ui.MUTED);}});LinearLayout.LayoutParams cp=Ui.lp(this,-2,42);cp.rightMargin=Ui.dp(this,8);categoryRow.addView(chip,cp);}categoryScroll.addView(categoryRow);form.addView(categoryScroll,Ui.lp(this,-1,50));
        form.addView(Ui.gap(this,16));
        
        Ui.addLabel(form,this,"Tanggal perjalanan");Button dateButton=new Button(this);dateButton.setText("Pilih tanggal");dateButton.setAllCaps(false);dateButton.setTextSize(13);dateButton.setTextColor(Ui.INK);dateButton.setTypeface(Ui.getFont(this,false));dateButton.setBackground(Ui.stroke(Ui.WHITE,0xD8E2DC,16,this));dateButton.setPadding(Ui.dp(this,16),0,Ui.dp(this,16),0);form.addView(dateButton,Ui.lp(this,-1,48));String[] date={""};Calendar today=Calendar.getInstance();dateButton.setOnClickListener(v->new DatePickerDialog(this,(view,year,month,day)->{date[0]=String.format(Locale.ROOT,"%04d-%02d-%02d",year,month+1,day);dateButton.setText(date[0]);},today.get(Calendar.YEAR),today.get(Calendar.MONTH),today.get(Calendar.DAY_OF_MONTH)).show());
        form.addView(Ui.gap(this,16));
        
        Ui.addLabel(form,this,"Jam mulai dan selesai");LinearLayout timeRow=Ui.row(this);Button startTime=new Button(this);startTime.setText("09:00");startTime.setAllCaps(false);startTime.setTextSize(13);startTime.setTextColor(Ui.INK);startTime.setTypeface(Ui.getFont(this,false));startTime.setBackground(Ui.stroke(Ui.WHITE,0xD8E2DC,16,this));startTime.setPadding(Ui.dp(this,12),0,Ui.dp(this,12),0);Button endTime=new Button(this);endTime.setText("21:00");endTime.setAllCaps(false);endTime.setTextSize(13);endTime.setTextColor(Ui.INK);endTime.setTypeface(Ui.getFont(this,false));endTime.setBackground(Ui.stroke(Ui.WHITE,0xD8E2DC,16,this));endTime.setPadding(Ui.dp(this,12),0,Ui.dp(this,12),0);timeRow.addView(startTime,new LinearLayout.LayoutParams(0,48,1));View tgap=new View(this);tgap.setLayoutParams(Ui.lp(this,10,1));timeRow.addView(tgap);timeRow.addView(endTime,new LinearLayout.LayoutParams(0,48,1));form.addView(timeRow);int[] times={540,1260};startTime.setOnClickListener(v->pickTime(startTime,times,0));endTime.setOnClickListener(v->pickTime(endTime,times,1));
        form.addView(Ui.gap(this,16));
        
        Ui.addLabel(form,this,"Moda transportasi");Spinner transport=new Spinner(this);transport.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,TripSchedule.TRANSPORT));form.addView(transport,Ui.lp(this,-1,52));
        form.addView(Ui.gap(this,16));
        
        Ui.addLabel(form,this,"Lokasi awal");EditText origin=Ui.input(this,"Nama lokasi atau alamat","Lokasi perangkat saat ini");form.addView(origin,Ui.lp(this,-1,52));
        form.addView(Ui.gap(this,16));
        
        CheckBox snack=new CheckBox(this);snack.setText("Snack atau coffee break opsional");snack.setTextColor(Ui.INK);form.addView(snack);
        page.addView(form);page.addView(Ui.gap(this,16));
        Button create=Ui.button(this,"Generate Itinerary  →",true);page.addView(create,Ui.lp(this,-1,52));
        create.setOnClickListener(v->{try{int b=Integer.parseInt(budget.getText().toString().trim()),n=Integer.parseInt(people.getText().toString().trim());
            int calculatedBudget=totalBudgetValue(b,n,totalBudget);currentPlan=makePlannerPlan(prompt.getText().toString(),calculatedBudget,n,lunch.isChecked(),dinner.isChecked(),null,categories,date[0],times,origin.getText().toString(),transport.getSelectedItem().toString(),modeGroup);show("Result");}
            catch(Exception e){toast("Please enter valid budget and number of travelers.");}});
        page.addView(Ui.gap(this,10));
        Button ai=Ui.button(this,"Optimize with AI ✦",false);page.addView(ai,Ui.lp(this,-1,50));
        ai.setOnClickListener(v->{try{int b=Integer.parseInt(budget.getText().toString().trim()),n=Integer.parseInt(people.getText().toString().trim());
            if(b<=0||n<=0){toast("Budget and travelers must be greater than zero.");return;}ai.setEnabled(false);ai.setText("AI is crafting trip...");
            int calculatedForAi=totalBudgetValue(b,n,totalBudget);String aiPrompt=prompt.getText().toString()+" Kategori pilihan: "+String.join(", ",categories)+". Moda: "+transport.getSelectedItem().toString();AiClient.generate(getBackendUrl(),aiPrompt,calculatedForAi,n,(ids,insight,error)->runOnUiThread(()->{
                ai.setEnabled(true);ai.setText("Optimize with AI ✦");if(error!=null){toast("AI backend offline: "+error);return;}
                int calculatedBudget=totalBudgetValue(b,n,totalBudget);currentPlan=makePlannerPlan(prompt.getText().toString(),calculatedBudget,n,lunch.isChecked(),dinner.isChecked(),ids,categories,date[0],times,origin.getText().toString(),transport.getSelectedItem().toString(),modeGroup);
                currentPlan.insight=insight+"\n\n"+currentPlan.insight;show("Result");}));
            }catch(Exception e){toast("Please fill in valid numbers for budget and travelers.");}});
        page.addView(Ui.gap(this,12));page.addView(Ui.caption(this,"Backend integration optional. GEMINI_API_KEY can be configured in backend server."));
        setPage(page);
    }
    private int totalBudgetValue(int entered,int people,RadioButton totalBudget){return totalBudget.isChecked()?entered:entered*people;}
    private void pickTime(Button button,int[] times,int index){Calendar now=Calendar.getInstance();new TimePickerDialog(this,(view,hour,minute)->{times[index]=hour*60+minute;button.setText(String.format(Locale.ROOT,"%02d:%02d",hour,minute));},now.get(Calendar.HOUR_OF_DAY),now.get(Calendar.MINUTE),true).show();}
    private TripPlanner.Plan makePlannerPlan(String prompt, int budget, int people, boolean lunch, boolean dinner, List<String> ids, List<String> categories, String date, int[] times, String origin, String transport, ViewGroup modeGroup){TripSchedule.Options options=TripSchedule.infer(prompt);options.categories.clear();options.categories.addAll(categories);options.date=date;options.start=times[0];options.end=times[1];options.transport=transport;options.origin=origin.trim().isEmpty()?"Lokasi belum dipilih":origin.trim();if(currentLocation!=null){options.lat=currentLocation.getLatitude();options.lon=currentLocation.getLongitude();if(origin.trim().isEmpty())options.origin="Lokasi GPS saat ini";}String mode="Maksimalkan Budget";for(int i = 0; i<modeGroup.getChildCount(); i++){View child=modeGroup.getChildAt(i);if(child instanceof RadioButton&&((RadioButton)child).isChecked())mode=(String)child.getTag();}return TripPlanner.make(prompt,budget,people,lunch,dinner,ids,mode,new ArrayList<>(),options);}
    private void showResult(){LinearLayout page=Ui.page(this);page.addView(Ui.text(this,"✦  TRIPMIND ITINERARY",11,Ui.TEAL,true));page.addView(Ui.gap(this,6));
        page.addView(Ui.title(this,"Your Custom Itinerary"));page.addView(Ui.gap(this,6));page.addView(Ui.caption(this,"Optimized route, timings, and cost breakdown."));page.addView(Ui.gap(this,18));
        Button again=Ui.button(this,"Create New Plan",false);page.addView(again,Ui.lp(this,-1,48));again.setOnClickListener(v->show("Plan"));page.addView(Ui.gap(this,20));
        if(currentPlan!=null)renderPlan(page,currentPlan);setPage(page);}
    private void renderPlan(LinearLayout page,TripPlanner.Plan p){section(page,"Trip Overview",null,null);page.addView(Ui.gap(this,12));
        LinearLayout summary=Ui.card(this);summary.setBackground(Ui.shape(Ui.TEAL,24,this));
        summary.addView(Ui.text(this,p.source.toUpperCase(Locale.ROOT),11,Ui.LIME,true));summary.addView(Ui.gap(this,6));
        summary.addView(Ui.text(this,p.title,22,Ui.WHITE,true));summary.addView(Ui.gap(this,14));
        summary.addView(Ui.text(this,TripPlanner.money(p.total)+" / "+TripPlanner.money(p.budget),20,Ui.WHITE,true));
        summary.addView(Ui.text(this,(p.total<=p.budget?"Remaining budget "+TripPlanner.money(p.budget-p.total):"Exceeds budget "+TripPlanner.money(p.total-p.budget)),13,Ui.LIME,true));page.addView(summary);
        page.addView(Ui.gap(this,16));LinearLayout cost=Ui.card(this);cost.addView(Ui.text(this,"Cost Breakdown",16,Ui.INK,true));cost.addView(Ui.gap(this,12));
        costRow(cost,"Tickets",p.tickets);costRow(cost,"Food",p.food);costRow(cost,"Transport",p.transport);costRow(cost,"Reserve",p.reserve);page.addView(cost);
        page.addView(Ui.gap(this,16));if(p.stops.isEmpty()){LinearLayout warning=Ui.card(this);warning.addView(Ui.text(this,p.insight,14,Ui.INK,false));page.addView(warning);return;}
        section(page,"Timeline",null,null);page.addView(Ui.gap(this,12));for(TripPlanner.Stop stop:p.stops){LinearLayout item=Ui.row(this);item.setPadding(Ui.dp(this,16),Ui.dp(this,14),Ui.dp(this,16),Ui.dp(this,14));item.setBackground(Ui.shape(Ui.WHITE,20,this));
            TextView time=Ui.text(this,stop.time,12,Ui.TEAL,true);item.addView(time,Ui.lp(this,55,-2));LinearLayout info=Ui.column(this);
            info.addView(Ui.text(this,stop.title,14,Ui.INK,true));info.addView(Ui.text(this,stop.detail,11,Ui.MUTED,false));item.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            TextView price=Ui.text(this,TripPlanner.money(stop.cost),12,Ui.INK,true);item.addView(price);page.addView(item);page.addView(Ui.gap(this,8));}
        TextView note=Ui.caption(this,p.insight);Ui.addText(page,note,8,this);page.addView(Ui.gap(this,16));
        Button mapButton=Ui.button(this,"View on Map",false);page.addView(mapButton,Ui.lp(this,-1,48));mapButton.setOnClickListener(v->show("Explore"));
        page.addView(Ui.gap(this,10));
        Button save=Ui.button(this,"Save Trip",true);page.addView(save,Ui.lp(this,-1,48));
        save.setOnClickListener(v->{store.save(p);toast("Trip saved successfully.");show("Trips");});}
    private void costRow(LinearLayout box,String label,int amount){LinearLayout row=Ui.row(this);TextView l=Ui.caption(this,label);row.addView(l,new LinearLayout.LayoutParams(0,-2,1));row.addView(Ui.text(this,TripPlanner.money(amount),13,Ui.INK,true));box.addView(row);box.addView(Ui.gap(this,10));}
    private void showTrips(){LinearLayout page=Ui.page(this);page.addView(Ui.title(this,"Saved Trips"));page.addView(Ui.gap(this,6));page.addView(Ui.caption(this,"All your planned journeys stored securely."));page.addView(Ui.gap(this,20));
        List<TripPlanner.Plan> plans=store.all();if(plans.isEmpty()){LinearLayout empty=Ui.card(this);empty.addView(Ui.text(this,"No saved trips yet ✦",18,Ui.INK,true));empty.addView(Ui.gap(this,6));empty.addView(Ui.caption(this,"Create your first itinerary and save it here."));empty.addView(Ui.gap(this,14));
            Button start=Ui.button(this,"Create Plan",true);empty.addView(start,Ui.lp(this,-1,48));start.setOnClickListener(v->show("Plan"));page.addView(empty);}
        for(int i=0;i<plans.size();i++){int index=i;TripPlanner.Plan p=plans.get(i);FrameLayout card=imageCard(i%2==0?R.drawable.tugu_pahlawan:R.drawable.surabaya_kuliner,185);
            LinearLayout labels=Ui.column(this);labels.setGravity(Gravity.BOTTOM);labels.setPadding(Ui.dp(this,16),0,Ui.dp(this,16),Ui.dp(this,16));
            labels.addView(Ui.text(this,"SAVED TRIP  ·  "+new SimpleDateFormat("dd MMM yyyy",new Locale("id","ID")).format(new Date(p.createdAt)),11,Ui.LIME,true));
            labels.addView(Ui.gap(this,4));labels.addView(Ui.text(this,p.title,20,Ui.WHITE,true));
            labels.addView(Ui.text(this,p.stops.size()+" stops  ·  "+TripPlanner.money(p.total),12,Ui.WHITE,false));card.addView(labels,new FrameLayout.LayoutParams(-1,-1));
            page.addView(card);card.setOnClickListener(v->{currentPlan=p;show("Result");});card.setOnLongClickListener(v->{new AlertDialog.Builder(this).setMessage("Delete this trip?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{store.delete(index);show("Trips");}).show();return true;});
            page.addView(Ui.gap(this,14));}setPage(page);}

    private void showActivity(){LinearLayout page=Ui.page(this);page.addView(Ui.title(this,"Activity & Sensors"));page.addView(Ui.gap(this,6));page.addView(Ui.caption(this,"Track your trip telemetry and sensor data in real-time."));page.addView(Ui.gap(this,20));
        LinearLayout stats=Ui.card(this);stats.setBackground(Ui.shape(Ui.TEAL,24,this));stats.addView(Ui.text(this,"ACTIVE TRACKING",11,Ui.LIME,true));stats.addView(Ui.gap(this,8));
        activityReadout=Ui.text(this,"",20,Ui.WHITE,true);stats.addView(activityReadout);updateActivityReadout();page.addView(stats);page.addView(Ui.gap(this,14));
        Button toggle=Ui.button(this,tracking?"Finish Trip":"Start Tracking",true);page.addView(toggle,Ui.lp(this,-1,50));
        toggle.setOnClickListener(v->{if(!tracking){tracking=true;trackStart=SystemClock.elapsedRealtime();stepBase=-1;steps=0;totalDistance=0;track.clear();toast("Tracking started. Keep app open.");}
            else {tracking=false;toast("Tracking finished: "+String.format(Locale.getDefault(),"%.2f km, %.0f steps",totalDistance/1000,steps));}show("Activity");});
        page.addView(Ui.gap(this,24));section(page,"Device Sensors",null,null);page.addView(Ui.gap(this,12));
        LinearLayout sensors=Ui.card(this);sensorLine(sensors,"GPS Location",currentLocation==null?"Belum tersedia":String.format(Locale.US,"%.5f, %.5f (akurasi %.0f m)",currentLocation.getLatitude(),currentLocation.getLongitude(),currentLocation.getAccuracy()));
        sensorLine(sensors,"Step Counter",sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)==null?"Not available":"Available");
        sensorLine(sensors,"Step Detector",sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)==null?"Not available":"Available");
        sensorLine(sensors,"Accelerometer",sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)==null?"Not available":String.format(Locale.US,"%.1f m/s²",acceleration));
        sensorLine(sensors,"Gyroscope",sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)==null?"Not available":String.format(Locale.US,"%.2f rad/s",rotation));
        sensorLine(sensors,"Magnetometer",sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)==null?"Not available":String.format(Locale.US,"%.0f° (indicative)",heading));page.addView(sensors);
        page.addView(Ui.gap(this,24));section(page,"Camera Capture",null,null);page.addView(Ui.gap(this,12));
        LinearLayout photoActions=Ui.row(this);
        Button camera=new Button(this);camera.setText("Take Photo");camera.setAllCaps(false);camera.setTextSize(13);camera.setTextColor(Ui.INK);camera.setTypeface(Ui.getFont(this,false));camera.setBackground(Ui.stroke(Ui.WHITE,0xD8E2DC,16,this));camera.setPadding(Ui.dp(this,12),0,Ui.dp(this,12),0);
        Button gallery=new Button(this);gallery.setText("Choose Gallery");gallery.setAllCaps(false);gallery.setTextSize(13);gallery.setTextColor(Ui.INK);gallery.setTypeface(Ui.getFont(this,false));gallery.setBackground(Ui.stroke(Ui.WHITE,0xD8E2DC,16,this));gallery.setPadding(Ui.dp(this,12),0,Ui.dp(this,12),0);
        LinearLayout.LayoutParams cp1=new LinearLayout.LayoutParams(0,Ui.dp(this,48),1);cp1.rightMargin=Ui.dp(this,8);
        LinearLayout.LayoutParams cp2=new LinearLayout.LayoutParams(0,Ui.dp(this,48),1);
        photoActions.addView(camera,cp1);photoActions.addView(gallery,cp2);
        page.addView(photoActions);page.addView(Ui.gap(this,12));
        camera.setOnClickListener(v->{if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.CAMERA},11);else openCamera();});
        gallery.setOnClickListener(v->openGallery());
        Button identify=Ui.button(this,"Identify Photo with AI",true);page.addView(identify,Ui.lp(this,-1,48));
        identify.setOnClickListener(v->{if(selectedPhoto==null){toast("Pilih atau ambil foto terlebih dahulu.");return;}identify.setEnabled(false);VisionClient.identify(getBackendUrl(),selectedPhoto,(placeId,message)->runOnUiThread(()->{identify.setEnabled(true);new AlertDialog.Builder(this).setTitle(placeId.isEmpty()?"Photo not recognized":TripPlanner.find(placeId).name).setMessage(message).setPositiveButton("OK",null).show();}));});
        page.addView(Ui.gap(this,24));section(page,"AI Server Settings",null,null);page.addView(Ui.gap(this,12));
        LinearLayout config=Ui.card(this);config.addView(Ui.caption(this,"Backend URL. Android Studio Emulator: http://10.0.2.2:8787"));config.addView(Ui.gap(this,10));
        EditText url=Ui.input(this,"http://10.0.2.2:8787",getBackendUrl());url.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);config.addView(url,Ui.lp(this,-1,50));config.addView(Ui.gap(this,10));
        Button save=Ui.button(this,"Save Backend URL",false);config.addView(save,Ui.lp(this,-1,44));save.setOnClickListener(v->{getSharedPreferences("settings",MODE_PRIVATE).edit().putString("backend",url.getText().toString().trim()).apply();toast("Backend URL saved.");});page.addView(config);
        setPage(page);
    }
    private void sensorLine(LinearLayout box,String name,String value){LinearLayout row=Ui.row(this);row.addView(Ui.text(this,name,13,Ui.INK,true),new LinearLayout.LayoutParams(0,-2,1));row.addView(Ui.text(this,value,12,Ui.MUTED,false));box.addView(row);box.addView(Ui.gap(this,12));}
    private String getBackendUrl(){return getSharedPreferences("settings",MODE_PRIVATE).getString("backend","http://10.0.2.2:8787");}
    private void openCamera(){try{Intent i=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);startActivityForResult(i,30);}catch(Exception e){toast("Camera app not available.");}}
    private void openGallery(){try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");startActivityForResult(i,31);}catch(Exception e){toast("Gallery picker is not available.");}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==30&&result==RESULT_OK&&data!=null){Object image=data.getExtras()==null?null:data.getExtras().get("data");
        if(image instanceof Bitmap)selectedPhoto=resizePhoto((Bitmap)image);}else if(request==31&&result==RESULT_OK&&data!=null&&data.getData()!=null){try{selectedPhoto=resizePhoto(MediaStore.Images.Media.getBitmap(getContentResolver(),data.getData()));}catch(Exception e){toast("Foto tidak dapat dibaca.");}}if(selectedPhoto!=null){ImageView preview=new ImageView(this);preview.setImageBitmap(selectedPhoto);preview.setAdjustViewBounds(true);new AlertDialog.Builder(this).setTitle("Trip Photo Preview").setView(preview).setPositiveButton("Done",null).show();}}
    private Bitmap resizePhoto(Bitmap source){int max=1600;int width=source.getWidth(),height=source.getHeight();if(Math.max(width,height)<=max)return source;float scale=max/(float)Math.max(width,height);return Bitmap.createScaledBitmap(source,Math.round(width*scale),Math.round(height*scale),true);}

    private void showExplore(){
        FrameLayout root=new FrameLayout(this);binding.content.addView(root);
        map=new MapView(this);map.setTileSource(new XYTileSource("OpenStreetMap",0,19,256,".png",new String[]{"https://tile.openstreetmap.org/"}));
        map.setMultiTouchControls(true);map.getController().setZoom(13.0);map.getController().setCenter(currentLocation==null?new GeoPoint(DEFAULT_MAP_LAT,DEFAULT_MAP_LON):new GeoPoint(currentLocation.getLatitude(),currentLocation.getLongitude()));root.addView(map,new FrameLayout.LayoutParams(-1,-1));
        List<TripPlanner.Place> mapPlaces=new ArrayList<>(TripPlanner.PLACES);mapPlaces.add(TripPlanner.LUNCH);mapPlaces.add(TripPlanner.DINNER);
        for(TripPlanner.Place place:mapPlaces){Marker marker=new Marker(map);marker.setPosition(new GeoPoint(place.lat,place.lon));marker.setIcon(pin(Ui.LIME));marker.setTitle(place.name);marker.setSnippet(place.category+" · estimated "+TripPlanner.money(place.estimatedPrice));
            marker.setOnMarkerClickListener((m,view)->{mapTarget=place.id;new AlertDialog.Builder(this).setTitle(place.name).setMessage(place.category+" · "+place.area+"\nEstimasi: "+TripPlanner.money(place.estimatedPrice)).setNegativeButton("Tutup",null).setPositiveButton(store.isFavorite(place.id)?"Hapus favorit":"Tambah favorit",(dialog,which)->{if(store.isFavorite(place.id))store.removeFavorite(place.id);else store.saveFavorite(place.id);toast("Favorit diperbarui.");}).show();return true;});map.getOverlays().add(marker);}
        if(currentLocation!=null){Marker self=new Marker(map);self.setPosition(new GeoPoint(currentLocation.getLatitude(),currentLocation.getLongitude()));self.setIcon(pin(Ui.TEAL));self.setTitle("My Location");map.getOverlays().add(self);}
        
        LinearLayout top=Ui.column(this);top.setPadding(Ui.dp(this,18),Ui.dp(this,14),Ui.dp(this,18),Ui.dp(this,14));top.setBackground(Ui.shape(Ui.WHITE,24,this));top.setElevation(Ui.dp(this,4));
        top.addView(Ui.text(this,"Explore Destinations",20,Ui.INK,true));top.addView(Ui.caption(this,"Tap map markers for details · © OpenStreetMap"));
        FrameLayout.LayoutParams topLp=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);topLp.setMargins(Ui.dp(this,16),Ui.dp(this,16),Ui.dp(this,16),0);root.addView(top,topLp);
        
        LinearLayout bottom=Ui.column(this);bottom.setPadding(Ui.dp(this,16),Ui.dp(this,14),Ui.dp(this,16),Ui.dp(this,14));bottom.setBackground(Ui.shape(Ui.WHITE,24,this));bottom.setElevation(Ui.dp(this,6));
        TextView status=Ui.text(this,"Select a destination marker, then tap route to get directions.",12,Ui.MUTED,false);bottom.addView(status);bottom.addView(Ui.gap(this,10));
        Button route=Ui.button(this,"Show Route & Distance",true);bottom.addView(route,Ui.lp(this,-1,48));
        route.setOnClickListener(v->{TripPlanner.Place dest=TripPlanner.find(mapTarget);if(dest==null && currentPlan!=null)for(TripPlanner.Stop s:currentPlan.stops){dest=TripPlanner.find(s.placeId);if(dest!=null)break;}
            if(dest==null){toast("Please tap a destination map pin first.");return;}
            TripPlanner.Place target=dest;status.setText("Calculating route...");requestRoute(target,status);});
        FrameLayout.LayoutParams bottomLp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);bottomLp.setMargins(Ui.dp(this,16),0,Ui.dp(this,16),Ui.dp(this,20));root.addView(bottom,bottomLp);
        map.onResume();}
    private BitmapDrawable pin(int color){int w=Ui.dp(this,32),h=Ui.dp(this,44);Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);paint.setColor(color);Path path=new Path();path.moveTo(w/2f,h-2);path.cubicTo(w*.31f,h*.68f,w*.08f,h*.46f,w*.08f,h*.30f);
        path.cubicTo(w*.08f,h*.03f,w*.92f,h*.03f,w*.92f,h*.30f);path.cubicTo(w*.92f,h*.46f,w*.69f,h*.68f,w/2f,h-2);path.close();canvas.drawPath(path,paint);
        paint.setColor(color==Ui.TEAL?Ui.LIME:Ui.TEAL);canvas.drawCircle(w/2f,h*.32f,w*.13f,paint);return new BitmapDrawable(getResources(),bitmap);}
    private void requestRoute(TripPlanner.Place target,TextView status){Location origin=currentLocation;
        io.execute(()->{try{String url=String.format(Locale.US,"https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",origin.getLongitude(),origin.getLatitude(),target.lon,target.lat);
            HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setRequestProperty("User-Agent","TripMind-StudentProject/1.0");
            if(c.getResponseCode()!=200)throw new Exception("routing HTTP "+c.getResponseCode());StringBuilder raw=new StringBuilder();try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()))){String line;while((line=r.readLine())!=null)raw.append(line);}c.disconnect();
            JSONObject route=new JSONObject(raw.toString()).getJSONArray("routes").getJSONObject(0);double km=route.getDouble("distance")/1000, minutes=route.getDouble("duration")/60;
            JSONArray coordinates=route.getJSONObject("geometry").getJSONArray("coordinates");ArrayList<GeoPoint> points=new ArrayList<>();for(int i=0;i<coordinates.length();i++){JSONArray pair=coordinates.getJSONArray(i);points.add(new GeoPoint(pair.getDouble(1),pair.getDouble(0)));}
            runOnUiThread(()->{if(map==null||!tab.equals("Explore"))return;Polyline line=new Polyline();line.setPoints(points);line.getOutlinePaint().setColor(Ui.TEAL);line.getOutlinePaint().setStrokeWidth(Ui.dp(this,6));map.getOverlays().add(line);
                map.zoomToBoundingBox(BoundingBox.fromGeoPoints(points),true,Ui.dp(this,80));map.invalidate();status.setText(String.format(Locale.getDefault(),"To %s · %.1f km · %.0f mins (driving)",target.name,km,minutes));});
        }catch(Exception e){
            float[] results=new float[1];
            Location.distanceBetween(origin.getLatitude(), origin.getLongitude(), target.lat, target.lon, results);
            double km = results[0] / 1000.0;
            double minutes = (km / 30.0) * 60.0;
            ArrayList<GeoPoint> points=new ArrayList<>();
            points.add(new GeoPoint(origin.getLatitude(), origin.getLongitude()));
            points.add(new GeoPoint(target.lat, target.lon));
            runOnUiThread(()->{if(map==null||!tab.equals("Explore"))return;Polyline line=new Polyline();line.setPoints(points);line.getOutlinePaint().setColor(Ui.TEAL);line.getOutlinePaint().setStrokeWidth(Ui.dp(this,6));map.getOverlays().add(line);
                BoundingBox box=new BoundingBox(Math.max(origin.getLatitude(),target.lat)+0.01, Math.max(origin.getLongitude(),target.lon)+0.01, Math.min(origin.getLatitude(),target.lat)-0.01, Math.min(origin.getLongitude(),target.lon)-0.01);
                map.zoomToBoundingBox(box,true,Ui.dp(this,80));map.invalidate();status.setText(String.format(Locale.getDefault(),"To %s · %.1f km · %.0f mins (direct route)",target.name,km,minutes));});
        }});}
    private void toast(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
}
