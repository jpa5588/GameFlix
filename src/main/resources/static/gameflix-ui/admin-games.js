import { api, appUrl, setText } from "./common.js";
import { artwork, gameId, genresOf } from "./games.js";

const textFields = ["title", "description", "platform", "rating"];

function gameEndpoint(id) {
    return `api/games/${encodeURIComponent(id)}`;
}

function returnToGames(result) {
    window.location.replace(appUrl(`admin/games?saved=${result}`));
}

function showSaveNotice() {
    const url = new URL(window.location.href);
    const notices = new Map([
        ["created", "Game created."], ["updated", "Game changes saved."], ["deleted", "Game removed from the catalog."]
    ]);
    const message = notices.get(url.searchParams.get("saved"));
    if (!message) return;
    setText(document.getElementById("game-save-notice"), message);
    url.searchParams.delete("saved");
    window.history.replaceState(null, "", url);
}

function prepareDeleteDialog() {
    const dialog = document.getElementById("game-delete-dialog");
    const cancel = document.getElementById("cancel-game-delete");
    const confirm = document.getElementById("confirm-game-delete");
    const status = document.getElementById("delete-game-status");
    let selected = null;

    cancel.addEventListener("click", () => dialog.close());
    dialog.addEventListener("cancel", event => { if (confirm.disabled) event.preventDefault(); });
    dialog.addEventListener("close", () => { selected = null; });
    confirm.addEventListener("click", async () => {
        if (!selected || confirm.disabled) return;
        const id = gameId(selected);
        confirm.disabled = cancel.disabled = true;
        status.textContent = "Removing game…";
        try {
            await api(gameEndpoint(id), { method: "DELETE", responseType: "none" });
            dialog.close();
            returnToGames("deleted");
        } catch (error) {
            if (error.status === 401 || error.status === 403) return;
            cancel.disabled = false;
            if (error.status === 404) {
                dialog.close();
                window.location.reload();
                return;
            }
            confirm.disabled = false;
            status.textContent = error.status ? error.message : "Could not confirm the deletion. Check Manage games before retrying.";
        }
    });
    return game => {
        selected = game;
        confirm.disabled = cancel.disabled = false;
        status.textContent = "";
        document.getElementById("delete-game-name").textContent = game.title;
        dialog.showModal();
        cancel.focus();
    };
}

async function showManagedGames() {
    showSaveNotice();
    const list = document.getElementById("managed-games");
    const search = document.getElementById("manage-game-search");
    const count = document.getElementById("active-game-count");
    const template = document.getElementById("manage-game-row");
    const confirmDelete = prepareDeleteDialog();
    let games;
    try {
        games = await api("api/games");
    } finally {
        list.setAttribute("aria-busy", "false");
        count.textContent = "";
    }
    function render() {
        const query = search.value.trim().toLowerCase();
        const matches = games.filter(game => game.title.toLowerCase().includes(query));
        const rows = document.createDocumentFragment();
        for (const game of matches) {
            const row = template.content.firstElementChild.cloneNode(true);
            const id = gameId(game);
            row.querySelector("[data-title]").textContent = game.title;
            row.querySelector("img").src = artwork(game);
            setText(row.querySelector("[data-game-meta]"), [game.platform, game.rating, ...genresOf(game)].filter(Boolean).join(" · "));
            if (id != null) {
                const edit = row.querySelector("[data-edit]");
                edit.href = appUrl(`admin/games/${encodeURIComponent(id)}/edit`);
                edit.setAttribute("aria-label", `Edit ${game.title}`);
                const remove = row.querySelector("[data-delete]");
                remove.setAttribute("aria-label", `Delete ${game.title}`);
                remove.addEventListener("click", () => confirmDelete(game));
            } else {
                row.querySelector(".admin-row-actions").hidden = true;
            }
            rows.append(row);
        }
        list.replaceChildren(rows);
        if (!matches.length) {
            count.textContent = query ? "No games match that title." : "No active games yet.";
            return;
        }
        const noun = matches.length === 1 ? "game" : "games";
        count.textContent = query ? `${matches.length} ${noun} found` : `${matches.length} active ${noun}`;
    }
    search.disabled = false;
    search.addEventListener("input", render);
    render();
}

function genreIdOf(genre) {
    const value = genre?.genreId ?? genre?.id ?? genre;
    if (typeof value !== "number" && typeof value !== "string") return null;
    const id = Number(value);
    return Number.isSafeInteger(id) && id > 0 ? id : null;
}

function showGenreChoices(available, game) {
    const host = document.getElementById("edit-game-genres");
    const choices = new Map();
    const selected = new Set();
    for (const genre of available) {
        const id = genreIdOf(genre);
        if (id !== null) choices.set(id, genre.genreName || `Genre ${id}`);
    }
    for (const genre of [...(game?.genres ?? []), ...(game?.genreIds ?? [])]) {
        const id = genreIdOf(genre);
        if (id === null) continue;
        selected.add(id);
        if (!choices.has(id)) choices.set(id, genre?.genreName || `Genre ${id}`);
    }
    if (game?.genre && !selected.size) {
        const id = genreIdOf(available.find(genre => genre?.genreName === game.genre));
        if (id !== null) selected.add(id);
    }
    for (const [id, name] of choices) {
        const label = document.createElement("label");
        const input = document.createElement("input");
        input.type = "checkbox";
        input.name = "genreIds";
        input.value = String(id);
        input.checked = selected.has(id);
        label.append(input, document.createTextNode(name));
        host.append(label);
    }
    if (!choices.size) host.textContent = "No selectable genres are available. Add a genre before saving a game.";
}

function formValues(form) {
    const values = {};
    for (const field of textFields) values[field] = form.elements.namedItem(field).value.trim();
    values.genreIds = Array.from(form.querySelectorAll('input[name="genreIds"]:checked'), input => Number(input.value))
        .sort((a, b) => a - b);
    return values;
}

function changedFields(before, after) {
    const patch = {};
    for (const field of textFields) {
        if (before[field] !== after[field]) patch[field] = after[field];
    }
    if (before.genreIds.join(",") !== after.genreIds.join(",")) patch.genreIds = after.genreIds;
    return patch;
}

async function showGameEditor(editing) {
    const id = document.body.dataset.gameId;
    const form = document.getElementById("game-editor");
    const fields = document.getElementById("game-fields");
    const status = document.getElementById("game-form-status");
    const title = form.elements.namedItem("title");
    status.textContent = editing ? "Loading game…" : "Loading genres…";
    let game, genres;
    try {
        [game, genres] = await Promise.all([editing ? api(gameEndpoint(id)) : null, api("api/genres")]);
    } catch (error) {
        form.hidden = true;
        throw error;
    }
    if (editing) {
        for (const field of textFields) form.elements.namedItem(field).value = game[field] ?? "";
    }
    showGenreChoices(genres, game);
    const original = formValues(form);
    status.textContent = "";
    const firstGenre = form.querySelector('input[name="genreIds"]');
    if (!firstGenre) return;
    fields.disabled = false;
    const missingGenre = "Select at least one genre before saving.";
    document.getElementById("edit-game-genres").addEventListener("change", () => {
        if (status.textContent === missingGenre) status.textContent = "";
    });
    title.addEventListener("input", () => title.setCustomValidity(""));
    form.addEventListener("submit", async event => {
        event.preventDefault();
        if (fields.disabled) return;
        title.setCustomValidity(title.value.trim() ? "" : "Enter a game title.");
        if (!form.reportValidity()) return;
        const values = formValues(form);
        if (!values.genreIds.length) {
            status.textContent = missingGenre;
            firstGenre.focus();
            return;
        }
        const { genreIds, ...body } = editing ? changedFields(original, values) : values;
        // Game represents each selected genre as a reference to its existing record.
        if (genreIds !== undefined) body.genres = genreIds.map(genreId => ({ genreId }));
        if (!Object.keys(body).length) {
            status.textContent = "No changes to save.";
            return;
        }
        fields.disabled = true;
        status.textContent = editing ? "Saving changes…" : "Creating game…";
        try {
            await api(editing ? gameEndpoint(id) : "api/games", { method: editing ? "PATCH" : "POST", body, responseType: "none" });
            returnToGames(editing ? "updated" : "created");
        } catch (error) {
            if (error.status === 401 || error.status === 403) return;
            if (editing && error.status === 404) {
                status.textContent = "This game is no longer available. Return to Manage games.";
                return;
            }
            status.textContent = error.status ? error.message : "Could not confirm the save. Check Manage games before retrying.";
            fields.disabled = false;
        }
    });
}

export async function showGameManagement() {
    const view = document.body.dataset.gameView;
    const status = document.getElementById("game-management-status");
    try {
        const markup = await api(`api/admin/game-management/views/${view}`, { responseType: "html" });
        // This same-origin fragment contains only the server's markup. Record values are inserted as text.
        const fragment = new DOMParser().parseFromString(markup, "text/html");
        const controls = fragment.getElementById(view === "list" ? "game-list-controls" : "game-editor-controls");
        if (!controls) throw new Error("Could not open the game management controls.");
        document.getElementById("game-management-content").replaceChildren(document.importNode(controls, true));
        status.hidden = true;
        if (view === "list") await showManagedGames();
        else await showGameEditor(view === "edit");
    } catch (error) {
        if (error.status === 401 || error.status === 403) return;
        setText(status, error.message);
        document.querySelector("[data-reload]").hidden = false;
    }
}