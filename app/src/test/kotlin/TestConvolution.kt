package imageprocessing

import core.ImageProcessor
import filter.boxBlur
import filter.gaussianBlur
import filter.id
import filter.motionBlur
import filter.sharpen
import imageprocessing.execution.ProcessingStrategy
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.awt.image.BufferedImage

class TestConvolution {
    @Test
    fun `test sequential convolution produces same result as parallel`() {
        val testImage = createTestImage(10, 10)
        val kernel = boxBlur()

        val sequentialProcessor = ImageProcessor(ProcessingStrategy.Sequential(1u))
        val parallelProcessor = ImageProcessor(ProcessingStrategy.ParallelRows(5))

        val sequentialResult = sequentialProcessor.process(testImage, kernel)
        val parallelResult = parallelProcessor.process(testImage, kernel)

        assertImagesEqual(sequentialResult, parallelResult, tolerance = 1)
    }

    @Test
    fun `test different parallel modes produce similar results`() {
        val testImage = createTestImage(20, 20)
        val kernel = gaussianBlur()

        val strategies =
            listOf(
                ProcessingStrategy.ParallelRows(5),
                ProcessingStrategy.ParallelColumns(5),
                ProcessingStrategy.ParallelRectangles(5, 5),
                ProcessingStrategy.ParallelRows(10),
                ProcessingStrategy.ParallelColumns(10),
            )

        val results =
            strategies.map { strategy ->
                val processor = ImageProcessor(strategy)
                processor.process(testImage, kernel)
            }

        val reference = results.first()
        results.drop(1).forEach { result ->
            assertImagesEqual(reference, result, tolerance = 1)
        }
    }

    @Test
    fun `test identity filter preserves image`() {
        val testImage = createTestImage(15, 15)
        val identityKernel = id()

        val processor = ImageProcessor(ProcessingStrategy.Sequential(1u))
        val result = processor.process(testImage, identityKernel)

        assertImagesEqual(testImage, result, tolerance = 1)
    }

    @Test
    fun `test convolution edge cases`() {
        val smallImage = createTestImage(3, 3)
        val kernel = boxBlur()
        val processor = ImageProcessor(ProcessingStrategy.Sequential(1u))

        val result = processor.process(smallImage, kernel)
        assertEquals(3, result.width)
        assertEquals(3, result.height)

        val squareImage = createTestImage(10, 10)
        val squareResult = processor.process(squareImage, kernel)
        assertEquals(10, squareResult.width)
        assertEquals(10, squareResult.height)
    }

    @Test
    fun `test convolution preserves image dimensions`() {
        val testImage = createTestImage(100, 50)
        val kernel = motionBlur()

        val processor = ImageProcessor(ProcessingStrategy.ParallelRows(10))
        val result = processor.process(testImage, kernel)

        assertEquals(100, result.width)
        assertEquals(50, result.height)
    }

    @Test
    fun `test different thread counts for parallel modes`() {
        val testImage = createTestImage(20, 20)
        val kernel = sharpen()

        val strategies =
            listOf(
                ProcessingStrategy.Sequential(1u),
                ProcessingStrategy.Sequential(3u),
                ProcessingStrategy.ParallelRows(1),
                ProcessingStrategy.ParallelRows(5),
                ProcessingStrategy.ParallelRows(20),
            )

        val results =
            strategies.map { strategy ->
                val processor = ImageProcessor(strategy)
                processor.process(testImage, kernel)
            }

        val reference = results.first()
        results.drop(1).forEach { result ->
            assertImagesEqual(reference, result, tolerance = 1)
        }
    }

    private fun createTestImage(
        width: Int,
        height: Int,
    ): BufferedImage {
        val image = BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY)
        val raster = image.raster

        for (y in 0 until height) {
            for (x in 0 until width) {
                val value = ((x + y) % 256).toInt()
                raster.setSample(x, y, 0, value)
            }
        }

        return image
    }

    private fun assertImagesEqual(
        img1: BufferedImage,
        img2: BufferedImage,
        tolerance: Int = 0,
    ) {
        assertEquals(img1.width, img2.width, "Images should have same width")
        assertEquals(img1.height, img2.height, "Images should have same height")

        val raster1 = img1.raster
        val raster2 = img2.raster

        for (y in 0 until img1.height) {
            for (x in 0 until img1.width) {
                val pixel1 = raster1.getSample(x, y, 0)
                val pixel2 = raster2.getSample(x, y, 0)
                val diff = kotlin.math.abs(pixel1 - pixel2)

                assertTrue(
                    diff <= tolerance,
                    "Pixel at ($x, $y) differs by $diff (tolerance: $tolerance). " +
                        "Expected: $pixel1, Actual: $pixel2",
                )
            }
        }
    }
}
