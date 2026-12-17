-- V9__text_questions.sql
-- Novi tip pitanja: natjecatelj sam upisuje odgovor umjesto da bira jedan od četiri ponuđena.
--   choice → četiri ponuđena odgovora u answer_option (kao do sada)
--   text   → točan odgovor u question.text_answer, bez redaka u answer_option

ALTER TABLE question
    ADD COLUMN type VARCHAR(20) NOT NULL DEFAULT 'choice'
        CONSTRAINT chk_question_type CHECK (type IN ('choice', 'text'));

ALTER TABLE question ADD COLUMN text_answer VARCHAR(100);

-- Upisni odgovor ima točno pitanje s upisom, i nijedno drugo.
ALTER TABLE question
    ADD CONSTRAINT chk_question_text_answer CHECK ((type = 'text') = (text_answer IS NOT NULL));
