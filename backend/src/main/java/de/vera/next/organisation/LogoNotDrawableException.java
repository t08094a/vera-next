package de.vera.next.organisation;

/**
 * A logo that passed the checks but cannot be drawn into the insurance certificate (022 FR-010).
 * When an administrator checks a logo it is refused as unreadable; when a version is closed the
 * document is created without the logo.
 */
public final class LogoNotDrawableException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception without the content of the logo.
   *
   * @param cause the failure of the drawing
   */
  public LogoNotDrawableException(Throwable cause) {
    super("logo not drawable: " + cause.getClass().getSimpleName(), cause);
  }

  /** Creates the exception when the drawing gave no result. */
  public LogoNotDrawableException() {
    super("logo not drawable");
  }
}
