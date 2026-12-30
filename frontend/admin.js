// ===== MÀN VĂN BẢN (dữ liệu giả, đang ẩn) VÀ CÀI ĐẶT CHATBOT (admin) =====
const DOCS = [
  { id: 1, name: "Quy định chuyển đổi số hành chính", meta: "Số 00/QĐ-MẪU · 8 trang · tải lên 28/12/2026", st: "review" },
  { id: 2, name: "Hướng dẫn bảo đảm an toàn thông tin và bảo vệ dữ liệu cá nhân trong hoạt động hành chính tại các đơn vị trực thuộc", meta: "Số 01/HD-MẪU · 24 trang · tải lên 15/11/2026", st: "done", note: "Đã đưa 4 đề xuất vào phiên bản 1.0" },
  { id: 3, name: "Thông báo lịch tập huấn", meta: "Số 02/TB-MẪU · 1 trang · tải lên 02/11/2026", st: "none" },
  { id: 4, name: "quy-che-van-thu-ban-scan.pdf", meta: "12 trang · tải lên 20/10/2026", st: "error" },
];
const MAX_MB = 25;
let docSeq = DOCS.length, uploadError = "";

const ok = "bg-(--success-bg) text-(--success)", mute = "bg-(--neutral-bg) text-(--neutral)";
function docState(d) {
  if (d.st === "review") {
    const left = pending();
    return { badge: left ? badge("bg-(--warning-bg) text-(--warning)", "Chờ duyệt") : badge(mute, "Đã duyệt xong"), note: left ? `Còn ${left} trong ${PROPS.length} đề xuất chờ duyệt` : "Đã xử lý hết đề xuất", action: `<a href="#duyet-de-xuat" class="${B.outline}">Xem đề xuất</a>` };
  }
  if (d.st === "done") return { badge: badge(ok, "Đã ban hành", "check"), note: d.note };
  if (d.st === "reading") return { badge: badge(mute, "Đang đọc", "loader-circle"), note: `${d.by} đang đọc văn bản` };
  if (d.st === "uploaded") return { badge: badge(mute, "Đã tải lên"), note: "Bản mẫu chưa đọc nội dung tệp nên không có đề xuất" };
  if (d.st === "none") return { badge: badge(mute, "Không có đề xuất"), note: "Không tìm thấy yêu cầu nào về năng lực số" };
  return { badge: badge("bg-(--error-bg) text-(--error-strong)", "Đọc lỗi"), note: "Tệp là ảnh quét, chưa lấy được chữ", action: btn("outline", "Thử lại", "rotate-cw", `data-retry="${d.id}"`) };
}

function docsPage() {
  return `<section class="${CARD} p-4 sm:p-5">
    <label data-drop class="flex cursor-pointer flex-col items-center rounded-xl border border-dashed border-border-strong bg-background/60 px-6 py-8 text-center transition-colors hover:bg-item-hover has-focus-visible:ring-2 has-focus-visible:ring-focus data-over:border-foreground/40 data-over:bg-background">
      <input id="upload" type="file" accept=".pdf,.docx" class="sr-only">
      <p class="text-sm font-medium text-foreground [@media(hover:none)]:hidden">Kéo thả văn bản chính thức vào đây</p>
      <p class="mt-1 text-sm text-pretty text-muted">PDF hoặc Word (.docx), tối đa ${MAX_MB} MB. ${bot} sẽ đọc và đề xuất yêu cầu cần thêm, sửa, xóa</p>
      <span class="mt-4 inline-flex h-9 items-center gap-2 rounded-lg border border-border-strong bg-surface px-3 text-sm font-medium">${ic("upload")}Chọn tệp</span>
    </label>
    ${uploadError ? `<p role="alert" class="mt-3 flex items-start gap-2 text-sm text-(--error-strong)">${ic("circle-alert", "mt-0.5 size-4")}<span class="min-w-0 wrap-anywhere">${esc(uploadError)}</span></p>` : ""}
  </section>
  <section class="${CARD} px-5 pt-5 pb-1 sm:px-6"><h2 class="text-base font-semibold text-foreground">Văn bản đã tải lên</h2>
    <ul class="mt-2 divide-y divide-border">${DOCS.map((d) => { const s = docState(d); return `<li class="flex flex-col gap-3 py-4 @2xl:flex-row @2xl:items-center">
      <div class="flex min-w-0 flex-1 items-start gap-3">${ic("file-text", "mt-0.5 size-5 text-muted")}<div class="min-w-0"><p class="text-sm font-medium wrap-anywhere text-foreground">${esc(d.name)}</p><p class="mt-1 text-sm text-muted">${d.meta}</p><p class="mt-1 text-sm text-muted">${s.note}</p></div></div>
      <div class="flex flex-wrap items-center gap-3 pl-8 @2xl:shrink-0 @2xl:flex-nowrap @2xl:pl-0">${s.badge}<span class="ml-auto flex justify-end @2xl:w-36">${s.action || ""}</span></div></li>`; }).join("")}</ul></section>`;
}

function readDoc(doc) {
  doc.st = "reading"; doc.by = bot;
  setTimeout(() => { doc.st = doc.retry ? "error" : "uploaded"; render(); }, 1600);
}
function addFile(file) {
  if (!file) return;
  uploadError = !/\.(pdf|docx)$/i.test(file.name) ? `Không tải được "${file.name}": chỉ nhận tệp PDF hoặc .docx` : file.size > MAX_MB * 1024 * 1024 ? `Không tải được "${file.name}": tệp lớn hơn ${MAX_MB} MB` : "";
  if (!uploadError) {
    const doc = { id: ++docSeq, name: file.name, meta: `${file.size < 104858 ? "Dưới 0,1" : (file.size / 1024 / 1024).toLocaleString("vi-VN", { maximumFractionDigits: 1 })} MB · vừa tải lên` };
    DOCS.unshift(doc);
    readDoc(doc);
  }
  render();
}

// ----- Cài đặt chatbot -----
let SETTING = null;
const MODEL_NAMES = { "gemini-flash-lite-latest": "Gemini Flash Lite (nhanh)", "gemini-3.5-flash": "Gemini 3.5 Flash (chậm hơn)" };
async function loadSettings() { SETTING = await getJson("/api/admin/chat/settings"); }

const settingRow = (title, desc, control) => `<li class="flex flex-col gap-3 py-4 sm:flex-row sm:items-center"><div class="min-w-0 flex-1"><p class="text-sm font-medium text-foreground">${title}</p><p class="mt-1 text-sm text-muted">${desc}</p></div><div class="flex flex-wrap items-center gap-2 sm:shrink-0">${control}</div></li>`;
function settingsPage() {
  const s = SETTING;
  return `<form id="chat-settings" class="${CARD} mx-auto w-full max-w-2xl px-5 py-5 sm:px-6"><h2 class="text-base font-semibold text-foreground">Chatbot cho chuyên viên</h2>
    <p class="mt-1 text-sm text-muted">Chỉ tra cứu, không thêm, sửa hay xóa.</p>
    ${s.configured ? "" : `<p class="mt-3 rounded-xl bg-(--warning-bg) px-3 py-2 text-sm text-(--warning)">Máy chủ chưa có khóa Gemini: khung chat trả lời theo luật có sẵn, chưa dùng model và giới hạn bên dưới.</p>`}
    <ul class="mt-2 divide-y divide-border">
      ${settingRow(`<label for="chat-enabled">Bật chatbot</label>`, "Tắt thì chuyên viên không còn nút Hỏi chatbot", `<input id="chat-enabled" type="checkbox" ${s.enabled ? "checked" : ""} class="size-5 cursor-pointer accent-(--primary)">`)}
      ${settingRow(`<label for="chat-model">Model Gemini</label>`, "Claude và ChatGPT chưa kết nối", `<select id="chat-model" class="${INPUT} w-full cursor-pointer sm:w-72">${s.models.map((m) => `<option value="${esc(m)}" ${m === s.model ? "selected" : ""}>${esc(MODEL_NAMES[m] ?? m)}</option>`).join("")}</select>`)}
      ${settingRow(`<label for="chat-limit">Số câu mỗi người mỗi ngày</label>`, "Từ 1 đến 500, tính lại từ đầu lúc 0 giờ", `<input id="chat-limit" type="number" min="1" max="500" required value="${s.dailyLimit}" class="${INPUT} w-28 tabular-nums">`)}
    </ul><div class="flex justify-end pt-2"><button class="${B.primary}">Lưu</button></div></form>`;
}
document.addEventListener("submit", async (event) => {
  if (event.target.id !== "chat-settings") return;
  event.preventDefault();
  const next = { enabled: document.getElementById("chat-enabled").checked, model: document.getElementById("chat-model").value, dailyLimit: +document.getElementById("chat-limit").value };
  if (!Number.isInteger(next.dailyLimit)) return toast("Số câu phải là số nguyên");
  if (!(await groupCall("/api/admin/chat/settings", next, "PUT"))) return;
  Object.assign(SETTING, next);
  toast("Đã lưu cài đặt");
});

document.addEventListener("change", (event) => {
  if (event.target.id === "upload") return addFile(event.target.files[0]);
});
for (const type of ["dragover", "dragleave", "drop"]) document.addEventListener(type, (event) => {
  const zone = event.target.closest?.("[data-drop]");
  if (type !== "dragleave") event.preventDefault(); // thả trượt ra ngoài khung thì trình duyệt không mở tệp
  if (!zone) return;
  zone.toggleAttribute("data-over", type === "dragover");
  if (type === "drop") addFile(event.dataTransfer.files[0]);
});
