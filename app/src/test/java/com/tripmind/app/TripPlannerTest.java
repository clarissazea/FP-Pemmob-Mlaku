package com.tripmind.app;

import static org.junit.Assert.*;
import org.junit.Test;
import java.util.Arrays;

public class TripPlannerTest {
    @Test public void budget300kIncludesBothMealsAndStaysUnderLimit(){
        TripPlanner.Plan p=TripPlanner.make("Aku punya uang 300 ribu termasuk makan siang dan malam",300000,1,true,true,null);
        assertTrue(p.total<=300000);assertEquals(75000,p.food);
        assertTrue(p.stops.stream().anyMatch(s->s.title.contains("Sate Klopo")));
        assertTrue(p.stops.stream().anyMatch(s->s.title.contains("Rawon Setan")));
        assertEquals("Tugu Pahlawan",p.stops.get(0).title);
    }
    @Test public void impossibleBudgetDoesNotPretendPlanFits(){
        TripPlanner.Plan p=TripPlanner.make("Jalan-jalan",20000,1,true,true,null);
        assertTrue(p.stops.isEmpty());assertTrue(p.total>p.budget);
    }
    @Test public void aiChoiceStillValidatedAgainstBudget(){
        TripPlanner.Plan p=TripPlanner.make("wisata",130000,1,true,true,Arrays.asList("zoo","museum10"));
        assertTrue(p.total<=p.budget);
        assertFalse(p.stops.stream().anyMatch(s->s.placeId.equals("zoo")));
    }
}
