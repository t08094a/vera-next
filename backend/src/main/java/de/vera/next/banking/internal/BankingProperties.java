package de.vera.next.banking.internal;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the bank sort code directory (007 FR-013, FR-016, research R9, R12).
 *
 * @param download whether VERA downloads new versions from the Bundesbank
 *     (VERA_BANK_DIRECTORY_DOWNLOAD)
 * @param pageUrl the download page of the Bundesbank (VERA_BANK_DIRECTORY_PAGE_URL); must start
 *     with {@code https://www.bundesbank.de/}
 * @param bundled classpath location of the shipped version without extension ({@code .txt} and
 *     {@code .properties} are added)
 */
@ConfigurationProperties("vera.bank-directory")
public record BankingProperties(boolean download, URI pageUrl, String bundled) {}
