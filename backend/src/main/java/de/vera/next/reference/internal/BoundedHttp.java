package de.vera.next.reference.internal;

import java.io.ByteArrayOutputStream;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodySubscriber;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.jspecify.annotations.Nullable;

/**
 * HTTP requests with a size and time limit, only to one origin and without redirects (014 research
 * R6, R7; like the bank directory download of 007). Responses other than 200 count as unreachable;
 * a body above the limit is refused with {@link RejectionReason#TOO_LARGE}.
 */
public final class BoundedHttp {

  /** User agent without version or contact details. */
  static final String USER_AGENT = "VERA";

  private static final int OK = 200;

  private static final int HTTPS_PORT = 443;

  private static final int HTTP_PORT = 80;

  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);

  private final URI origin;

  private final HttpClient client;

  /**
   * A client for one origin.
   *
   * @param origin scheme, host and port that requests may go to
   */
  public BoundedHttp(URI origin) {
    this.origin = origin;
    this.client =
        HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(CONNECT_TIMEOUT)
            .proxy(ProxySelector.getDefault())
            .build();
  }

  /**
   * Fetches an address with GET.
   *
   * @param address the address on the origin
   * @param limit largest body in bytes
   * @param timeout longest time for the whole request
   * @return the body
   * @throws ReferenceRejectedException if refused, too large or unreachable
   */
  public byte[] get(URI address, int limit, Duration timeout) {
    return send(HttpRequest.newBuilder(address).GET(), address, limit, timeout);
  }

  /**
   * Sends a form with POST.
   *
   * @param address the address on the origin
   * @param headers further headers, for example the access token; never logged
   * @param form the form, already encoded
   * @param limit largest body in bytes
   * @param timeout longest time for the whole request
   * @return the body
   * @throws ReferenceRejectedException if refused, too large or unreachable
   */
  public byte[] post(
      URI address, Map<String, String> headers, String form, int limit, Duration timeout) {
    HttpRequest.Builder builder =
        HttpRequest.newBuilder(address)
            .POST(HttpRequest.BodyPublishers.ofString(form))
            .header("Content-Type", "application/x-www-form-urlencoded");
    headers.forEach(builder::header);
    return send(builder, address, limit, timeout);
  }

  /**
   * Whether an address is on an origin: same scheme, host and port, no user information.
   *
   * @param address the address
   * @param origin the origin
   * @return {@code true} if it is
   */
  public static boolean sameOrigin(URI address, URI origin) {
    return address.isAbsolute()
        && address.getRawUserInfo() == null
        && address.getHost() != null
        && lower(address.getScheme()).equals(lower(origin.getScheme()))
        && lower(address.getHost()).equals(lower(origin.getHost()))
        && port(address) == port(origin);
  }

  /**
   * Sends a request.
   *
   * @param builder the prepared request
   * @param address the address
   * @param limit largest body
   * @param timeout longest time
   * @return the body
   */
  private byte[] send(HttpRequest.Builder builder, URI address, int limit, Duration timeout) {
    if (!sameOrigin(address, origin)) {
      throw new ReferenceRejectedException(RejectionReason.PAGE_CHANGED, "foreign address");
    }
    HttpRequest request = builder.timeout(timeout).header("User-Agent", USER_AGENT).build();
    CompletableFuture<HttpResponse<byte[]>> response =
        client.sendAsync(request, info -> subscriber(info, limit));
    try {
      return response.get(timeout.toMillis(), TimeUnit.MILLISECONDS).body();
    } catch (TimeoutException e) {
      response.cancel(true);
      throw new ReferenceRejectedException(e);
    } catch (InterruptedException e) {
      response.cancel(true);
      Thread.currentThread().interrupt();
      throw new ReferenceRejectedException(e);
    } catch (ExecutionException e) {
      Throwable cause = e.getCause();
      while (cause != null && !(cause instanceof ReferenceRejectedException)) {
        cause = cause.getCause();
      }
      if (cause instanceof ReferenceRejectedException rejected) {
        throw rejected;
      }
      throw new ReferenceRejectedException(e);
    }
  }

  /**
   * The body reader: refuses other status codes and too large bodies early.
   *
   * @param info status and headers
   * @param limit largest body
   * @return the reader
   */
  private static BodySubscriber<byte[]> subscriber(HttpResponse.ResponseInfo info, int limit) {
    if (info.statusCode() != OK) {
      return new LimitedBody(limit, new ReferenceRejectedException(null));
    }
    OptionalLong length = info.headers().firstValueAsLong("Content-Length");
    if (length.isPresent() && length.getAsLong() > limit) {
      return new LimitedBody(
          limit, new ReferenceRejectedException(RejectionReason.TOO_LARGE, null));
    }
    return new LimitedBody(limit, null);
  }

  /**
   * The port of an address.
   *
   * @param address the address
   * @return the port, the default of the scheme if none is given
   */
  private static int port(URI address) {
    if (address.getPort() != -1) {
      return address.getPort();
    }
    return "https".equalsIgnoreCase(address.getScheme()) ? HTTPS_PORT : HTTP_PORT;
  }

  /**
   * Lower case.
   *
   * @param text the text, or {@code null}
   * @return the text in lower case, empty for {@code null}
   */
  private static String lower(@Nullable String text) {
    return text == null ? "" : text.toLowerCase(Locale.ROOT);
  }

  /** Collects a body up to a limit. */
  private static final class LimitedBody implements BodySubscriber<byte[]> {

    private final int limit;
    private final @Nullable ReferenceRejectedException refusal;
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final CompletableFuture<byte[]> body = new CompletableFuture<>();
    private Flow.@Nullable Subscription subscription;

    /**
     * A collector.
     *
     * @param limit largest body
     * @param refusal the refusal to give instead of a body, or {@code null}
     */
    LimitedBody(int limit, @Nullable ReferenceRejectedException refusal) {
      this.limit = limit;
      this.refusal = refusal;
    }

    @Override
    public CompletionStage<byte[]> getBody() {
      return body;
    }

    @Override
    public void onSubscribe(Flow.Subscription newSubscription) {
      this.subscription = newSubscription;
      if (refusal != null) {
        newSubscription.cancel();
        body.completeExceptionally(refusal);
        return;
      }
      newSubscription.request(1);
    }

    @Override
    public void onNext(List<ByteBuffer> items) {
      if (body.isDone()) {
        return;
      }
      for (ByteBuffer item : items) {
        if (bytes.size() + item.remaining() > limit) {
          Flow.Subscription current = subscription;
          if (current != null) {
            current.cancel();
          }
          body.completeExceptionally(
              new ReferenceRejectedException(RejectionReason.TOO_LARGE, null));
          return;
        }
        byte[] chunk = new byte[item.remaining()];
        item.get(chunk);
        bytes.write(chunk, 0, chunk.length);
      }
      Flow.Subscription current = subscription;
      if (current != null) {
        current.request(1);
      }
    }

    @Override
    public void onError(Throwable throwable) {
      body.completeExceptionally(throwable);
    }

    @Override
    public void onComplete() {
      body.complete(bytes.toByteArray());
    }
  }
}
