package com.example.app.quiz;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Pravila {@link QuestionRequest} koja ovise o tipu pitanja. Svaka greška veže se uz svoje polje
 * ("type", "answers", "correctAnswer", "textAnswer", "difficulty"), kao da je riječ o običnoj anotaciji na tom polju.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidQuestion.Validator.class)
public @interface ValidQuestion {

    String message() default "Neispravno pitanje";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidQuestion, QuestionRequest> {

        static final String UNKNOWN_TYPE = "Nepoznat tip pitanja";
        static final String UNKNOWN_DIFFICULTY = "Odaberi osnovnu školu, srednju školu ili fakultet";
        static final String ANSWERS_REQUIRED = "Ponuđeni odgovori su obavezni";
        static final String FOUR_ANSWERS = "Pitanje mora imati točno četiri ponuđena odgovora";
        static final String MARK_CORRECT = "Označi točan odgovor";
        static final String TEXT_ANSWER_REQUIRED = "Upiši točan odgovor";
        static final String TEXT_ANSWER_LETTERS = "Točan odgovor mora sadržavati barem jedno slovo ili broj";

        @Override
        public boolean isValid(QuestionRequest r, ConstraintValidatorContext ctx) {
            if (r == null) return true;
            ctx.disableDefaultConstraintViolation();
            if (r.type() != null && !r.isText() && !Question.CHOICE.equals(r.type())) {
                return fail(ctx, "type", UNKNOWN_TYPE);
            }
            boolean difficultyOk = r.difficulty() == null || Question.DIFFICULTIES.contains(r.difficulty())
                    || fail(ctx, "difficulty", UNKNOWN_DIFFICULTY);
            boolean typeOk = r.isText() ? validText(r, ctx) : validChoice(r, ctx);
            return difficultyOk && typeOk;
        }

        private static boolean validChoice(QuestionRequest r, ConstraintValidatorContext ctx) {
            boolean ok = true;
            if (r.answers() == null) ok = fail(ctx, "answers", ANSWERS_REQUIRED);
            else if (r.answers().size() != 4) ok = fail(ctx, "answers", FOUR_ANSWERS);
            Integer correct = r.correctAnswer();
            if (correct == null || correct < 0 || correct > 3) ok = fail(ctx, "correctAnswer", MARK_CORRECT);
            return ok;
        }

        private static boolean validText(QuestionRequest r, ConstraintValidatorContext ctx) {
            String answer = r.textAnswer();
            if (answer == null || answer.isBlank()) return fail(ctx, "textAnswer", TEXT_ANSWER_REQUIRED);
            if (!TextAnswers.hasLetterOrDigit(answer)) return fail(ctx, "textAnswer", TEXT_ANSWER_LETTERS);
            return true;
        }

        private static boolean fail(ConstraintValidatorContext ctx, String field, String message) {
            ctx.buildConstraintViolationWithTemplate(message).addPropertyNode(field).addConstraintViolation();
            return false;
        }
    }
}
