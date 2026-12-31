package de.vera.next.question.internal;

import static java.nio.charset.StandardCharsets.UTF_8;

import de.vera.next.protection.DataProtectionException;
import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import java.util.ArrayList;
import java.util.List;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Encrypts subject and texts of the questions (050 FR-017, plan T-Q5). Each ciphertext is bound to
 * its question, its field and its place in the list, so none can be moved.
 */
@Component
class QuestionTexts {

  private static final Logger LOG = LoggerFactory.getLogger(QuestionTexts.class);

  private static final String SUBJECT = QuestionStore.COLLECTION + ".subject";
  private static final String ENTRY = QuestionStore.COLLECTION + ".entries";

  private final DataProtector protector;

  /**
   * Creates the component.
   *
   * @param protector encryption of the protection module
   */
  QuestionTexts(DataProtector protector) {
    this.protector = protector;
  }

  /**
   * Creates the data key of a question.
   *
   * @return the wrapped key
   */
  WrappedDataKey newKey() {
    return protector.newDataKey();
  }

  /**
   * Encrypts a subject.
   *
   * @param subject the subject
   * @param key the data key of the question
   * @param id the question
   * @return the ciphertext
   */
  Binary encryptSubject(String subject, WrappedDataKey key, String id) {
    return encrypt(subject, key, new ProtectionContext(SUBJECT, id));
  }

  /**
   * Encrypts the text of an entry.
   *
   * @param text the text
   * @param key the data key of the question
   * @param id the question
   * @param index its place in the list, starting at 0
   * @return the ciphertext
   */
  Binary encryptEntry(String text, WrappedDataKey key, String id, int index) {
    return encrypt(text, key, entryContext(id, index));
  }

  /**
   * Reads a subject.
   *
   * @param question the question
   * @return the subject, or {@code null} if it cannot be decrypted
   */
  @Nullable String subject(Question question) {
    return readable(question, question.subject(), new ProtectionContext(SUBJECT, question.id()));
  }

  /**
   * Reads the text of an entry.
   *
   * @param question the question
   * @param index the place of the entry
   * @return the text, or {@code null} if it cannot be decrypted
   */
  @Nullable String entry(Question question, int index) {
    return readable(
        question, question.entries().get(index).text(), entryContext(question.id(), index));
  }

  /**
   * Encrypts a question with a new data key and checks that its texts stay the same.
   *
   * @param question the question
   * @return the question under the new key
   * @throws DataProtectionException if a text cannot be read
   */
  Question reencrypted(Question question) {
    WrappedDataKey key = newKey();
    List<Binary> texts = new ArrayList<>();
    for (int i = 0; i < question.entries().size(); i++) {
      ProtectionContext context = entryContext(question.id(), i);
      texts.add(moved(question.entries().get(i).text(), question.dataKey(), key, context));
    }
    ProtectionContext context = new ProtectionContext(SUBJECT, question.id());
    return question.encryptedWith(
        key, moved(question.subject(), question.dataKey(), key, context), texts);
  }

  /**
   * Encrypts a ciphertext with another key.
   *
   * @param stored the ciphertext
   * @param from its data key
   * @param to the new data key
   * @param context what it is bound to
   * @return the new ciphertext
   */
  private Binary moved(
      Binary stored, WrappedDataKey from, WrappedDataKey to, ProtectionContext context) {
    String text = decrypt(stored, from, context);
    Binary moved = encrypt(text, to, context);
    if (!decrypt(moved, to, context).equals(text)) {
      throw new IllegalStateException("Text differs after re-encryption");
    }
    return moved;
  }

  /**
   * Decrypts a text of a question for its readers; damage is logged by ID and hides only this text.
   *
   * @param question the question
   * @param stored the ciphertext
   * @param context what it is bound to
   * @return the text, or {@code null}
   */
  private @Nullable String readable(Question question, Binary stored, ProtectionContext context) {
    try {
      return decrypt(stored, question.dataKey(), context);
    } catch (DataProtectionException unreadable) {
      LOG.error("question_unreadable questionId={}", question.id());
      return null;
    }
  }

  /**
   * Encrypts a text.
   *
   * @param text the text
   * @param key the data key
   * @param context what it is bound to
   * @return the ciphertext
   */
  private Binary encrypt(String text, WrappedDataKey key, ProtectionContext context) {
    return new Binary(protector.encrypt(text.getBytes(UTF_8), key, context));
  }

  /**
   * Decrypts a text.
   *
   * @param stored the ciphertext
   * @param key the data key
   * @param context what it is bound to
   * @return the text
   * @throws DataProtectionException if key, context or ciphertext do not match
   */
  private String decrypt(Binary stored, WrappedDataKey key, ProtectionContext context) {
    return new String(protector.decrypt(stored.getData(), key, context), UTF_8);
  }

  /**
   * What the text of an entry is bound to.
   *
   * @param id the question
   * @param index the place of the entry
   * @return the context
   */
  private static ProtectionContext entryContext(String id, int index) {
    return new ProtectionContext(ENTRY, id + "/" + index);
  }
}
