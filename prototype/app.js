// ===== KHUNG APP, ĐIỀU HƯỚNG, SỰ KIỆN =====
// Vai trò trong bản mẫu chỉ để xem giao diện. Bản thật lấy vai trò từ đăng nhập và kiểm ở máy chủ.
const HASH = { admin: "#duyet-de-xuat", user: "#tong-quan" };
const ADMIN_PAGES = { "#van-ban": ["Văn bản", () => docsPage()], "#duyet-de-xuat": ["Duyệt đề xuất", () => reviewA()], "#cai-dat": ["Cài đặt", () => settingsPage()] };
const adminHash = () => (ADMIN_PAGES[location.hash] ? location.hash : HASH.admin);
const stored = (key) => { try { return localStorage.getItem(key); } catch { return null; } };
const store = (key, value) => { try { localStorage.setItem(key, value); } catch { /* trình duyệt chặn lưu */ } };
let role = location.hash === HASH.user ? "user" : "admin";
let homeView = stored("homeView") === "area" ? "area" : "todo";
let bot = "Claude";

const NAV = {
  admin: [["layout-dashboard", "Tổng quan"], ["list-tree", "Khung năng lực"], ["file-text", "Văn bản", "#van-ban"], ["list-checks", "Duyệt đề xuất", "#duyet-de-xuat"], ["clipboard-check", "Đánh giá"], ["settings", "Cài đặt", "#cai-dat"]],
  user: [["layout-dashboard", "Tổng quan", "#tong-quan"], ["list-tree", "Khung năng lực"], ["clipboard-check", "Đánh giá của tôi"], ["settings", "Cài đặt"]],
};
const navHtml = () => `<div class="flex h-14 items-center gap-2 px-4 text-sm font-semibold"><span class="grid size-8 place-items-center rounded-lg bg-primary text-primary-foreground">${ic("gauge")}</span>Khung năng lực số</div>
  <nav aria-label="Menu chính" class="flex flex-col gap-1 p-2">${NAV[role].map(([icon, name, hash]) => { const on = hash && (role === "user" || hash === adminHash()); return `<a href="${hash || HASH[role]}" ${on ? 'aria-current="page"' : hash ? "data-close-menu" : "data-soon"} class="flex h-10 items-center gap-3 rounded-xl px-3 text-sm ${on ? "bg-primary-light font-medium text-primary" : "text-foreground hover:bg-item-hover"}">${ic(icon)}<span class="flex-1">${name}</span>${hash === HASH.admin && pending() && !published ? `<span class="text-xs tabular-nums">${pending()}</span>` : ""}</a>`; }).join("")}</nav>`;

const MENU = "absolute right-0 z-20 mt-2 flex w-60 flex-col gap-1 rounded-xl border border-border bg-surface-overlay p-1 shadow-popover";
const menuItem = (attr, label, on) => `<button type="button" ${attr} class="flex h-10 cursor-pointer items-center justify-between rounded-lg px-3 text-sm hover:bg-item-hover">${label}${on ? ic("check") : ""}</button>`;
const SUMMARY = "cursor-pointer list-none [&::-webkit-details-marker]:hidden flex h-10 items-center gap-2 rounded-xl text-sm";
const botMenu = () => `<details data-menu-box class="relative"><summary class="${SUMMARY} border border-border-strong bg-surface px-3 hover:bg-button-hover"><span class="hidden sm:inline">${ic("bot")}</span><span class="hidden text-muted sm:inline">Chatbot:</span>${bot}${ic("chevron-down")}</summary>
  <div class="${MENU}">${connected().map(({ id: n }) => menuItem(`data-bot="${n}"`, n, n === bot)).join("")}</div></details>`;
const accountMenu = () => {
  const [initials, name] = role === "admin" ? ["QT", "Quản trị"] : ["PT", "Nguyễn Thị Phương Thảo"];
  return `<details data-menu-box class="relative"><summary aria-label="Tài khoản: ${name}" class="${SUMMARY} px-1 hover:bg-item-hover"><span class="grid size-8 shrink-0 place-items-center rounded-full bg-secondary text-xs font-medium">${initials}</span><span class="hidden whitespace-nowrap md:inline">${name}</span>${ic("chevron-down", "hidden size-4 md:block")}</summary>
    <div class="${MENU}"><p class="px-3 pt-2 pb-1 text-xs text-muted">Xem bản mẫu với vai trò</p>${menuItem('data-role="admin"', "Quản trị", role === "admin")}${menuItem('data-role="user"', "Chuyên viên", role === "user")}</div></details>`;
};

function homePage() {
  const tab = (id, label) => `<button type="button" role="tab" aria-selected="${homeView === id}" data-view="${id}" class="h-9 cursor-pointer rounded-lg px-4 text-sm whitespace-nowrap ${homeView === id ? "bg-surface font-medium text-foreground shadow-(--shadow-segment-thumb)" : "text-muted hover:text-foreground"}">${label}</button>`;
  return `<section data-block="ladder" class="${CARD} p-5 sm:p-6">${headline()}${ladder()}</section>
    <div role="tablist" aria-label="Kiểu xem" class="my-1 flex w-fit gap-1 rounded-xl bg-secondary p-1">${tab("todo", "Việc cần làm")}${tab("area", "Theo lĩnh vực")}</div>
    ${homeView === "area" ? homeB() : homeA()}`;
}
function render() {
  const isAdmin = role === "admin";
  if (isAdmin) delete document.body.dataset.chat;
  document.getElementById("sidebar").innerHTML = navHtml();
  document.getElementById("drawer").innerHTML = navHtml();
  document.getElementById("main").innerHTML = `<header class="flex h-14 items-center gap-2 border-b border-border bg-surface px-4 sm:gap-3 sm:px-6">
      <button type="button" data-open-menu aria-label="Mở menu" class="-ml-2 grid size-10 shrink-0 cursor-pointer place-items-center rounded-xl hover:bg-item-hover lg:hidden">${ic("menu", "size-5")}</button>
      <h1 class="mr-auto min-w-0 truncate text-xl font-semibold">${isAdmin ? ADMIN_PAGES[adminHash()][0] : "Tổng quan"}</h1>
      ${isAdmin ? botMenu() : `<button type="button" data-open-chat aria-label="Hỏi chatbot" class="${B.outline} max-sm:w-10 max-sm:px-0">${ic("message-circle")}<span class="hidden sm:inline">Hỏi chatbot</span></button>`}${accountMenu()}</header>
    <main class="@container mx-auto max-w-6xl p-4 sm:p-6"><div class="flex flex-col gap-3">${isAdmin ? ADMIN_PAGES[adminHash()][1]() : homePage()}</div></main>`;
}

let toastTimer;
function toast(text) {
  document.getElementById("toast").innerHTML = `<p class="rounded-xl border border-border bg-surface-overlay px-4 py-3 text-sm shadow-popover">${esc(text)}</p>`;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { document.getElementById("toast").innerHTML = ""; }, 3500);
}
function setView(view) { homeView = view; store("homeView", view); }
function showTarget(target) {
  if (target.view) setView(target.view);
  if (target.area) areaSel = target.area;
  render();
  const block = document.querySelector(`[data-block="${target.block}"]`);
  block.scrollIntoView({ behavior: matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth", block: "center" });
  block.toggleAttribute("data-flash", true);
  setTimeout(() => block.removeAttribute("data-flash"), 1800);
}
function setRole(next) { role = next; history.replaceState(null, "", HASH[next]); render(); scrollTo(0, 0); }
function confirmPublish() {
  const count = (s) => PROPS.filter((p) => p.s === s).length;
  const dialog = document.getElementById("confirm");
  dialog.innerHTML = `<h2 class="text-lg font-semibold">Ban hành khung phiên bản 1.1?</h2><p class="mt-2 text-sm text-muted">Áp dụng ${count("ok")} đề xuất đã duyệt, bỏ ${count("no")} đề xuất bị từ chối. Điểm đã chấm vẫn giữ theo phiên bản cũ.</p>
    <form method="dialog" class="mt-6 flex justify-end gap-2"><button class="${B.outline}">Hủy</button><button value="yes" class="${B.primary}">Ban hành</button></form>`;
  dialog.returnValue = "";
  dialog.onclose = () => { if (dialog.returnValue === "yes") { published = true; render(); toast("Đã ban hành khung phiên bản 1.1"); } };
  dialog.showModal();
}

function decide(status, id) {
  PROPS[id - 1].s = status;
  editing = 0; balanced = balanceOpen = false; current = id;
  if (status !== "wait") current = (PROPS.find((p) => p.s === "wait" && p.id > id) || PROPS.find((p) => p.s === "wait") || PROPS[id - 1]).id;
}
document.addEventListener("click", (event) => {
  const hit = (name) => event.target.closest(`[data-${name}]`);
  for (const box of document.querySelectorAll("[data-menu-box][open]")) if (!box.contains(event.target)) box.open = false;
  let el;
  if (hit("open-menu")) return void (document.body.dataset.menu = "");
  if (hit("close-menu")) return void delete document.body.dataset.menu;
  if ((el = hit("key"))) return askKey(el.dataset.key);
  if ((el = hit("unlink"))) return unlink(el.dataset.unlink);
  if ((el = hit("retry"))) { const doc = DOCS.find((d) => d.id === +el.dataset.retry); doc.retry = true; readDoc(doc); return render(); }
  if (hit("open-chat")) { document.body.dataset.chat = ""; return document.getElementById("question").focus(); }
  if (hit("close-chat")) return void delete document.body.dataset.chat;
  if (hit("new-chat")) return newChat();
  if (hit("soon")) { event.preventDefault(); delete document.body.dataset.menu; return toast("Phần này chưa có trong bản mẫu"); }
  if ((el = hit("ask"))) return ask(el.dataset.ask);
  if ((el = hit("show"))) {
    if (!matchMedia("(min-width: 1280px)").matches) delete document.body.dataset.chat;
    return showTarget(messages[el.dataset.show].target);
  }
  if (hit("publish")) return confirmPublish();
  if ((el = hit("role"))) return setRole(el.dataset.role);
  if ((el = hit("bot"))) { bot = el.dataset.bot; renderChat(); toast(`Lần đọc văn bản sau sẽ dùng ${bot}`); }
  else if ((el = hit("view"))) setView(el.dataset.view);
  else if ((el = hit("act"))) { const [status, id] = el.dataset.act.split(","); decide(status, +id); }
  else if ((el = hit("edit"))) { current = +el.dataset.edit; editing = editing === current ? 0 : current; }
  else if ((el = hit("step"))) { const [id, step] = el.dataset.step.split(",").map(Number); PROPS[id - 1].to = Math.min(20, Math.max(1, PROPS[id - 1].to + step)); }
  else if (hit("balance")) balanceOpen = !balanceOpen;
  else if (hit("apply")) { balanced = true; balanceOpen = false; }
  else if ((el = hit("area"))) { areaSel = el.dataset.area; setView("area"); }
  else if ((el = hit("pick"))) { if (current === +el.dataset.pick) return; current = +el.dataset.pick; }
  else return;
  render();
});
document.addEventListener("submit", (event) => { if (event.target.id === "ask") { event.preventDefault(); ask(document.getElementById("question").value); } });
document.addEventListener("input", (event) => { if (event.target.id === "question") updateSend(); });
document.addEventListener("keydown", (event) => {
  // isComposing: đang gõ dấu tiếng Việt thì Enter chỉ chốt chữ, không gửi.
  if (event.target.id === "question" && event.key === "Enter" && !event.shiftKey && !event.isComposing) { event.preventDefault(); return ask(event.target.value); }
  if (event.key !== "Escape") return;
  for (const box of document.querySelectorAll("[data-menu-box][open]")) box.open = false;
  delete document.body.dataset.menu;
  delete document.body.dataset.chat;
});
addEventListener("hashchange", () => { role = location.hash === HASH.user ? "user" : "admin"; render(); scrollTo(0, 0); });
new MutationObserver(() => { if (document.querySelector("i[data-lucide]")) lucide.createIcons(); }).observe(document.body, { childList: true, subtree: true });
renderChat();
render();
