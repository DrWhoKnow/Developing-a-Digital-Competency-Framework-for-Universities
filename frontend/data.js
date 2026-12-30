// ===== DỮ LIỆU =====
// Khung, điểm và việc cần làm lấy từ máy chủ (api.js). Đề xuất và văn bản gốc còn là dữ liệu MẪU.
const sum = (list) => list.reduce((a, b) => a + b, 0);
const AREAS = [], LEVELS = [], TODO = [];
let SCORE = 0;
const KIND = { add: ["Thêm", "plus", "bg-(--success-bg) text-(--success)"], edit: ["Sửa", "pencil", "bg-(--warning-bg) text-(--warning)"], del: ["Xóa", "minus", "bg-(--error-bg) text-(--error-strong)"] };
const PROPS = []; // đề xuất, tải từ máy chủ (review.js)
// Văn bản MẪU: [đầu dòng, điều khoản, đoạn trích]
const DOC = [
  ["Điều 5. An toàn thông tin", [["1. ", "Điều 5, khoản 1", "Chuyên viên không đưa dữ liệu cá nhân, tài liệu mật vào công cụ trí tuệ nhân tạo khi soạn thảo văn bản."], ["2. ", "Điều 5, khoản 2", "Tài khoản công vụ phải bật xác thực hai lớp."], ["3. Đơn vị phụ trách công nghệ thông tin hỗ trợ kiểm tra thiết bị sáu tháng một lần."]]],
  ["Điều 6. Xử lý công việc trên môi trường số", [["1. ", "Điều 6, khoản 1", "Toàn bộ văn bản đi được ký số và xử lý trên hệ thống quản lý văn bản."], ["2. ", "Điều 6, khoản 2", "Báo cáo định kỳ phải kèm bảng số liệu và biểu đồ trực quan."], ["3. Thời gian phản hồi hồ sơ điện tử không quá hai ngày làm việc."]]],
  ["Điều 7. Nội dung chuyển sang văn bản khác", [["1. ", "Điều 7, khoản 1", "Nội dung về tiết kiệm điện và xử lý thiết bị cũ thực hiện theo quy chế quản lý tài sản."], ["2. Các nội dung còn lại giữ nguyên hiệu lực."]]],
];
