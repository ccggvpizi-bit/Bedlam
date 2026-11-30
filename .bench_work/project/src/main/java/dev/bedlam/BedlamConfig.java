package dev.bedlam;

/** Пока константы. Позже можно вынести в json-конфиг. */
public final class BedlamConfig {
    private BedlamConfig() {}

    /** Пауза между ивентами (после окончания предыдущего). */
    public static final int MIN_COOLDOWN_TICKS = 8 * 60 * 20;
    public static final int MAX_COOLDOWN_TICKS = 15 * 60 * 20;

    /** Пауза после запуска мира/сервера до первого ивента. */
    public static final int FIRST_COOLDOWN_TICKS = 3 * 60 * 20;
}
