package com.iran.relationship;

/**
 * Only two edge types are stored. Everything else (aunt, cousin, in-law...) is CALCULATED.
 * PARENT_OF: from = parent, to = child (direction matters)
 * SPOUSE_OF: from/to are the two partners (direction does not matter)
 */
public enum RelationshipType {
    PARENT_OF,
    SPOUSE_OF
}
