package github.kaloyanov5.riglab.service;

import github.kaloyanov5.riglab.entity.Build;
import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.entity.ComponentType;
import github.kaloyanov5.riglab.exception.CompatibilityException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static github.kaloyanov5.riglab.TestParts.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CompatibilityServiceTest {

    private final CompatibilityService service = new CompatibilityService();
    private final Build build = compatibleBuild();

    private void assertCompatible() {
        assertThat(service.checkBuildCompatibility(build)).isEmpty();
    }

    private void assertOnlyError(String fragment) {
        assertThat(service.checkBuildCompatibility(build)).singleElement().asString().contains(fragment);
    }

    @Test
    void matchingPartsAreCompatible() {
        assertCompatible();
        assertThatCode(() -> service.validateBuildCompatibility(build)).doesNotThrowAnyException();
    }

    @Test
    void emptyBuildHasNoErrors() {
        assertThat(service.checkBuildCompatibility(new Build())).isEmpty();
    }

    @Test
    void savingAnIncompatibleBuildIsRefused() {
        build.setCpu(cpu("LGA1700", 105));
        assertThatThrownBy(() -> service.validateBuildCompatibility(build))
                .isInstanceOf(CompatibilityException.class);
    }

    @ParameterizedTest
    @EnumSource(ComponentType.class)
    void partInTheWrongSlotIsRejected(ComponentType slot) {
        Component wrong = part(slot == ComponentType.CPU ? ComponentType.GPU : ComponentType.CPU, 5);
        Build b = new Build();
        switch (slot) {
            case CPU -> b.setCpu(wrong);
            case GPU -> b.setGpu(wrong);
            case MOTHERBOARD -> b.setMotherboard(wrong);
            case PSU -> b.setPsu(wrong);
            case CASE -> b.setPcCase(wrong);
            case RAM -> b.setRamSticks(List.of(wrong));
            case STORAGE -> b.setStorageDevices(List.of(wrong));
            case COOLER -> b.setCoolers(List.of(wrong));
        }
        assertThat(service.checkBuildCompatibility(b)).anyMatch(e -> e.contains("is not a"));
    }

    @Test
    void cpuSocketMustMatchMotherboard() {
        build.setCpu(cpu("AM4", 105));
        assertOnlyError("does not match motherboard socket");
    }

    @Test
    void ramTypeMustMatchMotherboard() {
        build.setRamSticks(List.of(ram("DDR4")));
        assertOnlyError("is DDR4 but motherboard supports DDR5");
    }

    @Test
    void ramSticksMustFitTheSlots() {
        build.setRamSticks(List.of(ram("DDR5"), ram("DDR5")));
        assertCompatible();
        build.setRamSticks(List.of(ram("DDR5"), ram("DDR5"), ram("DDR5")));
        assertOnlyError("Too many RAM sticks (3)");
    }

    @Test
    void motherboardMustFitTheCase() {
        build.setPcCase(pcCase("Micro-ATX, Mini-ITX", 320));
        assertOnlyError("form factor (ATX) is not supported by case");
    }

    @Test
    void atxBoardDoesNotFitACaseListingOnlyMicroAtxOrEAtx() {
        build.setPcCase(pcCase("E-ATX, Micro-ATX", 320));
        assertOnlyError("form factor (ATX) is not supported by case");
    }

    @Test
    void gpuMustFitTheCase() {
        build.setPcCase(pcCase("ATX", 300));
        assertCompatible();
        build.setPcCase(pcCase("ATX", 299));
        assertOnlyError("exceeds case maximum GPU clearance");
    }

    @Test
    void coolerMustFitTheCase() {
        build.getPcCase().getCaseDetails().setMaxCoolerHeightMm(155);
        build.getCoolers().get(0).getCoolerDetails().setHeightMm(155);
        assertCompatible();
        build.getCoolers().get(0).getCoolerDetails().setHeightMm(165);
        assertOnlyError("is 165mm tall but the case allows up to 155mm");
        build.getCoolers().get(0).getCoolerDetails().setHeightMm(null); // liquid cooler
        assertCompatible();
    }

    @Test
    void savingNeedsADisplayOutput() {
        build.setGpu(null);
        build.getCpu().getCpuDetails().setIntegratedGraphics(false);
        assertThatThrownBy(() -> service.validateBuildCompatibility(build))
                .isInstanceOf(CompatibilityException.class)
                .hasMessageContaining("has no integrated graphics");
        build.getCpu().getCpuDetails().setIntegratedGraphics(true);
        assertThatCode(() -> service.validateBuildCompatibility(build)).doesNotThrowAnyException();
    }

    @Test
    void anUnfinishedBuildMayStillLackAGpu() {
        build.setGpu(null);
        build.getCpu().getCpuDetails().setIntegratedGraphics(false);
        assertCompatible();
    }

    @Test
    void m2DrivesMustFitTheSlots() {
        build.setStorageDevices(List.of(storage("NVMe", "M.2"), storage("NVMe", "M.2")));
        assertOnlyError("Too many M.2/NVMe drives (2)");
    }

    @Test
    void sataDrivesMustFitTheConnectors() {
        build.setStorageDevices(List.of(storage("NVMe", "M.2"), storage("HDD", "SATA")));
        assertCompatible();
        build.setStorageDevices(List.of(storage("SSD", "SATA"), storage("HDD", "SATA")));
        assertOnlyError("Too many SATA drives (2)");
    }

    @Test
    void coolerMustSupportTheCpuSocket() {
        build.setCoolers(List.of(cooler("AM4, LGA1700", 150)));
        assertOnlyError("does not support CPU socket AM5");
    }

    @Test
    void coolerMustHandleTheCpuHeat() {
        build.setCoolers(List.of(cooler("AM5", 105)));
        assertCompatible();
        build.setCoolers(List.of(cooler("AM5", 104)));
        assertOnlyError("supports up to 104W but CPU TDP is 105W");
    }

    @Test
    void psuMustCoverTheSystemPowerDraw() {
        build.getGpu().getGpuDetails().setRecommendedPsu(null);
        build.setPsu(psu(350));
        assertCompatible();
        build.setPsu(psu(349));
        assertOnlyError("insufficient for system power draw (350W)");
    }

    @Test
    void psuMustMeetTheGpuRecommendation() {
        build.setPsu(psu(600));
        assertCompatible();
        build.setPsu(psu(599));
        assertOnlyError("GPU recommends at least 600W PSU");
    }

    @Test
    void psuOwnWattageIsNotCountedAsPowerDraw() {
        assertThat(service.calculateTotalPowerConsumption(build)).isEqualTo(350);
    }

    @Test
    void partsWithoutDetailsAreSkipped() {
        Build b = new Build();
        b.setCpu(part(ComponentType.CPU, 105));
        b.setGpu(part(ComponentType.GPU, 200));
        b.setMotherboard(part(ComponentType.MOTHERBOARD, 30));
        b.setRamSticks(List.of(part(ComponentType.RAM, 5)));
        b.setPsu(part(ComponentType.PSU, 650));
        b.setPcCase(part(ComponentType.CASE, 0));
        b.setStorageDevices(List.of(part(ComponentType.STORAGE, 5)));
        b.setCoolers(List.of(part(ComponentType.COOLER, 5)));
        assertThat(service.checkBuildCompatibility(b)).isEmpty();
    }

    @Test
    void detailsWithEmptyFieldsAreSkipped() {
        build.getCpu().getCpuDetails().setSocket(null);
        build.getRamSticks().get(0).getRamDetails().setType(null);
        assertCompatible();
    }
}
