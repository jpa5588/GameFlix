import { api, appUrl, setText } from "./common.js";

export function genresOf(game) {
    if (Array.isArray(game.genres)) return game.genres.map(genre => genre.genreName).filter(Boolean);
    return typeof game.genre === "string" && game.genre ? [game.genre] : [];
}

export function gameId(game) {
    return game.gameId ?? game.id;
}

export function artwork(game) {
    const genres = genresOf(game).join(" ").toLowerCase();
    let scene;
    if (/fantasy|role.play|rpg|adventure/.test(genres)) scene = "forest";
    else if (/space|sci.fi|science fiction|strategy/.test(genres)) scene = "orbit";
    else if (/rac(e|ing)|sport|winter/.test(genres)) scene = "alpine";
    else if (/action|arcade|urban/.test(genres)) scene = "city";
    else scene = ["city", "forest", "orbit", "alpine"][Number(gameId(game)) % 4] ?? "city";
    return appUrl(`gameflix-ui/art/${scene}.webp`);
}

function metadata(game) {
    return [game.platform, game.rating].filter(Boolean).join(" · ");
}

async function loadGenres(selected) {
    const select = document.getElementById("genre");
    const status = document.getElementById("genre-status");
    if (selected) select.add(new Option(`Genre ${selected}`, selected, false, true));
    select.disabled = true;
    try {
        const genres = await api("api/genres");
        const options = genres.map(genre => new Option(genre.genreName, String(genre.genreId)));
        select.replaceChildren(new Option("All genres", ""), ...options);
        if (selected && !options.some(option => option.value === selected)) {
            select.add(new Option(`Genre ${selected}`, selected));
        }
        select.value = selected;
    } catch {
        setText(status, "The genre list could not be loaded.");
    } finally {
        select.disabled = false;
    }
}

export async function showCatalog() {
    const params = new URLSearchParams(window.location.search);
    const search = (params.get("search") ?? "").trim();
    const genreId = params.get("genreId") ?? "";
    const filtered = Boolean(search || genreId);
    const form = document.getElementById("catalog-filter");
    const genre = document.getElementById("genre");
    const searchBox = document.getElementById("search");
    const list = document.getElementById("game-list");
    const template = document.getElementById("game-card");
    const status = document.getElementById("catalog-status");
    const retry = document.getElementById("retry-games");

    searchBox.value = search;
    document.getElementById("clear-filters").hidden = !filtered;
    form.addEventListener("submit", event => {
        event.preventDefault();
        const url = appUrl("games");
        if (searchBox.value.trim()) url.searchParams.set("search", searchBox.value.trim());
        if (genre.value) url.searchParams.set("genreId", genre.value);
        window.location.assign(url);
    });
    genre.addEventListener("change", () => form.requestSubmit());
    retry.addEventListener("click", () => window.location.reload());
    const genreRequest = loadGenres(genreId);
    try {
        const endpoint = appUrl("api/games");
        if (genreId) endpoint.searchParams.set("genreId", genreId);
        const available = await api(endpoint);
        const query = search.toLowerCase();
        const games = query ? available.filter(game => String(game.title ?? "").toLowerCase().includes(query)) : available;
        const items = document.createDocumentFragment();
        games.forEach((game, index) => {
            const item = template.content.firstElementChild.cloneNode(true);
            const lead = index === 0 && !filtered;
            item.classList.toggle("lead-game", lead);
            const link = item.querySelector("a");
            const id = gameId(game);
            if (id != null) {
                link.href = appUrl(`games/${encodeURIComponent(id)}`);
                link.setAttribute("aria-label", `View details for ${game.title}`);
            } else {
                item.querySelector(".game-action").hidden = true;
            }
            const img = item.querySelector("img");
            img.loading = index < 3 ? "eager" : "lazy";
            img.src = artwork(game);
            item.querySelector("[data-title]").textContent = game.title;
            setText(item.querySelector("[data-genres]"), genresOf(game).join(" · "));
            setText(item.querySelector("[data-meta]"), metadata(game));
            setText(item.querySelector("[data-summary]"), lead ? game.description : "");
            items.append(item);
        });
        list.replaceChildren(items);
        if (games.length === 0) {
            status.textContent = filtered ? "No games match these filters." : "No games are available yet.";
        } else {
            const noun = games.length === 1 ? "game" : "games";
            status.textContent = `${games.length} ${noun} ${filtered ? "found" : "available"}`;
        }
    } catch (error) {
        status.textContent = error.message;
        retry.hidden = false;
    } finally {
        list.setAttribute("aria-busy", "false");
    }
    await genreRequest;
}

export async function showGame() {
    const status = document.getElementById("detail-status");
    try {
        const game = await api(`api/games/${encodeURIComponent(document.body.dataset.gameId)}`);
        document.title = `${game.title} | GameFlix`;
        document.getElementById("detail-title").textContent = game.title;
        document.getElementById("detail-art").src = artwork(game);
        setText(document.getElementById("detail-genres"), genresOf(game).join(" · "));
        setText(document.getElementById("detail-meta"), metadata(game));
        const description = String(game.description ?? "").trim();
        document.getElementById("game-description").textContent = description;
        document.getElementById("game-about").hidden = !description;
        document.getElementById("game-detail").hidden = false;
        status.hidden = true;
    } catch (error) {
        status.textContent = error.status === 404 ? "This game is no longer available." : error.message;
        document.querySelector("[data-reload]").hidden = error.status === 404;
    }
}
