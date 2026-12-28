-- Invoices and payments now live in the database of the billing service. Old invoices are not moved.
DROP SCHEMA billing CASCADE;
