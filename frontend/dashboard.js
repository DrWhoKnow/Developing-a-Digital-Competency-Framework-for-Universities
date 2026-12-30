// ===== TỔNG QUAN CỦA QUẢN TRỊ (chỉ xem) =====
let DASH = null, person = null, findName = "", findLevel = "";
const searchKey = (s) => s.normalize("NFD").replace(/\p{M}/gu, "").replace(/đ/gi, "d").toLowerCase();
const levelIndex = (score) => DASH.levels.reduce((found, l, i) => (score >= l.minPoints ? i : found), 0);

function dashboardPage() {
  if (person) return personView();
  const { staff, levels, areas } = DASH;
  const total = (key) => sum(staff.map((s) => s[key]));
  const stat = (label, value, note) => `<li class="rounded-xl bg-background p-3"><p class="text-sm text-muted">${label}</p><p class="mt-1 text-2xl font-semibold tabular-nums text-foreground">${value}</p><p class="text-xs text-muted">${note}</p></li>`;
  const most = Math.max(1, ...levels.map((l) => l.count));
  const weakest = [...areas].sort((a, b) => a.average / a.maxPoints - b.average / b.maxPoints);
  return `<section class="${CARD} p-5 sm:p-6"><h2 class="text-base font-semibold text-foreground">Cần xử lý</h2>
    <ul class="mt-3 grid grid-cols-1 gap-2 @lg:grid-cols-3">${stat("Minh chứng chờ xác nhận", total("waiting"), "Chưa duyệt được trong bản này")}${stat("Việc quá hạn", total("overdue"), `của ${staff.filter((s) => s.overdue).length} chuyên viên`)}${stat("Điểm cần xem lại", total("needsReview"), "Bị hạ khi đổi khung")}</ul>
    ${DRAFT ? `<div class="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-border pt-3"><p class="text-sm text-foreground">Bản nháp ${esc(DRAFT.version)} chưa ban hành</p>${btn("outline", "Mở bản nháp", "pencil", "data-dash-draft")}</div>` : ""}</section>
  <div class="grid grid-cols-1 items-start gap-3 @3xl:grid-cols-2">
    <section class="${CARD} p-5 sm:p-6"><h2 class="text-base font-semibold text-foreground">Phân bố mức</h2><p class="mt-1 text-sm text-muted">${staff.length} chuyên viên</p>
      <ul class="mt-3 flex flex-col gap-3">${levels.map((l) => `<li><div class="mb-2 flex justify-between gap-3 text-sm"><span class="text-foreground">${esc(l.name)} <span class="text-muted">từ ${l.minPoints}</span></span><span class="tabular-nums text-muted">${l.count} người</span></div>${bar(l.count, most)}</li>`).join("")}</ul></section>
    <section class="${CARD} p-5 sm:p-6"><h2 class="text-base font-semibold text-foreground">Điểm trung bình theo lĩnh vực</h2><p class="mt-1 text-sm text-muted">Yếu nhất đứng đầu</p>
      <ul class="mt-3 flex flex-col gap-3">${weakest.map((a) => `<li><div class="mb-2 flex items-center justify-between gap-3 text-sm"><span class="flex min-w-0 items-center gap-3 text-foreground">${areaIcon(a)}${esc(a.name)}</span><span class="whitespace-nowrap tabular-nums text-muted">${a.average.toLocaleString("vi-VN", { maximumFractionDigits: 1 })}/${a.maxPoints}</span></div>${bar(a.average, a.maxPoints)}</li>`).join("")}</ul></section></div>
  <section class="${CARD} px-5 pt-5 pb-2 sm:px-6"><h2 class="text-base font-semibold text-foreground">Chuyên viên</h2>
    <div class="mt-3 flex flex-wrap gap-2"><input id="find-name" type="search" value="${esc(findName)}" placeholder="Tìm theo tên" aria-label="Tìm theo tên" class="${INPUT} flex-1 basis-48">
      <select id="find-level" aria-label="Lọc theo mức" class="${INPUT} cursor-pointer"><option value="">Mọi mức</option>${levels.map((l, i) => `<option value="${i}" ${findLevel === String(i) ? "selected" : ""}>${esc(l.name)}</option>`).join("")}</select></div>
    <ul id="staff-list" class="mt-2 divide-y divide-border">${staffRows()}</ul></section>`;
}

function staffRows() {
  const found = DASH.staff.filter((s) => searchKey(s.fullName).includes(searchKey(findName.trim())) && (findLevel === "" || levelIndex(s.score) === Number(findLevel)));
  if (!DASH.staff.length) return `<li class="py-6 text-center text-sm text-muted">Nhóm này chưa có chuyên viên. Mở một người ở nhóm khác để chuyển sang đây.</li>`;
  if (!found.length) return `<li class="py-6 text-center text-sm text-muted">Không có chuyên viên nào khớp</li>`;
  return found.map((s) => `<li><button type="button" data-person="${s.id}" class="-mx-2 flex w-[calc(100%+1rem)] cursor-pointer flex-wrap items-center gap-x-4 gap-y-2 rounded-xl p-3 text-left text-sm hover:bg-item-hover">
    <span class="min-w-0 flex-1 basis-48 font-medium wrap-anywhere text-foreground">${esc(s.fullName)}</span>
    ${s.overdue ? badge(TODO_ST.late, `${s.overdue} việc quá hạn`) : ""}${s.waiting ? badge(TODO_ST.wait, `${s.waiting} chờ xác nhận`) : ""}${s.needsReview ? reviewBadge() : ""}
    <span class="w-20 text-muted">${esc(DASH.levels[levelIndex(s.score)].name)}</span><span class="w-12 text-right font-medium tabular-nums text-foreground">${s.score}</span></button></li>`).join("");
}

function personView() {
  const { fullName, overview: o } = person;
  const view = { version: o.version, publishedOn: o.publishedOn, areas: toAreas(o.areas), levels: toLevels(o.levels), score: o.score };
  return `<div class="flex flex-wrap items-center gap-3">${btn("outline", "Danh sách", "arrow-left", "data-person-back")}<h2 class="min-w-0 text-base font-semibold wrap-anywhere text-foreground">${esc(fullName)}</h2>
    <label class="ml-auto flex items-center gap-2 text-sm text-muted">Nhóm<select id="move-group" class="${INPUT} cursor-pointer">${GROUPS.map((g) => `<option value="${g.id}" ${g.id === person.group ? "selected" : ""}>${esc(g.name)}</option>`).join("")}</select></label></div>
  <section class="${CARD} px-5 pt-5 pb-2 sm:px-6"><h2 class="text-base font-semibold text-foreground">Việc đang mở</h2>
    <ul class="mt-2 divide-y divide-border">${o.tasks.map(toTask).map((x) => `<li class="flex flex-wrap items-center gap-3 py-3 text-sm"><div class="min-w-0 flex-1 basis-48"><p class="font-medium text-foreground">${esc(x.t)}</p><p class="text-muted">${esc(x.d)}</p></div>${badge(TODO_ST[x.s], x.st)}<span class="tabular-nums text-muted">+${x.p} điểm</span></li>`).join("") || `<li class="py-3 text-sm text-muted">Không có việc nào đang mở</li>`}</ul></section>
  ${frameworkView(view, "Điểm", "mức hiện tại")}`;
}

async function loadDashboard() { DASH = await getJson(inGroup("/api/admin/overview")); }
async function openPerson(id) {
  try { person = { id, ...(await getJson("/api/admin/staff/" + id)) }; } catch { return toast("Không tải được người này, thử lại"); }
  render();
  scrollTo(0, 0);
}

document.addEventListener("click", (event) => {
  const hit = (name) => event.target.closest(`[data-${name}]`);
  let el;
  if ((el = hit("person"))) return openPerson(el.dataset.person);
  if (hit("person-back")) { person = null; render(); }
  if (hit("dash-draft")) { fwView = "draft"; location.hash = "#khung-nang-luc"; }
});
// Gõ tìm thì chỉ vẽ lại danh sách, không mất con trỏ trong ô.
const refilter = ({ target }) => {
  if (target.id === "find-name") findName = target.value;
  else if (target.id === "find-level") findLevel = target.value;
  else return;
  document.getElementById("staff-list").innerHTML = staffRows();
};
document.addEventListener("input", refilter);
document.addEventListener("change", refilter);
// Mỗi lần quay lại Tổng quan thì lấy số mới.
addEventListener("hashchange", async () => {
  if (!me || role !== "admin") return;
  person = null;
  if (location.hash !== "#tong-quan") return;
  try { await loadDashboard(); render(); } catch { toast("Chưa cập nhật được số liệu"); }
});
