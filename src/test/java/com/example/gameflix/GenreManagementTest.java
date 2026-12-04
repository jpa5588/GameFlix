package com.example.gameflix;

import jakarta.persistence.EntityManager;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.http.MediaType.TEXT_HTML;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class GenreManagementTest {
    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entities;

    private final SimpleGrantedAuthority admin = new SimpleGrantedAuthority("ROLE_ADMIN");
    private final SimpleGrantedAuthority customer = new SimpleGrantedAuthority("ROLE_CUSTOMER");

    @Test
    void requiresAdminForControlsAndEveryWrite() throws Exception {
        for (String view : new String[]{"list", "new", "edit"}) {
            String path = "/api/admin/genre-management/views/" + view;
            expectAdminOnly(get(path).accept(TEXT_HTML));
            mvc.perform(get(path).accept(TEXT_HTML).with(jwt().authorities(admin)))
                    .andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith(TEXT_HTML))
                    .andExpect(content().string(containsString(view.equals("list") ? "genre-list-controls" : "genre-editor-controls")));
        }
        expectAdminOnly(post("/api/genres").contentType(APPLICATION_JSON).content(nameBody("Test")));
        expectAdminOnly(patch("/api/admin/genres/0").contentType(APPLICATION_JSON).content(nameBody("Test")));
        expectAdminOnly(delete("/api/admin/genres/0"));
        mvc.perform(get("/api/genres").with(jwt().authorities(customer))).andExpect(status().isOk());
    }

    @Test
    void createsRenamesAndDeletesUnusedGenre() throws Exception {
        String name = "QA-" + UUID.randomUUID();
        long id = createGenre(name);
        String renamed = name + "-new";
        rename(id, "  " + renamed + "  ", 204);
        mvc.perform(get("/api/genres/{id}", id).with(jwt().authorities(customer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.genreName").value(renamed));
        mvc.perform(delete("/api/admin/genres/{id}", id).with(jwt().authorities(admin)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/genres/{id}", id).with(jwt().authorities(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsBlankAndDuplicateNames() throws Exception {
        String name = "QA-" + UUID.randomUUID();
        long first = createGenre(name);
        long second = createGenre(name + "-other");
        rename(first, "   ", 400);
        rename(second, name, 409);
        assertEquals(name + "-other", jdbc.queryForObject(
                "SELECT genre_name FROM genres WHERE genre_id = ?", String.class, second));
    }

    @Test
    void retainsGenreLinksForActiveAndDeactivatedGames() throws Exception {
        String name = "QA-" + UUID.randomUUID();
        long genreId = createGenre(name);
        String game = """
                {"title":"%s","description":"Genre integration test","platform":"Playstation",
                 "rating":"M","genres":[{"genreId":%d}]}
                """.formatted(name, genreId);
        mvc.perform(post("/api/games").with(jwt().authorities(admin)).contentType(APPLICATION_JSON).content(game))
                .andExpect(status().is2xxSuccessful());
        entities.flush();
        entities.clear();
        long gameId = jdbc.queryForObject("SELECT game_id FROM game_genres WHERE genre_id = ?", Long.class, genreId);
        rename(genreId, name + "-new", 204);
        mvc.perform(get("/api/games/{id}", gameId).with(jwt().authorities(customer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.genres[0].genreName").value(name + "-new"));
        mvc.perform(delete("/api/admin/genres/{id}", genreId).with(jwt().authorities(admin)))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/games/{id}", gameId).with(jwt().authorities(admin)))
                .andExpect(status().is2xxSuccessful());
        entities.flush();
        entities.clear();
        mvc.perform(delete("/api/admin/genres/{id}", genreId).with(jwt().authorities(admin)))
                .andExpect(status().isConflict());
    }

    private void expectAdminOnly(MockHttpServletRequestBuilder request) throws Exception {
        mvc.perform(request).andExpect(status().isUnauthorized());
        mvc.perform(request.with(jwt().authorities(customer))).andExpect(status().isForbidden());
    }

    private long createGenre(String name) throws Exception {
        mvc.perform(post("/api/genres").with(jwt().authorities(admin))
                        .contentType(APPLICATION_JSON).content(nameBody(name)))
                .andExpect(status().is2xxSuccessful());
        entities.flush();
        entities.clear();
        return jdbc.queryForObject("SELECT genre_id FROM genres WHERE genre_name = ?", Long.class, name);
    }

    private void rename(long id, String name, int expectedStatus) throws Exception {
        mvc.perform(patch("/api/admin/genres/{id}", id).with(jwt().authorities(admin))
                        .contentType(APPLICATION_JSON).content(nameBody(name)))
                .andExpect(status().is(expectedStatus));
    }

    private String nameBody(String name) {
        return "{\"genreName\":\"" + name + "\"}";
    }
}
