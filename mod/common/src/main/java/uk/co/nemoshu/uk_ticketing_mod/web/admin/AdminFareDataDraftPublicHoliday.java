package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.time.LocalDate;

public record AdminFareDataDraftPublicHoliday(LocalDate date) {
    public AdminFareDataDraftPublicHoliday {
        if (date == null) {
            throw new IllegalArgumentException("draft public holiday date must be present");
        }
    }

    public String dateText() {
        return date.toString();
    }
}
