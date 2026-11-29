package de.vera.next.identity.internal.webauthn;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.security.web.webauthn.api.AttestationConveyancePreference;
import org.springframework.security.web.webauthn.api.AuthenticatorSelectionCriteria;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.ImmutableAuthenticationExtensionsClientInput;
import org.springframework.security.web.webauthn.api.ImmutableAuthenticationExtensionsClientInputs;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialCreationOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialDescriptor;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialParameters;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRequestOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRpEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialType;
import org.springframework.security.web.webauthn.api.ResidentKeyRequirement;
import org.springframework.security.web.webauthn.api.UserVerificationRequirement;
import org.springframework.security.web.webauthn.authentication.PublicKeyCredentialRequestOptionsRepository;
import org.springframework.security.web.webauthn.registration.PublicKeyCredentialCreationOptionsRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Keeps the state of a passkey ceremony between its two requests as JSON text in the session
 * (docs/adr/0004, finding 3): Spring Security's option objects cannot be stored in a JSON session.
 *
 * <p>Stored are exactly the fields the verification needs: challenge, relying party, user, allowed
 * or excluded credentials, algorithms, timeout and user verification. The state is removed once the
 * ceremony has been verified, so an answer cannot be replayed (FR-003).
 */
public final class SessionPasskeyCeremonies {

  private static final String REQUEST = "vera.passkey.request";
  private static final String CREATION = "vera.passkey.creation";
  private static final ObjectMapper JSON = JsonMapper.builder().build();
  private static final List<PublicKeyCredentialParameters> KNOWN_PARAMETERS =
      List.of(
          PublicKeyCredentialParameters.EdDSA,
          PublicKeyCredentialParameters.ES256,
          PublicKeyCredentialParameters.ES384,
          PublicKeyCredentialParameters.ES512,
          PublicKeyCredentialParameters.RS256,
          PublicKeyCredentialParameters.RS384,
          PublicKeyCredentialParameters.RS512);
  private static final List<UserVerificationRequirement> VERIFICATIONS =
      List.of(
          UserVerificationRequirement.REQUIRED,
          UserVerificationRequirement.PREFERRED,
          UserVerificationRequirement.DISCOURAGED);

  /**
   * Repository for the login ceremony.
   *
   * @return the repository
   */
  public PublicKeyCredentialRequestOptionsRepository request() {
    return new PublicKeyCredentialRequestOptionsRepository() {
      @Override
      public void save(
          HttpServletRequest request,
          HttpServletResponse response,
          @Nullable PublicKeyCredentialRequestOptions options) {
        store(request, REQUEST, options == null ? null : requestJson(options));
      }

      @Override
      public @Nullable PublicKeyCredentialRequestOptions load(HttpServletRequest request) {
        String json = read(request, REQUEST);
        return json == null ? null : requestOptions(JSON.readTree(json));
      }
    };
  }

  /**
   * Repository for the registration ceremony.
   *
   * @return the repository
   */
  public PublicKeyCredentialCreationOptionsRepository creation() {
    return new PublicKeyCredentialCreationOptionsRepository() {
      @Override
      public void save(
          HttpServletRequest request,
          HttpServletResponse response,
          @Nullable PublicKeyCredentialCreationOptions options) {
        store(request, CREATION, options == null ? null : creationJson(options));
      }

      @Override
      public @Nullable PublicKeyCredentialCreationOptions load(HttpServletRequest request) {
        String json = read(request, CREATION);
        return json == null ? null : creationOptions(JSON.readTree(json));
      }
    };
  }

  /**
   * Stores or removes a text attribute of the session.
   *
   * @param request the request
   * @param name the attribute name
   * @param json the value, or null to remove it
   */
  private static void store(HttpServletRequest request, String name, @Nullable String json) {
    if (json == null) {
      HttpSession session = request.getSession(false);
      if (session != null) {
        session.removeAttribute(name);
      }
      return;
    }
    request.getSession().setAttribute(name, json);
  }

  /**
   * Reads a text attribute of the session.
   *
   * @param request the request
   * @param name the attribute name
   * @return the value, or null
   */
  private static @Nullable String read(HttpServletRequest request, String name) {
    HttpSession session = request.getSession(false);
    return session == null ? null : (String) session.getAttribute(name);
  }

  /**
   * Writes the fields of request options.
   *
   * @param options the options
   * @return JSON text
   */
  private static String requestJson(PublicKeyCredentialRequestOptions options) {
    ObjectNode node = JSON.createObjectNode();
    node.put("challenge", options.getChallenge().toBase64UrlString());
    node.put("rpId", options.getRpId());
    node.put("timeout", options.getTimeout().toMillis());
    node.put("userVerification", verificationValue(options.getUserVerification()));
    ArrayNode allowed = node.putArray("allowCredentials");
    options.getAllowCredentials().forEach(d -> addId(allowed, d));
    return JSON.writeValueAsString(node);
  }

  /**
   * Rebuilds request options.
   *
   * @param node the stored JSON
   * @return the options
   */
  private static PublicKeyCredentialRequestOptions requestOptions(JsonNode node) {
    return PublicKeyCredentialRequestOptions.builder()
        .challenge(Bytes.fromBase64(node.path("challenge").asString()))
        .rpId(node.path("rpId").asString())
        .timeout(Duration.ofMillis(node.path("timeout").asLong()))
        .userVerification(verification(node.path("userVerification").asString()))
        .allowCredentials(descriptors(node.path("allowCredentials")))
        .build();
  }

  /**
   * Writes the fields of creation options.
   *
   * @param options the options
   * @return JSON text
   */
  private static String creationJson(PublicKeyCredentialCreationOptions options) {
    ObjectNode node = JSON.createObjectNode();
    node.put("rpId", options.getRp().getId());
    node.put("rpName", options.getRp().getName());
    node.put("userId", options.getUser().getId().toBase64UrlString());
    node.put("userName", options.getUser().getName());
    node.put("userDisplayName", options.getUser().getDisplayName());
    node.put("challenge", options.getChallenge().toBase64UrlString());
    node.put("timeout", options.getTimeout() == null ? 0 : options.getTimeout().toMillis());
    ArrayNode algorithms = node.putArray("algorithms");
    options.getPubKeyCredParams().forEach(p -> algorithms.add(p.getAlg().getValue()));
    ArrayNode excluded = node.putArray("excludeCredentials");
    options.getExcludeCredentials().forEach(d -> addId(excluded, d));
    node.put(
        "userVerification",
        verificationValue(options.getAuthenticatorSelection().getUserVerification()));
    return JSON.writeValueAsString(node);
  }

  /**
   * Rebuilds creation options.
   *
   * @param node the stored JSON
   * @return the options
   */
  private static PublicKeyCredentialCreationOptions creationOptions(JsonNode node) {
    List<PublicKeyCredentialParameters> parameters = new ArrayList<>();
    for (JsonNode algorithm : node.path("algorithms")) {
      KNOWN_PARAMETERS.stream()
          .filter(p -> p.getAlg().getValue() == algorithm.asLong())
          .findFirst()
          .ifPresent(parameters::add);
    }
    return PublicKeyCredentialCreationOptions.builder()
        .rp(
            PublicKeyCredentialRpEntity.builder()
                .id(node.path("rpId").asString())
                .name(node.path("rpName").asString())
                .build())
        .user(
            ImmutablePublicKeyCredentialUserEntity.builder()
                .id(Bytes.fromBase64(node.path("userId").asString()))
                .name(node.path("userName").asString())
                .displayName(node.path("userDisplayName").asString())
                .build())
        .challenge(Bytes.fromBase64(node.path("challenge").asString()))
        .pubKeyCredParams(parameters)
        .timeout(Duration.ofMillis(node.path("timeout").asLong()))
        .excludeCredentials(descriptors(node.path("excludeCredentials")))
        .authenticatorSelection(
            AuthenticatorSelectionCriteria.builder()
                .residentKey(ResidentKeyRequirement.REQUIRED)
                .userVerification(verification(node.path("userVerification").asString()))
                .build())
        .attestation(AttestationConveyancePreference.NONE)
        .extensions(
            new ImmutableAuthenticationExtensionsClientInputs(
                ImmutableAuthenticationExtensionsClientInput.credProps))
        .build();
  }

  /**
   * Reads credential descriptors.
   *
   * @param ids JSON array of Base64url IDs
   * @return the descriptors
   */
  private static List<PublicKeyCredentialDescriptor> descriptors(JsonNode ids) {
    List<PublicKeyCredentialDescriptor> descriptors = new ArrayList<>();
    for (JsonNode id : ids) {
      descriptors.add(
          PublicKeyCredentialDescriptor.builder()
              .type(PublicKeyCredentialType.PUBLIC_KEY)
              .id(Bytes.fromBase64(id.asString()))
              .build());
    }
    return descriptors;
  }

  /**
   * Returns the stored form of a user verification requirement; a missing one is stored as {@code
   * required}, the stricter choice.
   *
   * @param verification the requirement, possibly absent
   * @return its value
   */
  private static String verificationValue(@Nullable UserVerificationRequirement verification) {
    return (verification == null ? UserVerificationRequirement.REQUIRED : verification).getValue();
  }

  /**
   * Adds the ID of a credential descriptor; descriptors without ID are left out.
   *
   * @param ids the JSON array
   * @param descriptor the descriptor
   */
  private static void addId(ArrayNode ids, PublicKeyCredentialDescriptor descriptor) {
    Bytes id = descriptor.getId();
    if (id != null) {
      ids.add(id.toBase64UrlString());
    }
  }

  /**
   * Maps a stored user verification requirement back to its constant.
   *
   * @param value the stored value
   * @return the requirement
   */
  private static UserVerificationRequirement verification(String value) {
    return VERIFICATIONS.stream()
        .filter(v -> v.getValue().equals(value))
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("Unknown user verification: " + value));
  }
}
