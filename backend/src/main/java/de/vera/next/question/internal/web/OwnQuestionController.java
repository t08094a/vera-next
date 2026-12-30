package de.vera.next.question.internal.web;

import de.vera.next.question.internal.OwnQuestions;
import de.vera.next.question.internal.QuestionView;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the own questions (050 contracts/api.md), only for trusted persons. Only translates
 * between HTTP and {@link OwnQuestions}, which checks role, values, state and limits.
 */
@RestController
@ConditionalOnWebApplication
@RequestMapping(path = "/api/questions", produces = MediaType.APPLICATION_JSON_VALUE)
class OwnQuestionController {

  private final OwnQuestions questions;

  /**
   * Creates the controller.
   *
   * @param questions the own questions
   */
  OwnQuestionController(OwnQuestions questions) {
    this.questions = questions;
  }

  /**
   * Operation {@code listQuestions}.
   *
   * @param page the page, starting at 0
   * @return the page
   */
  @GetMapping
  QuestionView.Page<QuestionView> listQuestions(@RequestParam(defaultValue = "0") int page) {
    return questions.list(page);
  }

  /**
   * Operation {@code askQuestion}.
   *
   * @param body the question
   * @return the stored question
   */
  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  QuestionView.Details askQuestion(@Valid @RequestBody QuestionBodies.NewQuestion body) {
    return questions.ask(body.subject(), body.text(), body.mandateId());
  }

  /**
   * Operation {@code countUnreadQuestions}.
   *
   * @return the number of questions with news
   */
  @GetMapping("/count")
  Count countUnreadQuestions() {
    return new Count(questions.countUnread());
  }

  /**
   * Operation {@code getQuestion}; opening marks it as read.
   *
   * @param questionId the question
   * @return question and entries
   */
  @GetMapping("/{questionId}")
  QuestionView.Details getQuestion(@PathVariable String questionId) {
    return questions.open(questionId);
  }

  /**
   * Operation {@code replyToQuestion}.
   *
   * @param questionId the question
   * @param body the entry
   * @return the question with the new entry
   */
  @PostMapping(path = "/{questionId}/entries", consumes = MediaType.APPLICATION_JSON_VALUE)
  QuestionView.Details replyToQuestion(
      @PathVariable String questionId, @Valid @RequestBody QuestionBodies.NewEntry body) {
    return questions.reply(questionId, body.text(), body.seenEntries());
  }

  /**
   * Operation {@code closeQuestion}.
   *
   * @param questionId the question
   * @param body what the person saw
   * @return the closed question
   */
  @PostMapping(path = "/{questionId}/completion", consumes = MediaType.APPLICATION_JSON_VALUE)
  QuestionView.Details closeQuestion(
      @PathVariable String questionId, @RequestBody QuestionBodies.Closing body) {
    return questions.close(questionId, body.seenEntries());
  }

  /**
   * Answer of {@code countUnreadQuestions} (contracts/openapi.yaml: UnreadQuestionCount).
   *
   * @param unread the number of questions with news
   */
  record Count(long unread) {}
}
