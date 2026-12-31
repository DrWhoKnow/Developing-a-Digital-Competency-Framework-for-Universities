-- active = false: tài khoản bị khóa, không đăng nhập được và phiên đang mở bị cắt.
ALTER TABLE app_user ADD COLUMN active boolean NOT NULL DEFAULT true;
-- Tăng mỗi khi đổi mật khẩu: phiên đăng nhập tạo trước đó hết hiệu lực.
ALTER TABLE app_user ADD COLUMN session_version int NOT NULL DEFAULT 0;
