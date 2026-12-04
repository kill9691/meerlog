-- 로그 파티션(UTC 하루 단위) 생성과 삭제. JPA에는 파티션 기능이 없어 서버가 이 프로시저를 호출한다
CREATE PROCEDURE create_log_partition(day DATE)
LANGUAGE plpgsql AS $$
DECLARE
    partition_name TEXT := 'log_' || to_char(day, 'YYYYMMDD');
BEGIN
    IF to_regclass(partition_name) IS NOT NULL THEN
        RETURN;
    END IF;
    PERFORM pg_advisory_xact_lock(1);   -- 동시에 같은 파티션을 만들지 않도록 한 번에 하나씩
    EXECUTE format('CREATE TABLE IF NOT EXISTS %I PARTITION OF log FOR VALUES FROM (%L) TO (%L)',
                   partition_name,
                   to_char(day, 'YYYY-MM-DD') || ' 00:00:00+00',
                   to_char(day + 1, 'YYYY-MM-DD') || ' 00:00:00+00');
END $$;

CREATE PROCEDURE drop_log_partitions_before(oldest_kept DATE)
LANGUAGE plpgsql AS $$
DECLARE
    partition_name TEXT;
BEGIN
    FOR partition_name IN
        SELECT child.relname
        FROM pg_inherits
        JOIN pg_class child ON child.oid = pg_inherits.inhrelid
        WHERE pg_inherits.inhparent = 'log'::regclass
          AND to_date(child.relname::text, '"log_"YYYYMMDD') < oldest_kept
    LOOP
        EXECUTE format('DROP TABLE IF EXISTS %I', partition_name);
    END LOOP;
END $$;
