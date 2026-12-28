package de.vera.next.trustedperson;

import java.util.List;

/**
 * How the documents of a version are put together (036 FR-001), without the name, which only its
 * owner needs.
 *
 * @param parts the documents in their order
 * @param blankPages whether every copy starts on a front side when printed on both sides (FR-011)
 */
public record OutputProfile(List<OutputPart> parts, boolean blankPages) {}
