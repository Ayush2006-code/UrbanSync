-- =====================================================================
-- UrbanSync — init_all.sql
-- Runs steps 1 to 5 in order with a single password prompt.
--
-- Run it FROM THE PROJECT ROOT folder (the folder containing pom.xml),
-- because the SOURCE paths below are relative to your current folder:
--
--   mysql -u root -p urbansync < database/init_all.sql
--
-- For a production database, use init_production.sql instead
-- (it does not create the demo accounts).
-- =====================================================================

SOURCE database/01_schema.sql;
SOURCE database/02_indexes.sql;
SOURCE database/03_seed_data.sql;
SOURCE database/04_demo_users.sql;
SOURCE database/05_verification.sql;
