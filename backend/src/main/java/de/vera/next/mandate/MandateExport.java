package de.vera.next.mandate;

import java.util.function.Consumer;

/**
 * Reading of mandates for an export, only for the module {@code export} (005 contracts/modules.md).
 *
 * <p>Decrypts in {@code mandate} and hands out only the fields of the kind of export: mandatory
 * fields for {@link ExportKind#TAX_AUDIT}, every stored field for {@link ExportKind#FULL}. Never
 * hands out completely deleted, erroneous or objected mandates (005 FR-005).
 */
public interface MandateExport {

  /**
   * Hands the mandates of a scope one after the other to a sink, ordered by mandate number.
   *
   * @param scope the scope; {@link ExportKind#FULL} only with {@link ExportScope.Type#ALL}
   * @param kind the kind of export
   * @param sink receives each mandate
   */
  void forEach(ExportScope scope, ExportKind kind, Consumer<ExportedMandate> sink);
}
