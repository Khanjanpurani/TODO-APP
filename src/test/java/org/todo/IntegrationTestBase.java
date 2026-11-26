package org.todo;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.mail.javamail.JavaMailSender;
import org.todo.pojos.Account;
import org.todo.repository.*;
import org.todo.service.JwtService;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:todo-tests;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.mail.host=localhost",
        "spring.mail.port=25"
})
@AutoConfigureMockMvc
public abstract class IntegrationTestBase {
    @Autowired protected MockMvc mockMvc;
    @Autowired protected ObjectMapper objectMapper;
    @Autowired protected AccountRepository accountRepository;
    @Autowired protected NoteRepository noteRepository;
    @Autowired protected AttachmentRepository attachmentRepository;
    @Autowired protected VerificationTokenRepository verificationTokenRepository;
    @Autowired protected PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired protected PasswordEncoder passwordEncoder;
    @Autowired protected JwtService jwtService;

    @MockitoBean protected JavaMailSender mailSender;

    @BeforeEach
    void cleanDatabase() {
        attachmentRepository.deleteAll();
        noteRepository.deleteAll();
        passwordResetTokenRepository.deleteAll();
        verificationTokenRepository.deleteAll();
        accountRepository.deleteAll();
    }

    protected Account createVerifiedAccount(String email, String password) {
        Account account = new Account();
        account.setName("Test User");
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(password));
        account.setEmailVerified(true);
        return accountRepository.save(account);
    }

    protected String tokenFor(Account account) {
        return jwtService.generateToken(String.valueOf(account.getId()));
    }

    protected String authHeader(Account account) {
        return "Bearer " + tokenFor(account);
    }
}
