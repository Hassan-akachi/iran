package com.iran.notify;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The default queue: one background thread delivers jobs, so the scheduler never waits on Firebase.
 * Retries with backoff (10 s, 1 min, 5 min); a job that still fails is saved to dead_letters.
 * <p>
 * Trade-off vs RabbitMQ: queued jobs live in memory, so a restart loses the ones not yet sent
 * (the reminder_log row already exists, so they won't be re-planned either). Fine for a single
 * free instance; switch to iran.queue=rabbit for durable jobs.
 */
@Component
@ConditionalOnProperty(name = "iran.queue", havingValue = "memory", matchIfMissing = true)
public class InMemoryReminderQueue implements ReminderQueue {

    private static final Logger log = LoggerFactory.getLogger(InMemoryReminderQueue.class);
    private static final long[] BACKOFF_SECONDS = {10, 60, 300};

    private final ReminderDelivery delivery;
    private final DeadLetterRepository deadLetters;
    private final ObjectMapper mapper;
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "reminder-worker");
        t.setDaemon(true);
        return t;
    });

    public InMemoryReminderQueue(ReminderDelivery delivery, DeadLetterRepository deadLetters, ObjectMapper mapper) {
        this.delivery = delivery;
        this.deadLetters = deadLetters;
        this.mapper = mapper;
    }

    @Override
    public void enqueue(ReminderJob job) {
        worker.execute(() -> attempt(job, 1));
    }

    private void attempt(ReminderJob job, int attemptNo) {
        try {
            delivery.deliver(job);
        } catch (RuntimeException e) {
            if (attemptNo <= BACKOFF_SECONDS.length) {
                long wait = BACKOFF_SECONDS[attemptNo - 1];
                log.warn("Reminder {} failed (attempt {}), retrying in {}s: {}", job.jobId(), attemptNo, wait, e.getMessage());
                worker.schedule(() -> attempt(job, attemptNo + 1), wait, TimeUnit.SECONDS);
            } else {
                log.error("Reminder {} failed {} times, moving to dead_letters", job.jobId(), attemptNo, e);
                saveDeadLetter(job, attemptNo, e);
            }
        }
    }

    private void saveDeadLetter(ReminderJob job, int attempts, Exception e) {
        try {
            DeadLetter d = new DeadLetter();
            d.setJobType("REMINDER");
            d.setPayload(mapper.writeValueAsString(job));
            String msg = String.valueOf(e.getMessage());
            d.setError(msg.length() > 1000 ? msg.substring(0, 1000) : msg);
            d.setAttempts(attempts);
            deadLetters.save(d);
        } catch (JsonProcessingException | RuntimeException ex) {
            log.error("Could not save dead letter for {}", job.jobId(), ex);
        }
    }

    @PreDestroy
    void shutdown() {
        worker.shutdown();
    }
}
