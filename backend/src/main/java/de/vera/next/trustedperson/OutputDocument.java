package de.vera.next.trustedperson;

/**
 * A document of a closed version that a profile can contain (036 FR-006, 041 FR-023). Stored by
 * name, so stored profiles stay valid when documents are added.
 */
public enum OutputDocument {

  /** The insurance certificate („Versicherungsschein“). */
  CERTIFICATE,

  /** The contents with all positions („Inhalt“). */
  CONTENTS,

  /** The product information („Produktinformationsblatt“, 041). */
  PRODUCT_INFORMATION,

  /** The record of the consultation („Beratungsprotokoll“, 041). */
  CONSULTATION_RECORD,

  /** The receipt to be signed („Empfangsbestätigung“, 041). */
  RECEIPT,

  /** The privacy notice („Datenschutzinformation“, 041). */
  PRIVACY_NOTICE,

  /** The SEPA direct debit mandate, only with direct debit („SEPA-Lastschriftmandat“, 041). */
  SEPA_MANDATE
}
