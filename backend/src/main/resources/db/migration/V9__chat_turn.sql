-- Mỗi dòng là một lượt hỏi đáp của chuyên viên.
CREATE TABLE chat_turn (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    bigint NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    question   text NOT NULL,
    answer     text NOT NULL,
    view       text,    -- chỗ trên màn hình mà câu trả lời nói tới
    area       text,
    answered   boolean NOT NULL,          -- false: dữ liệu chưa có thông tin để trả lời
    helpful    boolean,                   -- người hỏi đánh giá; NULL là chưa đánh giá
    closed     boolean NOT NULL DEFAULT false, -- đã bấm Cuộc trò chuyện mới, không hiện lại cho người hỏi
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX chat_turn_user ON chat_turn (user_id, id);
