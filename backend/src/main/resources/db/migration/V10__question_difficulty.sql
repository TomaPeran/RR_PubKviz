-- V10__question_difficulty.sql
-- Težina pitanja: osnovna škola, srednja škola ili fakultet.
-- Stupac smije biti prazan, pa postojeća pitanja ostaju kakva jesu dok im organizator ne odabere težinu.

ALTER TABLE question
    ADD COLUMN difficulty VARCHAR(20)
        CONSTRAINT chk_question_difficulty CHECK (difficulty IN ('elementary', 'high_school', 'university'));
