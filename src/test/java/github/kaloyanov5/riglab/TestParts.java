package github.kaloyanov5.riglab;

import github.kaloyanov5.riglab.entity.Build;
import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.entity.ComponentType;
import github.kaloyanov5.riglab.entity.component_details.*;

import java.util.List;

/** Unsaved parts for tests. {@link #compatibleBuild()} passes every rule; tests break one thing at a time. */
public final class TestParts {

    private TestParts() {}

    public static Component part(ComponentType type, int watts) {
        Component c = new Component();
        c.setName("Test " + type);
        c.setBrand("Test");
        c.setType(type);
        c.setPrice(100.0);
        c.setPowerConsumption(watts);
        return c;
    }

    public static Component cpu(String socket, int watts) {
        Component c = part(ComponentType.CPU, watts);
        CpuDetails d = new CpuDetails();
        d.setComponent(c);
        d.setSocket(socket);
        c.setCpuDetails(d);
        return c;
    }

    public static Component gpu(int lengthMm, int recommendedPsu, int watts) {
        Component c = part(ComponentType.GPU, watts);
        GpuDetails d = new GpuDetails();
        d.setComponent(c);
        d.setLengthMm(lengthMm);
        d.setRecommendedPsu(recommendedPsu);
        c.setGpuDetails(d);
        return c;
    }

    /** 2 RAM slots, 1 M.2 slot, 1 SATA port. */
    public static Component motherboard(String socket, String formFactor, String ramType) {
        Component c = part(ComponentType.MOTHERBOARD, 30);
        MotherboardDetails d = new MotherboardDetails();
        d.setComponent(c);
        d.setSocket(socket);
        d.setFormFactor(formFactor);
        d.setSupportedRamType(ramType);
        d.setRamSlots(2);
        d.setM2Slots(1);
        d.setSataConnectors(1);
        c.setMotherboardDetails(d);
        return c;
    }

    public static Component ram(String ramType) {
        Component c = part(ComponentType.RAM, 5);
        RamDetails d = new RamDetails();
        d.setComponent(c);
        d.setType(ramType);
        d.setCapacityGb(16);
        c.setRamDetails(d);
        return c;
    }

    public static Component psu(int wattage) {
        Component c = part(ComponentType.PSU, wattage);
        PsuDetails d = new PsuDetails();
        d.setComponent(c);
        d.setWattage(wattage);
        c.setPsuDetails(d);
        return c;
    }

    public static Component pcCase(String formFactors, int maxGpuLengthMm) {
        Component c = part(ComponentType.CASE, 0);
        CaseDetails d = new CaseDetails();
        d.setComponent(c);
        d.setSupportedFormFactor(formFactors);
        d.setMaxGpuLengthMm(maxGpuLengthMm);
        c.setCaseDetails(d);
        return c;
    }

    public static Component storage(String storageType, String interfaceType) {
        Component c = part(ComponentType.STORAGE, 5);
        StorageDetails d = new StorageDetails();
        d.setComponent(c);
        d.setStorageType(storageType);
        d.setInterfaceType(interfaceType);
        c.setStorageDetails(d);
        return c;
    }

    public static Component cooler(String sockets, int maxTdp) {
        Component c = part(ComponentType.COOLER, 5);
        CoolerDetails d = new CoolerDetails();
        d.setComponent(c);
        d.setCoolerType("Air");
        d.setSupportedSockets(sockets);
        d.setMaxTdp(maxTdp);
        c.setCoolerDetails(d);
        return c;
    }

    /** Draws exactly 350 W: CPU 105, GPU 200, board 30, RAM 5, storage 5, cooler 5. */
    public static Build compatibleBuild() {
        Build b = new Build();
        b.setName("Test build");
        b.setCpu(cpu("AM5", 105));
        b.setGpu(gpu(300, 600, 200));
        b.setMotherboard(motherboard("AM5", "ATX", "DDR5"));
        b.setRamSticks(List.of(ram("DDR5")));
        b.setPsu(psu(650));
        b.setPcCase(pcCase("ATX, Micro-ATX", 320));
        b.setStorageDevices(List.of(storage("NVMe", "M.2")));
        b.setCoolers(List.of(cooler("AM4, AM5", 150)));
        return b;
    }
}
