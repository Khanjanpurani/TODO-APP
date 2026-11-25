
package org.todo.pojos;

import jakarta.persistence.*;
import java.time.Instant;

    @Entity
    public class PasswordResetToken {

        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        private int id;

        @Column(unique = true, nullable = false)
        private String token;

        @ManyToOne(optional = false)
        @JoinColumn(name = "account_id", nullable = false)
        private Account account;

        @Column(nullable = false)
        private Instant expiresAt;

        private boolean used;

        private boolean invalidated;

        public PasswordResetToken() {
        }

        // Getters and setters
        public int getId() {
            return id;
        }

        public void setId(int id) {
            this.id = id;
        }

        public String getToken() {
            return token;
        }

        public void setToken(String token) {
            this.token = token;
        }

        public Account getAccount() {
            return account;
        }

        public void setAccount(Account account) {
            this.account = account;
        }

        public Instant getExpiresAt() {
            return expiresAt;
        }

        public void setExpiresAt(Instant expiresAt) {
            this.expiresAt = expiresAt;
        }

        public boolean isUsed() {
            return used;
        }

        public void setUsed(boolean used) {
            this.used = used;
        }

        public boolean isInvalidated() {
            return invalidated;
        }

        public void setInvalidated(boolean invalidated) {
            this.invalidated = invalidated;
        }
    }


