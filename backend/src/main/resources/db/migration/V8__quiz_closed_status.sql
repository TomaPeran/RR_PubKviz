-- V8__quiz_closed_status.sql
-- Novi status kviza "closed" (Zatvoren): organizator ga nije pokrenuo do 30 minuta nakon zakazanog početka.
-- quiz_status_check je ime koje je PostgreSQL dao CHECK ograničenju stupca status iz V2.

ALTER TABLE quiz DROP CONSTRAINT quiz_status_check;
ALTER TABLE quiz ADD CONSTRAINT quiz_status_check
    CHECK (status IN ('open', 'in_progress', 'finished', 'cancelled', 'closed'));
