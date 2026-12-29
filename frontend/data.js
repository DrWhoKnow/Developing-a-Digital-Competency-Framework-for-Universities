// ===== DỮ LIỆU =====
// Khung, điểm và việc cần làm lấy từ máy chủ (api.js). Đề xuất và văn bản gốc còn là dữ liệu MẪU.
const sum = (list) => list.reduce((a, b) => a + b, 0);
const AREAS = [], LEVELS = [], TODO = [];
let SCORE = 0;
const KIND = { add: ["Thêm", "plus", "bg-(--success-bg) text-(--success)"], edit: ["Sửa", "pencil", "bg-(--warning-bg) text-(--warning)"], del: ["Xóa", "minus", "bg-(--error-bg) text-(--error-strong)"] };
const PROPS = [
  { id: 1, k: "add", area: "at", name: "Dùng công cụ AI an toàn khi soạn thảo văn bản", from: 0, to: 4, ref: "Điều 5, khoản 1", q: "Chuyên viên không đưa dữ liệu cá nhân, tài liệu mật vào công cụ trí tuệ nhân tạo khi soạn thảo văn bản.", s: "ok" },
  { id: 2, k: "add", area: "at", name: "Xác thực hai lớp cho tài khoản công vụ", from: 0, to: 3, ref: "Điều 5, khoản 2", q: "Tài khoản công vụ phải bật xác thực hai lớp.", warn: "Có thể trùng với “Bảo vệ thiết bị”", s: "wait" },
  { id: 3, k: "edit", area: "nv", name: "Ký số và xử lý hồ sơ điện tử", from: 5, to: 7, ref: "Điều 6, khoản 1", q: "Toàn bộ văn bản đi được ký số và xử lý trên hệ thống quản lý văn bản.", s: "wait" },
  { id: 4, k: "edit", area: "nv", name: "Phân tích số liệu hành chính", from: 5, to: 5, ref: "Điều 6, khoản 2", q: "Báo cáo định kỳ phải kèm bảng số liệu và biểu đồ trực quan.", note: "Chỉ sửa mô tả, giữ nguyên điểm", s: "wait" },
  { id: 5, k: "del", area: "at", name: "Bảo vệ môi trường khi dùng thiết bị", from: 5, to: 0, ref: "Điều 7, khoản 1", q: "Nội dung về tiết kiệm điện và xử lý thiết bị cũ thực hiện theo quy chế quản lý tài sản.", s: "wait" },
  { id: 6, k: "add", area: "tt", name: "Tham gia tập huấn chuyển đổi số hằng năm", from: 0, to: 2, ref: "", q: "", warn: "Không tìm thấy đoạn căn cứ trong văn bản", s: "wait" },
];
const DOC = [
  ["Điều 5. An toàn thông tin", [["1. ", 1], ["2. ", 2], ["3. Đơn vị phụ trách công nghệ thông tin hỗ trợ kiểm tra thiết bị sáu tháng một lần."]]],
  ["Điều 6. Xử lý công việc trên môi trường số", [["1. ", 3], ["2. ", 4], ["3. Thời gian phản hồi hồ sơ điện tử không quá hai ngày làm việc."]]],
  ["Điều 7. Nội dung chuyển sang văn bản khác", [["1. ", 5], ["2. Các nội dung còn lại giữ nguyên hiệu lực."]]],
];
