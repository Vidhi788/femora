package com.femora.backend.symptom;

import com.femora.backend.security.UserIdGuard;
import com.femora.backend.profile.UserProfileRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/symptom-check/pcos/v3")
public class PcosAssessmentController {
    private final UserProfileRepository profiles;
    private final SymptomCheckHistoryRepository history;
    private final PcosMlClient ml;
    public PcosAssessmentController(UserProfileRepository profiles, SymptomCheckHistoryRepository history, PcosMlClient ml) {
        this.profiles=profiles; this.history=history; this.ml=ml;
    }
    public record Request(List<String> flags, Boolean confirmed, String pregnancy, String diagnosis, String medication,
        String menarche, String cycle, String gap, String frequency, String rapid,
        Boolean weightGain, Boolean hairGrowth, Boolean skinDarkening, Boolean hairLoss, Boolean pimples) {}
    static final Set<String> FLAGS=Set.of("breathing","chest","faint","bleeding","pain","pregnancyPain");
    static final Set<String> TRI=Set.of("yes","no","unknown");
    static String choice(String value, Set<String> allowed) {
        if(value==null || !allowed.contains(value)) throw new CheckException(400,"Please complete the assessment questions.");
        return value;
    }
    static String bit(Boolean b){return b==null?"unknown":b?"yes":"no";}
    @PostMapping
    public ResponseEntity<?> assess(@RequestBody Request r){
        Long me=UserIdGuard.currentUserId(); if(me==null)return ResponseEntity.status(401).build();
        try{return ResponseEntity.ok(run(me,r));}catch(CheckException e){return ResponseEntity.status(e.getStatus()).body(Map.of("message",e.getMessage()));}
    }
    Map<String,Object> run(Long me, Request r){
        List<String> flags=r.flags()==null?List.of():r.flags();
        if(flags.stream().anyMatch(f -> f != null && FLAGS.contains(f))) return save(me,"URGENT",List.of("Reported urgent warning signs: "+String.join(", ",flags.stream().filter(f -> f != null && FLAGS.contains(f)).toList())),List.of("Seek emergency medical care now. Call 112 in India if needed. Do not wait for this assessment."),"not_run","flags="+String.join(",",flags.stream().filter(f -> f != null && FLAGS.contains(f)).distinct().toList()));
        if(!flags.equals(List.of("none")))throw new CheckException(400,"Complete the safety check explicitly.");
        String pregnancy=choice(r.pregnancy(),TRI), diagnosis=choice(r.diagnosis(),TRI), medication=choice(r.medication(),TRI);
        String menarche=choice(r.menarche(),Set.of("under3","over3","unknown"));
        String cycle=choice(r.cycle(),Set.of("regular","irregular","unknown"));
        String gap=choice(r.gap(),TRI), frequency=choice(r.frequency(),Set.of("under8","eightplus","unknown"));
        String rapid=Boolean.TRUE.equals(r.hairGrowth())||Boolean.TRUE.equals(r.hairLoss())?choice(r.rapid(),TRI):"na";
        var p=profiles.findByUserId(me).orElse(null);
        Integer age=p==null?null:p.getAge(); Double h=p==null?null:p.getHeightCm(), w=p==null?null:p.getWeightKg();
        boolean confirmed=Boolean.TRUE.equals(r.confirmed());
        boolean irregular=cycle.equals("irregular")||gap.equals("yes")||frequency.equals("under8");
        boolean conflict=cycle.equals("regular")&&irregular;
        List<String> findings=new ArrayList<>(), steps=new ArrayList<>();
        if(irregular)findings.add("Reported infrequent or irregular periods can reflect ovulatory changes; other causes are possible.");
        if(gap.equals("yes"))findings.add("A reported gap over 90 days deserves clinical review.");
        if(Boolean.TRUE.equals(r.hairGrowth()))findings.add("Excess facial or body hair can be associated with androgen changes.");
        if(Boolean.TRUE.equals(r.pimples()))findings.add("Acne is not specific to PCOS.");
        if(Boolean.TRUE.equals(r.hairLoss()))findings.add("Scalp hair loss has several possible causes.");
        if(Boolean.TRUE.equals(r.skinDarkening()))findings.add("Darkened skin patches may warrant metabolic or skin evaluation.");
        if(Boolean.TRUE.equals(r.weightGain()))findings.add("Weight changes have many causes and do not establish PCOS.");
        if(conflict)findings.add("Cycle answers conflict; clarify your menstrual history with a clinician.");
        boolean signs=!findings.isEmpty();
        String level=signs?"REVIEW":"NO_REPORTED_SIGNS", research="not_run";
        boolean complete=confirmed&&age!=null&&h!=null&&w!=null&&Double.isFinite(h)&&Double.isFinite(w)&&h>=100&&h<=220&&w>=25&&w<=200&&r.weightGain()!=null&&r.hairGrowth()!=null&&r.skinDarkening()!=null&&r.hairLoss()!=null&&r.pimples()!=null&&!cycle.equals("unknown")&&!gap.equals("unknown")&&!frequency.equals("unknown")&&!conflict;
        if(!pregnancy.equals("no")){level="PREGNANCY_CONTEXT"; findings.add("Pregnancy or uncertainty about pregnancy changes how missed periods are interpreted.");steps.add("Consider a pregnancy test if pregnancy is possible and contact a clinician for advice.");}
        else if(rapid.equals("yes")){level="PROMPT_REVIEW";steps.add("Arrange prompt clinical evaluation for rapidly developing hair changes.");}
        else if(diagnosis.equals("yes")){level="EXISTING_DIAGNOSIS";steps.add("Discuss new or persistent symptoms with your treating clinician.");}
        else if(confirmed&&age!=null&&(age<20||age>48)){level="OUT_OF_RANGE";findings.add("Age is outside the model research range of 20–48; age-specific clinical assessment is needed.");}
        else if(!complete||!diagnosis.equals("no")||!medication.equals("no")||!menarche.equals("over3")||rapid.equals("unknown")){level="INSUFFICIENT";findings.add("Missing or contextual information prevents research inference. This does not exclude PCOS.");}
        else {
            Map<String,Object> input=new LinkedHashMap<>();input.put("age",age);input.put("height_cm",h);input.put("weight_kg",w);input.put("irregular_cycle",irregular);input.put("weight_gain",r.weightGain());input.put("hair_growth",r.hairGrowth());input.put("skin_darkening",r.skinDarkening());input.put("hair_loss",r.hairLoss());input.put("pimples",r.pimples());
            try{research=ml.predict(input)>=0.20?"above":"below";}catch(PcosMlClient.MlUnavailableException ex){research="unavailable";}
        }
        if(findings.isEmpty())findings.add("No listed signs were reported. This does not rule out PCOS or other conditions.");
        steps.add("Discuss persistent, changing or concerning symptoms with a healthcare professional.");steps.add("Bring confirmed period dates and symptom history to your consultation.");
        String audit="confirmed="+confirmed+";age="+(confirmed?age:null)+";pregnancy="+pregnancy+";diagnosis="+diagnosis+";medication="+medication+";menarche="+menarche+";cycle="+cycle+";gap90="+gap+";frequency="+frequency+";rapid="+rapid+";weightGain="+bit(r.weightGain())+";hairGrowth="+bit(r.hairGrowth())+";skinDarkening="+bit(r.skinDarkening())+";hairLoss="+bit(r.hairLoss())+";pimples="+bit(r.pimples());
        return save(me,level,findings,steps,research,audit);
    }
    Map<String,Object> save(Long me,String level,List<String> findings,List<String> steps,String research,String audit){
        String stored="v3;"+audit+";research="+research;
        var row=history.save(new SymptomCheckHistory(me,"pcos",level,null,stored));
        return Map.of("id",row.getId(),"level",level,"findings",findings,"nextSteps",steps,"research",research.equals("unavailable")?"unavailable":research.equals("not_run")?"not_run":"completed","answers",audit,"createdAt",row.getCreatedAt().toString(),"disclaimer",CheckResult.DISCLAIMER);
    }
}
