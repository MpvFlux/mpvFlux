package app.marlboroadvance.mpvex.utils.media

import android.content.Context
import android.media.MediaCodecInfo.CodecProfileLevel
import android.os.Build
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The modern and older video codecs this app can decode, merged from two sources: what
 * FFmpeg was built with ([DecoderListRepository]) and what the phone's chip offers
 * ([DeviceDecoders]).
 *
 * The tables here only give codecs a name and a category. A codec appears only when mpv
 * reports a decoder for it.
 */
object CodecCatalog {

  enum class Category { VideoModern, VideoOlder }

  enum class Status {
    /** mpv can use the phone's decoder for every profile in [Codec.profiles]. */
    Hardware,

    /** mpv can use the phone's decoder, but not for every profile. */
    HardwareSomeProfiles,

    /** Decoded by FFmpeg on the processor. */
    Software,

    /** Only a hardware wrapper is built in, and the phone has no decoder for it. */
    Unavailable,
  }

  @Immutable
  data class ProfileSupport(val bitDepth: Int, val hardware: Boolean)

  @Immutable
  data class Codec(
    /** FFmpeg codec name; unique, so usable as a list key. */
    val id: String,
    val name: String,
    val category: Category,
    val status: Status,
    /** All FFmpeg decoders for this codec, in mpv's order. */
    val decoders: List<DecoderEntry>,
    /** Android hardware decoders mpv could use; empty when it has no way to use them. */
    val hardwareDecoders: List<String>,
    val profiles: List<ProfileSupport>,
    /** Limits of the first matching hardware decoder, which is the one FFmpeg picks. */
    val maxResolution: String?,
    val maxFps: Int?,
  ) {
    /** FFmpeg decoders that work without the phone's chip. */
    val softwareDecoders: List<DecoderEntry>
      // FFmpeg's own "av1" decoder only drives hardware; software AV1 needs libdav1d.
      get() = decoders.filter { !it.driver.endsWith(WRAPPER_SUFFIX) && it.driver != "av1" }

    /** FFmpeg has a decoder that can drive the phone's chip. */
    val canUseHardware: Boolean
      get() = decoders.any { it.driver.endsWith(WRAPPER_SUFFIX) }
  }

  private class Known(val name: String, val category: Category)

  private class Profile(val bitDepth: Int, val id: Int)

  private class Hardware(val mime: String, val profiles: List<Profile> = emptyList())

  /** Plain-text version for "Copy report", handy for bug reports. */
  fun asText(codecs: List<Codec>): String =
    buildString {
      appendLine("MpvFlux codec support")
      appendLine("${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
      codecs.groupBy { it.category }.forEach { (category, inCategory) ->
        appendLine()
        appendLine("[${category.name}]")
        inCategory.forEach { codec ->
          val details = listOfNotNull(
            codec.status.name,
            codec.maxResolution?.let { r -> codec.maxFps?.let { "$r@$it" } ?: r },
            codec.profiles.takeIf { it.isNotEmpty() }
              ?.joinToString(" ") { "${it.bitDepth}-bit=${if (it.hardware) "HW" else "SW"}" },
          ).joinToString(" · ")
          appendLine("${codec.name} (${codec.id}): $details")
          appendLine("  ffmpeg: ${codec.decoders.joinToString { it.driver }}")
          if (codec.hardwareDecoders.isNotEmpty()) {
            appendLine("  android: ${codec.hardwareDecoders.joinToString()}")
          }
        }
      }
    }.trimEnd()

  /** Null when mpv's decoder list can't be read. */
  suspend fun load(context: Context): List<Codec>? {
    val entries = DecoderListRepository.load(context) ?: return null
    return withContext(Dispatchers.Default) { build(entries) }
  }

  private fun build(entries: List<DecoderEntry>): List<Codec> =
    entries
      .filter { it.codec in KNOWN }
      .groupBy { it.codec }
      .map { (id, decoders) -> codec(id, KNOWN.getValue(id), decoders) }
      .sortedWith(compareBy<Codec> { it.category }.thenBy { it.name.lowercase() })

  private fun codec(id: String, known: Known, decoders: List<DecoderEntry>): Codec {
    val codec = Codec(
      id = id,
      name = known.name,
      category = known.category,
      status = Status.Unavailable,
      decoders = decoders,
      hardwareDecoders = emptyList(),
      profiles = emptyList(),
      maxResolution = null,
      maxFps = null,
    )
    val hardware = HARDWARE_BY_CODEC[id]?.takeIf { codec.canUseHardware }
    val infos = hardware?.let { DeviceDecoders.hardwareFor(it.mime) }.orEmpty()

    val profiles = if (hardware == null || infos.isEmpty()) {
      emptyList()
    } else {
      val levels = infos.map { DeviceDecoders.profileLevels(it, hardware.mime) }
      hardware.profiles.map { profile ->
        ProfileSupport(profile.bitDepth, hardware = levels.any { profile.id in it })
      }
    }

    val caps = hardware?.let { h -> infos.firstOrNull()?.let { DeviceDecoders.videoCapabilities(it, h.mime) } }
    val size = caps?.let { DeviceDecoders.largestSize(it) }

    val status = when {
      infos.isNotEmpty() && profiles.all { it.hardware } -> Status.Hardware
      infos.isNotEmpty() -> Status.HardwareSomeProfiles
      codec.softwareDecoders.isNotEmpty() -> Status.Software
      else -> Status.Unavailable
    }

    return codec.copy(
      status = status,
      hardwareDecoders = infos.map { it.name },
      profiles = profiles,
      maxResolution = size?.label,
      maxFps = caps?.let { c -> size?.let { DeviceDecoders.achievableFps(c, it) } },
    )
  }

  private const val WRAPPER_SUFFIX = "_mediacodec"

  private val HARDWARE_BY_CODEC = mapOf(
    "h264" to Hardware(
      "video/avc",
      listOf(
        Profile(8, CodecProfileLevel.AVCProfileHigh),
        Profile(10, CodecProfileLevel.AVCProfileHigh10),
      ),
    ),
    "hevc" to Hardware(
      "video/hevc",
      listOf(
        Profile(8, CodecProfileLevel.HEVCProfileMain),
        Profile(10, CodecProfileLevel.HEVCProfileMain10),
      ),
    ),
    "vp9" to Hardware(
      "video/x-vnd.on2.vp9",
      listOf(
        Profile(8, CodecProfileLevel.VP9Profile0),
        Profile(10, CodecProfileLevel.VP9Profile2),
      ),
    ),
    "av1" to Hardware(
      "video/av01",
      listOf(
        Profile(8, CodecProfileLevel.AV1ProfileMain8),
        Profile(10, CodecProfileLevel.AV1ProfileMain10),
      ),
    ),
    "vp8" to Hardware("video/x-vnd.on2.vp8"),
    "mpeg2video" to Hardware("video/mpeg2"),
    "mpeg4" to Hardware("video/mp4v-es"),
  )

  private val KNOWN: Map<String, Known> = buildMap {
    fun add(category: Category, vararg codecs: Pair<String, String>) {
      codecs.forEach { (id, name) -> put(id, Known(name, category)) }
    }

    add(
      Category.VideoModern,
      "h264" to "H.264 (AVC)",
      "hevc" to "HEVC (H.265)",
      "av1" to "AV1",
      "vp9" to "VP9",
      "vvc" to "VVC (H.266)",
    )
    add(
      Category.VideoOlder,
      "vp8" to "VP8",
      "vp6" to "VP6",
      "vp6a" to "VP6 with alpha",
      "vp6f" to "VP6 (Flash)",
      "mpeg1video" to "MPEG-1",
      "mpeg2video" to "MPEG-2",
      "mpeg4" to "MPEG-4 Part 2",
      "msmpeg4v1" to "Microsoft MPEG-4 v1",
      "msmpeg4v2" to "Microsoft MPEG-4 v2",
      "msmpeg4v3" to "DivX 3",
      "h261" to "H.261",
      "h263" to "H.263",
      "h263i" to "Intel H.263",
      "h263p" to "H.263+",
      "flv1" to "Sorenson Spark (FLV)",
      "theora" to "Theora",
      "wmv1" to "Windows Media Video 7",
      "wmv2" to "Windows Media Video 8",
      "wmv3" to "Windows Media Video 9",
      "vc1" to "VC-1",
      "rv10" to "RealVideo 1",
      "rv20" to "RealVideo 2",
      "rv30" to "RealVideo 3",
      "rv40" to "RealVideo 4",
      "svq1" to "Sorenson Video 1",
      "svq3" to "Sorenson Video 3",
      "cinepak" to "Cinepak",
      "indeo2" to "Indeo 2",
      "indeo3" to "Indeo 3",
      "indeo4" to "Indeo 4",
      "indeo5" to "Indeo 5",
      "cavs" to "AVS",
      "dirac" to "Dirac",
    )
  }
}
