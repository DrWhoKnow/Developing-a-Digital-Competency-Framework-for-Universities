// ===== NỘI DUNG CHATBOT (quản trị) =====
// Mô tả, cách nâng điểm của từng tiêu chí và hỏi đáp chung. Lưu là chatbot dùng ngay, không qua bản nháp khung.
let KNOWLEDGE = { criteria: [], faqs: [] };
let UNANSWERED = [];
const typed = {}; // chữ đang gõ chưa lưu, giữ lại khi màn vẽ lại
const openNotes = new Set();
let faqForm = null; // null, "new" hoặc id câu đang sửa

async function loadKnowledge() {
  [KNOWLEDGE, UNANSWERED] = await Promise.all([getJson("/api/admin/knowledge"), getJson("/api/admin/chat/unanswered")]);
}

const unansweredCard = () => `<section class="${CARD} px-5 py-4 sm:px-6"><h2 class="text-base font-semibold text-foreground">Câu chưa trả lời được</h2>
  <p class="mt-1 text-sm text-muted">Chatbot không có thông tin, hoặc người hỏi báo chưa đúng. Không kèm tên; tối đa 100 câu mới nhất. Bổ sung ở Hỏi đáp chung hoặc Cách nâng điểm bên dưới.</p>
  ${UNANSWERED.length ? `<ul class="mt-2 max-h-96 divide-y divide-border overflow-y-auto">${UNANSWERED.map((u) => `<li class="py-3 wrap-anywhere">
      <div class="flex flex-wrap items-center gap-2"><p class="mr-auto min-w-0 text-sm font-medium text-foreground">${esc(u.question)}</p>${u.unhelpful ? badge("bg-(--error-bg) text-(--error-strong)", "Chưa đúng", "thumbs-down") : badge("bg-secondary text-muted", "Chưa có thông tin")}<span class="text-xs tabular-nums text-muted">${dayMonth(u.day)}</span></div>
      <details class="mt-1 text-sm text-muted"><summary class="w-fit cursor-pointer">Chatbot đã trả lời</summary><p class="mt-1 whitespace-pre-line">${esc(u.answer)}</p></details></li>`).join("")}</ul>`
    : `<p class="py-4 text-center text-sm text-muted">Chưa có câu nào</p>`}</section>`;

const area = (name, label, saved, max, rows, extra = "") => `<label class="block text-sm font-medium text-foreground">${label}
  <textarea data-typed="${name}" rows="${rows}" maxlength="${max}" ${extra} class="${INPUT} mt-1 block h-auto w-full py-2 font-normal">${esc(typed[name] ?? saved)}</textarea></label>`;

const noteState = (c) => c.guidance ? badge("bg-(--success-bg) text-(--success)", "Đã có cách nâng điểm", "check") : badge("bg-secondary text-muted", c.description ? "Thiếu cách nâng điểm" : "Chưa nhập");
function noteRow(c, showGroups) {
  return `<details data-note="${c.key}" ${openNotes.has(c.key) ? "open" : ""} class="py-1">
    <summary class="flex min-h-11 cursor-pointer flex-wrap items-center gap-x-3 gap-y-1 rounded-xl px-2 py-2 text-sm hover:bg-item-hover"><span class="mr-auto min-w-0 text-foreground">${esc(c.name)}${showGroups ? `<span class="block text-xs text-muted">${c.groups.map(esc).join(", ")}</span>` : ""}</span><span data-state>${noteState(c)}</span></summary>
    <form data-note-form="${c.key}" class="flex flex-col gap-3 px-2 pt-2 pb-3">
      ${area(`d:${c.key}`, "Mô tả", c.description, 1000, 2, `placeholder="Tiêu chí này đánh giá việc gì"`)}
      ${area(`g:${c.key}`, "Cách nâng điểm", c.guidance, 1000, 3, `placeholder="Làm gì, nộp minh chứng gì, ở đâu"`)}
      <button class="${B.primary} self-end">Lưu</button></form></details>`;
}

function faqFields(faq) {
  const id = faq?.id ?? "new";
  return `<form data-faq-form="${id}" class="flex flex-col gap-3 py-4">
    ${area(`q:${id}`, `Câu hỏi${STAR}`, faq?.question ?? "", 200, 1, "required")}
    ${area(`a:${id}`, `Câu trả lời${STAR}`, faq?.answer ?? "", 2000, 4, "required")}
    <div class="flex justify-end gap-2">${btn("outline", "Hủy", "", "data-faq-cancel")}<button class="${B.primary}">Lưu</button></div></form>`;
}

function knowledgePage() {
  const { criteria, faqs } = KNOWLEDGE;
  const showGroups = GROUPS.length > 1;
  const areas = [...new Set(criteria.map((c) => c.area))];
  return `${unansweredCard()}
    <section class="${CARD} px-5 py-4 sm:px-6"><div class="flex flex-wrap items-center gap-3"><h2 class="mr-auto text-base font-semibold text-foreground">Hỏi đáp chung</h2>${faqForm === "new" ? "" : btn("outline", "Thêm câu hỏi", "plus", "data-faq-add")}</div>
      <p class="mt-1 text-sm text-muted">Quy định, lịch đánh giá, cách nộp minh chứng… Mọi chuyên viên đều hỏi được. Đừng ghi thông tin riêng của ai: nội dung ở đây được gửi cho Gemini.</p>
      <ul class="mt-2 divide-y divide-border">${faqForm === "new" ? `<li>${faqFields()}</li>` : ""}${faqs.map((f) => `<li>${faqForm === f.id ? faqFields(f) : `<div class="flex flex-col gap-2 py-4 @2xl:flex-row @2xl:items-start">
        <div class="min-w-0 flex-1 wrap-anywhere"><p class="text-sm font-medium text-foreground">${esc(f.question)}</p><p class="mt-1 text-sm whitespace-pre-line text-muted">${esc(f.answer)}</p></div>
        <div class="flex gap-2">${btn("ghost", "Sửa", "", `data-faq-edit="${f.id}"`)}${btn("ghost", "Xóa", "", `data-faq-delete="${f.id}"`)}</div></div>`}</li>`).join("")}</ul>
      ${faqs.length || faqForm === "new" ? "" : `<p class="py-4 text-center text-sm text-muted">Chưa có câu hỏi nào</p>`}</section>
    <section class="${CARD} px-5 py-4 sm:px-6"><h2 class="text-base font-semibold text-foreground">Mô tả và cách nâng điểm</h2>
      <p class="mt-1 text-sm text-muted"><span data-done>${done()}</span> tiêu chí đã có cách nâng điểm. Tiêu chí chung của nhiều nhóm chỉ cần nhập một lần.</p>
      ${areas.map((name) => `<h3 class="mt-5 mb-1 px-2 text-sm font-semibold text-foreground">${esc(name)}</h3><div class="divide-y divide-border">${criteria.filter((c) => c.area === name).map((c) => noteRow(c, showGroups)).join("")}</div>`).join("")}</section>`;
}
const done = () => `${KNOWLEDGE.criteria.filter((c) => c.guidance).length}/${KNOWLEDGE.criteria.length}`;

/** Chỉ sửa dòng vừa lưu, không vẽ lại cả màn để các ô đang gõ dở ở dòng khác còn nguyên. */
async function saveNote(form) {
  const key = form.dataset.noteForm, [description, guidance] = [...form.querySelectorAll("textarea")].map((t) => t.value.trim());
  if (!(await groupCall("/api/admin/knowledge/criteria/" + key, { description, guidance }, "PUT"))) return;
  delete typed[`d:${key}`];
  delete typed[`g:${key}`];
  const criterion = KNOWLEDGE.criteria.find((c) => c.key === key);
  Object.assign(criterion, { description, guidance });
  form.closest("details").querySelector("[data-state]").innerHTML = noteState(criterion);
  document.querySelector("[data-done]").textContent = done();
  toast(`Đã lưu “${criterion.name}”`);
}

function closeFaqForm() {
  delete typed[`q:${faqForm}`];
  delete typed[`a:${faqForm}`];
  faqForm = null;
}
async function saveFaq(form) {
  const id = form.dataset.faqForm, [question, answer] = [...form.querySelectorAll("textarea")].map((t) => t.value.trim());
  if (!question || !answer) return toast("Nhập cả câu hỏi và câu trả lời");
  const ok = await groupCall("/api/admin/knowledge/faqs" + (id === "new" ? "" : "/" + id), { question, answer }, id === "new" ? "POST" : "PUT");
  if (!ok) return;
  closeFaqForm();
  try { await loadKnowledge(); } catch { return showLoadError(); }
  render();
  toast("Đã lưu câu hỏi");
}
const askDeleteFaq = (faq) => askDialog("Xóa câu hỏi này?", `<p class="mt-2 text-sm wrap-anywhere text-muted">“${esc(faq.question)}” sẽ bị xóa, không lấy lại được.</p>`, "Xóa", async () => {
  if (!(await groupCall("/api/admin/knowledge/faqs/" + faq.id, null, "DELETE"))) return;
  try { await loadKnowledge(); } catch { return showLoadError(); }
  render();
  toast("Đã xóa câu hỏi");
});

document.addEventListener("input", ({ target }) => { if (target.dataset.typed) typed[target.dataset.typed] = target.value; });
document.addEventListener("toggle", ({ target }) => {
  if (target.dataset?.note) openNotes[target.open ? "add" : "delete"](target.dataset.note);
}, true); // toggle không nổi bọt
document.addEventListener("submit", (event) => {
  const { noteForm, faqForm: faq } = event.target.dataset;
  if (noteForm === undefined && faq === undefined) return;
  event.preventDefault();
  return noteForm !== undefined ? saveNote(event.target) : saveFaq(event.target);
});
document.addEventListener("click", (event) => {
  const hit = (name) => event.target.closest(`[data-${name}]`);
  let el;
  if (hit("faq-add")) { closeFaqForm(); faqForm = "new"; }
  else if ((el = hit("faq-edit"))) { closeFaqForm(); faqForm = +el.dataset.faqEdit; }
  else if (hit("faq-cancel")) closeFaqForm();
  else if ((el = hit("faq-delete"))) return askDeleteFaq(KNOWLEDGE.faqs.find((f) => f.id === +el.dataset.faqDelete));
  else return;
  render();
});
