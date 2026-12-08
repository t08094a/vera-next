package de.vera.next.mandate;

/**
 * A mandate due for one rule of the retention run, without any content (004 contracts/modules.md).
 *
 * @param mandateId the ID of the mandate
 * @param mandateNumber the mandate number, for holds and deletion records
 * @param version the version read; the change is made only if it is unchanged
 * @param rule the due rule
 */
public record DueMandate(String mandateId, int mandateNumber, long version, DueRule rule) {}
