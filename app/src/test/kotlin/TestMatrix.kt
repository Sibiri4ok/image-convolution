package imageprocessing

import imageprocessing.data.ImageMatrixAdapter
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.awt.image.BufferedImage

class TestMatrix {
    @Test
    fun `test GrayMatrixAdapter basic functionality`() {
        val image = BufferedImage(10, 10, BufferedImage.TYPE_BYTE_GRAY)
        val matrix = ImageMatrixAdapter(image)

        assertEquals(10, matrix.width)
        assertEquals(10, matrix.height)

        matrix[5, 5] = 128
        assertEquals(128, matrix[5, 5])

        assertThrows(ArrayIndexOutOfBoundsException::class.java) {
            matrix[10, 5] = 100
        }

        assertThrows(ArrayIndexOutOfBoundsException::class.java) {
            matrix[5, 10] = 100
        }
    }

    @Test
    fun `test GrayMatrixAdapter value clamping`() {
        val image = BufferedImage(5, 5, BufferedImage.TYPE_BYTE_GRAY)
        val matrix = ImageMatrixAdapter(image)

        matrix[0, 0] = -10
        assertEquals(0, matrix[0, 0])

        matrix[1, 1] = 300
        assertEquals(255, matrix[1, 1])

        matrix[2, 2] = 128
        assertEquals(128, matrix[2, 2])
    }

    @Test
    fun `test GrayMatrixAdapter forEachIndexed`() {
        val image = BufferedImage(3, 3, BufferedImage.TYPE_BYTE_GRAY)
        val matrix = ImageMatrixAdapter(image)

        for (y in 0 until 3) {
            for (x in 0 until 3) {
                matrix[x, y] = x + y
            }
        }

        var count = 0
        matrix.forEachIndexed { x, y, value ->
            assertEquals(x + y, value)
            count++
        }

        assertEquals(9, count)
    }

    @Test
    fun `test GrayMatrixAdapter with different image types`() {
        val grayImage = BufferedImage(5, 5, BufferedImage.TYPE_BYTE_GRAY)
        val grayMatrix = ImageMatrixAdapter(grayImage)
        grayMatrix[2, 2] = 100
        assertEquals(100, grayMatrix[2, 2])

        val rgbImage = BufferedImage(5, 5, BufferedImage.TYPE_INT_RGB)
        val rgbMatrix = ImageMatrixAdapter(rgbImage)
        rgbMatrix[2, 2] = 150
        assertEquals(150, rgbMatrix[2, 2])
    }

    @Test
    fun `test Matrix interface compliance`() {
        val image = BufferedImage(4, 4, BufferedImage.TYPE_BYTE_GRAY)
        val matrix = ImageMatrixAdapter(image)

        assertTrue(matrix is imageprocessing.data.Matrix<Int>)
        assertTrue(matrix is imageprocessing.data.ReadableMatrix<Int>)
        assertTrue(matrix is imageprocessing.data.WritableMatrix<Int>)

        matrix[1, 1] = 200
        assertEquals(200, matrix[1, 1])

        matrix.unsafeSet(2, 2, 100)
        assertEquals(100, matrix.unsafeGet(2, 2))
    }

    @Test
    fun `test matrix bounds checking`() {
        val image = BufferedImage(3, 3, BufferedImage.TYPE_BYTE_GRAY)
        val matrix = ImageMatrixAdapter(image)

        assertDoesNotThrow { matrix[0, 0] = 50 }
        assertDoesNotThrow { matrix[2, 2] = 50 }

        assertThrows(ArrayIndexOutOfBoundsException::class.java) {
            matrix[-1, 0] = 50
        }

        assertThrows(ArrayIndexOutOfBoundsException::class.java) {
            matrix[0, -1] = 50
        }

        assertThrows(ArrayIndexOutOfBoundsException::class.java) {
            matrix[3, 0] = 50
        }

        assertThrows(ArrayIndexOutOfBoundsException::class.java) {
            matrix[0, 3] = 50
        }
    }

    @Test
    fun `test matrix performance with large image`() {
        val image = BufferedImage(100, 100, BufferedImage.TYPE_BYTE_GRAY)
        val matrix = ImageMatrixAdapter(image)

        val startTime = System.currentTimeMillis()

        for (y in 0 until 100) {
            for (x in 0 until 100) {
                matrix[x, y] = (x + y) % 256
            }
        }

        var sum = 0
        matrix.forEachIndexed { x, y, value ->
            sum += value
        }

        val endTime = System.currentTimeMillis()
        val duration = endTime - startTime

        assertTrue(duration < 1000, "Matrix operations took too long: ${duration}ms")

        val expectedSum =
            (0 until 100).sumOf { y ->
                (0 until 100).sumOf { x -> (x + y) % 256 }
            }
        assertEquals(expectedSum, sum)
    }
}
