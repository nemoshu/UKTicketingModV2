package uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity;

public enum ValidationDeviceForm {
    ENTRY_BARRIER("Entry barrier"),
    EXIT_BARRIER("Exit barrier"),
    STANDALONE_VALIDATOR("Standalone validator"),
    BUS_READER("Bus reader");

    private final String label;

    ValidationDeviceForm(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
