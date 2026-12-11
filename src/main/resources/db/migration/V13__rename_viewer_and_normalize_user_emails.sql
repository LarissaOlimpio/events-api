DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM users GROUP BY lower(btrim(email)) HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'Cannot normalize user emails: multiple users collide after trimming and lowercasing';
    END IF;
END $$;

ALTER TABLE users DROP CONSTRAINT IF EXISTS users_email_key;
UPDATE users SET email = lower(btrim(email));
UPDATE users SET role = 'CUSTOMER' WHERE role = 'CUSTOMER';
CREATE UNIQUE INDEX users_email_lower_unique ON users (lower(email));
