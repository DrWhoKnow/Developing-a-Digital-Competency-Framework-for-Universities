-- Đề xuất sửa khung: từ AI hoặc do quản trị tự nhập.
CREATE TABLE proposal (
    id                 bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kind               text NOT NULL CHECK (kind IN ('ADD', 'EDIT', 'DELETE')),
    area_code          text,                              -- lĩnh vực đích (ADD, EDIT)
    criterion_id       bigint REFERENCES criterion,       -- tiêu chí đang áp dụng (EDIT, DELETE)
    name               text,
    points             int CHECK (points BETWEEN 1 AND 100),
    ref                text NOT NULL DEFAULT '',
    quote              text NOT NULL DEFAULT '',
    note               text NOT NULL DEFAULT '',          -- cảnh báo của AI
    source             text NOT NULL CHECK (source IN ('AI', 'ADMIN')),
    status             text NOT NULL CHECK (status IN ('WAITING', 'APPROVED', 'REJECTED', 'APPLIED')),
    applied_version_id bigint REFERENCES framework_version
);
