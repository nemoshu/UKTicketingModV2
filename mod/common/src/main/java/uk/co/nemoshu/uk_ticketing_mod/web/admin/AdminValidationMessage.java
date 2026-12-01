package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.util.Optional;

public record AdminValidationMessage(
        String path,
        AdminValidationSeverity severity,
        String message,
        Optional<String> submittedValue
) {
    public AdminValidationMessage {
        if (path == null || path.isBlank()) {
            path = "form";
        } else {
            path = path.trim();
        }
        if (severity == null) {
            severity = AdminValidationSeverity.ERROR;
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("validation message must not be blank");
        }
        submittedValue = submittedValue == null ? Optional.empty() : submittedValue;
    }

    public static AdminValidationMessage error(String path, String message) {
        return new AdminValidationMessage(path, AdminValidationSeverity.ERROR, message, Optional.empty());
    }

    public static AdminValidationMessage error(String path, String message, String submittedValue) {
        return new AdminValidationMessage(path, AdminValidationSeverity.ERROR, message, Optional.ofNullable(submittedValue));
    }
}
