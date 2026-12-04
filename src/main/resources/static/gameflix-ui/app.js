import { adminArea, api, appUrl, concealPage, denyAdminPage, rememberToken, signOut, storedToken } from "./common.js";
import { showCatalog, showGame } from "./games.js";
import { showPlans, showAdminPlans, showPlanForm } from "./plans.js";
import { showCheckout, showMembership } from "./subscriptions.js";

const page = document.body.dataset.page;
const isAuthPage = page === "login" || page === "register";

function startAuthForm() {
    if (storedToken()) {
        window.location.replace(appUrl("games"));
        return;
    }
    const login = page === "login";
    const form = document.querySelector("form");
    const submit = form.querySelector('button[type="submit"]');
    const feedback = document.getElementById("feedback");
    function message(text, kind) {
        feedback.textContent = text;
        feedback.dataset.kind = kind;
        feedback.hidden = false;
    }
    const params = new URLSearchParams(window.location.search);
    if (login && params.get("registered") === "1") message("Account created. Sign in to browse games.", "success");
    if (login && params.get("session") === "expired") message("Your session ended. Sign in again.", "error");
    form.addEventListener("submit", async event => {
        event.preventDefault();
        if (submit.disabled || !form.reportValidity()) return;
        const body = {
            email: form.elements.namedItem("email").value.trim(),
            password: form.elements.namedItem("password").value
        };
        if (!login) body.displayName = form.elements.namedItem("displayName").value.trim();
        submit.disabled = true;
        feedback.hidden = true;
        try {
            const result = await api(form.action, { method: "POST", authenticated: false, body });
            if (login) {
                rememberToken(result?.accessToken);
                window.location.replace(appUrl("games"));
            } else {
                window.location.replace(appUrl("?registered=1"));
            }
        } catch (error) {
            message(login && error.status === 401 ? "The email or password is incorrect." : error.message, "error");
            submit.disabled = false;
        }
    });
}

function adminNavigation(profile) {
    for (const link of document.querySelectorAll("[data-admin-link]")) link.hidden = profile.role !== "ADMIN";
}

function showAccount(profile) {
    const refresh = document.getElementById("refresh-profile");
    const status = document.getElementById("profile-status");
    function render(account) {
        document.getElementById("profile-name").textContent = account.displayName;
        document.getElementById("profile-email").textContent = account.email;
        document.getElementById("profile-role").textContent = account.role ?? "";
        document.getElementById("profile-role-row").hidden = !account.role;
        adminNavigation(account);
    }
    render(profile);
    refresh.addEventListener("click", async () => {
        if (refresh.disabled) return;
        refresh.disabled = true;
        status.textContent = "Refreshing profile…";
        try {
            const updated = await api("api/users/me");
            render(updated);
            if (updated.role === "CUSTOMER") await showMembership();
            else document.getElementById("my-subscription").hidden = true;
            status.textContent = "Profile refreshed.";
        } catch (error) {
            status.textContent = error.message;
        } finally {
            refresh.disabled = false;
        }
    });
    if (profile.role === "CUSTOMER") return showMembership();
}

async function startProtectedPage() {
    if (!storedToken()) {
        signOut();
        return;
    }
    document.querySelector("[data-sign-out]").addEventListener("click", () => signOut());
    document.getElementById("access-retry").addEventListener("click", () => window.location.reload());
    document.querySelector("[data-reload]")?.addEventListener("click", () => window.location.reload());
    let profile;
    try {
        profile = await api("api/users/me");
        if (!profile) throw new Error("Could not load your account.");
    } catch (error) {
        if (error.status === 403 && adminArea()) return;
        if (storedToken()) {
            document.getElementById("access-message").textContent = error.message;
            document.getElementById("access-retry").hidden = false;
        }
        return;
    }
    if (adminArea() && profile.role !== "ADMIN") {
        denyAdminPage();
        return;
    }
    if (page === "subscribe" && profile.role !== "CUSTOMER") {
        document.getElementById("access-message").textContent = "A customer account is required to subscribe.";
        document.getElementById("gate-games").hidden = false;
        return;
    }
    adminNavigation(profile);
    document.getElementById("site-header").hidden = false;
    document.getElementById("access-gate").hidden = true;
    document.getElementById("main").hidden = false;
    switch (page) {
        case "games": return showCatalog();
        case "game": return showGame();
        case "account": return showAccount(profile);
        case "plans": return showPlans(profile);
        case "subscribe": return showCheckout(profile.accountId);
        case "admin-games": {
            const { showGameManagement } = await import("./admin-games.js");
            return showGameManagement();
        }
        case "admin-genres": {
            const { showGenreManagement } = await import("./admin-genres.js");
            return showGenreManagement();
        }
        case "admin-plans": return showAdminPlans();
        case "plan-form": return showPlanForm();
    }
}

// A restored history entry must check the current account before displaying cached data.
window.addEventListener("pagehide", () => { if (!isAuthPage) concealPage(); });
window.addEventListener("pageshow", event => { if (event.persisted) window.location.reload(); });
if (isAuthPage) startAuthForm();
else startProtectedPage();
