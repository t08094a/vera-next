package de.vera.next.banking.internal;

import de.vera.next.banking.internal.CountryRule.Kind;
import de.vera.next.banking.internal.CountryRule.Segment;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The IBAN rules of all allowed countries, read from {@code iban/sepa-countries.json} (007 research
 * R1, R2). Reading checks the table itself: a broken table stops the start instead of letting
 * valid IBANs be refused.
 */
public final class CountryRuleTable {

  /** Classpath location of the table. */
  private static final String RESOURCE = "/iban/sepa-countries.json";

  /** Country code. */
  private static final Pattern COUNTRY = Pattern.compile("[A-Z]{2}");

  /** Shortest IBAN of the registry. */
  private static final int MIN_LENGTH = 15;

  /** Longest IBAN of ISO 13616. */
  private static final int MAX_LENGTH = 34;

  /** Length of country code and check digits. */
  private static final int PREFIX_LENGTH = 4;

  /** Rules by country, sorted. */
  private final Map<String, CountryRule> rules;

  /**
   * Creates the table.
   *
   * @param rules the rules by country
   */
  private CountryRuleTable(Map<String, CountryRule> rules) {
    this.rules = Map.copyOf(rules);
  }

  /**
   * Reads the table of the SEPA countries from the classpath.
   *
   * @return the table
   * @throws IllegalStateException if it is missing or inconsistent
   */
  public static CountryRuleTable sepa() {
    try (InputStream stream = CountryRuleTable.class.getResourceAsStream(RESOURCE)) {
      if (stream == null) {
        throw new IllegalStateException("IBAN country table missing: " + RESOURCE);
      }
      return read(stream);
    } catch (IOException e) {
      throw new IllegalStateException("IBAN country table unreadable", e);
    }
  }

  /**
   * Reads and checks a table.
   *
   * @param stream the JSON of the table
   * @return the table
   * @throws IllegalStateException if it is not valid JSON or a rule is inconsistent
   */
  static CountryRuleTable read(InputStream stream) {
    JsonNode root;
    try {
      root = JsonMapper.builder().build().readTree(stream);
    } catch (JacksonException e) {
      throw new IllegalStateException("IBAN country table is no valid JSON", e);
    }
    JsonNode countries = root == null ? null : root.get("countries");
    if (countries == null || !countries.isArray() || countries.isEmpty()) {
      throw new IllegalStateException("IBAN country table has no countries");
    }
    Map<String, CountryRule> rules = new TreeMap<>();
    for (JsonNode node : countries) {
      CountryRule rule = rule(node);
      if (rules.put(rule.country(), rule) != null) {
        throw new IllegalStateException("IBAN country listed twice: " + rule.country());
      }
    }
    return new CountryRuleTable(rules);
  }

  /**
   * Reads and checks one rule.
   *
   * @param node the JSON of the rule
   * @return the rule
   * @throws IllegalStateException if it is inconsistent
   */
  private static CountryRule rule(JsonNode node) {
    String country = text(node, "country");
    if (!COUNTRY.matcher(country).matches()) {
      throw new IllegalStateException("Invalid IBAN country code");
    }
    int length = number(node, "length");
    if (length < MIN_LENGTH || length > MAX_LENGTH) {
      throw new IllegalStateException("Invalid IBAN length of " + country);
    }
    JsonNode bban = node.get("bban");
    if (bban == null || !bban.isArray() || bban.isEmpty()) {
      throw new IllegalStateException("IBAN rule without BBAN: " + country);
    }
    List<Segment> segments = new ArrayList<>();
    int sum = PREFIX_LENGTH;
    for (JsonNode segment : bban) {
      Kind kind;
      try {
        kind = Kind.ofCode(text(segment, "kind"));
      } catch (IllegalArgumentException e) {
        throw new IllegalStateException("Unknown BBAN kind of " + country, e);
      }
      int segmentLength = number(segment, "length");
      if (segmentLength < 1) {
        throw new IllegalStateException("Empty BBAN segment of " + country);
      }
      segments.add(new Segment(kind, segmentLength));
      sum += segmentLength;
    }
    if (sum != length) {
      throw new IllegalStateException("BBAN segments do not add up for " + country);
    }
    return new CountryRule(country, length, segments);
  }

  /**
   * Reads a text field.
   *
   * @param node the object
   * @param field the field name
   * @return the text
   * @throws IllegalStateException if missing or not a text
   */
  private static String text(JsonNode node, String field) {
    JsonNode value = node.get(field);
    if (value == null || !value.isString()) {
      throw new IllegalStateException("IBAN country table: field " + field + " missing");
    }
    return value.asString();
  }

  /**
   * Reads a whole number field.
   *
   * @param node the object
   * @param field the field name
   * @return the number
   * @throws IllegalStateException if missing or not a whole number
   */
  private static int number(JsonNode node, String field) {
    JsonNode value = node.get(field);
    if (value == null || !value.isInt()) {
      throw new IllegalStateException("IBAN country table: field " + field + " missing");
    }
    return value.asInt();
  }

  /**
   * Returns the rule of a country.
   *
   * @param country the country code
   * @return the rule, or empty if the country is not allowed
   */
  public Optional<CountryRule> rule(String country) {
    return Optional.ofNullable(rules.get(country));
  }

  /**
   * Returns the allowed country codes.
   *
   * @return the country codes
   */
  public Set<String> countries() {
    return rules.keySet();
  }
}
