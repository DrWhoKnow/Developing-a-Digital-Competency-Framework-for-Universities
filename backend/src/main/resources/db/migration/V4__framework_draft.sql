-- Bản nháp là phiên bản chưa có published_at. Mỗi lúc chỉ có một bản nháp.
CREATE UNIQUE INDEX one_draft ON framework_version ((true)) WHERE published_at IS NULL;
-- Tăng sau mỗi lần lưu, để hai quản trị không ghi đè lên nhau.
ALTER TABLE framework_version ADD COLUMN revision int NOT NULL DEFAULT 0;
-- Tiêu chí tương ứng ở phiên bản liền trước. Trống: tiêu chí mới. Dùng để chuyển điểm khi ban hành.
ALTER TABLE criterion ADD COLUMN origin_id bigint REFERENCES criterion;
CREATE INDEX criterion_origin ON criterion (origin_id);
-- Điểm bị hạ vì mức tối đa giảm, cần người chấm xem lại.
ALTER TABLE score ADD COLUMN needs_review boolean NOT NULL DEFAULT false;
