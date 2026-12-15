package com.iran.dues;

import com.iran.dues.DuesLedger.Status;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class DuesDtos {

    private DuesDtos() {}

    /** amountMinor: kobo for NGN (₦5,000 = 500000). payerIds: people on the tree expected to pay. */
    public record DuesRequest(
            @NotBlank @Size(max = 120) String title,
            @Size(max = 1000) String description,
            @NotNull @Positive @Max(100_000_000_000L) Long amountMinor,
            @Pattern(regexp = "^[A-Z]{3}$") String currency,
            LocalDate dueDate,
            @Pattern(regexp = "FAMILY|ADMINS") String visibility,
            @NotNull @Size(min = 1, max = 500) List<UUID> payerIds,
            Integer version) {}

    public record PaymentRequest(
            @NotNull UUID personId,
            @NotNull @Positive @Max(100_000_000_000L) Long amountMinor,
            @NotNull @PastOrPresent LocalDate paidOn,
            @Pattern(regexp = "CASH|TRANSFER|POS|OTHER") String method,
            @Size(max = 200) String note) {}

    public record Payment(UUID id, long amountMinor, LocalDate paidOn, String method, String note,
                          String recordedBy, OffsetDateTime createdAt) {}

    public record PayerLine(UUID personId, String name, long paidMinor, long outstandingMinor, Status status,
                            boolean me, List<Payment> payments) {}

    /**
     * One dues. payers: everyone (visibility FAMILY, or you're an admin), otherwise only your own
     * line; the totals are always for everyone.
     */
    public record DuesResponse(UUID id, String title, String description, long amountMinor, String currency,
                               LocalDate dueDate, String visibility, boolean closed, OffsetDateTime createdAt,
                               long expectedMinor, long collectedMinor, long outstandingMinor, int percent,
                               int paidCount, int payerCount, Status myStatus, boolean canManage,
                               List<PayerLine> payers, int version) {}
}
