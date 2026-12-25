package de.vera.next.contribution.internal;

import de.vera.next.contribution.internal.Pain008Writer.Debit;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The computed collection of a fiscal year: debits for the file and the list for invoices (009
 * FR-014 to FR-017; 027 FR-001, FR-002, FR-012).
 *
 * @param year the fiscal year
 * @param rate the premium rate
 * @param referenceDate the day whose state counts
 * @param cutoffDate the cutoff for reductions in the fiscal year
 * @param debits the debits
 * @param list the mandates without direct debit, with invalid bank account or without amount
 * @param changedNames number of account holder names changed for the character set
 * @param raised the mandates whose contribution basis is higher than their total, with and without
 *     direct debit (027 FR-009)
 * @param archivedCount number of mandates that are archived today
 */
public record CollectionResult(
    FiscalYear year,
    PremiumRate rate,
    LocalDate referenceDate,
    LocalDate cutoffDate,
    List<Debit> debits,
    List<ListEntry> list,
    int changedNames,
    List<RaisedEntry> raised,
    int archivedCount) {

  /**
   * Copies the lists.
   *
   * @param year the fiscal year
   * @param rate the premium rate
   * @param referenceDate the reference day
   * @param cutoffDate the cutoff
   * @param debits the debits
   * @param list the list
   * @param changedNames number of changed names
   * @param raised the mandates with a higher basis
   * @param archivedCount number of archived mandates
   */
  public CollectionResult {
    debits = List.copyOf(debits);
    list = List.copyOf(list);
    raised = List.copyOf(raised);
  }

  /**
   * Counts the mandates whose contribution basis is higher than their total.
   *
   * @return the number
   */
  public int raisedCount() {
    return raised.size();
  }

  /**
   * Sums the debits.
   *
   * @return the sum in cents
   */
  public long debitCents() {
    return debits.stream().mapToLong(Debit::cents).sum();
  }

  /**
   * Sums the list.
   *
   * @return the sum in cents
   */
  public long listCents() {
    return list.stream().mapToLong(ListEntry::cents).sum();
  }

  /** Why a mandate is on the list. */
  public enum Reason {
    /** No direct debit mandate. */
    NO_DIRECT_DEBIT,
    /** Direct debit mandate with an invalid bank account (old data). */
    INVALID_BANK_ACCOUNT,
    /** The contribution is 0.00 €. */
    ZERO_AMOUNT
  }

  /**
   * A mandate on the list for invoices (009 FR-016); no IBAN, no notes.
   *
   * @param mandateNumber the mandate number
   * @param policyholder name of the policyholder
   * @param street street
   * @param houseNumber house number
   * @param postalCode postal code
   * @param city city
   * @param totalInsuredSum total insured sum on the reference day
   * @param contributionBasis the sum the contribution is computed from (027 FR-010)
   * @param cents the contribution in cents
   * @param reason why it is on the list
   */
  public record ListEntry(
      int mandateNumber,
      String policyholder,
      String street,
      String houseNumber,
      String postalCode,
      String city,
      BigDecimal totalInsuredSum,
      BigDecimal contributionBasis,
      long cents,
      Reason reason) {

    /**
     * Hides the personal values.
     *
     * @return the mandate number only
     */
    @Override
    public String toString() {
      return "ListEntry[" + mandateNumber + "]";
    }
  }

  /** How the contribution of a mandate is paid. */
  public enum Payment {
    /** Direct debit. */
    DIRECT_DEBIT,
    /** Cash payer: no direct debit authorisation. */
    CASH,
    /** Direct debit authorisation with an invalid bank account (old data). */
    INVALID_BANK_ACCOUNT;

    /**
     * Derives the kind of payment.
     *
     * @param reason why the mandate is on the list for invoices, or {@code null} for the file
     * @return the kind; an amount of 0.00 € does not change it
     */
    static Payment of(@Nullable Reason reason) {
      if (reason == Reason.NO_DIRECT_DEBIT) {
        return CASH;
      }
      return reason == Reason.INVALID_BANK_ACCOUNT ? INVALID_BANK_ACCOUNT : DIRECT_DEBIT;
    }
  }

  /**
   * A mandate whose contribution follows from the higher total at the cutoff (027 FR-009); no IBAN,
   * no address, no notes.
   *
   * @param mandateNumber the mandate number
   * @param policyholder name of the policyholder
   * @param totalInsuredSum total insured sum on the reference day
   * @param contributionBasis the sum the contribution is computed from
   * @param cents the contribution in cents
   * @param payment how it is paid
   */
  public record RaisedEntry(
      int mandateNumber,
      String policyholder,
      BigDecimal totalInsuredSum,
      BigDecimal contributionBasis,
      long cents,
      Payment payment) {

    /**
     * Hides the personal values.
     *
     * @return the mandate number only
     */
    @Override
    public String toString() {
      return "RaisedEntry[" + mandateNumber + "]";
    }
  }
}
