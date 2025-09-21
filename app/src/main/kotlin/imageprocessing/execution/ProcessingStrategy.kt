package imageprocessing.execution

sealed class ProcessingStrategy {
    abstract val threadCount: UInt

    data class Sequential(
        override val threadCount: UInt = 1u,
    ) : ProcessingStrategy()

    data class ParallelChannels(
        override val threadCount: UInt = 3u,
    ) : ProcessingStrategy()

    data class ParallelRows(
        val batchSize: Int,
        override val threadCount: UInt = 0u,
    ) : ProcessingStrategy()

    data class ParallelColumns(
        val batchSize: Int,
        override val threadCount: UInt = 0u,
    ) : ProcessingStrategy()

    data class ParallelRectangles(
        val width: Int,
        val height: Int,
        override val threadCount: UInt = 0u,
    ) : ProcessingStrategy()
}
