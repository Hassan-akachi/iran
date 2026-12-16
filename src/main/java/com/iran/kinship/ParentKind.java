package com.iran.kinship;

/**
 * How a parent is a parent. Kinship words treat all three as family (an adopted daughter is a
 * daughter), but inherited health risks follow BIRTH links only.
 *
 *   BIRTH     biological parent
 *   ADOPTIVE  legal or customary adoption: raised as their own child for good
 *   FOSTER    raised them for a time or as a guardian (e.g. an aunt after a parent died)
 *
 * A child can have up to two parents of each kind, so an adopted child can keep their birth
 * parents on the tree too.
 */
public enum ParentKind {
    BIRTH,
    ADOPTIVE,
    FOSTER
}
