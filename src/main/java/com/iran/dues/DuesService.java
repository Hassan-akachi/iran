package com.iran.dues;

import com.iran.common.ConflictException;
import com.iran.common.DomainRuleException;
import com.iran.common.NotFoundException;
import com.iran.dues.DuesDtos.*;
import com.iran.dues.DuesLedger.Status;
import com.iran.member.FamilyAccess;
import com.iran.member.FamilyMember;
import com.iran.member.Role;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

/**
 * Family dues: a levy (reunion, burial support, a project), who's expected to pay, and the
 * payments the treasurer records. No money moves through Ìran: it's the family ledger, which
 * today usually lives in one person's exercise book.
 *
 * Plain JDBC: the reads are aggregates (sums per payer) that read better as SQL than as entities.
 * Treasurer = ADMIN or OWNER. Everyone can see totals; who-paid-what depends on the dues'
 * visibility (FAMILY or ADMINS), because some families read the list aloud and some don't.
 */
@Service
public class DuesService {

    private final JdbcTemplate jdbc;
    private final FamilyAccess access;

    public DuesService(JdbcTemplate jdbc, FamilyAccess access) {
        this.jdbc = jdbc;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public List<DuesResponse> list(UUID familyId) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        List<UUID> ids = jdbc.queryForList(
                "SELECT id FROM dues WHERE family_id = ? ORDER BY closed, due_date NULLS LAST, created_at DESC", UUID.class, familyId);
        return ids.stream().map(id -> load(familyId, id, me, false)).toList();
    }

    @Transactional(readOnly = true)
    public DuesResponse get(UUID familyId, UUID duesId) {
        return load(familyId, duesId, access.require(familyId, Role.VIEWER), true);
    }

    @Transactional
    public DuesResponse create(UUID familyId, DuesRequest req) {
        FamilyMember me = access.require(familyId, Role.ADMIN);
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO dues (id, family_id, title, description, amount_minor, currency, due_date, visibility, created_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                id, familyId, req.title().trim(), blank(req.description()), req.amountMinor(),
                req.currency() == null ? "NGN" : req.currency(), req.dueDate(),
                req.visibility() == null ? "FAMILY" : req.visibility(), me.getUserId());
        setPayers(familyId, id, req.payerIds());
        return load(familyId, id, me, true);
    }

    @Transactional
    public DuesResponse update(UUID familyId, UUID duesId, DuesRequest req) {
        FamilyMember me = access.require(familyId, Role.ADMIN);
        requireDues(familyId, duesId);
        // Optimistic locking by hand: the update only matches the version the treasurer loaded.
        int n = jdbc.update("""
                UPDATE dues SET title = ?, description = ?, amount_minor = ?, currency = ?, due_date = ?, visibility = ?,
                                version = version + 1
                WHERE id = ? AND family_id = ? AND (CAST(? AS INT) IS NULL OR version = ?)""",
                req.title().trim(), blank(req.description()), req.amountMinor(),
                req.currency() == null ? "NGN" : req.currency(), req.dueDate(),
                req.visibility() == null ? "FAMILY" : req.visibility(), duesId, familyId, req.version(), req.version());
        if (n == 0) throw new ConflictException("Someone else changed these dues. Reload and try again.");
        setPayers(familyId, duesId, req.payerIds());
        return load(familyId, duesId, me, true);
    }

    @Transactional
    public DuesResponse close(UUID familyId, UUID duesId, boolean closed) {
        FamilyMember me = access.require(familyId, Role.ADMIN);
        requireDues(familyId, duesId);
        jdbc.update("UPDATE dues SET closed = ?, version = version + 1 WHERE id = ?", closed, duesId);
        return load(familyId, duesId, me, true);
    }

    @Transactional
    public void delete(UUID familyId, UUID duesId) {
        access.require(familyId, Role.ADMIN);
        requireDues(familyId, duesId);
        jdbc.update("DELETE FROM dues WHERE id = ?", duesId);
    }

    @Transactional
    public DuesResponse addPayment(UUID familyId, UUID duesId, PaymentRequest req) {
        FamilyMember me = access.require(familyId, Role.ADMIN);
        requireDues(familyId, duesId);
        Boolean closed = jdbc.queryForObject("SELECT closed FROM dues WHERE id = ?", Boolean.class, duesId);
        if (Boolean.TRUE.equals(closed)) throw new DomainRuleException("These dues are closed. Reopen them to record a payment.");
        if (req.paidOn().isAfter(LocalDate.now().plusDays(1))) throw new DomainRuleException("The payment date is in the future");
        try {
            jdbc.update("""
                    INSERT INTO dues_payments (dues_id, person_id, amount_minor, paid_on, method, note, recorded_by)
                    VALUES (?, ?, ?, ?, ?, ?, ?)""",
                    duesId, req.personId(), req.amountMinor(), req.paidOn(),
                    req.method() == null ? "TRANSFER" : req.method(), blank(req.note()), me.getUserId());
        } catch (DataIntegrityViolationException e) {
            throw new DomainRuleException("That person isn't on the list for these dues");
        }
        return load(familyId, duesId, me, true);
    }

    @Transactional
    public DuesResponse deletePayment(UUID familyId, UUID duesId, UUID paymentId) {
        FamilyMember me = access.require(familyId, Role.ADMIN);
        requireDues(familyId, duesId);
        if (jdbc.update("DELETE FROM dues_payments WHERE id = ? AND dues_id = ?", paymentId, duesId) == 0) {
            throw new NotFoundException("Payment not found");
        }
        return load(familyId, duesId, me, true);
    }

    // ---------- helpers ----------

    private void setPayers(UUID familyId, UUID duesId, List<UUID> wanted) {
        Set<UUID> want = new LinkedHashSet<>(wanted);
        Set<UUID> family = new HashSet<>(jdbc.queryForList("SELECT id FROM persons WHERE family_id = ?", UUID.class, familyId));
        if (!family.containsAll(want)) throw new DomainRuleException("Every payer must be on this family's tree");
        List<UUID> current = jdbc.queryForList("SELECT person_id FROM dues_payers WHERE dues_id = ?", UUID.class, duesId);
        for (UUID gone : current) {
            if (want.contains(gone)) continue;
            Integer paid = jdbc.queryForObject("SELECT count(*) FROM dues_payments WHERE dues_id = ? AND person_id = ?",
                    Integer.class, duesId, gone);
            if (paid != null && paid > 0) {
                throw new ConflictException("Someone you removed from the list has payments recorded. Delete their payments first.");
            }
            jdbc.update("DELETE FROM dues_payers WHERE dues_id = ? AND person_id = ?", duesId, gone);
        }
        for (UUID p : want) {
            jdbc.update("INSERT INTO dues_payers (dues_id, person_id) VALUES (?, ?) ON CONFLICT DO NOTHING", duesId, p);
        }
    }

    private void requireDues(UUID familyId, UUID duesId) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM dues WHERE id = ? AND family_id = ?", Integer.class, duesId, familyId);
        if (n == null || n == 0) throw new NotFoundException("Dues not found");
    }

    private record Head(UUID id, String title, String description, long amount, String currency, LocalDate due,
                        String visibility, boolean closed, OffsetDateTime createdAt, int version) {}

    private record Row(UUID personId, String name, UUID paymentId, Long amount, LocalDate paidOn, String method,
                       String note, String recordedBy, OffsetDateTime createdAt) {}

    private DuesResponse load(UUID familyId, UUID duesId, FamilyMember me, boolean withPayments) {
        Head h = jdbc.query("""
                SELECT id, title, description, amount_minor, currency, due_date, visibility, closed, created_at, version
                FROM dues WHERE id = ? AND family_id = ?""",
                (rs, i) -> new Head(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getLong(4),
                        rs.getString(5), rs.getObject(6, LocalDate.class), rs.getString(7), rs.getBoolean(8),
                        rs.getObject(9, OffsetDateTime.class), rs.getInt(10)), duesId, familyId)
                .stream().findFirst().orElseThrow(() -> new NotFoundException("Dues not found"));

        // One query: every payer with each of their payments (LEFT JOIN keeps people who paid nothing).
        List<Row> rows = jdbc.query("""
                SELECT p.id, trim(concat_ws(' ', coalesce(p.preferred_name, p.first_name), p.last_name)),
                       pay.id, pay.amount_minor, pay.paid_on, pay.method, pay.note, u.display_name, pay.created_at
                FROM dues_payers dp
                JOIN persons p ON p.id = dp.person_id
                LEFT JOIN dues_payments pay ON pay.dues_id = dp.dues_id AND pay.person_id = dp.person_id
                LEFT JOIN users u ON u.id = pay.recorded_by
                WHERE dp.dues_id = ?
                ORDER BY 2, pay.paid_on""",
                (rs, i) -> new Row(rs.getObject(1, UUID.class), rs.getString(2), rs.getObject(3, UUID.class),
                        (Long) rs.getObject(4), rs.getObject(5, LocalDate.class), rs.getString(6), rs.getString(7),
                        rs.getString(8), rs.getObject(9, OffsetDateTime.class)), duesId);

        Map<UUID, List<Row>> byPerson = new LinkedHashMap<>();
        for (Row r : rows) byPerson.computeIfAbsent(r.personId(), k -> new ArrayList<>()).add(r);

        boolean admin = me.getRole().atLeast(Role.ADMIN);
        UUID mine = me.getPersonId();
        List<Long> paidEach = new ArrayList<>();
        List<PayerLine> lines = new ArrayList<>();
        Status myStatus = null;
        for (var e : byPerson.entrySet()) {
            long paid = e.getValue().stream().map(Row::amount).filter(Objects::nonNull).mapToLong(Long::longValue).sum();
            paidEach.add(paid);
            boolean isMe = e.getKey().equals(mine);
            Status st = DuesLedger.status(h.amount(), paid);
            if (isMe) myStatus = st;
            if (admin || isMe || "FAMILY".equals(h.visibility())) {
                List<Payment> payments = withPayments ? e.getValue().stream().filter(r -> r.paymentId() != null)
                        .map(r -> new Payment(r.paymentId(), r.amount(), r.paidOn(), r.method(), r.note(), r.recordedBy(), r.createdAt()))
                        .toList() : List.of();
                lines.add(new PayerLine(e.getKey(), e.getValue().get(0).name(), paid,
                        DuesLedger.outstanding(h.amount(), paid), st, isMe, payments));
            }
        }
        DuesLedger.Totals t = DuesLedger.totals(h.amount(), paidEach);
        return new DuesResponse(h.id(), h.title(), h.description(), h.amount(), h.currency(), h.due(), h.visibility(),
                h.closed(), h.createdAt(), t.expectedMinor(), t.collectedMinor(), t.outstandingMinor(), t.percent(),
                t.paidCount(), t.payerCount(), myStatus, admin, withPayments ? lines : List.of(), h.version());
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
