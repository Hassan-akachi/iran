package com.iran.relationship;

import com.iran.common.DomainRuleException;
import com.iran.common.NotFoundException;
import com.iran.family.FamilyGraphService;
import com.iran.kinship.FamilyGraph;
import com.iran.relationship.RelationshipDtos.RelationshipRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * The family rules live here, before anything touches the database:
 *  1. both people must belong to this family
 *  2. nobody can be their own parent or spouse
 *  3. a child has at most two parents
 *  4. no cycles: you cannot become your own ancestor
 *  5. no duplicate links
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
        if (from.equals(to)) {
            throw new DomainRuleException("A person cannot be related to themself");
        }
        if (req.startDate() != null && req.endDate() != null && req.endDate().isBefore(req.startDate())) {
            throw new DomainRuleException("End date cannot be before start date");
        }

        if (req.type() == RelationshipType.PARENT_OF) {
            if (graph.parentsOf(to).contains(from)) throw new DomainRuleException("This parent link already exists");
            if (graph.parentsOf(to).size() >= 2) throw new DomainRuleException("This person already has two parents");
            if (graph.wouldCreateCycle(from, to)) {
                throw new DomainRuleException("That would make someone their own ancestor");
            }
        } else {
            if (graph.spousesOf(from).contains(to)) throw new DomainRuleException("These two are already married");
        }

        Relationship r = new Relationship();
        r.setFamilyId(familyId);
        r.setFromPersonId(from);
        r.setToPersonId(to);
        r.setType(req.type());
        r.setStartDate(req.startDate());
        r.setEndDate(req.endDate());
        return relationships.save(r);
    }

    @Transactional
    public void delete(UUID familyId, UUID relationshipId) {
        Relationship r = relationships.findByIdAndFamilyId(relationshipId, familyId)
                .orElseThrow(() -> new NotFoundException("Relationship " + relationshipId + " not found"));
        relationships.delete(r);
    }
}
