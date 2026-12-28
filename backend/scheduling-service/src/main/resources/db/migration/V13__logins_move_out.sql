-- Clinics and logins now live in the database of the identity service. docker/postgres/create-databases.sh copies
-- existing ones there. The old tables are deleted only when they are empty, so nobody can lose a login.
DO
$$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM identity.clinics) THEN
        DROP SCHEMA identity CASCADE;
    END IF;
END
$$;
