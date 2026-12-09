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
}
