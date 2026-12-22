package de.vera.next.mandate.internal;

/** Type of a machine position (spec 011 FR-002). */
public enum MachineType {
  /** Soil cultivation, sowing and crop care. */
  SOIL_AND_CROP_CARE,
  /** Harvesting machine. */
  HARVESTER,
  /** Combine harvester, a line of its own on the insurance certificate (spec 021 FR-004). */
  COMBINE_HARVESTER,
  /** Loading and transport device. */
  LOADING_AND_TRANSPORT,
  /** Indoor farming equipment and installations. */
  INDOOR_AND_INSTALLATIONS,
  /** Workshop equipment. */
  WORKSHOP,
  /** Any other machine. */
  OTHER
}
