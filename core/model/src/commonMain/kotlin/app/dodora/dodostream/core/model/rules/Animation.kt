package app.dodora.dodostream.core.model.rules

/** What a device says about itself that matters for moving pictures. */
data class DeviceFacts(
    val sdk: Int,
    val isLowRamDevice: Boolean,
    /** What the system reports, which is less than the size on the box. */
    val totalMemoryBytes: Long,
    /** The animator duration scale of the system; 0 while animations are off. */
    val animatorScale: Float,
    val isPowerSaving: Boolean,
)

/**
 * Whether the poster under focus may move here, so that weak devices never stutter for it: Android 9 has the fast system
 * decoder, and the system must not call the device weak, have animations off or save power.
 */
fun canAnimatePosters(facts: DeviceFacts): Boolean =
    facts.sdk >= FAST_DECODER_SDK &&
        !facts.isLowRamDevice &&
        facts.totalMemoryBytes >= LEAST_MEMORY_BYTES &&
        facts.animatorScale != 0f &&
        !facts.isPowerSaving

private const val FAST_DECODER_SDK = 28

// Start value: leaves out devices sold with 1.5 GB and keeps those sold with 2 GB, which report less than that.
private const val LEAST_MEMORY_BYTES = 1_750_000_000L
