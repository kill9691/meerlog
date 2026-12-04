CREATE OR REPLACE PROCEDURE drop_log_partitions_before(oldest_kept DATE)
LANGUAGE plpgsql AS $$
DECLARE
    partition_name TEXT;
BEGIN
    FOR partition_name IN
        SELECT child.relname
        FROM pg_inherits
        JOIN pg_class child ON child.oid = pg_inherits.inhrelid
        WHERE pg_inherits.inhparent = 'log'::regclass
          AND child.relname::text COLLATE "C" < 'log_' || to_char(oldest_kept, 'YYYYMMDD')
    LOOP
        EXECUTE format('DROP TABLE IF EXISTS %I', partition_name);
    END LOOP;
END $$;
