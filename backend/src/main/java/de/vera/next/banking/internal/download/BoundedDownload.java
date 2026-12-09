package de.vera.next.banking.internal.download;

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
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.jspecify.annotations.Nullable;

/**
 * Fetches a page or file from exactly one origin with hard limits (007 FR-013, research R12, plan
 * T-B11, T-B12): only GET, no redirects, no cookies, no identification of the instance beyond
 * {@code User-Agent: VERA}, a size limit that stops the transfer as soon as it is exceeded and a
 * time limit for the whole transfer. The system proxy settings are used.
 */
public final class BoundedDownload {

  /** User agent of every request; names neither instance nor version. */
  static final String USER_AGENT = "VERA";

  /** The only accepted status. */
  private static final int OK = 200;

  /** Time to connect. */
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);

  private final URI origin;
  private final HttpClient client;

  /**
   * Creates the download for one origin.
   *
   * @param origin the only allowed origin, for example {@code https://www.bundesbank.de}
   */
  public BoundedDownload(URI origin) {
    this.origin = origin;
    this.client =
        HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(CONNECT_TIMEOUT)
            .proxy(ProxySelector.getDefault())
            .build();
  }

  /**
   * Fetches an address.
   *
   * @param address the address; must have the allowed origin
   * @param limit most bytes accepted
   * @param timeout time for the whole transfer
   * @return the bytes
   * @throws DownloadRejectedException with {@code PAGE_CHANGED} for a foreign address, {@code
   *     TOO_LARGE} above the limit, {@code UNREACHABLE} for errors, other status than 200,
   *     redirects and timeouts
   */
  public byte[] fetch(URI address, int limit, Duration timeout) {
    if (!Origins.sameOrigin(address, origin)) {
      throw new DownloadRejectedException(RejectionReason.PAGE_CHANGED);
    }
    HttpRequest request =
        HttpRequest.newBuilder(address)
            .GET()
            .timeout(timeout)
            .header("User-Agent", USER_AGENT)
            .build();
    CompletableFuture<HttpResponse<byte[]>> response =
        client.sendAsync(request, info -> subscriber(info, limit));
    try {
      return response.get(timeout.toMillis(), TimeUnit.MILLISECONDS).body();
    } catch (TimeoutException e) {
      response.cancel(true);
      throw new DownloadRejectedException(RejectionReason.UNREACHABLE, e);
    } catch (InterruptedException e) {
      response.cancel(true);
      Thread.currentThread().interrupt();
      throw new DownloadRejectedException(RejectionReason.UNREACHABLE, e);
    } catch (ExecutionException e) {
      Throwable cause = e.getCause();
      while (cause != null && !(cause instanceof DownloadRejectedException)) {
        cause = cause.getCause();
      }
      if (cause instanceof DownloadRejectedException rejected) {
        throw rejected;
      }
      throw new DownloadRejectedException(RejectionReason.UNREACHABLE, e);
    }
  }

  /**
   * Chooses how the body is read: refused at once for a wrong status or a too large announced
   * length, otherwise collected up to the limit.
   *
   * @param info status and headers
   * @param limit most bytes
   * @return the subscriber
   */
  private static BodySubscriber<byte[]> subscriber(HttpResponse.ResponseInfo info, int limit) {
    if (info.statusCode() != OK) {
      return new LimitedBody(limit, new DownloadRejectedException(RejectionReason.UNREACHABLE));
    }
    OptionalLong length = info.headers().firstValueAsLong("Content-Length");
    if (length.isPresent() && length.getAsLong() > limit) {
      return new LimitedBody(limit, new DownloadRejectedException(RejectionReason.TOO_LARGE));
    }
    return new LimitedBody(limit, null);
  }

  /** Collects a body and stops the transfer as soon as it exceeds the limit. */
  private static final class LimitedBody implements BodySubscriber<byte[]> {

    private final int limit;
    private final @Nullable DownloadRejectedException refusal;
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final CompletableFuture<byte[]> body = new CompletableFuture<>();
    private Flow.@Nullable Subscription subscription;

    /**
     * Creates the subscriber.
     *
     * @param limit most bytes
     * @param refusal if set, the body is refused without reading
     */
    LimitedBody(int limit, @Nullable DownloadRejectedException refusal) {
      this.limit = limit;
      this.refusal = refusal;
    }

    @Override
    public CompletionStage<byte[]> getBody() {
      return body;
    }

    @Override
    public void onSubscribe(Flow.Subscription subscription) {
      this.subscription = subscription;
      if (refusal != null) {
        subscription.cancel();
        body.completeExceptionally(refusal);
        return;
      }
      subscription.request(1);
    }

    @Override
    public void onNext(List<ByteBuffer> items) {
      if (body.isDone()) {
        return;
      }
      for (ByteBuffer item : items) {
        if (bytes.size() + item.remaining() > limit) {
          cancel();
          body.completeExceptionally(new DownloadRejectedException(RejectionReason.TOO_LARGE));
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

    /** Stops the transfer. */
    private void cancel() {
      Flow.Subscription current = subscription;
      if (current != null) {
        current.cancel();
      }
    }
  }
}
