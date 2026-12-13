-- V7__question_categories.sql
-- Kategorije pitanja (T-16): naziv jedinstven bez obzira na velika i mala slova,
-- početne kategorije i svako pitanje mora imati kategoriju.

CREATE UNIQUE INDEX uq_category_name_lower ON category (lower(name));

-- Početne kategorije (organizator ih može preimenovati, obrisati ili dodati nove).
INSERT INTO category (name) VALUES
    ('Opće znanje'),
    ('Povijest'),
    ('Geografija'),
    ('Sport'),
    ('Glazba'),
    ('Film i TV')
ON CONFLICT DO NOTHING;

-- Pitanja dodana prije ove migracije (bez kategorije) dobivaju "Opće znanje".
UPDATE question
SET category_id = (SELECT id FROM category WHERE lower(name) = lower('Opće znanje'))
WHERE category_id IS NULL;

-- Od sada je kategorija obavezna (u V4 je bila neobavezna).
ALTER TABLE question ALTER COLUMN category_id SET NOT NULL;
