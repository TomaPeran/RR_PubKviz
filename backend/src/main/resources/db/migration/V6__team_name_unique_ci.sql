-- V6__team_name_unique_ci.sql
-- Naziv tima jedinstven bez obzira na velika i mala slova ("Kvizaši" i "kvizaši" su isti tim).
-- UNIQUE (name) iz V2 ostaje; ovaj indeks je stroži.
CREATE UNIQUE INDEX uq_team_name_lower ON team (lower(name));
