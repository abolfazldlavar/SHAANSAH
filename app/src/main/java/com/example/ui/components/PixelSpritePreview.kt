package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale

@Composable
fun PixelSpritePreview(
    bitmap: Bitmap,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val imgBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    Image(
        bitmap = imgBitmap,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.None,
        modifier = modifier
    )
}
