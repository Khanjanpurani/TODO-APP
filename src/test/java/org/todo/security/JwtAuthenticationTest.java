package org.todo.security;

import org.junit.jupiter.api.Test;
import org.todo.IntegrationTestBase;
import org.todo.pojos.Account;

import static org.junit.jupiter.api.Assertions.*;

class JwtAuthenticationTest extends IntegrationTestBase {

    @Test
    void generatedJwtContainsAccountIdAndIsValid() {
        Account account = createVerifiedAccount("jwt@example.com", "Password123");
        String jwt = jwtService.generateToken(String.valueOf(account.getId()));

        assertTrue(jwtService.isTokenValid(jwt));
        assertEquals(String.valueOf(account.getId()), jwtService.extractAccountId(jwt));
    }

    @Test
    void tamperedJwtIsInvalid() {
        Account account = createVerifiedAccount("tampered@example.com", "Password123");
        String jwt = jwtService.generateToken(String.valueOf(account.getId()));
        String tampered = jwt.substring(0, jwt.length() - 2) + "xx";

        assertFalse(jwtService.isTokenValid(tampered));
    }

    @Test
    void randomStringIsNotValidJwt() {
        assertFalse(jwtService.isTokenValid("not.a.valid.jwt"));
    }
}
