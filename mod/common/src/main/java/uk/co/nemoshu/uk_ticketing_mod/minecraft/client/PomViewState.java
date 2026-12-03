package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import java.util.Optional;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomView;

final class PomViewState {
    private PomView view;
    private String status = "";
    private boolean statusSuccess = true;

    PomViewState(PomView view) {
        this.view = view;
    }

    PomView view() {
        return view;
    }

    String status() {
        return status;
    }

    boolean statusSuccess() {
        return statusSuccess;
    }

    void navigate(PomView destination) {
        view = destination;
        showStatus(true, "");
    }

    void applyResult(boolean success, String message, Optional<PomView> destination) {
        showStatus(success, message);
        destination.ifPresent(value -> view = value);
    }

    void showStatus(boolean success, String message) {
        status = message == null ? "" : message;
        statusSuccess = success;
    }
}
