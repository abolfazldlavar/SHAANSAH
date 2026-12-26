package com.example.game.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.Xml
import org.xmlpull.v1.XmlPullParser

/**
 * Runtime loader for imported Kenney TextureAtlas PNG/XML pairs.
 * Atlas regions are kept as source rectangles; no per-frame bitmap slicing or allocations.
 */
class ThirdPartyAtlasBank(context: Context) {
    private data class Atlas(
        val bitmap: Bitmap,
        val regions: Map<String, Rect>
    )

    private val atlases = HashMap<String, Atlas>()
    private val foliageDestination = RectF()
    private val fittedDestination = RectF()

    init {
        val assets = context.applicationContext.assets
        loadAtlas(
            assets, "medieval",
            "third_party/kenney/medieval-rts/medievalRTS_spritesheet@2.png",
            "third_party/kenney/medieval-rts/medievalRTS_spritesheet@2.xml"
        )
        loadAtlas(
            assets, "foliage",
            "third_party/kenney/foliage-pack/foliagePack_default.png",
            "third_party/kenney/foliage-pack/foliagePack_default.xml"
        )
        loadAtlas(
            assets, "animals",
            "third_party/kenney/animal-pack-remastered/square.png",
            "third_party/kenney/animal-pack-remastered/square.xml"
        )
    }

    private fun loadAtlas(
        assets: android.content.res.AssetManager,
        id: String,
        imagePath: String,
        xmlPath: String
    ) {
        runCatching {
            val options = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = assets.open(imagePath).use { BitmapFactory.decodeStream(it, null, options) }
                ?: return
            val regions = HashMap<String, Rect>()
            assets.open(xmlPath).use { input ->
                val parser = Xml.newPullParser()
                parser.setInput(input, "UTF-8")
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "SubTexture") {
                        val name = parser.getAttributeValue(null, "name")
                        val x = parser.getAttributeValue(null, "x")?.toIntOrNull()
                        val y = parser.getAttributeValue(null, "y")?.toIntOrNull()
                        val width = parser.getAttributeValue(null, "width")?.toIntOrNull()
                        val height = parser.getAttributeValue(null, "height")?.toIntOrNull()
                        if (name != null && x != null && y != null && width != null && height != null &&
                            x >= 0 && y >= 0 && width > 0 && height > 0 &&
                            x + width <= bitmap.width && y + height <= bitmap.height
                        ) {
                            regions[name] = Rect(x, y, x + width, y + height)
                        }
                    }
                    event = parser.next()
                }
            }
            if (regions.isNotEmpty()) atlases[id] = Atlas(bitmap, regions)
        }
    }

    private fun draw(
        atlasId: String,
        spriteName: String,
        canvas: Canvas,
        destination: RectF,
        paint: Paint,
        alpha: Int = 255
    ): Boolean {
        val atlas = atlases[atlasId] ?: return false
        val source = atlas.regions[spriteName] ?: return false
        val oldAlpha = paint.alpha
        paint.alpha = alpha.coerceIn(0, 255)
        canvas.drawBitmap(atlas.bitmap, source, destination, paint)
        paint.alpha = oldAlpha
        return true
    }

    /** Draw a foliage sprite bottom-aligned at the supplied world-screen point. */
    fun drawFoliage(
        spriteName: String,
        canvas: Canvas,
        centerX: Float,
        baselineY: Float,
        targetHeight: Float,
        paint: Paint,
        alpha: Int = 255
    ): Boolean {
        val atlas = atlases["foliage"] ?: return false
        val source = atlas.regions[spriteName] ?: return false
        val height = targetHeight.coerceAtLeast(1f)
        val width = height * source.width().toFloat() / source.height().toFloat()
        foliageDestination.set(centerX - width / 2f, baselineY - height, centerX + width / 2f, baselineY)
        return draw("foliage", spriteName, canvas, foliageDestination, paint, alpha)
    }

    fun drawMedieval(
        spriteName: String,
        canvas: Canvas,
        destination: RectF,
        paint: Paint,
        alpha: Int = 255
    ): Boolean = draw("medieval", spriteName, canvas, destination, paint, alpha)

    fun drawAnimal(
        spriteName: String,
        canvas: Canvas,
        destination: RectF,
        paint: Paint,
        alpha: Int = 255
    ): Boolean = draw("animals", spriteName, canvas, destination, paint, alpha)

    /** Draw a sprite without distorting its source aspect ratio, fitted inside a world-space box. */
    private fun drawFitted(
        atlasId: String,
        spriteName: String,
        canvas: Canvas,
        centerX: Float,
        baselineY: Float,
        maxWidth: Float,
        maxHeight: Float,
        paint: Paint,
        alpha: Int
    ): Boolean {
        val atlas = atlases[atlasId] ?: return false
        val source = atlas.regions[spriteName] ?: return false
        val scale = minOf(
            maxWidth / source.width().toFloat(),
            maxHeight / source.height().toFloat()
        ).coerceAtLeast(0.01f)
        val width = source.width() * scale
        val height = source.height() * scale
        fittedDestination.set(
            centerX - width / 2f,
            baselineY - height,
            centerX + width / 2f,
            baselineY
        )
        return draw(atlasId, spriteName, canvas, fittedDestination, paint, alpha)
    }

    fun drawMedievalFitted(
        spriteName: String, canvas: Canvas, centerX: Float, baselineY: Float,
        maxWidth: Float, maxHeight: Float, paint: Paint, alpha: Int = 255
    ): Boolean = drawFitted("medieval", spriteName, canvas, centerX, baselineY, maxWidth, maxHeight, paint, alpha)

    fun drawAnimalFitted(
        spriteName: String, canvas: Canvas, centerX: Float, baselineY: Float,
        maxWidth: Float, maxHeight: Float, paint: Paint, alpha: Int = 255
    ): Boolean = drawFitted("animals", spriteName, canvas, centerX, baselineY, maxWidth, maxHeight, paint, alpha)

    fun spriteNames(atlasId: String): Set<String> = atlases[atlasId]?.regions?.keys ?: emptySet()
}
