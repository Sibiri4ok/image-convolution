package app

import core.BatchProcessor
import core.ImageProcessor
import filter.boxBlur
import filter.edges
import filter.gaussianBlur
import filter.id
import filter.motionBlur
import filter.sharpen
import imageprocessing.data.FilterKernel
import imageprocessing.execution.ProcessingStrategy
import kotlinx.cli.ArgParser
import kotlinx.cli.ArgType
import java.io.File

val filters =
    mapOf(
        "id" to id(),
        "boxBlur" to boxBlur(),
        "motionBlur" to motionBlur(),
        "gaussianBlur" to gaussianBlur(),
        "edges" to edges(),
        "sharpen" to sharpen(),
    )

fun main(args: Array<String>) {
    val parser = ArgParser("ImageFilterApp")
    val path by parser.argument(ArgType.String, description = "Path to file or directory")
    val filterName by parser.argument(ArgType.String, description = "Filter to apply")
    parser.parse(args)

    val filter =
        filters[filterName] ?: run {
            println("Unsupported filter: $filterName")
            println("Available filters: ${filters.keys.joinToString(", ")}")
            return
        }

    val projectDir = File(System.getProperty("rootProjectDir"))
    val file = if (File(path).isAbsolute) File(path) else File(projectDir, path)

    if (!file.exists()) {
        println("Path does not exist: $path")
        return
    }

    val strategy = ProcessingStrategy.ParallelRows(5)
    if (file.isFile) {
        processFile(file, strategy, filter, projectDir)
    } else if (file.isDirectory) {
        processDirectory(file, strategy, filter, projectDir)
    } else {
        println("Invalid path: $path is neither file nor directory")
    }
}

private fun processFile(
    file: File,
    strategy: ProcessingStrategy,
    filter: FilterKernel,
    projectDir: File,
) {
    val processor = ImageProcessor(strategy)
    val outputFile = File(projectDir, "output_image")
    processor.processFile(file.absolutePath, outputFile.absolutePath, filter)
}

private fun processDirectory(
    dir: File,
    strategy: ProcessingStrategy,
    filter: FilterKernel,
    projectDir: File,
) {
    val outputDir = File(projectDir, "output_images")
    val processor = BatchProcessor(strategy)
    processor.processAsync(dir, outputDir, filter)
}
