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
