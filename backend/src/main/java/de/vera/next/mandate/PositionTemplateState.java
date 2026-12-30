package de.vera.next.mandate;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/**
 * What the catalog knows of a position (048 FR-003, FR-019).
 *
 * @param templateId the template it was made from or is assigned to, or {@code null}
 * @param proposed whether a proposal for it is open
 */
public record PositionTemplateState(
    @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable String templateId, boolean proposed) {}
