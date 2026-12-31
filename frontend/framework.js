// ===== MÀN KHUNG NĂNG LỰC =====
// Chuyên viên: xem khung và điểm của mình. Quản trị: xem mọi phiên bản, sửa bản nháp, ban hành.
let FRAMEWORK = { version: "", publishedOn: "" };
let VERSIONS = [], DRAFT = null, dirty = false, fwBusy = false;
let fwView = "current"; // "current", "draft", hoặc khung cũ đã tải về
const levelRange = ([from, to]) => `${from}–${to === 100 ? 100 : to - 1}`;
const fullDate = (iso) => iso.split("-").reverse().join("/");
const reviewBadge = () => badge(TODO_ST.wait, "Cần xem lại");

function frameworkPage() {
  if (role === "user") return frameworkView(otherFw ?? { ...FRAMEWORK, areas: AREAS, levels: LEVELS, score: SCORE });
  const bars = versionBar() + groupBar(true); // "Phiên bản" ở trên, "Nhóm" ở dưới
  if (fwView === "draft" && DRAFT) return bars + draftView();
  return bars + frameworkView(fwView.areas ? fwView : { ...FRAMEWORK, areas: AREAS, levels: LEVELS });
}

// score có giá trị: kèm điểm của một người.
function frameworkView({ version, publishedOn, areas, levels, score }, scoreLabel = "Điểm của bạn", levelLabel = "mức của bạn") {
  if (!areas.length) return `<section class="${CARD} p-6 text-center text-sm text-muted">Nhóm này chưa có khung năng lực</section>`;
  const mine = score !== undefined, current = mine ? levels.find(([f, t]) => score >= f && (score < t || t === 100)) : null;
  const total = sum(areas.map((a) => a.max)), count = sum(areas.map((a) => a.items.length));
  const points = (got, max) => (mine ? `${got}/${max}` : `${max} điểm`);
  const unratedHere = (area, name) => mine && role === "user" && UNRATED.has(gradeKey(area, name));
  return `<section class="${CARD} p-5 sm:p-6">
    <div class="flex flex-wrap items-end justify-between gap-4">
      <div><h2 class="text-base font-semibold text-foreground">Phiên bản ${esc(version)}</h2><p class="mt-1 text-sm text-muted">Ban hành ${fullDate(publishedOn)} · ${areas.length} lĩnh vực, ${count} tiêu chí</p></div>
      <p class="text-sm text-muted">${mine ? scoreLabel : "Tổng điểm"} <b class="ml-1 text-lg font-semibold tabular-nums text-foreground">${mine ? score : total}</b>${mine ? `/${total}` : ""}</p></div>
    <h3 class="mt-5 border-t border-border pt-5 text-sm font-medium text-foreground">Mốc điểm</h3>
    <ul class="mt-3 grid grid-cols-1 gap-2 @2xl:grid-cols-5">${levels.map((l) => `<li ${l === current ? 'aria-current="true"' : ""} class="flex items-center justify-between gap-2 rounded-xl px-3 py-2 text-sm @2xl:flex-col @2xl:items-start @2xl:gap-1 ${l === current ? "bg-primary-light text-primary" : "bg-background text-foreground"}"><span class="font-medium">${esc(l[2])}${l === current ? `<span class="font-normal"> · ${levelLabel}</span>` : ""}</span><span class="tabular-nums ${l === current ? "" : "text-muted"}">${levelRange(l)}</span></li>`).join("")}</ul>
  </section>
  <div class="grid grid-cols-1 gap-3 @3xl:grid-cols-2">${areas.map((a) => `<section data-block="fw-${a.id}" class="${CARD} px-5 pt-5 pb-2 sm:px-6">
    <header class="flex items-center gap-3">${areaIcon(a)}<h2 class="min-w-0 flex-1 text-base font-semibold text-foreground">${esc(a.name)}</h2><span class="text-sm font-medium whitespace-nowrap tabular-nums text-foreground">${points(a.got, a.max)}</span></header>
    ${mine ? `<div class="mt-4">${bar(a.got, a.max)}</div>` : ""}
    <ul class="mt-2 divide-y divide-border">${a.items.map(([name, got, max, review]) => `<li class="flex items-start justify-between gap-4 py-3 text-sm"><span class="min-w-0 wrap-anywhere text-foreground">${esc(name)}</span><span class="flex items-center gap-2 whitespace-nowrap tabular-nums text-muted">${mine && review ? reviewBadge() : ""}${unratedHere(a.id, name) ? "Chưa đánh giá" : points(got, max)}</span></li>`).join("")}</ul></section>`).join("")}</div>`;
}

// ===== QUẢN TRỊ: CHỌN PHIÊN BẢN =====
function versionBar() {
  const on = fwView.areas ? fwView.version : fwView;
  const option = (value, label, selected) => `<option value="${value}" ${selected ? "selected" : ""}>${esc(label)}</option>`;
  return `<div class="flex flex-wrap items-center gap-2"><label class="mr-auto flex items-center gap-2 text-sm text-muted">Phiên bản
      <select id="fw-version" class="h-10 cursor-pointer rounded-xl border border-border-strong bg-surface px-3 text-sm text-foreground">
        ${DRAFT ? option("draft", `Bản nháp ${DRAFT.version}`, on === "draft") : ""}
        ${VERSIONS.map((v, i) => option(i ? v.id : "current", `${v.label} · ${i ? "bản cũ" : "đang áp dụng"}`, i ? on === v.label : on === "current")).join("")}</select></label>
    ${fwView === "draft" ? "" : btn("primary", DRAFT ? "Sửa tiếp bản nháp" : "Chỉnh sửa", "pencil", "data-fw-edit")}</div>`;
}

// ===== QUẢN TRỊ: BẢN NHÁP =====
const INPUT = "h-10 min-w-0 rounded-xl border border-border-strong bg-surface px-3 text-sm text-foreground";
const ICONS = [["monitor", "Máy tính"], ["database", "Dữ liệu"], ["messages-square", "Trao đổi"], ["pen-line", "Soạn thảo"], ["shield-check", "Khiên"], ["lightbulb", "Bóng đèn"], ["briefcase", "Cặp công việc"], ["graduation-cap", "Mũ tốt nghiệp"], ["users", "Nhóm người"], ["chart-column", "Biểu đồ"], ["globe", "Toàn cầu"], ["file-text", "Tài liệu"]];
const COLORS = [["base", "Xanh ngọc"], ["create", "Tím"], ["apply", "Hồng tím"]];
const MAX_LEVELS = 8, MAX_AREAS = 20;
const draftTotal = () => sum(DRAFT.areas.flatMap((a) => a.criteria.map((c) => c.maxPoints || 0)));
function draftProblem() {
  const items = DRAFT.areas.flatMap((a) => a.criteria), names = items.map((c) => c.name.trim().toLowerCase());
  const twice = items.find((c, i) => names[i] && names.indexOf(names[i]) !== i);
  if (names.includes("")) return "Có tiêu chí chưa đặt tên";
  if (twice) return `Hai tiêu chí trùng tên “${twice.name.trim()}”`;
  if (items.some((c) => !Number.isInteger(c.maxPoints) || c.maxPoints < 1 || c.maxPoints > 100)) return "Điểm mỗi tiêu chí phải là số nguyên từ 1 đến 100";
  const areaNames = DRAFT.areas.map((a) => a.name.trim().toLowerCase());
  if (areaNames.includes("")) return "Có lĩnh vực chưa đặt tên";
  if (new Set(areaNames).size < areaNames.length) return "Hai lĩnh vực trùng tên";
  if (DRAFT.levels.some((l) => !l.name.trim())) return "Có mốc điểm chưa đặt tên";
  if (new Set(DRAFT.levels.map((l) => l.name.trim().toLowerCase())).size < DRAFT.levels.length) return "Hai mốc điểm trùng tên";
  if (DRAFT.levels.some((l, i) => i && !(Number.isInteger(l.minPoints) && l.minPoints > DRAFT.levels[i - 1].minPoints && l.minPoints <= 100))) return "Các mốc điểm phải tăng dần, tối đa 100";
  return "";
}
// Chỉ chặn ban hành; vẫn lưu nháp được.
function draftGap() {
  const empty = DRAFT.areas.find((a) => !a.criteria.length), gap = draftTotal() - 100;
  if (empty) return `Lĩnh vực “${empty.name || "mới"}” chưa có tiêu chí nào`;
  return gap > 0 ? `Thừa ${gap} điểm, cần giảm về 100` : gap < 0 ? `Thiếu ${-gap} điểm để đủ 100` : "";
}
function draftStatus() {
  const problem = draftProblem(), gap = draftGap(), total = draftTotal();
  return `<div class="min-w-0 flex-1 basis-56"><h2 class="text-base font-semibold text-foreground">Bản nháp ${esc(DRAFT.version)} · <span class="tabular-nums ${total === 100 ? "" : "text-(--error-strong)"}">${total}/100 điểm</span></h2>
      <p class="mt-1 text-sm ${problem || gap ? "text-(--error-strong)" : "text-muted"}">${esc(problem || gap || (dirty ? "Có thay đổi chưa lưu" : "Đã lưu. Chuyên viên vẫn thấy bản đang áp dụng."))}</p></div>
    <div class="flex flex-wrap gap-2">${btn("ghost", "Bỏ bản nháp", "", `data-fw-discard ${fwBusy ? "disabled" : ""}`)}${btn("outline", "Lưu nháp", "", `data-fw-save ${problem || !dirty || fwBusy ? "disabled" : ""}`)}${btn("primary", "Ban hành", "", `data-fw-publish ${problem || gap || fwBusy ? "disabled" : ""}`)}</div>`;
}
function draftView() {
  const lock = fwBusy ? "disabled" : "";
  const row = (c, a, i) => `<li class="flex items-center gap-2 py-2"><input data-crit="${a},${i}" data-field="name" value="${esc(c.name)}" ${lock} maxlength="200" aria-label="Tên tiêu chí" placeholder="Tên tiêu chí" class="${INPUT} flex-1">
    <input data-crit="${a},${i}" data-field="maxPoints" value="${c.maxPoints ?? ""}" ${lock} type="number" min="1" max="100" aria-label="Điểm tối đa" class="${INPUT} w-18 text-right tabular-nums">
    <button type="button" data-crit-del="${a},${i}" ${lock} aria-label="Xóa tiêu chí ${esc(c.name)}" title="Xóa tiêu chí" class="grid size-10 shrink-0 cursor-pointer place-items-center rounded-xl text-muted hover:bg-item-hover hover:text-foreground">${ic("trash-2")}</button></li>`;
  const trash = (attr, label) => `<button type="button" ${attr} ${lock} aria-label="${label}" title="${label}" class="grid size-10 shrink-0 cursor-pointer place-items-center rounded-xl text-muted hover:bg-item-hover hover:text-foreground disabled:cursor-not-allowed disabled:opacity-40">${ic("trash-2")}</button>`;
  const pick = (n, field, label, options, value) => `<select data-darea="${n}" data-field="${field}" ${lock} aria-label="${label}" class="${INPUT} flex-1 cursor-pointer">${options.map(([v, text]) => `<option value="${v}" ${v === value ? "selected" : ""}>${text}</option>`).join("")}</select>`;
  return `<section id="draft-status" class="${CARD} sticky top-2 z-10 flex flex-wrap items-center gap-3 p-4 sm:px-6">${draftStatus()}</section>
  <section class="${CARD} p-5 sm:p-6"><h2 class="text-base font-semibold text-foreground">Mốc điểm</h2><p class="mt-1 text-sm text-muted">Điểm thấp nhất để đạt từng mức. Tối đa ${MAX_LEVELS} mức.</p>
    <ul class="mt-3 grid grid-cols-1 gap-x-10 gap-y-2 @3xl:grid-cols-2">${DRAFT.levels.map((l, i) => `<li class="flex gap-2"><input data-level="${i}" data-field="name" value="${esc(l.name)}" ${lock} maxlength="50" aria-label="Tên mức" placeholder="Tên mức" class="${INPUT} flex-1"><input data-level="${i}" data-field="minPoints" value="${l.minPoints ?? ""}" ${i ? lock : "disabled"} type="number" min="0" max="100" aria-label="Điểm từ" class="${INPUT} w-18 text-right tabular-nums disabled:bg-background disabled:text-muted">${i ? trash(`data-level-del="${i}"`, "Xóa mốc " + esc(l.name)) : '<span class="size-10 shrink-0"></span>'}</li>`).join("")}</ul>
    <div class="mt-2">${btn("ghost", "Thêm mốc", "plus", `data-level-add ${DRAFT.levels.length >= MAX_LEVELS ? "disabled" : lock}`)}</div></section>
  <div class="grid grid-cols-1 gap-3 @3xl:grid-cols-2">${DRAFT.areas.map((a, n) => `<section data-draft-area="${n}" class="${CARD} px-5 pt-5 pb-3 sm:px-6">
    <header class="flex items-center gap-2">${areaIcon(a)}<input data-darea="${n}" data-field="name" value="${esc(a.name)}" ${lock} maxlength="100" aria-label="Tên lĩnh vực" placeholder="Tên lĩnh vực" class="${INPUT} flex-1 font-semibold">${trash(`data-darea-del="${n}"`, "Xóa lĩnh vực " + esc(a.name))}</header>
    <div class="mt-2 flex items-center gap-2">${pick(n, "icon", "Biểu tượng", ICONS, a.icon)}${pick(n, "group", "Màu", COLORS, a.group)}<span data-area-total="${n}" class="w-16 text-right text-sm font-medium whitespace-nowrap tabular-nums">${areaTotal(a)} điểm</span></div>
    <ul class="mt-2">${a.criteria.map((c, i) => row(c, n, i)).join("")}</ul>
    ${btn("ghost", "Thêm tiêu chí", "plus", `data-crit-add="${n}" ${lock}`)}</section>`).join("")}</div>
  <div>${btn("outline", "Thêm lĩnh vực", "plus", `data-darea-add ${DRAFT.areas.length >= MAX_AREAS ? "disabled" : lock}`)}</div>`;
}
const areaTotal = (a) => sum(a.criteria.map((c) => c.maxPoints || 0));

async function loadVersions() {
  const { published, draft } = await getJson(inGroup("/api/admin/versions"));
  VERSIONS = published;
  DRAFT = draft;
  dirty = false;
}
/** Trả về phản hồi khi thành công; lỗi thì báo lý do và trả null. */
async function draftCall(url, body, method) {
  fwBusy = true;
  render();
  const response = await send(url, body && JSON.stringify(body), body && "application/json", method).catch(() => null);
  fwBusy = false;
  if (response?.ok) return response;
  render();
  toast(!response ? "Không kết nối được máy chủ, thử lại"
    : response.status === 409 ? "Người khác vừa sửa bản nháp. Tải lại trang để xem bản mới."
    : response.status === 401 ? "Phiên đăng nhập đã hết. Tải lại trang để đăng nhập lại."
    : "Chưa làm được, kiểm tra lại nội dung bản nháp");
  return null;
}
async function saveDraft() {
  const { revision, areas, levels } = DRAFT;
  const response = await draftCall(inGroup("/api/admin/draft"), { revision, levels, areas }, "PUT");
  if (!response) return false;
  DRAFT = await response.json();
  dirty = false;
  render();
  return true;
}
async function editFramework() {
  if (!DRAFT) {
    const response = await draftCall(inGroup("/api/admin/draft"));
    if (!response) return;
    DRAFT = await response.json();
  }
  fwView = "draft";
  render();
}
async function viewVersion(value) {
  if (value === "draft" || value === "current") fwView = value;
  else {
    try {
      const old = await getJson("/api/admin/versions/" + value);
      fwView = { version: old.version, publishedOn: old.publishedOn, areas: toAreas(old.areas), levels: toLevels(old.levels) };
    } catch { toast("Không tải được phiên bản này, thử lại"); }
  }
  render();
}

function askDialog(title, body, yes, onYes) {
  const dialog = document.getElementById("confirm");
  dialog.innerHTML = `<h2 class="text-lg font-semibold">${title}</h2>${body}
    <form method="dialog" class="mt-6 flex justify-end gap-2"><button class="${B.outline}">${yes ? "Hủy" : "Đóng"}</button>${yes ? `<button value="yes" class="${B.primary}">${yes}</button>` : ""}</form>`;
  dialog.returnValue = "";
  dialog.onclose = () => { if (dialog.returnValue === "yes") onYes(); };
  dialog.showModal();
}
const askDiscard = () => askDialog(`Bỏ bản nháp ${esc(DRAFT.version)}?`, `<p class="mt-2 text-sm text-muted">Mọi thay đổi trong bản nháp sẽ mất, không lấy lại được. Khung đang áp dụng không đổi.</p>`, "Bỏ bản nháp", async () => {
  if (!(await draftCall(inGroup(`/api/admin/draft?revision=${DRAFT.revision}`), null, "DELETE"))) return;
  DRAFT = null; dirty = false; fwView = "current";
    await loadProposals().catch(() => {}); // đề xuất trong bản nháp quay lại trạng thái đã duyệt
  render();
  toast("Đã bỏ bản nháp");
});
async function askPublishDraft() {
  if (dirty && !(await saveDraft())) return;
  let review;
  try { review = await getJson(inGroup("/api/admin/draft/review")); } catch { return toast("Không tải được danh sách thay đổi, thử lại"); }
  // Lưu xong mà bản trên máy chủ đã khác: không cho ban hành thứ chưa nhìn thấy.
  if (review.revision !== DRAFT.revision) return toast("Người khác vừa sửa bản nháp. Tải lại trang để xem bản mới.");
  const show = { ADD: (c) => `${c.points} điểm`, DELETE: (c) => `${c.oldPoints} điểm`, EDIT: (c) => (c.oldPoints === c.points ? `${c.points} điểm` : `${c.oldPoints} → ${c.points} điểm`) };
  const kinds = { ADD: "add", EDIT: "edit", DELETE: "del" };
  const line = (tag, text, note, right) => `<li class="flex items-start gap-3 py-3 text-sm">${tag}<span class="min-w-0 flex-1 wrap-anywhere">${text}${note ? `<span class="block text-muted">${note}</span>` : ""}</span><span class="whitespace-nowrap tabular-nums text-muted">${right}</span></li>`;
  const rows = review.changes.map((c) => line(kind({ k: kinds[c.kind] }), esc(c.name), c.kind === "EDIT" && c.oldName !== c.name ? `Tên cũ: ${esc(c.oldName)}` : esc(c.area), show[c.kind](c)));
  const areaRows = DRAFT.areas.flatMap((a) => {
    const old = AREAS.find((x) => x.id === a.code), title = `Lĩnh vực ${esc(a.name)}`;
    if (!old) return [line(kind({ k: "add" }), title, "", `${areaTotal(a)} điểm`)];
    const notes = [old.name !== a.name && `Tên cũ: ${esc(old.name)}`, (old.icon !== a.icon || old.group !== a.group) && "Đổi biểu tượng hoặc màu"].filter(Boolean);
    return notes.length ? [line(kind({ k: "edit" }), title, notes.join(" · "), "")] : [];
  }).concat(AREAS.filter((x) => !DRAFT.areas.some((a) => a.code === x.id)).map((x) => line(kind({ k: "del" }), `Lĩnh vực ${esc(x.name)}`, "", `${x.max} điểm`)));
  rows.unshift(...areaRows);
  for (const l of DRAFT.levels) {
    const old = LEVELS.find(([, , name]) => name === l.name);
    if (!old) rows.push(line(kind({ k: "add" }), `Mốc ${esc(l.name)}`, "", `từ ${l.minPoints}`));
    else if (old[0] !== l.minPoints) rows.push(line(kind({ k: "edit" }), `Mốc ${esc(l.name)}`, "", `từ ${old[0]} → ${l.minPoints}`));
  }
  for (const [from, , name] of LEVELS) if (!DRAFT.levels.some((l) => l.name === name)) rows.push(line(kind({ k: "del" }), `Mốc ${esc(name)}`, "", `từ ${from}`));
  if (!rows.length) return askDialog("Bản nháp chưa có thay đổi nào", `<p class="mt-2 text-sm text-muted">Sửa ít nhất một tiêu chí hoặc mốc điểm rồi ban hành.</p>`);
  const effects = ["Tiêu chí được giữ lại vẫn giữ điểm và việc đang mở, kể cả khi đổi tên.",
    review.loweredScores && `${review.loweredScores} điểm vượt mức tối đa mới sẽ hạ xuống và đánh dấu “Cần xem lại”.`,
    review.droppedTasks && `${review.droppedTasks} việc đang mở thuộc tiêu chí bị xóa sẽ không còn hiện.`,
    review.lostScoreUsers && `${review.lostScoreUsers} người đang có điểm ở tiêu chí bị xóa sẽ mất phần điểm đó.`].filter(Boolean);
  askDialog(`Ban hành khung ${esc(DRAFT.version)} cho nhóm “${esc(groupName(groupId))}”?`, `<ul class="mt-3 max-h-[40dvh] divide-y divide-border overflow-y-auto">${rows.join("")}</ul>
    <ul class="mt-3 flex list-disc flex-col gap-1 border-t border-border pt-4 pl-5 text-sm text-muted">${effects.map((e) => `<li>${e}</li>`).join("")}</ul>`, "Ban hành", async () => {
    const version = DRAFT.version;
    if (!(await draftCall(inGroup(`/api/admin/draft/publish?revision=${review.revision}`)))) return;
    fwView = "current";
    try { await loadAdmin(); } catch { return showLoadError(); }
    render();
    toast(`Đã ban hành khung ${version}`);
  });
}

// Gõ chữ thì chỉ cập nhật dòng trạng thái, không vẽ lại ô đang gõ.
document.addEventListener("input", ({ target }) => {
  const { crit, level, darea, field } = target.dataset;
  if (crit === undefined && level === undefined && darea === undefined) return;
  const [a, i] = (crit ?? "0,0").split(",");
  const item = darea !== undefined ? DRAFT.areas[darea] : crit === undefined ? DRAFT.levels[level] : DRAFT.areas[a].criteria[i];
  item[field] = field === "maxPoints" || field === "minPoints" ? (target.value === "" ? null : Number(target.value)) : target.value;
  dirty = true;
  if (field === "icon" || field === "group") return render(); // ô biểu tượng đổi theo
  document.getElementById("draft-status").innerHTML = draftStatus();
  if (crit !== undefined) document.querySelector(`[data-area-total="${a}"]`).textContent = `${areaTotal(DRAFT.areas[a])} điểm`;
});
document.addEventListener("change", ({ target }) => { if (target.id === "fw-version") viewVersion(target.value); });
document.addEventListener("click", (event) => {
  const hit = (name) => event.target.closest(`[data-${name}]`);
  let el;
  if (hit("fw-edit")) return editFramework();
  if (hit("fw-save")) return saveDraft();
  if (hit("fw-publish")) return askPublishDraft();
  if (hit("fw-discard")) return askDiscard();
  const changed = () => { dirty = true; render(); };
  if (hit("level-add")) {
    DRAFT.levels.push({ name: "", minPoints: Math.min(100, (DRAFT.levels.at(-1).minPoints ?? 0) + 5) });
    changed();
    document.querySelector(`[data-level="${DRAFT.levels.length - 1}"]`).focus();
  } else if ((el = hit("level-del"))) {
    DRAFT.levels.splice(+el.dataset.levelDel, 1);
    changed();
  } else if (hit("darea-add")) {
    DRAFT.areas.push({ code: null, name: "", icon: "briefcase", group: "apply", criteria: [] });
    changed();
    document.querySelector(`[data-darea="${DRAFT.areas.length - 1}"][data-field="name"]`).focus();
  } else if ((el = hit("darea-del"))) {
    const n = +el.dataset.dareaDel, area = DRAFT.areas[n];
    const remove = () => { DRAFT.areas.splice(n, 1); changed(); };
    if (!area.criteria.length) return remove();
    askDialog(`Xóa lĩnh vực “${esc(area.name)}”?`, `<p class="mt-2 text-sm text-muted">${area.criteria.length} tiêu chí trong lĩnh vực này cũng bị xóa khỏi bản nháp. Khung đang áp dụng chỉ đổi khi bạn ban hành.</p>`, "Xóa lĩnh vực", remove);
  } else if ((el = hit("crit-add"))) {
    const area = el.dataset.critAdd, list = DRAFT.areas[area].criteria;
    list.push({ originId: null, name: "", maxPoints: 1 });
    dirty = true;
    render();
    document.querySelector(`[data-crit="${area},${list.length - 1}"]`).focus();
  } else if ((el = hit("crit-del"))) {
    const [area, i] = el.dataset.critDel.split(",");
    DRAFT.areas[area].criteria.splice(i, 1);
    dirty = true;
    render();
  }
});
addEventListener("beforeunload", (event) => { if (dirty) event.preventDefault(); });
