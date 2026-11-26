package org.todo.controller;

import org.junit.jupiter.api.Test;
import org.todo.IntegrationTestBase;
import org.todo.pojos.Account;
import org.todo.pojos.VerificationToken;
import org.todo.pojos.PasswordResetToken;
import org.todo.service.PasswordResetService;
import org.todo.repository.VerificationTokenRepository;
import org.todo.repository.PasswordResetTokenRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AccountControllerTest extends IntegrationTestBase {

    @Autowired VerificationTokenRepository verificationTokens;
    @Autowired PasswordResetTokenRepository resetTokens;
    @Autowired PasswordResetService resetService;

    @Test
    void registrationCreatesAccountAndVerificationToken() throws Exception {
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Alice","email":"alice@example.com","password":"Password123"}
                    """))
                .andExpect(status().isCreated())
                .andExpect(content().string("Account registered successfully"));

        Account account = accountRepository.findByEmail("alice@example.com").orElseThrow();
        assertEquals("Alice", account.getName());
        assertFalse(account.isEmailVerified());
        assertNotNull(account.getPasswordHash());
        assertNotEquals("Password123", account.getPasswordHash());

        VerificationToken token = verificationTokens.findByAccountAndUsedFalseAndInvalidatedFalse(account)
                .stream().findFirst().orElseThrow();
        assertNotNull(token.getToken());
        assertTrue(token.getExpiresAt().isAfter(Instant.now()));
    }

    @Test
    void duplicateRegistrationReturnsConflict() throws Exception {
        createVerifiedAccount("duplicate@example.com", "Password123");
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Other","email":"duplicate@example.com","password":"Password123"}
                    """))
                .andExpect(status().isConflict());
        assertEquals(1, accountRepository.count());
    }

    @Test
    void registrationRejectsBlankName() throws Exception {
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":" ","email":"blankname@example.com","password":"Password123"}
                    """))
                .andExpect(status().isBadRequest());
        assertFalse(accountRepository.findByEmail("blankname@example.com").isPresent());
    }

    @Test
    void registrationRejectsInvalidEmail() throws Exception {
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"User","email":"not-an-email","password":"Password123"}
                    """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registrationRejectsBlankEmailAndPassword() throws Exception {
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"User","email":" ","password":" "}
                    """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registrationRejectsPasswordShorterThanEightCharacters() throws Exception {
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"User","email":"short@example.com","password":"1234567"}
                    """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void malformedJsonIsRejected() throws Exception {
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{not valid json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unverifiedAccountCannotLogin() throws Exception {
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Unverified","email":"unverified@example.com","password":"Password123"}
                    """)).andExpect(status().isCreated());

        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"unverified@example.com","password":"Password123"}
                    """))
                .andExpect(status().is5xxServerError());
    }

    @Test
    void verificationActivatesAccountAndTokenCannotBeReused() throws Exception {
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Verify","email":"verify@example.com","password":"Password123"}
                    """)).andExpect(status().isCreated());
        Account account = accountRepository.findByEmail("verify@example.com").orElseThrow();
        VerificationToken token = verificationTokens.findByAccountAndUsedFalseAndInvalidatedFalse(account)
                .getFirst();

        mockMvc.perform(get("/auth/verify-email").param("token", token.getToken()))
                .andExpect(status().isOk());
        assertTrue(accountRepository.findByEmail("verify@example.com").orElseThrow().isEmailVerified());

        mockMvc.perform(get("/auth/verify-email").param("token", token.getToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidAndUnknownVerificationTokensReturnUnauthorized() throws Exception {
        mockMvc.perform(get("/auth/verify-email").param("token", "made-up-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredVerificationTokenCannotVerify() throws Exception {
        Account account = new Account();
        account.setName("Expired");
        account.setEmail("expired@example.com");
        account.setPasswordHash(passwordEncoder.encode("Password123"));
        account.setEmailVerified(false);
        accountRepository.save(account);
        VerificationToken token = new VerificationToken();
        token.setAccount(account);
        token.setToken("expired-token");
        token.setExpiresAt(Instant.now().minusSeconds(2));
        token.setUsed(false);
        token.setInvalidated(false);
        verificationTokens.save(token);

        mockMvc.perform(get("/auth/verify-email").param("token", token.getToken()))
                .andExpect(status().isUnauthorized());
        assertFalse(accountRepository.findByEmail(account.getEmail()).orElseThrow().isEmailVerified());
    }

    @Test
    void resendVerificationReturnsGenericResponseForUnknownEmail() throws Exception {
        mockMvc.perform(post("/auth/resend-verification").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"doesnotexist@example.com"}
                    """))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("If the account exists")));
    }

    @Test
    void resendVerificationInvalidatesOldToken() throws Exception {
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Resend","email":"resend@example.com","password":"Password123"}
                    """)).andExpect(status().isCreated());
        Account account = accountRepository.findByEmail("resend@example.com").orElseThrow();
        VerificationToken oldToken = verificationTokens.findByAccountAndUsedFalseAndInvalidatedFalse(account).getFirst();

        mockMvc.perform(post("/auth/resend-verification").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"resend@example.com"}
                    """)).andExpect(status().isOk());

        assertTrue(verificationTokens.findByToken(oldToken.getToken()).orElseThrow().isInvalidated());
        VerificationToken newToken = verificationTokens.findByAccountAndUsedFalseAndInvalidatedFalse(account)
                .stream().filter(t -> !t.isInvalidated()).findFirst().orElseThrow();
        assertNotEquals(oldToken.getToken(), newToken.getToken());
        mockMvc.perform(get("/auth/verify-email").param("token", oldToken.getToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void verifiedAccountLoginReturnsBearerJwt() throws Exception {
        createVerifiedAccount("login@example.com", "Password123");
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"login@example.com","password":"Password123"}
                    """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", not(isEmptyOrNullString())))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    @Test
    void loginWithWrongPasswordFails() throws Exception {
        createVerifiedAccount("wrongpass@example.com", "Password123");
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"wrongpass@example.com","password":"WrongPass123"}
                    """))
                .andExpect(status().is5xxServerError());
    }

    @Test
    void loginWithUnknownEmailFails() throws Exception {
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"unknown@example.com","password":"Password123"}
                    """))
                .andExpect(status().is5xxServerError());
    }

    @Test
    void loginValidationRejectsInvalidEmailAndBlankPassword() throws Exception {
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"invalid","password":" "}
                    """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void forgotPasswordUnknownEmailReturnsGenericMessage() throws Exception {
        mockMvc.perform(post("/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"absent@example.com"}
                    """))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("If the account exists")));
    }

    @Test
    void forgotPasswordForExistingAccountCreatesResetToken() throws Exception {
        Account account = createVerifiedAccount("forgot-existing@example.com", "Password123");

        mockMvc.perform(post("/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"forgot-existing@example.com"}
                    """))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("If the account exists")));

        PasswordResetToken token = resetTokens.findByAccountAndUsedFalseAndInvalidatedFalse(account)
                .stream().findFirst().orElseThrow();
        assertNotNull(token.getToken());
        assertTrue(token.getExpiresAt().isAfter(Instant.now()));
    }

    @Test
    void resendVerificationForAlreadyVerifiedAccountDoesNotCreateToken() throws Exception {
        Account account = createVerifiedAccount("alreadyverified@example.com", "Password123");

        mockMvc.perform(post("/auth/resend-verification").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"alreadyverified@example.com"}
                    """))
                .andExpect(status().isOk());

        assertTrue(verificationTokens.findByAccountAndUsedFalseAndInvalidatedFalse(account).isEmpty());
    }

    @Test
    void passwordResetChangesPasswordAndTokenIsOneTime() throws Exception {
        Account account = createVerifiedAccount("reset@example.com", "OldPassword123");
        String resetToken = resetService.createResetToken(account);

        mockMvc.perform(post("/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        java.util.Map.of("token", resetToken, "newPassword", "NewPassword123"))))
                .andExpect(status().isOk());

        Account updated = accountRepository.findByEmail(account.getEmail()).orElseThrow();
        assertTrue(passwordEncoder.matches("NewPassword123", updated.getPasswordHash()));
        assertFalse(passwordEncoder.matches("OldPassword123", updated.getPasswordHash()));

        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"reset@example.com","password":"NewPassword123"}
                    """)).andExpect(status().isOk());

        mockMvc.perform(post("/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        java.util.Map.of("token", resetToken, "newPassword", "AgainPassword123"))))
                .andExpect(status().is5xxServerError());
    }

    @Test
    void resetPasswordRejectsUnknownToken() throws Exception {
        mockMvc.perform(post("/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"token":"fake-token","newPassword":"NewPassword123"}
                    """))
                .andExpect(status().is5xxServerError());
    }

    @Test
    void resetPasswordValidationRejectsShortPassword() throws Exception {
        mockMvc.perform(post("/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"token":"some-token","newPassword":"short"}
                    """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void resetTokenExpiresAndCannotBeUsed() throws Exception {
        Account account = createVerifiedAccount("expiredreset@example.com", "Password123");
        PasswordResetToken token = new PasswordResetToken();
        token.setAccount(account);
        token.setToken("expired-reset-token");
        token.setExpiresAt(Instant.now().minusSeconds(1));
        token.setUsed(false);
        token.setInvalidated(false);
        resetTokens.save(token);

        mockMvc.perform(post("/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"token":"expired-reset-token","newPassword":"NewPassword123"}
                    """))
                .andExpect(status().is5xxServerError());
        assertTrue(passwordEncoder.matches("Password123",
                accountRepository.findByEmail(account.getEmail()).orElseThrow().getPasswordHash()));
    }
}
