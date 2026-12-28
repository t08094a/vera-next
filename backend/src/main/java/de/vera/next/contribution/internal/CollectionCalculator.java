package de.vera.next.contribution.internal;

import de.vera.next.banking.Bank;
import de.vera.next.banking.BankDirectory;
import de.vera.next.banking.IbanRules;
import de.vera.next.contribution.internal.CollectionResult.ListEntry;
import de.vera.next.contribution.internal.CollectionResult.Payment;
import de.vera.next.contribution.internal.CollectionResult.RaisedEntry;
import de.vera.next.contribution.internal.CollectionResult.Reason;
import de.vera.next.contribution.internal.Pain008Writer.Debit;
import de.vera.next.mandate.CollectionPeriod;
import de.vera.next.mandate.ContributionMandates;
import de.vera.next.mandate.RunningMandate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

/**
 * Computes the contribution of every mandate that ran on the reference day (009 FR-014 to FR-016;
 * 027 FR-001 to FR-005, FR-020). Every call reads the mandates anew; nothing is stored.
 */
@ConditionalOnWebApplication
@Component
class CollectionCalculator {

  /** Longest name of a debtor. */
  static final int NAME_MAX = 70;

  /** Longest remittance text. */
  static final int REMITTANCE_MAX = 140;

  private final ContributionMandates mandates;
  private final BankDirectory banks;

  /**
   * Creates the component.
   *
   * @param mandates the running mandates
   * @param banks the bank directory for the BIC
   */
  CollectionCalculator(ContributionMandates mandates, BankDirectory banks) {
    this.mandates = mandates;
    this.banks = banks;
  }

  /**
   * What a collection is computed with; all of it follows from the reference day and the settings.
   *
   * @param referenceDate the day whose state counts
   * @param year the fiscal year that contains it
   * @param rate the premium rate of the year
   * @param cutoffDate the cutoff for reductions in the year
   * @param settings the settings, for the remittance text
   */
  record Terms(
      LocalDate referenceDate,
      FiscalYear year,
      PremiumRate rate,
      LocalDate cutoffDate,
      ContributionSettings settings) {}

  /**
   * Computes debits and list.
   *
   * @param terms the terms
   * @return the collection
   */
  CollectionResult compute(Terms terms) {
    Collecting collecting = new Collecting(terms);
    mandates.forEachRunning(
        new CollectionPeriod(
            terms.referenceDate(), terms.cutoffDate(), terms.year().start(), terms.year().end()),
        collecting::add);
    return collecting.result();
  }

  /** The collection while the mandates are read. */
  private final class Collecting {

    private final Terms terms;
    private final List<Debit> debits = new ArrayList<>();
    private final List<ListEntry> list = new ArrayList<>();
    private final List<RaisedEntry> raised = new ArrayList<>();
    private int changedNames;
    private int archived;

    /**
     * Starts an empty collection.
     *
     * @param terms the terms
     */
    Collecting(Terms terms) {
      this.terms = terms;
    }

    /**
     * Adds a mandate to the file or to the list.
     *
     * @param mandate the mandate
     */
    void add(RunningMandate mandate) {
      ContributionBasis basis =
          ContributionBasis.of(mandate.totalInsuredSum(), mandate.sumAtCutoff());
      archived += mandate.archived() ? 1 : 0;
      long cents = ContributionAmount.cents(basis.sum(), terms.rate().milli());
      Reason reason = reason(mandate, cents);
      if (basis.raised()) {
        raised.add(
            new RaisedEntry(
                mandate.mandateNumber(),
                mandate.policyholder(),
                mandate.totalInsuredSum(),
                basis.sum(),
                cents,
                Payment.of(reason)));
      }
      if (reason == null) {
        debits.add(debit(mandate, cents));
      } else {
        list.add(entry(mandate, basis, cents, reason));
      }
    }

    /**
     * Builds the debit of a mandate with a valid bank account.
     *
     * @param mandate the mandate
     * @param cents its contribution
     * @return the debit
     */
    private Debit debit(RunningMandate mandate, long cents) {
      String holder = SepaText.of(Objects.requireNonNull(mandate.accountHolder()), NAME_MAX);
      if (!holder.equals(mandate.accountHolder())) {
        changedNames++;
      }
      String iban = Objects.requireNonNull(mandate.iban());
      String number = Integer.toString(mandate.mandateNumber());
      return new Debit(
          "B" + terms.year().label().replace("/", "") + "-" + number,
          cents,
          mandate.mandateReference(),
          mandate.signedOn(),
          holder,
          iban,
          banks.findForIban(iban).map(Bank::bic).orElse(null),
          SepaText.of(
              terms.settings().remittanceFor(terms.year(), mandate.mandateNumber()),
              REMITTANCE_MAX));
    }

    /**
     * Ends the collection.
     *
     * @return the result
     */
    CollectionResult result() {
      return new CollectionResult(
          terms.year(),
          terms.rate(),
          terms.referenceDate(),
          terms.cutoffDate(),
          debits,
          list,
          changedNames,
          raised,
          archived);
    }
  }

  /**
   * Tells why a running mandate goes on the list instead of the file.
   *
   * @param mandate the mandate
   * @param cents its contribution
   * @return the reason, or {@code null} for the file
   */
  private static @Nullable Reason reason(RunningMandate mandate, long cents) {
    if (!mandate.directDebit()) {
      return Reason.NO_DIRECT_DEBIT;
    }
    String iban = mandate.iban();
    String holder = mandate.accountHolder();
    if (iban == null
        || holder == null
        || IbanRules.sepa().check(iban).isPresent()
        || SepaText.of(holder, NAME_MAX).isEmpty()) {
      return Reason.INVALID_BANK_ACCOUNT;
    }
    if (cents <= 0) {
      return Reason.ZERO_AMOUNT;
    }
    return null;
  }

  /**
   * Builds a list entry.
   *
   * @param mandate the mandate
   * @param basis the sum its contribution is computed from
   * @param cents its contribution
   * @param reason why on the list
   * @return the entry
   */
  private static ListEntry entry(
      RunningMandate mandate, ContributionBasis basis, long cents, Reason reason) {
    return new ListEntry(
        mandate.mandateNumber(),
        mandate.policyholder(),
        mandate.street(),
        mandate.houseNumber(),
        mandate.postalCode(),
        mandate.city(),
        mandate.totalInsuredSum(),
        basis.sum(),
        cents,
        reason);
  }
}
