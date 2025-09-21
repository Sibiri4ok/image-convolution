package imageprocessing.core

import java.awt.image.BufferedImage

fun convertToGrayscale(image: BufferedImage): BufferedImage {
    val grayImage = BufferedImage(image.width, image.height, BufferedImage.TYPE_BYTE_GRAY)
    val g2d = grayImage.createGraphics()
    g2d.drawImage(image, 0, 0, null)
    g2d.dispose()
    return grayImage
}
