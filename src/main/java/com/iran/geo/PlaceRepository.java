package com.iran.geo;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PlaceRepository extends JpaRepository<Place, String> {

    /** Adds a place to look up; does nothing if it's already known (pending, found or not found). */
    @Modifying
    @Query(value = "INSERT INTO places (place_key, query) VALUES (:key, :query) ON CONFLICT (place_key) DO NOTHING",
            nativeQuery = true)
    int enqueue(@Param("key") String key, @Param("query") String query);

    @Query("select p from Place p where p.status = :status order by p.updatedAt")
    List<Place> byStatus(@Param("status") Place.Status status, Pageable page);

    default List<Place> pending(Pageable page) {
        return byStatus(Place.Status.PENDING, page);
    }

    List<Place> findByKeyIn(Collection<String> keys);

    /** Queue place names for lookup (no-op for names already known). Call inside a transaction. */
    default void remember(String... names) {
        for (String n : names) {
            String k = PlaceKeys.key(n);
            if (k == null) continue;
            String q = n.strip();
            enqueue(k, q.length() > 160 ? q.substring(0, 160) : q);
        }
    }
}
