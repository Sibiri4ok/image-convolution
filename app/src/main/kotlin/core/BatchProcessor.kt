package core

import imageprocessing.data.FilterKernel
import imageprocessing.execution.ProcessingStrategy
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

class BatchProcessor(
    private val strategy: ProcessingStrategy,
) {
    private val processor = ImageProcessor(strategy)

    fun processDirectory(
        inputDir: File,
        outputDir: File,
        kernel: FilterKernel,
    ) {
        if (!outputDir.exists()) outputDir.mkdirs()

        inputDir.listFiles { f -> Files.isRegularFile(f.toPath()) }?.forEach { file ->
            try {
                val image = ImageIO.read(file) ?: return@forEach
                val result = processor.process(image, kernel)
                val outputFile = File(outputDir, file.name)
                ImageIO.write(result, "png", outputFile)
            } catch (e: Exception) {
                println("Failed to process ${file.name}: ${e.message}")
            }
        }
    }

    fun processAsync(
        inputDir: File,
        outputDir: File,
        kernel: FilterKernel,
    ) {
        if (!outputDir.exists()) outputDir.mkdirs()

        val files = inputDir.listFiles { f -> Files.isRegularFile(f.toPath()) } ?: return
        runBlocking {
            val jobs =
                files.map { file ->
                    async {
                        try {
                            val image = ImageIO.read(file) ?: return@async
                            val result = processor.process(image, kernel)
                            val outputFile = File(outputDir, file.name)
                            ImageIO.write(result, "png", outputFile)
                        } catch (e: Exception) {
                            println("Failed to process ${file.name}: ${e.message}")
                        }
                    }
                }
            jobs.forEach { it.await() }
        }
    }
}
