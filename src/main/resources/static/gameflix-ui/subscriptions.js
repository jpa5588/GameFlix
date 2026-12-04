import { api, appUrl, setText } from "./common.js";
import { billingDate, currentPlanMessage, price } from "./plans.js";

const currentPath = "api/subscriptions/current";
const periodNames = { MONTHLY: "Monthly", YEARLY: "Yearly" };

function openCancellation(membership) {
    const dialog = document.getElementById("cancel-subscription-dialog");
    const keep = document.getElementById("keep-subscription");
    const confirm = document.getElementById("confirm-cancellation");
    const feedback = document.getElementById("cancel-status");
    document.getElementById("cancel-details").textContent =
        `Future billing will stop. Your ${membership.planName} membership ends on ${billingDate(membership.cancelEffectiveDate)} (UTC).`;
    setText(feedback, "");
    keep.textContent = "Keep subscription";
    keep.disabled = confirm.disabled = false;
    keep.onclick = () => dialog.close();
    dialog.oncancel = event => {
        event.preventDefault();
        if (!keep.disabled) keep.click();
    };
    confirm.onclick = async () => {
        if (confirm.disabled) return;
        keep.disabled = confirm.disabled = true;
        setText(feedback, "Canceling your subscription…");
        try {
            await api(`api/subscriptions/${encodeURIComponent(membership.subscriptionId)}/cancel`, {
                method: "POST", responseType: "none"
            });
        } catch (error) {
            if (error.status === 401) return;
            keep.disabled = confirm.disabled = false;
            setText(feedback, error.status && error.status < 500 ? error.message
                : "Could not confirm cancellation. Return to your account to check its status, or try again.");
            keep.textContent = "Back to account";
            keep.onclick = () => {
                dialog.close();
                return showMembership();
            };
            return;
        }
        dialog.close();
        await showMembership("Subscription canceled.");
        document.getElementById("my-subscription-title").focus();
    };
    dialog.showModal();
    keep.focus();
}

export async function showMembership(notice = "") {
    const section = document.getElementById("my-subscription");
    const status = document.getElementById("subscription-status");
    const details = document.getElementById("subscription-details");
    const viewPlans = document.getElementById("account-view-plans");
    const retry = document.getElementById("retry-subscription");
    const cancel = document.getElementById("cancel-subscription");
    if (section.getAttribute("aria-busy") === "true" || document.getElementById("cancel-subscription-dialog").open) return;
    section.hidden = false;
    section.setAttribute("aria-busy", "true");
    retry.hidden = true;
    retry.onclick = () => showMembership();
    details.hidden = viewPlans.hidden = cancel.hidden = true;
    setText(status, "Checking your subscription…");
    try {
        const membership = await api(currentPath);
        if (!membership) {
            setText(status, notice || "You don’t have an active subscription.");
            viewPlans.hidden = false;
            return;
        }
        document.getElementById("membership-plan").textContent = membership.planName;
        document.getElementById("membership-period").textContent = periodNames[membership.billingPeriod];
        document.getElementById("membership-price").textContent = price(membership.billingPrice);
        const canceled = membership.status === "CANCELED";
        document.getElementById("membership-status").textContent = canceled ? "Canceled" : "Active";
        document.getElementById("membership-start").textContent = billingDate(membership.startDate);
        document.getElementById("membership-date-label").textContent = canceled ? "Membership ends (UTC)" : "Next billing date";
        document.getElementById("membership-date").textContent = billingDate(canceled ? membership.endDate : membership.nextBillingDate);
        if (membership.status === "ACTIVE") {
            cancel.hidden = false;
            cancel.onclick = () => openCancellation(membership);
        }
        details.hidden = false;
        const url = new URL(window.location.href);
        const justSubscribed = url.searchParams.get("subscribed") === "1";
        setText(status, notice || (justSubscribed && !canceled ? "Your subscription is active." : ""));
        if (justSubscribed) {
            url.searchParams.delete("subscribed");
            window.history.replaceState(null, "", url);
        }
    } catch (error) {
        if (error.status !== 401) {
            setText(status, notice ? `${notice} ${error.message}` : error.message);
            retry.hidden = false;
        }
    } finally {
        section.setAttribute("aria-busy", "false");
    }
}

function isCurrentMethod(method) {
    const now = new Date();
    return method.expYear > now.getUTCFullYear()
        || (method.expYear === now.getUTCFullYear() && method.expMonth >= now.getUTCMonth() + 1);
}

function newAttemptId() {
    if (crypto.randomUUID) return crypto.randomUUID();
    const bytes = crypto.getRandomValues(new Uint8Array(16));
    bytes[6] = (bytes[6] & 15) | 64;
    bytes[8] = (bytes[8] & 63) | 128;
    const hex = Array.from(bytes, byte => byte.toString(16).padStart(2, "0")).join("");
    return [hex.slice(0, 8), hex.slice(8, 12), hex.slice(12, 16), hex.slice(16, 20), hex.slice(20)].join("-");
}

export async function showCheckout(accountId) {
    const form = document.getElementById("checkout-form");
    const fields = document.getElementById("checkout-fields");
    const status = document.getElementById("checkout-status");
    const methodSelect = document.getElementById("payment-choice");
    const methodStatus = document.getElementById("payment-status");
    const addMethod = document.getElementById("add-demo-method");
    const confirm = document.getElementById("confirm-subscription");
    const summary = document.getElementById("checkout-summary");
    const reload = document.querySelector("[data-reload]");
    const planId = Number(document.body.dataset.planId);
    const storageKey = `gameflix:${appUrl().pathname}:checkout:${accountId}:${planId}`;
    let pending;
    let methods;
    let plan;
    try {
        pending = JSON.parse(sessionStorage.getItem(storageKey));
    } catch { /* Requests can still be retried within this page. */ }

    function saveAttempt(attempt) {
        pending = attempt;
        try {
            if (attempt) sessionStorage.setItem(storageKey, JSON.stringify(attempt));
            else sessionStorage.removeItem(storageKey);
        } catch { /* The server also enforces one active subscription per account. */ }
    }

    function showExisting(membership) {
        saveAttempt(null);
        form.hidden = true;
        setText(status, currentPlanMessage(membership));
        document.getElementById("checkout-account").hidden = false;
    }

    function updateSummary() {
        const period = form.elements.billingPeriod.value;
        const yearly = period === "YEARLY";
        const amount = yearly ? plan.yearlyPrice : plan.monthlyPrice;
        summary.textContent = period
            ? `${price(amount)} per ${yearly ? "year" : "month"}. Payment is simulated.`
            : "Select a billing period to see the price.";
        confirm.disabled = !period || !methodSelect.value;
    }

    function renderMethods(selectedId) {
        const available = methods.filter(isCurrentMethod);
        methodSelect.replaceChildren(new Option(available.length ? "Choose a payment method" : "No saved payment method", ""));
        for (const method of available) {
            const expires = String(method.expMonth).padStart(2, "0") + "/" + method.expYear;
            methodSelect.add(new Option(`${method.cardBrand} •••• ${method.lastFour} (expires ${expires})`, String(method.paymentMethodId)));
        }
        const selected = available.find(method => method.paymentMethodId === selectedId) ?? available[0];
        if (selected) methodSelect.value = String(selected.paymentMethodId);
        addMethod.hidden = available.some(method => method.cardBrand.toUpperCase() === "VISA" && method.lastFour === "4242");
        setText(methodStatus, available.length ? "" : "Add a demo payment method to continue.");
        updateSummary();
    }

    try {
        const current = await api(currentPath);
        if (current) {
            showExisting(current);
            return;
        }
        [plan, methods] = await Promise.all([api(`api/plans/${planId}`), api("api/payment-methods")]);
        document.getElementById("checkout-title").textContent = `Subscribe to ${plan.name}`;
        for (const [selector, amount] of [["[data-monthly]", plan.monthlyPrice], ["[data-yearly]", plan.yearlyPrice]]) {
            const choice = form.querySelector(selector);
            const radio = choice.querySelector("input");
            radio.disabled = amount == null || Number(amount) <= 0;
            choice.querySelector("[data-price]").textContent = radio.disabled ? "Unavailable" : price(amount);
        }
        const usable = Array.from(form.querySelectorAll('input[name="billingPeriod"]:enabled'));
        if (!usable.length) {
            setText(status, "This plan has no available billing periods.");
            return;
        }
        (usable.find(input => input.value === pending?.billingPeriod) ?? usable[0]).checked = true;
        renderMethods(pending?.paymentMethodId);
        form.hidden = false;
        setText(status, "");
    } catch (error) {
        if (error.status !== 401) {
            setText(status, error.status === 404 ? "This plan is no longer available. Choose another plan." : error.message);
            reload.hidden = error.status === 404;
        }
        return;
    }

    form.addEventListener("change", updateSummary);
    addMethod.addEventListener("click", async () => {
        if (fields.disabled) return;
        fields.disabled = true;
        setText(methodStatus, "Adding your demo payment method…");
        try {
            const method = await api("api/payment-methods", {
                method: "POST",
                body: { cardBrand: "Visa", lastFour: "4242", expMonth: 12, expYear: new Date().getUTCFullYear() + 2 }
            });
            methods = [method, ...methods];
            renderMethods(method.paymentMethodId);
            setText(methodStatus, "Demo Visa added.");
        } catch (error) {
            if (error.status === 401) return;
            if (!error.status || error.status >= 500) {
                addMethod.disabled = true;
                reload.hidden = false;
                setText(methodStatus, "Could not confirm whether the method was saved. Reload checkout to check.");
            } else {
                setText(methodStatus, error.message);
            }
        } finally {
            fields.disabled = false;
        }
    });

    form.addEventListener("submit", async event => {
        event.preventDefault();
        if (fields.disabled || confirm.disabled || !form.reportValidity()) return;
        const billingPeriod = form.elements.billingPeriod.value;
        const paymentMethodId = Number(methodSelect.value);
        const expectedPrice = Number(billingPeriod === "YEARLY" ? plan.yearlyPrice : plan.monthlyPrice);
        fields.disabled = true;
        setText(status, "Confirming your subscription…");
        try {
            if (!pending || pending.billingPeriod !== billingPeriod || pending.paymentMethodId !== paymentMethodId
                    || pending.expectedPrice !== expectedPrice) {
                saveAttempt({ planId, paymentMethodId, billingPeriod, expectedPrice, attemptId: newAttemptId() });
            }
            const result = await api("api/subscriptions", { method: "POST", body: pending });
            if (result?.status === "CANCELED" && result.paymentStatus === "APPROVED") {
                saveAttempt(null);
                setText(status, "This confirmation belongs to a canceled subscription. Reload checkout to review your plan.");
                reload.hidden = false;
                return;
            }
            if (result?.status !== "ACTIVE" || result.paymentStatus !== "APPROVED") {
                throw new Error("Could not confirm activation.");
            }
            saveAttempt(null);
            window.location.replace(appUrl("account?subscribed=1#my-subscription"));
        } catch (error) {
            if (error.status === 401) return;
            if (error.paymentStatus === "DECLINED" || error.paymentStatus === "FAILED") {
                saveAttempt(null);
                setText(status, error.message + " Your subscription was not activated. Choose another simulated method or try again.");
            } else if (error.status === 409) {
                const existing = await api(currentPath).catch(() => null);
                if (existing) {
                    showExisting(existing);
                    return;
                }
                setText(status, error.message);
            } else if (error.status === 404 || error.status === 412) {
                saveAttempt(null);
                setText(status, error.message);
                reload.hidden = false;
                return;
            } else if (!error.status || error.status >= 500) {
                setText(status, "Could not confirm the result. Retry this selection to check the same payment attempt.");
            } else {
                setText(status, error.message);
            }
            fields.disabled = false;
        }
    });
}
