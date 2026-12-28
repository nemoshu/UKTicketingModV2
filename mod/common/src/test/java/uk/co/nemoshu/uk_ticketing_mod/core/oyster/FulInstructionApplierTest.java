package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.CARD_1;
import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.TEN_AM;

class FulInstructionApplierTest {
    private final FulInstructionApplier applier = new FulInstructionApplier();

    @ParameterizedTest
    @CsvSource({"TOP_UP,", "TOP_UP,-1", "TOP_UP,0", "REFUND,", "REFUND,-1", "REFUND,0"})
    void invalidCreditLeavesCardUnchanged(FulInstructionType type, Long pence) {
        var card = FirmwareFixtures.card(CARD_1, 500);
        var instruction = credit(type, Optional.ofNullable(pence).map(Money::ofPence));

        var result = applier.apply(card, List.of(instruction), TEN_AM);

        assertEquals(List.of(new FulInstructionFailure(instruction, TEN_AM, FulInstructionFailureReason.INVALID_INSTRUCTION)),
                result.failures());
        assertEquals(card, result.cardState());
        assertEquals(List.of(), result.balanceMovements());
    }

    @ParameterizedTest
    @EnumSource(value = FulInstructionType.class, names = {"TOP_UP", "REFUND"})
    void creditsOnePennyOnce(FulInstructionType type) {
        var instruction = credit(type, Optional.of(Money.ofPence(1)));
        var card = FirmwareFixtures.card(CARD_1, 500);

        var result = applier.apply(card, List.of(instruction, instruction), TEN_AM);

        assertEquals(List.of(), result.failures());
        assertEquals(Money.ofPence(501), result.cardState().balance());
        assertEquals(Set.of(instruction.instructionId()), result.cardState().appliedFulInstructionIds());
        assertEquals(List.of(new BalanceMovement(Money.ofPence(1), "FUL_" + type)), result.balanceMovements());
    }

    private static FulInstruction credit(FulInstructionType type, Optional<Money> amount) {
        return new FulInstruction(new FulInstructionId("credit"), CARD_1, type, amount, Optional.empty(), TEN_AM);
    }
}
