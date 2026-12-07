package org.rhythmeta.maimaid.ui.best

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.File
import org.rhythmeta.maimaid.ui.util.WebpImageExport

internal object Best50ImageShare {
    suspend fun saveToGallery(context: Context, image: File): Uri = WebpImageExport.saveToGallery(
        context = context,
        image = image,
        fileNamePrefix = "maimaid-best50",
        missingImageMessage = "Best image is missing or empty",
    )

    fun chooserIntent(context: Context, image: File): Intent =
        WebpImageExport.chooserIntent(context, image, title = "maimaid Best 50")
}
