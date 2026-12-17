package de.vera.next.reference.internal;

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

/** A local HTTP server standing in for the LfL and Destatis; tests never reach the internet. */
final class LocalServer implements AutoCloseable {

  /**
   * An answer.
   *
   * @param status the status
   * @param body the body as ISO-8859-1 text, so any bytes fit
   */
  record Answer(int status, String body) {}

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
          exchange.getRequestBody().readAllBytes();
          Answer answer = answers.get(exchange.getRequestURI().getPath());
          if (answer == null) {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
            return;
          }
          byte[] body = answer.body().getBytes(StandardCharsets.ISO_8859_1);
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
   * Answers a path.
   *
   * @param path the path
   * @param status the status
   * @param body the body
   */
  void serve(String path, int status, byte[] body) {
    answers.put(path, new Answer(status, new String(body, StandardCharsets.ISO_8859_1)));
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
