package com.iran.health;

/** Who can read a health record. Ordered from most private to most open. */
public enum Visibility {
    ONLY_ME, CLOSE_FAMILY, FAMILY
}
