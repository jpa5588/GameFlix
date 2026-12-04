import { api, appUrl, setText } from "./common.js";

const listPath = "admin/genres";
const saveNotices = {
    created: "Genre created.",
    renamed: "Genre renamed.",
    deleted: "Genre deleted.",
    missing: "This genre no longer exists."
};

function returnToList(result) {
    const url = appUrl(listPath);
    url.searchParams.set("saved", result);
    window.location.replace(url);
}

function mutationPath(id) {
    return `api/admin/genres/${encodeURIComponent(id)}`;
}

function prepareDeleteDialog() {
    const dialog = document.getElementById("delete-genre-dialog");
    const cancel = document.getElementById("cancel-genre-delete");
    const confirm = document.getElementById("confirm-genre-delete");
    const status = document.getElementById("delete-genre-status");
    let selected;

    cancel.addEventListener("click", () => dialog.close());
    dialog.addEventListener("cancel", event => {
        if (cancel.disabled) event.preventDefault();
    });
    confirm.addEventListener("click", async () => {
        if (!selected || confirm.disabled) return;
        cancel.disabled = confirm.disabled = true;
        status.textContent = "Deleting genre…";
        try {
            await api(mutationPath(selected.genreId), { method: "DELETE", responseType: "none" });
            returnToList("deleted");
        } catch (error) {
            if (error.status === 401 || error.status === 403) return;
            if (error.status === 404) {
                returnToList("missing");
                return;
            }
            cancel.disabled = false;
            confirm.disabled = false;
            status.textContent = error.status ? error.message
                : "Could not confirm the deletion. Refresh Manage genres before retrying.";
        }
    });
    return genre => {
        selected = genre;
        document.getElementById("delete-genre-name").textContent = genre.genreName;
        status.textContent = "";
        cancel.disabled = confirm.disabled = false;
        dialog.showModal();
        cancel.focus();
    };
}

function showList(genres) {
    const url = new URL(window.location.href);
    const saved = url.searchParams.get("saved");
    if (Object.hasOwn(saveNotices, saved)) {
        setText(document.getElementById("genre-notice"), saveNotices[saved]);
        url.searchParams.delete("saved");
        window.history.replaceState(null, "", url);
    }
    const count = document.getElementById("genre-count");
    count.textContent = genres.length ? `${genres.length} ${genres.length === 1 ? "genre" : "genres"}`
        : "No genres yet. Add the first genre to use it on a game.";
    const template = document.getElementById("managed-genre-row");
    const openDelete = prepareDeleteDialog();
    const rows = document.createDocumentFragment();
    for (const genre of [...genres].sort((a, b) => a.genreName.localeCompare(b.genreName))) {
        const row = template.content.firstElementChild.cloneNode(true);
        row.querySelector("[data-genre-name]").textContent = genre.genreName;
        const edit = row.querySelector("[data-edit]");
        edit.href = appUrl(`${listPath}/${encodeURIComponent(genre.genreId)}/edit`);
        edit.setAttribute("aria-label", `Edit ${genre.genreName}`);
        const remove = row.querySelector("[data-delete]");
        remove.setAttribute("aria-label", `Delete ${genre.genreName}`);
        remove.addEventListener("click", () => openDelete(genre));
        rows.append(row);
    }
    document.getElementById("managed-genres").replaceChildren(rows);
}

function showEditor(genres, editing) {
    const form = document.getElementById("genre-form");
    const fields = document.getElementById("genre-fields");
    const input = document.getElementById("genre-name");
    const status = document.getElementById("genre-form-status");
    const id = document.body.dataset.genreId;
    const current = editing ? genres.find(genre => String(genre.genreId) === id) : null;
    if (editing && !current) {
        status.textContent = saveNotices.missing;
        return;
    }
    input.value = current?.genreName ?? "";
    fields.disabled = false;
    input.addEventListener("input", () => {
        input.setCustomValidity("");
        status.textContent = "";
    });
    form.addEventListener("submit", async event => {
        event.preventDefault();
        if (fields.disabled) return;
        const name = input.value.trim();
        let validation = "";
        if (!name) validation = "Enter a genre name.";
        else if ([...name].length > 100) validation = "Use 100 characters or fewer.";
        else if (genres.some(g => g !== current && g.genreName.toLowerCase() === name.toLowerCase())) {
            validation = "A genre with that name already exists.";
        }
        input.setCustomValidity(validation);
        if (!form.reportValidity()) return;
        if (editing && name === current.genreName) {
            status.textContent = "No changes to save.";
            return;
        }
        fields.disabled = true;
        status.textContent = editing ? "Saving changes…" : "Creating genre…";
        try {
            await api(editing ? mutationPath(id) : "api/genres", {
                method: editing ? "PATCH" : "POST",
                body: { genreName: name },
                responseType: "none"
            });
            returnToList(editing ? "renamed" : "created");
        } catch (error) {
            if (error.status === 401 || error.status === 403) return;
            if (editing && error.status === 404) {
                status.textContent = saveNotices.missing;
                return;
            }
            fields.disabled = false;
            status.textContent = error.status === 409 ? "A genre with that name already exists."
                : error.status ? error.message : "Could not confirm the save. Refresh Manage genres before retrying.";
        }
    });
}

export async function showGenreManagement() {
    const view = document.body.dataset.genreView;
    const status = document.getElementById("genre-management-status");
    try {
        const markup = await api(`api/admin/genre-management/views/${view}`, { responseType: "html" });
        const fragment = new DOMParser().parseFromString(markup, "text/html");
        const controls = fragment.getElementById(view === "list" ? "genre-list-controls" : "genre-editor-controls");
        if (!controls) throw new Error("Could not load the genre management controls.");
        const genres = await api("api/genres");
        document.getElementById("genre-management-content").replaceChildren(document.importNode(controls, true));
        if (view === "list") showList(genres);
        else showEditor(genres, view === "edit");
        status.hidden = true;
    } catch (error) {
        if (error.status === 401 || error.status === 403) return;
        setText(status, error.message);
        document.querySelector("[data-reload]").hidden = false;
    }
}
