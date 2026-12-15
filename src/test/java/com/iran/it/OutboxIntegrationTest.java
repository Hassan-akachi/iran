package com.iran.it;

import com.fasterxml.jackson.databind.JsonNode;
import com.iran.jobs.JobHandler;
import com.iran.jobs.Outbox;
import com.iran.jobs.OutboxWorker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@Import(OutboxIntegrationTest.FlakyJobConfig.class)
class OutboxIntegrationTest extends IntegrationTest {

    /** Fails twice, then works: like an email provider having a bad minute. */
    static final AtomicInteger calls = new AtomicInteger();

    @TestConfiguration
    static class FlakyJobConfig {
        @Bean
        JobHandler flaky() {
            return new JobHandler() {
                public String kind() { return "test.flaky"; }
                public void handle(JsonNode p) {
                    if (calls.incrementAndGet() <= 2) throw new IllegalStateException("provider down");
                }
            };
        }
    }

    @Autowired Outbox outbox;
    @Autowired OutboxWorker worker;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM outbox_jobs");
        calls.set(0);
    }

    Map<String, Object> job(String kind) {
        return jdbc.queryForMap("SELECT status, attempts, last_error, run_after > now() AS later FROM outbox_jobs WHERE kind = ?", kind);
    }

    void makeDue() {
        jdbc.update("UPDATE outbox_jobs SET run_after = now() WHERE status = 'PENDING'");
    }

    @Test
    void retriesWithBackoffThenSucceeds() {
        tx.executeWithoutResult(s -> outbox.enqueue("test.flaky", Map.of("n", 1)));

        worker.run();
        assertThat(job("test.flaky")).containsEntry("status", "PENDING").containsEntry("attempts", 1).containsEntry("later", true);
        assertThat((String) job("test.flaky").get("last_error")).contains("provider down");

        worker.run(); // not due yet: nothing happens
        assertThat(calls.get()).isEqualTo(1);

        makeDue();
        worker.run();
        makeDue();
        worker.run();
        assertThat(job("test.flaky")).containsEntry("status", "DONE").containsEntry("attempts", 3);
    }

    @Test
    void aJobNoHandlerKnowsIsDeadLetteredAtOnce() {
        tx.executeWithoutResult(s -> outbox.enqueue("test.unknown", Map.of()));
        worker.run();
        assertThat(job("test.unknown")).containsEntry("status", "DEAD");
    }

    @Test
    void aRolledBackChangeLeavesNoJob() {
        try {
            tx.executeWithoutResult(s -> {
                outbox.enqueue("test.flaky", Map.of());
                throw new IllegalStateException("the business change failed");
            });
        } catch (IllegalStateException expected) {
            // rolled back
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox_jobs", Integer.class)).isZero();
    }
}
