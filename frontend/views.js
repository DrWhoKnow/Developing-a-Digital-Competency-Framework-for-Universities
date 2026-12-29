// ===== TRẠNG THÁI =====
let current = 2, areaSel = "at", editing = 0, balanceOpen = false, balanced = false, published = false;
const areaOf = (id) => AREAS.find((a) => a.id === id);
const levelOf = (score) => LEVELS.find(([f, t]) => score >= f && (score < t || t === 100));
const nextLevel = () => LEVELS.find(([f]) => f > SCORE);
const delta = (p) => p.to - p.from;
const signed = (n) => (n > 0 ? "+" + n : n < 0 ? "−" + -n : "0");
const pending = () => PROPS.filter((p) => p.s === "wait").length;
const rawTotal = () => 100 + sum(PROPS.filter((p) => p.s === "ok").map(delta));

// ===== NGUYÊN TỐ =====
const ic = (n, c = "size-4") => `<i data-lucide="${n}" class="${c} shrink-0"></i>`;
const BTN = "inline-flex h-10 shrink-0 cursor-pointer items-center justify-center gap-2 rounded-xl px-4 text-sm font-medium whitespace-nowrap outline-hidden transition-colors disabled:cursor-not-allowed disabled:opacity-50";
const B = { primary: BTN + " bg-primary text-primary-foreground hover:bg-primary-hover", outline: BTN + " border border-border-strong bg-surface text-foreground hover:bg-button-hover", ghost: BTN + " text-muted hover:bg-item-hover hover:text-foreground" };
const btn = (v, label, icon, attr = "") => `<button type="button" class="${B[v]}" ${attr}>${icon ? ic(icon) : ""}${label}</button>`;
const badge = (cls, label, icon) => `<span class="inline-flex shrink-0 items-center gap-1 rounded-full px-2 py-0.5 text-xs font-medium whitespace-nowrap ${cls}">${icon ? ic(icon, "size-3") : ""}${label}</span>`;
const kind = (p) => badge(KIND[p.k][2], KIND[p.k][0], KIND[p.k][1]);
const CARD = "rounded-2xl bg-surface shadow-card ring-1 ring-black/3";
// Mỗi nhóm lĩnh vực một sắc cố định trên mọi màn. Sắc chỉ cho ô icon, không cho chữ hay thanh điểm.
const TINT = { base: "bg-cat-2/10 text-cat-2", create: "bg-cat-3/10 text-cat-3", apply: "bg-cat-4/10 text-cat-4" };
const areaIcon = (a, box = "size-8 rounded-lg", icon = "size-4") => `<span class="grid shrink-0 place-items-center ${box} ${TINT[a.group]}">${ic(a.icon, icon)}</span>`;
const TODO_ST = { late: "bg-(--error-bg) text-(--error-strong)", todo: "bg-(--neutral-bg) text-(--neutral)", wait: "bg-(--warning-bg) text-(--warning)" };
const bar = (got, max) => `<div class="h-2 overflow-hidden rounded-full bg-secondary"><div class="h-full rounded-full bg-primary" style="width:${(got / max) * 100}%"></div></div>`;
const quote = (p) => p.q
  ? `<p class="border-l-2 border-border-strong pl-3 text-sm text-muted"><span class="font-medium text-foreground">${p.ref}.</span> ${p.q}</p>` : "";
const warn = (p) => p.warn ? `<p class="flex items-start gap-2 text-sm text-(--warning)">${ic("triangle-alert", "mt-0.5 size-4")}<span>${p.warn}</span></p>` : p.note ? `<p class="text-sm text-muted">${p.note}</p>` : "";
const pts = (p) => `<span class="text-sm font-medium whitespace-nowrap tabular-nums text-foreground">${p.k === "add" ? signed(p.to) : p.from === p.to ? p.to : p.from + " → " + p.to} điểm</span>`;
const editor = (p) => editing !== p.id ? "" : `<div class="flex items-center gap-2 text-sm text-foreground"><span class="mr-auto">Điểm đề xuất</span>
  <button type="button" aria-label="Giảm" data-step="${p.id},-1" class="grid size-10 cursor-pointer place-items-center rounded-xl border border-border-strong bg-surface hover:bg-button-hover">${ic("minus")}</button>
  <b class="w-8 text-center font-medium tabular-nums">${p.to}</b>
  <button type="button" aria-label="Tăng" data-step="${p.id},1" class="grid size-10 cursor-pointer place-items-center rounded-xl border border-border-strong bg-surface hover:bg-button-hover">${ic("plus")}</button></div>`;
const actions = (p) => p.s === "wait"
  ? `<div class="flex flex-wrap gap-2">${btn("primary", "Duyệt", "check", `data-act="ok,${p.id}"`)}${p.k !== "del" ? btn("outline", "Chỉnh", "", `data-edit="${p.id}"`) : ""}${btn("ghost", "Từ chối", "", `data-act="no,${p.id}"`)}</div>`
  : `<div class="flex min-h-10 items-center justify-between gap-2">${p.s === "ok" ? badge("bg-(--success-bg) text-(--success)", "Đã duyệt", "check") : badge("bg-(--neutral-bg) text-(--neutral)", "Đã từ chối")}${published ? "" : btn("ghost", "Hoàn tác", "", `data-act="wait,${p.id}"`)}</div>`;

// ===== MÀN DUYỆT =====
function balancePlan() {
  const now = AREAS.map((a) => a.max + sum(PROPS.filter((p) => p.s === "ok" && p.area === a.id).map(delta)));
  const total = sum(now), exact = now.map((n) => (n * 100) / total), out = exact.map(Math.floor);
  const order = exact.map((e, i) => [e - out[i], i]).sort((x, y) => y[0] - x[0]);
  for (let i = 0; i < 100 - sum(exact.map(Math.floor)); i++) out[order[i][1]]++;
  return AREAS.map((a, i) => [a.name, now[i], out[i]]);
}
function summary() {
  const raw = rawTotal(), total = balanced ? 100 : raw, off = total - 100, left = pending();
  const note = off ? `${off > 0 ? "Dư" : "Thiếu"} ${Math.abs(off)} điểm, cần cân lại` : "Đủ 100 điểm";
  return `<section class="${CARD} p-4 sm:p-5">
    <div class="flex flex-wrap items-center gap-x-8 gap-y-4">
      <div class="min-w-0 flex-1 basis-64">
        <h2 class="text-base font-semibold text-foreground">Quy định chuyển đổi số hành chính</h2>
        <p class="mt-1 text-sm text-muted">Số 00/QĐ-MẪU · Đề xuất bởi Claude · ${left ? `Còn ${left} trong ${PROPS.length} đề xuất chờ duyệt` : "Đã xử lý hết đề xuất"}</p>
      </div>
      <div><p class="text-sm text-muted">Tổng điểm khung</p>
        <p class="flex flex-wrap items-baseline gap-x-2"><b class="text-lg font-semibold tabular-nums text-foreground">${total}/100</b><span class="text-sm ${off ? "text-(--warning)" : "text-(--success)"}">${note}</span></p></div>
      <div class="flex flex-wrap items-center gap-2">${published ? badge("bg-(--success-bg) text-(--success)", "Đã ban hành phiên bản 1.1", "check") : (off ? btn("outline", "Cân lại điểm", "scale", "data-balance") : "") + btn("primary", "Ban hành", "", left || off ? `disabled title="Xử lý hết đề xuất và cân đủ 100 điểm trước khi ban hành"` : "data-publish")}</div>
    </div>
    ${balanceOpen && off ? `<div class="mt-4 border-t border-border pt-4"><p class="mb-3 text-sm text-foreground">Gợi ý chia lại theo tỷ lệ giữa các lĩnh vực:</p>
      <ul class="grid grid-cols-1 gap-x-8 gap-y-2 sm:grid-cols-2">${balancePlan().map(([n, a, b]) => `<li class="flex justify-between gap-3 text-sm"><span class="text-muted">${n}</span><span class="whitespace-nowrap tabular-nums text-foreground ${a !== b ? "font-medium" : ""}">${a} → ${b}</span></li>`).join("")}</ul>
      <div class="mt-4 flex gap-2">${btn("primary", "Áp dụng", "", "data-apply")}${btn("ghost", "Đóng", "", "data-balance")}</div></div>` : ""}
  </section>`;
}
const docPane = () => `<section class="${CARD} hidden p-6 lg:block">
  <header class="mb-5 flex items-center justify-between gap-3"><h2 class="text-base font-semibold text-foreground">Văn bản gốc</h2><span class="text-sm whitespace-nowrap text-muted">Trang 3 / 8</span></header>
  <div class="flex max-w-[65ch] flex-col gap-6 text-sm leading-7 text-foreground">${DOC.map(([h, ps]) => `<div><h3 class="mb-1 font-semibold">${h}</h3>${ps.map(([lead, id]) => {
    if (!id) return `<p class="mt-2">${lead}</p>`;
    const p = PROPS.find((x) => x.id === id), on = current === id;
    return `<p class="mt-2">${lead}<mark id="q${id}" data-pick="${id}" class="cursor-pointer rounded px-1 py-0.5 text-foreground ${on ? "bg-(--mark-on) outline outline-primary" : "bg-(--mark)"}">${p.q}</mark> <span class="text-xs font-medium whitespace-nowrap text-muted">Đề xuất ${id}</span></p>`;
  }).join("")}</div>`).join("")}</div></section>`;

function reviewA() {
  return summary() + `<div class="grid grid-cols-1 items-start gap-3 lg:grid-cols-[minmax(0,1fr)_400px]">${docPane()}
    <section class="flex min-w-0 flex-col gap-3">${PROPS.map((p) => `<article data-pick="${p.id}" ${current === p.id ? 'aria-current="true"' : ""} class="flex cursor-pointer flex-col gap-3 rounded-2xl bg-surface p-4 shadow-card transition-shadow ${current === p.id ? "ring-2 ring-primary" : "ring-1 ring-black/3 hover:shadow-md"}">
      <div class="flex items-center gap-1.5 sm:gap-2">${kind(p)}${areaIcon(areaOf(p.area), "size-6 rounded-md", "size-3.5")}<span class="min-w-0 text-sm text-muted">${areaOf(p.area).name}</span><span class="ml-auto">${pts(p)}</span></div>
      <h3 class="text-base font-medium text-foreground">${p.name}</h3>
      ${p.q ? `<p class="hidden text-sm text-muted lg:block">Căn cứ: ${p.ref}</p><div class="lg:hidden">${quote(p)}</div>` : ""}${warn(p)}${editor(p)}${current === p.id || p.s !== "wait" ? actions(p) : `<div class="lg:hidden">${actions(p)}</div>`}
    </article>`).join("")}</section></div>`;
}

// ===== MÀN TỔNG QUAN =====
function ladder() {
  return `<div class="relative pt-9"><div class="absolute top-0 -translate-x-1/2 rounded-lg bg-primary px-2 py-1 text-xs font-medium whitespace-nowrap text-primary-foreground" style="left:clamp(2rem,${SCORE}%,calc(100% - 2rem))">${SCORE} điểm</div>
    <div class="absolute top-6 h-7 w-0.5 -translate-x-1/2 bg-primary" style="left:${SCORE}%"></div>
    <div class="flex h-4 gap-1">${LEVELS.map(([f, t]) => { const fill = Math.max(0, Math.min(1, (SCORE - f) / (t - f))) * 100; return `<div class="overflow-hidden rounded-sm bg-secondary first:rounded-l-full last:rounded-r-full" style="flex:${t - f} 1 0"><div class="h-full bg-primary/60" style="width:${fill}%"></div></div>`; }).join("")}</div>
    <div class="mt-3 hidden gap-1 sm:flex">${LEVELS.map(([f, t, n]) => { const on = levelOf(SCORE)[0] === f; return `<div class="min-w-0" style="flex:${t - f} 1 0"><p class="text-xs tabular-nums text-muted">${f}</p><p class="text-sm whitespace-nowrap ${on ? "font-semibold text-foreground" : "text-muted"}">${esc(n)}</p></div>`; }).join("")}</div>
    <ul class="mt-4 flex flex-col gap-2 sm:hidden">${LEVELS.map(([f, t, n]) => { const on = levelOf(SCORE)[0] === f; return `<li class="flex justify-between text-sm ${on ? "font-semibold text-foreground" : "text-muted"}"><span>${esc(n)}</span><span class="tabular-nums">${f}–${t === 100 ? 100 : t - 1}</span></li>`; }).join("")}</ul></div>`;
}
const todoRow = (x) => `<li class="flex flex-col gap-3 py-4 sm:flex-row sm:items-center"><div class="min-w-0 flex-1"><p class="text-sm font-medium text-foreground">${esc(x.t)}</p><p class="mt-1 text-sm text-muted">${esc(x.d)}</p></div>
  <div class="flex flex-wrap items-center gap-3 sm:shrink-0 sm:flex-nowrap">${badge(TODO_ST[x.s], x.st)}<span class="w-16 text-right text-sm font-medium whitespace-nowrap tabular-nums text-foreground">+${x.p} điểm</span><span class="ml-auto flex justify-end sm:w-40">${x.s === "wait" ? btn("ghost", "Xem lại", "", "data-soon") : btn("outline", "Nộp minh chứng", "", "data-soon")}</span></div></li>`;
const headline = (extra = "") => `<div class="mb-6 flex flex-wrap items-end justify-between gap-4"><div><p class="text-sm text-muted">Điểm năng lực số của bạn</p><p class="mt-1 flex items-baseline gap-2"><b class="text-2xl font-semibold tabular-nums text-foreground">${SCORE}</b><span class="text-sm text-muted">/ 100 · Mức ${esc(levelOf(SCORE)[2])}</span></p></div><p class="text-sm text-foreground">${nextLevel() ? `Còn <b class="font-semibold">${nextLevel()[0] - SCORE} điểm</b> để lên mức ${esc(nextLevel()[2])}` : "Bạn đang ở mức cao nhất"}</p>${extra}</div>`;
const areaBars = () => `<ul class="grid grid-cols-1 gap-x-10 gap-y-3 @3xl:grid-cols-2">${AREAS.map((a) => `<li><button type="button" data-area="${a.id}" class="-mx-2 block w-[calc(100%+1rem)] cursor-pointer rounded-xl p-2 text-left hover:bg-item-hover"><div class="mb-2 flex items-center justify-between gap-3 text-sm"><span class="flex min-w-0 items-center gap-3 text-foreground">${areaIcon(a)}${esc(a.name)}</span><span class="whitespace-nowrap tabular-nums text-muted">${a.got}/${a.max}</span></div>${bar(a.got, a.max)}</button></li>`).join("")}</ul>`;

function homeA() {
  return `<section data-block="todo" class="${CARD} px-5 pt-5 pb-1 sm:px-6"><h2 class="text-base font-semibold text-foreground">${nextLevel() ? `Làm gì để lên mức ${esc(nextLevel()[2])}` : "Việc cần làm"}</h2><p class="mt-1 text-sm text-muted ${TODO.length ? "" : "mb-4"}">${TODO.length ? `Hoàn thành ${TODO.length} việc dưới đây thì bạn đạt ${Math.min(100, SCORE + sum(TODO.map((x) => x.p)))} điểm.` : "Chưa có việc nào được giao."}</p><ul class="mt-2 divide-y divide-border">${TODO.map(todoRow).join("")}</ul></section>
  <section data-block="areas" class="${CARD} p-5 sm:p-6"><h2 class="mb-5 text-base font-semibold text-foreground">Điểm theo lĩnh vực</h2>${areaBars()}</section>`;
}
function homeB() {
  const a = areaOf(areaSel);
  return `  <div class="grid grid-cols-1 items-start gap-3 @3xl:grid-cols-[320px_minmax(0,1fr)]">
    <section class="${CARD} p-2"><ul class="flex flex-col gap-1">${AREAS.map((x) => `<li><button type="button" data-area="${x.id}" ${x.id === areaSel ? 'aria-current="true"' : ""} class="flex w-full cursor-pointer items-center gap-3 rounded-xl px-3 py-2 text-left text-sm text-foreground ${x.id === areaSel ? "bg-secondary font-medium" : "hover:bg-item-hover"}"><span class="rounded-lg bg-surface">${areaIcon(x)}</span><span class="min-w-0 flex-1">${esc(x.name)}</span><span class="tabular-nums text-muted">${x.got}/${x.max}</span></button></li>`).join("")}</ul></section>
    <section data-block="area" class="${CARD} p-5 sm:p-6"><header class="flex items-baseline justify-between gap-3"><h2 class="text-base font-semibold text-foreground">${esc(a.name)}</h2><span class="text-sm whitespace-nowrap tabular-nums text-muted">Còn thiếu ${a.max - a.got} điểm</span></header>
      <ul class="mt-2 divide-y divide-border">${a.items.map(([n, g, m]) => { const t = TODO.find((x) => x.t === n); return `<li class="flex flex-col gap-3 py-4"><div class="flex items-start justify-between gap-3 text-sm"><span class="font-medium text-foreground">${esc(n)}</span><span class="whitespace-nowrap tabular-nums text-muted">${g}/${m}</span></div>${bar(g, m)}${t ? `<div class="flex flex-wrap items-center gap-3"><p class="min-w-0 flex-1 basis-48 text-sm text-muted">${esc(t.d)}</p>${badge(TODO_ST[t.s], t.st)}${t.s === "wait" ? "" : btn("outline", "Nộp minh chứng", "", "data-soon")}</div>` : ""}</li>`; }).join("")}</ul></section></div>`;
}
