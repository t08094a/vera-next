package de.vera.next.mandate.internal.search;

import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.VehicleType;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * German labels of the vehicle, machine and crop types, so „traktor“ finds a vehicle of that type
 * (026 FR-002, research R3). They come from {@value #RESOURCE}, which a test of the frontend
 * compares with the labels it shows.
 */
final class TypeLabels {

  /** Classpath resource with the labels. */
  static final String RESOURCE = "/mandate/type-labels.json";

  private static final JsonNode ROOT = read();

  private static final Map<VehicleType, String> VEHICLES = labels("vehicleType", VehicleType.class);

  private static final Map<MachineType, String> MACHINES = labels("machineType", MachineType.class);

  private static final Map<CropType, String> CROPS = labels("cropType", CropType.class);

  /** Utility class. */
  private TypeLabels() {}

  /**
   * The label of a vehicle type.
   *
   * @param type the type
   * @return the German label
   */
  static String of(VehicleType type) {
    return Objects.requireNonNull(VEHICLES.get(type));
  }

  /**
   * The label of a machine type.
   *
   * @param type the type
   * @return the German label
   */
  static String of(MachineType type) {
    return Objects.requireNonNull(MACHINES.get(type));
  }

  /**
   * The label of a crop type.
   *
   * @param type the type
   * @return the German label
   */
  static String of(CropType type) {
    return Objects.requireNonNull(CROPS.get(type));
  }

  /**
   * Reads the resource.
   *
   * @return its content
   */
  private static JsonNode read() {
    try (InputStream in =
        Objects.requireNonNull(TypeLabels.class.getResourceAsStream(RESOURCE), RESOURCE)) {
      return JsonMapper.builder().build().readTree(in);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * The labels of all constants of a type; a missing one fails at once.
   *
   * @param name the section of the resource
   * @param type the enumeration
   * @param <E> the enumeration
   * @return constant to label
   */
  private static <E extends Enum<E>> Map<E, String> labels(String name, Class<E> type) {
    JsonNode section = ROOT.required(name);
    Map<E, String> result = new EnumMap<>(type);
    for (E constant : type.getEnumConstants()) {
      result.put(constant, section.required(constant.name()).asString());
    }
    return result;
  }
}
