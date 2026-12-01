package uk.co.nemoshu.uk_ticketing_mod.web.auth;

public record PasswordCredential(
        String passwordHash,
        String passwordSalt,
        String passwordAlgorithm,
        int passwordIterations
) {
    public PasswordCredential {
        if (isBlank(passwordHash) || isBlank(passwordSalt) || isBlank(passwordAlgorithm)) {
            throw new IllegalArgumentException("password credential fields must not be blank");
        }
        if (passwordIterations <= 0) {
            throw new IllegalArgumentException("password iterations must be positive");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
