package github.kaloyanov5.riglab.recommendation;

import java.util.List;

/** Every number the advisor decides by, in one place. */
public final class BuildRules {

    private BuildRules() {}

    /**
     * What the parts around the processor and graphics card must offer.
     *
     * @param ramGb       total memory, always as two sticks, because one stick halves its speed
     * @param storageGb   SSD size; a hard disk alone is too slow for Windows
     * @param nvme        whether the SSD must be of the faster kind
     * @param psuHeadroom power supply watts per watt of draw
     * @param entryBoard  whether a board of the cheapest kind will do
     */
    record Needs(int ramGb, int storageGb, boolean nvme, double psuHeadroom, boolean entryBoard) {}

    /**
     * What the processor and graphics card cost together, in euro. The dearer they are, the better the
     * parts around them. This follows the pair and not the budget, so a bigger budget only adds choices.
     */
    static final int MIDDLE_PAIR = 650;
    static final int HIGH_PAIR = 1000;

    /** The least that works well around a pair of this price. */
    static Needs minimum(Use use, double pairPrice) {
        boolean middle = pairPrice >= MIDDLE_PAIR, high = pairPrice >= HIGH_PAIR;
        return switch (use) {
            case GAMING -> new Needs(high ? 32 : 16, middle ? 1000 : 500, middle, 1.2, !middle);
            case STREAMING -> new Needs(high ? 32 : 16, 1000, middle, 1.2, !middle);
            case EDITING -> new Needs(32, 1000, true, 1.2, !middle);
            case OFFICE -> new Needs(16, 500, false, 1.2, true);
        };
    }

    /** What the balanced build sets money aside for before choosing the processor and graphics card. */
    static Needs comfort(Use use, double pairPrice) {
        return switch (use) {
            case GAMING, STREAMING -> new Needs(32, pairPrice >= HIGH_PAIR ? 2000 : 1000, true, 1.5, pairPrice < MIDDLE_PAIR);
            case EDITING -> new Needs(64, 2000, true, 1.5, false);
            case OFFICE -> new Needs(16, 1000, true, 1.5, true);
        };
    }

    /** The best value build is the cheapest one that reaches this share of the highest score. */
    static final double VALUE_SHARE = 0.80;

    /** Scores this close count as equal, and the cheaper build wins. The estimates are no more exact than that. */
    static final double SAME_SCORE = 0.98;

    /** The balanced build is left out if its extras would cost more than this part of the highest score. */
    static final double BALANCED_SHARE = 0.60;

    /** Coolers must handle this many times the processor's rated power, since short bursts go above it. */
    static final double COOLER_HEADROOM = 1.2;

    /** Entry-level boards have weak power circuits, so they only go with processors up to this many watts. */
    static final int ENTRY_BOARD_MAX_WATTS = 65;
    static final List<String> ENTRY_CHIPSETS = List.of("A520", "A620", "H610", "H810");

    /**
     * Graphics cards of these makers stay in the catalog but are not recommended. This is a choice, not a
     * measurement: Intel's are newer to the market, and their drivers have a shorter record than the others'.
     */
    static final List<String> NOT_RECOMMENDED_GPU_BRANDS = List.of("Intel");

    /** With a cheaper processor than this share of the card's price, the card would soon outlive it. */
    static final double MIN_CPU_TO_GPU_PRICE = 0.12;

    /** Processor score after which office work feels no faster. */
    static final double OFFICE_CPU_ENOUGH = 12_000;
    /** Processor score that leaves enough room to play and stream at once, and its weight next to FPS. */
    static final double STREAMING_CPU_ENOUGH = 20_000;
    static final double STREAMING_CPU_WEIGHT = 0.25;
    /** Scores of about the fastest parts for editing. The processor renders, the card handles effects and preview. */
    static final double EDITING_CPU_TOP = 42_000;
    static final double EDITING_GPU_TOP = 30_000;
    static final double EDITING_CPU_WEIGHT = 0.6;

    /** A suggested swap must raise the score, and the average FPS, at least this many times to be worth the trouble. */
    static final double WORTH_SWAPPING = 1.03;
    /** A part that replaces one that does not fit may cost this many times more, before a slower one is offered instead. */
    static final double FIX_PRICE_LIMIT = 1.25;
    static final int MAX_SUGGESTIONS = 3;

    /** A game below this share of the target is mentioned as a drawback. */
    static final double FAR_FROM_TARGET = 0.75;

    /** FPS shown when no games were picked: one light, one middling and one heavy game. */
    static final List<String> SAMPLE_GAMES = List.of("cs2", "forza-horizon-5", "cyberpunk-2077");
}
