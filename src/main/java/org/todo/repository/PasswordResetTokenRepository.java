package org.todo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.todo.pojos.Account;
import org.todo.pojos.PasswordResetToken;

import java.util.List;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken,Integer> {


    Optional<PasswordResetToken> findByToken(String token);

    List<PasswordResetToken> findByAccountAndUsedFalseAndInvalidatedFalse(Account account);
}
