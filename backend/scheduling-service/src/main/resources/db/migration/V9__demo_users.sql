-- Demo users can be entered with one click when the demo is on, and nobody can change their login.
ALTER TABLE identity.users ADD COLUMN demo BOOLEAN NOT NULL DEFAULT FALSE;
