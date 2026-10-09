-- =====================================================================
-- UrbanSync — init_production.sql
-- Schema + city master data WITHOUT demo accounts or demo complaints.
-- After running it, create your first ADMIN account as described in
-- database/README.md ("Creating real accounts").
--
--   mysql -h <host> -P <port> -u <admin-user> -p urbansync < database/init_production.sql
-- =====================================================================

SOURCE database/01_schema.sql;
SOURCE database/02_indexes.sql;
SOURCE database/03_seed_data.sql;
