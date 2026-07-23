package dev.pookie.config;

/**
 * User-configurable settings, serialized to {@code config/pookie/settings.json}.
 *
 * <p>Plain mutable fields with sensible defaults so Gson can (de)serialize
 * directly and missing fields fall back to the defaults set here. Colors are
 * stored as {@code 0xRRGGBB} ints with a separate {@code 0..255} alpha field
 * — the alpha multiplies into render-time pulse/fade alphas.
 */
public class PookieSettings {

	/** Master toggle. When off: no protection, no keybind handling, no glows. */
	public boolean modEnabled = true;

	/** Protect tamed mobs owned by a pookie. */
	public boolean petProtection = true;

	/** Require a confirmation step for {@code /pookie clear} and {@code clear online}. */
	public boolean confirmationMessages = true;

	/**
	 * If on, every pookie's name in incoming chat is prefixed with a pink
	 * {@code ☮} so they're easy to spot.
	 */
	public boolean pookieNamePrefix = false;

	/** Angular tolerance (degrees) for the look-at keybind's crosshair pick. */
	public double lookAtToleranceDegrees = 5.0;

	/** Ticks the keybind must be held before an add commits. 0 = instant. */
	public int holdToAddTicks = 0;

	/** Preview glow color while holding to add. Default: a friendly green. */
	public int aboutToAddColor = 0x55FF55;

	/** Opacity (0..255) for the add-preview/commit glow. */
	public int aboutToAddAlpha = 0xFF;

	/** Ticks the keybind must be held before a remove commits. 0 = instant. */
	public int holdToRemoveTicks = 0;

	/** Preview glow color while holding to remove. Default: red. */
	public int aboutToRemoveColor = 0xFF5555;

	/** Opacity (0..255) for the remove-preview/commit glow. */
	public int aboutToRemoveAlpha = 0xFF;

	/** Duration (ticks) of the on-commit feedback flash. Short by design. */
	public int feedbackFlashTicks = 4;

	/** Last-seen cache retention window, in days. Entries older than this are pruned. */
	public int lastSeenWindowDays = 7;

	/** @return the last-seen retention window expressed in milliseconds. */
	public long lastSeenWindowMillis() {
		return Math.max(0L, (long) lastSeenWindowDays) * 24L * 60L * 60L * 1000L;
	}
}
