-- Email được phép đăng nhập bằng Google. Trống: tài khoản chỉ dùng mật khẩu.
ALTER TABLE app_user ADD COLUMN email text UNIQUE CHECK (email = lower(email));
