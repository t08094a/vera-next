package de.vera.next.catalog.internal.web;

import de.vera.next.mandate.TemplateProperties;
import org.jspecify.annotations.Nullable;

/** Bodies of the requests to the administration of the catalog (037 contracts/api.md). */
final class TemplateRequests {

  /** Not instantiable. */
  private TemplateRequests() {}

  /**
   * Changed properties with the version they are based on; every value is unchecked.
   *
   * @param insuredSum the sum
   * @param group the room, stable or standard group
   * @param title the title
   * @param kind the kind
   * @param machineType the type of machine
   * @param vehicleType the type of vehicle
   * @param cropType the crop type
   * @param measureUnit the unit of the measure
   * @param version the version
   */
  record Change(
      @Nullable String insuredSum,
      @Nullable String group,
      @Nullable String title,
      @Nullable String kind,
      @Nullable String machineType,
      @Nullable String vehicleType,
      @Nullable String cropType,
      @Nullable String measureUnit,
      @Nullable Long version) {

    /**
     * The properties without the version.
     *
     * @return the unchecked properties
     */
    TemplateProperties properties() {
      return new TemplateProperties(
          insuredSum, group, title, kind, machineType, vehicleType, cropType, measureUnit);
    }
  }

  /**
   * The version a withdrawal or restoration is based on.
   *
   * @param version the version
   */
  record Version(@Nullable Long version) {}
}
