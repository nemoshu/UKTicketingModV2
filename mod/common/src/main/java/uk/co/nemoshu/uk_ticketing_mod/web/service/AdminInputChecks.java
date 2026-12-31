package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFormValues;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminRouteIdentifiers;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminSubmissionResult;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminValidationMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/** Check independent fields before any write. Only inspect parsed values when parsing succeeded. */
final class AdminInputChecks {
    private final AdminFormValues form;
    private final List<AdminValidationMessage> messages = new ArrayList<>();

    AdminInputChecks(AdminFormValues form, String... identifiers) {
        this.form = form;
        AdminRouteIdentifiers.checkForm(form, messages, identifiers);
    }

    void error(String field, String message) {
        messages.add(AdminValidationMessage.error(field, message, form.value(field)));
    }

    <T> Optional<T> required(String field, String label, Function<String, T> parse) {
        String value = form.value(field);
        if (value.isBlank()) {
            error(field, label + " is required.");
            return Optional.empty();
        }
        try {
            return Optional.of(parse.apply(value));
        } catch (IllegalArgumentException invalid) {
            error(field, invalid.getMessage());
            return Optional.empty();
        }
    }

    void check(String field, Consumer<String> validator) {
        try {
            validator.accept(form.value(field));
        } catch (IllegalArgumentException invalid) {
            error(field, invalid.getMessage());
        }
    }

    AdminSubmissionResult<AdminFormValues> result() {
        return messages.isEmpty() ? AdminSubmissionResult.accepted(form)
                : AdminSubmissionResult.rejected(messages, form);
    }
}
