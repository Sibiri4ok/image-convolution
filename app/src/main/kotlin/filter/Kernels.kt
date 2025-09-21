package filter

import imageprocessing.data.FilterKernel

fun id(): FilterKernel {
    val kernel = FilterKernel(3)
    kernel[1, 1] = 1.0F
    return kernel
}

fun boxBlur(): FilterKernel {
    val normalizer = 1.0F / 81.0F
    return FilterKernel(Array(9) { FloatArray(9) { 1.0F } }) * normalizer
}

fun motionBlur(): FilterKernel {
    val normalizer = 1.0F / 9.0F
    return FilterKernel(Array(9) { y -> FloatArray(9) { x -> if (x == y) 1.0F else 0.0F } }) * normalizer
}

fun gaussianBlur(): FilterKernel {
    val normalizer = 1.0F / 256.0F
    return FilterKernel(
        arrayOf(
            floatArrayOf(1.0F, 4.0F, 6.0F, 4.0F, 1.0F),
            floatArrayOf(4.0F, 16.0F, 24.0F, 16.0F, 4.0F),
            floatArrayOf(6.0F, 24.0F, 36.0F, 24.0F, 6.0F),
            floatArrayOf(4.0F, 16.0F, 24.0F, 16.0F, 4.0F),
            floatArrayOf(1.0F, 4.0F, 6.0F, 4.0F, 1.0F),
        ),
    ) * normalizer
}

fun edges(): FilterKernel =
    FilterKernel(
        arrayOf(
            floatArrayOf(-1.0F, -1.0F, -1.0F),
            floatArrayOf(-1.0F, 8.0F, -1.0F),
            floatArrayOf(-1.0F, -1.0F, -1.0F),
        ),
    )

fun sharpen(): FilterKernel =
    FilterKernel(
        arrayOf(
            floatArrayOf(-1.0F, -1.0F, -1.0F),
            floatArrayOf(-1.0F, 9.0F, -1.0F),
            floatArrayOf(-1.0F, -1.0F, -1.0F),
        ),
    )
