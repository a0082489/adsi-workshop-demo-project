CREATE TABLE memo_change_history (
    id UUID PRIMARY KEY,
    attendance_record_id UUID NOT NULL REFERENCES attendance_records(id),
    field VARCHAR(20) NOT NULL CHECK (field IN ('CLOCK_IN_MEMO', 'CLOCK_OUT_MEMO')),
    previous_value VARCHAR(100),
    changed_by UUID NOT NULL REFERENCES employees(id),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_memo_change_history_record ON memo_change_history(attendance_record_id);
CREATE INDEX idx_memo_change_history_changed_by ON memo_change_history(changed_by);
