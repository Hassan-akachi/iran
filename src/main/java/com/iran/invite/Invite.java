package com.iran.invite;

import com.iran.member.Role;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "invites")
@Getter
@Setter
@NoArgsConstructor
public class Invite {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "family_id", nullable = false)
    private UUID familyId;

    @Column(nullable = false, unique = true, length = 16)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    /** Optional: the person on the tree this invite is for. Accepting it claims that person. */
    @Column(name = "person_id")
    private UUID personId;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "max_uses", nullable = false)
    private int maxUses = 1;

    @Column(nullable = false)
    private int uses;

    @Column(nullable = false)
    private boolean revoked;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    public String status(OffsetDateTime now) {
        if (revoked) return "REVOKED";
        if (!expiresAt.isAfter(now)) return "EXPIRED";
        if (uses >= maxUses) return "USED_UP";
        return "ACTIVE";
    }
}
