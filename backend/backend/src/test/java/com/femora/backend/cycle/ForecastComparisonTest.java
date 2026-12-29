package com.femora.backend.cycle;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ForecastComparisonTest {
    // Deterministic illustrative sequences only. Evaluate the next unseen interval at every step.
    @Test void walkForward() {
        Map<String,List<Integer>> scenarios=new LinkedHashMap<>();
        scenarios.put("steady",List.of(28,29,27,28,28,29,28,27,28,29));
        scenarios.put("long",List.of(60,61,59,60,60,58,61,60,59,62));
        scenarios.put("short",List.of(18,19,18,20,18,19,18,19,17,18));
        scenarios.put("variable",List.of(25,42,31,55,38,29,35,46,30,42));
        scenarios.put("shift",List.of(28,29,28,42,43,42,41,42,42,41));
        scenarios.put("possible gap",List.of(28,29,27,56,29,28,27,28,29,28));
        for (var entry:scenarios.entrySet()) {
            var seq=entry.getValue();
            double meanError=0,weightedError=0,probError=0;
            int hits=0;
            for(int i=3;i<seq.size();i++){
                var past=seq.subList(0,i);
                int next=seq.get(i);
                var sorted=past.stream().sorted().toList();
                int center=sorted.get((i-1)/2);
                int low=sorted.get((int)Math.floor(.1*(i-1)));
                int high=sorted.get((int)Math.ceil(.9*(i-1)));
                if(next>=low && next<=high)hits++;
                meanError+=Math.abs(next-Math.round(past.stream().mapToInt(v->v).average().orElseThrow()));
                weightedError+=Math.abs(next-CycleCalculator.weightedMedian(past));
                probError+=Math.abs(next-center);
            }
            double n=seq.size()-3;
            System.out.printf(Locale.ROOT,"%s: mean %.2f, weighted median %.2f, empirical median %.2f, empirical 10-90%% window %d/%d%n",
                    entry.getKey(),meanError/n,weightedError/n,probError/n,hits,(int)n);
            if(entry.getKey().equals("steady")) {
                assertEquals(7,hits);
                assertEquals(3,weightedError);
            }
            if(entry.getKey().equals("possible gap")) assertTrue(weightedError<meanError);
            if(entry.getKey().equals("variable")) assertTrue(meanError<weightedError);
        }
    }
}
