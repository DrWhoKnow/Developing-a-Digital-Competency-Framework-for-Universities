// ===== DỮ LIỆU MẪU (giả), thay bằng API khi làm backend =====
const AREAS = [
  { id: "tb", name: "Thiết bị và phần mềm", icon: "monitor", group: "base", items: [["Vận hành thiết bị số", 5, 5], ["Sử dụng phần mềm văn phòng", 4, 5]] },
  { id: "tt", name: "Thông tin và dữ liệu", icon: "database", group: "base", items: [["Tìm kiếm và lọc thông tin", 5, 5], ["Đánh giá độ tin cậy của nguồn", 3, 5], ["Quản lý dữ liệu, hồ sơ số", 4, 5]] },
  { id: "gt", name: "Giao tiếp và hợp tác", icon: "messages-square", group: "create", items: [["Trao đổi qua nền tảng số", 5, 5], ["Hợp tác trực tuyến", 4, 5], ["Ứng xử và danh tính số", 3, 5]] },
  { id: "nd", name: "Sáng tạo nội dung số", icon: "pen-line", group: "create", items: [["Soạn thảo văn bản, bảng tính, trình chiếu", 5, 6], ["Biên tập và tích hợp nội dung", 3, 5], ["Bản quyền và giấy phép", 1, 4]] },
  { id: "at", name: "An toàn", icon: "shield-check", group: "apply", items: [["Bảo vệ thiết bị", 5, 5], ["Bảo vệ dữ liệu cá nhân và quyền riêng tư", 2, 6], ["Bảo vệ sức khỏe khi làm việc số", 3, 4], ["Bảo vệ môi trường khi dùng thiết bị", 3, 5]] },
  { id: "vd", name: "Giải quyết vấn đề", icon: "lightbulb", group: "apply", items: [["Xử lý sự cố kỹ thuật", 3, 4], ["Chọn công cụ số phù hợp", 2, 3], ["Tư duy tính toán", 2, 3]] },
  { id: "nv", name: "Nghiệp vụ hành chính", icon: "briefcase", group: "apply", items: [["Phần mềm quản lý văn bản", 5, 5], ["Ký số và xử lý hồ sơ điện tử", 2, 5], ["Phân tích số liệu hành chính", 3, 5]] },
];
const sum = (list) => list.reduce((a, b) => a + b, 0);
for (const a of AREAS) { a.got = sum(a.items.map((i) => i[1])); a.max = sum(a.items.map((i) => i[2])); }
const SCORE = sum(AREAS.map((a) => a.got));
const LEVELS = [[0, 50, "Chưa đạt"], [50, 65, "Đạt"], [65, 80, "Khá"], [80, 90, "Tốt"], [90, 100, "Xuất sắc"]];
const TODO = [
  { t: "Bảo vệ dữ liệu cá nhân và quyền riêng tư", d: "Nộp chứng nhận tập huấn an toàn thông tin", p: 4, a: "An toàn", s: "late", st: "Quá hạn 20/12" },
  { t: "Bản quyền và giấy phép", d: "Làm bài kiểm tra ngắn 15 câu", p: 3, a: "Sáng tạo nội dung số", s: "todo", st: "Chưa nộp" },
  { t: "Ký số và xử lý hồ sơ điện tử", d: "Hai hồ sơ đã ký số trong quý IV", p: 3, a: "Nghiệp vụ hành chính", s: "wait", st: "Chờ xác nhận" },
];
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
