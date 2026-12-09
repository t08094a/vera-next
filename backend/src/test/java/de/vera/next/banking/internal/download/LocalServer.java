package de.vera.next.banking.internal.download;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** A local HTTP server standing in for the Bundesbank; tests never reach the internet. */
final class LocalServer implements AutoCloseable {

  /**
   * What the server answers on a path.
   *
   * @param status the status
   * @param body the body as ISO-8859-1 text, so any bytes fit
   * @param headers further headers
   * @param delayMillis wait before answering
   */
  record Answer(int status, String body, Map<String, String> headers, long delayMillis) {

    /**
     * Returns the bytes of the body.
     *
     * @return the bytes
     */
    byte[] bytes() {
      return body.getBytes(StandardCharsets.ISO_8859_1);
    }
  }

  private final HttpServer server;
  private final Map<String, Answer> answers = new ConcurrentHashMap<>();
  private final List<Map<String, List<String>>> requests = new CopyOnWriteArrayList<>();

  /** Starts the server on a free port of the loopback address. */
  LocalServer() {
    try {
      server =
          HttpServer.create(
              new InetSocketAddress(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), 0), 0);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    server.createContext(
        "/",
        exchange -> {
          requests.add(Map.copyOf(exchange.getRequestHeaders()));
          Answer answer = answers.get(exchange.getRequestURI().getPath());
          if (answer == null) {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
            return;
          }
          answer.headers().forEach((k, v) -> exchange.getResponseHeaders().add(k, v));
          try {
            Thread.sleep(answer.delayMillis());
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          }
          byte[] body = answer.bytes();
          exchange.sendResponseHeaders(answer.status(), body.length == 0 ? -1 : body.length);
          try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
          } catch (IOException e) {
            // client went away
          }
        });
    server.start();
  }

  /**
   * Returns the origin of the server.
   *
   * @return for example {@code http://127.0.0.1:12345}
   */
  URI origin() {
    return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
  }

  /**
   * Returns an address on the server.
   *
   * @param path the path
   * @return the address
   */
  URI at(String path) {
    return URI.create(origin() + path);
  }

  /**
   * Answers a path with 200.
   *
   * @param path the path
   * @param body the body
   */
  void serve(String path, byte[] body) {
    answers.put(path, new Answer(200, new String(body, StandardCharsets.ISO_8859_1), Map.of(), 0));
  }

  /**
   * Answers a path in a special way.
   *
   * @param path the path
   * @param answer the answer
   */
  void serve(String path, Answer answer) {
    answers.put(path, answer);
  }

  /**
   * Returns the headers of all requests so far.
   *
   * @return the headers per request
   */
  List<Map<String, List<String>>> requests() {
    return requests;
  }

  @Override
  public void close() {
    server.stop(0);
  }
}
