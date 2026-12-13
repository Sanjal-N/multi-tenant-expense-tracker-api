(() => {
    "use strict";

    const STORAGE_TOKEN = "et_access_token";
    const STORAGE_USER = "et_user";

    const state = {
        token: localStorage.getItem(STORAGE_TOKEN),
        user: safeParse(localStorage.getItem(STORAGE_USER)),
        categories: [],
        expensePage: 0,
        expenseTotalPages: 0
    };

    const $ = (id) => document.getElementById(id);

    function safeParse(json) {
        try {
            return json ? JSON.parse(json) : null;
        } catch {
            return null;
        }
    }

    function escapeHtml(value) {
        return String(value ?? "")
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }

    function money(amount) {
        const num = Number(amount || 0);
        return "$" + num.toFixed(2);
    }

    function currentYearMonth() {
        const now = new Date();
        return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, "0")}`;
    }

    function todayIso() {
        return new Date().toISOString().slice(0, 10);
    }

    function toast(message, isError = false) {
        const el = document.createElement("div");
        el.className = `toast${isError ? " error" : ""}`;
        el.textContent = message;
        $("toast-container").appendChild(el);
        setTimeout(() => el.remove(), 3500);
    }

    async function api(path, options = {}) {
        const headers = { ...(options.headers || {}) };
        if (options.body && !(options.body instanceof FormData) && !headers["Content-Type"]) {
            headers["Content-Type"] = "application/json";
        }
        if (state.token) {
            headers["Authorization"] = `Bearer ${state.token}`;
        }

        const response = await fetch(path, { ...options, headers });
        if (response.status === 401 && !path.startsWith("/api/v1/auth/")) {
            logout();
            throw new Error("Session expired. Please sign in again.");
        }
        if (response.status === 204) {
            return null;
        }

        const data = await response.json().catch(() => null);
        if (!response.ok) {
            const fieldMsg = data?.fieldErrors
                ? Object.entries(data.fieldErrors).map(([k, v]) => `${k}: ${v}`).join("; ")
                : null;
            throw new Error(fieldMsg || data?.message || `Request failed (${response.status})`);
        }
        return data;
    }

    // ---------- Auth ----------

    function showAuthError(msg) {
        const box = $("auth-error");
        if (!msg) {
            box.classList.add("hidden");
            box.textContent = "";
        } else {
            box.textContent = msg;
            box.classList.remove("hidden");
        }
    }

    function setSession(auth) {
        state.token = auth.accessToken;
        state.user = { id: auth.userId, email: auth.email, fullName: auth.fullName };
        localStorage.setItem(STORAGE_TOKEN, state.token);
        localStorage.setItem(STORAGE_USER, JSON.stringify(state.user));
    }

    function logout() {
        state.token = null;
        state.user = null;
        localStorage.removeItem(STORAGE_TOKEN);
        localStorage.removeItem(STORAGE_USER);
        $("app-view").classList.add("hidden");
        $("auth-view").classList.remove("hidden");
    }

    async function enterApp() {
        $("auth-view").classList.add("hidden");
        $("app-view").classList.remove("hidden");
        $("user-display").textContent = state.user?.fullName || state.user?.email || "";

        const ym = currentYearMonth();
        $("budget-month-picker").value = ym;
        $("budget-month").value = ym;
        $("expense-date").value = todayIso();
        $("subscription-date").value = todayIso();

        await loadCategories();
        await Promise.all([loadBudgetSummary(), loadExpenses(0), loadSubscriptions(), loadUnreadCount()]);
    }

    // ---------- Categories ----------

    async function loadCategories() {
        state.categories = await api("/api/v1/categories");
        renderCategorySelects();
        renderCategoriesTable();
    }

    function renderCategorySelects() {
        const options = state.categories
            .map((c) => `<option value="${c.id}">${escapeHtml(c.name)}</option>`)
            .join("");

        $("budget-category").innerHTML = options;
        $("expense-category").innerHTML = options;
        $("filter-category").innerHTML = `<option value="">All Categories</option>${options}`;
    }

    function renderCategoriesTable() {
        const tbody = $("categories-tbody");
        if (!state.categories.length) {
            tbody.innerHTML = `<tr><td colspan="4" class="empty-state">No categories yet.</td></tr>`;
            return;
        }
        tbody.innerHTML = state.categories.map((c) => `
            <tr>
                <td><strong>${escapeHtml(c.name)}</strong></td>
                <td>${escapeHtml(c.description || "—")}</td>
                <td><span class="pill ${c.defaultCategory ? "pill-indigo" : "pill-gray"}">${c.defaultCategory ? "Default" : "Custom"}</span></td>
                <td class="actions-col">
                    <button class="btn btn-ghost btn-sm" data-edit-cat="${c.id}">Edit</button>
                    <button class="btn btn-danger-text" data-del-cat="${c.id}">Delete</button>
                </td>
            </tr>
        `).join("");
    }

    // ---------- Budgets ----------

    async function loadBudgetSummary() {
        const month = $("budget-month-picker").value || currentYearMonth();
        const summary = await api(`/api/v1/budgets/summary?month=${encodeURIComponent(month)}`);

        $("kpi-total-budget").textContent = money(summary.totalBudget);
        $("kpi-total-spent").textContent = money(summary.totalSpent);
        $("kpi-total-remaining").textContent = money(summary.totalRemaining);
        $("kpi-percentage").textContent = `${Number(summary.percentageUsed || 0).toFixed(2)}%`;

        const list = $("budget-bars");
        if (!summary.categories.length) {
            list.innerHTML = `<div class="empty-state">No budgets set for ${escapeHtml(month)}. Add one on the right.</div>`;
            return;
        }

        list.innerHTML = summary.categories.map((line) => {
            const pct = Math.min(100, Number(line.percentageUsed || 0));
            const cls = line.overBudget ? "over" : pct >= 80 ? "warn" : "";
            return `
                <div class="budget-item">
                    <div class="budget-item-top">
                        <strong>${escapeHtml(line.categoryName)}</strong>
                        <div>
                            <span class="muted">${money(line.spent)} / ${money(line.limitAmount)} (${Number(line.percentageUsed).toFixed(1)}%)</span>
                            <button class="btn btn-danger-text" data-del-budget="${line.budgetId}">Delete</button>
                        </div>
                    </div>
                    <div class="progress-track">
                        <div class="progress-fill ${cls}" style="width: ${pct}%"></div>
                    </div>
                    <div class="budget-meta">
                        <span>${line.overBudget ? "Over budget" : "Remaining: " + money(line.remaining)}</span>
                        <span>${line.overBudget ? "+" + money(Math.abs(line.remaining)) + " over" : ""}</span>
                    </div>
                </div>
            `;
        }).join("");
    }

    // ---------- Expenses ----------

    async function loadExpenses(page = 0) {
        state.expensePage = page;
        const params = new URLSearchParams({ page: String(page), size: "10" });
        const from = $("filter-from").value;
        const to = $("filter-to").value;
        const cat = $("filter-category").value;
        if (from) params.set("from", from);
        if (to) params.set("to", to);
        if (cat) params.set("categoryId", cat);

        const data = await api(`/api/v1/expenses?${params.toString()}`);
        state.expenseTotalPages = data.totalPages;

        const tbody = $("expenses-tbody");
        if (!data.content.length) {
            tbody.innerHTML = `<tr><td colspan="6" class="empty-state">No expenses match your filters.</td></tr>`;
        } else {
            tbody.innerHTML = data.content.map((e) => `
                <tr>
                    <td>${escapeHtml(e.expenseDate)}</td>
                    <td><span class="pill pill-gray">${escapeHtml(e.categoryName)}</span></td>
                    <td>${escapeHtml(e.description || "—")}</td>
                    <td>
                        ${e.hasReceipt
                            ? `<button class="btn btn-ghost btn-sm" data-dl-receipt="${e.id}" data-filename="${escapeHtml(e.receiptFilename || "receipt")}">Download</button>
                               <button class="btn btn-danger-text" data-del-receipt="${e.id}">&times;</button>`
                            : `<button class="btn btn-outline btn-sm" data-up-receipt="${e.id}">Upload</button>`}
                    </td>
                    <td class="num"><strong>${money(e.amount)}</strong></td>
                    <td class="actions-col">
                        <button class="btn btn-ghost btn-sm" data-edit-exp='${escapeHtml(JSON.stringify(e))}'>Edit</button>
                        <button class="btn btn-danger-text" data-del-exp="${e.id}">Delete</button>
                    </td>
                </tr>
            `).join("");
        }

        $("expenses-page-info").textContent = data.totalElements
            ? `Page ${data.page + 1} of ${data.totalPages} (${data.totalElements} total)`
            : "0 expenses";
        $("expenses-prev").disabled = data.first;
        $("expenses-next").disabled = data.last || data.totalPages === 0;
    }

    function resetExpenseForm() {
        $("expense-id").value = "";
        $("expense-form-title").textContent = "Add Expense";
        $("expense-amount").value = "";
        $("expense-description").value = "";
        $("expense-date").value = todayIso();
        $("expense-cancel-edit").classList.add("hidden");
    }

    // ---------- Subscriptions ----------

    async function loadSubscriptions() {
        const active = $("subscription-active-filter").value;
        const params = new URLSearchParams({ page: "0", size: "50" });
        if (active !== "") params.set("active", active);

        const data = await api(`/api/v1/subscriptions?${params.toString()}`);
        const tbody = $("subscriptions-tbody");
        if (!data.content.length) {
            tbody.innerHTML = `<tr><td colspan="6" class="empty-state">No subscriptions tracked yet.</td></tr>`;
            return;
        }
        tbody.innerHTML = data.content.map((s) => `
            <tr>
                <td><strong>${escapeHtml(s.name)}</strong></td>
                <td>${escapeHtml(s.billingCycle)}</td>
                <td>${escapeHtml(s.nextBillingDate)}</td>
                <td><span class="pill ${s.active ? "pill-green" : "pill-gray"}">${s.active ? "Active" : "Paused"}</span></td>
                <td class="num"><strong>${money(s.amount)}</strong></td>
                <td class="actions-col">
                    <button class="btn btn-ghost btn-sm" data-edit-sub='${escapeHtml(JSON.stringify(s))}'>Edit</button>
                    <button class="btn btn-danger-text" data-del-sub="${s.id}">Delete</button>
                </td>
            </tr>
        `).join("");
    }

    function resetSubscriptionForm() {
        $("subscription-id").value = "";
        $("subscription-form-title").textContent = "Add Subscription";
        $("subscription-name").value = "";
        $("subscription-amount").value = "";
        $("subscription-cycle").value = "MONTHLY";
        $("subscription-date").value = todayIso();
        $("subscription-active").checked = true;
        $("subscription-cancel-edit").classList.add("hidden");
    }

    // ---------- Notifications ----------

    async function loadUnreadCount() {
        const res = await api("/api/v1/notifications/unread-count");
        const badge = $("unread-badge");
        if (res.unread > 0) {
            badge.textContent = String(res.unread);
            badge.classList.remove("hidden");
        } else {
            badge.classList.add("hidden");
        }
    }

    async function loadNotifications() {
        const unreadOnly = $("notifications-unread-only").checked;
        const data = await api(`/api/v1/notifications?unreadOnly=${unreadOnly}&size=50`);
        const list = $("notifications-list");
        if (!data.content.length) {
            list.innerHTML = `<div class="empty-state">No renewal alerts right now.</div>`;
            return;
        }
        list.innerHTML = data.content.map((n) => `
            <div class="notification-item ${n.read ? "" : "unread"}">
                <div>
                    <div class="notification-msg">${escapeHtml(n.message)}</div>
                    <div class="notification-date">Due: ${escapeHtml(n.dueDate || "—")}</div>
                </div>
                ${n.read
                    ? `<span class="pill pill-gray">Read</span>`
                    : `<button class="btn btn-outline btn-sm" data-read-notif="${n.id}">Mark read</button>`}
            </div>
        `).join("");
    }

    // ---------- Event Wiring ----------

    function wireEvents() {
        // Auth tabs
        $("tab-login").addEventListener("click", () => {
            $("tab-login").classList.add("active");
            $("tab-register").classList.remove("active");
            $("login-form").classList.remove("hidden");
            $("register-form").classList.add("hidden");
            showAuthError("");
        });
        $("tab-register").addEventListener("click", () => {
            $("tab-register").classList.add("active");
            $("tab-login").classList.remove("active");
            $("register-form").classList.remove("hidden");
            $("login-form").classList.add("hidden");
            showAuthError("");
        });

        $("login-form").addEventListener("submit", async (e) => {
            e.preventDefault();
            showAuthError("");
            try {
                const auth = await api("/api/v1/auth/login", {
                    method: "POST",
                    body: JSON.stringify({
                        email: $("login-email").value,
                        password: $("login-password").value
                    })
                });
                setSession(auth);
                await enterApp();
            } catch (err) {
                showAuthError(err.message);
            }
        });

        $("register-form").addEventListener("submit", async (e) => {
            e.preventDefault();
            showAuthError("");
            try {
                const auth = await api("/api/v1/auth/register", {
                    method: "POST",
                    body: JSON.stringify({
                        fullName: $("register-name").value,
                        email: $("register-email").value,
                        password: $("register-password").value
                    })
                });
                setSession(auth);
                toast("Account created with 8 default categories!");
                await enterApp();
            } catch (err) {
                showAuthError(err.message);
            }
        });

        $("logout-btn").addEventListener("click", logout);

        // Navigation tabs
        document.querySelectorAll(".nav-tab").forEach((tab) => {
            tab.addEventListener("click", async () => {
                document.querySelectorAll(".nav-tab").forEach((t) => t.classList.remove("active"));
                tab.classList.add("active");
                const target = tab.dataset.section;
                document.querySelectorAll(".page-section").forEach((s) => s.classList.add("hidden"));
                $(`section-${target}`).classList.remove("hidden");

                if (target === "budgets") await loadBudgetSummary();
                if (target === "expenses") await loadExpenses(state.expensePage);
                if (target === "subscriptions") await loadSubscriptions();
                if (target === "notifications") await loadNotifications();
            });
        });

        // Budgets
        $("budget-month-picker").addEventListener("change", loadBudgetSummary);
        $("budget-form").addEventListener("submit", async (e) => {
            e.preventDefault();
            try {
                await api("/api/v1/budgets", {
                    method: "POST",
                    body: JSON.stringify({
                        categoryId: Number($("budget-category").value),
                        month: $("budget-month").value,
                        limitAmount: $("budget-limit").value
                    })
                });
                $("budget-limit").value = "";
                $("budget-month-picker").value = $("budget-month").value;
                toast("Budget saved");
                await loadBudgetSummary();
            } catch (err) {
                toast(err.message, true);
            }
        });

        $("budget-bars").addEventListener("click", async (e) => {
            const id = e.target.dataset.delBudget;
            if (!id) return;
            try {
                await api(`/api/v1/budgets/${id}`, { method: "DELETE" });
                toast("Budget deleted");
                await loadBudgetSummary();
            } catch (err) {
                toast(err.message, true);
            }
        });

        // Expenses
        $("apply-expense-filters").addEventListener("click", () => loadExpenses(0));
        $("clear-expense-filters").addEventListener("click", () => {
            $("filter-from").value = "";
            $("filter-to").value = "";
            $("filter-category").value = "";
            loadExpenses(0);
        });
        $("expenses-prev").addEventListener("click", () => loadExpenses(Math.max(0, state.expensePage - 1)));
        $("expenses-next").addEventListener("click", () => loadExpenses(state.expensePage + 1));
        $("expense-cancel-edit").addEventListener("click", resetExpenseForm);

        $("expense-form").addEventListener("submit", async (e) => {
            e.preventDefault();
            const id = $("expense-id").value;
            const payload = {
                categoryId: Number($("expense-category").value),
                amount: $("expense-amount").value,
                expenseDate: $("expense-date").value,
                description: $("expense-description").value || null
            };
            try {
                await api(id ? `/api/v1/expenses/${id}` : "/api/v1/expenses", {
                    method: id ? "PUT" : "POST",
                    body: JSON.stringify(payload)
                });
                resetExpenseForm();
                toast(id ? "Expense updated" : "Expense added");
                await Promise.all([loadExpenses(state.expensePage), loadBudgetSummary()]);
            } catch (err) {
                toast(err.message, true);
            }
        });

        let pendingReceiptExpenseId = null;
        $("receipt-file-input").addEventListener("change", async (e) => {
            const file = e.target.files?.[0];
            e.target.value = "";
            if (!file || !pendingReceiptExpenseId) return;
            const form = new FormData();
            form.append("file", file);
            try {
                await api(`/api/v1/expenses/${pendingReceiptExpenseId}/receipt`, {
                    method: "POST",
                    body: form
                });
                toast("Receipt uploaded to S3");
                await loadExpenses(state.expensePage);
            } catch (err) {
                toast(err.message, true);
            } finally {
                pendingReceiptExpenseId = null;
            }
        });

        $("expenses-tbody").addEventListener("click", async (e) => {
            if (e.target.dataset.upReceipt) {
                pendingReceiptExpenseId = e.target.dataset.upReceipt;
                $("receipt-file-input").click();
            } else if (e.target.dataset.dlReceipt) {
                try {
                    const res = await fetch(`/api/v1/expenses/${e.target.dataset.dlReceipt}/receipt`, {
                        headers: { Authorization: `Bearer ${state.token}` }
                    });
                    if (!res.ok) throw new Error("Failed to download receipt");
                    const blob = await res.blob();
                    const url = URL.createObjectURL(blob);
                    const a = document.createElement("a");
                    a.href = url;
                    a.download = e.target.dataset.filename || "receipt";
                    a.click();
                    URL.revokeObjectURL(url);
                } catch (err) {
                    toast(err.message, true);
                }
            } else if (e.target.dataset.delReceipt) {
                try {
                    await api(`/api/v1/expenses/${e.target.dataset.delReceipt}/receipt`, { method: "DELETE" });
                    toast("Receipt removed");
                    await loadExpenses(state.expensePage);
                } catch (err) {
                    toast(err.message, true);
                }
            } else if (e.target.dataset.editExp) {
                const exp = JSON.parse(e.target.dataset.editExp);
                $("expense-id").value = exp.id;
                $("expense-form-title").textContent = "Edit Expense";
                $("expense-category").value = exp.categoryId;
                $("expense-amount").value = exp.amount;
                $("expense-date").value = exp.expenseDate;
                $("expense-description").value = exp.description || "";
                $("expense-cancel-edit").classList.remove("hidden");
            } else if (e.target.dataset.delExp) {
                try {
                    await api(`/api/v1/expenses/${e.target.dataset.delExp}`, { method: "DELETE" });
                    toast("Expense deleted");
                    await Promise.all([loadExpenses(state.expensePage), loadBudgetSummary()]);
                } catch (err) {
                    toast(err.message, true);
                }
            }
        });

        // Subscriptions
        $("subscription-active-filter").addEventListener("change", loadSubscriptions);
        $("subscription-cancel-edit").addEventListener("click", resetSubscriptionForm);
        $("subscription-form").addEventListener("submit", async (e) => {
            e.preventDefault();
            const id = $("subscription-id").value;
            const payload = {
                name: $("subscription-name").value,
                amount: $("subscription-amount").value,
                billingCycle: $("subscription-cycle").value,
                nextBillingDate: $("subscription-date").value,
                active: $("subscription-active").checked
            };
            try {
                await api(id ? `/api/v1/subscriptions/${id}` : "/api/v1/subscriptions", {
                    method: id ? "PUT" : "POST",
                    body: JSON.stringify(payload)
                });
                resetSubscriptionForm();
                toast(id ? "Subscription updated" : "Subscription added");
                await loadSubscriptions();
            } catch (err) {
                toast(err.message, true);
            }
        });

        $("subscriptions-tbody").addEventListener("click", async (e) => {
            if (e.target.dataset.editSub) {
                const sub = JSON.parse(e.target.dataset.editSub);
                $("subscription-id").value = sub.id;
                $("subscription-form-title").textContent = "Edit Subscription";
                $("subscription-name").value = sub.name;
                $("subscription-amount").value = sub.amount;
                $("subscription-cycle").value = sub.billingCycle;
                $("subscription-date").value = sub.nextBillingDate;
                $("subscription-active").checked = sub.active;
                $("subscription-cancel-edit").classList.remove("hidden");
            } else if (e.target.dataset.delSub) {
                try {
                    await api(`/api/v1/subscriptions/${e.target.dataset.delSub}`, { method: "DELETE" });
                    toast("Subscription deleted");
                    await loadSubscriptions();
                } catch (err) {
                    toast(err.message, true);
                }
            }
        });

        // Categories
        $("category-cancel-edit").addEventListener("click", () => {
            $("category-id").value = "";
            $("category-form-title").textContent = "New Category";
            $("category-name").value = "";
            $("category-description").value = "";
            $("category-cancel-edit").classList.add("hidden");
        });

        $("category-form").addEventListener("submit", async (e) => {
            e.preventDefault();
            const id = $("category-id").value;
            try {
                await api(id ? `/api/v1/categories/${id}` : "/api/v1/categories", {
                    method: id ? "PUT" : "POST",
                    body: JSON.stringify({
                        name: $("category-name").value,
                        description: $("category-description").value || null
                    })
                });
                $("category-cancel-edit").click();
                toast(id ? "Category updated" : "Category created");
                await loadCategories();
            } catch (err) {
                toast(err.message, true);
            }
        });

        $("categories-tbody").addEventListener("click", async (e) => {
            if (e.target.dataset.editCat) {
                const cat = state.categories.find((c) => c.id === Number(e.target.dataset.editCat));
                if (!cat) return;
                $("category-id").value = cat.id;
                $("category-form-title").textContent = "Edit Category";
                $("category-name").value = cat.name;
                $("category-description").value = cat.description || "";
                $("category-cancel-edit").classList.remove("hidden");
            } else if (e.target.dataset.delCat) {
                try {
                    await api(`/api/v1/categories/${e.target.dataset.delCat}`, { method: "DELETE" });
                    toast("Category deleted");
                    await loadCategories();
                } catch (err) {
                    toast(err.message, true);
                }
            }
        });

        // Notifications
        $("notifications-unread-only").addEventListener("change", loadNotifications);
        $("mark-all-read-btn").addEventListener("click", async () => {
            await api("/api/v1/notifications/read-all", { method: "PATCH" });
            toast("All notifications marked as read");
            await Promise.all([loadNotifications(), loadUnreadCount()]);
        });
        $("notifications-list").addEventListener("click", async (e) => {
            const id = e.target.dataset.readNotif;
            if (!id) return;
            await api(`/api/v1/notifications/${id}/read`, { method: "PATCH" });
            await Promise.all([loadNotifications(), loadUnreadCount()]);
        });
    }

    // Boot
    wireEvents();
    if (state.token) {
        enterApp().catch(() => logout());
    }
})();
