package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ValidationFrontEndPresentationTest {
    @Test
    void railAndTramShowOnlyTheReturnedDisplayInformation() {
        assertEquals("Enter £10.00", ValidationFrontEndPresentation.text(
                new ValidationResult(0, Optional.of("Enter £10.00")), DeviceClass.ENTRY_BARRIER));
        assertEquals("Seek assistance 21\nCard Already Used", ValidationFrontEndPresentation.text(
                new ValidationResult(21, Optional.of("Seek assistance 21\nCard Already Used")),
                DeviceClass.EXIT_BARRIER));
    }

    @Test
    void busKeepsItsResultCodePresentation() {
        assertEquals("Result 0: OK", ValidationFrontEndPresentation.text(
                new ValidationResult(0, Optional.of("OK")), DeviceClass.BUS_READER));
        Optional<String> unsupportedText = new OysterResultCodeMapper().displayText(75);
        assertEquals(Optional.of("CARD UNSUP"), unsupportedText);
        assertEquals("Result 75: CARD UNSUP", ValidationFrontEndPresentation.text(
                new ValidationResult(75, unsupportedText), DeviceClass.BUS_READER));
    }
}
