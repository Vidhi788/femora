package com.femora.backend.symptom;
import com.femora.backend.security.UserIdGuard;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import com.femora.backend.profile.UserProfileRepository;
import com.femora.backend.repository.UserRepository;
import java.nio.charset.StandardCharsets;
@RestController
@RequestMapping("/api/symptom-check/women")
public class WomensHealthController {
 private final SymptomCheckHistoryRepository history;
 private final UserProfileRepository profiles;
 private final UserRepository users;
 public WomensHealthController(SymptomCheckHistoryRepository history, UserProfileRepository profiles, UserRepository users){this.history=history;this.profiles=profiles;this.users=users;}
 public record Request(String condition, Map<String,String> answers, Integer confirmedAge){}
 static final Set<String> TRI=Set.of("yes","no","unknown");
 static final Map<String,List<String>> QUESTIONS=Map.of(
 "endometriosis",List.of("heavy","periodPain","sexPain","pelvic","irregular","abdominal","back","bowel","fatigue","urine","impact","cyclic","family","persistent"),
 "period_pain",List.of("periodPain","impact","worsening","heavy","nausea","fatigue","headache","between","prolonged"),
 "pms",List.of("before","relief","mood","physical","impact","repeated","clearDays"),
 "menopause",List.of("noPeriods","hormones","hot","changing","postBleeding","sleep","dryness","impact"));
 static final List<String> SAFETY=List.of("chest","faint","severePain","severeBleeding","pregnancyPain","selfHarm");
 @PostMapping public ResponseEntity<?> assess(@RequestBody Request r){
 Long me=UserIdGuard.currentUserId();if(me==null)return ResponseEntity.status(401).build();
 if(r==null||r.condition()==null||!QUESTIONS.containsKey(r.condition())||r.answers()==null)return bad();
 Integer age=profiles.findByUserId(me).map(p->p.getAge()).orElse(null);
 String name=users.findById(me).map(u->u.getName()).orElse("Not provided");
 var a=r.answers();var allowed=new HashSet<>(SAFETY);allowed.addAll(QUESTIONS.get(r.condition()));allowed.add("pregnancy");
 if(!allowed.containsAll(a.keySet())||a.values().stream().anyMatch(v->v==null||!TRI.contains(v)))return bad();
 String level="REVIEW"; String heading="Your symptom summary", meaning="Your answers provide a starting point for understanding your symptoms, not a diagnosis.";List<String> findings=new ArrayList<>(),steps=new ArrayList<>();
 if(SAFETY.stream().anyMatch(k->"yes".equals(a.get(k)))){level="URGENT";findings.add("You reported an urgent warning sign.");steps.add("Seek emergency medical care now. Call 112 in India if needed. Do not wait for this assessment.");}
 else if(SAFETY.stream().anyMatch(k->!"no".equals(a.get(k)))){level="INSUFFICIENT";findings.add("Urgent warning signs could not be excluded.");steps.add("Seek prompt medical advice; if any warning sign is present, seek emergency care now.");}
 else {
 if(age==null||age<1||age>120||!Objects.equals(age,r.confirmedAge()))return ResponseEntity.badRequest().body(Map.of("message","Confirm your current profile age before continuing. Update your profile if it is incorrect."));
 if(!a.containsKey("pregnancy")||!a.keySet().containsAll(QUESTIONS.get(r.condition())))return bad();
 if(r.condition().equals("menopause") && yes(a,"postBleeding") && !"no".equals(a.get("pregnancy"))){
 level="PROMPT_REVIEW";heading="Bleeding after 12 months needs review";
 findings.add("You reported bleeding after a year without a period and possible pregnancy.");
 steps.add("Seek urgent medical advice for bleeding with possible pregnancy.");
 }
 else if(!"no".equals(a.get("pregnancy"))){level="PROMPT_REVIEW"; heading="Pregnancy needs consideration";findings.add("Possible pregnancy changes interpretation of menstrual symptoms.");steps.add("Consider a pregnancy test if appropriate and contact a clinician. Seek urgent care for pain or bleeding with possible pregnancy.");}
 else switch(r.condition()){
 case "endometriosis" -> {
 heading="Understanding your pelvic and menstrual symptoms"; meaning="Endometriosis is one possible cause of recurring pelvic symptoms. Other conditions can cause similar symptoms, and an assessment cannot distinguish them reliably.";
 if(yes(a,"pelvic")||yes(a,"periodPain")||yes(a,"sexPain")||yes(a,"bowel")||yes(a,"urine")||yes(a,"impact")||yes(a,"persistent")){level="PROMPT_REVIEW";heading="Your pain pattern deserves attention";}
 if(yes(a,"impact"))findings.add("Pain affects your routine. Describe any work, school or activities you have missed.");
 if(yes(a,"family"))findings.add("You reported endometriosis in a close relative. Mention this at your appointment.");
 if(yes(a,"cyclic"))findings.add("You noticed symptoms around your period. Record which days they occur.");
 if(yes(a,"persistent"))findings.add("You reported persistent or recurring pelvic symptoms.");
 if(level.equals("PROMPT_REVIEW"))steps.add("Arrange a clinical review of your pelvic symptoms. Ask whether an endometriosis evaluation is appropriate.");
 if(yes(a,"periodPain"))findings.add("You reported painful periods. Note whether pain limits your usual activities.");
 if(yes(a,"pelvic"))findings.add("Pelvic pain can have several causes, including endometriosis.");
 if(yes(a,"bowel")||yes(a,"urine"))findings.add("Track bowel or bladder pain, especially if it changes around menstruation.");
 if(yes(a,"sexPain"))findings.add("Pain during sex is worth discussing privately with a clinician.");
 if(yes(a,"heavy")||yes(a,"irregular"))findings.add("You reported changes in menstrual bleeding or regularity.");
 if(yes(a,"abdominal"))findings.add("You reported abdominal discomfort or pressure.");
 if(yes(a,"back"))findings.add("You reported back pain; record whether it changes with your cycle.");
 if(yes(a,"fatigue"))findings.add("Persistent fatigue can have many causes.");
 if(findings.isEmpty())findings.add("Your answers do not establish a specific symptom pattern or rule out endometriosis.");
 steps.add("Record symptom timing, severity and daily impact in your journal.");
 if(QUESTIONS.get(r.condition()).stream().anyMatch(k->yes(a,k)))steps.add("Speak with a gynecologist if symptoms keep coming back or affect your daily life.");
 }
 case "period_pain" -> {
 heading="Understanding your menstrual discomfort"; meaning="Menstrual cramps can result from uterine contractions. Pain severity, duration and changes over time help determine what support is appropriate.";
 findings.add(yes(a,"periodPain")?"You reported menstrual pain. Cramps can occur with menstruation, but disabling pain should not be dismissed.":"Menstrual pain was not clearly reported.");
 if(yes(a,"impact")||yes(a,"worsening")){level="PROMPT_REVIEW";heading="Pain affecting your wellbeing";findings.add("Worsening or activity-limiting pain deserves evaluation.");steps.add("Book a doctor's appointment to find out why your pain is getting worse or affecting your routine.");}
 else if(yes(a,"periodPain")&&no(a,"impact")&&no(a,"worsening")&&no(a,"heavy")){level="MONITOR";heading="Menstrual discomfort reported";steps.add("Try comfortably warm heat on your lower abdomen, rest and gentle movement if comfortable.");}
 if(yes(a,"heavy")){level="PROMPT_REVIEW";findings.add("You also reported heavy bleeding.");steps.add("Talk to a doctor if your periods are often very heavy.");}
 if(yes(a,"nausea"))findings.add("You reported nausea or vomiting with periods."); if(yes(a,"fatigue"))findings.add("You reported fatigue with periods."); if(yes(a,"headache"))findings.add("You reported headaches with periods.");
 if(yes(a,"between")||yes(a,"prolonged")){
   level="PROMPT_REVIEW";heading="Review the timing of your pain";
   findings.add("You reported pain between periods or pain continuing beyond the first few days.");
   steps.add("Discuss the timing, duration and impact of this pain with a clinician.");
 }
 steps.add("Track pain intensity, duration and daily impact.");
 }
 case "pms" -> {
 heading=yes(a,"before")&&yes(a,"relief")&&(yes(a,"mood")||yes(a,"physical"))?"Your symptoms may be linked to your period":no(a,"before")||no(a,"relief")?"Your symptom timing is not typical of PMS":"More information about symptom timing would help";
 meaning="PMS usually starts before your period and improves after it begins. Tracking your symptoms can help you understand their timing.";
 findings.add(yes(a,"before")&&yes(a,"relief")&&(yes(a,"mood")||yes(a,"physical"))?"Your symptoms start before your period and improve afterward. This can happen with PMS.":"Your symptoms are not clearly linked to your period. Other causes are possible.");
 if(yes(a,"repeated"))findings.add("You noticed a pattern across at least two cycles. A daily record can help verify it.");
 if(no(a,"clearDays")&&(yes(a,"mood")||yes(a,"physical"))){heading="Symptoms also occur outside the premenstrual days";
 findings.add("You did not report a symptom-free interval. PMS alone may not explain persistent symptoms.");
 steps.add("Discuss ongoing symptoms throughout your cycle with a clinician.");}
 if(yes(a,"mood"))findings.add("You reported emotional or mood changes.");
 if(yes(a,"physical"))findings.add("You reported physical discomfort.");
 if(yes(a,"impact")){level="PROMPT_REVIEW";findings.add("Your symptoms interfere with daily activities.");steps.add("Discuss symptoms affecting your daily life or relationships with a healthcare professional.");}
 steps.add("Record symptoms daily for at least two cycles, including symptom-free days.");steps.add("Use your mood and sleep trackers to identify recurring changes.");
 }
 case "menopause" -> {
 heading="Understanding your menstrual changes"; meaning="Age, menstrual history and treatments affecting bleeding are important when considering menopause. Symptoms alone cannot establish menopause.";
 if(yes(a,"postBleeding")){heading="Bleeding after menopause needs a check";meaning="Bleeding after a year without periods can have several causes. Many are not serious, but it is important to find out why.";level="PROMPT_REVIEW";findings.add("You reported bleeding after a year without periods. A doctor should check the cause.");steps.add("Book a doctor's appointment soon, even if the bleeding was light or happened only once.");}
 else if(age>=45&&yes(a,"noPeriods")&&no(a,"hormones")&&no(a,"pregnancy"))findings.add("Your periods have stopped for a year or longer. This may be menopause if there is no other cause.");
 else if(age<45&&yes(a,"noPeriods")){level="PROMPT_REVIEW";heading="Your periods have stopped at a younger age";meaning="Missing periods for a year at your age needs a medical check. There are several possible causes.";findings.add(age<40?"Before age 40, stopped periods may have several causes, including ovaries working less than expected (premature ovarian insufficiency).":"Between ages 40 and 44, early menopause is one possible cause of stopped periods.");steps.add("Book a doctor's appointment to discuss why your periods have stopped.");}
 else if(age>=45&&yes(a,"changing")&&yes(a,"hot")&&no(a,"hormones")&&no(a,"pregnancy"))findings.add("Your reported cycle changes and hot flashes may occur during the menopausal transition.");
 else findings.add("Your answers do not establish menopause. Age, medication and other causes of menstrual changes matter.");
 if(yes(a,"sleep"))findings.add("You reported disrupted sleep. Note the nights affected and whether sweating wakes you.");
 if(yes(a,"dryness"))findings.add("You reported vaginal dryness or discomfort. Ask about symptom relief and other possible causes.");
 if(yes(a,"impact"))steps.add("Discuss how symptoms affect daily life and the treatment options suitable for your medical history.");
 if(yes(a,"hormones"))findings.add("Hormonal treatment or surgery can make usual menstrual criteria unreliable.");
 if(yes(a,"hot"))steps.add("Keep your bedroom cool and track hot flashes and sleep changes.");
 steps.add("Record menstrual changes and any new symptoms.");
 }
 }
 if(a.containsValue("unknown")){if(level.equals("MONITOR"))level="REVIEW";}
 if(a.containsValue("unknown"))findings.add("Some answers are uncertain; this assessment cannot exclude a condition.");
 if(steps.isEmpty())steps.add("Speak with a doctor if symptoms continue or get worse.");
 }
 String encodedName=Base64.getUrlEncoder().withoutPadding().encodeToString(name.getBytes(StandardCharsets.UTF_8));
 String audit="wh2;profileAge="+(age==null?"unknown":age)+";profileName="+encodedName+";"+String.join(";",new TreeMap<>(a).entrySet().stream().map(e->e.getKey()+"="+e.getValue()).toList());
 if(audit.length()>500) audit=audit.replace(";profileName="+encodedName,"");
 if(audit.length()>500)return bad();
 var row=history.save(new SymptomCheckHistory(me,"wh_"+r.condition(),level,null,audit));
 if(level.equals("URGENT")){heading="Seek emergency help now";meaning="A warning sign takes priority over this assessment.";} else if(level.equals("INSUFFICIENT")){heading="Safety information is incomplete";meaning="We cannot safely interpret symptoms until urgent concerns are clarified.";}
 return ResponseEntity.ok(Map.ofEntries(Map.entry("id",row.getId()),Map.entry("category",row.getCategory()),Map.entry("level",level),Map.entry("findings",findings),Map.entry("nextSteps",steps),Map.entry("answers",audit),Map.entry("createdAt",row.getCreatedAt().toString()),Map.entry("person",Map.of("name",name,"age",age==null?"Not provided":age)),Map.entry("research","not_run"),Map.entry("heading",heading),Map.entry("meaning",meaning)));
 }
 private static boolean yes(Map<String,String> a,String k){return "yes".equals(a.get(k));}
 private static boolean no(Map<String,String> a,String k){return "no".equals(a.get(k));}
 private ResponseEntity<?> bad(){return ResponseEntity.badRequest().body(Map.of("message","Complete the required questions with valid answers."));}
}
