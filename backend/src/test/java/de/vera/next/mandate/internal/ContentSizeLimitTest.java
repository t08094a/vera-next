package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.vera.next.protection.DataProtector;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Fixed technical limit of the size of a mandate (024, Jochen 2026-12-23): a document of MongoDB
 * holds at most 16 MB, and a version stores content and summary together; a larger mandate is
 * refused with a field error instead of a technical failure.
 */
class ContentSizeLimitTest {

  private static final BigDecimal ZERO = new BigDecimal("0.00");

  private final DataProtector protector = mock(DataProtector.class);
  private final ContentProtection protection = new ContentProtection(protector);
  private final WrappedDataKey key = mock(WrappedDataKey.class);

  /**
   * Content with a public remark of the given length.
   *
   * @param length characters of the remark
   * @return the stored content
   */
  private static StoredContent content(int length) {
    MandateContent.InsuredSums sums =
        new MandateContent.InsuredSums(ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO);
    MandateContent content =
        new MandateContent(
            new MandateContent.Policyholder(null, null, "Erika Testhof", null),
            new MandateContent.Address("Musterweg", "1", "80331", "München"),
            false,
            null,
            LocalDate.of(2026, 1, 1),
            null,
            "x".repeat(length),
            null,
            null,
            sums,
            List.of(),
            List.of());
    return new StoredContent(content, new TotalSums(ZERO, ZERO));
  }

  /** Up to the limit the content is encrypted as before. */
  @Test
  @DisplayName("bis zur Grenze wird verschlüsselt")
  void belowLimit() {
    when(protector.encrypt(any(), any(), any())).thenReturn(new byte[] {1});

    assertThat(protection.encrypt(content(1000), key, "M".repeat(22))).containsExactly(1);
  }

  /** Above 7 MB the content is refused before encryption; nothing is stored. */
  @Test
  @DisplayName("über 7 MB: 422 an positions mit CONTENT_TOO_LARGE, keine Verschlüsselung")
  void aboveLimit() {
    StoredContent large = content(ContentProtection.MAX_CONTENT_BYTES + 1);

    assertThatThrownBy(() -> protection.encrypt(large, key, "M".repeat(22)))
        .isInstanceOfSatisfying(
            ValidationFailedException.class,
            e ->
                assertThat(e.errors())
                    .containsExactly(new FieldError("positions", "CONTENT_TOO_LARGE")));
    assertThatThrownBy(() -> protection.encryptVersion(large, key, "M".repeat(22), 2))
        .isInstanceOf(ValidationFailedException.class);
    verify(protector, never()).encrypt(any(), any(), any());
  }
}
