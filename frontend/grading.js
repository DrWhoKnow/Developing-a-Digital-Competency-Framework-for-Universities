// ===== ĐÁNH GIÁ: chấm điểm, giao việc, nộp và duyệt minh chứng. Quyền thật do máy chủ kiểm. =====
let EVIDENCE = []; // minh chứng chờ duyệt (quản trị)
let HISTORY = [], GRADES = []; // của chính chuyên viên đang đăng nhập

const gradeKey = (area, name) => area + "|" + name;
const UNRATED = new Set(); // tiêu chí của chính mình chưa được đánh giá
// Điểm một lĩnh vực của chính mình: chưa tiêu chí nào được chấm thì không ghi 0.
const areaScore = (a) => (a.items.every(([name]) => UNRATED.has(gradeKey(a.id, name))) ? "Chưa đánh giá" : `${a.got}/${a.max}`);
const when = (iso) => new Date(iso).toLocaleString("vi-VN", { hour: "2-digit", minute: "2-digit", day: "2-digit", month: "2-digit", year: "numeric" });
const who = (name, at) => (at ? `${esc(name ?? "Không rõ")} · ${when(at)}` : "Không rõ người chấm");
// Máy chủ chỉ nhận http, https; kiểm lại ở đây để không bao giờ vẽ ra link chạy mã.
const evidenceLink = (url) => (/^https?:\/\//i.test(url ?? "") ? `<a href="${esc(url)}" target="_blank" rel="noopener noreferrer" class="break-all text-primary underline">${esc(url)}</a>` : `<span class="text-muted">Không có link</span>`);

function useMine(overview) {
  useFramework(overview);
  SCORE = overview.score;
  fill(TODO, overview.tasks.map(toTask));
  GRADES = overview.grades;
  HISTORY = overview.done;
  UNRATED.clear();
  for (const g of GRADES) if (g.points === null) UNRATED.add(gradeKey(g.area, g.criterion));
}
const loadEvidence = async () => { EVIDENCE = await getJson("/api/admin/evidence"); };

// Danh sách tiêu chí theo lĩnh vực; quản trị có thêm nút chấm.
function gradeList(areas, grades, editable) {
  return areas.map((a) => `<section class="${CARD} px-5 pt-5 pb-2 sm:px-6"><h2 class="text-base font-semibold text-foreground">${esc(a.name)}</h2>
    <ul class="mt-2 divide-y divide-border">${grades.filter((g) => g.area === a.code).map((g) => `<li class="flex flex-wrap items-center gap-x-4 gap-y-2 py-3 text-sm">
      <div class="min-w-0 flex-1 basis-56"><p class="wrap-anywhere text-foreground">${esc(g.criterion)}</p>${g.points === null ? "" : `<p class="mt-1 text-muted">${who(g.scoredBy, g.scoredAt)}</p>`}</div>
      <span class="tabular-nums whitespace-nowrap ${g.points === null ? "text-muted" : "font-medium text-foreground"}">${g.points === null ? "Chưa đánh giá" : `${g.points}/${g.maxPoints}`}</span>
      ${editable ? btn("outline", g.points === null ? "Chấm" : "Sửa điểm", "pencil", `data-score="${g.criterionId}"`) : ""}</li>`).join("")}</ul></section>`).join("");
}

const assessed = (grades) => grades.filter((g) => g.points !== null).length;

function historyList(done) {
  return `<section class="${CARD} px-5 pt-5 pb-2 sm:px-6"><h2 class="text-base font-semibold text-foreground">Việc đã được duyệt</h2>
    <ul class="mt-2 divide-y divide-border">${done.map((d) => `<li class="py-3 text-sm"><p class="font-medium text-foreground">${esc(d.criterion)}</p><p class="text-muted">${esc(d.description)}</p><p class="mt-1">${evidenceLink(d.evidenceUrl)}</p><p class="mt-1 text-muted">${who(d.reviewedBy, d.reviewedAt)}</p></li>`).join("") || `<li class="py-3 text-sm text-muted">Chưa có việc nào được duyệt</li>`}</ul></section>`;
}

// Phần đánh giá trong màn một chuyên viên của quản trị.
function personGrading() {
  const o = person.overview;
  return `<section class="${CARD} px-5 pt-5 pb-2 sm:px-6"><div class="flex flex-wrap items-center gap-3"><h2 class="mr-auto text-base font-semibold text-foreground">Việc đang mở</h2>${o.areas.length ? btn("primary", "Giao việc", "plus", "data-assign") : ""}</div>
    <ul class="mt-2 divide-y divide-border">${o.tasks.map((t) => { const x = toTask(t); return `<li class="flex flex-wrap items-center gap-3 py-3 text-sm"><div class="min-w-0 flex-1 basis-56"><p class="font-medium text-foreground">${esc(x.t)}</p><p class="text-muted">${esc(x.d)}</p>${x.url ? `<p class="mt-1">${evidenceLink(x.url)}</p>` : ""}${x.note ? `<p class="mt-1 text-muted">Đã trả lại: ${esc(x.note)}</p>` : ""}</div>
      ${badge(TODO_ST[x.s], x.st)}<span class="tabular-nums text-muted">+${x.p} điểm</span>
      ${x.s === "wait" ? btn("outline", "Duyệt", "check", `data-approve="${x.id}"`) + btn("ghost", "Trả lại", "undo-2", `data-return="${x.id}"`) : btn("ghost", "Hủy việc", "x", `data-cancel-task="${x.id}"`)}</li>`; }).join("") || `<li class="py-3 text-sm text-muted">Không có việc nào đang mở</li>`}</ul></section>
  <p class="text-sm text-muted">${assessed(o.grades) ? `Tổng ${o.score} điểm · đã đánh giá ${assessed(o.grades)}/${o.grades.length} tiêu chí` : "Chưa đánh giá tiêu chí nào"}</p>
  ${gradeList(o.areas, o.grades, true)}${historyList(o.done)}`;
}

function gradingPage() {
  if (role === "admin") {
    return `<section class="${CARD} px-5 pt-5 pb-2 sm:px-6"><h2 class="text-base font-semibold text-foreground">Minh chứng chờ duyệt</h2><p class="mt-1 text-sm text-muted">Chấm điểm và giao việc: mở một chuyên viên ở màn Tổng quan.</p>
      <ul class="mt-2 divide-y divide-border">${EVIDENCE.map((e) => `<li class="flex flex-wrap items-center gap-3 py-4 text-sm"><div class="min-w-0 flex-1 basis-64"><p class="font-medium text-foreground">${esc(e.fullName)} · ${esc(e.criterion)}</p><p class="text-muted">${esc(e.description)}</p><p class="mt-1">${evidenceLink(e.evidenceUrl)}</p>
        <p class="mt-1 text-muted">${e.submittedAt ? `Nộp ${when(e.submittedAt)} · ` : ""}Hiện ${e.score === null ? "chưa đánh giá" : `${e.score}/${e.maxPoints} điểm`}, duyệt thì cộng ${e.points}</p></div>
        ${btn("outline", "Duyệt", "check", `data-approve="${e.id}"`)}${btn("ghost", "Trả lại", "undo-2", `data-return="${e.id}"`)}</li>`).join("") || `<li class="py-6 text-center text-sm text-muted">Không có minh chứng nào chờ duyệt</li>`}</ul></section>`;
  }
  const areas = AREAS.map((a) => ({ code: a.id, name: a.name }));
  return `<p class="text-sm text-muted">${assessed(GRADES) ? `Đã đánh giá ${assessed(GRADES)}/${GRADES.length} tiêu chí` : "Bạn chưa được đánh giá tiêu chí nào"}</p>${gradeList(areas, GRADES, false)}${historyList(HISTORY)}`;
}

// Tải lại đúng những gì màn đang xem cần.
async function refreshGrading() {
  if (role === "user") useMine(await getJson("/api/overview"));
  else {
    await Promise.all([loadEvidence(), loadDashboard()]);
    if (person) person = { id: person.id, ...(await getJson("/api/admin/staff/" + person.id)) };
  }
  render();
}

async function gradingCall(url, body, method, done) {
  const response = await send(url, body && JSON.stringify(body), body && "application/json", method).catch(() => null);
  if (!response?.ok) {
    const { message } = (await response?.json().catch(() => null)) ?? {};
    const text = !response ? "Không kết nối được máy chủ, thử lại"
      : response.status === 401 ? "Phiên đăng nhập đã hết. Tải lại trang để đăng nhập lại." : message || "Chưa làm được, kiểm tra lại nội dung";
    if (response && [404, 409].includes(response.status)) await refreshGrading().catch(() => {});
    return text;
  }
  document.getElementById("confirm").close();
  try { await refreshGrading(); } catch { showLoadError(); }
  toast(done);
  return null;
}

const note = (text) => `<p class="text-sm text-muted">${text}</p>`;
function openScore(id) {
  const g = person.overview.grades.find((x) => x.criterionId === id);
  accountDialog("g-score", `Chấm: ${esc(g.criterion)}`, accInput(`Điểm (0 đến ${g.maxPoints})`, `name="points" type="number" inputmode="numeric" min="0" max="${g.maxPoints}" value="${g.points ?? ""}"`)
    + note("Để trống rồi lưu thì tiêu chí trở về “Chưa đánh giá”."), "Lưu điểm");
  document.getElementById("g-score").dataset.id = id;
}
function openAssign() {
  const o = person.overview;
  accountDialog("g-assign", "Giao việc", `<label class="block text-sm font-medium">Tiêu chí${STAR}<select name="criterionId" class="${INPUT} mt-1 block w-full cursor-pointer font-normal">${o.areas.map((a) => `<optgroup label="${esc(a.name)}">${o.grades.filter((g) => g.area === a.code).map((g) => `<option value="${g.criterionId}">${esc(g.criterion)} (${g.points === null ? "chưa đánh giá" : `${g.points}/${g.maxPoints}`})</option>`).join("")}</optgroup>`).join("")}</select></label>`
    + accInput("Việc cần làm" + STAR, `name="description" required maxlength="500"`)
    + accInput("Điểm được cộng khi duyệt" + STAR, `name="points" type="number" min="1" max="100" value="1" required`)
    + accInput("Hạn nộp", `name="dueDate" type="date"`), "Giao việc");
}
function openEvidence(id) {
  const task = TODO.find((t) => t.id === id);
  accountDialog("g-evidence", "Nộp minh chứng", note(esc(task.d))
    + accInput("Link minh chứng" + STAR, `name="url" type="url" required maxlength="2000" placeholder="https://" value="${esc(task.url ?? "")}"`)
    + note("Dán link tệp hoặc trang (Drive, OneDrive…). Nhớ mở quyền xem cho người chấm."), "Nộp");
  document.getElementById("g-evidence").dataset.id = id;
}
// Link quản trị đang nhìn thấy được gửi kèm, để không duyệt nhầm link vừa bị thay.
const shownEvidence = (id) => (person ? person.overview.tasks : EVIDENCE).find((t) => t.id === id);
function openReturn(id) {
  accountDialog("g-return", "Trả lại minh chứng", accInput("Lý do" + STAR, `name="note" required maxlength="500"`), "Trả lại");
  const form = document.getElementById("g-return");
  form.dataset.id = id;
  form.dataset.url = shownEvidence(id).evidenceUrl ?? "";
}

async function submitGrading(form) {
  const v = Object.fromEntries(new FormData(form)), button = form.querySelector("button:not([type])"), id = +form.dataset.id;
  const [url, body, method, done] = {
    "g-score": () => [`/api/admin/staff/${person.id}/scores/${id}`, { points: v.points === "" ? null : +v.points }, "PUT", "Đã lưu điểm"],
    "g-assign": () => [`/api/admin/staff/${person.id}/tasks`, { criterionId: +v.criterionId, description: v.description, points: +v.points, dueDate: v.dueDate || null }, "POST", "Đã giao việc"],
    "g-evidence": () => [`/api/tasks/${id}/evidence`, { url: v.url }, "PUT", "Đã nộp, chờ xác nhận"],
    "g-return": () => [`/api/admin/tasks/${id}/return`, { evidenceUrl: form.dataset.url || null, note: v.note }, "POST", "Đã trả lại"],
  }[form.id]();
  button.disabled = true;
  const error = await gradingCall(url, body, method, done);
  button.disabled = false;
  if (error) form.querySelector("[data-acc-error]").textContent = error;
}

document.addEventListener("click", async (event) => {
  const hit = (name) => event.target.closest(`[data-${name}]`);
  let el;
  if ((el = hit("score"))) return openScore(+el.dataset.score);
  if (hit("assign")) return openAssign();
  if ((el = hit("evidence"))) return openEvidence(+el.dataset.evidence);
  if ((el = hit("return"))) return openReturn(+el.dataset.return);
  if ((el = hit("approve"))) {
    const id = +el.dataset.approve;
    el.disabled = true;
    const error = await gradingCall(`/api/admin/tasks/${id}/approve`, { evidenceUrl: shownEvidence(id).evidenceUrl }, "POST", "Đã duyệt và cộng điểm");
    el.disabled = false;
    if (error) toast(error);
    return;
  }
  if ((el = hit("cancel-task"))) {
    const id = +el.dataset.cancelTask;
    return askDialog("Hủy việc này?", `<p class="mt-2 text-sm text-muted">Việc bị xóa khỏi danh sách của chuyên viên. Điểm không đổi.</p>`, "Hủy việc", async () => {
      const error = await gradingCall(`/api/admin/tasks/${id}`, null, "DELETE", "Đã hủy việc");
      if (error) toast(error);
    });
  }
});
document.addEventListener("submit", (event) => {
  if (!event.target.id.startsWith("g-")) return;
  event.preventDefault();
  submitGrading(event.target);
});
addEventListener("hashchange", async () => {
  if (!me || location.hash !== "#danh-gia") return;
  try { await refreshGrading(); } catch { toast("Chưa cập nhật được dữ liệu"); }
});
