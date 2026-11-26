(function () {
  const root = document.documentElement;
  const menu = document.getElementById("site-menu");
  const wideQuery = window.matchMedia("(min-width: 60rem)");

  function syncNav(event) {
    const wide = wideQuery.matches;
    root.classList.toggle("is-wide", wide);
    root.classList.toggle("is-narrow", !wide);
    if (!menu) return;
    const wasOpen = menu.matches(":popover-open");
    if (wide) {
      menu.removeAttribute("popover");
      return;
    }
    if (!menu.hasAttribute("popover")) {
      menu.setAttribute("popover", "auto");
    }
    if (wasOpen && event && typeof menu.showPopover === "function") {
      menu.showPopover();
    }
  }

  syncNav();
  wideQuery.addEventListener("change", syncNav);

  const navCatalog = [
    ["stats", "统计"],
    ["bills", "我的账单"],
    ["review", "审核"],
    ["entry", "录入"],
    ["users", "用户"],
    ["roles", "权限"]
  ];
  const navItems = navCatalog.map(function (item) { return item[0]; });
  const defaultRoles = [
    { id: "user", name: "普通用户" },
    { id: "leader", name: "领导" },
    { id: "admin", name: "管理员" }
  ];
  const defaultUsers = [
    { id: "chen", name: "陈晓", dept: "市场部", roleId: "user" },
    { id: "zhou", name: "周宁", dept: "人力", roleId: "leader" },
    { id: "zhao", name: "赵衡", dept: "研发", roleId: "user" },
    { id: "lin", name: "林可", dept: "行政", roleId: "user" },
    { id: "wu", name: "吴迪", dept: "财务", roleId: "admin" }
  ];
  const billStats = {
    chen: { title: "陈晓的十一月", sum: "15,740", count: "3", money: "¥15,740", caption: "陈晓的账单", lede: "3 笔都是差旅。2 笔待审核，1 笔已支付。", pendingCount: "2 笔", pending: "¥11,460", paidCount: "1 笔", paid: "¥4,280", rejectedCount: "0 笔", rejected: "¥0", months: [3200, 860, 540, 2100, 4680, 15740] },
    zhou: { title: "周宁的十一月", sum: "2,740", count: "2", money: "¥2,740", caption: "周宁的账单", lede: "2 笔餐饮。1 笔待审核，1 笔已支付。", pendingCount: "1 笔", pending: "¥1,860", paidCount: "1 笔", paid: "¥880", rejectedCount: "0 笔", rejected: "¥0", months: [420, 960, 0, 1280, 640, 2740] },
    zhao: { title: "赵衡的十一月", sum: "282", count: "2", money: "¥282", caption: "赵衡的账单", lede: "2 笔交通。1 笔已支付，1 笔还待提交。", pendingCount: "0 笔", pending: "¥0", paidCount: "1 笔", paid: "¥186", rejectedCount: "0 笔", rejected: "¥0", months: [0, 120, 80, 0, 210, 282] },
    lin: { title: "林可的十一月", sum: "3,040", count: "2", money: "¥3,040", caption: "林可的账单", lede: "2 笔办公。1 笔已支付，1 笔已通过。", pendingCount: "0 笔", pending: "¥0", paidCount: "1 笔", paid: "¥2,400", rejectedCount: "0 笔", rejected: "¥0", months: [800, 400, 1200, 600, 900, 3040] },
    wu: { title: "吴迪的十一月", sum: "320", count: "1", money: "¥320", caption: "吴迪的账单", lede: "1 笔餐饮已被驳回。", pendingCount: "0 笔", pending: "¥0", paidCount: "0 笔", paid: "¥0", rejectedCount: "1 笔", rejected: "¥320", months: [0, 260, 180, 0, 90, 320] }
  };
  const defaultPerms = {
    user: { stats: true, bills: true, review: false, entry: true, users: false, roles: false },
    leader: { stats: true, bills: true, review: true, entry: true, users: false, roles: false },
    admin: { stats: true, bills: true, review: true, entry: true, users: true, roles: true }
  };

  function emptyPerm() {
    const perm = {};
    navItems.forEach(function (item) { perm[item] = false; });
    return perm;
  }

  function readJson(key) {
    try {
      const raw = localStorage.getItem(key);
      return raw ? JSON.parse(raw) : null;
    } catch (error) {
      return null;
    }
  }

  function writeJson(key, value) {
    try {
      localStorage.setItem(key, JSON.stringify(value));
    } catch (error) {
      /* 当前页仍按本次操作更新 */
    }
  }

  let roles = (function () {
    const saved = readJson("mp-roles");
    const loaded = Array.isArray(saved) && saved.length
      ? saved.filter(function (role) { return role && role.id && role.name; })
      : defaultRoles.map(function (role) { return { id: role.id, name: role.name }; });
    defaultRoles.forEach(function (role) {
      if (!loaded.some(function (item) { return item.id === role.id; })) {
        loaded.unshift({ id: role.id, name: role.name });
      }
    });
    return loaded;
  })();
  let users = (function () {
    const saved = readJson("mp-users");
    const source = Array.isArray(saved) && saved.length ? saved : defaultUsers;
    return source.filter(function (user) { return user && user.id && user.name; }).map(function (user) {
      return { id: user.id, name: user.name, dept: user.dept || "", roleId: user.roleId };
    });
  })();

  function roleById(id) {
    return roles.filter(function (role) { return role.id === id; })[0] || roles[0];
  }

  function userById(id) {
    return users.filter(function (user) { return user.id === id; })[0] || users[0];
  }

  function normalizeUsers() {
    users.forEach(function (user) {
      if (!roles.some(function (role) { return role.id === user.roleId; })) user.roleId = roles[0].id;
    });
  }
  normalizeUsers();

  function clonePerms(source) {
    const next = {};
    roles.forEach(function (role) {
      next[role.id] = emptyPerm();
      navItems.forEach(function (item) {
        const saved = source && source[role.id];
        if (saved && typeof saved[item] === "boolean") next[role.id][item] = saved[item];
        else if (defaultPerms[role.id]) next[role.id][item] = !!defaultPerms[role.id][item];
      });
    });
    return next;
  }

  let navPerms = clonePerms(readJson("mp-nav-perms") || defaultPerms);

  function persist() {
    writeJson("mp-roles", roles);
    writeJson("mp-users", users);
    writeJson("mp-nav-perms", navPerms);
  }

  function canSee(roleId, item) {
    return !!(navPerms[roleId] && navPerms[roleId][item]);
  }

  function readUser() {
    try {
      const saved = sessionStorage.getItem("mp-user");
      if (users.some(function (user) { return user.id === saved; })) return saved;
      const oldRole = sessionStorage.getItem("mp-role");
      if (oldRole === "leader") return "zhou";
      if (oldRole === "admin") return "wu";
    } catch (error) {
      return "chen";
    }
    return "chen";
  }

  const sampleUserId = { user: "chen", leader: "zhou", admin: "wu" };

  function renderPersonas() {
    const list = document.getElementById("persona-list");
    if (!list) return;
    list.replaceChildren();
    const ordered = defaultRoles.map(function (role) {
      return roles.filter(function (item) { return item.id === role.id; })[0] || role;
    }).concat(roles.filter(function (role) {
      return !defaultRoles.some(function (item) { return item.id === role.id; });
    }));
    const used = {};
    ordered.forEach(function (role) {
      const preferredId = sampleUserId[role.id];
      let person = preferredId ? users.filter(function (user) { return user.id === preferredId; })[0] : null;
      if (!person) {
        person = users.filter(function (user) {
          return user.roleId === role.id && !used[user.id];
        })[0];
      }
      if (!person) person = users.filter(function (user) { return !used[user.id]; })[0] || users[0];
      if (!person) return;
      used[person.id] = true;
      const item = document.createElement("li");
      const link = document.createElement("a");
      link.href = "index.html";
      link.setAttribute("data-enter", person.id);
      link.setAttribute("data-enter-role", role.id);
      link.append(document.createTextNode(person.name + " · " + (person.dept || "未分配部门")));
      const mark = document.createElement("span");
      mark.textContent = role.id === "user" ? "普通用户" : role.name;
      link.appendChild(mark);
      item.appendChild(link);
      list.appendChild(item);
    });
  }

  function formatAxis(value) {
    if (value >= 10000) {
      const wan = value / 10000;
      return (wan % 1 === 0 ? wan.toFixed(0) : wan.toFixed(1)) + "万";
    }
    return String(Math.round(value));
  }

  function drawMineChart(stats) {
    const svg = document.getElementById("mine-chart");
    const caption = document.getElementById("mine-chart-caption");
    const desc = document.getElementById("mine-chart-desc");
    if (!svg || !stats.months) return;
    const values = stats.months;
    const months = ["6月", "7月", "8月", "9月", "10月", "11月"];
    const peak = Math.max.apply(null, values.concat([1]));
    const step = peak <= 500 ? 100 : peak <= 2000 ? 500 : peak <= 8000 ? 2000 : 4000;
    const ceiling = Math.max(step, Math.ceil(peak / step) * step);
    const centers = [104, 196, 288, 380, 472, 564];
    const top = 28;
    const base = 186;
    const span = base - top;
    let marks = "";
    [4, 3, 2, 1, 0].forEach(function (tick) {
      const ratio = tick / 4;
      const y = top + (1 - ratio) * span;
      marks += '<line x1="72" y1="' + y.toFixed(1) + '" x2="612" y2="' + y.toFixed(1) + '" stroke="currentColor" stroke-opacity="0.28"></line>';
      marks += '<text x="0" y="' + (y + 4).toFixed(1) + '" fill="currentColor" font-size="12">' + formatAxis(ceiling * ratio) + "</text>";
    });
    let bars = "";
    values.forEach(function (value, index) {
      const barHeight = (value / ceiling) * span;
      const y = base - barHeight;
      const x = centers[index] - 16;
      if (barHeight > 0) {
        bars += '<rect x="' + x + '" y="' + y.toFixed(1) + '" width="32" height="' + Math.max(barHeight, 2).toFixed(1) + '" fill="currentColor"></rect>';
      }
      bars += '<text x="' + centers[index] + '" y="212" text-anchor="middle" fill="currentColor" font-size="12">' + months[index] + "</text>";
    });
    const summary = months.map(function (month, index) { return month + " " + values[index] + " 元"; }).join("，");
    if (desc) desc.textContent = summary;
    svg.innerHTML = '<title id="mine-chart-title">近六月本人提交金额</title>' + svg.querySelector("desc").outerHTML + '<g aria-hidden="true">' + marks + bars + "</g>";
    if (caption) caption.textContent = "纵轴是本人每月提交的报销金额。十一月 " + values[5].toLocaleString("zh-CN") + " 元。";
  }

  function applyUser(userId) {
    const current = userById(userId);
    const role = roleById(current.roleId);
    const stats = billStats[current.id] || billStats.chen;
    try {
      sessionStorage.setItem("mp-user", current.id);
    } catch (error) {
      /* 仍按本次点击展示 */
    }
    const who = current.name + " · " + role.name;
    document.querySelectorAll("[data-who]").forEach(function (node) {
      node.textContent = who;
    });
    document.querySelectorAll("[data-avatar]").forEach(function (node) {
      node.textContent = current.name.charAt(0);
    });
    renderPersonas();
    const roleId = role.id;
    document.querySelectorAll("[data-nav]").forEach(function (node) {
      const item = node.getAttribute("data-nav");
      if (canSee(roleId, item)) node.removeAttribute("hidden");
      else node.setAttribute("hidden", "");
    });
    const page = document.body.getAttribute("data-page");
    const pageOk = !page || canSee(roleId, page);
    document.querySelectorAll("[data-page-deny]").forEach(function (node) {
      if (pageOk) node.setAttribute("hidden", "");
      else node.removeAttribute("hidden");
    });
    document.querySelectorAll("main > *").forEach(function (node) {
      if (node.hasAttribute("data-page-deny")) return;
      if (!pageOk) node.setAttribute("hidden", "");
      else if (!node.hasAttribute("data-stats") && !node.hasAttribute("data-page")) node.removeAttribute("hidden");
    });
    document.querySelectorAll("[data-page]").forEach(function (node) {
      if (pageOk) node.removeAttribute("hidden");
      else node.setAttribute("hidden", "");
    });
    const company = canSee(roleId, "review") || canSee(roleId, "roles") || canSee(roleId, "users");
    document.querySelectorAll("[data-stats]").forEach(function (node) {
      const show = pageOk && ((node.getAttribute("data-stats") === "company") === company);
      if (show) node.removeAttribute("hidden");
      else node.setAttribute("hidden", "");
    });
    const title = document.getElementById("mine-title");
    if (title) title.textContent = stats.title;
    const sumNode = document.getElementById("mine-sum");
    if (sumNode) sumNode.textContent = stats.sum;
    const lede = document.getElementById("mine-lede");
    if (lede) lede.textContent = stats.lede;
    ["pending", "paid", "rejected"].forEach(function (key) {
      const countNode = document.getElementById("mine-" + key + "-count");
      const moneyNode = document.getElementById("mine-" + key);
      if (countNode) countNode.textContent = stats[key + "Count"];
      if (moneyNode) moneyNode.textContent = stats[key];
    });
    drawMineChart(stats);
    document.querySelectorAll("[data-owner]").forEach(function (row) {
      row.hidden = row.getAttribute("data-owner") !== current.id;
    });
    const tally = document.querySelector("[data-tally]");
    if (tally) {
      const count = tally.querySelector("[data-count]");
      const sum = tally.querySelector("[data-sum]");
      if (count) count.textContent = stats.count;
      if (sum) sum.textContent = stats.money;
    }
    const caption = document.querySelector("[data-mine]");
    if (caption) caption.textContent = stats.caption;
  }

  function showNote(id, text) {
    const note = document.getElementById(id);
    if (!note) return;
    note.textContent = text;
    note.hidden = false;
  }

  function visibleNavNames(roleId) {
    const names = navCatalog.filter(function (item) { return canSee(roleId, item[0]); }).map(function (item) { return item[1]; });
    return names.length ? names.join("、") : "未开放栏目";
  }

  function renderRoleList() {
    const body = document.getElementById("role-body");
    if (!body) return;
    body.replaceChildren();
    roles.forEach(function (role) {
      const row = document.createElement("tr");
      const name = document.createElement("th");
      name.scope = "row";
      name.textContent = role.name;
      const access = document.createElement("td");
      access.textContent = visibleNavNames(role.id);
      const actions = document.createElement("td");
      const group = document.createElement("div");
      group.className = "row-actions";
      const edit = document.createElement("button");
      edit.type = "button";
      edit.className = "button";
      edit.textContent = "编辑";
      edit.setAttribute("data-edit-role", role.id);
      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "button";
      remove.textContent = "删除";
      remove.setAttribute("data-delete-role", role.id);
      group.append(edit, remove);
      actions.appendChild(group);
      row.append(name, access, actions);
      body.appendChild(row);
    });
  }

  function fillRoleDialog(roleId) {
    const dialog = document.getElementById("role-dialog");
    const title = document.getElementById("role-dialog-title");
    const input = document.getElementById("dialog-role-name");
    const host = document.getElementById("dialog-perms");
    const note = document.getElementById("dialog-note");
    if (!dialog || !title || !input || !host) return;
    dialog.dataset.roleId = roleId || "";
    title.textContent = roleId ? "编辑角色" : "新增角色";
    input.value = roleId ? roleById(roleId).name : "";
    if (note) note.hidden = true;
    host.replaceChildren();
    navCatalog.forEach(function (item) {
      const choice = document.createElement("span");
      choice.className = "choice";
      const box = document.createElement("input");
      box.type = "checkbox";
      box.id = "dialog-perm-" + item[0];
      box.setAttribute("data-dialog-item", item[0]);
      box.checked = roleId ? canSee(roleId, item[0]) : item[0] === "stats" || item[0] === "bills" || item[0] === "entry";
      const label = document.createElement("label");
      label.htmlFor = box.id;
      label.textContent = item[1];
      choice.append(box, label);
      host.appendChild(choice);
    });
    if (typeof dialog.showModal === "function") dialog.showModal();
  }

  function renderUserTable() {
    const body = document.getElementById("user-body");
    if (!body) return;
    body.replaceChildren();
    users.forEach(function (user) {
      const row = document.createElement("tr");
      const name = document.createElement("th");
      name.scope = "row";
      name.textContent = user.name;
      const dept = document.createElement("td");
      dept.textContent = user.dept;
      const roleCell = document.createElement("td");
      const select = document.createElement("select");
      select.id = "assign-" + user.id;
      select.setAttribute("aria-label", user.name + "的角色");
      select.setAttribute("data-user-role", user.id);
      roles.forEach(function (role) {
        const option = document.createElement("option");
        option.value = role.id;
        option.textContent = role.name;
        option.selected = role.id === user.roleId;
        select.appendChild(option);
      });
      roleCell.appendChild(select);
      row.append(name, dept, roleCell);
      body.appendChild(row);
    });
  }

  function refreshScreens() {
    renderRoleList();
    renderUserTable();
    renderPersonas();
    if (!document.body.classList.contains("gate-page")) applyUser(readUser());
  }

  if (!document.body.classList.contains("gate-page")) applyUser(readUser());
  refreshScreens();

  function placeAccountMenu(menu) {
    const trigger = document.querySelector('[aria-controls="' + menu.id + '"]');
    if (!trigger) return;
    const rect = trigger.getBoundingClientRect();
    const menuRect = menu.getBoundingClientRect();
    let top = rect.bottom + 6;
    let left = rect.right - menuRect.width;
    if (left < 8) left = 8;
    if (left + menuRect.width > window.innerWidth - 8) left = window.innerWidth - menuRect.width - 8;
    if (top + menuRect.height > window.innerHeight - 8) top = Math.max(8, rect.top - menuRect.height - 6);
    menu.style.insetBlockStart = top + "px";
    menu.style.insetInlineStart = left + "px";
    menu.style.insetInlineEnd = "auto";
  }

  document.querySelectorAll(".account__menu").forEach(function (menu) {
    const trigger = document.querySelector('[aria-controls="' + menu.id + '"]');
    if (!trigger) return;
    menu.addEventListener("toggle", function (event) {
      const open = event.newState === "open";
      trigger.setAttribute("aria-expanded", open ? "true" : "false");
      if (!open) return;
      placeAccountMenu(menu);
      requestAnimationFrame(function () { placeAccountMenu(menu); });
    });
  });

  document.addEventListener("click", function (event) {
    const userButton = event.target.closest("[data-user-set]");
    if (userButton) applyUser(userButton.getAttribute("data-user-set"));
    const edit = event.target.closest("[data-edit-role]");
    if (edit) {
      fillRoleDialog(edit.getAttribute("data-edit-role"));
      return;
    }
    const remove = event.target.closest("[data-delete-role]");
    if (!remove) return;
    const roleId = remove.getAttribute("data-delete-role");
    if (roles.length === 1) {
      showNote("role-note", "至少保留一个角色。");
      return;
    }
    const keepers = roles.filter(function (role) {
      return role.id !== roleId && canSee(role.id, "roles");
    });
    if (canSee(roleId, "roles") && !keepers.length) {
      showNote("role-note", "至少保留一个能看见「权限」的角色。");
      return;
    }
    const fallback = roles.filter(function (role) { return role.id !== roleId; })[0];
    roles = roles.filter(function (role) { return role.id !== roleId; });
    delete navPerms[roleId];
    users.forEach(function (user) {
      if (user.roleId === roleId) user.roleId = fallback.id;
    });
    persist();
    refreshScreens();
    showNote("role-note", "已删除该角色，原用户改到「" + fallback.name + "」。");
  });

  document.addEventListener("change", function (event) {
    const select = event.target.closest("[data-user-role]");
    if (!select) return;
    const person = userById(select.getAttribute("data-user-role"));
    person.roleId = select.value;
    persist();
    applyUser(readUser());
    const userNote = document.getElementById("user-note");
    if (userNote) userNote.hidden = false;
  });

  const roleAdd = document.getElementById("role-add");
  if (roleAdd) {
    roleAdd.addEventListener("click", function () {
      fillRoleDialog("");
    });
  }

  const roleDialog = document.getElementById("role-dialog");
  const roleDialogForm = document.getElementById("role-dialog-form");
  const roleDialogCancel = document.getElementById("dialog-cancel");
  if (roleDialog && roleDialogForm) {
    roleDialogCancel.addEventListener("click", function () {
      roleDialog.close();
    });
    roleDialogForm.addEventListener("submit", function (event) {
      event.preventDefault();
      const input = document.getElementById("dialog-role-name");
      const note = document.getElementById("dialog-note");
      const name = input ? input.value.trim() : "";
      if (!name) {
        if (note) {
          note.textContent = "角色名称不能为空。";
          note.hidden = false;
        }
        if (input) input.focus();
        return;
      }
      const editing = roleDialog.dataset.roleId || "";
      const next = emptyPerm();
      navItems.forEach(function (item) {
        const box = document.querySelector('[data-dialog-item="' + item + '"]');
        next[item] = !!(box && box.checked);
      });
      if (!next.roles) {
        const others = roles.some(function (role) {
          return role.id !== editing && canSee(role.id, "roles");
        });
        if (!others) {
          if (note) {
            note.textContent = "至少保留一个能看见「权限」的角色。";
            note.hidden = false;
          }
          return;
        }
      }
      if (editing) {
        roleById(editing).name = name;
        navPerms[editing] = next;
      } else {
        const id = "r" + Date.now().toString(36);
        roles.push({ id: id, name: name });
        navPerms[id] = next;
      }
      persist();
      refreshScreens();
      roleDialog.close();
      showNote("role-note", editing ? "已保存「" + name + "」。" : "已新增「" + name + "」。");
    });
    if (!("closedBy" in HTMLDialogElement.prototype)) {
      let pressedOutside = false;
      const outside = function (pointerEvent) {
        const rect = roleDialog.getBoundingClientRect();
        return pointerEvent.clientX < rect.left || pointerEvent.clientX > rect.right || pointerEvent.clientY < rect.top || pointerEvent.clientY > rect.bottom;
      };
      roleDialog.addEventListener("pointerdown", function (pointerEvent) {
        pressedOutside = outside(pointerEvent);
      });
      roleDialog.addEventListener("pointerup", function (pointerEvent) {
        if (pressedOutside && outside(pointerEvent)) roleDialog.close();
      });
    }
  }

  document.querySelectorAll("[data-enter]").forEach(function (link) {
    link.addEventListener("click", function () {
      const userId = link.getAttribute("data-enter");
      const roleId = link.getAttribute("data-enter-role");
      const person = userById(userId);
      if (person && roleId && person.roleId !== roleId) {
        person.roleId = roleId;
        persist();
      }
      try {
        sessionStorage.setItem("mp-user", userId);
      } catch (error) {
        /* 进入后按陈晓展示 */
      }
    });
  });

  if (document.body.classList.contains("gate-page")) {
    try {
      sessionStorage.removeItem("mp-user");
    } catch (error) {
      /* 保持未登录 */
    }
  }

  if (!Object.hasOwn(HTMLElement.prototype, "popover")) {
    import("https://unpkg.com/@oddbird/popover-polyfill@0.5.2/dist/popover.min.js").catch(function () {});
  }

  const tablist = document.querySelector("[data-dimensions]");
  if (tablist) {
    const tabs = Array.from(tablist.querySelectorAll("button"));

    function panelFor(tab) {
      return document.getElementById(tab.getAttribute("data-panel"));
    }

    function selectTab(tab) {
      tabs.forEach(function (item) {
        const selected = item === tab;
        item.setAttribute("aria-selected", selected ? "true" : "false");
        item.toggleAttribute("focusgroupstart", selected);
        const panel = panelFor(item);
        if (!panel) return;
        if (selected) {
          panel.removeAttribute("hidden");
          panel.tabIndex = 0;
        } else {
          panel.hidden = "until-found";
          panel.removeAttribute("tabindex");
        }
      });
      syncTabStop();
    }

    function syncTabStop() {
      const native = Object.hasOwn(HTMLElement.prototype, "focusGroup");
      tabs.forEach(function (tab) {
        if (native) {
          tab.removeAttribute("tabindex");
          return;
        }
        tab.tabIndex = tab.getAttribute("aria-selected") === "true" ? 0 : -1;
      });
    }

    tablist.addEventListener("focusin", function (event) {
      const tab = event.target.closest("button");
      if (tab && tablist.contains(tab)) selectTab(tab);
    });

    tablist.addEventListener("click", function (event) {
      const tab = event.target.closest("button");
      if (!tab || !tablist.contains(tab)) return;
      selectTab(tab);
    });

    tablist.addEventListener("keydown", function (event) {
      if (Object.hasOwn(HTMLElement.prototype, "focusGroup")) return;
      const current = tabs.indexOf(document.activeElement);
      if (current < 0) return;
      let next = current;
      if (event.key === "ArrowRight") next = (current + 1) % tabs.length;
      else if (event.key === "ArrowLeft") next = (current - 1 + tabs.length) % tabs.length;
      else if (event.key === "Home") next = 0;
      else if (event.key === "End") next = tabs.length - 1;
      else return;
      event.preventDefault();
      tabs[next].focus();
    });

    tabs.forEach(function (tab) {
      const panel = panelFor(tab);
      if (!panel) return;
      if (tab.getAttribute("aria-selected") === "true") {
        panel.removeAttribute("hidden");
        panel.tabIndex = 0;
      } else {
        panel.hidden = "until-found";
      }
      panel.addEventListener("beforematch", function () {
        selectTab(tab);
      });
    });

    if (!Object.hasOwn(HTMLElement.prototype, "focusGroup")) {
      import("https://esm.sh/@microsoft/focusgroup-polyfill")
        .then(function (mod) {
          if (typeof mod.polyfill === "function") mod.polyfill();
          syncTabStop();
        })
        .catch(function () {
          syncTabStop();
        });
    }
    syncTabStop();
  }

  document.querySelectorAll("form[data-static]").forEach(function (form) {
    form.addEventListener("submit", function (event) {
      event.preventDefault();
      const note = form.querySelector("[data-static-note]");
      if (note) note.hidden = false;
    });
  });

  document.querySelectorAll("[data-reveal]").forEach(function (button) {
    button.addEventListener("click", function () {
      const scope = button.form || button.closest("[data-drop]") || document;
      const note = scope.querySelector("[data-static-note]");
      if (note) note.hidden = false;
    });
  });

  document.querySelectorAll("[data-drop]").forEach(function (zone) {
    zone.addEventListener("dragover", function (event) {
      event.preventDefault();
    });
    zone.addEventListener("drop", function (event) {
      event.preventDefault();
      const note = zone.querySelector("[data-static-note]");
      if (note) note.hidden = false;
    });
  });
})();
