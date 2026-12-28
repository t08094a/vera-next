package de.vera.next.trustedperson;

/**
 * One entry in the sequence of a profile (036 FR-001).
 *
 * @param document the document
 * @param copies how often it follows itself, at least once
 */
public record OutputPart(OutputDocument document, int copies) {}
