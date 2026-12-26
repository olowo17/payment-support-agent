-- The support agent's own database, with a user that can't read the payment tables
CREATE USER support WITH PASSWORD 'local-only';
CREATE DATABASE support OWNER support;
