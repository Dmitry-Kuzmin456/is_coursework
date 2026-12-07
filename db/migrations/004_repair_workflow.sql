\set ON_ERROR_STOP on

BEGIN;
SET LOCAL search_path TO s466402, pg_temp;

ALTER TABLE c_repair_projects
    ADD COLUMN requested_finish_on date;

CREATE TABLE c_work_type_rules (
    trigger_type_id bigint REFERENCES c_work_types,
    required_type_id bigint REFERENCES c_work_types,
    position text NOT NULL CHECK (position IN ('BEFORE', 'AFTER')),
    PRIMARY KEY (trigger_type_id, required_type_id),
    CHECK (trigger_type_id <> required_type_id)
);

CREATE INDEX c_work_type_rules_required_idx
    ON c_work_type_rules (required_type_id);

CREATE TABLE c_plan_approvals (
    project_id bigint REFERENCES c_repair_projects,
    version_no integer CHECK (version_no >= 1),
    expert_id bigint NOT NULL REFERENCES c_app_users,
    confirmed_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    administrator_id bigint REFERENCES c_app_users,
    approved_at timestamptz,
    PRIMARY KEY (project_id, version_no),
    CHECK (
        (administrator_id IS NULL AND approved_at IS NULL)
        OR (administrator_id IS NOT NULL AND approved_at IS NOT NULL AND approved_at >= confirmed_at)
    )
);

ALTER TABLE c_change_requests
    ADD COLUMN proposed_volume numeric(14,3),
    ADD COLUMN blocks_source_work boolean,
    ADD CONSTRAINT c_change_requests_positive_volume CHECK (
        proposed_volume IS NULL OR (proposed_volume > 0 AND proposed_volume <> 'NaN')
    ),
    ADD CONSTRAINT c_change_requests_source_work_id_id_key UNIQUE (source_work_id, id);

CREATE TABLE c_change_request_evidence (
    source_work_id bigint NOT NULL,
    request_id bigint NOT NULL,
    evidence_id bigint NOT NULL,
    PRIMARY KEY (request_id, evidence_id),
    FOREIGN KEY (source_work_id, request_id)
        REFERENCES c_change_requests (source_work_id, id) ON DELETE CASCADE,
    FOREIGN KEY (source_work_id, evidence_id)
        REFERENCES c_work_evidence (work_id, id)
);

CREATE INDEX c_change_request_evidence_file_idx
    ON c_change_request_evidence (source_work_id, evidence_id);

COMMIT;
