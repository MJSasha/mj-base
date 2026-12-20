package dev.mjbase.foundation;

/** The timing and tone of the skeleton pulse for Compose and Android Views. */
public final class MjSkeletonMotion {
    public static final int PERIOD_MS = 2200;
    public static final float STANDARD_ALPHA = .08f;
    public static final float HIGHLIGHT_ALPHA = .05f;

    private MjSkeletonMotion() {}

    /** Maps the fraction of a full pulse to a smooth rest, peak, and return to rest. */
    public static float intensity(float fraction) {
        return (float) ((1 - Math.cos(2 * Math.PI * fraction)) / 2);
    }
}
