-- Nhóm đối tượng: mỗi nhóm một khung riêng, có phiên bản và bản nháp riêng.
CREATE TABLE staff_group (
    id     bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name   text    NOT NULL,
    active boolean NOT NULL DEFAULT true
);
CREATE UNIQUE INDEX staff_group_name ON staff_group (lower(name)) WHERE active;
INSERT INTO staff_group (name) VALUES ('Hành chính chung'); -- id 1: nhóm mặc định, không ẩn được

ALTER TABLE app_user ADD COLUMN group_id bigint NOT NULL DEFAULT 1 REFERENCES staff_group;
ALTER TABLE proposal ADD COLUMN group_id bigint NOT NULL DEFAULT 1 REFERENCES staff_group;
ALTER TABLE framework_version ADD COLUMN group_id bigint NOT NULL DEFAULT 1 REFERENCES staff_group;
ALTER TABLE framework_version DROP CONSTRAINT framework_version_label_key;
ALTER TABLE framework_version ADD UNIQUE (group_id, label);
DROP INDEX one_draft;
CREATE UNIQUE INDEX one_draft ON framework_version (group_id) WHERE published_at IS NULL;

-- Mã nhận diện tiêu chí, giữ qua các phiên bản và giữa các nhóm: điểm đi theo mã này khi chuyển nhóm.
ALTER TABLE criterion ADD COLUMN skill_key text NOT NULL DEFAULT gen_random_uuid()::text;
WITH RECURSIVE line AS (
    SELECT id, skill_key FROM criterion WHERE origin_id IS NULL
    UNION ALL
    SELECT c.id, line.skill_key FROM criterion c JOIN line ON c.origin_id = line.id)
UPDATE criterion SET skill_key = line.skill_key FROM line WHERE criterion.id = line.id;

-- Điểm thật khi bị hạ vì nhóm mới có mức tối đa thấp hơn; chuyển về thì lấy lại đủ. Trống: bằng points.
ALTER TABLE score ADD COLUMN earned int;
