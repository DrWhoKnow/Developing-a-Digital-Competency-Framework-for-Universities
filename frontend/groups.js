// ===== NHÓM ĐỐI TƯỢNG =====
// Quản trị: chọn nhóm để xem và sửa khung, số liệu, đề xuất của nhóm đó. Chuyên viên: xem khung nhóm khác, không kèm điểm.
let GROUPS = [];
let groupId = 1; // nhóm quản trị đang chọn
let otherFw = null; // chuyên viên đang xem khung của nhóm không phải nhóm mình

const inGroup = (url) => `${url}${url.includes("?") ? "&" : "?"}group=${groupId}`;
const groupName = (id) => GROUPS.find((g) => g.id === id)?.name ?? "";

function groupBar(manage) {
  const on = role === "admin" ? groupId : otherFw?.group ?? me.group;
  const options = GROUPS.map((g) => `<option value="${g.id}" ${g.id === on ? "selected" : ""}>${esc(g.name)}${role === "user" && g.id === me.group ? " (nhóm của bạn)" : ""}</option>`).join("");
  const buttons = role === "admin" && manage
    ? `${btn("outline", "Thêm nhóm", "plus", "data-group-add")}${btn("ghost", "Đổi tên", "", "data-group-rename")}${groupId === 1 ? "" : btn("ghost", "Ẩn nhóm", "", "data-group-hide")}` : "";
  return `<div class="flex flex-wrap items-center gap-2"><label class="mr-auto flex min-w-0 items-center gap-2 text-sm text-muted">Nhóm
      <select id="group" class="h-10 min-w-0 cursor-pointer rounded-xl border border-border-strong bg-surface px-3 text-sm text-foreground">${options}</select></label>${buttons}</div>`;
}

async function selectGroup(id) {
  if (dirty) { render(); return toast("Bản nháp đang có thay đổi chưa lưu. Lưu nháp trước đã."); }
  try {
    if (role === "user") {
      if (id === me.group) otherFw = null;
      else {
        const f = await getJson("/api/framework?group=" + id);
        otherFw = { group: id, version: f.version, publishedOn: f.publishedOn, areas: toAreas(f.areas), levels: toLevels(f.levels) };
      }
    } else {
      groupId = id; fwView = "current"; person = null; current = 0; findName = findLevel = "";
      await loadAdmin();
    }
  } catch { toast("Không tải được nhóm này, thử lại"); }
  render();
}

/** Gọi API rồi báo lý do nếu không được. */
async function groupCall(url, body, method) {
  const response = await send(url, body && JSON.stringify(body), body && "application/json", method).catch(() => null);
  if (response?.ok) return response;
  const { message } = (await response?.json().catch(() => null)) ?? {};
  toast(message || "Chưa làm được, thử lại");
  return null;
}

const nameField = (value) => `<label class="mt-4 block text-sm font-medium">Tên nhóm<input id="group-name" maxlength="100" value="${esc(value)}" class="${INPUT} mt-1 block w-full"></label>`;
const typedName = () => document.getElementById("group-name").value.trim();

function askNewGroup() {
  askDialog("Thêm nhóm", `${nameField("")}<label class="mt-3 block text-sm font-medium">Khung ban đầu<select id="group-copy" class="${INPUT} mt-1 block w-full cursor-pointer">${GROUPS.map((g) => `<option value="${g.id}" ${g.id === groupId ? "selected" : ""}>Sao chép từ ${esc(g.name)}</option>`).join("")}<option value="">Khung trống</option></select></label>`, "Thêm nhóm", async () => {
    const name = typedName(), copy = document.getElementById("group-copy").value;
    if (!name) return toast("Chưa nhập tên nhóm");
    const response = await groupCall("/api/admin/groups", { name, copyFrom: copy ? +copy : null });
    if (!response) return;
    const { id } = await response.json();
    GROUPS = await getJson("/api/groups");
    await selectGroup(id);
    toast(`Đã thêm nhóm ${name}`);
  });
}
const askRenameGroup = () => askDialog("Đổi tên nhóm", nameField(groupName(groupId)), "Lưu", async () => {
  const name = typedName();
  if (!name) return toast("Chưa nhập tên nhóm");
  if (!(await groupCall("/api/admin/groups/" + groupId, { name }, "PUT"))) return;
  GROUPS = await getJson("/api/groups");
  render();
});
const askHideGroup = () => askDialog(`Ẩn nhóm “${esc(groupName(groupId))}”?`, `<p class="mt-2 text-sm text-muted">Nhóm không còn hiện để chọn. Phiên bản khung và điểm cũ vẫn lưu trong database, nhưng chưa có nút mở lại.</p>`, "Ẩn nhóm", async () => {
  if (!(await groupCall("/api/admin/groups/" + groupId, null, "DELETE"))) return;
  dirty = false;
  await selectGroup(1);
  toast("Đã ẩn nhóm");
});

function askMove(to) {
  const { id, fullName } = person;
  askDialog(`Chuyển sang nhóm “${esc(groupName(to))}”?`, `<p class="mt-2 text-sm text-muted">${esc(fullName)} sẽ được chấm theo khung của nhóm mới. Điểm và việc đang mở ở tiêu chí chung được mang theo. Điểm ở tiêu chí riêng của nhóm cũ không bị xóa, chuyển về là thấy lại.</p>`, "Chuyển nhóm", async () => {
    if (!(await groupCall(`/api/admin/staff/${id}/group?group=${to}`, null, "PUT"))) return;
    person = null;
    try { GROUPS = await getJson("/api/groups"); await loadDashboard(); } catch { return showLoadError(); }
    render();
    toast(`Đã chuyển ${fullName} sang nhóm ${groupName(to)}`);
  });
  document.getElementById("confirm").addEventListener("close", () => render(), { once: true }); // hủy thì ô chọn về nhóm cũ
}

document.addEventListener("change", ({ target }) => {
  if (target.id === "group") selectGroup(+target.value);
  if (target.id === "move-group") askMove(+target.value);
});
document.addEventListener("click", (event) => {
  const hit = (name) => event.target.closest(`[data-${name}]`);
  if (hit("group-add")) return askNewGroup();
  if (hit("group-rename")) return askRenameGroup();
  if (hit("group-hide")) return askHideGroup();
});
