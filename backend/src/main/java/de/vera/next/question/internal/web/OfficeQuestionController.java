package de.vera.next.question.internal.web;

import de.vera.next.question.internal.OfficeQuestions;
import de.vera.next.question.internal.QuestionStatus;
import de.vera.next.question.internal.QuestionView;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of all questions (050 contracts/api.md), only for the roles of the office. Only
 * translates between HTTP and {@link OfficeQuestions}, which checks role, values, state and limits.
 */
@RestController
@ConditionalOnWebApplication
@RequestMapping(path = "/api/office/questions", produces = MediaType.APPLICATION_JSON_VALUE)
class OfficeQuestionController {

  private final OfficeQuestions questions;

  /**
   * Creates the controller.
   *
   * @param questions all questions
   */
  OfficeQuestionController(OfficeQuestions questions) {
    this.questions = questions;
  }

  /**
   * Operation {@code listOfficeQuestions}.
   *
   * @param status which questions
   * @param page the page, starting at 0
   * @return the page
   */
  @GetMapping
  QuestionView.Page<QuestionView.Office> listOfficeQuestions(
      @RequestParam(defaultValue = "WAITING") QuestionStatus status,
      @RequestParam(defaultValue = "0") int page) {
    return questions.list(status, page);
  }

  /**
   * Operation {@code countWaitingQuestions}: the number in the menu.
   *
   * @return the number of waiting questions
   */
  @GetMapping("/count")
  Count countWaitingQuestions() {
    return new Count(questions.countWaiting());
  }

  /**
   * Operation {@code getOfficeQuestion}.
   *
   * @param questionId the question
   * @return question, phone number and entries
   */
  @GetMapping("/{questionId}")
  QuestionView.OfficeDetails getOfficeQuestion(@PathVariable String questionId) {
    return questions.open(questionId);
  }

  /**
   * Operation {@code answerQuestion}.
   *
   * @param questionId the question
   * @param body the answer
   * @return the question with the answer
   */
  @PostMapping(path = "/{questionId}/entries", consumes = MediaType.APPLICATION_JSON_VALUE)
  QuestionView.OfficeDetails answerQuestion(
      @PathVariable String questionId, @Valid @RequestBody QuestionBodies.NewEntry body) {
    return questions.answer(questionId, body.text(), body.seenEntries());
  }

  /**
   * Operation {@code closeOfficeQuestion}.
   *
   * @param questionId the question
   * @param body what the person saw
   * @return the closed question
   */
  @PostMapping(path = "/{questionId}/completion", consumes = MediaType.APPLICATION_JSON_VALUE)
  QuestionView.OfficeDetails closeOfficeQuestion(
      @PathVariable String questionId, @RequestBody QuestionBodies.Closing body) {
    return questions.close(questionId, body.seenEntries());
  }

  /**
   * Answer of {@code countWaitingQuestions} (contracts/openapi.yaml: WaitingQuestionCount).
   *
   * @param waiting the number of waiting questions
   */
  record Count(long waiting) {}
}
