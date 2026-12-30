-- Một đề xuất áp dụng được cho nhiều nhóm; tiêu chí được chỉ bằng skill_key vì mỗi nhóm có dòng criterion riêng.
CREATE TABLE proposal_group (
    proposal_id        bigint NOT NULL REFERENCES proposal ON DELETE CASCADE,
    group_id           bigint NOT NULL REFERENCES staff_group,
    applied_version_id bigint REFERENCES framework_version, -- bản nháp hoặc bản đã ban hành của nhóm đã nhận đề xuất
    PRIMARY KEY (proposal_id, group_id)
);
INSERT INTO proposal_group (proposal_id, group_id, applied_version_id) SELECT id, group_id, applied_version_id FROM proposal;

ALTER TABLE proposal ADD COLUMN skill_key text;
UPDATE proposal p SET skill_key = c.skill_key FROM criterion c WHERE c.id = p.criterion_id;
-- Đã đưa vào bản nháp hay chưa giờ tính theo từng nhóm ở proposal_group.
UPDATE proposal SET status = 'APPROVED' WHERE status = 'APPLIED';
ALTER TABLE proposal DROP COLUMN criterion_id, DROP COLUMN group_id, DROP COLUMN applied_version_id;
