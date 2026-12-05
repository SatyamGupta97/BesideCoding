package com.example.besideCoding.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordServiceTest {

    private final PasswordService passwords = new PasswordService();

    @Test
    void hashedPasswordsVerifyAndDoNotNeedUpgrade() {
        String hash = passwords.hash("secret123");
        assertThat(hash).isNotEqualTo("secret123");
        assertThat(passwords.matches("secret123", hash)).isTrue();
        assertThat(passwords.matches("wrong", hash)).isFalse();
        assertThat(passwords.needsUpgrade(hash)).isFalse();
    }

    @Test
    void legacyPlainTextPasswordsVerifyOnceAndAreFlaggedForUpgrade() {
        assertThat(passwords.matches("legacy", "legacy")).isTrue();
        assertThat(passwords.matches("other", "legacy")).isFalse();
        assertThat(passwords.needsUpgrade("legacy")).isTrue();
    }

    @Test
    void accountsWithoutAPasswordNeverMatch() {
        assertThat(passwords.matches("anything", null)).isFalse();
        assertThat(passwords.matches("", "")).isFalse();
    }
}
