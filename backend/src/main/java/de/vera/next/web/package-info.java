/**
 * Web hardening shared by all HTTP endpoints: problem responses, correlation IDs, security headers,
 * strict JSON, request size limit and usage limits (FR-031, FR-032, FR-043, FR-044, FR-056,
 * research R10, R11, R17).
 */
@ApplicationModule(
    displayName = "Web",
    allowedDependencies = {"shared", "audit"})
@NullMarked
package de.vera.next.web;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
