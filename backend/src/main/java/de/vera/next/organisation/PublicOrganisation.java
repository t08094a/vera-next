package de.vera.next.organisation;

/**
 * The public details of the organisation (006 FR-008, FR-009): visible without login.
 *
 * @param name full name
 * @param shortName short name for header and window title
 * @param accessContact contact for questions about access
 */
public record PublicOrganisation(String name, String shortName, AccessContact accessContact) {}
