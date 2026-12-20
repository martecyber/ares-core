-- V12 used to seed admin@example.com with a published password. First-run setup now creates the
-- first administrator instead (see SetupService). Remove the seed only where it is still exactly
-- what V12 created: untouched password, no other user, no organization — i.e. a brand-new
-- database. Any instance that is in use keeps its accounts.
DO $$
DECLARE
    seeded_hash CONSTANT bytea :=
        '$2b$10$kG6oDoO6fzSelW.XGgDCEOev0YEffZoDPAOClO0LD6zeCpaWROdAa'::bytea;
BEGIN
    IF (SELECT count(*) FROM ares."user") = 1
       AND EXISTS (SELECT 1 FROM ares."user"
                   WHERE email = 'admin@example.com' AND password_hash = seeded_hash)
       AND NOT EXISTS (SELECT 1 FROM ares.organization)
    THEN
        DELETE FROM ares."user" WHERE email = 'admin@example.com';  -- user_role etc. cascade
    END IF;
END $$;
