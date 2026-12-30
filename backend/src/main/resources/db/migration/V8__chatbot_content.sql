-- Nội dung quản trị nhập cho chatbot. Gắn theo skill_key nên dùng chung cho mọi nhóm và phiên bản có tiêu chí đó,
-- sửa là có tác dụng ngay, không cần ban hành khung mới.
CREATE TABLE criterion_note (
    skill_key   text PRIMARY KEY,
    description text NOT NULL,
    guidance    text NOT NULL -- cách nâng điểm
);
CREATE TABLE faq (
    id       bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    question text NOT NULL,
    answer   text NOT NULL
);
