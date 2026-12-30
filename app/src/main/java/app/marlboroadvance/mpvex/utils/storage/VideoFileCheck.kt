package app.marlboroadvance.mpvex.utils.storage

import java.io.RandomAccessFile

/**
 * Looks inside a video file for signs that part of it is missing. When it can't tell, the file
 * counts as complete.
 */
internal object VideoFileCheck {
  private const val KB = 1024L
  private const val MB = 1024L * KB

  /** A file may end this much too early and still count as complete: some muxers write a wrong size. */
  private const val SIZE_TOLERANCE = 64 * KB

  private const val HEAD_SIZE = 4096
  private const val SAMPLE_SIZE = 16 * 1024
  private const val SAMPLE_COUNT = 32
  private const val MIN_BLANK_SAMPLES = 2
  private const val MIN_SAMPLED_FILE = 8 * MB
  private const val SAMPLE_MARGIN = MB

  /** More than this many boxes means a fragmented file, whose index is at the start. */
  private const val MAX_MP4_BOXES = 64

  private const val EBML_ID = 0x1A45DFA3L
  private const val SEGMENT_ID = 0x18538067L

  private val MP4_FIRST_BOXES = setOf("ftyp", "styp", "moov", "mdat", "wide", "free", "skip", "pnot")

  /**
   * True if data is missing from [file]. With [sampleContent] parts of the file are also read to
   * find blank areas, which torrent apps leave where a piece hasn't arrived yet.
   */
  fun isMissingData(
    file: RandomAccessFile,
    sampleContent: Boolean,
  ): Boolean {
    val length = file.length()
    if (length == 0L) return true

    val head = ByteArray(minOf(HEAD_SIZE.toLong(), length).toInt())
    file.seek(0)
    file.readFully(head)
    // Every video format starts with a signature, so a blank start is a piece that hasn't arrived.
    if (head.all { it == 0.toByte() }) return true

    return isMatroskaCut(head, length) ||
      isMp4Cut(file, head, length) ||
      (sampleContent && hasBlankParts(file, length))
  }

  private fun isMatroskaCut(
    head: ByteArray,
    length: Long,
  ): Boolean {
    if (bigEndian(head, 0, 4) != EBML_ID) return false
    val header = readVint(head, 4) ?: return false
    val segment = 4L + header.width + header.value
    if (segment < 0 || segment + 12 > head.size) return false
    val at = segment.toInt()
    if (bigEndian(head, at, 4) != SEGMENT_ID) return false
    // An unknown size is allowed, for example in live recordings.
    val size = readVint(head, at + 4) ?: return false
    return at + 4L + size.width + size.value > length + SIZE_TOLERANCE
  }

  private class Vint(
    val width: Int,
    val value: Long,
  )

  /** Reads a Matroska size, or null if it is invalid, cut off or "unknown" (all ones). */
  private fun readVint(
    bytes: ByteArray,
    at: Int,
  ): Vint? {
    if (at >= bytes.size) return null
    val first = bytes[at].toInt() and 0xFF
    if (first == 0) return null
    val width = Integer.numberOfLeadingZeros(first) - 23
    if (at + width > bytes.size) return null
    val mask = (1L shl (7 * width)) - 1
    val value = bigEndian(bytes, at, width) and mask
    return if (value == mask) null else Vint(width, value)
  }

  private fun isMp4Cut(
    file: RandomAccessFile,
    head: ByteArray,
    length: Long,
  ): Boolean {
    if (head.size < 8 || boxType(head) !in MP4_FIRST_BOXES) return false

    val box = ByteArray(16)
    var position = 0L
    var hasIndex = false
    repeat(MAX_MP4_BOXES) {
      if (position + 8 > length) return !hasIndex
      val available = minOf(16L, length - position).toInt()
      file.seek(position)
      file.readFully(box, 0, available)

      // Blank where a box should start: a missing piece, or padding after the last box.
      if ((0 until 8).all { box[it] == 0.toByte() }) return !hasIndex
      val type = boxType(box)
      // Not a box: junk after the last one, or a file this can't judge.
      if (type.any { it !in ' '..'~' && it != '\u00A9' }) return false
      if (type == "moov") hasIndex = true

      val size =
        when (val short = bigEndian(box, 0, 4)) {
          0L -> length - position // up to the end of the file
          1L -> if (available == 16) bigEndian(box, 8, 8) else return false
          else -> short
        }
      if (size < 8) return false
      if (size > length - position + SIZE_TOLERANCE) return true
      position += size
    }
    return false
  }

  private fun boxType(bytes: ByteArray) = String(bytes, 4, 4, Charsets.ISO_8859_1)

  private fun hasBlankParts(
    file: RandomAccessFile,
    length: Long,
  ): Boolean {
    if (length < MIN_SAMPLED_FILE) return false
    // The ends are left out: that is where complete files have padding.
    val step = (length - 2 * SAMPLE_MARGIN - SAMPLE_SIZE) / (SAMPLE_COUNT - 1)
    val buffer = ByteArray(SAMPLE_SIZE)
    var blank = 0
    for (i in 0 until SAMPLE_COUNT) {
      // Aligned, so that a sample doesn't straddle two torrent blocks.
      val offset = (SAMPLE_MARGIN + i * step) / SAMPLE_SIZE * SAMPLE_SIZE
      if (isBlank(file, offset, buffer) && ++blank >= MIN_BLANK_SAMPLES) return true
    }
    return false
  }

  private fun isBlank(
    file: RandomAccessFile,
    offset: Long,
    buffer: ByteArray,
  ): Boolean {
    // Nearly every sample of a complete file is settled by the first few bytes.
    file.seek(offset)
    file.readFully(buffer, 0, HEAD_SIZE)
    if ((0 until HEAD_SIZE).any { buffer[it] != 0.toByte() }) return false
    file.readFully(buffer, HEAD_SIZE, SAMPLE_SIZE - HEAD_SIZE)
    return (HEAD_SIZE until SAMPLE_SIZE).all { buffer[it] == 0.toByte() }
  }

  private fun bigEndian(
    bytes: ByteArray,
    at: Int,
    count: Int,
  ): Long {
    if (at + count > bytes.size) return 0
    var value = 0L
    for (i in at until at + count) value = (value shl 8) or (bytes[i].toLong() and 0xFF)
    return value
  }
}
