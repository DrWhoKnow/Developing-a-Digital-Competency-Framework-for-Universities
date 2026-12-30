// ===== MÀN DUYỆT ĐỀ XUẤT (admin) =====
// Đề xuất lưu ở máy chủ. Đề xuất đã duyệt được đưa vào bản nháp khung; ban hành ở mục Khung năng lực.
let TARGETS = []; // tiêu chí đang áp dụng của mọi nhóm: { group, key, areaCode, name, maxPoints }
let PAREAS = [], TOTALS = []; // lĩnh vực của mọi nhóm; tổng điểm từng nhóm nếu áp dụng
let current = 0;
let propFilter = 0; // 0: mọi nhóm
const PKIND = { ADD: "add", EDIT: "edit", DELETE: "del" };
const pending = () => PROPS.filter((p) => p.status === "WAITING").length;
const inScope = (p) => !propFilter || p.targets.some((t) => t.group === propFilter);
const shownProps = () => PROPS.filter(inScope);
const criterionOf = (key, group) => TARGETS.find((t) => t.key === key && t.group === group);
const areaIn = (code, group) => PAREAS.find((a) => a.code === code && a.of === group) ?? PAREAS.find((a) => a.code === code);
const toApply = () => PROPS.filter((p) => p.status === "APPROVED" && p.targets.some((t) => !t.draft && (!propFilter || t.group === propFilter)));
const unique = (list, key) => [...new Map(list.map((x) => [x[key], x])).values()];
async function loadProposals() {
  const { proposals, criteria, areas, totals } = await getJson("/api/admin/proposals");
  fill(PROPS, proposals);
  fill(TARGETS, criteria);
  PAREAS = areas.map((a) => ({ of: a.group, code: a.code, name: a.name, icon: a.icon, group: a.color })); // group: nhóm màu, như areaIcon cần
  TOTALS = totals;
  if (!GROUPS.some((g) => g.id === propFilter)) propFilter = 0;
  if (!shownProps().some((p) => p.id === current)) current = (shownProps().find((p) => p.status === "WAITING") || shownProps()[0])?.id ?? 0;
}

function summary() {
  const list = shownProps(), left = list.filter((p) => p.status === "WAITING").length, approved = list.filter((p) => p.status === "APPROVED").length;
  const option = (id, name) => `<option value="${id}" ${id === propFilter ? "selected" : ""}>${esc(name)}</option>`;
  const total = ({ group, total, draft }) => {
    const off = total - 100;
    return `<li class="rounded-xl bg-background p-3"><p class="text-sm wrap-anywhere text-muted">${esc(groupName(group))}${draft ? ` · bản nháp ${esc(draft)}` : ""}</p>
      <p class="mt-1 flex flex-wrap items-baseline gap-x-2"><b class="text-lg font-semibold tabular-nums text-foreground">${total}/100</b><span class="text-sm ${off ? "text-(--warning)" : "text-(--success)"}">${off ? `${off > 0 ? "Dư" : "Thiếu"} ${Math.abs(off)} điểm` : "Đủ 100 điểm"}</span></p></li>`;
  };
  const apply = propFilter ? "Đưa vào bản nháp" : "Đưa vào bản nháp mọi nhóm";
  return `<div class="flex flex-wrap items-center gap-2"><label class="mr-auto flex min-w-0 items-center gap-2 text-sm text-muted">Nhóm
      <select id="prop-filter" class="h-10 min-w-0 cursor-pointer rounded-xl border border-border-strong bg-surface px-3 text-sm text-foreground">${option(0, "Tất cả nhóm")}${GROUPS.map((g) => option(g.id, g.name)).join("")}</select></label>
    ${btn("outline", "Thêm đề xuất", "plus", "data-prop-new")}${btn("primary", apply, "", toApply().length ? "data-prop-apply" : `disabled title="Duyệt ít nhất một đề xuất trước"`)}</div>
  <section class="${CARD} p-4 sm:p-5"><h2 class="text-base font-semibold text-foreground">Đề xuất sửa khung</h2>
    <p class="mt-1 text-sm text-muted">${left ? `Còn ${left} đề xuất chờ duyệt` : "Không có đề xuất nào chờ duyệt"} · ${approved} đã duyệt. Tổng điểm nếu áp dụng; lệch 100 thì cân trong bản nháp.</p>
    <ul class="mt-3 grid grid-cols-1 gap-2 @lg:grid-cols-3">${TOTALS.filter((t) => !propFilter || t.group === propFilter).map(total).join("")}</ul></section>`;
}

// Văn bản mẫu: đoạn trích được tô nếu còn đề xuất dẫn đúng điều khoản đó.
const docPane = () => `<section class="${CARD} hidden p-6 lg:block">
  <header class="mb-5 flex items-center justify-between gap-3"><h2 class="text-base font-semibold text-foreground">Văn bản mẫu</h2><span class="text-sm whitespace-nowrap text-muted">Số 00/QĐ-MẪU</span></header>
  <div class="flex max-w-[65ch] flex-col gap-6 text-sm leading-7 text-foreground">${DOC.map(([heading, lines]) => `<div><h3 class="mb-1 font-semibold">${heading}</h3>${lines.map(([lead, ref, text]) => {
    const p = ref && shownProps().find((x) => x.ref === ref);
    if (!p) return `<p class="mt-2">${lead}${text || ""}</p>`;
    return `<p class="mt-2">${lead}<mark data-pick="${p.id}" class="cursor-pointer rounded px-1 py-0.5 text-foreground ${current === p.id ? "bg-(--mark-on) outline outline-primary" : "bg-(--mark)"}">${text}</mark></p>`;
  }).join("")}</div>`).join("")}</div></section>`;

// Vì sao đề xuất không còn áp được cho một nhóm (khung đã đổi sau khi đề xuất được tạo).
const broken = (p, group) => (p.kind !== "ADD" && !criterionOf(p.key, group) ? "không còn tiêu chí này"
  : p.kind !== "DELETE" && !PAREAS.some((a) => a.code === p.areaCode && a.of === group) ? "không còn lĩnh vực này" : "");

function card(p) {
  const groups = p.targets.map((t) => t.group), view = propFilter || groups[0];
  const old = p.key ? criterionOf(p.key, view) ?? TARGETS.find((t) => t.key === p.key) : null;
  const code = p.areaCode ?? old?.areaCode, area = areaIn(code, view);
  // Mức cũ khác nhau giữa các nhóm thì không ghi một con số chung.
  const olds = [...new Set(groups.map((g) => criterionOf(p.key, g)?.maxPoints))], was0 = olds.length === 1 ? olds[0] : undefined;
  const points = p.kind === "ADD" ? `+${p.points}` : p.kind === "DELETE" ? `${was0 ?? "?"} → 0` : was0 !== undefined && was0 !== p.points ? `${was0} → ${p.points}` : p.points;
  const was = p.kind === "EDIT" && old ? [old.name !== p.name && `Tên cũ: ${esc(old.name)}`, old.areaCode !== p.areaCode && `Chuyển từ ${esc(areaIn(old.areaCode, view)?.name ?? "")}`].filter(Boolean) : [];
  const locked = p.targets.some((t) => t.draft), ok = "bg-(--success-bg) text-(--success)";
  const actions = p.status === "APPLIED" ? badge(ok, "Đã đưa vào bản nháp", "check")
    : locked ? badge(ok, "Đã duyệt, một phần đã vào bản nháp", "check")
      : p.status === "WAITING" ? `${btn("primary", "Duyệt", "check", `data-decide="APPROVED,${p.id}"`)}${btn("ghost", "Từ chối", "", `data-decide="REJECTED,${p.id}"`)}`
        : `${p.status === "APPROVED" ? badge(ok, "Đã duyệt", "check") : badge("bg-(--neutral-bg) text-(--neutral)", "Đã từ chối")}${btn("ghost", "Hoàn tác", "", `data-decide="WAITING,${p.id}"`)}`;
  const tools = locked ? "" : `<span class="ml-auto flex gap-1">${btn("outline", "Chỉnh", "pencil", `data-prop-edit="${p.id}"`)}<button type="button" data-prop-del="${p.id}" aria-label="Xóa đề xuất" title="Xóa đề xuất" class="grid size-10 cursor-pointer place-items-center rounded-xl text-muted hover:bg-item-hover hover:text-foreground">${ic("trash-2")}</button></span>`;
  const chips = p.targets.map((t) => `<li class="rounded-lg bg-background px-2 py-1 text-xs wrap-anywhere text-foreground">${esc(groupName(t.group))}${t.draft ? `<span class="text-muted"> · bản nháp ${esc(t.draft)}</span>` : ""}</li>`).join("");
  const warns = [p.note, ...p.targets.filter((t) => !t.draft && broken(p, t.group)).map((t) => `Nhóm ${groupName(t.group)} ${broken(p, t.group)}`)].filter(Boolean);
  return `<article data-pick="${p.id}" ${current === p.id ? 'aria-current="true"' : ""} class="flex cursor-pointer flex-col gap-3 rounded-2xl bg-surface p-4 shadow-card ${current === p.id ? "ring-2 ring-primary" : "ring-1 ring-black/3"}">
    <div class="flex flex-wrap items-center gap-2">${kind({ k: PKIND[p.kind] })}${area ? `${areaIcon(area, "size-6 rounded-md", "size-3.5")}<span class="min-w-0 text-sm text-muted">${esc(area.name)}</span>` : ""}<span class="ml-auto text-sm font-medium whitespace-nowrap tabular-nums text-foreground">${points} điểm</span></div>
    <div><h3 class="text-base font-medium wrap-anywhere text-foreground">${esc(p.name ?? old?.name ?? "Tiêu chí không còn trong khung")}</h3>${was.map((w) => `<p class="text-sm text-muted">${w}</p>`).join("")}</div>
    <div class="flex flex-wrap items-center gap-2"><span class="text-sm text-muted">Áp dụng cho</span><ul class="flex min-w-0 flex-wrap gap-1">${chips}</ul></div>
    <p class="text-sm text-muted">${p.source === "AI" ? "Máy đề xuất" : "Quản trị nhập"}${p.ref ? ` · Căn cứ: ${esc(p.ref)}` : ""}</p>
    ${p.quote ? `<p class="border-l-2 border-border-strong pl-3 text-sm text-muted lg:hidden">${esc(p.quote)}</p>` : ""}
    ${warns.map((w) => `<p class="flex items-start gap-2 text-sm text-(--warning)">${ic("triangle-alert", "mt-0.5 size-4")}<span>${esc(w)}</span></p>`).join("")}
    <div class="flex flex-wrap items-center gap-2">${actions}${tools}</div></article>`;
}
const reviewPage = () => summary() + `<div class="grid grid-cols-1 items-start gap-3 lg:grid-cols-[minmax(0,1fr)_420px]">${docPane()}
  <section class="flex min-w-0 flex-col gap-3">${shownProps().map(card).join("") || `<p class="${CARD} p-6 text-center text-sm text-muted">Chưa có đề xuất nào. Bấm “Thêm đề xuất” để tự nhập.</p>`}</section></div>`;

// ===== FORM THÊM, CHỈNH =====
const BOX = "mt-1 h-10 w-full rounded-xl border border-border-strong bg-surface px-3 text-sm text-foreground";
const STAR = `<span aria-hidden="true" class="text-(--error-strong)"> *</span>`; // ô bắt buộc; máy chủ kiểm khi lưu
const field = (label, control, attr = "") => `<label class="block text-sm font-medium" ${attr}>${label}${control}</label>`;
function openForm(p) {
  const dialog = document.getElementById("confirm");
  const option = (value, label, on) => `<option value="${value}" ${on ? "selected" : ""}>${esc(label)}</option>`;
  const chosen = p ? p.targets.map((t) => t.group) : [propFilter || groupId];
  const criteria = unique(TARGETS, "key"), areas = unique(PAREAS, "code");
  dialog.innerHTML = `<h2 class="text-lg font-semibold">${p ? "Chỉnh đề xuất" : "Thêm đề xuất"}</h2>
    <form id="prop-form" data-id="${p?.id ?? ""}" class="mt-4 flex max-h-[70dvh] flex-col gap-3 overflow-y-auto px-1">
      ${field("Loại" + STAR, `<select name="kind" aria-required="true" class="${BOX}">${[["ADD", "Thêm tiêu chí"], ["EDIT", "Sửa tiêu chí"], ["DELETE", "Xóa tiêu chí"]].map(([v, l]) => option(v, l, v === p?.kind)).join("")}</select>`)}
      ${field("Tiêu chí đang áp dụng" + STAR, `<select name="key" aria-required="true" class="${BOX}"><option value="">Chọn tiêu chí</option>${areas.map((a) => `<optgroup label="${esc(a.name)}">${criteria.filter((t) => t.areaCode === a.code).map((t) => option(t.key, t.name, t.key === p?.key)).join("")}</optgroup>`).join("")}</select>`, 'data-for="EDIT DELETE"')}
      ${field("Lĩnh vực" + STAR, `<select name="areaCode" aria-required="true" class="${BOX}">${areas.map((a) => option(a.code, a.name, a.code === p?.areaCode)).join("")}</select>`, 'data-for="ADD EDIT"')}
      ${field("Tên tiêu chí" + STAR, `<input name="name" aria-required="true" maxlength="200" value="${esc(p?.name ?? "")}" class="${BOX}">`, 'data-for="ADD EDIT"')}
      ${field("Điểm tối đa" + STAR, `<input name="points" aria-required="true" type="number" min="1" max="100" value="${p?.points ?? ""}" class="${BOX}">`, 'data-for="ADD EDIT"')}
      <div class="text-sm"><p id="groups-label" class="font-medium">Áp dụng cho${STAR}</p>
        <details data-menu-box id="groups-box" class="group mt-1"><summary aria-describedby="groups-label" class="${BOX} mt-0 flex cursor-pointer list-none items-center gap-2 [&::-webkit-details-marker]:hidden"><span id="groups-value" class="min-w-0 flex-1 truncate"></span>${ic("chevron-down", "size-4 text-muted group-open:rotate-180")}</summary>
          <div class="mt-1 flex max-h-52 flex-col gap-1 overflow-y-auto rounded-xl border border-border bg-surface-overlay p-1 shadow-popover">${GROUPS.map((g) => `<label class="flex min-h-10 cursor-pointer items-center gap-3 rounded-lg px-3 py-2 hover:bg-item-hover has-disabled:cursor-not-allowed has-disabled:text-muted"><input type="checkbox" name="groups" value="${g.id}" ${chosen.includes(g.id) ? "checked" : ""} class="size-4 shrink-0 accent-(--primary)"><span class="min-w-0 wrap-anywhere">${esc(g.name)}</span></label>`).join("")}</div></details>
        <p id="groups-note" class="mt-1 text-muted">Nhóm bị mờ là nhóm không có tiêu chí hoặc lĩnh vực đã chọn.</p></div>
      ${field("Căn cứ (điều, khoản)", `<input name="ref" maxlength="200" value="${esc(p?.ref ?? "")}" class="${BOX}">`)}
      ${field("Đoạn trích văn bản", `<textarea name="quote" maxlength="2000" rows="3" class="${BOX} h-auto py-2">${esc(p?.quote ?? "")}</textarea>`)}
      <p id="prop-error" role="alert" class="text-sm text-(--error-strong) empty:hidden"></p>
      <div class="flex justify-end gap-2"><button type="button" data-prop-cancel class="${B.outline}">Hủy</button><button class="${B.primary}">Lưu</button></div></form>`;
  dialog.onclose = null;
  showFields(dialog.querySelector("form"));
  dialog.showModal();
}
function showFields(form) {
  const { kind, key, areaCode } = form.elements;
  for (const box of form.querySelectorAll("[data-for]")) box.hidden = !box.dataset.for.includes(kind.value);
  for (const box of form.querySelectorAll('[name="groups"]')) {
    const group = +box.value;
    box.disabled = (kind.value !== "ADD" && key.value !== "" && !criterionOf(key.value, group))
      || (kind.value !== "DELETE" && !PAREAS.some((a) => a.code === areaCode.value && a.of === group));
    if (box.disabled) box.checked = false;
  }
  const boxes = [...form.querySelectorAll('[name="groups"]')], picked = boxes.filter((b) => b.checked);
  form.querySelector("#groups-value").textContent = !picked.length ? "Chọn nhóm"
    : picked.length === boxes.length && boxes.length > 1 ? `Tất cả nhóm (${boxes.length})` : picked.map((b) => groupName(+b.value)).join(", ");
  form.querySelector("#groups-note").hidden = !boxes.some((b) => b.disabled);
}
// Esc khi danh sách đang mở chỉ đóng danh sách, không đóng cả hộp thoại.
document.addEventListener("keydown", (event) => {
  const box = event.key === "Escape" && document.querySelector("#groups-box[open]");
  if (box) { event.preventDefault(); box.open = false; box.querySelector("summary").focus(); }
});

/** Gọi API, tải lại danh sách rồi vẽ lại. Lỗi thì trả lý do để nơi gọi hiển thị. */
async function propCall(url, body, method) {
  const response = await send(url, body && JSON.stringify(body), body && "application/json", method).catch(() => null);
  if (!response) return { error: "Không kết nối được máy chủ, thử lại" };
  if (!response.ok) {
    const { message } = await response.json().catch(() => ({}));
    return { error: response.status === 401 ? "Phiên đăng nhập đã hết. Tải lại trang để đăng nhập lại." : message || "Chưa làm được, kiểm tra lại nội dung" };
  }
  const data = response.status === 204 ? null : await response.json();
  await loadProposals().catch(() => {});
  render();
  return { data };
}
async function quickCall(url, body, method) {
  const { error } = await propCall(url, body, method);
  if (error) toast(error);
}
async function applyProposals() {
  if (dirty) return toast("Bản nháp đang có thay đổi chưa lưu. Lưu nháp trước đã.");
  const { data, error } = await propCall("/api/admin/proposals/apply" + (propFilter ? "?group=" + propFilter : ""));
  if (error) return toast(error);
  const names = data.groups.map(groupName).join(", "), one = data.groups.length === 1;
  if (one) groupId = data.groups[0];
  try { await loadAdmin(); } catch { return showLoadError(); }
  if (one) { fwView = "draft"; location.hash = "#khung-nang-luc"; }
  render();
  toast(one ? `Đã đưa vào bản nháp của nhóm ${names}. Kiểm tra rồi ban hành.` : `Đã đưa vào bản nháp của ${data.groups.length} nhóm: ${names}. Mở từng nhóm ở Khung năng lực để ban hành.`);
}

document.addEventListener("click", (event) => {
  const hit = (name) => event.target.closest(`[data-${name}]`);
  let el;
  if (hit("prop-new")) return openForm();
  if ((el = hit("prop-edit"))) return openForm(PROPS.find((p) => p.id === +el.dataset.propEdit));
  if (hit("prop-cancel")) return document.getElementById("confirm").close();
  if (hit("prop-apply")) return applyProposals();
  if ((el = hit("decide"))) { const [status, id] = el.dataset.decide.split(","); return quickCall(`/api/admin/proposals/${id}/status`, { status }); }
  if ((el = hit("prop-del"))) {
    const p = PROPS.find((x) => x.id === +el.dataset.propDel);
    return askDialog("Xóa đề xuất này?", `<p class="mt-2 text-sm text-muted">“${esc(p.name ?? TARGETS.find((t) => t.key === p.key)?.name ?? "")}” sẽ bị xóa hẳn, không lấy lại được. Khung đang áp dụng không đổi.</p>`, "Xóa đề xuất", () => quickCall(`/api/admin/proposals/${p.id}`, null, "DELETE"));
  }
  if ((el = hit("pick")) && current !== +el.dataset.pick) { current = +el.dataset.pick; render(); }
});
document.addEventListener("change", ({ target: input }) => {
  if (input.id === "prop-filter") {
    propFilter = +input.value;
    if (!shownProps().some((p) => p.id === current)) current = shownProps()[0]?.id ?? 0;
    return render();
  }
  const form = input.closest("#prop-form");
  if (!form) return;
  // Chọn tiêu chí để sửa thì điền sẵn nội dung hiện tại và chọn các nhóm có tiêu chí đó.
  const old = input.name === "key" && (criterionOf(input.value, propFilter || groupId) ?? TARGETS.find((t) => t.key === input.value));
  if (old) {
    form.elements.areaCode.value = old.areaCode; form.elements.name.value = old.name; form.elements.points.value = old.maxPoints;
    for (const box of form.querySelectorAll('[name="groups"]')) box.checked = !!criterionOf(input.value, +box.value);
  }
  if (["kind", "key", "areaCode", "groups"].includes(input.name)) showFields(form);
});
document.addEventListener("submit", async (event) => {
  if (event.target.id !== "prop-form") return;
  event.preventDefault();
  const form = event.target, v = Object.fromEntries(new FormData(form)), id = form.dataset.id;
  const body = { ...v, key: v.key || null, points: v.points ? +v.points : null, groups: new FormData(form).getAll("groups").map(Number) };
  const { error } = await propCall("/api/admin/proposals" + (id ? "/" + id : ""), body, id ? "PUT" : "POST");
  if (error) return void (form.querySelector("#prop-error").textContent = error);
  document.getElementById("confirm").close();
  toast("Đã lưu đề xuất");
});
// Quay lại màn này thì lấy danh sách mới (khung có thể vừa đổi).
addEventListener("hashchange", async () => {
  if (!me || role !== "admin" || location.hash !== "#duyet-de-xuat") return;
  try { await loadProposals(); render(); } catch { toast("Chưa cập nhật được đề xuất"); }
});
