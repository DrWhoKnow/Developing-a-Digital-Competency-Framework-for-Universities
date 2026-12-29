// ===== MÀN VĂN BẢN VÀ CÀI ĐẶT CHATBOT (admin). Dữ liệu giả, chưa có backend =====
const DOCS = [
  { id: 1, name: "Quy định chuyển đổi số hành chính", meta: "Số 00/QĐ-MẪU · 8 trang · tải lên 28/12/2026", st: "review" },
  { id: 2, name: "Hướng dẫn bảo đảm an toàn thông tin và bảo vệ dữ liệu cá nhân trong hoạt động hành chính tại các đơn vị trực thuộc", meta: "Số 01/HD-MẪU · 24 trang · tải lên 15/11/2026", st: "done", note: "Đã đưa 4 đề xuất vào phiên bản 1.0" },
  { id: 3, name: "Thông báo lịch tập huấn", meta: "Số 02/TB-MẪU · 1 trang · tải lên 02/11/2026", st: "none" },
  { id: 4, name: "quy-che-van-thu-ban-scan.pdf", meta: "12 trang · tải lên 20/10/2026", st: "error" },
];
const MAX_MB = 25;
let docSeq = DOCS.length, uploadError = "";

const BOTS = [
  { id: "Claude", by: "Anthropic", tail: "a3f9" },
  { id: "Gemini", by: "Google", tail: "7c21" },
  { id: "ChatGPT", by: "OpenAI", tail: "" },
];
let userBot = "Claude";
const connected = () => BOTS.filter((b) => b.tail);

const ok = "bg-(--success-bg) text-(--success)", mute = "bg-(--neutral-bg) text-(--neutral)";
function docState(d) {
  if (d.st === "review") {
    if (published) return { badge: badge(ok, "Đã ban hành", "check"), note: "Đã đưa vào phiên bản 1.1" };
    const left = pending();
    return { badge: left ? badge("bg-(--warning-bg) text-(--warning)", "Chờ duyệt") : badge(mute, "Chờ ban hành"), note: left ? `Còn ${left} trong ${PROPS.length} đề xuất chờ duyệt` : "Đã xử lý hết đề xuất", action: `<a href="#duyet-de-xuat" class="${B.outline}">Xem đề xuất</a>` };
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
const select = (id, label, value) => `<select id="${id}" aria-label="${label}" class="h-10 w-full cursor-pointer rounded-xl border border-border-strong bg-surface px-3 text-sm text-foreground sm:w-48">${connected().map((b) => `<option ${b.id === value ? "selected" : ""}>${b.id}</option>`).join("")}</select>`;
const settingRow = (title, desc, control) => `<li class="flex flex-col gap-3 py-4 sm:flex-row sm:items-center"><div class="min-w-0 flex-1"><p class="text-sm font-medium text-foreground">${title}</p><p class="mt-1 text-sm text-muted">${desc}</p></div><div class="flex flex-wrap items-center gap-2 sm:shrink-0">${control}</div></li>`;
function settingsPage() {
  return `<div class="mx-auto flex w-full max-w-2xl flex-col gap-3">
    <section class="${CARD} px-5 pt-5 pb-1 sm:px-6"><h2 class="text-base font-semibold text-foreground">Chatbot đang dùng</h2>
      <ul class="mt-2 divide-y divide-border">${settingRow("Đọc văn bản và đề xuất", "Đề xuất chỉ áp dụng sau khi quản trị viên duyệt", select("bot-read", "Chatbot đọc văn bản", bot))}${settingRow("Trò chuyện với chuyên viên", "Chỉ tra cứu, không thêm, sửa hay xóa", select("bot-user", "Chatbot cho chuyên viên", userBot))}</ul></section>
    <section class="${CARD} px-5 pt-5 pb-1 sm:px-6"><h2 class="text-base font-semibold text-foreground">Kết nối API</h2>
      <ul class="mt-2 divide-y divide-border">${BOTS.map((b) => { const used = [b.id === bot && "đọc văn bản", b.id === userBot && "trò chuyện"].filter(Boolean).join(", "); return settingRow(`${b.id} <span class="font-normal text-muted">· ${b.by}</span>`, b.tail ? `Khóa ••••${b.tail}${used ? ` · Đang dùng để ${used}` : ""}` : "Chưa có khóa API",
        b.tail ? `${badge(ok, "Đã kết nối", "check")}${btn("outline", "Đổi khóa", "", `data-key="${b.id}"`)}${btn("ghost", "Ngắt", "", used ? `disabled title="Chọn chatbot khác ở mục trên trước khi ngắt"` : `data-unlink="${b.id}"`)}` : btn("outline", "Kết nối", "plug", `data-key="${b.id}"`)); }).join("")}</ul></section></div>`;
}

function askKey(id) {
  const item = BOTS.find((b) => b.id === id), dialog = document.getElementById("confirm");
  dialog.innerHTML = `<h2 class="text-lg font-semibold">${item.tail ? "Đổi khóa" : "Kết nối"} ${id}</h2><p class="mt-2 text-sm text-muted">Bản mẫu không lưu và không gửi khóa đi đâu. Đừng dán khóa thật.</p>
    <form method="dialog" class="mt-4"><label for="api-key" class="text-sm font-medium">Khóa API</label>
      <input id="api-key" type="password" autocomplete="off" required class="mt-2 h-10 w-full rounded-xl border border-border-strong bg-surface px-3 text-sm">
      <div class="mt-6 flex justify-end gap-2"><button class="${B.outline}" formnovalidate>Hủy</button><button value="yes" class="${B.primary}">Lưu khóa</button></div></form>`;
  dialog.returnValue = "";
  dialog.onclose = () => {
    const input = document.getElementById("api-key"), value = input.value.trim();
    input.value = "";
    if (dialog.returnValue !== "yes" || !value) return;
    item.tail = "0000"; render(); toast(`Đã giả lập kết nối ${id}`);
  };
  dialog.showModal();
}
function unlink(id) {
  const dialog = document.getElementById("confirm");
  dialog.innerHTML = `<h2 class="text-lg font-semibold">Ngắt kết nối ${id}?</h2><p class="mt-2 text-sm text-muted">Khóa API đã lưu sẽ bị xóa. Muốn dùng lại phải nhập khóa mới.</p>
    <form method="dialog" class="mt-6 flex justify-end gap-2"><button class="${B.outline}">Hủy</button><button value="yes" class="${BTN} bg-(--error-strong) text-white hover:brightness-110">Ngắt kết nối</button></form>`;
  dialog.returnValue = "";
  dialog.onclose = () => { if (dialog.returnValue === "yes") { BOTS.find((b) => b.id === id).tail = ""; render(); toast(`Đã ngắt kết nối ${id}`); } };
  dialog.showModal();
}

document.addEventListener("change", (event) => {
  if (event.target.id === "upload") return addFile(event.target.files[0]);
  if (event.target.id === "bot-read") bot = event.target.value;
  else if (event.target.id === "bot-user") { userBot = event.target.value; renderChat(); }
  else return;
  const id = event.target.id;
  render(); toast("Đã lưu"); document.getElementById(id).focus();
});
for (const type of ["dragover", "dragleave", "drop"]) document.addEventListener(type, (event) => {
  const zone = event.target.closest?.("[data-drop]");
  if (type !== "dragleave") event.preventDefault(); // thả trượt ra ngoài khung thì trình duyệt không mở tệp
  if (!zone) return;
  zone.toggleAttribute("data-over", type === "dragover");
  if (type === "drop") addFile(event.dataTransfer.files[0]);
});
