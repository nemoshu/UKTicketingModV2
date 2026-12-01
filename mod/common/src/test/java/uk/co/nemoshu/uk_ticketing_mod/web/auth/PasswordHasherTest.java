package uk.co.nemoshu.uk_ticketing_mod.web.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PasswordHasherTest {
    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void hashesAndVerifiesPassword() {
        PasswordCredential credential = hasher.hash("correct horse battery staple");

        assertTrue(hasher.verify("correct horse battery staple", credential));
        assertFalse(hasher.verify("wrong horse battery staple", credential));
    }

    @Test
    void hashesUseDifferentSalts() {
        PasswordCredential first = hasher.hash("correct horse battery staple");
        PasswordCredential second = hasher.hash("correct horse battery staple");

        assertNotEquals(first.passwordSalt(), second.passwordSalt());
        assertNotEquals(first.passwordHash(), second.passwordHash());
    }

    @Test
    void rejectsShortPasswords() {
        assertThrows(IllegalArgumentException.class, () -> hasher.hash("short"));
    }
}
