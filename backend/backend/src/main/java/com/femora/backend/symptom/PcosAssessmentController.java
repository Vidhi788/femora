package com.femora.backend.symptom;

import com.femora.backend.security.UserIdGuard;
import com.femora.backend.profile.UserProfileRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import com.femora.backend.cycle.PeriodLog;
import com.femora.backend.cycle.PeriodLogRepository;

@RestController
@RequestMapping("/api/symptom-check/pcos/v3")
public class PcosAssessmentController {
    private final UserProfileRepository profiles;
    private final SymptomCheckHistoryRepository history;
    private final PcosMlClient ml;
    private final PeriodLogRepository logs;
    public PcosAssessmentController(UserProfileRepository profiles, SymptomCheckHistoryRepository history, PcosMlClient ml, PeriodLogRepository logs) {
        this.profiles=profiles; this.history=history; this.ml=ml; this.logs=logs;
    }
    public record Request(List<String> flags, Boolean confirmed, String pregnancy, String diagnosis, String medication,
        String menarche, String cycle, String gap, String frequency, String rapid,
        Boolean weightGain, Boolean hairGrowth, Boolean skinDarkening, Boolean hairLoss, Boolean pimples,
        String family, String nursing, String length, String changed, String tracking, String snapshot) {}

    @GetMapping("/tracking")
    public ResponseEntity<?> tracking() {
        Long me = UserIdGuard.currentUserId();
        if (me == null) return ResponseEntity.status(401).build();
        return ResponseEntity.ok(Map.of("snapshot", snapshot(me)));
    }

    String snapshot(Long me) {
        return summarize(logs.findByUserIdOrderByStartDateDesc(me), LocalDate.now(ZoneId.of("Asia/Kolkata")));
    }

    static String summarize(List<PeriodLog> logs, LocalDate today) {
        var dates = new TreeMap<LocalDate, Boolean>(Comparator.reverseOrder());
        for (var log : logs) {
            LocalDate day = log.getStartDate();
            if (log.isPeriod() && !day.isAfter(today) && day.isAfter(today.minusYears(1)))
                dates.merge(day, log.consecutive, (a,b) -> a && b);
        }
        List<Integer> gaps = new ArrayList<>();
        LocalDate newer = null;
        for (var day : dates.keySet()) {
            if (newer != null && dates.get(newer)) gaps.add((int)ChronoUnit.DAYS.between(day, newer));
            newer = day;
        }
        if (dates.isEmpty()) return "0";
        String base = dates.size()+","+dates.firstKey()+","+gaps.size();
        if (gaps.isEmpty()) return base;
        List<Integer> sorted = gaps.stream().sorted().toList();
        int n = sorted.size();
        double median = (sorted.get((n-1)/2)+sorted.get(n/2))/2.0;
        return base+","+sorted.get(0)+","+sorted.get(n-1)+","+median+","+
            Math.round(gaps.stream().mapToInt(i->i).average().orElseThrow()*10)/10.0+","+gaps.get(0);
    }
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
        var alerts=flags.stream().filter(f -> f != null && FLAGS.contains(f)).distinct().toList();
        if (!alerts.isEmpty()) {
            List<String> findings=new ArrayList<>(), steps=new ArrayList<>();
            findings.add(ALERT);
            steps.add(EMERGENCY);
            return save(me,"URGENT",findings,steps,"not_run","flags="+String.join(",",alerts));
        }
        if(!flags.equals(List.of("none")))throw new CheckException(400,"Complete the safety check explicitly.");
        String pregnancy=choice(r.pregnancy(),TRI), diagnosis=choice(r.diagnosis(),TRI), medication=choice(r.medication(),TRI);
        String menarche=choice(r.menarche(),Set.of("under3","first","oneToThree","over3","unknown"));
        String cycle=choice(r.cycle(),Set.of("regular","irregular","unknown"));
        String gap=choice(r.gap(),TRI), frequency=choice(r.frequency(),Set.of("under8","eightplus","unknown"));
        String rapid=Boolean.TRUE.equals(r.hairGrowth())||Boolean.TRUE.equals(r.hairLoss())?choice(r.rapid(),TRI):"na";
        var p=profiles.findByUserId(me).orElse(null);
        Integer age=p==null?null:p.getAge(); Double h=p==null?null:p.getHeightCm(), w=p==null?null:p.getWeightKg();
        boolean confirmed=Boolean.TRUE.equals(r.confirmed());
        String family=choice(r.family(),TRI), nursing=choice(r.nursing(),TRI), changed=choice(r.changed(),TRI);
        String length=choice(r.length(),Set.of("short","usual","long","veryLong","varies","unknown"));
        String tracking=choice(r.tracking(),Set.of("confirmed","partial","skip"));
        String snapshot="skip";
        if (!tracking.equals("skip")) {
            snapshot=snapshot(me);
            if (snapshot.equals("0") || !snapshot.equals(r.snapshot()))
                throw new CheckException(400,"Your logs changed. Reload the checker or choose to skip the tracker.");
        }
        List<String> findings=new ArrayList<>(), steps=new ArrayList<>();
        boolean adultPattern=menarche.equals("over3");
        boolean early=menarche.equals("oneToThree");
        boolean outside=(adultPattern || early) && (length.equals("short") || length.equals("veryLong")
                || (adultPattern && length.equals("long")));
        // The research model has a single cycle feature. Keep the individual
        // observations in the report and count overlapping answers only once.
        boolean variable=cycle.equals("irregular") || length.equals("varies");
        boolean timingConcern=outside || frequency.equals("under8") || gap.equals("yes");
        boolean irregular=variable || timingConcern;
        if (variable) findings.add(VARIABLE);
        if (frequency.equals("under8")) findings.add(INFREQUENT);
        if (outside) {
            if (length.equals("short")) findings.add(SHORT);
            else findings.add(LONG);
        }
        if (gap.equals("yes")) findings.add(GAP);
        if (changed.equals("yes")) findings.add(CHANGED);
        if (irregular || changed.equals("yes"))
            steps.add(TIMING_REVIEW);
        if(Boolean.TRUE.equals(r.hairGrowth()))findings.add(HAIR);
        if(Boolean.TRUE.equals(r.pimples()))findings.add(ACNE);
        if(Boolean.TRUE.equals(r.hairLoss()))findings.add(LOSS);
        if(Boolean.TRUE.equals(r.skinDarkening()))findings.add(PATCHES);
        if(Boolean.TRUE.equals(r.weightGain()))findings.add(WEIGHT);
        boolean associated=irregular || Boolean.TRUE.equals(r.hairGrowth())
                || Boolean.TRUE.equals(r.pimples()) || Boolean.TRUE.equals(r.hairLoss());
        if (family.equals("yes")) findings.add(FAMILY);
        if (nursing.equals("yes")) findings.add(NURSING);
        if (medication.equals("yes")) findings.add(HORMONES);
        if (menarche.equals("first")) findings.add(FIRST_YEAR);
        if (rapid.equals("yes")) steps.add(0,RAPID);
        if (!pregnancy.equals("no")) steps.add(PREGNANCY);
        if (diagnosis.equals("yes")) steps.add(CARE);
        if (Boolean.TRUE.equals(r.hairGrowth()) || Boolean.TRUE.equals(r.hairLoss()) || Boolean.TRUE.equals(r.pimples()))
            steps.add(HAIR_REVIEW);
        boolean measurements=confirmed && age!=null && h!=null && w!=null && h>=100 && h<=220 && w>=25 && w<=200;
        boolean incomplete=List.of(cycle,gap,frequency,rapid,length,changed,diagnosis,nursing,medication,menarche).contains("unknown")
                || r.weightGain()==null || r.hairGrowth()==null || r.skinDarkening()==null || r.hairLoss()==null || r.pimples()==null;
        if (incomplete) findings.add(UNCERTAIN);
        String level, research="not_run";
        if (rapid.equals("yes")) level="PROMPT_REVIEW";
        else if (!pregnancy.equals("no")) level="PREGNANCY_CONTEXT";
        else if (diagnosis.equals("yes")) level="EXISTING_DIAGNOSIS";
        else if (confirmed && age!=null && (age<20 || age>48)) level="OUT_OF_RANGE";
        else if (incomplete || !adultPattern || !medication.equals("no") || !nursing.equals("no")
                || !confirmed || age==null) level="INSUFFICIENT";
        else {
            // Descriptive symptom groups only. Isolated acne, thinning, weight
            // changes or family history cannot establish androgen excess.
            if (timingConcern && Boolean.TRUE.equals(r.hairGrowth())) {
                level="STRONG_MATCH";
                steps.add(0,PCOS_REVIEW);
            } else if (associated) {
                level="SOME_MATCH";
            } else {
                level="FEW_MATCH";
                steps.add(TRACK);
            }
        }
        if (measurements && Set.of("STRONG_MATCH","SOME_MATCH","FEW_MATCH").contains(level)) {
            Map<String,Object> input=new LinkedHashMap<>();input.put("age",age);input.put("height_cm",h);input.put("weight_kg",w);input.put("irregular_cycle",irregular);input.put("weight_gain",r.weightGain());input.put("hair_growth",r.hairGrowth());input.put("skin_darkening",r.skinDarkening());input.put("hair_loss",r.hairLoss());input.put("pimples",r.pimples());
            try{research=ml.predict(input)>=0.20?"above":"below";}catch(PcosMlClient.MlUnavailableException ex){research="unavailable";}
        }
        if (findings.isEmpty()) findings.add(CONTEXT);
        if (steps.isEmpty() || level.equals("FEW_MATCH")) steps.add(REVIEW);
        if (!level.equals("FEW_MATCH")) steps.add(BRING_DATES);
        String audit="flags=none;confirmed="+confirmed+";age="+(confirmed?age:null)+";pregnancy="+pregnancy+";diagnosis="+diagnosis+";medication="+medication+";menarche="+menarche+";cycle="+cycle+";gap90="+gap+";frequency="+frequency+";rapid="+rapid+";weightGain="+bit(r.weightGain())+";hairGrowth="+bit(r.hairGrowth())+";skinDarkening="+bit(r.skinDarkening())+";hairLoss="+bit(r.hairLoss())+";pimples="+bit(r.pimples());
        audit+=";family="+family+";nursing="+nursing+";length="+length+";changed="+changed+";tracking="+tracking;
        if (!tracking.equals("skip")) audit+=";snapshot="+snapshot;
        if (measurements) audit+=";height="+(Math.round(h*10)/10.0)+";weight="+(Math.round(w*10)/10.0);
        return save(me,level,findings,steps,research,audit);
    }
    // Stable codes keep report snapshots inside the existing 500-character answers column.
    // Append new codes for new wording, preserving previous report text.
    private static final String PCOS_REVIEW="b";
    private static final String TRACK="c";
    private static final String ALERT="A";
    private static final String EMERGENCY="B";
    private static final String VARIABLE="C";
    private static final String INFREQUENT="D";
    private static final String SHORT="E";
    private static final String LONG="F";
    private static final String GAP="G";
    private static final String CHANGED="H";
    private static final String TIMING_REVIEW="I";
    private static final String HAIR="J";
    private static final String ACNE="K";
    private static final String LOSS="L";
    private static final String PATCHES="M";
    private static final String WEIGHT="N";
    private static final String FAMILY="O";
    private static final String NURSING="P";
    private static final String HORMONES="Q";
    private static final String FIRST_YEAR="R";
    private static final String RAPID="S";
    private static final String PREGNANCY="T";
    private static final String CARE="U";
    private static final String HAIR_REVIEW="V";
    private static final String UNCERTAIN="W";
    private static final String NO_SIGNS="X";
    private static final String CONTEXT="Y";
    private static final String REVIEW="Z";
    private static final String BRING_DATES="a";
    private static final Map<String,String> MESSAGES=Map.ofEntries(
        Map.entry(PCOS_REVIEW, "Ask for a PCOS evaluation. Mention both the timing of your periods and the extra hair growth, including when each began."),
        Map.entry(TRACK, "Track period starts and any new skin or hair changes over your next cycles."),
        Map.entry(ALERT, "You selected symptoms that may need emergency attention."),
        Map.entry(EMERGENCY, "Seek emergency care now. Call 112 in India or your local emergency number."),
        Map.entry(VARIABLE, "Your cycle timing varies."),
        Map.entry(INFREQUENT, "You reported fewer than eight periods in the past year. Even predictable cycles can be infrequent."),
        Map.entry(SHORT, "You reported intervals under 21 days."),
        Map.entry(LONG, "Your usual interval is longer than expected for the time since your first period."),
        Map.entry(GAP, "You reported more than 90 days between periods."),
        Map.entry(CHANGED, "You noticed a recent change in your cycle pattern."),
        Map.entry(TIMING_REVIEW, "Review your period timing with a clinician. Ask about other possible causes of changes in bleeding."),
        Map.entry(HAIR, "Excess facial or body hair can be associated with androgen changes."),
        Map.entry(ACNE, "Acne is not specific to PCOS."),
        Map.entry(LOSS, "Scalp hair loss has several possible causes."),
        Map.entry(PATCHES, "Darkened skin patches may warrant metabolic or skin evaluation."),
        Map.entry(WEIGHT, "Weight changes have many causes and do not establish PCOS."),
        Map.entry(FAMILY, "You reported PCOS in a close relative. Mention this at your appointment."),
        Map.entry(NURSING, "Breastfeeding or recent childbirth can affect your periods."),
        Map.entry(HORMONES, "Hormonal treatment can change bleeding patterns. Tell your clinician which medicines you use."),
        Map.entry(FIRST_YEAR, "Cycle timing often varies during the first year after periods begin."),
        Map.entry(RAPID, "Arrange prompt clinical evaluation for rapidly developing hair changes."),
        Map.entry(PREGNANCY, "If pregnancy is possible, consider a pregnancy test and contact a clinician. Seek urgent care for pelvic pain or bleeding."),
        Map.entry(CARE, "Review symptoms and treatment goals with your PCOS care team."),
        Map.entry(HAIR_REVIEW, "Discuss when skin or hair changes started and whether hormone testing is appropriate."),
        Map.entry(UNCERTAIN, "Some answers were uncertain. They were left open in this assessment."),
        Map.entry(NO_SIGNS, "You reported none of the main cycle, hair or skin concerns we asked about."),
        Map.entry(CONTEXT, "Your health context needs individual review. This assessment cannot exclude PCOS."),
        Map.entry(REVIEW, "Discuss persistent, changing or concerning symptoms with a healthcare professional."),
        Map.entry(BRING_DATES, "Bring confirmed period dates and symptom history to your consultation.")
    );
    static List<String> expand(String codes) {
        return codes.chars().mapToObj(c->MESSAGES.get(String.valueOf((char)c))).toList();
    }
    Map<String,Object> save(Long me,String level,List<String> findings,List<String> steps,String research,String audit){
        String facts=String.join("",findings), actions=String.join("",steps);
        String stored="v4;"+facts+";"+actions+";"+audit+";research="+research;
        var row=history.save(new SymptomCheckHistory(me,"pcos",level,null,stored));
        return Map.of("id",row.getId(),"level",level,"findings",expand(facts),"nextSteps",expand(actions),"research",research.equals("unavailable")?"unavailable":research.equals("not_run")?"not_run":"completed","answers",audit,"createdAt",row.getCreatedAt().toString(),"disclaimer",CheckResult.DISCLAIMER);
    }
}
