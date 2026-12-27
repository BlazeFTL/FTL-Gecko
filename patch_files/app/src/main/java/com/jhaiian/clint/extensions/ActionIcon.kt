package com.jhaiian.clint.extensions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.jhaiian.clint.util.ignoreErrors
import org.mozilla.geckoview.WebExtension

@Composable
internal fun rememberActionIcon(action: WebExtension.Action?): ImageBitmap? {
    val image = action?.icon
    var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(image) {
        if (image == null) {
            bitmap = null
        } else {
            ignoreErrors {
                image.getBitmap(96).accept({ result -> bitmap = result?.asImageBitmap() }, { })
            }
        }
    }
    return bitmap
}
