package github.kaloyanov5.riglab.service;

import github.kaloyanov5.riglab.dto.Message;
import github.kaloyanov5.riglab.entity.Build;
import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.entity.ComponentType;
import github.kaloyanov5.riglab.entity.component_details.*;
import github.kaloyanov5.riglab.exception.CompatibilityException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static github.kaloyanov5.riglab.dto.MessageCode.*;

@Service
public class CompatibilityService {

    public void validateBuildCompatibility(Build build) {
        List<Message> errors = checkCompleteBuild(build);
        if (!errors.isEmpty()) {
            throw new CompatibilityException(errors);
        }
    }

    /** Also reports what is only a problem once nothing more will be added. */
    public List<Message> checkCompleteBuild(Build build) {
        List<Message> errors = checkBuildCompatibility(build);
        validateDisplayOutput(build, errors);
        return errors;
    }

    public List<Message> checkBuildCompatibility(Build build) {
        List<Message> errors = new ArrayList<>();

        validateComponentTypes(build, errors);
        validateCpuMotherboardSocket(build, errors);
        validateRamCompatibility(build, errors);
        validateFormFactorCompatibility(build, errors);
        validateGpuClearance(build, errors);
        validateCoolerClearance(build, errors);
        validateStorageSlots(build, errors);
        validateCoolerSocketSupport(build, errors);
        validateCoolerTdp(build, errors);
        validatePowerRequirements(build, errors);

        return errors;
    }

    private void validateComponentTypes(Build build, List<Message> errors) {
        if (build.getCpu() != null && build.getCpu().getType() != ComponentType.CPU) {
            errors.add(Message.of(WRONG_PART_TYPE, "part", build.getCpu().getName(), "type", "CPU"));
        }
        if (build.getGpu() != null && build.getGpu().getType() != ComponentType.GPU) {
            errors.add(Message.of(WRONG_PART_TYPE, "part", build.getGpu().getName(), "type", "GPU"));
        }
        if (build.getMotherboard() != null && build.getMotherboard().getType() != ComponentType.MOTHERBOARD) {
            errors.add(Message.of(WRONG_PART_TYPE, "part", build.getMotherboard().getName(), "type", "MOTHERBOARD"));
        }
        if (build.getPsu() != null && build.getPsu().getType() != ComponentType.PSU) {
            errors.add(Message.of(WRONG_PART_TYPE, "part", build.getPsu().getName(), "type", "PSU"));
        }
        if (build.getPcCase() != null && build.getPcCase().getType() != ComponentType.CASE) {
            errors.add(Message.of(WRONG_PART_TYPE, "part", build.getPcCase().getName(), "type", "CASE"));
        }

        for (Component ram : build.getRamSticks()) {
            if (ram.getType() != ComponentType.RAM) {
                errors.add(Message.of(WRONG_PART_TYPE, "part", ram.getName(), "type", "RAM"));
            }
        }
        for (Component storage : build.getStorageDevices()) {
            if (storage.getType() != ComponentType.STORAGE) {
                errors.add(Message.of(WRONG_PART_TYPE, "part", storage.getName(), "type", "STORAGE"));
            }
        }
        for (Component cooler : build.getCoolers()) {
            if (cooler.getType() != ComponentType.COOLER) {
                errors.add(Message.of(WRONG_PART_TYPE, "part", cooler.getName(), "type", "COOLER"));
            }
        }
    }

    private void validateCpuMotherboardSocket(Build build, List<Message> errors) {
        if (build.getCpu() == null || build.getMotherboard() == null) return;

        CpuDetails cpuDetails = build.getCpu().getCpuDetails();
        MotherboardDetails mbDetails = build.getMotherboard().getMotherboardDetails();

        if (cpuDetails != null && mbDetails != null
                && cpuDetails.getSocket() != null && mbDetails.getSocket() != null) {
            if (!cpuDetails.getSocket().equalsIgnoreCase(mbDetails.getSocket())) {
                errors.add(Message.of(SOCKET_MISMATCH, "cpu", cpuDetails.getSocket(), "board", mbDetails.getSocket()));
            }
        }
    }

    private void validateRamCompatibility(Build build, List<Message> errors) {
        if (build.getMotherboard() == null || build.getRamSticks().isEmpty()) return;

        MotherboardDetails mbDetails = build.getMotherboard().getMotherboardDetails();
        if (mbDetails == null) return;

        if (mbDetails.getRamSlots() != null && build.getRamSticks().size() > mbDetails.getRamSlots()) {
            errors.add(Message.of(RAM_TOO_MANY, "count", build.getRamSticks().size(), "slots", mbDetails.getRamSlots()));
        }

        for (Component ram : build.getRamSticks()) {
            RamDetails ramDetails = ram.getRamDetails();
            if (ramDetails != null && ramDetails.getType() != null && mbDetails.getSupportedRamType() != null) {
                if (!ramDetails.getType().equalsIgnoreCase(mbDetails.getSupportedRamType())) {
                    errors.add(Message.of(RAM_TYPE_MISMATCH, "part", ram.getName(), "type", ramDetails.getType(), "supported", mbDetails.getSupportedRamType()));
                }
            }
        }
    }

    private void validateFormFactorCompatibility(Build build, List<Message> errors) {
        if (build.getMotherboard() == null || build.getPcCase() == null) return;

        MotherboardDetails mbDetails = build.getMotherboard().getMotherboardDetails();
        CaseDetails caseDetails = build.getPcCase().getCaseDetails();

        if (mbDetails != null && caseDetails != null) {
            String mbFormFactor = mbDetails.getFormFactor();
            String caseFormFactor = caseDetails.getSupportedFormFactor();

            if (mbFormFactor != null && caseFormFactor != null) {
                List<String> supported = Arrays.stream(caseFormFactor.split(","))
                        .map(String::trim)
                        .map(String::toUpperCase)
                        .toList();

                if (!supported.contains(mbFormFactor.trim().toUpperCase())) {
                    errors.add(Message.of(CASE_FORM_FACTOR, "board", mbFormFactor, "supported", caseFormFactor));
                }
            }
        }
    }

    private void validateGpuClearance(Build build, List<Message> errors) {
        if (build.getGpu() == null || build.getPcCase() == null) return;

        GpuDetails gpuDetails = build.getGpu().getGpuDetails();
        CaseDetails caseDetails = build.getPcCase().getCaseDetails();

        if (gpuDetails != null && caseDetails != null) {
            if (gpuDetails.getLengthMm() != null && caseDetails.getMaxGpuLengthMm() != null) {
                if (gpuDetails.getLengthMm() > caseDetails.getMaxGpuLengthMm()) {
                    errors.add(Message.of(GPU_TOO_LONG, "length", gpuDetails.getLengthMm(), "max", caseDetails.getMaxGpuLengthMm()));
                }
            }
        }
    }

    private void validateCoolerClearance(Build build, List<Message> errors) {
        if (build.getPcCase() == null || build.getPcCase().getCaseDetails() == null) return;
        Integer maxHeight = build.getPcCase().getCaseDetails().getMaxCoolerHeightMm();
        if (maxHeight == null) return;

        for (Component cooler : build.getCoolers()) {
            CoolerDetails details = cooler.getCoolerDetails();
            if (details != null && details.getHeightMm() != null && details.getHeightMm() > maxHeight) {
                errors.add(Message.of(COOLER_TOO_TALL, "part", cooler.getName(), "height", details.getHeightMm(), "max", maxHeight));
            }
        }
    }

    /**
     * Checked only for complete builds: while a build is being assembled, the GPU may simply not be chosen yet.
     */
    private void validateDisplayOutput(Build build, List<Message> errors) {
        if (build.getGpu() != null || build.getCpu() == null || build.getCpu().getCpuDetails() == null) return;
        if (Boolean.FALSE.equals(build.getCpu().getCpuDetails().getIntegratedGraphics())) {
            errors.add(Message.of(NO_DISPLAY_OUTPUT, "part", build.getCpu().getName()));
        }
    }

    private void validateStorageSlots(Build build, List<Message> errors) {
        if (build.getMotherboard() == null || build.getStorageDevices().isEmpty()) return;

        MotherboardDetails mbDetails = build.getMotherboard().getMotherboardDetails();
        if (mbDetails == null) return;

        int m2Used = 0;
        int sataUsed = 0;

        for (Component storage : build.getStorageDevices()) {
            StorageDetails sd = storage.getStorageDetails();
            if (sd != null && sd.getInterfaceType() != null) {
                String iface = sd.getInterfaceType().toUpperCase();
                if (iface.contains("M.2") || iface.contains("NVME") || iface.contains("PCIE")) {
                    m2Used++;
                } else if (iface.contains("SATA")) {
                    sataUsed++;
                }
            }
        }

        if (mbDetails.getM2Slots() != null && m2Used > mbDetails.getM2Slots()) {
            errors.add(Message.of(M2_TOO_MANY, "count", m2Used, "slots", mbDetails.getM2Slots()));
        }
        if (mbDetails.getSataConnectors() != null && sataUsed > mbDetails.getSataConnectors()) {
            errors.add(Message.of(SATA_TOO_MANY, "count", sataUsed, "slots", mbDetails.getSataConnectors()));
        }
    }

    private void validateCoolerSocketSupport(Build build, List<Message> errors) {
        if (build.getCpu() == null || build.getCoolers().isEmpty()) return;

        CpuDetails cpuDetails = build.getCpu().getCpuDetails();
        if (cpuDetails == null || cpuDetails.getSocket() == null) return;

        String cpuSocket = cpuDetails.getSocket().trim().toUpperCase();

        for (Component cooler : build.getCoolers()) {
            CoolerDetails coolerDetails = cooler.getCoolerDetails();
            if (coolerDetails != null && coolerDetails.getSupportedSockets() != null) {
                List<String> supportedSockets = Arrays.stream(coolerDetails.getSupportedSockets().split(","))
                        .map(String::trim)
                        .map(String::toUpperCase)
                        .toList();

                if (!supportedSockets.contains(cpuSocket)) {
                    errors.add(Message.of(COOLER_SOCKET, "part", cooler.getName(), "socket", cpuDetails.getSocket(), "supported", coolerDetails.getSupportedSockets()));
                }
            }
        }
    }

    /**
     * Cooler must be rated for at least the CPU's TDP (Component.powerConsumption used as proxy for TDP).
     */
    private void validateCoolerTdp(Build build, List<Message> errors) {
        if (build.getCpu() == null || build.getCoolers().isEmpty()) return;
        Integer cpuTdp = build.getCpu().getPowerConsumption();
        if (cpuTdp == null) return;

        for (Component cooler : build.getCoolers()) {
            CoolerDetails details = cooler.getCoolerDetails();
            if (details != null && details.getMaxTdp() != null) {
                if (details.getMaxTdp() < cpuTdp) {
                    errors.add(Message.of(COOLER_TOO_WEAK, "part", cooler.getName(), "max", details.getMaxTdp(), "tdp", cpuTdp));
                }
            }
        }
    }

    private void validatePowerRequirements(Build build, List<Message> errors) {
        int totalPower = calculateTotalPowerConsumption(build);

        if (build.getPsu() != null) {
            PsuDetails psuDetails = build.getPsu().getPsuDetails();
            if (psuDetails != null && psuDetails.getWattage() != null) {
                if (psuDetails.getWattage() < totalPower) {
                    errors.add(Message.of(PSU_TOO_WEAK, "wattage", psuDetails.getWattage(), "draw", totalPower, "advised", (int) (totalPower * 1.2)));
                }
            } else if (build.getPsu().getPowerConsumption() != null) {
                if (build.getPsu().getPowerConsumption() < totalPower) {
                    errors.add(Message.of(PSU_TOO_WEAK, "wattage", build.getPsu().getPowerConsumption(), "draw", totalPower, "advised", (int) (totalPower * 1.2)));
                }
            }
        }

        if (build.getGpu() != null) {
            GpuDetails gpuDetails = build.getGpu().getGpuDetails();
            if (gpuDetails != null && gpuDetails.getRecommendedPsu() != null && build.getPsu() != null) {
                PsuDetails psuDetails = build.getPsu().getPsuDetails();
                int psuWattage = (psuDetails != null && psuDetails.getWattage() != null)
                        ? psuDetails.getWattage()
                        : (build.getPsu().getPowerConsumption() != null ? build.getPsu().getPowerConsumption() : 0);

                if (psuWattage > 0 && psuWattage < gpuDetails.getRecommendedPsu()) {
                    errors.add(Message.of(PSU_BELOW_GPU_ADVICE, "advised", gpuDetails.getRecommendedPsu(), "wattage", psuWattage));
                }
            }
        }
    }

    public int calculateTotalPowerConsumption(Build build) {
        int total = 0;
        if (build.getCpu() != null && build.getCpu().getPowerConsumption() != null) {
            total += build.getCpu().getPowerConsumption();
        }
        if (build.getGpu() != null && build.getGpu().getPowerConsumption() != null) {
            total += build.getGpu().getPowerConsumption();
        }
        if (build.getMotherboard() != null && build.getMotherboard().getPowerConsumption() != null) {
            total += build.getMotherboard().getPowerConsumption();
        }
        for (Component ram : build.getRamSticks()) {
            if (ram.getPowerConsumption() != null) total += ram.getPowerConsumption();
        }
        for (Component storage : build.getStorageDevices()) {
            if (storage.getPowerConsumption() != null) total += storage.getPowerConsumption();
        }
        for (Component cooler : build.getCoolers()) {
            if (cooler.getPowerConsumption() != null) total += cooler.getPowerConsumption();
        }
        return total;
    }
}
