-- 로그를 묶어서 저장하도록 ID를 100개씩 미리 받는다 (LogEntity.ID_BATCH_SIZE와 같아야 한다)
ALTER SEQUENCE log_id_seq INCREMENT BY 100;
