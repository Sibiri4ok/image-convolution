package app

import core.BatchProcessor
import filter.boxBlur
import imageprocessing.core.ConvolutionEngine
import imageprocessing.execution.ProcessingStrategy
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

class TestPipeline {
    @TempDir
    lateinit var tempDir: File

    private lateinit var testImage: BufferedImage
    private lateinit var testImageFile: File

    @BeforeEach
    fun setUp() {
        testImage = BufferedImage(20, 20, BufferedImage.TYPE_BYTE_GRAY)
        val raster = testImage.raster

        for (y in 0 until 20) {
            for (x in 0 until 20) {
                val value = ((x + y) % 256).toInt()
                raster.setSample(x, y, 0, value)
            }
        }

        testImageFile = File(tempDir, "test_image.png")
        ImageIO.write(testImage, "png", testImageFile)
    }

    @Test
    fun `test sequential pipeline processes single image`() {
        val inputDir = tempDir
        val kernel = boxBlur()
        val strategy = ProcessingStrategy.Sequential(1u)

        val outputDir = File(tempDir, "output")
        outputDir.mkdirs()

        val convolution = ConvolutionEngine(strategy)
        inputDir.listFiles { f -> Files.isRegularFile(f.toPath()) }?.forEach { file ->
            val img = ImageIO.read(file) ?: return@forEach
            val convolved = runBlocking { convolution.processImage(img, kernel) }
            val out = File(outputDir, file.name)
            ImageIO.write(convolved, "png", out)
        }

        val outputFile = File(outputDir, "test_image.png")
        assertTrue(outputFile.exists(), "Output file should be created")

        val outputImage = ImageIO.read(outputFile)
        assertNotNull(outputImage, "Output image should be readable")
        assertEquals(20, outputImage.width)
        assertEquals(20, outputImage.height)
        assertEquals(BufferedImage.TYPE_BYTE_GRAY, outputImage.type)
    }

    @Test
    fun `test async pipeline processes single image`() {
        val inputDir = tempDir
        val kernel = boxBlur()
        val strategy = ProcessingStrategy.ParallelRows(5)

        val outputDir = File(tempDir, "async_output")
        outputDir.mkdirs()

        val processor = BatchProcessor(strategy)
        processor.processAsync(inputDir, outputDir, kernel)

        val outputFile = File(outputDir, "test_image.png")
        assertTrue(outputFile.exists(), "Output file should be created")

        val outputImage = ImageIO.read(outputFile)
        assertNotNull(outputImage, "Output image should be readable")
        assertEquals(20, outputImage.width)
        assertEquals(20, outputImage.height)
        assertEquals(BufferedImage.TYPE_BYTE_GRAY, outputImage.type)
    }

    @Test
    fun `test pipeline with multiple images`() {
        val imageFiles = mutableListOf<File>()
        for (i in 1..3) {
            val image = BufferedImage(10, 10, BufferedImage.TYPE_BYTE_GRAY)
            val raster = image.raster

            for (y in 0 until 10) {
                for (x in 0 until 10) {
                    val value = ((x + y + i * 10) % 256).toInt()
                    raster.setSample(x, y, 0, value)
                }
            }

            val file = File(tempDir, "test_image_$i.png")
            ImageIO.write(image, "png", file)
            imageFiles.add(file)
        }

        val kernel = boxBlur()
        val strategy = ProcessingStrategy.ParallelColumns(5)

        val processor = BatchProcessor(strategy)
        val seqOutputDir = File(tempDir, "seq_output")
        processor.processDirectory(tempDir, seqOutputDir, kernel)

        val asyncOutputDir = File(tempDir, "async_output")
        processor.processAsync(tempDir, asyncOutputDir, kernel)

        for (i in 1..3) {
            val seqOutputFile = File(seqOutputDir, "test_image_$i.png")
            val asyncOutputFile = File(asyncOutputDir, "test_image_$i.png")

            assertTrue(seqOutputFile.exists(), "Sequential output file $i should be created")
            assertTrue(asyncOutputFile.exists(), "Async output file $i should be created")
        }
    }

    @Test
    fun `test pipeline handles empty directory`() {
        val emptyDir = File(tempDir, "empty")
        emptyDir.mkdirs()

        val kernel = boxBlur()
        val strategy = ProcessingStrategy.Sequential(1u)

        assertDoesNotThrow {
            val convolution = ConvolutionEngine(strategy)
            val outputDir = File(emptyDir, "output")
            if (!outputDir.exists()) outputDir.mkdirs()

            emptyDir.listFiles { f -> Files.isRegularFile(f.toPath()) }?.forEach { file ->
                val img = ImageIO.read(file) ?: return@forEach
                val convolved = runBlocking { convolution.processImage(img, kernel) }
                val out = File(outputDir, file.name)
                ImageIO.write(convolved, "png", out)
            }
        }

        val outputDir = File(emptyDir, "output")
        assertTrue(outputDir.exists(), "Output directory should be created")
        assertTrue(outputDir.listFiles()?.isEmpty() ?: true, "Output directory should be empty")
    }

    @Test
    fun `test pipeline with different convolution modes`() {
        val kernel = boxBlur()
        val strategies =
            listOf(
                ProcessingStrategy.Sequential(1u),
                ProcessingStrategy.ParallelRows(5),
                ProcessingStrategy.ParallelColumns(5),
                ProcessingStrategy.ParallelRectangles(5, 5),
            )

        strategies.forEach { strategy ->
            val outputDir = File(tempDir, "output_${strategy::class.simpleName}")
            outputDir.mkdirs()

            assertDoesNotThrow {
                val convolution = ConvolutionEngine(strategy)
                val outputDir = File(tempDir, "output_${strategy::class.simpleName}")
                if (!outputDir.exists()) outputDir.mkdirs()

                tempDir.listFiles { f -> Files.isRegularFile(f.toPath()) }?.forEach { file ->
                    val img = ImageIO.read(file) ?: return@forEach
                    val convolved = runBlocking { convolution.processImage(img, kernel) }
                    val out = File(outputDir, file.name)
                    ImageIO.write(convolved, "png", out)
                }
            }

            val outputFile = File(outputDir, "test_image.png")
            assertTrue(outputFile.exists(), "Output file should be created for mode ${strategy::class.simpleName}")
        }
    }

    @Test
    fun `test pipeline with different filters`() {
        val filters =
            listOf(
                boxBlur(),
                filter.gaussianBlur(),
                filter.edges(),
                filter.sharpen(),
            )

        val strategy = ProcessingStrategy.ParallelRows(5)

        filters.forEachIndexed { index, kernel ->
            val filterOutputDir = File(tempDir, "output_filter_$index")
            filterOutputDir.mkdirs()

            assertDoesNotThrow {
                val convolution = ConvolutionEngine(strategy)

                tempDir.listFiles { f -> Files.isRegularFile(f.toPath()) }?.forEach { file ->
                    val img = ImageIO.read(file) ?: return@forEach
                    val convolved = runBlocking { convolution.processImage(img, kernel) }
                    val out = File(filterOutputDir, file.name)
                    ImageIO.write(convolved, "png", out)
                }
            }

            val outputFile = File(filterOutputDir, "test_image.png")
            assertTrue(outputFile.exists(), "Output file should be created for filter $index")

            val outputImage = ImageIO.read(outputFile)
            assertNotNull(outputImage, "Output image should be readable for filter $index")
            assertEquals(20, outputImage.width)
            assertEquals(20, outputImage.height)
        }
    }

    @Test
    fun `test async pipeline with buffer`() {
        for (i in 1..5) {
            val image = BufferedImage(15, 15, BufferedImage.TYPE_BYTE_GRAY)
            val raster = image.raster

            for (y in 0 until 15) {
                for (x in 0 until 15) {
                    val value = ((x + y + i * 5) % 256).toInt()
                    raster.setSample(x, y, 0, value)
                }
            }

            val file = File(tempDir, "buffer_test_$i.png")
            ImageIO.write(image, "png", file)
        }

        val kernel = boxBlur()
        val strategy = ProcessingStrategy.ParallelRows(3)

        val processor = BatchProcessor(strategy)
        val asyncOutputDir = File(tempDir, "buffer_output")
        processor.processAsync(tempDir, asyncOutputDir, kernel)

        for (i in 1..5) {
            val outputFile = File(asyncOutputDir, "buffer_test_$i.png")
            assertTrue(outputFile.exists(), "Output file $i should be created")

            val outputImage = ImageIO.read(outputFile)
            assertNotNull(outputImage, "Output image $i should be readable")
            assertEquals(15, outputImage.width)
            assertEquals(15, outputImage.height)
            assertEquals(BufferedImage.TYPE_BYTE_GRAY, outputImage.type)
        }
    }

    @Test
    fun `test pipeline performance comparison`() {
        for (i in 1..3) {
            val image = BufferedImage(50, 50, BufferedImage.TYPE_BYTE_GRAY)
            val raster = image.raster

            for (y in 0 until 50) {
                for (x in 0 until 50) {
                    val value = ((x + y + i * 10) % 256).toInt()
                    raster.setSample(x, y, 0, value)
                }
            }

            val file = File(tempDir, "perf_test_$i.png")
            ImageIO.write(image, "png", file)
        }

        val kernel = boxBlur()
        val strategy = ProcessingStrategy.ParallelRows(5)

        val processor = BatchProcessor(strategy)
        val seqOutputDir = File(tempDir, "seq_perf_output")
        val seqStartTime = System.currentTimeMillis()
        processor.processDirectory(tempDir, seqOutputDir, kernel)
        val seqEndTime = System.currentTimeMillis()
        val seqTime = seqEndTime - seqStartTime

        val asyncOutputDir = File(tempDir, "async_perf_output")
        val asyncStartTime = System.currentTimeMillis()
        processor.processAsync(tempDir, asyncOutputDir, kernel)
        val asyncEndTime = System.currentTimeMillis()
        val asyncTime = asyncEndTime - asyncStartTime

        for (i in 1..3) {
            val seqFile = File(seqOutputDir, "perf_test_$i.png")
            val asyncFile = File(asyncOutputDir, "perf_test_$i.png")

            assertTrue(seqFile.exists(), "Sequential output file $i should be created")
            assertTrue(asyncFile.exists(), "Async output file $i should be created")

            val seqImage = ImageIO.read(seqFile)
            val asyncImage = ImageIO.read(asyncFile)

            assertEquals(seqImage.width, asyncImage.width, "Images should have same width")
            assertEquals(seqImage.height, asyncImage.height, "Images should have same height")
        }
    }
}
