package imageprocessing.core

import imageprocessing.data.FilterKernel
import imageprocessing.data.ImageMatrixAdapter
import imageprocessing.data.ReadableMatrix
import imageprocessing.data.WritableMatrix
import imageprocessing.execution.ProcessingStrategy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.awt.image.BufferedImage
import kotlin.math.min
import kotlin.math.roundToInt

class ConvolutionEngine(
    private val strategy: ProcessingStrategy,
) {
    private val dispatcher: CoroutineDispatcher =
        if (strategy.threadCount == 0u) Dispatchers.Default else Dispatchers.Default.limitedParallelism(strategy.threadCount.toInt())

    suspend fun processImage(
        input: BufferedImage,
        kernel: FilterKernel,
    ): BufferedImage =
        coroutineScope {
            val grayImage = convertToGrayscale(input)
            val inputMatrix = ImageMatrixAdapter(grayImage)
            val outputMatrix = ImageMatrixAdapter(BufferedImage(grayImage.width, grayImage.height, BufferedImage.TYPE_BYTE_GRAY))
            val transform = { x: Float -> x.roundToInt().coerceIn(0, 255) }

            when (strategy) {
                is ProcessingStrategy.Sequential -> {
                    processSequential(inputMatrix, kernel, outputMatrix, transform)
                }
                is ProcessingStrategy.ParallelChannels -> {
                    processChannels(inputMatrix, kernel, outputMatrix, transform, strategy)
                }
                is ProcessingStrategy.ParallelRows ->
                    processRows(inputMatrix, kernel, outputMatrix, transform, strategy)
                is ProcessingStrategy.ParallelColumns ->
                    processColumns(inputMatrix, kernel, outputMatrix, transform, strategy)
                is ProcessingStrategy.ParallelRectangles ->
                    processRectangles(inputMatrix, kernel, outputMatrix, transform, strategy)
            }
            outputMatrix.bufferedImage
        }

    private suspend fun <T : Number> processRows(
        input: ReadableMatrix<T>,
        kernel: FilterKernel,
        output: WritableMatrix<T>,
        transform: (Float) -> T,
        strategy: ProcessingStrategy.ParallelRows,
    ) = coroutineScope {
        validateMatrixDimensions(input, output)

        val batchSize = strategy.batchSize
        val jobsNumber = (input.height + batchSize - 1) / batchSize

        for (job in 0 until jobsNumber) {
            val startY = job * batchSize
            val endY = min(startY + batchSize, input.height)
            launch(dispatcher) {
                for (y in startY until endY) {
                    for (x in 0 until input.width) {
                        convolvePixel(input, kernel, output, transform, x, y)
                    }
                }
            }
        }
    }

    private suspend fun <T : Number> processColumns(
        input: ReadableMatrix<T>,
        kernel: FilterKernel,
        output: WritableMatrix<T>,
        transform: (Float) -> T,
        strategy: ProcessingStrategy.ParallelColumns,
    ) = coroutineScope {
        validateMatrixDimensions(input, output)

        val batchSize = strategy.batchSize
        val jobsNumber = (input.width + batchSize - 1) / batchSize

        for (job in 0 until jobsNumber) {
            val startX = job * batchSize
            val endX = min(startX + batchSize, input.width)
            launch(dispatcher) {
                for (x in startX until endX) {
                    for (y in 0 until input.height) {
                        convolvePixel(input, kernel, output, transform, x, y)
                    }
                }
            }
        }
    }

    private suspend fun <T : Number> processRectangles(
        input: ReadableMatrix<T>,
        kernel: FilterKernel,
        output: WritableMatrix<T>,
        transform: (Float) -> T,
        strategy: ProcessingStrategy.ParallelRectangles,
    ) = coroutineScope {
        validateMatrixDimensions(input, output)

        val numRectsX = (input.width + strategy.width - 1) / strategy.width
        val numRectsY = (input.height + strategy.height - 1) / strategy.height

        for (rectY in 0 until numRectsY) {
            for (rectX in 0 until numRectsX) {
                val startX = rectX * strategy.width
                val endX = min(startX + strategy.width, input.width)
                val startY = rectY * strategy.height
                val endY = min(startY + strategy.height, input.height)
                launch(dispatcher) {
                    for (y in startY until endY) {
                        for (x in startX until endX) {
                            convolvePixel(input, kernel, output, transform, x, y)
                        }
                    }
                }
            }
        }
    }

    private suspend fun <T : Number> processChannels(
        input: ReadableMatrix<T>,
        kernel: FilterKernel,
        output: WritableMatrix<T>,
        transform: (Float) -> T,
        strategy: ProcessingStrategy.ParallelChannels,
    ) = coroutineScope {
        validateMatrixDimensions(input, output)

        val channelHeight = input.height / strategy.threadCount.toInt()
        val jobs = mutableListOf<Job>()

        for (channel in 0 until strategy.threadCount.toInt()) {
            val startY = channel * channelHeight
            val endY = if (channel == strategy.threadCount.toInt() - 1) input.height else (channel + 1) * channelHeight

            val job =
                launch(dispatcher) {
                    for (y in startY until endY) {
                        for (x in 0 until input.width) {
                            convolvePixel(input, kernel, output, transform, x, y)
                        }
                    }
                }
            jobs.add(job)
        }

        jobs.forEach { it.join() }
    }
}

private fun <T> validateMatrixDimensions(
    input: ReadableMatrix<T>,
    output: WritableMatrix<T>,
) {
    require(input.width == output.width && input.height == output.height) { "Input matrix must be same size as output matrix" }
}

private fun <T : Number> convolvePixel(
    input: ReadableMatrix<T>,
    kernel: FilterKernel,
    output: WritableMatrix<T>,
    transform: (Float) -> T,
    x: Int,
    y: Int,
) {
    val kernelCenter = kernel.width / 2
    var convolvedValue = 0.0F
    var usedWeights = 0.0F
    kernel.forEachIndexed { kernelX, kernelY, kernelValue ->
        val currX = x + (kernelX - kernelCenter)
        val currY = y + (kernelY - kernelCenter)
        val correspondingValue =
            if (currX in 0 until input.width && currY in 0 until input.height) {
                usedWeights += kernelValue
                input.unsafeGet(currX, currY).toFloat()
            } else {
                0.0F
            }
        convolvedValue += correspondingValue * kernelValue
    }

    if (usedWeights != 0.0F) {
        convolvedValue /= usedWeights
    }
    val transformedValue = transform(convolvedValue)
    output.unsafeSet(x, y, transformedValue)
}

private fun <T : Number> processSequential(
    input: ReadableMatrix<T>,
    kernel: FilterKernel,
    output: WritableMatrix<T>,
    transform: (Float) -> T,
) {
    validateMatrixDimensions(input, output)

    input.forEachIndexed { x, y, _ ->
        convolvePixel(input, kernel, output, transform, x, y)
    }
}
