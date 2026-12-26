package github.kaloyanov5.riglab.recommendation;

public enum Use {
    GAMING, STREAMING, EDITING, OFFICE;

    /** Only these are scored by FPS, so only these use the resolution, the games and the target. */
    public boolean playsGames() {
        return this == GAMING || this == STREAMING;
    }
}
