package de.vera.next.support;

import com.webauthn4j.data.AttestationConveyancePreference;
import com.webauthn4j.data.AuthenticatorAssertionResponse;
import com.webauthn4j.data.AuthenticatorAttestationResponse;
import com.webauthn4j.data.AuthenticatorSelectionCriteria;
import com.webauthn4j.data.PublicKeyCredential;
import com.webauthn4j.data.PublicKeyCredentialCreationOptions;
import com.webauthn4j.data.PublicKeyCredentialDescriptor;
import com.webauthn4j.data.PublicKeyCredentialParameters;
import com.webauthn4j.data.PublicKeyCredentialRequestOptions;
import com.webauthn4j.data.PublicKeyCredentialRpEntity;
import com.webauthn4j.data.PublicKeyCredentialType;
import com.webauthn4j.data.PublicKeyCredentialUserEntity;
import com.webauthn4j.data.ResidentKeyRequirement;
import com.webauthn4j.data.UserVerificationRequirement;
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier;
import com.webauthn4j.data.client.Origin;
import com.webauthn4j.data.client.challenge.DefaultChallenge;
import com.webauthn4j.data.extension.client.AuthenticationExtensionClientOutput;
import com.webauthn4j.data.extension.client.RegistrationExtensionClientOutput;
import com.webauthn4j.test.authenticator.webauthn.NoneAttestationAuthenticator;
import com.webauthn4j.test.authenticator.webauthn.WebAuthnAuthenticatorAdaptor;
import com.webauthn4j.test.client.ClientPlatform;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * A passkey on a simulated device for backend tests (research R13).
 *
 * <p>Plays the role of browser and authenticator: it takes the options JSON that the server sends
 * to the browser and returns the JSON the browser would post back, signed by a software
 * authenticator. Each instance is one device with its own credentials. User verification (PIN or
 * biometrics) can be withheld to test that the server requires it.
 */
public final class SoftwarePasskey {

  private static final ObjectMapper JSON = JsonMapper.builder().build();
  private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

  private final ClientPlatform platform;

  /**
   * Creates a device for the given origin.
   *
   * @param origin origin of the web application, for example {@code http://localhost}
   */
  public SoftwarePasskey(String origin) {
    this.platform =
        new ClientPlatform(
            new Origin(origin),
            new WebAuthnAuthenticatorAdaptor(new NoneAttestationAuthenticator()));
  }

  /**
   * Creates a credential like {@code navigator.credentials.create()} with user verification.
   *
   * @param creationOptionsJson body of {@code POST /webauthn/register/options}
   * @param label name of the passkey chosen by the user
   * @return body for {@code POST /webauthn/register}
   */
  public String register(String creationOptionsJson, String label) {
    JsonNode options = JSON.readTree(creationOptionsJson);
    PublicKeyCredential<AuthenticatorAttestationResponse, RegistrationExtensionClientOutput>
        credential = platform.create(creationOptions(options));
    AuthenticatorAttestationResponse response = credential.getResponse();
    ObjectNode responseJson = JSON.createObjectNode();
    responseJson.put("attestationObject", encode(response.getAttestationObject()));
    responseJson.put("clientDataJSON", encode(response.getClientDataJSON()));
    responseJson.putArray("transports").add("internal");
    ObjectNode body = JSON.createObjectNode();
    ObjectNode publicKey = body.putObject("publicKey");
    publicKey.set("credential", credentialJson(credential.getRawId(), responseJson));
    publicKey.put("label", label);
    return JSON.writeValueAsString(body);
  }

  /**
   * Signs a login challenge like {@code navigator.credentials.get()}.
   *
   * @param requestOptionsJson body of {@code POST /webauthn/authenticate/options}
   * @param userVerified false simulates an authenticator that skips PIN or biometrics
   * @return body for {@code POST /login/webauthn}
   */
  public String authenticate(String requestOptionsJson, boolean userVerified) {
    JsonNode options = JSON.readTree(requestOptionsJson);
    PublicKeyCredential<AuthenticatorAssertionResponse, AuthenticationExtensionClientOutput>
        credential = platform.get(requestOptions(options, userVerified));
    AuthenticatorAssertionResponse response = credential.getResponse();
    ObjectNode responseJson = JSON.createObjectNode();
    responseJson.put("authenticatorData", encode(response.getAuthenticatorData()));
    responseJson.put("clientDataJSON", encode(response.getClientDataJSON()));
    responseJson.put("signature", encode(response.getSignature()));
    responseJson.put("userHandle", encode(response.getUserHandle()));
    return JSON.writeValueAsString(credentialJson(credential.getRawId(), responseJson));
  }

  /**
   * Signs a login challenge as if the page had been served by another origin, for example by
   * another instance (FR-009). The authenticator and its credentials stay the same.
   *
   * @param origin the foreign origin
   * @param requestOptionsJson body of {@code POST /webauthn/authenticate/options}
   * @return body for {@code POST /login/webauthn}
   */
  public String authenticateFromOrigin(String origin, String requestOptionsJson) {
    Origin own = platform.getOrigin();
    platform.setOrigin(new Origin(origin));
    try {
      return authenticate(requestOptionsJson, true);
    } finally {
      platform.setOrigin(own);
    }
  }

  /**
   * Converts the browser JSON of creation options into the emulator's type.
   *
   * @param options parsed creation options
   * @return the options for the emulator
   */
  private static PublicKeyCredentialCreationOptions creationOptions(JsonNode options) {
    JsonNode rp = options.path("rp");
    JsonNode user = options.path("user");
    List<PublicKeyCredentialParameters> parameters = new ArrayList<>();
    for (JsonNode parameter : options.path("pubKeyCredParams")) {
      parameters.add(
          new PublicKeyCredentialParameters(
              PublicKeyCredentialType.PUBLIC_KEY,
              COSEAlgorithmIdentifier.create(parameter.path("alg").asLong())));
    }
    JsonNode selection = options.path("authenticatorSelection");
    return new PublicKeyCredentialCreationOptions(
        new PublicKeyCredentialRpEntity(rp.path("id").asString(), rp.path("name").asString()),
        new PublicKeyCredentialUserEntity(
            decode(user.path("id").asString()),
            user.path("name").asString(),
            user.path("displayName").asString()),
        new DefaultChallenge(options.path("challenge").asString()),
        parameters,
        options.path("timeout").asLong(),
        descriptors(options.path("excludeCredentials")),
        new AuthenticatorSelectionCriteria(
            null,
            ResidentKeyRequirement.create(selection.path("residentKey").asString("preferred")),
            UserVerificationRequirement.create(
                selection.path("userVerification").asString("preferred"))),
        null,
        AttestationConveyancePreference.NONE,
        null,
        null);
  }

  /**
   * Converts the browser JSON of request options into the emulator's type.
   *
   * @param options parsed request options
   * @param userVerified whether the authenticator performs user verification
   * @return the options for the emulator
   */
  private static PublicKeyCredentialRequestOptions requestOptions(
      JsonNode options, boolean userVerified) {
    UserVerificationRequirement verification =
        userVerified
            ? UserVerificationRequirement.REQUIRED
            : UserVerificationRequirement.DISCOURAGED;
    return new PublicKeyCredentialRequestOptions(
        new DefaultChallenge(options.path("challenge").asString()),
        options.path("timeout").asLong(),
        options.path("rpId").asString(),
        descriptors(options.path("allowCredentials")),
        verification,
        null,
        null);
  }

  /**
   * Reads a list of credential descriptors.
   *
   * @param list JSON array, possibly missing
   * @return the descriptors, empty if the array is missing
   */
  private static List<PublicKeyCredentialDescriptor> descriptors(JsonNode list) {
    List<PublicKeyCredentialDescriptor> descriptors = new ArrayList<>();
    for (JsonNode descriptor : list) {
      descriptors.add(
          new PublicKeyCredentialDescriptor(
              PublicKeyCredentialType.PUBLIC_KEY, decode(descriptor.path("id").asString()), null));
    }
    return descriptors;
  }

  /**
   * Builds the JSON of a {@code PublicKeyCredential} as the browser posts it.
   *
   * @param rawId credential ID
   * @param response the authenticator response JSON
   * @return the credential JSON
   */
  private static ObjectNode credentialJson(byte[] rawId, ObjectNode response) {
    ObjectNode credential = JSON.createObjectNode();
    credential.put("id", encode(rawId));
    credential.put("rawId", encode(rawId));
    credential.set("response", response);
    credential.put("type", "public-key");
    credential.putObject("clientExtensionResults");
    credential.put("authenticatorAttachment", "platform");
    return credential;
  }

  /**
   * Encodes bytes as Base64url without padding, as WebAuthn JSON does.
   *
   * @param bytes the bytes
   * @return the encoded text
   */
  private static String encode(byte[] bytes) {
    return ENCODER.encodeToString(bytes);
  }

  /**
   * Decodes Base64url text.
   *
   * @param text the encoded text
   * @return the bytes
   */
  private static byte[] decode(String text) {
    return DECODER.decode(text);
  }
}
