package com.iran.health;

public enum HealthCategory {
    CONDITION, ALLERGY, MEDICATION, SURGERY, GENOTYPE, BLOOD_GROUP, CAUSE_OF_DEATH, NOTE;

    /** Categories that hold exactly one value per person (enforced by a partial unique index too). */
    public boolean singleValue() {
        return this == GENOTYPE || this == BLOOD_GROUP;
    }

    /** Categories that count towards "runs in the family" patterns. */
    public boolean countsForPatterns() {
        return this == CONDITION || this == CAUSE_OF_DEATH;
    }
}
