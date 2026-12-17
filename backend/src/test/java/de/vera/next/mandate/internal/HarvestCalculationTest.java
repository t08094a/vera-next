package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The calculation of harvest values (014 FR-003, FR-004, FR-010; research R2) with the same cases
 * as {@code harvest.test.ts} in the browser.
 */
class HarvestCalculationTest {

  /**
   * Builds details of a crop calculated from area, yield and price.
   *
   * @param crop the crop type
   * @param area the area in ha
   * @param yieldPerHectare the yield per ha
   * @param price the price per unit
   * @return the details
   */
  private static HarvestDetails byArea(
      CropType crop, String area, String yieldPerHectare, String price) {
    return new HarvestDetails(
        crop,
        new BigDecimal(area),
        new BigDecimal(yieldPerHectare),
        crop == CropType.SPECIAL_CROP ? HarvestYieldUnit.KILOGRAM : null,
        null,
        new BigDecimal(price));
  }

  /**
   * Builds details of a crop calculated from quantity and price.
   *
   * @param crop the crop type
   * @param quantity the quantity
   * @param price the price per unit
   * @return the details
   */
  private static HarvestDetails byQuantity(CropType crop, String quantity, String price) {
    return new HarvestDetails(
        crop, null, null, null, new BigDecimal(quantity), new BigDecimal(price));
  }

  /**
   * The value as text.
   *
   * @param details the details
   * @return the value with two decimals
   */
  private static String value(HarvestDetails details) {
    return HarvestCalculation.value(details).toPlainString();
  }

  /**
   * The stored amount as text.
   *
   * @param details the details
   * @param vatDeductible whether the mandate is VAT-deductible
   * @return the amount with two decimals
   */
  private static String amount(HarvestDetails details, boolean vatDeductible) {
    return HarvestCalculation.amount(details, vatDeductible).toPlainString();
  }

  /** Examples of US1. */
  @Test
  @DisplayName("Beispiele aus US1: Fläche × Ertrag × Preis, Menge × Preis, auf Cent")
  void examplesOfTheSpecification() {
    assertThat(value(byArea(CropType.GRAIN, "70", "80", "20"))).isEqualTo("112000.00");
    assertThat(value(byQuantity(CropType.PURCHASED_FEED, "150", "25"))).isEqualTo("3750.00");
    assertThat(value(byQuantity(CropType.SILAGE_MAIZE, "400", "30"))).isEqualTo("12000.00");
    assertThat(value(byArea(CropType.GRAIN, "12.5", "65.5", "18.40"))).isEqualTo("15065.00");
    assertThat(value(byArea(CropType.SPECIAL_CROP, "10", "2000", "6.50"))).isEqualTo("130000.00");
  }

  /** One rounding at the end, half up, no intermediate rounding. */
  @Test
  @DisplayName("Eine Rundung auf Cent am Ende, kaufmännisch")
  void roundsOnceHalfUp() {
    assertThat(value(byArea(CropType.STRAW, "0.33", "0.33", "0.05"))).isEqualTo("0.01");
    assertThat(value(byArea(CropType.STRAW, "0.33", "0.33", "0.04"))).isEqualTo("0.00");
    assertThat(value(byArea(CropType.FORAGE, "1.01", "1.01", "1.01"))).isEqualTo("1.03");
  }

  /** Zero gives zero. */
  @Test
  @DisplayName("Fläche, Ertrag, Menge oder Preis 0 ergibt 0 €")
  void zero() {
    assertThat(value(byArea(CropType.ROOT_CROPS, "0", "80", "20"))).isEqualTo("0.00");
    assertThat(value(byQuantity(CropType.SILAGE_MAIZE, "400", "0"))).isEqualTo("0.00");
    assertThat(amount(byQuantity(CropType.SILAGE_MAIZE, "400", "0"), true)).isEqualTo("0.00");
  }

  /** VAT-deductible: net price on cent, amount rounded up to full 50 € (US1-8). */
  @Test
  @DisplayName("Optierend: Preis netto, Betrag auf volle 50 € aufgerundet (US1-8)")
  void vatDeductible() {
    BigDecimal net = HarvestCalculation.netPrice(new BigDecimal("18.40"), new BigDecimal(70));
    assertThat(net.toPlainString()).isEqualTo("17.20");
    HarvestDetails converted = byArea(CropType.GRAIN, "12.5", "65.5", net.toPlainString());
    assertThat(value(converted)).isEqualTo("14082.50");
    assertThat(amount(converted, true)).isEqualTo("14100.00");
    assertThat(amount(converted, false)).isEqualTo("14082.50");
    assertThat(amount(byArea(CropType.GRAIN, "70", "80", "20"), true)).isEqualTo("112000.00");
    assertThat(amount(byArea(CropType.GRAIN, "70", "80", "20.01"), true)).isEqualTo("112100.00");
  }

  /** The net price is rounded half up on cent. */
  @Test
  @DisplayName("Nettopreis kaufmännisch auf Cent")
  void netPrice() {
    assertThat(net("119.00", 190)).isEqualTo("100.00");
    assertThat(net("0.01", 190)).isEqualTo("0.01");
    assertThat(net("0.00", 70)).isEqualTo("0.00");
    assertThat(net("21.40", 55)).isEqualTo("20.28");
  }

  /** Converting details replaces only the price. */
  @Test
  @DisplayName("Umrechnung ändert nur den Preis")
  void withNetPrice() {
    HarvestDetails gross = byArea(CropType.GRAIN, "12.5", "65.5", "18.40");
    HarvestDetails net = HarvestCalculation.withNetPrice(gross, new BigDecimal(70));
    assertThat(net.price()).isEqualByComparingTo("17.20");
    assertThat(net.area()).isEqualByComparingTo("12.5");
    assertThat(net.yieldPerHectare()).isEqualByComparingTo("65.5");
  }

  /** Amounts above the largest amount are recognised. */
  @Test
  @DisplayName("Betrag über 999.999.999,99 € ist zu groß, auch erst nach der Aufrundung")
  void tooLarge() {
    HarvestDetails largest = byArea(CropType.GRAIN, "99999999.99", "1", "10");
    assertThat(HarvestCalculation.tooLarge(largest, false)).isFalse();
    assertThat(HarvestCalculation.tooLarge(largest, true)).isTrue();
    HarvestDetails huge = byArea(CropType.GRAIN, "99999999.99", "100", "100");
    assertThat(HarvestCalculation.tooLarge(huge, false)).isTrue();
  }

  /**
   * The net price as text.
   *
   * @param gross the gross price
   * @param tenths the rate in tenths of a percent
   * @return the net price
   */
  private static String net(String gross, int tenths) {
    return HarvestCalculation.netPrice(new BigDecimal(gross), BigDecimal.valueOf(tenths))
        .toPlainString();
  }

  /** Crop types know their inputs. */
  @Test
  @DisplayName("Fruchtarten kennen ihre Eingaben und Namen")
  void cropTypes() {
    assertThat(CropType.GRAIN.byArea()).isTrue();
    assertThat(CropType.PURCHASED_FEED.byQuantity()).isTrue();
    assertThat(CropType.OLD_HARVEST_STOCKS.calculated()).isFalse();
    assertThat(CropType.CLEARANCE_WORK.title()).isEqualTo("Aufräumarbeiten");
    assertThat(CropType.SPECIAL_CROP.title()).isNull();
    @Nullable String title = CropType.OLD_HARVEST_STOCKS.title();
    assertThat(title).isEqualTo("Vorräte aus alter Ernte");
  }
}
