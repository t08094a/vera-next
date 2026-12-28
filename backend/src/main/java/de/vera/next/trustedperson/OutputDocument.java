package de.vera.next.trustedperson;

/**
 * A document of a closed version that a profile can contain (036 FR-006). Stored by name, so a
 * further document, for example the annexes of #72, is one more constant; stored profiles stay
 * valid.
 */
public enum OutputDocument {

  /** The insurance certificate („Versicherungsschein“). */
  CERTIFICATE,

  /** The contents with all positions („Inhalt“). */
  CONTENTS
}
