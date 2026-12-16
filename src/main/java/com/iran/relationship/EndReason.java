package com.iran.relationship;

/**
 * Why a marriage ended (SPOUSE_OF only). Empty means it hasn't ended, or nobody recorded why.
 *
 *   DIVORCED   legally or customarily dissolved
 *   SEPARATED  living apart, not formally divorced
 *   WIDOWED    ended by a partner's death; the survivor may remarry
 *
 * DIVORCED and SEPARATED make kinship words "former" (ex-wife, former stepmother);
 * WIDOWED does not: a late husband is still your husband.
 */
public enum EndReason {
    DIVORCED,
    SEPARATED,
    WIDOWED;

    public boolean former() {
        return this != WIDOWED;
    }
}
