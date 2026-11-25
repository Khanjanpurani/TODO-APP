package org.todo.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.todo.pojos.Account;
import org.todo.pojos.PasswordResetToken;
import org.todo.repository.AccountRepository;
import org.todo.repository.PasswordResetTokenRepository;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

@Service
public class PasswordResetService {

    private final SecureRandom secureRandom = new SecureRandom();
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccountRepository accountRepository;

    public PasswordResetService(PasswordResetTokenRepository passwordResetTokenRepository, PasswordEncoder passwordEncoder, AccountRepository accountRepository) {
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.accountRepository = accountRepository;
    }

    public String generateResetToken() {
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);
    }

    public String createResetToken(Account account) {
        invalidatePreviousTokens(account);
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setToken(generateResetToken());
        resetToken.setAccount(account);
        resetToken.setExpiresAt(Instant.now().plusSeconds(15 * 60));
        resetToken.setUsed(false);
        resetToken.setInvalidated(false);
        passwordResetTokenRepository.save(resetToken);
        return resetToken.getToken();
    }


    public boolean isTokenValid(PasswordResetToken resetToken) {
        if (resetToken.isUsed() || resetToken.isInvalidated()) {
            return false;
        }

        return Instant.now().isBefore(resetToken.getExpiresAt());
    }
    @Transactional
    public void invalidatePreviousTokens(Account account) {
        List<PasswordResetToken> tokens = passwordResetTokenRepository.findByAccountAndUsedFalseAndInvalidatedFalse(account);

        for (PasswordResetToken token : tokens) {
            token.setInvalidated(true);
        }

        passwordResetTokenRepository.saveAll(tokens);
    }


    @Transactional
    public void resetPassword(String token, String newPassword) {
        PasswordResetToken resetToken =
                passwordResetTokenRepository.findByToken(token)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Invalid or expired reset token"));

        if (!isTokenValid(resetToken)) {
            throw new IllegalArgumentException(
                    "Invalid or expired reset token");
        }

        Account account = resetToken.getAccount();
        account.setPasswordHash(passwordEncoder.encode(newPassword));

        resetToken.setUsed(true);
        invalidatePreviousTokens(account);
        accountRepository.save(account);
        passwordResetTokenRepository.save(resetToken);
    }

}