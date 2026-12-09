package de.vera.next.banking;

import org.jspecify.annotations.Nullable;

/**
 * A German bank as listed in the bank sort code directory of the Deutsche Bundesbank (007 FR-006).
 * Public data, no personal data.
 *
 * @param bankCode the Bankleitzahl, 8 digits
 * @param name the short name of the bank (Kurzbezeichnung, at most 27 characters)
 * @param place the place of the bank
 * @param bic the BIC, or null if the directory lists none
 */
public record Bank(String bankCode, String name, String place, @Nullable String bic) {}
