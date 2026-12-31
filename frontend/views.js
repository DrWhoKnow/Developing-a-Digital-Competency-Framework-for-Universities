// ===== TRẠNG THÁI =====
let areaSel = "at";
const areaOf = (id) => AREAS.find((a) => a.id === id);
// Mức là mốc cao nhất đã đạt tới.
const levelOf = (score) => LEVELS.findLast(([from]) => score >= from);
const nextLevel = () => LEVELS.find(([f]) => f > SCORE);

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
// ===== MÀN TỔNG QUAN =====
function ladder() {
  return `<div class="relative pt-9"><div class="absolute top-0 -translate-x-1/2 rounded-lg bg-primary px-2 py-1 text-xs font-medium whitespace-nowrap text-primary-foreground" style="left:clamp(2rem,${SCORE}%,calc(100% - 2rem))">${SCORE} điểm</div>
    <div class="absolute top-6 h-7 w-0.5 -translate-x-1/2 bg-primary" style="left:${SCORE}%"></div>
    <div class="flex h-4 gap-1">${LEVELS.map(([f, t]) => { const fill = (t > f ? Math.max(0, Math.min(1, (SCORE - f) / (t - f))) : +(SCORE >= f)) * 100; return `<div class="overflow-hidden rounded-sm bg-secondary first:rounded-l-full last:rounded-r-full" style="flex:${Math.max(t - f, 4)} 1 0"><div class="h-full bg-primary/60" style="width:${fill}%"></div></div>`; }).join("")}</div>
    <div class="mt-3 hidden gap-1 sm:flex">${LEVELS.map(([f, t, n]) => { const on = levelOf(SCORE)[0] === f; return `<div class="min-w-0" style="flex:${Math.max(t - f, 4)} 1 0"><p class="text-xs tabular-nums text-muted">${f}</p><p title="${esc(n)}" class="text-sm truncate ${on ? "font-semibold text-foreground" : "text-muted"}">${esc(n)}</p></div>`; }).join("")}</div>
    <ul class="mt-4 flex flex-col gap-2 sm:hidden">${LEVELS.map((level) => { const [f, , n] = level, on = levelOf(SCORE)[0] === f; return `<li class="flex justify-between text-sm ${on ? "font-semibold text-foreground" : "text-muted"}"><span>${esc(n)}</span><span class="tabular-nums">${levelRange(level)}</span></li>`; }).join("")}</ul></div>`;
}
const todoRow = (x) => `<li class="flex flex-col gap-3 py-4 sm:flex-row sm:items-center"><div class="min-w-0 flex-1"><p class="text-sm font-medium text-foreground">${esc(x.t)}</p><p class="mt-1 text-sm text-muted">${esc(x.d)}</p>${x.note ? `<p class="mt-1 text-sm text-(--error-strong)">Bị trả lại: ${esc(x.note)}</p>` : ""}${x.s === "wait" && x.url ? `<p class="mt-1 text-sm">${evidenceLink(x.url)}</p>` : ""}</div>
  <div class="flex flex-wrap items-center gap-3 sm:shrink-0 sm:flex-nowrap">${badge(TODO_ST[x.s], x.st)}<span class="w-16 text-right text-sm font-medium whitespace-nowrap tabular-nums text-foreground">+${x.p} điểm</span><span class="ml-auto flex justify-end sm:w-40">${x.s === "wait" ? btn("ghost", "Đổi link", "", `data-evidence="${x.id}"`) : btn("outline", "Nộp minh chứng", "", `data-evidence="${x.id}"`)}</span></div></li>`;
const headline = (extra = "") => `<div class="mb-6 flex flex-wrap items-end justify-between gap-4"><div><p class="text-sm text-muted">Điểm năng lực số của bạn</p><p class="mt-1 flex items-baseline gap-2"><b class="text-2xl font-semibold tabular-nums text-foreground">${SCORE}</b><span class="text-sm text-muted">/ 100 · ${GRADES.length && !assessed(GRADES) ? "Chưa đánh giá" : `Mức ${esc(levelOf(SCORE)[2])}`}</span></p></div><p class="text-sm text-foreground">${nextLevel() ? `Còn <b class="font-semibold">${nextLevel()[0] - SCORE} điểm</b> để lên mức ${esc(nextLevel()[2])}` : "Bạn đang ở mức cao nhất"}</p>${extra}</div>`;
const areaBars = () => `<ul class="grid grid-cols-1 gap-x-10 gap-y-3 @3xl:grid-cols-2">${AREAS.map((a) => `<li><button type="button" data-area="${a.id}" class="-mx-2 block w-[calc(100%+1rem)] cursor-pointer rounded-xl p-2 text-left hover:bg-item-hover"><div class="mb-2 flex items-center justify-between gap-3 text-sm"><span class="flex min-w-0 items-center gap-3 text-foreground">${areaIcon(a)}${esc(a.name)}</span><span class="whitespace-nowrap tabular-nums text-muted">${areaScore(a)}</span></div>${bar(a.got, a.max)}</button></li>`).join("")}</ul>`;

function homeA() {
  return `<section data-block="todo" class="${CARD} px-5 pt-5 pb-1 sm:px-6"><h2 class="text-base font-semibold text-foreground">${nextLevel() ? `Làm gì để lên mức ${esc(nextLevel()[2])}` : "Việc cần làm"}</h2><p class="mt-1 text-sm text-muted ${TODO.length ? "" : "mb-4"}">${TODO.length ? `Hoàn thành ${TODO.length} việc dưới đây thì bạn đạt ${Math.min(100, SCORE + sum(TODO.map((x) => x.p)))} điểm.` : "Chưa có việc nào được giao."}</p><ul class="mt-2 divide-y divide-border">${TODO.map(todoRow).join("")}</ul></section>
  <section data-block="areas" class="${CARD} p-5 sm:p-6"><h2 class="mb-5 text-base font-semibold text-foreground">Điểm theo lĩnh vực</h2>${areaBars()}</section>`;
}
function homeB() {
  const a = areaOf(areaSel) || AREAS[0]; // lĩnh vực đang chọn có thể đã bị xóa
  return `  <div class="grid grid-cols-1 items-start gap-3 @3xl:grid-cols-[320px_minmax(0,1fr)]">
    <section class="${CARD} p-2"><ul class="flex flex-col gap-1">${AREAS.map((x) => `<li><button type="button" data-area="${x.id}" ${x === a ? 'aria-current="true"' : ""} class="flex w-full cursor-pointer items-center gap-3 rounded-xl px-3 py-2 text-left text-sm text-foreground ${x === a ? "bg-secondary font-medium" : "hover:bg-item-hover"}"><span class="rounded-lg bg-surface">${areaIcon(x)}</span><span class="min-w-0 flex-1">${esc(x.name)}</span><span class="tabular-nums whitespace-nowrap text-muted">${areaScore(x)}</span></button></li>`).join("")}</ul></section>
    <section data-block="area" class="${CARD} p-5 sm:p-6"><header class="flex items-baseline justify-between gap-3"><h2 class="text-base font-semibold text-foreground">${esc(a.name)}</h2><span class="text-sm whitespace-nowrap tabular-nums text-muted">Còn thiếu ${a.max - a.got} điểm</span></header>
      <ul class="mt-2 divide-y divide-border">${a.items.map(([n, g, m]) => { const t = TODO.find((x) => x.t === n); return `<li class="flex flex-col gap-3 py-4"><div class="flex items-start justify-between gap-3 text-sm"><a href="#khung-nang-luc" data-fw="${a.id}" title="Xem trong khung năng lực" class="font-medium text-foreground hover:text-primary hover:underline">${esc(n)}</a><span class="whitespace-nowrap tabular-nums text-muted">${UNRATED.has(gradeKey(a.id, n)) ? "Chưa đánh giá" : `${g}/${m}`}</span></div>${bar(g, m)}${t ? `<div class="flex flex-wrap items-center gap-3"><p class="min-w-0 flex-1 basis-48 text-sm text-muted">${esc(t.d)}</p>${badge(TODO_ST[t.s], t.st)}${btn(t.s === "wait" ? "ghost" : "outline", t.s === "wait" ? "Đổi link" : "Nộp minh chứng", "", `data-evidence="${t.id}"`)}</div>` : ""}</li>`; }).join("")}</ul></section></div>`;
}
