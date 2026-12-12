package com.iran.family;

import com.iran.family.FamilyDtos.FamilyRequest;
import com.iran.family.FamilyDtos.GraphResponse;
import com.iran.family.FamilyDtos.MyFamilyResponse;
import com.iran.kinship.KinshipResult;
import com.iran.member.FamilyAccess;
import com.iran.member.Role;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Controllers only translate HTTP <-> Java. Business rules live in services.
 * Every route starts with /api/v1 so we can ship /api/v2 later without breaking old apps.
 * Every family route checks membership and role first (FamilyAccess).
 */
@RestController
@RequestMapping("/api/v1/families")
public class FamilyController {

    private final FamilyService families;
    private final FamilyGraphService graphService;
    private final FamilyAccess access;

    public FamilyController(FamilyService families, FamilyGraphService graphService, FamilyAccess access) {
        this.families = families;
        this.graphService = graphService;
        this.access = access;
    }

    /** The families I belong to (the app's home screen). */
    @GetMapping
    public List<MyFamilyResponse> mine() {
        return families.mine();
    }

    /** Anyone logged in can start a family; they become its OWNER. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MyFamilyResponse create(@Valid @RequestBody FamilyRequest request) {
        return families.create(request);
    }

    /** Edit the family's details (ADMIN+). */
    @PutMapping("/{familyId}")
    public MyFamilyResponse update(@PathVariable UUID familyId, @Valid @RequestBody FamilyRequest request) {
        return families.update(familyId, request);
    }

    @GetMapping("/{familyId}")
    public MyFamilyResponse get(@PathVariable UUID familyId) {
        return families.get(familyId);
    }

    @DeleteMapping("/{familyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID familyId) {
        families.delete(familyId);
    }

    /** The tree screen: all people (with generation numbers) and all relationships. */
    @GetMapping("/{familyId}/graph")
    public GraphResponse graph(@PathVariable UUID familyId) {
        access.require(familyId, Role.VIEWER);
        return graphService.graph(familyId);
    }

    /** "How are we related?" — e.g. /kinship?from=<tolu>&to=<ayomide> → "first cousin" */
    @GetMapping("/{familyId}/kinship")
    public KinshipResult kinship(@PathVariable UUID familyId, @RequestParam UUID from, @RequestParam UUID to) {
        access.require(familyId, Role.VIEWER);
        return graphService.kinship(familyId, from, to);
    }
}
