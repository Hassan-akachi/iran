package com.iran.health;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GenotypeOddsTest {

    @Test
    void twoCarriers() {
        var r = GenotypeOdds.children("AS", "AS");
        assertThat(r.percentByGenotype()).containsExactly(
                java.util.Map.entry("AA", 25), java.util.Map.entry("AS", 50), java.util.Map.entry("SS", 25));
        assertThat(r.sickleCellPercent()).isEqualTo(25);
        assertThat(r.atRisk()).isTrue();
    }

    @Test
    void aaPartnerMeansNoSickleCellDisease() {
        var r = GenotypeOdds.children("AA", "SS");
        assertThat(r.percentByGenotype()).containsOnlyKeys("AS").containsEntry("AS", 100);
        assertThat(r.atRisk()).isFalse();
    }

    @Test
    void scCountsAsSickleCellAndOrderDoesNotMatter() {
        var r = GenotypeOdds.children("as", "CA");
        assertThat(r.percentByGenotype()).containsEntry("AA", 25).containsEntry("AC", 25)
                .containsEntry("AS", 25).containsEntry("SC", 25);
        assertThat(r.sickleCellPercent()).isEqualTo(25);
        assertThat(GenotypeOdds.normalize("sa")).isEqualTo("AS");
    }

    @Test
    void rejectsNonsense() {
        assertThatThrownBy(() -> GenotypeOdds.normalize("AB")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GenotypeOdds.normalize("A")).isInstanceOf(IllegalArgumentException.class);
    }
}
