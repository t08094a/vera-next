/**
 * Search for insurance positions (026): normalizes and compares the texts of positions, marks how a
 * hit differs from the insurance valid today and runs the search over the mandates that {@link
 * de.vera.next.mandate.internal.SearchMandates} reads. Stores nothing besides the read event and
 * the usage counter.
 */
@NullMarked
package de.vera.next.mandate.internal.search;

import org.jspecify.annotations.NullMarked;
