package com.iran.family;

import com.iran.family.FamilyDtos.FamilyRequest;
import com.iran.family.FamilyDtos.GraphResponse;
import com.iran.family.FamilyDtos.MyFamilyResponse;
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
    private final KinshipWordsService words;

    public FamilyController(FamilyService families, FamilyGraphService graphService, FamilyAccess access,
                            KinshipWordsService words) {
        this.families = families;
        this.graphService = graphService;
        this.access = access;
        this.words = words;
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

    /**
     * "How are we related?" in the viewer's language: /kinship?from=<tolu>&to=<dami>
     * → {"label": "ẹ̀gbọ́n obìnrin", "english": "sister", ...}. Add &lang=AR etc. to override.
     */
    @GetMapping("/{familyId}/kinship")
    public KinshipWordsService.KinshipResponse kinship(@PathVariable UUID familyId, @RequestParam UUID from,
                                                      @RequestParam UUID to, @RequestParam(required = false) String lang) {
        return words.describe(familyId, from, to, lang);
    }

    /** The family's relationship words for one language: defaults, their meaning, and any custom words. */
    @GetMapping("/{familyId}/kinship-terms")
    public KinshipWordsService.TermsResponse kinshipTerms(@PathVariable UUID familyId, @RequestParam String lang) {
        return words.terms(familyId, lang);
    }

    /** Admins: {"elder_brother": "ẹ̀gbọ́n mi ọkùnrin", "sibling": null}. Null or blank resets to the default. */
    @PutMapping("/{familyId}/kinship-terms")
    public KinshipWordsService.TermsResponse updateKinshipTerms(@PathVariable UUID familyId, @RequestParam String lang,
                                                              @RequestBody java.util.Map<String, String> changes) {
        return words.update(familyId, lang, changes);
    }
}
