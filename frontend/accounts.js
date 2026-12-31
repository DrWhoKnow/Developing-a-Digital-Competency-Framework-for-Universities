// ===== TÀI KHOẢN (quản trị) VÀ ĐỔI MẬT KHẨU (mọi người) =====
const MIN_PASSWORD = 10; // máy chủ kiểm lại
let ACCOUNTS = [], accFind = "";

async function loadAccounts() { ACCOUNTS = await getJson("/api/admin/users"); }

function accountRows() {
  const key = searchKey(accFind.trim());
  const found = ACCOUNTS.filter((a) => searchKey(a.fullName).includes(key) || a.username.includes(key));
  if (!found.length) return `<li class="py-6 text-center text-sm text-muted">Không có tài khoản nào khớp</li>`;
  return found.map((a) => {
    const self = a.username === me.username;
    return `<li class="flex flex-col gap-3 py-4 @2xl:flex-row @2xl:items-center">
      <div class="min-w-0 flex-1"><p class="flex flex-wrap items-center gap-2 text-sm font-medium wrap-anywhere text-foreground">${esc(a.fullName)}${a.active ? "" : badge("bg-(--error-bg) text-(--error-strong)", "Đã khóa", "lock")}</p>
        <p class="mt-1 text-sm wrap-anywhere text-muted">${esc(a.username)} · ${a.role === "ADMIN" ? "Quản trị" : `Chuyên viên · ${esc(groupName(a.group))}`}</p></div>
      <div class="flex flex-wrap gap-2">${self ? `<span class="text-sm text-muted">Tài khoản của bạn</span>`
        : btn("ghost", "Đặt lại mật khẩu", "key-round", `data-acc-reset="${a.id}"`) + btn("outline", a.active ? "Khóa" : "Mở khóa", a.active ? "lock" : "lock-open", `data-acc-lock="${a.id}"`)}</div></li>`;
  }).join("");
}

const accountsPage = () => `<section class="${CARD} px-5 py-5 sm:px-6"><div class="flex flex-wrap items-center gap-3"><h2 class="mr-auto text-base font-semibold text-foreground">${ACCOUNTS.length} tài khoản</h2>${btn("primary", "Thêm tài khoản", "plus", "data-acc-new")}</div>
  <input id="acc-find" type="search" value="${esc(accFind)}" placeholder="Tìm theo tên hoặc tên đăng nhập" aria-label="Tìm tài khoản" class="${INPUT} mt-3 w-full">
  <ul id="acc-list" class="mt-2 divide-y divide-border">${accountRows()}</ul></section>`;

// Mật khẩu tạm đủ mạnh, bỏ các chữ dễ nhìn nhầm (0 O, 1 l I).
function randomPassword() {
  const letters = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  return Array.from(crypto.getRandomValues(new Uint32Array(14)), (n) => letters[n % letters.length]).join("");
}

const accInput = (label, attrs) => `<label class="block text-sm font-medium">${label}<input ${attrs} class="${INPUT} mt-1 block w-full font-normal"></label>`;
// Mật khẩu tạm hiện rõ để quản trị chép đưa cho người dùng.
const tempPassword = () => `<div>${accInput("Mật khẩu tạm" + STAR, `name="password" required minlength="${MIN_PASSWORD}" maxlength="64" autocomplete="off" spellcheck="false"`)}
  <div class="mt-1 flex flex-wrap items-center justify-between gap-2"><p class="text-sm text-muted">Ít nhất ${MIN_PASSWORD} ký tự. Chép lại trước khi lưu.</p>${btn("ghost", "Tạo ngẫu nhiên", "dices", "data-acc-random")}</div></div>`;

function accountDialog(id, title, fields, submit) {
  const dialog = document.getElementById("confirm");
  dialog.innerHTML = `<h2 class="text-lg font-semibold wrap-anywhere">${title}</h2>
    <form id="${id}" class="mt-4 flex max-h-[70dvh] flex-col gap-3 overflow-y-auto px-1">${fields}
      <p data-acc-error role="alert" class="text-sm text-(--error-strong) empty:hidden"></p>
      <div class="flex justify-end gap-2"><button type="button" data-acc-cancel class="${B.outline}">Hủy</button><button class="${B.primary}">${submit}</button></div></form>`;
  dialog.onclose = null;
  dialog.showModal();
}

const openNewAccount = () => accountDialog("acc-new", "Thêm tài khoản",
  accInput("Họ và tên" + STAR, `name="fullName" required maxlength="100" autocomplete="off"`)
  + accInput("Tên đăng nhập" + STAR, `name="username" required pattern="[a-z0-9._\\-]{3,50}" title="3 đến 50 ký tự: chữ thường không dấu, số, dấu chấm, gạch" autocomplete="off" autocapitalize="none" spellcheck="false"`)
  + `<label class="block text-sm font-medium">Vai trò<select name="role" class="${INPUT} mt-1 block w-full cursor-pointer font-normal"><option value="STAFF">Chuyên viên</option><option value="ADMIN">Quản trị</option></select></label>
    <label data-acc-group class="block text-sm font-medium">Nhóm<select name="group" class="${INPUT} mt-1 block w-full cursor-pointer font-normal">${GROUPS.map((g) => `<option value="${g.id}">${esc(g.name)}</option>`).join("")}</select></label>`
  + tempPassword(), "Thêm");

function openReset(account) {
  accountDialog("acc-reset", `Đặt lại mật khẩu cho ${esc(account.fullName)}`,
    `<p class="text-sm text-muted">Người này bị đăng xuất khỏi mọi thiết bị và đăng nhập lại bằng mật khẩu mới.</p>` + tempPassword(), "Đặt lại");
  document.getElementById("acc-reset").dataset.id = account.id;
}

const openOwnPassword = () => accountDialog("acc-own", "Đổi mật khẩu",
  accInput("Mật khẩu hiện tại" + STAR, `name="current" type="password" required autocomplete="current-password"`)
  + accInput("Mật khẩu mới" + STAR, `name="password" type="password" required minlength="${MIN_PASSWORD}" maxlength="64" autocomplete="new-password"`)
  + accInput("Nhập lại mật khẩu mới" + STAR, `name="again" type="password" required autocomplete="new-password"`), "Đổi mật khẩu");

async function setActive(account, active) {
  if (!(await groupCall(`/api/admin/users/${account.id}/active`, { active }, "PUT"))) return;
  account.active = active;
  render();
  toast(active ? `Đã mở khóa ${account.fullName}` : `Đã khóa ${account.fullName}`);
}

async function submitAccount(form) {
  const v = Object.fromEntries(new FormData(form)), error = form.querySelector("[data-acc-error]"), button = form.querySelector("button:not([type])");
  error.textContent = "";
  if (form.id === "acc-own" && v.password !== v.again) return void (error.textContent = "Hai lần nhập mật khẩu mới không giống nhau");
  const [url, body, method] = form.id === "acc-new" ? ["/api/admin/users", { ...v, group: v.role === "STAFF" ? +v.group : null }, "POST"]
    : form.id === "acc-reset" ? [`/api/admin/users/${form.dataset.id}/password`, { password: v.password }, "PUT"]
      : ["/api/me/password", { current: v.current, password: v.password }, "PUT"];
  button.disabled = true;
  const response = await send(url, JSON.stringify(body), "application/json", method).catch(() => null);
  button.disabled = false;
  if (!response?.ok) {
    const { message } = (await response?.json().catch(() => null)) ?? {};
    error.textContent = !response ? "Không kết nối được máy chủ, thử lại"
      : response.status === 401 ? "Phiên đăng nhập đã hết. Tải lại trang để đăng nhập lại." : message || "Chưa làm được, kiểm tra lại nội dung";
    return;
  }
  document.getElementById("confirm").close();
  if (form.id === "acc-own") return toast("Đã đổi mật khẩu");
  if (form.id === "acc-reset") return toast("Đã đặt lại mật khẩu");
  try { await loadAccounts(); GROUPS = await getJson("/api/groups"); await loadDashboard(); } catch { return showLoadError(); }
  render();
  toast(`Đã thêm tài khoản ${v.username}`);
}

document.addEventListener("click", (event) => {
  const hit = (name) => event.target.closest(`[data-${name}]`);
  const byId = (value) => ACCOUNTS.find((a) => a.id === +value);
  let el;
  if (hit("password")) return openOwnPassword();
  if (hit("acc-new")) return openNewAccount();
  if (hit("acc-cancel")) return document.getElementById("confirm").close();
  if (hit("acc-random")) return void (event.target.closest("form").elements.password.value = randomPassword());
  if ((el = hit("acc-reset"))) return openReset(byId(el.dataset.accReset));
  if ((el = hit("acc-lock"))) {
    const account = byId(el.dataset.accLock);
    if (!account.active) return setActive(account, true);
    return askDialog(`Khóa tài khoản ${esc(account.fullName)}?`, `<p class="mt-2 text-sm text-muted">Người này bị đăng xuất và không đăng nhập được cho tới khi mở khóa. Điểm và lịch sử vẫn giữ.</p>`, "Khóa", () => setActive(account, false));
  }
});
document.addEventListener("input", ({ target }) => {
  if (target.id !== "acc-find") return;
  accFind = target.value;
  document.getElementById("acc-list").innerHTML = accountRows();
});
// Quản trị viên không thuộc nhóm nào.
document.addEventListener("change", ({ target }) => {
  if (target.name === "role" && target.form?.id === "acc-new") target.form.querySelector("[data-acc-group]").hidden = target.value === "ADMIN";
});
document.addEventListener("submit", (event) => {
  if (!["acc-new", "acc-reset", "acc-own"].includes(event.target.id)) return;
  event.preventDefault();
  submitAccount(event.target);
});
addEventListener("hashchange", async () => {
  if (!me || role !== "admin" || location.hash !== "#tai-khoan") return;
  try { await loadAccounts(); render(); } catch { toast("Chưa cập nhật được danh sách"); }
});
