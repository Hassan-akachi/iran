package com.iran.cache;

import com.iran.family.Family;
import com.iran.person.Person;
import com.iran.relationship.Relationship;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * JPA entity listener on Person, Relationship and Family: any insert, update or delete marks
 * that family's cached tree as stale. Because it hooks the entities, no service can forget to
 * evict (person edits, GEDCOM imports, deletes all go through it).
 *
 * Eviction happens AFTER COMMIT, once per family per transaction. Evicting earlier would let a
 * concurrent request re-cache the old, still-committed tree just before our commit, leaving it
 * stale for the whole TTL. A rolled-back change evicts nothing.
 */
@Component
public class GraphCacheEvictor {

    private static final Object KEY = GraphCacheEvictor.class;
    private final CacheManager caches;

    public GraphCacheEvictor(@Lazy CacheManager caches) {
        this.caches = caches;
    }

    @PostPersist
    @PostUpdate
    @PostRemove
    public void changed(Object entity) {
        UUID familyId = switch (entity) {
            case Person p -> p.getFamilyId();
            case Relationship r -> r.getFamilyId();
            case Family f -> f.getId();
            default -> null;
        };
        if (familyId != null) afterCommit(familyId);
    }

    @SuppressWarnings("unchecked")
    void afterCommit(UUID familyId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            evict(familyId);
            return;
        }
        Set<UUID> pending = (Set<UUID>) TransactionSynchronizationManager.getResource(KEY);
        if (pending == null) {
            Set<UUID> fresh = new HashSet<>();
            TransactionSynchronizationManager.bindResource(KEY, fresh);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    TransactionSynchronizationManager.unbindResourceIfPossible(KEY);
                    if (status == STATUS_COMMITTED) fresh.forEach(GraphCacheEvictor.this::evict);
                }
            });
            pending = fresh;
        }
        pending.add(familyId);
    }

    void evict(UUID familyId) {
        Cache c = caches.getCache(CacheConfig.GRAPH);
        if (c != null) c.evict(familyId);
    }
}
