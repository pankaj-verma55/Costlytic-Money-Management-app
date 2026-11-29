package com.example.costlyticmoneymanagement.utils

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.example.costlyticmoneymanagement.R

@Composable
fun ImageRender(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    var loadedBitmap by remember(imageUrl) { mutableStateOf<Bitmap?>(null) }

    DisposableEffect(imageUrl) {
        val target = object : CustomTarget<Bitmap>() {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                loadedBitmap = resource
            }

            override fun onLoadCleared(placeholder: Drawable?) {
                loadedBitmap = null
            }
        }

        try {
            Glide.with(context)
                .asBitmap()
                .load(imageUrl)
                .placeholder(R.drawable.ic_img_placeholder)
                .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                .into(target)
        } catch (e: Exception) {
            Log.e("ImageRenderer", "Glide bitmap loading error", e)
        }

        onDispose {
            Glide.with(context).clear(target)
        }
    }

    if (loadedBitmap != null) {
        Image(
            bitmap = loadedBitmap!!.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(id = R.drawable.ic_img_placeholder),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}