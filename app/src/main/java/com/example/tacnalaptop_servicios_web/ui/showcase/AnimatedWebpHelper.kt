package com.example.tacnalaptop_servicios_web.ui.showcase

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.provider.Settings
import android.view.View
import android.widget.ImageView
import androidx.annotation.RawRes
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ANIMATED_WEBP_JOB_TAG = "animated_webp_job"
private const val ANIMATED_WEBP_OBSERVER_TAG = "animated_webp_observer"
private const val ANIMATED_WEBP_ATTACH_TAG = "animated_webp_attach"

fun ImageView.loadAnimatedWebp(
    @RawRes resId: Int,
    lifecycleOwner: LifecycleOwner
) {
    val existingJob = getTag(ANIMATED_WEBP_JOB_TAG.hashCode()) as? Job
    existingJob?.cancel()

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        try {
            resources.openRawResource(resId).use { stream ->
                val bitmap = BitmapFactory.decodeStream(stream)
                setImageBitmap(bitmap)
            }
        } catch (_: Exception) {
            setImageDrawable(null)
        }
        return
    }

    val job = lifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
        val drawable = try {
            val source = ImageDecoder.createSource(resources, resId)
            ImageDecoder.decodeDrawable(source)
        } catch (_: Exception) {
            null
        }

        withContext(Dispatchers.Main) {
            if (isAttachedToWindow && lifecycleOwner.lifecycle.currentState.isAtLeast(
                    androidx.lifecycle.Lifecycle.State.STARTED
                )) {
                setImageDrawable(drawable)
                val animated = drawable as? AnimatedImageDrawable
                if (animated != null &&
                    Settings.Global.getFloat(
                        context.contentResolver,
                        Settings.Global.ANIMATOR_DURATION_SCALE,
                        1f
                    ) != 0f
                ) {
                    animated.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                    animated.start()
                }
            } else {
                (drawable as? AnimatedImageDrawable)?.stop()
            }
        }
    }
    setTag(ANIMATED_WEBP_JOB_TAG.hashCode(), job)

    (getTag(ANIMATED_WEBP_OBSERVER_TAG.hashCode()) as? AnimatedWebpLifecycleObserver)?.let {
        lifecycleOwner.lifecycle.removeObserver(it)
    }
    val observer = AnimatedWebpLifecycleObserver(this)
    setTag(ANIMATED_WEBP_OBSERVER_TAG.hashCode(), observer)
    lifecycleOwner.lifecycle.addObserver(observer)
    (getTag(ANIMATED_WEBP_ATTACH_TAG.hashCode()) as? View.OnAttachStateChangeListener)?.let {
        removeOnAttachStateChangeListener(it)
    }
    val attachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) = Unit

        override fun onViewDetachedFromWindow(view: View) {
            (drawable as? AnimatedImageDrawable)?.stop()
            setImageDrawable(null)
            removeOnAttachStateChangeListener(this)
        }
    }
    setTag(ANIMATED_WEBP_ATTACH_TAG.hashCode(), attachListener)
    addOnAttachStateChangeListener(attachListener)
}

private class AnimatedWebpLifecycleObserver(
    private val imageView: ImageView
) : DefaultLifecycleObserver {
    override fun onStart(owner: LifecycleOwner) {
        val drawable = imageView.drawable as? AnimatedImageDrawable
        if (drawable != null &&
            Settings.Global.getFloat(
                imageView.context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) != 0f &&
            !drawable.isRunning
        ) {
            drawable.start()
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        (imageView.drawable as? AnimatedImageDrawable)?.stop()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        val drawable = imageView.drawable as? AnimatedImageDrawable
        drawable?.stop()
        imageView.setImageDrawable(null)
        owner.lifecycle.removeObserver(this)
    }
}
