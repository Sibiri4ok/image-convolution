import core.BatchProcessor
import core.ImageProcessor
import filter.boxBlur
import imageprocessing.execution.ProcessingStrategy
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.sqrt

data class Result(
    val mode: String,
    val imageSize: String,
    val timeMs: Long,
    val type: String,
)

data class BenchmarkResult(
    val mode: String,
    val imageSize: String,
    val meanMs: Double,
    val stdDevMs: Double,
    val type: String,
)

fun calculateMean(values: List<Long>): Double = values.average()

fun calculateStdDev(values: List<Long>): Double {
    val mean = calculateMean(values)
    val variance = values.map { (it - mean) * (it - mean) }.average()
    return sqrt(variance)
}

fun runMultipleMeasurements(
    iterations: Int,
    warmupIterations: Int = 2,
    measurement: () -> Unit,
): List<Long> {
    repeat(warmupIterations) { measurement() }
    return (1..iterations).map {
        val startTime = System.currentTimeMillis()
        measurement()
        val endTime = System.currentTimeMillis()
        endTime - startTime
    }
}

fun main() {
    val projectDir = File(System.getProperty("rootProjectDir") ?: ".")
    val results = mutableListOf<BenchmarkResult>()

    val testImages =
        listOf(
            "app/src/main/images/cat.bmp" to "1024x1536",
            "app/src/main/images/caml.bmp" to "1536x1024",
        )

    val strategies =
        listOf(
            "Sequential" to ProcessingStrategy.Sequential(1u),
            "ParallelChannels" to ProcessingStrategy.ParallelChannels(3u),
            "ParallelColumns1" to ProcessingStrategy.ParallelColumns(1),
            "ParallelRows1" to ProcessingStrategy.ParallelRows(1),
            "ParallelColumns5" to ProcessingStrategy.ParallelColumns(5),
            "ParallelRows5" to ProcessingStrategy.ParallelRows(5),
            "ParallelColumns100" to ProcessingStrategy.ParallelColumns(100),
            "ParallelRows100" to ProcessingStrategy.ParallelRows(100),
            "ParallelRectangles5x5" to ProcessingStrategy.ParallelRectangles(5, 5),
            "ParallelRectangles50x50" to ProcessingStrategy.ParallelRectangles(50, 50),
        )

    val kernel = boxBlur()
    val iterations = 5

    for ((imagePath, size) in testImages) {
        val imageFile = File(projectDir, imagePath)
        if (!imageFile.exists()) continue

        val image = ImageIO.read(imageFile) ?: continue

        for ((strategyName, strategy) in strategies) {
            val processor = ImageProcessor(strategy)

            val measurements =
                runMultipleMeasurements(iterations) {
                    processor.process(image, kernel)
                }

            val meanMs = calculateMean(measurements)
            val stdDevMs = calculateStdDev(measurements)

            results.add(BenchmarkResult(strategyName, size, meanMs, stdDevMs, "convolution"))
        }
    }

    val pipelineDir = File(projectDir, "app/src/main/images")
    if (pipelineDir.exists()) {
        for ((strategyName, strategy) in strategies.take(3)) {
            val processor = BatchProcessor(strategy)
            val outputDir = File(projectDir, "output_images")
            if (!outputDir.exists()) outputDir.mkdirs()

            val seqMeasurements =
                runMultipleMeasurements(iterations) {
                    processor.processDirectory(pipelineDir, outputDir, kernel)
                }
            val seqMeanMs = calculateMean(seqMeasurements)
            val seqStdDevMs = calculateStdDev(seqMeasurements)
            results.add(BenchmarkResult(strategyName, "pipeline", seqMeanMs, seqStdDevMs, "seq_pipeline"))

            val asyncMeasurements =
                runMultipleMeasurements(iterations) {
                    processor.processAsync(pipelineDir, outputDir, kernel)
                }
            val asyncMeanMs = calculateMean(asyncMeasurements)
            val asyncStdDevMs = calculateStdDev(asyncMeasurements)
            results.add(BenchmarkResult(strategyName, "pipeline", asyncMeanMs, asyncStdDevMs, "async_pipeline"))
        }
    }

    val resultsFile = File(projectDir, "benchmark_results.csv")
    resultsFile.writeText("mode,image_size,mean_ms,std_dev_ms,type\n")
    results.forEach { result ->
        resultsFile.appendText(
            "${result.mode},${result.imageSize},${String.format(
                "%.1f",
                result.meanMs,
            )},${String.format("%.1f", result.stdDevMs)},${result.type}\n",
        )
    }
}
