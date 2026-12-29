package com.femora.backend.reminder;

import com.femora.backend.reminder.ReminderSender.Recipient;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.support.CronExpression;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.femora.backend.cycle.CycleSummary;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private final ReminderSettingsRepository repo;
    private final JdbcTemplate jdbc;
    private final com.femora.backend.cycle.CycleService cycles;
    private final List<ReminderSender> senders;
    private final boolean calendarDiscreet;
    private final CronExpression schedule;

    public ReminderService(ReminderSettingsRepository repo,
                           JdbcTemplate jdbc,
                           com.femora.backend.cycle.CycleService cycles,
                           List<ReminderSender> senders,
                           @Value("${femora.reminder.calendar-discreet:true}") boolean calendarDiscreet,
                           @Value("${femora.reminder.cron:0 0 9 * * *}") String cron) {
        this.schedule = "-".equals(cron) ? null : CronExpression.parse(cron);
        this.repo = repo;
        this.jdbc = jdbc;
        this.cycles = cycles;
        this.senders = senders;
        this.calendarDiscreet = calendarDiscreet;
    }



    // --------------------------------------------------
    // DAILY JOB
    // --------------------------------------------------

    @Scheduled(cron = "${femora.reminder.cron:0 0 9 * * *}", zone = "Asia/Kolkata")
    public void sendDueReminders() {
        LocalDate today = LocalDate.now(ZONE);
        int sent = 0;

        for (ReminderSettings settings : repo.findByEnabledTrue()) {
            try {
                if (processOne(settings, today)) {
                    sent++;
                }
            } catch (Exception e) {
                log.warn("Reminder failed for user {}: {}", settings.getUserId(), e.getMessage());
            }
        }

        log.info("Reminder job finished: {} reminder(s) sent.", sent);
    }

    static boolean eligible(ReminderSettings settings, CycleSummary s) {
        if (s.windowStart()==null || "PAUSED".equals(s.predictionStatus())) return false;
        return "HISTORICAL_ESTIMATE".equals(s.predictionStatus())
                || ("RANGE_ONLY".equals(s.predictionStatus()) && "Variable".equals(s.confidence()))
                || settings.wants("PRELIMINARY") && s.nextPeriodDate()!=null;
    }

    public record Slot(int lead, String state, String time, String message) {}
    public record Plan(String status, boolean preliminary, LocalDate windowStart, LocalDate windowEnd,
                       boolean calendarAvailable, List<Slot> slots) {}

    static ZonedDateTime nextRun(CronExpression cron, ZonedDateTime now, LocalDate target) {
        if (cron==null || target.isBefore(now.toLocalDate())) return null;
        var from = target.equals(now.toLocalDate()) ? now : target.atStartOfDay(now.getZone()).minusSeconds(1);
        var run = cron.next(from);
        return run!=null && run.toLocalDate().equals(target) ? run : null;
    }

    static String dateMessage(CycleSummary s, int lead, String name) {
        String first = name==null || name.isBlank() ? "there" : name.strip().split("\s+")[0];
        var fmt = DateTimeFormatter.ofPattern("d MMM uuuu",Locale.ENGLISH);
        String timing = lead==0 ? "today" : "in "+lead+(lead==1 ? " day" : " days");
        String dates = s.windowStart().format(fmt);
        boolean range = !s.windowStart().equals(s.windowEnd());
        if (range) dates+=" to "+s.windowEnd().format(fmt);
        String basis = switch(s.predictionStatus()) {
            case "SELF_REPORTED_ESTIMATE" -> "This preliminary estimate uses your reported "+s.cycleLength()+"-day cycle.";
            case "TENTATIVE_ESTIMATE" -> "This preliminary estimate uses your recent recorded starts.";
            default -> "This estimate uses your recorded cycles.";
        };
        return "Hi "+first+",\n\n"+(range ? "Your estimated window opens " : "Your next cycle may start ")
                +timing+" ("+dates+").\n\n"+basis+" Timing can vary. Open Femora to update your dates.";
    }

    // Calculate all selectable lead times from one snapshot so edits can be previewed without saving.
    Plan plan(ReminderSettings settings) {
        Long id=settings.getUserId();
        var s=cycles.summaryFor(id).orElse(null);
        boolean enabled=settings.isEnabled() && settings.getConsentAt()!=null;
        boolean alerts=settings.wants("UPCOMING") || settings.wants("WINDOW");
        boolean tracking=settings.wants("CHECKIN") || settings.wants("CHANGE");
        boolean paused=s!=null && "PAUSED".equals(s.predictionStatus());
        boolean preliminary=s!=null && ("SELF_REPORTED_ESTIMATE".equals(s.predictionStatus())
                || "TENTATIVE_ESTIMATE".equals(s.predictionStatus()));
        String status=!enabled ? "Off" : paused ? "Paused" : !alerts ? "Tracking reminders" :
                preliminary && !settings.wants("PRELIMINARY") ? "Date alerts waiting for more cycles" :
                s==null || !eligible(settings,s) ? "Waiting for a reliable window" : "Active";
        if (enabled && tracking && alerts && status.startsWith("Waiting")) status="Tracking active · "+status;
        if (s==null || paused || s.windowStart()==null || (!preliminary && !eligible(settings,s)))
            return new Plan(status,false,null,null,false,List.of());

        var history=new HashMap<String,String>();
        jdbc.query("""
                SELECT kind,status,attempts FROM notification_history
                WHERE user_id=? AND cycle_key=? AND kind IN ('UPCOMING','WINDOW')
                """, rs -> {
                    String state=rs.getString("status");
                    if (!"FAILED".equals(state) || rs.getInt("attempts")>=3)
                        history.put(rs.getString("kind"),state);
                },id,String.valueOf(s.lastPeriodDate()));
        if (s.nextPeriodDate()!=null && s.nextPeriodDate().equals(settings.getLastReminderForDate()))
            history.put("UPCOMING","SENT");
        String name=jdbc.queryForObject("SELECT name FROM users WHERE id=?",String.class,id);
        var now=ZonedDateTime.now(ZONE);
        var slots=new ArrayList<Slot>();
        var fmt=DateTimeFormatter.ofPattern("d MMM uuuu, h:mm a",Locale.ENGLISH);
        for (int lead=0;lead<=7;lead++) {
            String kind=lead==0 ? "WINDOW":"UPCOMING";
            var run=nextRun(schedule,now,s.windowStart().minusDays(lead));
            String state=history.getOrDefault(kind, schedule==null ? "DISABLED" : run==null ? "MISSED":"READY");
            slots.add(new Slot(lead,state,run==null ? null : fmt.format(run)+" IST",dateMessage(s,lead,name)));
        }
        if ("Active".equals(status)) {
            Slot slot=slots.get(settings.wants("UPCOMING") ? settings.daysBefore : 0);
            if (!"READY".equals(slot.state()) && settings.wants("WINDOW")) slot=slots.get(0);
            status=switch(slot.state()) {
                case "READY" -> "Next period reminder · "+slot.time();
                case "SENT" -> "Period reminder sent";
                case "SENDING" -> "Sending period reminder";
                case "FAILED" -> "Period reminder failed";
                case "DISABLED" -> "Scheduler paused";
                default -> "Reminder time passed for this cycle";
            };
        }
        return new Plan(status,preliminary,s.windowStart(),s.windowEnd(),s.cycleLength()!=null,slots);
    }

    static String due(ReminderSettings settings, CycleSummary s, LocalDate today) {
        if (!settings.isEnabled() || settings.getConsentAt()==null || "PAUSED".equals(s.predictionStatus())) return null;
        if (eligible(settings,s)) {
            if (settings.wants("UPCOMING") && today.plusDays(settings.daysBefore).equals(s.windowStart())
                    && (s.nextPeriodDate()==null || !s.nextPeriodDate().equals(settings.getLastReminderForDate()))) return "UPCOMING";
            if (settings.wants("WINDOW") && today.equals(s.windowStart())) return "WINDOW";
            if (s.nextPeriodDate()!=null && settings.wants("CHECKIN") && s.daysBeyondWindow()==1) return "LATE";
            if (s.nextPeriodDate()!=null && settings.wants("CHECKIN") && s.daysBeyondWindow()==7) return "FOLLOWUP";
        }
        if (settings.wants("CHECKIN") && s.cycleDay()!=null && s.cycleDay()>=91) return "ABSENCE";
        if (settings.wants("CHANGE") && s.patternChanged() && s.cycleDay()!=null && s.cycleDay()<=2) return "CHANGE";
        if (settings.wants("CHECKIN")) {
            if (s.lastPeriodDate()==null) return "START";
            if (s.nextPeriodDate()==null && s.cycleDay()%30==0) return "TRACK";
        }
        return null;
    }

    private boolean processOne(ReminderSettings settings, LocalDate today) throws Exception {
        Long id=settings.getUserId();
        var s=cycles.summaryFor(id).orElse(null);
        if (s==null) return false;
        String kind=due(settings,s,today);
        if (kind==null) return false;
        String key=String.valueOf(s.lastPeriodDate())+("TRACK".equals(kind) ? "-"+s.cycleDay() : "");
        var user=jdbc.queryForMap("SELECT email,name FROM users WHERE id=?",id);
        // Claim before handing off to SMTP. Never re-send after an ambiguous handoff.
        int claimed=jdbc.update("""
            INSERT IGNORE INTO notification_history(user_id,cycle_key,kind,status)
            VALUES(?,?,?,'SENDING')
            """,id,key,kind);
        if (claimed==0) {
            claimed=jdbc.update("""
                UPDATE notification_history SET status='SENDING', attempts=attempts+1
                WHERE user_id=? AND cycle_key=? AND kind=? AND status='FAILED' AND attempts<3
                """,id,key,kind);
            if (claimed==0) return false;
        }
        String message=switch(kind) {
            case "UPCOMING" -> dateMessage(s,settings.daysBefore,(String)user.get("name"));
            case "WINDOW" -> dateMessage(s,0,(String)user.get("name"));
            case "CHANGE" -> "There is a new insight in Femora. Review your recent entries when you have a moment.";
            case "START" -> "Add a start date in Femora when you are ready to begin tracking.";
            default -> "Time for a check-in. Open Femora to review your entries and personal guidance.";
        };
        try {
            byte[] file = "UPCOMING".equals(kind) && s.cycleLength()!=null && settings.wants("CALENDAR")
                    ? calendarFor(id,today,s,settings.daysBefore) : null;
            deliver(settings,(String)user.get("email"),(String)user.get("name"),message,file);
        } catch (Exception ex) {
            jdbc.update("UPDATE notification_history SET status='FAILED' WHERE user_id=? AND cycle_key=? AND kind=?",id,key,kind);
            throw ex;
        }
        jdbc.update("UPDATE notification_history SET status='SENT' WHERE user_id=? AND cycle_key=? AND kind=?",id,key,kind);
        return true;
    }

    // --------------------------------------------------
    // CALENDAR FILE
    // --------------------------------------------------

    /** The .ics file the user downloads from Settings. */
    public byte[] calendarFor(Long userId) {
        LocalDate today = LocalDate.now(ZONE);
        var s=cycles.summaryFor(userId).orElseThrow();
        if (!"HISTORICAL_ESTIMATE".equals(s.predictionStatus()) || s.windowStart().isBefore(today))
            throw new IllegalStateException("Calendar downloads need a future window based on recorded cycles.");
        return calendarFor(userId,today,s,repo.findByUserId(userId).map(v -> v.daysBefore).orElse(2));
    }

    private byte[] calendarFor(Long id, LocalDate today, CycleSummary s, int lead) {
        return CalendarFileBuilder.build(id,today,s.windowStart(),s.cycleLength(),lead,1,calendarDiscreet);
    }

    // --------------------------------------------------
    // TEST BUTTON
    // --------------------------------------------------

    /** Sends a test message right now. Returns the channel that was actually used. */
    public String sendTest(Long userId) throws Exception {
        ReminderSettings settings = repo.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException(
                        "Save your reminder settings first, then send a test."));

        Map<String, Object> user;
        try {
            user = jdbc.queryForMap("SELECT email, name FROM users WHERE id = ?", userId);
        } catch (Exception e) {
            throw new IllegalStateException("Account not found.");
        }

        String name = (String) user.get("name");
        String message = "This is a test email from Femora. Manage your reminders in Settings.";
        byte[] calendar = null;

        ReminderSettings.Channel used =
                deliver(settings, (String) user.get("email"), name, message, calendar);

        return used.name().toLowerCase(Locale.ENGLISH);
    }

    // --------------------------------------------------
    // DELIVERY
    // --------------------------------------------------

    private ReminderSettings.Channel deliver(ReminderSettings settings, String email, String name,
                                             String message, byte[] calendar) throws Exception {
        Recipient to = new Recipient(email, name, settings.getPhoneNumber());
        ReminderSettings.Channel wanted = settings.getChannel();

        try {
            senderFor(wanted).send(wanted, to, message, calendar);
            return wanted;
        } catch (Exception e) {
            if (wanted == ReminderSettings.Channel.EMAIL) {
                throw e;
            }
            log.warn("{} reminder failed ({}). Falling back to email.", wanted, e.getMessage());
            senderFor(ReminderSettings.Channel.EMAIL)
                    .send(ReminderSettings.Channel.EMAIL, to, message, calendar);
            return ReminderSettings.Channel.EMAIL;
        }
    }

    private ReminderSender senderFor(ReminderSettings.Channel channel) {
        return senders.stream()
                .filter(sender -> sender.supports(channel))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No sender for " + channel));
    }

    // --------------------------------------------------
}
