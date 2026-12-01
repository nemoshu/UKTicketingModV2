package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

final class PomOptionPresentation {
    private static final int BUTTON_LABEL_LENGTH = 18;

    private PomOptionPresentation() {
    }

    static String selectionKey(String action, String id) {
        return action + ":" + id;
    }

    static String buttonLabel(String label, boolean awaitingConfirmation) {
        String prefix = awaitingConfirmation ? "Confirm: " : "";
        return prefix + abbreviate(label, BUTTON_LABEL_LENGTH - prefix.length());
    }

    static String tooltip(String label, String details) {
        String safeLabel = label == null ? "" : label;
        return details == null || details.isBlank() ? safeLabel : safeLabel + "\n" + details;
    }

    static String confirmationMessage(String action) {
        return switch (action) {
            case "travelcard" -> "Select again to load this Travelcard.";
            case "concession" -> "Select again to apply this concession.";
            default -> "Select again to confirm this option.";
        };
    }

    private static String abbreviate(String value, int length) {
        if (value == null || length <= 0) {
            return "";
        }
        if (value.length() <= length) {
            return value;
        }
        if (length <= 3) {
            return value.substring(0, length);
        }
        return value.substring(0, length - 3) + "...";
    }
}
