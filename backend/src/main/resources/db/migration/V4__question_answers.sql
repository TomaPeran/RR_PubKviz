-- V4__question_answers.sql
-- Pitanja s četiri ponuđena odgovora, od kojih je točno jedan točan.

-- Kategorija se zasad ne bira pri dodavanju pitanja.
ALTER TABLE question ALTER COLUMN category_id DROP NOT NULL;

-- Točan odgovor sada je oznaka na jednom od ponuđenih odgovora (answer_option.correct).
ALTER TABLE question DROP COLUMN correct_answer;

-- ---------------------------------------------------------------
-- ANSWER_OPTION
-- ---------------------------------------------------------------
CREATE TABLE answer_option (
    id           BIGSERIAL    PRIMARY KEY,
    question_id  BIGINT       NOT NULL REFERENCES question (id) ON DELETE CASCADE,
    text         VARCHAR(500) NOT NULL,
    position     SMALLINT     NOT NULL CHECK (position BETWEEN 1 AND 4),
    correct      BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_answer_option_position UNIQUE (question_id, position)
);

-- Najviše jedan točan odgovor po pitanju.
CREATE UNIQUE INDEX uq_answer_option_correct ON answer_option (question_id) WHERE correct;
