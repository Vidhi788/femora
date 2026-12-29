package com.femora.backend.symptom;

import com.femora.backend.cycle.*;
import com.femora.backend.profile.*;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PcosAssessmentTest {
    final PeriodLogRepository logs=mock(PeriodLogRepository.class);
    final UserProfileRepository profiles=mock(UserProfileRepository.class);
    final SymptomCheckHistoryRepository history=mock(SymptomCheckHistoryRepository.class);
    final PcosMlClient ml=mock(PcosMlClient.class);
    final PcosAssessmentController controller=new PcosAssessmentController(profiles,history,ml,logs);
    String saved;

    PcosAssessmentTest() {
        var user=new UserProfile();
        user.setAge(28);
        user.setHeightCm(162.0);
        user.setWeightKg(62.0);
        when(profiles.findByUserId(1L)).thenReturn(Optional.of(user));
        when(history.save(any(SymptomCheckHistory.class))).thenAnswer(call -> {
            SymptomCheckHistory row=call.getArgument(0);
            saved=row.getAnswers();
            assertTrue(saved.length()<=500);
            var result=mock(SymptomCheckHistory.class);
            when(result.getId()).thenReturn(1L);
            when(result.getCreatedAt()).thenReturn(row.getCreatedAt());
            return result;
        });
    }

    @Test void longPredictableIntervals() {
        var r=new PcosAssessmentController.Request(List.of("none"),true,"no","no","no","over3",
            "regular","no","under8",null,false,false,false,false,false,"no","no","veryLong","no","skip",null);
        var result=controller.run(1L,r);
        assertEquals("SOME_MATCH",result.get("level"));
        assertTrue(result.get("findings").toString().contains("infrequent"));
        String[] parts=saved.split(";",4);
        assertEquals(result.get("findings"),PcosAssessmentController.expand(parts[1]));
        assertEquals(result.get("nextSteps"),PcosAssessmentController.expand(parts[2]));
        verify(ml).predict(argThat(input -> Boolean.TRUE.equals(input.get("irregular_cycle"))));
    }

    private PcosAssessmentController.Request answers(String length, String gap, String frequency, Boolean hair) {
        return new PcosAssessmentController.Request(List.of("none"),true,"no","no","no","over3",
            "regular",gap,frequency,"no",false,hair,false,false,false,"no","no",length,"no","skip",null);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
        "long,no,eightplus", "veryLong,no,eightplus", "usual,no,under8", "usual,yes,eightplus",
        "varies,no,eightplus", "short,no,eightplus"
    })
    void timingAloneRunsResearch(String length,String gap,String frequency) {
        var result=controller.run(1L,answers(length,gap,frequency,false));
        assertEquals("completed",result.get("research"));
        assertEquals("SOME_MATCH",result.get("level"));
        verify(ml).predict(argThat(input -> Boolean.TRUE.equals(input.get("irregular_cycle"))));
    }

    @Test void combinedSignsRemainVisibleOffline() {
        var request=answers("long","no","eightplus",true);
        when(ml.predict(anyMap())).thenReturn(0.01).thenThrow(new PcosMlClient.MlUnavailableException("offline",null));
        var online=controller.run(1L,request);
        var offline=controller.run(1L,request);
        assertEquals("completed",online.get("research"));
        assertEquals("unavailable",offline.get("research"));
        assertEquals("STRONG_MATCH",online.get("level"));
        for (String field:List.of("level","findings","nextSteps")) assertEquals(online.get(field),offline.get(field));
        assertTrue(offline.get("nextSteps").toString().contains("PCOS evaluation"));
    }

    @Test void fewSymptomsEvenWithHighResearchScore() {
        when(ml.predict(anyMap())).thenReturn(.96);
        var result=controller.run(1L,answers("usual","no","eightplus",false));
        assertEquals("FEW_MATCH",result.get("level"));
        verify(ml).predict(argThat(input -> Boolean.FALSE.equals(input.get("irregular_cycle"))));
    }

    @Test void missingSymptomIsNotNegative() {
        var result=controller.run(1L,answers("veryLong","yes","under8",null));
        assertEquals("INSUFFICIENT",result.get("level"));
        verifyNoInteractions(ml);
    }

    @Test void emergencyWithoutProfile() {
        var r=new PcosAssessmentController.Request(List.of("chest"),null,null,null,null,null,null,null,
            null,null,null,null,null,null,null,null,null,null,null,null,null);
        assertEquals("URGENT",controller.run(1L,r).get("level"));
        verifyNoInteractions(ml,profiles,logs);
    }

    @Test void consecutiveOnly() {
        var now=LocalDate.of(2026,12,22);
        var missing=new PeriodLog(1L,now.minusDays(60));
        missing.consecutive=false;
        assertEquals("3,2026-12-22,1,60,60,60.0,60.0,60", PcosAssessmentController.summarize(
            List.of(new PeriodLog(1L,now),missing,new PeriodLog(1L,now.minusDays(170))),now));
    }

    @Test void combinedContextAndRapidChanges() {
        var now=LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        when(logs.findByUserIdOrderByStartDateDesc(1L)).thenReturn(
            List.of(new PeriodLog(1L,now),new PeriodLog(1L,now.minusDays(110))));
        var r=new PcosAssessmentController.Request(List.of("none"),true,"unknown","yes","yes","oneToThree",
            "irregular","yes","under8","yes",true,true,true,true,true,"yes","yes","veryLong","yes","confirmed",controller.snapshot(1L));
        var result=controller.run(1L,r);
        assertEquals("PROMPT_REVIEW",result.get("level"));
        assertTrue(result.get("nextSteps").toString().contains("pregnancy"));
        verifyNoInteractions(ml);
    }
}
