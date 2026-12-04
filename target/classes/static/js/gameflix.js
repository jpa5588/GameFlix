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