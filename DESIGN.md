# Thiết kế giao diện

Skill evon:ui-ux đọc file này trước khi dựng. Sửa tay được; file trái với code thì code thắng.

## Sản phẩm
- Sản phẩm: khung năng lực số cho chuyên viên hành chính tại đại học, thang 100 điểm
- Người dùng: chuyên viên hành chính (xem điểm, việc cần làm) và quản trị (duyệt đề xuất)

## Giao diện
- Bộ mặt: Soft (P13): điều hướng sidebar, vùng chứa classic, bề mặt nổi (P7), font Be Vietnam Pro
- Sắc: Tinted (P17), chỉ ở ô icon lĩnh vực, một nhóm một sắc trên mọi màn:
  - cat-2 xanh ngọc: Thiết bị và phần mềm, Thông tin và dữ liệu
  - cat-3 tím: Giao tiếp và hợp tác, Sáng tạo nội dung số
  - cat-4 hồng tím: An toàn, Giải quyết vấn đề, Nghiệp vụ hành chính
- Màu nhấn: xanh dương `#2563eb`, token `--primary` ở `prototype/index.html`
- Dark mode: không

## Người dùng dặn
- Chatbot của người dùng ngoài admin không có quyền thêm, sửa, xóa

## Màn đã dựng
- Duyệt đề xuất (admin): văn bản gốc bên trái, danh sách đề xuất bên phải
- Tổng quan (chuyên viên): hai kiểu xem "Việc cần làm" và "Theo lĩnh vực", người dùng tự chọn
- Văn bản (admin): khung tải tệp, danh sách văn bản và trạng thái đọc
- Cài đặt chatbot (admin): chatbot đang dùng cho từng việc, kết nối khóa API
