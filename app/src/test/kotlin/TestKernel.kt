package imageprocessing

import filter.boxBlur
import filter.edges
import filter.gaussianBlur
import filter.id
import filter.motionBlur
import filter.sharpen
import imageprocessing.data.FilterKernel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TestKernel {
    @Test
    fun `test kernel creation and access`() {
        val kernel = FilterKernel(3)

        assertEquals(3, kernel.width)
        assertEquals(3, kernel.height)

        kernel[1, 1] = 1.0f
        assertEquals(1.0f, kernel[1, 1])

        assertThrows(IllegalArgumentException::class.java) {
            kernel[3, 1] = 1.0f
        }

        assertThrows(IllegalArgumentException::class.java) {
            kernel[1, 3] = 1.0f
        }
    }

    @Test
    fun `test kernel from array`() {
        val matrix =
            arrayOf(
                floatArrayOf(1.0f, 2.0f, 3.0f),
                floatArrayOf(4.0f, 5.0f, 6.0f),
                floatArrayOf(7.0f, 8.0f, 9.0f),
            )

        val kernel = FilterKernel(matrix)

        assertEquals(3, kernel.width)
        assertEquals(3, kernel.height)
        assertEquals(1.0f, kernel[0, 0])
        assertEquals(5.0f, kernel[1, 1])
        assertEquals(9.0f, kernel[2, 2])
    }

    @Test
    fun `test kernel validation`() {
        assertThrows(IllegalArgumentException::class.java) {
            FilterKernel(4)
        }

        val nonSquareMatrix =
            arrayOf(
                floatArrayOf(1.0f, 2.0f),
                floatArrayOf(3.0f, 4.0f),
                floatArrayOf(5.0f, 6.0f),
            )

        assertThrows(IllegalArgumentException::class.java) {
            FilterKernel(nonSquareMatrix)
        }
    }

    @Test
    fun `test kernel multiplication`() {
        val kernel = FilterKernel(3)
        kernel[1, 1] = 2.0f

        val multiplied = kernel * 3.0f

        assertEquals(6.0f, multiplied[1, 1])
        assertEquals(0.0f, multiplied[0, 0])
    }

    @Test
    fun `test kernel forEachIndexed`() {
        val kernel = FilterKernel(3)
        kernel[1, 1] = 5.0f

        var count = 0
        var foundValue = false

        kernel.forEachIndexed { x, y, value ->
            count++
            if (x == 1 && y == 1 && value == 5.0f) {
                foundValue = true
            }
        }

        assertEquals(9, count)
        assertTrue(foundValue)
    }

    @Test
    fun `test predefined kernels`() {
        val identity = id()
        assertEquals(3, identity.width)
        assertEquals(3, identity.height)
        assertEquals(1.0f, identity[1, 1])

        val boxBlur9 = boxBlur()
        assertEquals(9, boxBlur9.width)
        assertEquals(9, boxBlur9.height)

        var sum = 0.0f
        boxBlur9.forEachIndexed { _, _, value -> sum += value }
        assertTrue(kotlin.math.abs(sum - 1.0f) < 0.01f, "Box blur should be normalized, sum was $sum")

        val gaussian = gaussianBlur()
        assertEquals(5, gaussian.width)
        assertEquals(5, gaussian.height)

        assertEquals(gaussian[0, 0], gaussian[4, 4])
        assertEquals(gaussian[0, 1], gaussian[4, 3])
        assertEquals(gaussian[1, 0], gaussian[3, 4])
    }

    @Test
    fun `test edge detection kernel`() {
        val edgeKernel = edges()
        assertEquals(3, edgeKernel.width)
        assertEquals(3, edgeKernel.height)

        var hasNegative = false
        edgeKernel.forEachIndexed { _, _, value ->
            if (value < 0) hasNegative = true
        }
        assertTrue(hasNegative, "Edge detection kernel should have negative values")
    }

    @Test
    fun `test sharpen kernel`() {
        val sharpen = sharpen()
        assertEquals(3, sharpen.width)
        assertEquals(3, sharpen.height)

        val centerValue = sharpen[1, 1]
        assertTrue(centerValue > 1.0f, "Sharpen kernel center should be > 1.0, was $centerValue")
    }

    @Test
    fun `test motion blur kernel`() {
        val motionBlur = motionBlur()
        assertEquals(9, motionBlur.width)
        assertEquals(9, motionBlur.height)

        var sum = 0.0f
        motionBlur.forEachIndexed { _, _, value -> sum += value }
        assertTrue(kotlin.math.abs(sum - 1.0f) < 0.01f, "Motion blur should be normalized, sum was $sum")
    }
}
