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
- Màu nhấn: xanh dương `#2563eb`, token `--primary` ở `frontend/index.html`
- Dark mode: không

## Người dùng dặn
- Chatbot của người dùng ngoài admin không có quyền thêm, sửa, xóa

## Màn đã dựng
- Duyệt đề xuất (admin): văn bản bên trái, đề xuất bên phải; admin tự thêm, chỉnh mọi trường, xóa; đề xuất đã duyệt đưa vào bản nháp khung
- Tổng quan (chuyên viên): hai kiểu xem "Việc cần làm" và "Theo lĩnh vực", người dùng tự chọn
- Khung năng lực: phiên bản và mốc điểm ở trên, mỗi lĩnh vực một thẻ, hai cột. Admin chọn phiên bản và sửa bản nháp ngay trên bố cục đó: thêm, sửa, xóa lĩnh vực, tiêu chí, mốc điểm. Mỗi nhóm đối tượng một khung riêng, chọn bằng ô “Nhóm” ở đầu màn
- Tổng quan (admin): Cần xử lý, phân bố mức và điểm theo lĩnh vực, danh sách chuyên viên (chỉ xem)
- Văn bản (admin): khung tải tệp, danh sách văn bản và trạng thái đọc (đang ẩn khỏi menu)
- Nội dung chatbot (admin): Hỏi đáp chung ở trên; dưới là tiêu chí theo lĩnh vực, mở từng dòng để nhập Mô tả và Cách nâng điểm, lưu là dùng ngay. Trên cùng là Câu chưa trả lời được, không kèm tên
- Khung chat: hội thoại được lưu; dưới mỗi câu trả lời của Gemini có Hữu ích / Chưa đúng
- Cài đặt chatbot (admin): bật/tắt, model Gemini, số câu mỗi người mỗi ngày; một nút Lưu
