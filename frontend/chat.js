// ===== CHATBOT CỦA CHUYÊN VIÊN: CHỈ TRA CỨU =====
// Máy chủ hỏi Gemini; answer() là câu trả lời theo luật, dùng khi chưa có khóa hoặc gọi lỗi.
// Quyền phải chặn ở MÁY CHỦ: chatbot này không được cấp công cụ thêm, sửa, xóa nào.
let messages = [];
let isAnswering = false;

const esc = (s) => s.replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
const plain = (s) => s.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/đ/g, "d").replace(/\s+/g, " ").trim();

const AREA_WORDS = {
  tb: ["thiet bi", "phan mem van phong"],
  tt: ["thong tin va du lieu", "tim kiem", "ho so so", "nguon"],
  gt: ["giao tiep", "hop tac", "danh tinh so"],
  nd: ["noi dung so", "sang tao", "soan thao", "ban quyen", "giay phep"],
  at: ["an toan", "bao mat", "du lieu ca nhan", "quyen rieng tu", "suc khoe", "moi truong"],
  vd: ["giai quyet van de", "su co", "tu duy tinh toan", "cong cu so"],
  nv: ["nghiep vu", "ky so", "ho so dien tu", "quan ly van ban", "phan tich so lieu"],
};
const STARTERS = ["Tôi cần làm gì để lên mức cao hơn?", "Tôi còn thiếu điểm ở đâu?", "Các mốc điểm được chia thế nào?"];

// target: chỗ trên màn Tổng quan mà câu hỏi nhắc tới, được mở kèm câu trả lời.
function answer(question) {
  if (!AREAS.length) return { text: "Nhóm của bạn chưa có khung năng lực." };
  const q = plain(question);
  const isAsking = /(lam sao|the nao|lam gi|bao nhieu|vi sao|tai sao|la gi|khi nao|nhu the nao|de len)/.test(q);
  const wantsWrite = /(^|\s)(them|sua|xoa|chinh|doi|tang|giam|cong|duyet|cap nhat|go|bo)\s.*(tieu chi|diem|khung|yeu cau|moc|linh vuc|de xuat)/.test(q);
  if (wantsWrite && !isAsking) {
    return { text: "Tôi không thêm, sửa hay xóa được khung năng lực và điểm. Việc này do quản trị viên duyệt. Tôi có thể giải thích tiêu chí hoặc chỉ ra chỗ bạn còn thiếu điểm.", next: STARTERS.slice(0, 2) };
  }
  if (/(chia the nao|cac moc|moc diem|thang diem|muc nao|xep loai)/.test(q)) {
    return { text: LEVELS.map(([f, t, n]) => `${n}: ${f}–${t === 100 ? 100 : t - 1} điểm`).join("\n") + `\n\nBạn đang có ${SCORE} điểm, thuộc mức ${levelOf(SCORE)[2]}.`, target: { block: "ladder", label: "thang điểm" }, next: [STARTERS[0]] };
  }
  // Theo tên lĩnh vực hiện có, thêm vài từ khóa cho các lĩnh vực của khung mẫu.
  const a = AREAS.find((x) => q.includes(plain(x.name)) || (AREA_WORDS[x.id] || []).some((w) => q.includes(w)));
  if (a) {
    const lost = a.items.filter(([, g, m]) => g < m).sort((x, y) => (y[2] - y[1]) - (x[2] - x[1]));
    const todo = TODO.find((t) => t.a === a.name);
    return {
      text: `Lĩnh vực ${a.name}: bạn có ${a.got}/${a.max} điểm.` + (lost.length ? `\n\nCòn thiếu ở:\n${lost.map(([n, g, m]) => `• ${n}: thiếu ${m - g} điểm`).join("\n")}` : "")
        + (todo ? `\n\nViệc nên làm: ${todo.d.charAt(0).toLowerCase() + todo.d.slice(1)} (+${todo.p} điểm, ${todo.st.toLowerCase()}).` : ""),
      target: { view: "area", area: a.id, block: "area", label: a.name }, next: [STARTERS[0], STARTERS[2]],
    };
  }
  if (/(len muc|lam gi|tang diem|cai thien|thieu|viec|han|minh chung)/.test(q)) {
    const goal = nextLevel() ? `Bạn còn ${nextLevel()[0] - SCORE} điểm để lên mức ${nextLevel()[2]}.` : "Bạn đang ở mức cao nhất.";
    const list = TODO.length ? `Việc đang mở:\n${TODO.map((t) => `• ${t.d}: +${t.p} điểm, ${t.st.toLowerCase()}`).join("\n")}` : "Bạn chưa được giao việc nào.";
    return { text: `${goal} ${list}`, target: { view: "todo", block: "todo", label: "việc cần làm" }, next: [STARTERS[1]] };
  }
  if (/(diem|muc|ket qua)/.test(q)) {
    return { text: `Bạn có ${SCORE}/100 điểm, mức ${levelOf(SCORE)[2]}.`, target: { block: "ladder", label: "thang điểm" }, next: STARTERS.slice(0, 2) };
  }
  return { text: "Tôi chưa tìm thấy nội dung này trong khung năng lực. Bạn có thể hỏi về điểm, mốc điểm hoặc một lĩnh vực cụ thể.", next: STARTERS };
}

const suggestions = (list, label) => `<div class="space-y-2"><p class="text-sm text-muted">${label}</p>${list.map((s) => `<button type="button" data-ask="${esc(s)}" class="block w-fit max-w-full cursor-pointer rounded-xl border border-border-strong bg-surface px-3 py-2 text-left text-sm text-foreground hover:bg-button-hover">${esc(s)}</button>`).join("")}</div>`;

// Đánh giá chỉ có ở câu trả lời đã lưu trên máy chủ (của Gemini).
const rating = (m, i) => m.id === undefined ? "" : `<div role="group" aria-label="Đánh giá câu trả lời" class="flex gap-1">${[[true, "thumbs-up", "Hữu ích"], [false, "thumbs-down", "Chưa đúng"]].map(([value, icon, label]) =>
  `<button type="button" data-rate="${i}" data-helpful="${value}" aria-pressed="${m.helpful === value}" class="inline-flex h-9 cursor-pointer items-center gap-1.5 rounded-lg px-2.5 text-sm ${m.helpful === value ? "bg-secondary font-medium text-foreground" : "text-muted hover:bg-item-hover hover:text-foreground"}">${ic(icon)}${label}</button>`).join("")}</div>`;

async function rate(i, helpful) {
  const message = messages[i];
  const response = await send(`/api/chat/${message.id}/rating`, JSON.stringify({ helpful }), "application/json", "PUT").catch(() => null);
  if (!response?.ok) return toast("Chưa gửi được đánh giá, thử lại");
  message.helpful = helpful;
  renderMessages(true);
  if (!helpful) toast("Đã ghi nhận. Quản trị viên sẽ thấy câu này, không kèm tên.");
}

/** Cuộc trò chuyện đang dở được lưu trên máy chủ; tải không được thì bắt đầu trống. */
async function loadChat() {
  const turns = await getJson("/api/chat").catch(() => []);
  messages = turns.flatMap((t) => [{ from: "me", text: t.question },
    { from: "bot", id: t.id, text: t.answer, target: toTarget(t), helpful: t.helpful ?? undefined }]);
}

function renderMessages(keepScroll) {
  const list = document.getElementById("messages");
  list.innerHTML = messages.map((m, i) => m.from === "me"
    ? `<p class="ml-auto w-fit max-w-[85%] rounded-3xl bg-background px-4 py-2.5 text-base whitespace-pre-wrap [overflow-wrap:anywhere]">${esc(m.text)}</p>`
    : `<div class="space-y-3">${m.note ? `<p class="text-sm text-muted">${esc(m.note)}</p>` : ""}<p class="text-base whitespace-pre-line text-pretty">${esc(m.text)}</p>${m.target ? `<button type="button" data-show="${i}" class="${B.outline} max-w-full"><span class="truncate">Xem ${esc(m.target.label)}</span>${ic("arrow-right")}</button>` : ""}${rating(m, i)}${i === messages.length - 1 && m.next ? suggestions(m.next, "Hỏi tiếp") : ""}</div>`).join("")
    + (isAnswering ? `<p class="flex items-center gap-2 text-sm text-muted">${ic("loader-circle", "size-4 animate-spin motion-reduce:animate-none")}Đang tra cứu khung năng lực</p>` : "");
  document.getElementById("starters").innerHTML = messages.length ? "" : suggestions(STARTERS, "Thử hỏi")
    + (me?.chatbot ? `<p class="mt-3 text-xs text-muted">Hội thoại được lưu lại. Câu chưa trả lời được hoặc bị báo chưa đúng sẽ hiện cho quản trị viên, không kèm tên.</p>` : "");
  if (keepScroll !== true) list.scrollTop = list.scrollHeight;
  updateSend();
}
function updateSend() {
  const input = document.getElementById("question");
  document.getElementById("send").disabled = isAnswering || !input.value.trim();
  input.style.height = "auto";
  input.style.height = input.scrollHeight + "px";
}
function renderChat() {
  document.getElementById("chat").innerHTML = `<header class="flex items-start gap-1 border-b border-border py-3 pr-3 pl-5">
      <div class="min-w-0 flex-1"><h2 class="text-base font-semibold">Hỏi chatbot</h2><p class="text-sm text-muted">${me.chatbot ? esc(me.chatbot) : "Trả lời tự động"} · Chỉ tra cứu, không sửa khung hay điểm</p></div>
      <button type="button" data-new-chat aria-label="Cuộc trò chuyện mới" title="Cuộc trò chuyện mới" class="grid size-10 cursor-pointer place-items-center rounded-xl text-muted hover:bg-item-hover hover:text-foreground">${ic("square-pen")}</button>
      <button type="button" data-close-chat aria-label="Đóng" title="Đóng" class="grid size-10 cursor-pointer place-items-center rounded-xl text-muted hover:bg-item-hover hover:text-foreground">${ic("x")}</button></header>
    <div id="messages" aria-live="polite" class="min-h-0 flex-1 space-y-6 overflow-y-auto px-5 py-6"></div>
    <div id="starters" class="px-5 pb-4"></div>
    <form id="ask" class="mx-4 mb-4 flex items-end gap-2 rounded-3xl border border-border-strong bg-surface p-2 focus-within:border-focus focus-within:ring-2 focus-within:ring-focus">
      <textarea id="question" rows="1" maxlength="1000" aria-label="Câu hỏi" placeholder="Hỏi về điểm, tiêu chí, mốc" class="max-h-60 min-h-10 min-w-0 flex-1 resize-none bg-transparent px-3 py-2 text-base outline-hidden placeholder:text-muted"></textarea>
      <button id="send" aria-label="Gửi" class="grid size-10 shrink-0 cursor-pointer place-items-center rounded-2xl bg-primary text-primary-foreground hover:bg-primary-hover disabled:cursor-not-allowed disabled:opacity-30">${ic("arrow-up")}</button></form>`;
  renderMessages();
}
let chatRun = 0;
function ask(text) {
  if (isAnswering || !text.trim()) return;
  const run = ++chatRun;
  messages.push({ from: "me", text: text.trim() });
  document.getElementById("question").value = "";
  isAnswering = true;
  renderMessages();
  replyTo(text).then((reply) => {
    if (run !== chatRun) return; // đã bấm Cuộc trò chuyện mới
    isAnswering = false;
    messages.push({ from: "bot", ...reply });
    renderMessages();
    // Màn rộng: khung chat nằm cạnh, mở luôn phần đang hỏi. Màn hẹp: chat che trang, người dùng bấm nút Xem.
    if (reply.target && matchMedia("(min-width: 1280px)").matches) showTarget(reply.target);
  });
}
// Chỗ cần mở do máy chủ trả về (view, area) đổi sang khối trên màn Tổng quan.
function toTarget(t) {
  if (t?.view === "ladder") return { block: "ladder", label: "thang điểm" };
  if (t?.view === "todo") return { view: "todo", block: "todo", label: "việc cần làm" };
  const a = t?.view === "area" && AREAS.find((x) => x.id === t.area);
  return a ? { view: "area", area: a.id, block: "area", label: a.name } : undefined;
}
// Có chatbot thật thì máy chủ trả lời; gọi không được thì trả lời theo luật có sẵn để người hỏi vẫn có số liệu.
async function replyTo(text) {
  const local = answer(text);
  if (!me?.chatbot) return new Promise((done) => setTimeout(() => done(local), 700));
  const history = messages.slice(0, -1).filter((m) => !m.failed).slice(-10).map((m) => ({ fromUser: m.from === "me", text: m.text.slice(0, 4000) }));
  const fallback = (why) => ({ ...local, note: `${why} Đây là trả lời tự động theo dữ liệu của bạn.` });
  try {
    const response = await send("/api/chat", JSON.stringify({ message: text.trim(), history }), "application/json");
    if (response.ok) {
      const reply = await response.json();
      return { id: reply.id, text: reply.text, target: toTarget(reply.target), next: reply.next.length ? reply.next : undefined };
    }
    const { message } = await response.json().catch(() => ({}));
    if (response.status === 403 && message) return { text: message + ".", failed: true };
    if (response.status === 401) return { text: "Phiên đăng nhập đã hết. Tải lại trang để đăng nhập lại.", failed: true };
    return fallback(message ?? (response.status === 429 ? "Chatbot đang hết lượt gọi." : "Chatbot chưa trả lời được."));
  } catch {
    return fallback("Không kết nối được máy chủ.");
  }
}
async function newChat() {
  // Đợi trả lời xong đã: lượt đang hỏi mà lưu sau khi đóng sẽ hiện lại ở cuộc mới.
  if (isAnswering) return toast("Đợi trả lời xong đã");
  if (me?.chatbot) {
    const response = await send("/api/chat/new").catch(() => null);
    if (!response?.ok) return toast("Chưa mở được cuộc trò chuyện mới, thử lại");
  }
  chatRun++; messages = []; renderMessages();
}
document.addEventListener("click", (event) => {
  const button = event.target.closest("[data-rate]");
  if (button) rate(+button.dataset.rate, button.dataset.helpful === "true");
});
