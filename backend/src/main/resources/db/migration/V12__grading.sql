-- Chưa đánh giá = không có dòng trong score; 0 điểm = có dòng với points = 0.
-- Điểm có từ trước không rõ ai chấm, nên hai cột để trống được.
ALTER TABLE score ADD COLUMN scored_by bigint REFERENCES app_user;
ALTER TABLE score ADD COLUMN scored_at timestamptz;

ALTER TABLE task ADD COLUMN assigned_by bigint REFERENCES app_user;
ALTER TABLE task ADD COLUMN assigned_at timestamptz;
ALTER TABLE task ADD COLUMN evidence_url text;
ALTER TABLE task ADD COLUMN submitted_at timestamptz;
ALTER TABLE task ADD COLUMN reviewed_by bigint REFERENCES app_user;
ALTER TABLE task ADD COLUMN reviewed_at timestamptz;
ALTER TABLE task ADD COLUMN review_note text;
