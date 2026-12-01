package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.util.List;
import java.util.Optional;

public record AdminSubmissionResult<T>(
        boolean accepted,
        Optional<T> value,
        List<AdminValidationMessage> messages,
        AdminFormValues preservedFormValues
) {
    public AdminSubmissionResult {
        value = value == null ? Optional.empty() : value;
        messages = List.copyOf(messages == null ? List.of() : messages);
        preservedFormValues = preservedFormValues == null ? AdminFormValues.empty() : preservedFormValues;
        if (accepted && value.isEmpty()) {
            throw new IllegalArgumentException("accepted admin submission result must include a value");
        }
    }

    public static <T> AdminSubmissionResult<T> accepted(T value) {
        return new AdminSubmissionResult<>(true, Optional.of(value), List.of(), AdminFormValues.empty());
    }

    public static <T> AdminSubmissionResult<T> rejected(
            List<AdminValidationMessage> messages,
            AdminFormValues preservedFormValues
    ) {
        return new AdminSubmissionResult<>(false, Optional.empty(), messages, preservedFormValues);
    }
}
