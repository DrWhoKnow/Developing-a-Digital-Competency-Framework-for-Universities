// ===== CÀI ĐẶT CHATBOT (admin) =====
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
