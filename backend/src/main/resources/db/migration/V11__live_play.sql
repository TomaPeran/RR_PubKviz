-- V11__live_play.sql
-- Igranje s mobitela: timovi se pridružuju QR kodom, a odgovore šalju s mobitela.

-- Kod za pridruživanje (u QR kodu); nastaje kad ga organizator prvi put zatraži.
ALTER TABLE quiz ADD COLUMN join_code VARCHAR(16);
CREATE UNIQUE INDEX uq_quiz_join_code ON quiz (join_code);

-- Koje je pitanje trenutno na prezentaciji (redni broj) i je li točan odgovor otkriven.
-- NULL dok organizator ne prikaže prvo pitanje.
ALTER TABLE quiz ADD COLUMN current_position BIGINT;
ALTER TABLE quiz ADD COLUMN answer_revealed BOOLEAN NOT NULL DEFAULT FALSE;

-- ---------------------------------------------------------------
-- TEAM_ANSWER: odgovor tima na pitanje, poslan s mobitela
-- ---------------------------------------------------------------
CREATE TABLE team_answer (
    id               BIGSERIAL    PRIMARY KEY,
    registration_id  BIGINT       NOT NULL REFERENCES team_registration (id) ON DELETE CASCADE,
    question_id      BIGINT       NOT NULL REFERENCES question (id) ON DELETE CASCADE,
    choice           SMALLINT     CHECK (choice BETWEEN 0 AND 3),     -- pitanje s ponuđenim odgovorima
    text_answer      VARCHAR(100),                                   -- pitanje s upisom
    correct          BOOLEAN      NOT NULL,
    answered_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_team_answer UNIQUE (registration_id, question_id),
    CONSTRAINT chk_team_answer_one CHECK ((choice IS NULL) <> (text_answer IS NULL))
);

CREATE INDEX idx_team_answer_question ON team_answer (question_id);
