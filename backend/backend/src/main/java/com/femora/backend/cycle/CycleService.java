package com.femora.backend.cycle;

import com.femora.backend.profile.UserProfile;
import com.femora.backend.profile.UserProfileRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Optional;

@Service
public class CycleService {

    private final UserProfileRepository profiles;
    private final PeriodLogRepository logs;

    private final org.springframework.jdbc.core.JdbcTemplate db;

    public CycleService(UserProfileRepository profiles, PeriodLogRepository logs, org.springframework.jdbc.core.JdbcTemplate db) {
        this.db = db;
        this.profiles = profiles;
        this.logs = logs;
    }

    // Allow a staged rollout to databases still running the previous forecast schema.
    private volatile boolean upgraded;
    private boolean hasEstimates() {
        if (!upgraded) upgraded = Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM information_schema.tables
             WHERE table_schema=DATABASE() AND table_name='cycle_estimates')
            """,Boolean.class));
        return upgraded;
    }

    private volatile boolean checkinsReady;

    private boolean hasCheckins() {
        if (!checkinsReady) checkinsReady = Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM information_schema.tables
             WHERE table_schema=DATABASE() AND table_name='cycle_checkins')
            """, Boolean.class));
        return checkinsReady;
    }

    private static LocalDate todayInIndia() {
        return LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
    }

    /** Empty when the user has not completed the wellness profile yet. */
    public Optional<CycleSummary> summaryFor(Long userId) {
        Optional<UserProfile> found = profiles.findByUserId(userId);

        if (found.isEmpty()) {
            return Optional.empty();
        }

        UserProfile profile = found.get();
        LocalDate today = todayInIndia();

        // Every known period start: the date from onboarding plus each logged one.
        var events = logs.findByUserIdOrderByStartDateDesc(userId).stream()
                .filter(l -> !l.getStartDate().isAfter(today)).toList();
        String query="""
            SELECT start_date,kind,forecast_date,window_start,window_end,actual,complete
            FROM (SELECT l.start_date,f.kind,f.forecast_date,f.window_start,f.window_end,f.created_on,
                         LEAD(l.start_date) OVER (ORDER BY l.start_date) actual,
                         LEAD(l.consecutive) OVER (ORDER BY l.start_date) complete
                  FROM period_logs l LEFT JOIN cycle_estimates f
                  ON f.user_id=l.user_id AND f.start_date=l.start_date
                  WHERE l.user_id=? AND l.bleeding_type='PERIOD' AND l.start_date<=?) x
            WHERE created_on<actual ORDER BY start_date DESC
            """;
        if (!hasEstimates()) query=query.replace("cycle_estimates","cycle_forecasts")
                .replace("f.kind,","'LEGACY' AS kind,");
        var rows=db.query(query, (rs,i) -> new ForecastHistory.Observation(rs.getObject(1,LocalDate.class),
                    rs.getString(2),rs.getObject(3,LocalDate.class),rs.getObject(4,LocalDate.class),
                    rs.getObject(5,LocalDate.class),rs.getObject(6,LocalDate.class),rs.getBoolean(7)),userId,today);
        var history = ForecastHistory.summarize(rows);
        var stats = new CycleCalculator.Accuracy(history.meanError(),history.windows(),history.hits(),
                history.meanWidth(),history);
        LocalDate checkedStart = hasCheckins() ? db.query(
                "SELECT start_date FROM cycle_checkins WHERE user_id=? AND checked_on=?",
                rs -> rs.next() ? rs.getObject(1, LocalDate.class) : null, userId, today) : null;
        return Optional.of(CycleCalculator.calculate(profile,today,events,stats,checkedStart));
    }

    @org.springframework.transaction.annotation.Transactional
    public Optional<CycleSummary> markWaiting(Long id, LocalDate start, LocalDate day) {
        var current = summaryFor(id).orElse(null);
        if (current == null || !current.lastPeriodStale() || !current.lastPeriodDate().equals(start)
                || !todayInIndia().equals(day)) return Optional.empty();
        if (!hasCheckins()) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "Cycle check-ins unavailable");
        db.update("""
            INSERT INTO cycle_checkins(user_id,start_date,checked_on) VALUES(?,?,?)
            ON DUPLICATE KEY UPDATE start_date=VALUES(start_date), checked_on=VALUES(checked_on)
            """, id, start, day);
        return summaryFor(id);
    }

    void clearWaiting(Long id) {
        if (hasCheckins()) db.update("DELETE FROM cycle_checkins WHERE user_id=?", id);
    }

    void removeAnchor(Long id, LocalDate start) {
        if (hasEstimates()) db.update("DELETE FROM cycle_estimates WHERE user_id=? AND start_date=?",id,start);
    }

    public void capture(Long id, CycleSummary s) {
        var today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        if (s.lastPeriodDate()==null || "PAUSED".equals(s.predictionStatus())) return;
        boolean available=s.windowEnd()!=null && s.windowEnd().isAfter(today)
                && (s.nextPeriodDate()==null || s.nextPeriodDate().isAfter(today));
        if (!hasEstimates()) {
            if (available && s.nextPeriodDate()!=null)
                db.update("""
                    INSERT INTO cycle_forecasts(user_id,start_date,forecast_date,window_start,window_end,pattern,created_on)
                    VALUES(?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE user_id=user_id
                    """,id,s.lastPeriodDate(),s.nextPeriodDate(),s.windowStart(),s.windowEnd(),s.pattern(),today);
            return;
        }
        String kind = available || s.windowEnd()==null ? s.predictionStatus() : "ALREADY_DUE";
        // A withheld estimate can be replaced by the first real estimate, never vice versa.
        db.update("""
             INSERT INTO cycle_estimates(user_id,start_date,created_on,kind,forecast_date,window_start,window_end)
             VALUES(?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE
             created_on=IF(window_start IS NULL,VALUES(created_on),created_on),
             kind=IF(window_start IS NULL,VALUES(kind),kind),
             forecast_date=IF(window_start IS NULL,VALUES(forecast_date),forecast_date),
             window_end=IF(window_start IS NULL,VALUES(window_end),window_end),
             window_start=COALESCE(window_start,VALUES(window_start))
             """, id,s.lastPeriodDate(),today,kind,available?s.nextPeriodDate():null,
                available?s.windowStart():null,available?s.windowEnd():null);
    }
}
