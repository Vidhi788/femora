package com.femora.backend.symptom;

import com.femora.backend.security.UserIdGuard;
import com.femora.backend.profile.*;
import com.femora.backend.repository.UserRepository;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WomensHealthTest {
    @Test void guidanceAndSafety() {
        try(var auth=mockStatic(UserIdGuard.class)){
            auth.when(UserIdGuard::currentUserId).thenReturn(1L);
            var profiles=mock(UserProfileRepository.class);
            var profile=new UserProfile();
            profile.setAge(48);
            when(profiles.findByUserId(1L)).thenReturn(Optional.of(profile));
            var history=mock(SymptomCheckHistoryRepository.class);
            when(history.save(any(SymptomCheckHistory.class))).thenAnswer(call->{
                SymptomCheckHistory row=call.getArgument(0);
                assertTrue(row.getAnswers().length()<=500);
                var saved=spy(row);
                doReturn(1L).when(saved).getId();
                return saved;
            });
            var controller=new WomensHealthController(history,profiles,mock(UserRepository.class));
            var examples=Map.of("endometriosis","persistent","pms","impact","period_pain","between","menopause","postBleeding");
            examples.forEach((condition,key)->{
                var answers=new HashMap<String,String>();
                WomensHealthController.SAFETY.forEach(k->answers.put(k,"no"));
                answers.put("pregnancy","no");
                WomensHealthController.QUESTIONS.get(condition).forEach(k->answers.put(k,"no"));
                answers.put(key,"yes");
                var r=new WomensHealthController.Request(condition,answers,48);
                assertEquals("PROMPT_REVIEW",((Map<?,?>)controller.assess(r).getBody()).get("level"));
                answers.put("severePain","yes");
                assertEquals("URGENT",((Map<?,?>)controller.assess(r).getBody()).get("level"));
            });
        }
    }
}
