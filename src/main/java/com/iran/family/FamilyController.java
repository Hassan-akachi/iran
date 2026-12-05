package com.iran.family;

import com.iran.common.NotFoundException;
import com.iran.family.FamilyDtos.CreateFamilyRequest;
import com.iran.family.FamilyDtos.FamilyResponse;
import com.iran.family.FamilyDtos.GraphResponse;
import com.iran.kinship.KinshipResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Controllers only translate HTTP <-> Java. Business rules live in services.
 * Every route starts with /api/v1 so we can ship /api/v2 later without breaking old apps.
 */
@RestController
@RequestMapping("/api/v1/families")
public class FamilyController {

    private final FamilyRepository families;
    private final FamilyGraphService graphService;

    public FamilyController(FamilyRepository families, FamilyGraphService graphService) {
        this.families = families;
        this.graphService = graphService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FamilyResponse create(@Valid @RequestBody CreateFamilyRequest request) {
        return FamilyResponse.from(families.save(new Family(request.name().trim())));
    }

    @GetMapping("/{familyId}")
    public FamilyResponse get(@PathVariable UUID familyId) {
        return families.findById(familyId)
                .map(FamilyResponse::from)
                .orElseThrow(() -> new NotFoundException("Family " + familyId + " not found"));
    }

    /** The tree screen: all people (with generation numbers) and all relationships. */
    @GetMapping("/{familyId}/graph")
    public GraphResponse graph(@PathVariable UUID familyId) {
        return graphService.graph(familyId);
    }

    /** "How are we related?" — e.g. /kinship?from=<tolu>&to=<ayomide> → "first cousin" */
    @GetMapping("/{familyId}/kinship")
    public KinshipResult kinship(@PathVariable UUID familyId, @RequestParam UUID from, @RequestParam UUID to) {
        return graphService.kinship(familyId, from, to);
    }
}
