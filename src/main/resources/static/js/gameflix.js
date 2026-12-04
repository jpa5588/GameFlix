const page = document.querySelector("#gameflix");
const loginForm = document.querySelector("#login-form");
const registerForm = document.querySelector("#register-form");
const feedback = document.querySelector("#feedback");
const views = page.querySelectorAll("[data-view]");
const buttons = page.querySelectorAll("button");

let accessToken = null;
let busy = false;

function showView(name) {
    for (const view of views) {
        view.hidden = view.dataset.view !== name;
        if (!view.hidden) {
            view.querySelector("h1").focus();
        }
    }
}

function showFeedback(message, isError = false) {
    feedback.textContent = message;
    feedback.classList.toggle("error", isError);
    feedback.hidden = !message;
}

function renderProfile(profile) {
    document.querySelector("#profile-name").textContent = profile.displayName;
    document.querySelector("#profile-email").textContent = profile.email;
    document.querySelector("#profile-role").textContent = profile.role ?? "";
    document.querySelector("#profile-role-row").hidden = !profile.role;
}

function signOut(message = "Signed out.") {
    accessToken = null;
    renderProfile({ displayName: "", email: "" });
    showView("login");
    showFeedback(message);
}

async function apiRequest(url, { method = "GET", body, token } = {}) {
    const headers = { Accept: "application/json" };

    if (body !== undefined) {
        headers["Content-Type"] = "application/json";
    }
    if (token) {
        headers.Authorization = `Bearer ${token}`;
    }

    const response = await fetch(url, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
    });

    const contentType = response.headers.get("content-type") ?? "";
    const data = response.status !== 204 && contentType.includes("json")
        ? await response.json()
        : null;

    if (!response.ok) {
        const error = new Error(
            data?.message || data?.detail || `GameFlix request failed (${response.status}).`
        );
        error.status = response.status;
        throw error;
    }

    return data;
}

async function runRequest(action) {
    if (busy) {
        return;
    }

    busy = true;
    showFeedback("");
    for (const button of buttons) {
        button.disabled = true;
    }

    try {
        await action();
    } catch (error) {
        if (error.status === 401 && accessToken) {
            signOut("Your session expired. Sign in again.");
        } else {
            showFeedback(error.message, true);
        }
    } finally {
        busy = false;
        for (const button of buttons) {
            button.disabled = false;
        }
    }
}

document.querySelector("#show-register").addEventListener("click", () => {
    loginForm.reset();
    showFeedback("");
    showView("register");
});

document.querySelector("#show-login").addEventListener("click", () => {
    registerForm.reset();
    showFeedback("");
    showView("login");
});

registerForm.addEventListener("submit", (event) => {
    event.preventDefault();
    return runRequest(async () => {
        const fields = new FormData(registerForm);
        const email = fields.get("email");

        await apiRequest(registerForm.action, {
            method: "POST",
            body: {
                displayName: fields.get("displayName"),
                email,
                password: fields.get("password"),
            },
        });

        registerForm.reset();
        loginForm.elements.namedItem("email").value = email;
        showView("login");
        showFeedback("Account created. Sign in to continue.");
    });
});

loginForm.addEventListener("submit", (event) => {
    event.preventDefault();
    return runRequest(async () => {
        const fields = new FormData(loginForm);
        const login = await apiRequest(loginForm.action, {
            method: "POST",
            body: { email: fields.get("email"), password: fields.get("password") },
        });

        const token = login?.accessToken;
        if (typeof token !== "string" || !token) {
            throw new Error("GameFlix did not return an access token.");
        }

        const profile = await apiRequest(page.dataset.profileUrl, { token });
        renderProfile(profile);
        accessToken = token;
        loginForm.reset();
        showView("profile");
    });
});

document.querySelector("#refresh-profile").addEventListener("click", () =>
    runRequest(async () => {
        const profile = await apiRequest(page.dataset.profileUrl, { token: accessToken });
        renderProfile(profile);
        showFeedback("Profile refreshed.");
    })
);

document.querySelector("#sign-out").addEventListener("click", () => signOut());

const catalogView = document.querySelector("#catalog-view");
const catalogGenre = catalogView.querySelector("#catalog-genre");
const catalogStatus = catalogView.querySelector("#catalog-status");
const catalogGames = catalogView.querySelector("#catalog-games");

async function loadCatalogGames() {
    const url = new URL(catalogView.dataset.gamesUrl, window.location.origin);
    const genreId = catalogGenre.value;

    if (genreId) {
        url.searchParams.set("genreId", genreId);
    }

    catalogGenre.disabled = true;
    catalogStatus.textContent = "Loading games…";
    catalogGames.replaceChildren();

    try {
        const games = await apiRequest(url.toString(), {
            method: "GET",
            token: accessToken
        });
        const items = document.createDocumentFragment();

        for (const game of games) {
            const item = document.createElement("li");
            item.className = "list-group-item";

            const title = document.createElement("strong");
            title.className = "d-block text-break";
            title.textContent = game.title;

            const details = document.createElement("small");
            details.className = "text-body-secondary text-break";
            const genres = (game.genres ?? []).map(genre => genre.genreName).join(", ");
            details.textContent = [game.platform, game.rating, genres].filter(Boolean).join(" · ");

            item.append(title, details);
            items.append(item);
        }

        catalogGames.replaceChildren(items);
        const label = games.length === 1 ? "game" : "games";
        catalogStatus.textContent = games.length === 0
            ? "No games found."
            : `${games.length} ${label} found.`;
    } catch (error) {
        catalogStatus.textContent = "Could not load games.";
        throw error;
    } finally {
        catalogGenre.disabled = false;
    }
}

document.querySelector("#browse-games").addEventListener("click", () => {
    return runRequest(async () => {
        const genres = await apiRequest(catalogView.dataset.genresUrl, {
            method: "GET",
            token: accessToken
        });
        const options = genres.map(genre => new Option(genre.genreName, String(genre.genreId)));
        catalogGenre.replaceChildren(new Option("All genres", ""), ...options);
        catalogGenre.value = "";

        await loadCatalogGames();
        showView("catalog");
    });
});

catalogGenre.addEventListener("change", () => runRequest(loadCatalogGames));
document.querySelector("#catalog-back").addEventListener("click", () => showView("profile"));

const plansView = document.querySelector("#plans-view");
const plansStatus = plansView.querySelector("#plans-status");
const plansList = plansView.querySelector("#plans-list");
const planItemTemplate = plansView.querySelector("#plan-item-template");
const viewPlansButton = document.querySelector("#view-plans");
const refreshPlansButton = plansView.querySelector("#refresh-plans");
const planCurrency = new Intl.NumberFormat("en-US", { style: "currency", currency: "USD" });

function formatPlanPrice(value) {
    if (value == null || String(value).trim() === "") {
        return "Unavailable";
    }
    const amount = Number(value);
    return Number.isFinite(amount) ? planCurrency.format(amount) : "Unavailable";
}

function createPlanItem(plan) {
    const item = planItemTemplate.content.firstElementChild.cloneNode(true);
    item.querySelector("[data-plan-name]").textContent = plan.name;
    if (plan.description) {
        const description = item.querySelector("[data-plan-description]");
        description.textContent = plan.description;
        description.hidden = false;
    }
    item.querySelector("[data-monthly-price]").textContent = formatPlanPrice(plan.monthlyPrice);
    item.querySelector("[data-yearly-price]").textContent = formatPlanPrice(plan.yearlyPrice);
    return item;
}

async function loadSubscriptionPlans() {
    viewPlansButton.disabled = true;
    refreshPlansButton.disabled = true;
    plansList.replaceChildren();
    plansStatus.textContent = "Loading plans…";
    plansList.setAttribute("aria-busy", "true");

    try {
        const plans = await apiRequest(plansView.dataset.plansUrl, {
            method: "GET",
            token: accessToken
        });
        const items = document.createDocumentFragment();
        for (const plan of plans) {
            items.append(createPlanItem(plan));
        }
        plansList.replaceChildren(items);

        if (plans.length === 0) {
            plansStatus.textContent = "No active plans are available.";
        } else {
            const label = plans.length === 1 ? "plan" : "plans";
            plansStatus.textContent = `${plans.length} active ${label}.`;
        }
    } catch (error) {
        plansStatus.textContent = "Could not load plans. Use Refresh plans to try again.";
        throw error;
    } finally {
        plansList.setAttribute("aria-busy", "false");
        viewPlansButton.disabled = false;
        refreshPlansButton.disabled = false;
    }
}

viewPlansButton.addEventListener("click", () => runRequest(() => {
    showView("plans");
    return loadSubscriptionPlans();
}));
refreshPlansButton.addEventListener("click", () => runRequest(loadSubscriptionPlans));
plansView.querySelector("#plans-back").addEventListener("click", () => showView("profile"));

function initializeAdminPlanPage() {
    const openButton = document.querySelector("#manage-plans");
    const role = document.querySelector("#profile-role");
    const login = document.querySelector('[data-view="login"]');
    const page = document.querySelector("#admin-plans-view");
    const status = page.querySelector("#admin-plans-status");
    const choice = page.querySelector("#admin-plan-choice");
    const form = page.querySelector("#admin-plan-form");
    const fields = page.querySelector("#admin-plan-fields");
    const mode = page.querySelector("#admin-plan-mode");
    const save = page.querySelector("#admin-plan-save");
    const retry = page.querySelector("#admin-plans-retry");
    const back = page.querySelector("#admin-plans-back");
    const name = form.elements.namedItem("name");
    const description = form.elements.namedItem("description");
    const monthly = form.elements.namedItem("monthlyPrice");
    const yearly = form.elements.namedItem("yearlyPrice");

    let plans = null;
    let originalValues = null;
    let pendingToken = null;
    let deniedToken = null;

    function isAdmin(token = accessToken) {
        return Boolean(token) && token === accessToken && token !== deniedToken &&
            login.hidden && role.textContent.trim() === "ADMIN";
    }

    function updateControls() {
        const busy = pendingToken !== null;
        choice.disabled = fields.disabled = busy || plans === null || !isAdmin();
        openButton.disabled = retry.disabled = back.disabled = busy;
    }

    function formValues() {
        return {
            name: name.value.trim(),
            description: description.value.trim(),
            monthlyPrice: monthly.value === "" ? null : monthly.valueAsNumber,
            yearlyPrice: yearly.value === "" ? null : yearly.valueAsNumber
        };
    }

    function fillForm(plan) {
        for (const field of [name, description, monthly, yearly]) {
            field.value = plan?.[field.name] ?? "";
        }
        // A partial edit can leave a missing price on an older plan untouched.
        monthly.required = !plan || monthly.value !== "";
        yearly.required = !plan || yearly.value !== "";
        name.setCustomValidity("");
        originalValues = plan ? formValues() : null;
        mode.textContent = plan ? "Edit plan" : "New plan";
        save.textContent = plan ? "Save changes" : "Create plan";
    }

    function clearList() {
        plans = null;
        choice.replaceChildren(new Option("Add a new plan", ""));
        fillForm(null);
    }

    function syncAccess() {
        if (deniedToken !== accessToken) deniedToken = null;
        openButton.hidden = !isAdmin();
        if (openButton.hidden) {
            pendingToken = null;
            clearList();
            retry.hidden = true;
            status.textContent = "";
            if (!page.hidden) showView(accessToken ? "profile" : "login");
        }
        updateControls();
    }

    // The existing profile renderer fills this role from GET /api/users/me.
    // Spring Security also checks the bearer token on every admin request.
    const profileObserver = new MutationObserver(syncAccess);
    profileObserver.observe(role, { childList: true, characterData: true, subtree: true });
    profileObserver.observe(login, { attributes: true, attributeFilter: ["hidden"] });
    syncAccess();

    function runAdminRequest(action) {
        return runRequest(async () => {
            const token = accessToken;
            if (!isAdmin(token) || pendingToken !== null) return;
            pendingToken = token;
            updateControls();
            try {
                await action(token);
            } catch (error) {
                if (token !== accessToken) return;
                if (error.status === 403) {
                    deniedToken = token;
                    syncAccess();
                }
                throw error;
            } finally {
                if (pendingToken === token) pendingToken = null;
                updateControls();
            }
        });
    }

    async function loadPlans(token, selectedId = "", confirmation = "") {
        clearList();
        retry.hidden = true;
        status.textContent = confirmation || "Loading plans…";
        try {
            const rows = await apiRequest(page.dataset.listUrl, { method: "GET", token });
            if (!isAdmin(token)) return;
            const options = [];
            const byId = new Map();
            for (const plan of rows) {
                if (plan.subscriptionPlanId == null) throw new Error("A plan is missing its ID.");
                const id = String(plan.subscriptionPlanId);
                byId.set(id, plan);
                const label = plan.status ? `${plan.name} (${plan.status})` : plan.name;
                options.push(new Option(label, id));
            }
            plans = byId;
            choice.append(...options);
            choice.value = plans.has(String(selectedId)) ? String(selectedId) : "";
            fillForm(plans.get(choice.value));
            status.textContent = confirmation || (plans.size ? "" : "No plans yet. Create the first plan below.");
        } catch (error) {
            if (isAdmin(token)) {
                retry.hidden = false;
                status.textContent = confirmation
                    ? `${confirmation} Reload the list to see the latest plans.`
                    : "Could not load the plan list. Select Reload plans to try again.";
            }
            throw error;
        }
    }

    openButton.addEventListener("click", () => runAdminRequest(token => {
        showView("admin-plans");
        return loadPlans(token);
    }));
    retry.addEventListener("click", () => runAdminRequest(token => loadPlans(token)));
    back.addEventListener("click", () => showView("profile"));
    choice.addEventListener("change", () => {
        fillForm(plans?.get(choice.value));
        status.textContent = "";
    });
    name.addEventListener("input", () => name.setCustomValidity(""));

    form.addEventListener("submit", event => {
        event.preventDefault();
        if (!isAdmin() || pendingToken !== null || plans === null) return;
        name.setCustomValidity(name.value.trim() ? "" : "Enter a plan name.");
        if (!form.reportValidity()) return;

        const id = choice.value;
        const values = formValues();
        const body = {};
        for (const [key, value] of Object.entries(values)) {
            if (!originalValues || value !== originalValues[key]) body[key] = value;
        }
        if (Object.keys(body).length === 0) {
            status.textContent = "No changes to save.";
            return;
        }

        return runAdminRequest(async token => {
            status.textContent = id ? "Saving changes…" : "Creating plan…";
            const url = id ? `${form.action}/${encodeURIComponent(id)}` : form.action;
            let saved;
            try {
                saved = await apiRequest(url, { method: id ? "PATCH" : "POST", body, token });
            } catch (error) {
                if (isAdmin(token)) {
                    status.textContent = error.status
                        ? (error.message || "GameFlix could not save the plan.")
                        : "GameFlix could not confirm the save. Reopen Manage plans to check the list before retrying.";
                }
                throw error;
            }
            if (!isAdmin(token)) return;
            const message = id ? `Saved changes to ${values.name}.` : `Created ${values.name}.`;
            await loadPlans(token, id || saved?.subscriptionPlanId, message);
        });
    });
}

initializeAdminPlanPage();
