ALTER TABLE collector ADD COLUMN token TEXT;
UPDATE collector SET token = replace(gen_random_uuid()::text || gen_random_uuid()::text, '-', '');
ALTER TABLE collector ALTER COLUMN token SET NOT NULL;
ALTER TABLE collector ADD UNIQUE (token);

DELETE FROM token WHERE kind <> 'READ';
ALTER TABLE token DROP COLUMN kind;
