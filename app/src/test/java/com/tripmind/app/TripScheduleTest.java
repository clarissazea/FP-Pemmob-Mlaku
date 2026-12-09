package com.tripmind.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class TripScheduleTest {
 @Test public void beachMallAndMealSchedule(){
  TripSchedule.Options o=new TripSchedule.Options();o.categories=Arrays.asList("Pantai","Mall & Shopping");
  TripPlanner.Plan p=TripPlanner.make("Pantai dan mall",500000,1,true,true,null,"Maksimalkan Budget",Collections.emptyList(),o);
  assertFalse(p.stops.isEmpty());assertTrue(TripPlanner.hasMeal(p,"Makan siang"));assertTrue(TripPlanner.hasMeal(p,"Makan malam"));
  int time=o.start,sum=0;List<TripPlanner.Place> visits=new ArrayList<>();
  for(TripPlanner.Stop s:p.stops){int arrival=TripSchedule.parse(s.time),end=TripSchedule.parse(s.endTime);assertTrue(arrival>=time+s.travelMinutes);assertEquals(s.durationMinutes,end-arrival);assertTrue(end<=o.end);time=end;sum+=s.cost;if(!TripPlanner.meal(s))visits.add(TripPlanner.find(s.placeId));}
  assertTrue(TripSchedule.covers(visits,o.categories));assertTrue(p.total<=p.budget);assertEquals(sum+p.transport+p.reserve+p.shoppingAllowance,p.total);
 }
 @Test public void insufficientTime(){TripSchedule.Options o=new TripSchedule.Options();o.start=540;o.end=660;assertTrue(TripPlanner.make("Wisata",300000,1,true,true,null,"Maksimalkan Budget",Collections.emptyList(),o).stops.isEmpty());}
 @Test public void groupBudgetAndActualOrigin(){TripSchedule.Options o=new TripSchedule.Options();o.date="2026-12-10";o.origin="GPS test";o.lat=-7.2819;o.lon=112.7945;TripPlanner.Plan p=TripPlanner.make("Wisata",200000,2,true,true,null,"Maksimalkan Budget",Collections.emptyList(),o);assertFalse(p.stops.isEmpty());assertTrue(p.total<=200000);assertEquals(2,p.people);assertEquals(o.lat,p.options.lat,0.00001);assertEquals(o.lon,p.options.lon,0.00001);assertEquals(o.date,p.options.date);}
 @Test public void selectedCategoriesAreEnforced(){TripSchedule.Options o=new TripSchedule.Options();o.categories=Arrays.asList("Pantai");TripPlanner.Plan p=TripPlanner.make("pantai",300000,1,false,false,null,"Seimbang",Collections.emptyList(),o);assertFalse(p.stops.isEmpty());assertTrue(TripSchedule.covers(p.stops.stream().map(s->TripPlanner.find(s.placeId)).filter(Objects::nonNull).collect(java.util.stream.Collectors.toList()),o.categories));}
}
