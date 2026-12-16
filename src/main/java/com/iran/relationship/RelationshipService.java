package com.iran.relationship;

import com.iran.common.DomainRuleException;
import com.iran.common.NotFoundException;
import com.iran.family.FamilyGraphService;
import com.iran.kinship.FamilyGraph;
import com.iran.kinship.ParentKind;
import com.iran.relationship.RelationshipDtos.RelationshipRequest;
import com.iran.relationship.RelationshipDtos.RelationshipUpdate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Checks the family rules (see {@link RelationshipRules}) before anything touches the database.
 * Both people must belong to this family.
 */
@Service
public class RelationshipService {

    private final RelationshipRepository relationships;
    private final FamilyGraphService graphService;

    public RelationshipService(RelationshipRepository relationships, FamilyGraphService graphService) {
        this.relationships = relationships;
        this.graphService = graphService;
    }

    @Transactional
    public Relationship create(UUID familyId, RelationshipRequest req) {
        FamilyGraph graph = graphService.loadGraph(familyId);
        UUID from = req.fromPersonId();
        UUID to = req.toPersonId();

        if (!graph.contains(from) || !graph.contains(to)) {
            throw new NotFoundException("Both people must belong to this family");
        }
        if (from.equals(to)) throw new DomainRuleException("A person cannot be related to themself");
        fail(RelationshipRules.checkDates(req.startDate(), req.endDate()));

        ParentKind kind = req.parentKind();
        if (req.type() == RelationshipType.PARENT_OF) {
            if (kind == null) kind = ParentKind.BIRTH;
            fail(RelationshipRules.checkParent(graph, from, to, kind, req.endReason()));
        } else {
            fail(RelationshipRules.checkSpouse(graph, from, to, kind));
        }

        Relationship r = new Relationship();
        r.setFamilyId(familyId);
        r.setFromPersonId(from);
        r.setToPersonId(to);
        r.setType(req.type());
        r.setStartDate(req.startDate());
        r.setEndDate(req.endDate());
        r.setParentKind(kind);
        r.setEndReason(req.endReason());
        return relationships.save(r);
    }

    /** Record a divorce, a widowhood, a wedding date, or change birth ↔ adoptive ↔ foster. */
    @Transactional
    public Relationship update(UUID familyId, UUID relationshipId, RelationshipUpdate req) {
        Relationship r = relationships.findByIdAndFamilyId(relationshipId, familyId)
                .orElseThrow(() -> new NotFoundException("Relationship " + relationshipId + " not found"));
        fail(RelationshipRules.checkDates(req.startDate(), req.endDate()));

        if (r.getType() == RelationshipType.PARENT_OF) {
            if (req.endReason() != null) throw new DomainRuleException("Only a marriage can have an end reason");
            ParentKind kind = req.parentKind() == null ? r.getParentKind() : req.parentKind();
            if (kind != r.getParentKind()) {
                FamilyGraph graph = graphService.loadGraph(familyId);
                if (graph.parentsOf(r.getToPersonId(), kind).size() >= 2) {
                    throw new DomainRuleException("This person already has two " + kind.name().toLowerCase() + " parents");
                }
            }
            r.setParentKind(kind);
            r.setStartDate(req.startDate());
            r.setEndDate(null);
        } else {
            if (req.parentKind() != null) throw new DomainRuleException("Only a parent link can have a parent kind");
            r.setStartDate(req.startDate());
            r.setEndDate(req.endDate());
            r.setEndReason(req.endReason());
        }
        return relationships.save(r);
    }

    @Transactional
    public void delete(UUID familyId, UUID relationshipId) {
        Relationship r = relationships.findByIdAndFamilyId(relationshipId, familyId)
                .orElseThrow(() -> new NotFoundException("Relationship " + relationshipId + " not found"));
        relationships.delete(r);
    }

    private static void fail(String problem) {
        if (problem != null) throw new DomainRuleException(problem);
    }
}
