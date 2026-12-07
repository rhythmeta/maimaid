package org.rhythmeta.maimaid.ui.constanttable

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.File
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.ui.util.WebpImageExport

internal object ConstantTableImageActions {
    suspend fun saveToGallery(context: Context, image: File): Uri = WebpImageExport.saveToGallery(
        context = context,
        image = image,
        fileNamePrefix = "maimaid-constant-table",
        missingImageMessage = "Constant table image is missing or empty",
    )

    fun chooserIntent(context: Context, image: File): Intent = WebpImageExport.chooserIntent(
        context = context,
        image = image,
        title = "maimaid ${context.getString(R.string.detail_constant_table)}",
    )
}
