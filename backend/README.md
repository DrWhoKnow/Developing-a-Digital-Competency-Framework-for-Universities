# Backend

Java 21, Spring Boot, PostgreSQL. Máy chủ phục vụ luôn giao diện trong `../frontend/`.

## Chạy trên máy lập trình

Mở Docker Desktop, rồi trong thư mục `backend/`:

```powershell
docker compose up -d
```

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Mở http://localhost:8080. Profile `dev` tạo dữ liệu mẫu khi database trống, gồm ba tài khoản
`admin` (quản trị), `thao` (chuyên viên, 72 điểm), `moi` (chuyên viên, chưa có điểm).
Mật khẩu thử nằm trong `src/main/resources/application-dev.yml`.

## Test

Cần Docker đang chạy (test tự dựng database riêng):

```powershell
mvn test
```

## Chạy không có dữ liệu mẫu

Đặt `DB_PASSWORD` và `APP_ADMIN_PASSWORD`, không bật profile `dev`. Lần chạy đầu tạo tài khoản
quản trị. Chưa đủ để đưa lên máy chủ thật: còn thiếu HTTPS (kèm cookie `Secure`) và giới hạn số lần
đăng nhập sai.

## API

| Đường dẫn | Ai gọi được | Việc |
| --- | --- | --- |
| `POST /api/login`, `POST /api/logout` | mọi người | đăng nhập, đăng xuất (cần header `X-XSRF-TOKEN`) |
| `GET /api/me` | đã đăng nhập | tên và vai trò |
| `GET /api/framework` | đã đăng nhập | khung đang ban hành |
| `GET /api/overview` | đã đăng nhập | điểm và việc cần làm của chính người gọi |
| `POST /api/admin/users` | quản trị | tạo tài khoản |
