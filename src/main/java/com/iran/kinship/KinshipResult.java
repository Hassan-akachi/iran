package com.iran.kinship;

import java.util.List;
import java.util.UUID;

/**
 * Answer to "how is TO related to FROM?".
 * label    e.g. "first cousin once removed", "aunt", "wife's brother"
 * path     the chain of people connecting them, from FROM to TO
 */
public record KinshipResult(String label, boolean related, List<UUID> pathIds, List<String> pathNames) {}
