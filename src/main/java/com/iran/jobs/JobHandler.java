package com.iran.jobs;

import com.fasterxml.jackson.databind.JsonNode;

/** Runs one kind of background job. Throw to have it retried later. Must be idempotent. */
public interface JobHandler {
    String kind();

    void handle(JsonNode payload) throws Exception;
}
