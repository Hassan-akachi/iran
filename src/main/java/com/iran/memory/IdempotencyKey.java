package com.iran.memory;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** "User U already used key K, and it created resource R." See MemoryService.create. */
@Entity
@Table(name = "idempotency_keys")
@Getter
@Setter
@NoArgsConstructor
public class IdempotencyKey {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "idem_key", nullable = false, length = 100)
    private String idemKey;

    @Column(name = "resource_id", nullable = false)
    private UUID resourceId;

    public IdempotencyKey(UUID userId, String idemKey, UUID resourceId) {
        this.userId = userId;
        this.idemKey = idemKey;
        this.resourceId = resourceId;
    }
}
