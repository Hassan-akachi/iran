package com.iran.dues;

import java.util.Collection;

/**
 * Money rules for dues (pure, unit tested). Amounts are long minor units (kobo): integer
 * arithmetic, so totals are exact. Formatting is the app's job.
 */
public final class DuesLedger {

    private DuesLedger() {}

    public enum Status { UNPAID, PART, PAID }

    public static Status status(long expected, long paid) {
        if (paid <= 0) return Status.UNPAID;
        return paid >= expected ? Status.PAID : Status.PART;
    }

    /** Still owed by one payer (never negative: overpaying doesn't create a debt the other way). */
    public static long outstanding(long expected, long paid) {
        return Math.max(0, expected - paid);
    }

    /** Totals for the progress bar: everything collected, and what's expected from everyone. */
    public record Totals(long expectedMinor, long collectedMinor, long outstandingMinor, int paidCount, int payerCount) {
        public int percent() {
            return expectedMinor == 0 ? 0 : (int) Math.min(100, collectedMinor * 100 / expectedMinor);
        }
    }

    public static Totals totals(long amountEach, Collection<Long> paidByPayer) {
        long expected = Math.multiplyExact(amountEach, paidByPayer.size()); // overflow throws, never wraps
        long collected = 0, outstanding = 0;
        int paidCount = 0;
        for (long paid : paidByPayer) {
            collected = Math.addExact(collected, paid);
            outstanding += outstanding(amountEach, paid);
            if (status(amountEach, paid) == Status.PAID) paidCount++;
        }
        return new Totals(expected, collected, outstanding, paidCount, paidByPayer.size());
    }
}
