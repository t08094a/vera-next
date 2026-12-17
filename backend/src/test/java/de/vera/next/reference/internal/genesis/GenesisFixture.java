package de.vera.next.reference.internal.genesis;

import java.nio.charset.StandardCharsets;

/** Answers of GENESIS-Online in the flat format {@code ffcsv} for tests (014 research R6). */
public final class GenesisFixture {

  public static final String HEADER =
      "statistics_code;statistics_label;time_code;time_label;time;1_variable_code;"
          + "1_variable_label;1_variable_attribute_code;1_variable_attribute_label;"
          + "2_variable_code;2_variable_label;2_variable_attribute_code;"
          + "2_variable_attribute_label;value;value_unit;value_variable_code;"
          + "value_variable_label";

  /**
   * One row of the table.
   *
   * @param year the harvest year
   * @param crop the label of the crop
   * @param variable the label of the value
   * @param value the value
   * @param unit the unit
   * @return the line
   */
  public static String row(int year, String crop, String variable, String value, String unit) {
    return "41241;Wachstum und Ernte;JAHR;Jahr;"
        + year
        + ";DINSG;Deutschland insgesamt;DG;Deutschland;FRA001;Fruchtarten;X;\""
        + crop
        + "\";"
        + value
        + ";"
        + unit
        + ";ERTR03;"
        + variable;
  }

  /**
   * A table for 2026 with older years and other values.
   *
   * @param grain the grain yield of 2026
   * @return the bytes
   */
  public static byte[] table(String grain) {
    return String.join(
            "\n",
            HEADER,
            row(2024, "Getreide zur Körnergewinnung insgesamt", "Hektarerträge", "70,1", "dt/ha"),
            row(2026, "Getreide zur Körnergewinnung insgesamt", "Hektarerträge", grain, "dt/ha"),
            row(2026, "Getreide zur Körnergewinnung insgesamt", "Anbaufläche", "5800,0", "1000 ha"),
            row(2026, "Kartoffeln", "Hektarerträge", "421,3", "dt/ha"),
            row(2026, "Zuckerrüben", "Hektarerträge", "793,0", "dt/ha"),
            row(2025, "Silomais", "Hektarerträge", "432,7", "dt/ha"),
            row(2026, "Silomais", "Hektarerträge", "...", "dt/ha"),
            row(2026, "Winterraps", "Hektarerträge", "35,2", "dt/ha"))
        .getBytes(StandardCharsets.UTF_8);
  }

  /** Utility class. */
  private GenesisFixture() {}
}
