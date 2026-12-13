package com.iran.health;

import com.iran.health.HealthDtos.HealthSummary;
import com.iran.health.HealthDtos.RecordRequest;
import com.iran.health.HealthDtos.RecordResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * One person's health history. What comes back depends on WHO asks: records are filtered by
 * their visibility (only me / close family / whole family), not by family role.
 */
@RestController
@RequestMapping("/api/v1/families/{familyId}/persons/{personId}/health")
public class HealthController {

    private final HealthService health;

    public HealthController(HealthService health) {
        this.health = health;
    }

    /** Records you may see, "runs in the family" patterns, and genotype odds with each spouse. */
    @GetMapping
    public HealthSummary summary(@PathVariable UUID familyId, @PathVariable UUID personId) {
        return health.summary(familyId, personId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecordResponse add(@PathVariable UUID familyId, @PathVariable UUID personId,
                              @Valid @RequestBody RecordRequest req) {
        return health.add(familyId, personId, req);
    }

    @PutMapping("/{recordId}")
    public RecordResponse update(@PathVariable UUID familyId, @PathVariable UUID personId, @PathVariable UUID recordId,
                                 @Valid @RequestBody RecordRequest req) {
        return health.update(familyId, personId, recordId, req);
    }

    @DeleteMapping("/{recordId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID familyId, @PathVariable UUID personId, @PathVariable UUID recordId) {
        health.delete(familyId, personId, recordId);
    }
}
