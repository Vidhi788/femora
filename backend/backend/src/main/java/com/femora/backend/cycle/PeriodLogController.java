package com.femora.backend.cycle;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;
import com.femora.backend.security.UserIdGuard;

@RestController
@RequestMapping("/api/cycle")
public class PeriodLogController {

    public record LogRequest(Long userId, LocalDate startDate, Long id, String bleedingType,
                             LocalDate endDate, Boolean consecutive, boolean remove) {}

    private final PeriodLogRepository logs;
    private final CycleService cycles;
    private final com.femora.backend.profile.UserProfileRepository profiles;

    public PeriodLogController(PeriodLogRepository logs, CycleService cycles,
            com.femora.backend.profile.UserProfileRepository profiles) {
        this.logs = logs;
        this.cycles = cycles;
        this.profiles = profiles;
    }

    private ResponseEntity<?> invalid(String message) {
        return ResponseEntity.badRequest().body(Map.of("message",message));
    }

    // Older clients use /start. Keep their response shape and record a real start.
    @PostMapping("/start")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<?> start(@RequestBody LogRequest request) {
        var response=log(new LogRequest(request.userId(),request.startDate(),null,"PERIOD",null,true,false));
        if (!(response.getBody() instanceof CycleSummary s)) return response;
        var saved=s.events().stream().filter(e -> e.getStartDate().equals(request.startDate())).findFirst().orElseThrow();
        return ResponseEntity.status(201).body(Map.of("id",saved.getId(),"message","Cycle started successfully"));
    }

    @PostMapping("/log")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<?> log(@RequestBody LogRequest request) {
        Long me = UserIdGuard.currentUserId();
        if (me==null) return ResponseEntity.status(401).build();
        if (request.userId()!=null && !me.equals(request.userId())) return ResponseEntity.status(403).build();
        var profile = profiles.findByUserId(me).orElse(null);
        if (profile==null) return ResponseEntity.notFound().build();
        var events = logs.findByUserIdOrderByStartDateDesc(me);
        var current = events.stream().filter(e -> e.getId().equals(request.id())).findFirst().orElse(null);
        if (request.id()!=null && current==null) return ResponseEntity.notFound().build();
        if (request.remove()) {
            if (current==null) return invalid("Choose an event.");
            cycles.removeAnchor(me,current.getStartDate());
            logs.delete(current);
        } else {
            var date = request.startDate();
            var end = request.endDate();
            var today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
            String type = request.bleedingType()==null ? "PERIOD" : request.bleedingType();
            if (!java.util.Set.of("PERIOD","SPOTTING","BETWEEN","CONTINUING","UNSURE").contains(type))
                return invalid("Choose a bleeding type.");
            if (date==null || date.isAfter(today) || end!=null && (end.isBefore(date) || end.isAfter(today)))
                return invalid("Check the start and end dates. Future dates cannot be logged.");
            for (var e : events) {
                if (e==current) continue;
                if (date.equals(e.getStartDate())) return invalid("This date is already logged. Edit its entry instead.");
                if (type.equals("PERIOD") && e.isPeriod() &&
                        !date.isAfter(e.endDate==null ? e.getStartDate() : e.endDate)
                        && !(end==null ? date : end).isBefore(e.getStartDate()))
                    return invalid("This overlaps another period. Check the dates or log continuing bleeding.");
            }
            var event = current==null ? new PeriodLog(me,date) : current;
            if (current!=null && (!date.equals(current.getStartDate()) || !type.equals(current.bleedingType)))
                cycles.removeAnchor(me,current.getStartDate());
            event.setStartDate(date);
            event.bleedingType=type;
            event.endDate=end;
            event.consecutive=!Boolean.FALSE.equals(request.consecutive());
            logs.save(event);
        }
        logs.flush();
        var summary=cycles.summaryFor(me).orElseThrow();
        if (!java.util.Objects.equals(profile.getLastPeriodDate(), summary.lastPeriodDate()))
            cycles.clearWaiting(me);
        profile.setLastPeriodDate(summary.lastPeriodDate());
        cycles.capture(me,summary);
        return ResponseEntity.ok(summary);
    }
}
