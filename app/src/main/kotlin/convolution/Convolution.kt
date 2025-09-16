package convolution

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

class Convolution(
    private val strategy: ProcessingStrategy,
) {
    private val dispatcher: CoroutineDispatcher =
        if (strategy.threadCount == 0u) Dispatchers.Default else Dispatchers.Default.limitedParallelism(strategy.threadCount.toInt())

    suspend fun convolve(
        input: BufferedImage,
        kernel: FilterKernel,
    ): BufferedImage =
        coroutineScope {
            val grayImage = convertToGray(input)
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
                    processCols(inputMatrix, kernel, outputMatrix, transform, strategy)
                is ProcessingStrategy.ParallelRectangles ->
                    processRects(inputMatrix, kernel, outputMatrix, transform, strategy)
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
        validateArgs(input, output)

        val batchSize = strategy.batchSize
        val jobsNumber = (input.height + batchSize - 1) / batchSize

        for (job in 0 until jobsNumber) {
            val startY = job * batchSize
            val endY = min(startY + batchSize, input.height)
            launch(dispatcher) {
                for (y in startY until endY) {
                    for (x in 0 until input.width) {
                        convolvePoint(input, kernel, output, transform, x, y)
                    }
                }
            }
        }
    }

    private suspend fun <T : Number> processCols(
        input: ReadableMatrix<T>,
        kernel: FilterKernel,
        output: WritableMatrix<T>,
        transform: (Float) -> T,
        strategy: ProcessingStrategy.ParallelColumns,
    ) = coroutineScope {
        validateArgs(input, output)

        val batchSize = strategy.batchSize
        val jobsNumber = (input.width + batchSize - 1) / batchSize

        for (job in 0 until jobsNumber) {
            val startX = job * batchSize
            val endX = min(startX + batchSize, input.width)
            launch(dispatcher) {
                for (x in startX until endX) {
                    for (y in 0 until input.height) {
                        convolvePoint(input, kernel, output, transform, x, y)
                    }
                }
            }
        }
    }

    private suspend fun <T : Number> processRects(
        input: ReadableMatrix<T>,
        kernel: FilterKernel,
        output: WritableMatrix<T>,
        transform: (Float) -> T,
        strategy: ProcessingStrategy.ParallelRectangles,
    ) = coroutineScope {
        validateArgs(input, output)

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
                            convolvePoint(input, kernel, output, transform, x, y)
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
        validateArgs(input, output)

        val channelHeight = input.height / strategy.threadCount.toInt()
        val jobs = mutableListOf<Job>()

        for (channel in 0 until strategy.threadCount.toInt()) {
            val startY = channel * channelHeight
            val endY = if (channel == strategy.threadCount.toInt() - 1) input.height else (channel + 1) * channelHeight

            val job =
                launch(dispatcher) {
                    for (y in startY until endY) {
                        for (x in 0 until input.width) {
                            convolvePoint(input, kernel, output, transform, x, y)
                        }
                    }
                }
            jobs.add(job)
        }

        jobs.forEach { it.join() }
    }
}

private fun convertToGray(image: BufferedImage): BufferedImage {
    val grayImage = BufferedImage(image.width, image.height, BufferedImage.TYPE_BYTE_GRAY)
    val g2d = grayImage.createGraphics()
    g2d.drawImage(image, 0, 0, null)
    g2d.dispose()
    return grayImage
}

private fun <T : Number> validateArgs(
    input: ReadableMatrix<T>,
    output: WritableMatrix<T>,
) {
    require(input.width == output.width && input.height == output.height) {
        "Input and output matrices must have the same dimensions"
    }
}

private fun <T : Number> convolvePoint(
    input: ReadableMatrix<T>,
    kernel: FilterKernel,
    output: WritableMatrix<T>,
    transform: (Float) -> T,
    x: Int,
    y: Int,
) {
    var sum = 0.0f
    var weightSum = 0.0f

    val kernelRadius = kernel.width / 2

    for (ky in 0 until kernel.height) {
        for (kx in 0 until kernel.width) {
            val inputX = x + kx - kernelRadius
            val inputY = y + ky - kernelRadius

            if (inputX in 0 until input.width && inputY in 0 until input.height) {
                val kernelValue = kernel[kx, ky]
                val inputValue =
                    when (input[inputX, inputY]) {
                        is Int -> (input[inputX, inputY] as Int).toFloat()
                        is Float -> input[inputX, inputY] as Float
                        else -> 0.0f
                    }
                sum += inputValue * kernelValue
                weightSum += kernelValue
            }
        }
    }

    if (weightSum != 0.0f) {
        sum /= weightSum
    }

    val result = transform(sum)
    output[x, y] = result
}

private suspend fun <T : Number> processSequential(
    input: ReadableMatrix<T>,
    kernel: FilterKernel,
    output: WritableMatrix<T>,
    transform: (Float) -> T,
) {
    for (y in 0 until input.height) {
        for (x in 0 until input.width) {
            convolvePoint(input, kernel, output, transform, x, y)
        }
    }
}
