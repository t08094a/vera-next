package de.vera.next.annex;

/**
 * The member an annex is made for (041 FR-002). Shown literally: the details never act as markup.
 *
 * @param name the name of the member
 * @param street street and house number
 * @param place postal code and city
 * @param mandateNumber the mandate number, also the reference of the direct debit
 */
public record AnnexSubject(String name, String street, String place, int mandateNumber) {

  /**
   * Hides name and address.
   *
   * @return the mandate number only
   */
  @Override
  public String toString() {
    return "AnnexSubject[" + mandateNumber + "]";
  }
}
