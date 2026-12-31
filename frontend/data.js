// ===== DỮ LIỆU =====
// Khung, điểm và việc cần làm lấy từ máy chủ (api.js). Đề xuất cũng tải từ máy chủ.
const sum = (list) => list.reduce((a, b) => a + b, 0);
const AREAS = [], LEVELS = [], TODO = [];
let SCORE = 0;
const KIND = { add: ["Thêm", "plus", "bg-(--success-bg) text-(--success)"], edit: ["Sửa", "pencil", "bg-(--warning-bg) text-(--warning)"], del: ["Xóa", "minus", "bg-(--error-bg) text-(--error-strong)"] };
const PROPS = []; // đề xuất, tải từ máy chủ (review.js)
