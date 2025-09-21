package core

import imageprocessing.core.ConvolutionEngine
import imageprocessing.data.FilterKernel
import imageprocessing.execution.ProcessingStrategy
import kotlinx.coroutines.runBlocking
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

class ImageProcessor(
    private val strategy: ProcessingStrategy,
) {
    private val convolutionEngine = ConvolutionEngine(strategy)

    fun process(
        image: BufferedImage,
        kernel: FilterKernel,
    ): BufferedImage = runBlocking { convolutionEngine.processImage(image, kernel) }

    fun processFile(
        inputFile: String,
        outputFile: String,
        kernel: FilterKernel,
    ) {
        val image = ImageIO.read(java.io.File(inputFile)) ?: error("Cannot load image: $inputFile")
        val result = process(image, kernel)
        ImageIO.write(result, "png", java.io.File(outputFile))
    }
}
