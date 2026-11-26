package org.todo.controller;

import org.junit.jupiter.api.Test;
import org.todo.IntegrationTestBase;
import org.todo.pojos.Account;
import org.todo.pojos.Note;
import org.todo.pojos.VerificationToken;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CompleteApplicationFlowTest extends IntegrationTestBase {

    @Test
    void registerVerifyLoginCreateUpdateSearchDeleteFullJourney() throws Exception {
        String email = "flow@example.com";
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Flow User","email":"flow@example.com","password":"Password123"}
                    """))
                .andExpect(status().isCreated());

        Account account = accountRepository.findByEmail(email).orElseThrow();
        VerificationToken verification = verificationTokenRepository
                .findByAccountAndUsedFalseAndInvalidatedFalse(account).getFirst();

        mockMvc.perform(get("/auth/verify-email").param("token", verification.getToken()))
                .andExpect(status().isOk());

        var loginResult = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"flow@example.com","password":"Password123"}
                    """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn();

        String jwt = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("token").asText();
        String auth = "Bearer " + jwt;

        mockMvc.perform(post("/notes").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"title":"Flow note","content":"Integration journey","emoji":"🚀"}
                    """)).andExpect(status().isCreated());

        Note note = noteRepository.findByAccount_IdOrderByPinnedDescCreatedAtDesc(account.getId())
                .getFirst();
        mockMvc.perform(patch("/notes/" + note.getId()).header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"title":"Updated flow"}
                    """)).andExpect(status().isOk());

        mockMvc.perform(get("/notes/search").param("keyword", "journey").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Updated flow"));

        mockMvc.perform(delete("/notes/" + note.getId()).header("Authorization", auth))
                .andExpect(status().isOk());
        assertFalse(noteRepository.existsById(note.getId()));
    }
}
