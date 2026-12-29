package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.LetterReference.MediaType;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Checks an uploaded scan or photo, for letters (030 FR-012) and signed documents (044 FR-005): a
 * PDF stays unchanged, an image is rewritten without metadata. The declared type is not trusted.
 */
@Component
class UploadedFileCheck {

  private final UploadSlots slots;

  /**
   * Creates the check.
   *
   * @param slots limit of files checked at the same time
   */
  UploadedFileCheck(UploadSlots slots) {
    this.slots = slots;
  }

  /**
   * Checks a file as soon as a slot is free.
   *
   * @param upload the bytes
   * @param field the field named in an error
   * @return the file to store
   * @throws ValidationFailedException the field with {@code SIZE}, {@code FORMAT}, {@code
   *     UNREADABLE}, {@code DIMENSIONS}, {@code PAGES}, {@code PASSWORD} or {@code ACTIVE_CONTENT}
   */
  ScannedFile check(byte[] upload, String field) {
    try {
      return slots.run(() -> checked(upload));
    } catch (LetterRejectedException rejected) {
      throw rejected(field, rejected.code());
    } catch (PhotoProcessing.PhotoRejectedException rejected) {
      throw rejected(field, rejected.code());
    }
  }

  /**
   * Checks a PDF or rewrites an image.
   *
   * @param upload the bytes
   * @return the file to store
   */
  private static ScannedFile checked(byte[] upload) {
    if (upload.length == 0 || upload.length > LetterReference.MAX_BYTES) {
      throw new LetterRejectedException("SIZE");
    }
    if (PdfLetterCheck.looksLikePdf(upload)) {
      PdfLetterCheck.require(upload);
      return new ScannedFile(MediaType.PDF, upload);
    }
    byte[] image = PhotoProcessing.letter(upload);
    if (image.length > LetterReference.MAX_BYTES) {
      throw new LetterRejectedException("SIZE");
    }
    return new ScannedFile(MediaType.JPEG, image);
  }

  /**
   * The answer for a rejected file.
   *
   * @param field the field
   * @param code the reason
   * @return the exception
   */
  private static ValidationFailedException rejected(String field, String code) {
    return new ValidationFailedException(List.of(new FieldError(field, code)));
  }
}
