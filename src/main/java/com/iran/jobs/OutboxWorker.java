package com.iran.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Runs due jobs every few seconds.
 *
 * Claiming is one statement: it picks due rows with FOR UPDATE SKIP LOCKED (two servers never
 * take the same job, and neither waits for the other), adds an attempt, and pushes run_after
 * forward by the lease. Each job then runs OUTSIDE any transaction (a slow HTTP call must not
 * hold a database connection) and its outcome is written back. A crash mid-job leaves the row
 * PENDING with run_after in the future, so it simply runs again: at-least-once delivery,
 * which is why every handler must be idempotent.
 */
@Component
@ConditionalOnProperty(name = "iran.jobs.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxWorker {

    private static final Logger log = LoggerFactory.getLogger(OutboxWorker.class);
    static final int BATCH = 20;

    record Claimed(UUID id, String kind, String payload, int attempts) {}

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final Map<String, JobHandler> handlers;
    private final MeterRegistry meters;

    public OutboxWorker(JdbcTemplate jdbc, ObjectMapper json, List<JobHandler> handlers, MeterRegistry meters) {
        this.jdbc = jdbc;
        this.json = json;
        this.handlers = handlers.stream().collect(Collectors.toMap(JobHandler::kind, Function.identity()));
        this.meters = meters;
        Gauge.builder("iran.jobs.pending", this, w -> w.count("PENDING")).register(meters);
        Gauge.builder("iran.jobs.dead", this, w -> w.count("DEAD")).register(meters);
    }

    @Scheduled(fixedDelayString = "${iran.jobs.poll:5s}", initialDelayString = "20s")
    public void run() {
        List<Claimed> jobs;
        do {
            jobs = claim();
            jobs.forEach(this::execute);
        } while (jobs.size() == BATCH); // keep going while there is a backlog
    }

    List<Claimed> claim() {
        return jdbc.query("""
                UPDATE outbox_jobs SET attempts = attempts + 1, run_after = now() + make_interval(secs => ?)
                WHERE id IN (SELECT id FROM outbox_jobs
                             WHERE status = 'PENDING' AND run_after <= now()
                             ORDER BY run_after LIMIT ? FOR UPDATE SKIP LOCKED)
                RETURNING id, kind, payload::text, attempts""",
                (rs, i) -> new Claimed(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getInt(4)),
                RetryPolicy.LEASE.toSeconds(), BATCH);
    }

    void execute(Claimed job) {
        JobHandler handler = handlers.get(job.kind());
        try {
            if (handler == null) throw new IllegalStateException("No handler for job kind " + job.kind());
            handler.handle(json.readTree(job.payload()));
            jdbc.update("UPDATE outbox_jobs SET status = 'DONE', finished_at = now(), last_error = NULL WHERE id = ?", job.id());
            meters.counter("iran.jobs.done", "kind", job.kind()).increment();
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            String error = (e.getClass().getSimpleName() + ": " + e.getMessage());
            error = error.length() > 1000 ? error.substring(0, 1000) : error;
            if (handler == null || RetryPolicy.isDead(job.attempts())) {
                jdbc.update("UPDATE outbox_jobs SET status = 'DEAD', finished_at = now(), last_error = ? WHERE id = ?", error, job.id());
                meters.counter("iran.jobs.dead_lettered", "kind", job.kind()).increment();
                log.error("Job {} ({}) is DEAD after {} attempts: {}", job.id(), job.kind(), job.attempts(), error);
            } else {
                jdbc.update("UPDATE outbox_jobs SET run_after = now() + make_interval(secs => ?), last_error = ? WHERE id = ?",
                        RetryPolicy.delayAfter(job.attempts()).toSeconds(), error, job.id());
                meters.counter("iran.jobs.retried", "kind", job.kind()).increment();
                log.warn("Job {} ({}) failed, attempt {}: {}", job.id(), job.kind(), job.attempts(), error);
            }
        }
    }

    /** Finished jobs are kept a week for debugging, then deleted. Dead ones stay until handled. */
    @Scheduled(cron = "0 30 3 * * *", zone = "Africa/Lagos")
    public void prune() {
        int n = jdbc.update("DELETE FROM outbox_jobs WHERE status = 'DONE' AND finished_at < now() - interval '7 days'");
        if (n > 0) log.info("Pruned {} finished jobs", n);
    }

    private double count(String status) {
        try {
            Integer n = jdbc.queryForObject("SELECT count(*) FROM outbox_jobs WHERE status = ?", Integer.class, status);
            return n == null ? 0 : n;
        } catch (Exception e) {
            return Double.NaN;
        }
    }
}
