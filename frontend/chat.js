// ===== CHATBOT CỦA CHUYÊN VIÊN: CHỈ TRA CỨU =====
// Bản mẫu trả lời theo luật có sẵn. Khi nối API thật, thay answer() bằng lời gọi máy chủ.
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
const STARTERS = ["Tôi cần làm gì để lên mức Tốt?", "Vì sao điểm An toàn của tôi thấp?", "Các mốc điểm được chia thế nào?"];

// target: chỗ trên màn Tổng quan mà câu hỏi nhắc tới, bản mẫu tự mở chỗ đó.
function answer(question) {
  const q = plain(question);
  const isAsking = /(lam sao|the nao|lam gi|bao nhieu|vi sao|tai sao|la gi|khi nao|nhu the nao|de len)/.test(q);
  const wantsWrite = /(^|\s)(them|sua|xoa|chinh|doi|tang|giam|cong|duyet|cap nhat|go|bo)\s.*(tieu chi|diem|khung|yeu cau|moc|linh vuc|de xuat)/.test(q);
  if (wantsWrite && !isAsking) {
    return { text: "Tôi không thêm, sửa hay xóa được khung năng lực và điểm. Việc này do quản trị viên duyệt. Tôi có thể giải thích tiêu chí hoặc chỉ ra chỗ bạn còn thiếu điểm.", next: STARTERS.slice(0, 2) };
  }
  if (/(chia the nao|cac moc|moc diem|thang diem|muc nao|xep loai)/.test(q)) {
    return { text: LEVELS.map(([f, t, n]) => `${n}: ${f}–${t === 100 ? 100 : t - 1} điểm`).join("\n") + `\n\nBạn đang có ${SCORE} điểm, thuộc mức ${levelOf(SCORE)[2]}.`, target: { block: "ladder", label: "thang điểm" }, next: [STARTERS[0]] };
  }
  const found = Object.keys(AREA_WORDS).find((id) => AREA_WORDS[id].some((w) => q.includes(w)));
  if (found) {
    const a = areaOf(found);
    const lost = a.items.filter(([, g, m]) => g < m).sort((x, y) => (y[2] - y[1]) - (x[2] - x[1]));
    const todo = TODO.find((t) => t.a === a.name);
    return {
      text: `Lĩnh vực ${a.name}: bạn có ${a.got}/${a.max} điểm.` + (lost.length ? `\n\nCòn thiếu ở:\n${lost.map(([n, g, m]) => `• ${n}: thiếu ${m - g} điểm`).join("\n")}` : "")
        + (todo ? `\n\nViệc nên làm: ${todo.d.charAt(0).toLowerCase() + todo.d.slice(1)} (+${todo.p} điểm, ${todo.st.toLowerCase()}).` : ""),
      target: { view: "area", area: found, block: "area", label: a.name }, next: [STARTERS[0], STARTERS[2]],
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

function renderMessages() {
  const list = document.getElementById("messages");
  list.innerHTML = messages.map((m, i) => m.from === "me"
    ? `<p class="ml-auto w-fit max-w-[85%] rounded-3xl bg-background px-4 py-2.5 text-base whitespace-pre-wrap [overflow-wrap:anywhere]">${esc(m.text)}</p>`
    : `<div class="space-y-3"><p class="text-base whitespace-pre-line text-pretty">${esc(m.text)}</p>${m.target ? `<button type="button" data-show="${i}" class="${B.outline} max-w-full"><span class="truncate">Xem ${esc(m.target.label)}</span>${ic("arrow-right")}</button>` : ""}${i === messages.length - 1 && m.next ? suggestions(m.next, "Hỏi tiếp") : ""}</div>`).join("")
    + (isAnswering ? `<p class="flex items-center gap-2 text-sm text-muted">${ic("loader-circle", "size-4 animate-spin motion-reduce:animate-none")}Đang tra cứu khung năng lực</p>` : "");
  document.getElementById("starters").innerHTML = messages.length ? "" : suggestions(STARTERS, "Thử hỏi");
  list.scrollTop = list.scrollHeight;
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
      <div class="min-w-0 flex-1"><h2 class="text-base font-semibold">Hỏi chatbot</h2><p class="text-sm text-muted">${esc(userBot)} · Chỉ tra cứu, không sửa khung hay điểm</p></div>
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
  setTimeout(() => {
    if (run !== chatRun) return; // đã bấm Cuộc trò chuyện mới
    isAnswering = false;
    const reply = answer(text);
    messages.push({ from: "bot", ...reply });
    renderMessages();
    // Màn rộng: khung chat nằm cạnh, mở luôn phần đang hỏi. Màn hẹp: chat che trang, người dùng bấm nút Xem.
    if (reply.target && matchMedia("(min-width: 1280px)").matches) showTarget(reply.target);
  }, 700);
}
function newChat() { chatRun++; isAnswering = false; messages = []; renderMessages(); }
