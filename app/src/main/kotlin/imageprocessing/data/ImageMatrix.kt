package imageprocessing.data

import java.awt.image.BufferedImage

interface ReadableMatrix<out T> {
    val width: Int
    val height: Int

    operator fun get(
        x: Int,
        y: Int,
    ): T

    fun unsafeGet(
        x: Int,
        y: Int,
    ): T = get(x, y)

    fun forEachIndexed(action: (x: Int, y: Int, value: T) -> Unit)
}

interface WritableMatrix<in T> {
    val width: Int
    val height: Int

    operator fun set(
        x: Int,
        y: Int,
        value: T,
    )

    fun unsafeSet(
        x: Int,
        y: Int,
        value: T,
    ) = set(x, y, value)
}

interface Matrix<T> :
    ReadableMatrix<T>,
    WritableMatrix<T>

class ImageMatrixAdapter(
    val bufferedImage: BufferedImage,
) : Matrix<Int> {
    override val width: Int = bufferedImage.width
    override val height: Int = bufferedImage.height

    override operator fun get(
        x: Int,
        y: Int,
    ): Int =
        if (bufferedImage.type == BufferedImage.TYPE_BYTE_GRAY) {
            val raster = bufferedImage.raster
            raster.getSample(x, y, 0)
        } else {
            val rgb = bufferedImage.getRGB(x, y)
            rgb and 0xFF
        }

    override operator fun set(
        x: Int,
        y: Int,
        value: Int,
    ) {
        val clampedValue = value.coerceIn(0, 255)

        if (bufferedImage.type == BufferedImage.TYPE_BYTE_GRAY) {
            val raster = bufferedImage.raster
            raster.setSample(x, y, 0, clampedValue)
        } else {
            val grayRgb = (0xFF shl 24) or (clampedValue shl 16) or (clampedValue shl 8) or clampedValue
            bufferedImage.setRGB(x, y, grayRgb)
        }
    }

    override fun forEachIndexed(action: (Int, Int, Int) -> Unit) {
        for (y in 0 until height) {
            for (x in 0 until width) {
                action(x, y, get(x, y))
            }
        }
    }
}
