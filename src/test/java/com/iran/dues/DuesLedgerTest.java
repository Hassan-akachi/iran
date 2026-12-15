package com.iran.dues;

import com.iran.dues.DuesLedger.Status;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DuesLedgerTest {

    static final long N20K = 2_000_000; // ₦20,000 in kobo

    @Test
    void statusOfOnePayer() {
        assertThat(DuesLedger.status(N20K, 0)).isEqualTo(Status.UNPAID);
        assertThat(DuesLedger.status(N20K, 500_000)).isEqualTo(Status.PART);
        assertThat(DuesLedger.status(N20K, N20K)).isEqualTo(Status.PAID);
        assertThat(DuesLedger.status(N20K, N20K + 1)).isEqualTo(Status.PAID);
        assertThat(DuesLedger.outstanding(N20K, N20K + 100)).isZero(); // overpaying isn't a negative debt
    }

    @Test
    void totalsAreExactInKobo() {
        var t = DuesLedger.totals(N20K, List.of(N20K, 500_000L, 0L, 2_500_000L));
        assertThat(t.expectedMinor()).isEqualTo(8_000_000);
        assertThat(t.collectedMinor()).isEqualTo(5_000_000);
        assertThat(t.outstandingMinor()).isEqualTo(1_500_000 + 2_000_000); // part payer + unpaid; overpayer owes 0
        assertThat(t.paidCount()).isEqualTo(2);
        assertThat(t.percent()).isEqualTo(62);
        assertThat(DuesLedger.totals(N20K, List.of()).percent()).isZero();
    }

    @Test
    void overflowFailsLoudlyInsteadOfWrapping() {
        assertThatThrownBy(() -> DuesLedger.totals(Long.MAX_VALUE / 2, List.of(0L, 0L, 0L)))
                .isInstanceOf(ArithmeticException.class);
    }
}
