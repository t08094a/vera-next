package de.vera.next.mandate;

import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import de.vera.next.mandate.internal.web.MandateInput.BankAccountInput;
import de.vera.next.mandate.internal.web.MandateInput.ContactInput;
import de.vera.next.mandate.internal.web.MandateInput.InsuredSumsInput;
import de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput;
import java.util.UUID;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Invented test data of mandates (FR-030: no real data without storage encryption).
 *
 * <p>The IBAN is the published example IBAN of the German banking industry.
 */
public final class MandateTestData {

  /** A valid German example IBAN. */
  public static final String IBAN = "DE89370400440532013000";

  /** Name of the invented policyholder; used as marker in ciphertext checks. */
  public static final String NAME = "Erika Mustermann-Testhof";

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** Utility class. */
  private MandateTestData() {}

  /**
   * The valid input with another IBAN (007).
   *
   * @param iban the IBAN as sent
   * @return the input
   */
  public static MandateInput withIban(String iban) {
    MandateInput v = valid();
    return new MandateInput(
        v.policyholder(),
        v.address(),
        v.directDebit(),
        new BankAccountInput("Erika Mustermann", iban),
        v.validFrom(),
        v.memberSince(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }

  /**
   * The body of {@code createMandate} with a fresh form ID and another IBAN (007).
   *
   * @param iban the IBAN as sent
   * @return the JSON body
   */
  public static String createBodyWithIban(String iban) {
    return json(createBody(UUID.randomUUID(), withIban(iban)));
  }

  /**
   * A complete valid input with direct debit. The sums 1 to 4 are 0.00 because a new mandate has no
   * positions (017 FR-002); the single values 5 to 7 add up to a total of 3400.00 with clearance
   * costs below every allowed highest share.
   *
   * @return the input
   */
  public static MandateInput valid() {
    return new MandateInput(
        new PolicyholderInput(
            null, null, NAME, new ContactInput("+49 89 123456", null, "erika@example.org")),
        new AddressInput("Musterweg", "12a", "80331", "München"),
        true,
        new BankAccountInput("Erika Mustermann", IBAN),
        "2026-01-01",
        "2010-05-01",
        "öffentliche Bemerkung",
        "interne Bemerkung\nzweite Zeile",
        null,
        sums("0", "0", "0", "0", "0", "0", "2000", "1300.80", "99.20"));
  }

  /**
   * The valid input with another last name.
   *
   * @param lastName the name
   * @return the input
   */
  public static MandateInput named(String lastName) {
    MandateInput v = valid();
    return new MandateInput(
        new PolicyholderInput(null, null, lastName, v.policyholder().contact()),
        v.address(),
        v.directDebit(),
        v.bankAccount(),
        v.validFrom(),
        v.memberSince(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }

  /**
   * Nine insured sums.
   *
   * @param values the nine amounts in contract order
   * @return the sums
   */
  public static InsuredSumsInput sums(String... values) {
    return new InsuredSumsInput(
        values[0], values[1], values[2], values[3], values[4], values[5], values[6], values[7],
        values[8]);
  }

  /** Name of the invented new policyholder (042); used as marker too. */
  public static final String NEW_NAME = "Jonas Nachfolger-Testhof";

  /** The invented bank account of the new policyholder (042). */
  public static final String NEW_IBAN = "DE70120300000000707070";

  /**
   * Body of {@code changePolicyholder} with an invented new policyholder with direct debit (042).
   *
   * @param version the version the change is based on
   * @param reason {@code FARM_TRANSFER} or {@code INHERITANCE}
   * @param effectiveOn the day of the transfer
   * @return the body
   */
  public static ObjectNode policyholderChange(long version, String reason, String effectiveOn) {
    ObjectNode body =
        JSON.createObjectNode()
            .put("version", version)
            .put("reason", reason)
            .put("effectiveOn", effectiveOn)
            .put("directDebit", true);
    body.putObject("policyholder").put("lastName", NEW_NAME).putObject("contact").put("phone", "1");
    body.putObject("address")
        .put("street", "Nachfolgerweg")
        .put("houseNumber", "3")
        .put("postalCode", "80331")
        .put("city", "München");
    body.putObject("bankAccount").put("accountHolder", "Jonas Nachfolger").put("iban", NEW_IBAN);
    return body;
  }

  /**
   * Body of {@code createMandate} as JSON tree.
   *
   * @param creationRequestId ID of the form
   * @param input the content
   * @return the body
   */
  public static ObjectNode createBody(UUID creationRequestId, MandateInput input) {
    ObjectNode body = JSON.createObjectNode();
    body.put("creationRequestId", creationRequestId.toString());
    body.set("content", JSON.valueToTree(input));
    return body;
  }

  /**
   * Writes a JSON tree.
   *
   * @param body the tree
   * @return the JSON text
   */
  public static String json(ObjectNode body) {
    return JSON.writeValueAsString(body);
  }
}
