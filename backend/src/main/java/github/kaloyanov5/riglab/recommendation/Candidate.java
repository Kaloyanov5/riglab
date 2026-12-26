package github.kaloyanov5.riglab.recommendation;

import github.kaloyanov5.riglab.dto.BuildRequest;
import github.kaloyanov5.riglab.entity.Build;
import github.kaloyanov5.riglab.entity.Component;

import java.util.List;
import java.util.stream.Stream;

/** A complete build. The memory is always two of the same stick. The graphics card may be missing. */
record Candidate(Component cpu, Component gpu, Component board, Component ram, Component storage,
                 Component psu, Component pcCase, Component cooler) {

    /** Whole cents, so sums stay exact. */
    static int price(Component part) {
        return part == null ? 0 : (int) Math.round(part.getPrice() * 100);
    }

    int cents() {
        return Stream.of(gpu, board, ram, ram, storage, psu, pcCase, cooler).mapToInt(Candidate::price).sum() + price(cpu);
    }

    int ramGb() {
        return 2 * ram.getRamDetails().getCapacityGb();
    }

    Build toBuild() {
        Build build = new Build();
        build.setCpu(cpu);
        build.setGpu(gpu);
        build.setMotherboard(board);
        build.setRamSticks(List.of(ram, ram));
        build.setStorageDevices(List.of(storage));
        build.setPsu(psu);
        build.setPcCase(pcCase);
        build.setCoolers(List.of(cooler));
        return build;
    }

    BuildRequest toRequest() {
        return new BuildRequest(null, cpu.getId(), gpu == null ? null : gpu.getId(), board.getId(),
                List.of(ram.getId(), ram.getId()), psu.getId(), pcCase.getId(),
                List.of(storage.getId()), List.of(cooler.getId()));
    }
}
