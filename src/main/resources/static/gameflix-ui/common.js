const root = new URL(document.body.dataset.appRoot, window.location.origin);
const tokenKey = `gameflix:${root.pathname}:access-token`;

export function appUrl(path = "") {
    return new URL(path, root);
}

export function storedToken() {
    try {
        return sessionStorage.getItem(tokenKey);
    } catch {
        return null;
    }
}

export function rememberToken(token) {
    if (typeof token !== "string" || !token.trim()) {
        throw new Error("GameFlix did not return a sign-in token.");
    }
    try {
        sessionStorage.setItem(tokenKey, token);
    } catch {
        throw new Error("Allow tab storage in your browser to stay signed in between pages.");
    }
}

export function concealPage() {
    document.querySelector("dialog[open]")?.close();
    for (const id of ["main", "site-header"]) {
        const element = document.getElementById(id);
        if (element) element.hidden = true;
    }
}

export function signOut(reason = "") {
    concealPage();
    try {
        sessionStorage.removeItem(tokenKey);
    } catch {
        // An unavailable store cannot supply a token on the next page.
    }
    const destination = appUrl();
    if (reason) destination.searchParams.set("session", reason);
    window.location.replace(destination);
}

export function adminArea() {
    const page = document.body.dataset.page;
    if (page === "admin-games") return "games";
    if (page === "admin-genres") return "genres";
    if (page === "admin-plans" || page === "plan-form") return "plans";
    return "";
}

export function denyAdminPage() {
    concealPage();
    document.getElementById("access-gate").hidden = false;
    document.getElementById("access-message").textContent = `An administrator account is required to manage ${adminArea()}.`;
    document.getElementById("access-retry").hidden = true;
    document.getElementById("gate-games").hidden = false;
}

export async function api(path, { method = "GET", body, authenticated = true, responseType = "json" } = {}) {
    const url = appUrl(path);
    if (url.origin !== root.origin || !url.pathname.startsWith(root.pathname + "api/")) {
        throw new Error("Invalid GameFlix API address.");
    }
    const headers = { Accept: { json: "application/json", html: "text/html", none: "*/*" }[responseType] };
    const token = authenticated ? storedToken() : null;
    if (authenticated && !token) {
        signOut("expired");
        throw new Error("Please sign in again.");
    }
    if (token) headers.Authorization = `Bearer ${token}`;
    const options = { method, headers, credentials: "omit", cache: "no-store", redirect: "error" };
    if (body !== undefined) {
        headers["Content-Type"] = "application/json";
        options.body = JSON.stringify(body);
    }
    let response;
    try {
        response = await fetch(url, options);
    } catch {
        throw new Error("Could not reach GameFlix. Check your connection and try again.");
    }
    const raw = await response.text();
    if (authenticated && storedToken() !== token) throw new Error("Your sign-in has changed.");
    if (response.ok && responseType === "none") return null;
    if (response.ok && responseType === "html") {
        if (response.headers.get("Content-Type")?.split(";")[0].trim() !== "text/html") {
            throw new Error("GameFlix could not load the management page.");
        }
        return raw;
    }
    let data = null;
    if (raw.trim()) {
        try {
            data = JSON.parse(raw);
        } catch {
            if (response.ok) throw new Error("GameFlix returned an unreadable response.");
        }
    }
    if (!response.ok) {
        if (authenticated && response.status === 401) signOut("expired");
        if (authenticated && response.status === 403 && adminArea()) denyAdminPage();
        const detail = data?.message || data?.detail;
        const error = new Error(typeof detail === "string" ? detail : `The request failed (HTTP ${response.status}).`);
        error.status = response.status;
        error.paymentStatus = data?.paymentStatus;
        throw error;
    }
    return data;
}

export function setText(element, value) {
    const text = String(value ?? "").trim();
    element.textContent = text;
    element.hidden = !text;
}
