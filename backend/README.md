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

## Đăng nhập bằng Google (tùy chọn)

Tạo OAuth client loại Web application với redirect URI `http://localhost:8080/login/oauth2/code/google`,
tải tệp JSON về (để ngoài dự án), rồi tạo `backend/config/application.yml` (Git bỏ qua):

```yaml
app:
  google:
    client-file: C:/duong-dan/client_secret.json
  dev-google:           # chỉ có tác dụng ở profile dev
    username: thao
    email: ban@example.com
```

Chỉ email đã gắn với một tài khoản mới vào được. Quản trị viên gắn email khi tạo tài khoản.

## Chatbot Gemini (tùy chọn)

Lưu khóa API vào một tệp ngoài dự án (chỉ chứa khóa), rồi thêm vào `backend/config/application.yml`:

```yaml
app:
  gemini:
    key-file: C:/duong-dan/geminiapikey.txt
```

Không có khóa, hoặc gọi Gemini lỗi, thì khung chat trả lời theo luật có sẵn. Câu trả lời kèm phần màn hình cần mở và câu hỏi gợi ý; máy chủ bỏ phần cần mở nếu không có thật trong khung của người hỏi. Khi có khóa, máy chủ gửi cho Google câu hỏi,
khung năng lực, điểm và việc cần làm của người hỏi, cùng nội dung quản trị nhập ở màn Nội dung chatbot
(không gửi tên, email). Chatbot không có công cụ nào
để sửa dữ liệu.

## Test

Cần Docker đang chạy (test tự dựng database riêng):

```powershell
mvn test
```

Lịch sử hỏi đáp được giữ 180 ngày rồi tự xóa (biến `CHAT_KEEP_DAYS`, 0 là giữ mãi).

## Giao diện, CSS và test trên GitHub

CSS dựng sẵn vào `frontend/app.css` (nguồn là `frontend/styles.css`). Sửa giao diện, kể cả chỉ thêm class
trong tệp `.js`, thì chạy ở thư mục gốc (cần Node) rồi commit cả `app.css`:

```powershell
npm ci
npm run css
```

`npm test` kiểm cách xếp mức ở giao diện. GitHub Actions chạy cả test Java, test này và kiểm `app.css`
có khớp nguồn ở mỗi lần đẩy lên; lỗi không chặn việc deploy.

Phiên đăng nhập lưu trong database (30 phút không dùng thì hết). Nâng phiên bản lớn của Spring Security
thì nên xóa bảng `spring_session` bằng một migration, vì phiên cũ có thể không đọc lại được.

## Chạy không có dữ liệu mẫu

Đặt `DB_PASSWORD` và `APP_ADMIN_PASSWORD`, không bật profile `dev`. Lần chạy đầu tạo tài khoản
quản trị. Đưa lên máy chủ thật thì xem mục Đưa lên mạng.

## API

| Đường dẫn | Ai gọi được | Việc |
| --- | --- | --- |
| `POST /api/login`, `POST /api/logout` | mọi người | đăng nhập, đăng xuất (cần header `X-XSRF-TOKEN`) |
| `GET /api/me` | đã đăng nhập | tên và vai trò |
| `GET /api/framework` | đã đăng nhập | khung đang ban hành |
| `GET /api/overview` | đã đăng nhập | điểm và việc cần làm của chính người gọi |
| `POST /api/chat` | đã đăng nhập | hỏi chatbot về điểm của chính mình |
| `GET /api/chat`, `POST /api/chat/new` | đã đăng nhập | cuộc trò chuyện đang dở của mình; mở cuộc mới |
| `PUT /api/chat/{id}/rating` | đã đăng nhập | đánh giá câu trả lời của mình |
| `GET /api/admin/chat/unanswered` | ADMIN | câu chưa trả lời được, không kèm tên |
| `GET, PUT /api/admin/chat/settings` | ADMIN | bật/tắt chatbot, model, số câu mỗi người mỗi ngày (mặc định 30) |
| `GET /api/admin/knowledge` | ADMIN | mô tả, cách nâng điểm, hỏi đáp chung |
| `PUT /api/admin/knowledge/criteria/{key}` | ADMIN | lưu mô tả, cách nâng điểm của một tiêu chí |
| `POST, PUT, DELETE /api/admin/knowledge/faqs` | ADMIN | thêm, sửa, xóa câu hỏi đáp (tối đa 50) |
| `GET /api/admin/overview`, `/api/admin/staff/{id}` | ADMIN | số liệu chung và điểm từng chuyên viên |
| `GET /api/admin/versions`, `/versions/{id}` | ADMIN | các phiên bản khung |
| `POST`, `PUT`, `DELETE /api/admin/draft`; `GET /draft/review`; `POST /draft/publish` | ADMIN | sửa và ban hành khung |
| `GET`, `POST`, `PUT`, `DELETE /api/admin/proposals`; `POST /{id}/status`, `/apply` | ADMIN | đề xuất sửa khung, đưa vào bản nháp |
| `GET /api/admin/users`, `POST /api/admin/users` | quản trị | danh sách, tạo tài khoản |
| `PUT /api/admin/users/{id}/password`, `.../active` | quản trị | đặt lại mật khẩu; khóa, mở khóa |
| `PUT /api/me/password` | đã đăng nhập | tự đổi mật khẩu |
| `PUT /api/tasks/{id}/evidence` | đã đăng nhập | nộp link minh chứng cho việc của mình |
| `GET /api/admin/evidence` | quản trị | minh chứng chờ duyệt |
| `PUT /api/admin/staff/{id}/scores/{criterionId}` | quản trị | chấm điểm (`points: null` là chưa đánh giá) |
| `POST /api/admin/staff/{id}/tasks`, `DELETE /api/admin/tasks/{id}` | quản trị | giao việc, hủy việc |
| `POST /api/admin/tasks/{id}/approve`, `.../return` | quản trị | duyệt (cộng điểm) hoặc trả lại minh chứng |

Đăng nhập sai 5 lần thì tên đăng nhập đó bị chặn 15 phút (đếm trong bộ nhớ, khởi động lại là xóa). Khóa tài khoản hoặc đổi mật khẩu thì các phiên đang mở hết hiệu lực. Mật khẩu đặt trên màn hình cần ít nhất 10 ký tự.

## Nhóm đối tượng

Mỗi nhóm có khung, bản nháp và phiên bản riêng. Các API `overview`, `versions`, `draft` và `/api/framework` nhận `?group=<mã>` (bỏ trống: nhóm mặc định, riêng `/api/framework` là nhóm của người gọi).

- `GET /api/groups`: ai đăng nhập cũng xem được.
- `POST /api/admin/groups` `{name, copyFrom}`, `PUT /api/admin/groups/{id}` `{name}`, `DELETE /api/admin/groups/{id}` (ẩn, chỉ khi không còn chuyên viên).
- `PUT /api/admin/staff/{id}/group?group=<mã>`: chuyển nhóm. Điểm và việc đang mở ở tiêu chí chung (cùng gốc hoặc trùng tên) được mang theo.

Đề xuất không theo `?group=`: mỗi đề xuất mang danh sách nhóm áp dụng (`groups`) và chỉ tiêu chí bằng `key`. `POST /api/admin/proposals/apply?group=<mã>` đưa vào bản nháp một nhóm, bỏ `group` thì mọi nhóm; một đề xuất không áp được thì không nhóm nào đổi.

## Đưa lên mạng

`Dockerfile` ở gốc repo đóng gói máy chủ cùng giao diện, nghe cổng `PORT` (mặc định 3000). Cần một PostgreSQL và các biến:

| Biến | Giá trị |
| --- | --- |
| `DATABASE_URL` | `postgres://user:pass@host:port/db`, nhiều nhà cung cấp tự cấp biến này khi thêm database |
| `DB_URL` | `jdbc:postgresql://<host>:<port>/<database>`, chỉ cần khi không có `DATABASE_URL` |
| `DB_USER`, `DB_PASSWORD` | tài khoản database, đi cùng `DB_URL` |
| `APP_ADMIN_USERNAME`, `APP_ADMIN_PASSWORD` | quản trị viên đầu tiên, chỉ tạo khi database trống |
| `GEMINI_API_KEY` | tùy chọn; không có thì chatbot trả lời theo luật có sẵn |

Không đặt profile `dev` trên mạng: profile này tạo tài khoản mẫu có mật khẩu nằm trong repo.
