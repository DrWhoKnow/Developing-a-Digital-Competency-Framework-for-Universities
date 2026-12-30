-- Cài đặt chatbot: đúng một dòng.
CREATE TABLE chat_setting (
    id          boolean PRIMARY KEY DEFAULT true CHECK (id),
    enabled     boolean NOT NULL DEFAULT true,
    model       text,                                     -- NULL: dùng model mặc định trong cấu hình
    daily_limit int NOT NULL DEFAULT 30 CHECK (daily_limit BETWEEN 1 AND 500)
);
INSERT INTO chat_setting DEFAULT VALUES;

-- Số câu mỗi người đã gửi cho mô hình trong ngày.
CREATE TABLE chat_usage (
    user_id bigint NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    day     date NOT NULL,
    used    int NOT NULL,
    PRIMARY KEY (user_id, day)
);
