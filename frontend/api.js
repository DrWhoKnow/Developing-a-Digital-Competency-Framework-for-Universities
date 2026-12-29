// ===== ĐĂNG NHẬP VÀ DỮ LIỆU TỪ MÁY CHỦ =====
// Màn Tổng quan dùng dữ liệu thật. Văn bản, Duyệt đề xuất, Cài đặt và chatbot còn là dữ liệu mẫu (giai đoạn sau).
let me = null;

const csrfToken = () => decodeURIComponent(document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] ?? "");
const send = (url, body) => fetch(url, { method: "POST", headers: { "X-XSRF-TOKEN": csrfToken() }, body });
async function getJson(url) {
  const response = await fetch(url);
  if (!response.ok) throw Object.assign(new Error(url), { status: response.status });
  return response.json();
}

const fill = (list, items) => list.splice(0, list.length, ...items);
const dayMonth = (iso) => iso.slice(8, 10) + "/" + iso.slice(5, 7);
function toTask(t) {
  const today = new Date().toLocaleDateString("sv-SE"); // yyyy-mm-dd theo giờ máy
  const late = t.status === "OPEN" && t.dueDate && t.dueDate < today;
  const [s, st] = t.status === "WAITING" ? ["wait", "Chờ xác nhận"] : late ? ["late", `Quá hạn ${dayMonth(t.dueDate)}`] : ["todo", t.dueDate ? `Hạn ${dayMonth(t.dueDate)}` : "Chưa nộp"];
  return { t: t.criterion, a: t.area, d: t.description, p: t.points, s, st };
}
function useFramework({ areas, levels }) {
  fill(AREAS, areas.map((a) => {
    const items = a.criteria.map((c) => [c.name, c.points, c.maxPoints]);
    return { id: a.code, name: a.name, icon: a.icon, group: a.group, items, got: sum(items.map((i) => i[1])), max: sum(items.map((i) => i[2])) };
  }));
  fill(LEVELS, levels.map((l, i) => [l.minPoints, levels[i + 1]?.minPoints ?? 100, l.name]));
}

const showSidebar = (on) => document.getElementById("sidebar").classList.toggle("lg:block", on);
async function start() {
  try {
    me = await getJson("/api/me");
    role = me.role === "ADMIN" ? "admin" : "user";
    if (role === "admin") {
      useFramework(await getJson("/api/framework"));
      history.replaceState(null, "", adminHash());
    } else {
      const overview = await getJson("/api/overview");
      useFramework(overview);
      SCORE = overview.score;
      fill(TODO, overview.tasks.map(toTask));
      history.replaceState(null, "", HASH.user);
    }
  } catch (error) {
    if (error.status === 401) return showLogin();
    return showLoadError();
  }
  showSidebar(true);
  renderChat();
  render();
}

const screen = (inner) => showSidebar(false) || `<main class="grid min-h-dvh flex-1 place-items-center p-4"><div class="${CARD} w-full max-w-sm p-6 sm:p-8">
  <p class="mb-6 flex items-center gap-2 text-sm font-semibold"><span class="grid size-8 place-items-center rounded-lg bg-primary text-primary-foreground">${ic("gauge")}</span>Khung năng lực số</p>${inner}</div></main>`;
const FIELD = "mt-2 mb-4 block h-11 w-full rounded-xl border border-border-strong bg-surface px-3 text-base";
function showLogin() {
  document.getElementById("main").innerHTML = screen(`<h1 class="mb-5 text-xl font-semibold">Đăng nhập</h1>
    <form id="login"><label class="text-sm font-medium">Tên đăng nhập<input name="username" autocomplete="username" required class="${FIELD}"></label>
      <label class="text-sm font-medium">Mật khẩu<input name="password" type="password" autocomplete="current-password" required class="${FIELD}"></label>
      <p id="login-error" role="alert" class="mb-3 text-sm text-(--error-strong) empty:hidden"></p>
      <button class="${B.primary} w-full">Đăng nhập</button></form>`);
}
function showLoadError() {
  document.getElementById("main").innerHTML = screen(`<h1 class="text-lg font-semibold">Không tải được dữ liệu</h1><p class="mt-2 mb-5 text-sm text-muted">Kiểm tra máy chủ đã chạy chưa rồi thử lại.</p><button type="button" data-reload class="${B.primary} w-full">Thử lại</button>`);
}

async function logout() {
  const response = await send("/api/logout").catch(() => null);
  if (response?.ok) return location.reload(); // tải lại để không còn dữ liệu của người trước trên trang
  toast("Chưa đăng xuất được, thử lại");
}

document.addEventListener("submit", async (event) => {
  if (event.target.id !== "login") return;
  event.preventDefault();
  const form = event.target, button = form.querySelector("button"), message = form.querySelector("#login-error");
  button.disabled = true;
  message.textContent = "";
  try {
    await fetch("/api/me"); // lấy cookie CSRF trước khi gửi
    const response = await send("/api/login", new URLSearchParams(new FormData(form)));
    if (response.ok) return await start();
    message.textContent = response.status === 401 ? "Sai tên đăng nhập hoặc mật khẩu" : "Không đăng nhập được, tải lại trang rồi thử lại";
  } catch {
    message.textContent = "Không kết nối được máy chủ";
  }
  button.disabled = false;
});
start();
