package de.vera.next.mandate.internal;

import java.util.Arrays;
import java.util.List;

/**
 * Kinds of signed documents (044 FR-001; data-model.md: Dokumentarten). The kind decides what
 * belongs to the document and when the retention run removes it.
 */
public enum SignedDocumentKind {

  /** The signed cover sheet of the insurance certificate; always belongs to a closed version. */
  CERTIFICATE("Versicherungsschein", true),

  /** The signed SEPA direct debit mandate. */
  SEPA_MANDATE("SEPA-Lastschriftmandat", true),

  /** The signed receipt for the handed over documents. */
  RECEIPT("Empfangsbestaetigung", false),

  /** The signed record of the consultation. */
  CONSULTATION_RECORD("Beratungsprotokoll", false),

  /** Any other signed document, with an own label. */
  OTHER("Dokument", false);

  private final String fileName;
  private final boolean keptAtReduction;

  /**
   * Describes the kind.
   *
   * @param fileName the beginning of the suggested file name
   * @param keptAtReduction whether it has the retention duty of the mandate (044 FR-040)
   */
  SignedDocumentKind(String fileName, boolean keptAtReduction) {
    this.fileName = fileName;
    this.keptAtReduction = keptAtReduction;
  }

  /**
   * The beginning of the suggested file name (044 FR-011).
   *
   * @return the kind in German without umlauts
   */
  String fileName() {
    return fileName;
  }

  /**
   * Whether a document of this kind must belong to a closed version (044 FR-003).
   *
   * @return true for the certificate
   */
  boolean needsVersion() {
    return this == CERTIFICATE;
  }

  /**
   * Whether a document of this kind has a label of its own (044 FR-002).
   *
   * @return true for other documents
   */
  boolean needsLabel() {
    return this == OTHER;
  }

  /**
   * The kinds without retention duty, removed from 1.1. X+4 (044 FR-040).
   *
   * @return the kinds
   */
  static List<SignedDocumentKind> removedAtReduction() {
    return Arrays.stream(values()).filter(kind -> !kind.keptAtReduction).toList();
  }
}
