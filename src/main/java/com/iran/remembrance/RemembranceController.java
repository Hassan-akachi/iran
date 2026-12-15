package com.iran.remembrance;

import com.iran.remembrance.RemembranceService.Remembrance;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/families/{familyId}/persons/{personId}/remembrance")
public class RemembranceController {

    private final RemembranceService remembrance;

    public RemembranceController(RemembranceService remembrance) {
        this.remembrance = remembrance;
    }

    @GetMapping
    public Remembrance get(@PathVariable UUID familyId, @PathVariable UUID personId) {
        return remembrance.get(familyId, personId);
    }

    /** Light a candle; with a message it's also a written tribute. */
    public record TributeRequest(@Size(max = 1000) String message) {}

    @PostMapping("/tributes")
    public Remembrance add(@PathVariable UUID familyId, @PathVariable UUID personId, @RequestBody(required = false) TributeRequest req) {
        return remembrance.add(familyId, personId, req == null ? null : req.message());
    }

    @DeleteMapping("/tributes/{tributeId}")
    public Remembrance delete(@PathVariable UUID familyId, @PathVariable UUID personId, @PathVariable UUID tributeId) {
        return remembrance.delete(familyId, personId, tributeId);
    }
}
