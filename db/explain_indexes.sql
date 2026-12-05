\set ON_ERROR_STOP on

-- Запускать через psql на тестовой базе после seed_explain.sql.
SET lock_timeout = '10s';

-- Берём подрядчика из назначенной работы и тендер, связанный с этой работой.
SELECT project.id AS project_id, contractor.id AS contractor_id, tender.id AS tender_id,
       project.name AS project_name, work.name AS work_name,
       contractor.company_name AS contractor_name, tender.name AS tender_name
FROM s466402.c_repair_projects AS project
JOIN s466402.c_repair_works AS work ON work.project_id = project.id
JOIN s466402.c_contractors AS contractor ON contractor.id = work.contractor_id
JOIN s466402.c_tender_works AS tender_work ON tender_work.work_id = work.id
JOIN s466402.c_tenders AS tender ON tender.id = tender_work.tender_id
WHERE project.name = 'Восстановление оконного проёма по акту ОП-0001'
  AND work.work_code = 'ОР-010'
  AND work.status = 'ASSIGNED'
  AND tender.project_id = project.id \gset

\echo 'Проект' :project_id :project_name
\echo 'Работа' :work_name
\echo 'Подрядчик' :contractor_id :contractor_name
\echo 'Тендер' :tender_id :tender_name

-- Внутренний SELECT функции ready_repair_works.
PREPARE explain_ready_works(bigint, bigint) AS
SELECT work.*
FROM s466402.c_repair_works AS work
WHERE work.contractor_id = $1
  AND work.project_id = $2
  AND work.status = 'ASSIGNED'
  AND NOT EXISTS (
      SELECT 1
      FROM s466402.c_work_dependencies AS dependency
      JOIN s466402.c_repair_works AS predecessor ON predecessor.id = dependency.predecessor_id
      WHERE dependency.successor_id = work.id
        AND predecessor.status <> 'ACCEPTED'
  );

-- Внутренний SELECT функции tender_bids.
PREPARE explain_tender_bids(bigint) AS
SELECT bid.id, contractor.company_name, bid.price, bid.duration_days,
       bid.start_date, bid.warranty_months
FROM s466402.c_bids AS bid
JOIN s466402.c_contractors AS contractor ON contractor.id = bid.contractor_id
WHERE bid.tender_id = $1
ORDER BY bid.price;

\echo 'ready_repair_works — без индекса'
BEGIN;
DROP INDEX s466402.c_repair_works_ready_idx;
EXPLAIN (ANALYZE, BUFFERS) EXECUTE explain_ready_works(:contractor_id, :project_id);
ROLLBACK;

\echo 'ready_repair_works — с индексом'
EXPLAIN (ANALYZE, BUFFERS) EXECUTE explain_ready_works(:contractor_id, :project_id);

\echo 'tender_bids — без индекса'
BEGIN;
DROP INDEX s466402.c_bids_tender_price_idx;
EXPLAIN (ANALYZE, BUFFERS) EXECUTE explain_tender_bids(:tender_id);
ROLLBACK;

\echo 'tender_bids — с индексом'
EXPLAIN (ANALYZE, BUFFERS) EXECUTE explain_tender_bids(:tender_id);

DEALLOCATE explain_ready_works;
DEALLOCATE explain_tender_bids;
