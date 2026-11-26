package org.todo.security;

import org.junit.jupiter.api.Test;
import org.todo.IntegrationTestBase;
import org.todo.pojos.Account;
import org.todo.pojos.Note;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class OwnershipSecurityTest extends IntegrationTestBase {

    private Note makeNote(Account account, String title, String content) {
        Note note = new Note(title, content, null);
        note.setAccount(account);
        return noteRepository.save(note);
    }

    @Test
    void accountCannotReadAnotherAccountsNote() throws Exception {
        Account a = createVerifiedAccount("ownerA@example.com", "Password123");
        Account b = createVerifiedAccount("ownerB@example.com", "Password123");
        Note noteB = makeNote(b, "B secret", "private content");

        mockMvc.perform(get("/notes/" + noteB.getId()).header("Authorization", authHeader(a)))
                .andExpect(status().isNotFound());
    }

    @Test
    void accountCannotUpdateAnotherAccountsNote() throws Exception {
        Account a = createVerifiedAccount("updateA@example.com", "Password123");
        Account b = createVerifiedAccount("updateB@example.com", "Password123");
        Note noteB = makeNote(b, "Original B", "private content");

        mockMvc.perform(patch("/notes/" + noteB.getId()).header("Authorization", authHeader(a))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"title":"Hacked"}
                    """)).andExpect(status().isNotFound());

        assertEquals("Original B", noteRepository.findById(noteB.getId()).orElseThrow().getTitle());
    }

    @Test
    void accountCannotDeleteAnotherAccountsNote() throws Exception {
        Account a = createVerifiedAccount("deleteA@example.com", "Password123");
        Account b = createVerifiedAccount("deleteB@example.com", "Password123");
        Note noteB = makeNote(b, "B note", "body");

        mockMvc.perform(delete("/notes/" + noteB.getId()).header("Authorization", authHeader(a)))
                .andExpect(status().isNotFound());
        assertTrue(noteRepository.existsById(noteB.getId()));
    }

    @Test
    void accountCannotSearchOrListAnotherAccountsNotes() throws Exception {
        Account a = createVerifiedAccount("listA@example.com", "Password123");
        Account b = createVerifiedAccount("listB@example.com", "Password123");
        makeNote(b, "Private keyword", "secret");

        mockMvc.perform(get("/notes").header("Authorization", authHeader(a)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(0)));
        mockMvc.perform(get("/notes/search").param("keyword", "Private")
                .header("Authorization", authHeader(a)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(0)));
    }

    @Test
    void forgedJwtSubjectForNonexistentAccountCannotCreateNote() throws Exception {

        String token = jwtService.generateToken("987654321");

        jakarta.servlet.ServletException exception = assertThrows(
                jakarta.servlet.ServletException.class,
                () -> mockMvc.perform(post("/notes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"title":"note","content":"body"}
                        """))
        );

        assertEquals(
                "Authenticated account not found",
                exception.getCause().getMessage()
        );

        assertEquals(0, noteRepository.count());
    }
}
