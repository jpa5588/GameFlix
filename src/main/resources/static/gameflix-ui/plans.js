import { api, appUrl, setText } from "./common.js";

const dollars = new Intl.NumberFormat("en-US", { style: "currency", currency: "USD" });
const dates = new Intl.DateTimeFormat("en-US", { dateStyle: "medium", timeZone: "UTC" });

export function price(value) {
    if (value == null || String(value).trim() === "") return "Unavailable";
    return Number.isFinite(Number(value)) ? dollars.format(Number(value)) : "Unavailable";
}

export function billingDate(value) {
    return value ? dates.format(new Date(value + "T00:00:00Z")) : "Unavailable";
}

export function currentPlanMessage(membership) {
    if (membership.status === "CANCELED") {
        return `Your ${membership.planName} subscription is canceled. Your membership ends on ${billingDate(membership.endDate)} (UTC).`;
    }
    return `Your current plan is ${membership.planName}.`;
}

export async function showPlans(profile) {
    const list = document.getElementById("plans-list");
    const status = document.getElementById("plans-status");
    const refresh = document.getElementById("refresh-plans");
    const template = document.getElementById("plan-card");
    const membership = document.getElementById("plans-membership");
    const accountLink = document.getElementById("plans-account");
    const customer = profile.role === "CUSTOMER";
    async function load() {
        if (refresh.disabled) return;
        refresh.disabled = true;
        list.setAttribute("aria-busy", "true");
        status.textContent = "Loading plans…";
        setText(membership, "");
        accountLink.hidden = true;
        try {
            const [plans, current] = await Promise.all([
                api("api/plans"),
                customer ? api("api/subscriptions/current").catch(error => {
                    if (error.status === 401) throw error;
                    setText(membership, "Could not check your subscription. Refresh plans to try again.");
                    return undefined;
                }) : null
            ]);
            if (current) {
                setText(membership, currentPlanMessage(current));
                accountLink.hidden = false;
            }
            const items = document.createDocumentFragment();
            for (const plan of plans) {
                const card = template.content.firstElementChild.cloneNode(true);
                card.querySelector("[data-name]").textContent = plan.name;
                setText(card.querySelector("[data-description]"), plan.description);
                card.querySelector("[data-monthly]").textContent = price(plan.monthlyPrice);
                card.querySelector("[data-yearly]").textContent = price(plan.yearlyPrice);
                if (customer && current === null) {
                    const choose = card.querySelector("[data-choose-plan]");
                    choose.href = appUrl(`plans/${encodeURIComponent(plan.subscriptionPlanId)}/subscribe`);
                    choose.setAttribute("aria-label", `Choose plan: ${plan.name}`);
                    choose.hidden = false;
                }
                items.append(card);
            }
            list.replaceChildren(items);
            status.textContent = plans.length ? `${plans.length} active ${plans.length === 1 ? "plan" : "plans"}.` : "No active plans are available.";
        } catch (error) {
            status.textContent = error.message;
        } finally {
            refresh.disabled = false;
            list.setAttribute("aria-busy", "false");
        }
    }
    refresh.addEventListener("click", load);
    await load();
}

export async function showAdminPlans() {
    const status = document.getElementById("admin-status");
    const notice = document.getElementById("save-notice");
    const change = new URLSearchParams(window.location.search).get("saved");
    if (change === "created" || change === "updated") {
        setText(notice, change === "created" ? "Plan created." : "Plan changes saved.");
        window.history.replaceState(null, "", appUrl("admin/plans"));
    }
    try {
        const plans = await api("api/admin/plans");
        const template = document.getElementById("admin-row");
        const items = document.createDocumentFragment();
        for (const plan of plans) {
            const item = template.content.firstElementChild.cloneNode(true);
            item.querySelector("[data-name]").textContent = plan.name;
            setText(item.querySelector("[data-status]"), plan.status);
            item.querySelector("[data-prices]").textContent =
                `${price(plan.monthlyPrice)} monthly · ${price(plan.yearlyPrice)} yearly`;
            const edit = item.querySelector("[data-edit]");
            edit.href = appUrl(`admin/plans/${encodeURIComponent(plan.subscriptionPlanId)}/edit`);
            edit.setAttribute("aria-label", `Edit ${plan.name}`);
            items.append(item);
        }
        document.getElementById("admin-list").replaceChildren(items);
        status.textContent = plans.length ? "" : "No plans yet. Add the first plan to get started.";
    } catch (error) {
        status.textContent = error.message;
        document.querySelector("[data-reload]").hidden = false;
    }
}

export async function showPlanForm() {
    const form = document.getElementById("plan-form");
    const fields = form.querySelector("fieldset");
    const status = document.getElementById("editor-status");
    const id = document.body.dataset.planId;
    const name = form.elements.namedItem("name");
    const description = form.elements.namedItem("description");
    const monthly = form.elements.namedItem("monthlyPrice");
    const yearly = form.elements.namedItem("yearlyPrice");
    let original = null;

    function values() {
        return {
            name: name.value.trim(), description: description.value.trim(),
            monthlyPrice: monthly.value === "" ? null : monthly.valueAsNumber,
            yearlyPrice: yearly.value === "" ? null : yearly.valueAsNumber
        };
    }

    if (id) {
        status.textContent = "Loading plan…";
        try {
            // The admin list includes retired plans that the customer endpoint excludes.
            const plans = await api("api/admin/plans");
            const plan = plans.find(row => String(row.subscriptionPlanId) === id);
            if (!plan) {
                status.textContent = "This plan is no longer available.";
                form.hidden = true;
                return;
            }
            for (const field of [name, description, monthly, yearly]) field.value = plan[field.name] ?? "";
            monthly.required = monthly.value !== "";
            yearly.required = yearly.value !== "";
            original = values();
            status.textContent = "";
        } catch (error) {
            status.textContent = error.message;
            document.querySelector("[data-reload]").hidden = false;
            return;
        }
    }
    fields.disabled = false;
    name.addEventListener("input", () => name.setCustomValidity(""));
    form.addEventListener("submit", async event => {
        event.preventDefault();
        if (fields.disabled) return;
        name.setCustomValidity(name.value.trim() ? "" : "Enter a plan name.");
        if (!form.reportValidity()) return;
        const body = {};
        for (const [key, value] of Object.entries(values())) {
            if (!original || original[key] !== value) body[key] = value;
        }
        if (Object.keys(body).length === 0) {
            status.textContent = "No changes to save.";
            return;
        }
        fields.disabled = true;
        status.textContent = id ? "Saving changes…" : "Creating plan…";
        try {
            const path = id ? `api/plans/${encodeURIComponent(id)}` : "api/plans";
            await api(path, { method: id ? "PATCH" : "POST", body });
            window.location.replace(appUrl(`admin/plans?saved=${id ? "updated" : "created"}`));
        } catch (error) {
            status.textContent = error.status ? error.message : "Could not confirm the save. Check Manage plans before retrying.";
            fields.disabled = false;
        }
    });
}
