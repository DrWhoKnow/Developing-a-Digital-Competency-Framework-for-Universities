// ===== ĐĂNG NHẬP VÀ DỮ LIỆU TỪ MÁY CHỦ =====
// Màn Tổng quan dùng dữ liệu thật. Văn bản, Duyệt đề xuất, Cài đặt và chatbot còn là dữ liệu mẫu (giai đoạn sau).
let me = null;

const csrfToken = () => decodeURIComponent(document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] ?? "");
const send = (url, body, type, method = "POST") => fetch(url, { method, headers: { "X-XSRF-TOKEN": csrfToken(), ...(type && { "Content-Type": type }) }, body });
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
const toAreas = (areas) => areas.map((a) => {
  const items = a.criteria.map((c) => [c.name, c.points, c.maxPoints, c.needsReview]);
  return { id: a.code, name: a.name, icon: a.icon, group: a.group, items, got: sum(items.map((i) => i[1])), max: sum(items.map((i) => i[2])) };
});
const toLevels = (levels) => levels.map((l, i) => [l.minPoints, levels[i + 1]?.minPoints ?? 100, l.name]);
function useFramework({ version, publishedOn, areas, levels }) {
  FRAMEWORK = { version, publishedOn };
  fill(AREAS, toAreas(areas));
  fill(LEVELS, toLevels(levels));
}
async function loadAdmin() {
  GROUPS = await getJson("/api/groups");
  if (!GROUPS.some((g) => g.id === groupId)) groupId = 1;
  const [framework] = await Promise.all([getJson(inGroup("/api/framework")), loadVersions(), loadDashboard(), loadProposals(), loadKnowledge(), loadSettings(), loadAccounts()]);
  useFramework(framework);
}

const showSidebar = (on) => document.getElementById("sidebar").classList.toggle("lg:block", on);
async function start() {
  try {
    me = await getJson("/api/me");
    role = me.role === "ADMIN" ? "admin" : "user";
    if (role === "admin") {
      await loadAdmin();
    } else {
      const [overview, groups] = await Promise.all([getJson("/api/overview"), getJson("/api/groups")]);
      GROUPS = groups;
      useFramework(overview);
      SCORE = overview.score;
      fill(TODO, overview.tasks.map(toTask));
      if (me.chatbot && me.chatEnabled) await loadChat();
    }
    history.replaceState(null, "", pageHash());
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
      <button class="${B.primary} w-full">Đăng nhập</button></form><div id="google"></div>`);
  const failed = new URLSearchParams(location.search).has("loi");
  if (failed) document.getElementById("login-error").textContent = "Tài khoản Google này chưa được cấp quyền vào hệ thống";
  getJson("/api/login-options").then(({ google }) => {
    const slot = document.getElementById("google");
    if (google && slot) slot.innerHTML = `<a href="/oauth2/authorization/google" class="${B.outline} mt-3 w-full">Đăng nhập bằng Google</a>`;
  }).catch(() => {}); // không hỏi được thì vẫn đăng nhập bằng mật khẩu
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
    message.textContent = response.status === 401 ? "Sai tên đăng nhập hoặc mật khẩu, hoặc tài khoản đã bị khóa"
      : response.status === 429 ? "Sai quá nhiều lần. Thử lại sau 15 phút." : "Không đăng nhập được, tải lại trang rồi thử lại";
  } catch {
    message.textContent = "Không kết nối được máy chủ";
  }
  button.disabled = false;
});
start();
