package com.damon.mobilebox.ui.player

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.media3.ui.PlayerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * P2-1 播放截图。
 *
 * 只从 PlayerView 自带的视频 SurfaceView 抓帧，不改成 texture_view：
 * 换 surface type 会动到已验收的画面比例 / 性能 / HDR 链路，代价太大。
 * PixelCopy 拿到的是纯视频帧，不含控制条、HUD 与状态栏。
 */
object VideoFrameCapture {

    fun capture(
        context: Context,
        playerView: PlayerView?,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        val surfaceView = playerView?.videoSurfaceView as? SurfaceView
        if (surfaceView == null) {
            onResult(false, "当前画面不支持截图（非 SurfaceView 渲染）")
            return
        }
        val surface = surfaceView.holder?.surface
        if (surface == null || !surface.isValid || surfaceView.width <= 0 || surfaceView.height <= 0) {
            onResult(false, "画面还没就绪，等首帧出来再截")
            return
        }

        val bitmap = Bitmap.createBitmap(surfaceView.width, surfaceView.height, Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(
                surfaceView,
                Rect(0, 0, surfaceView.width, surfaceView.height),
                bitmap,
                { result ->
                    if (result != PixelCopy.SUCCESS) {
                        bitmap.recycle()
                        onResult(false, "抓帧失败（PixelCopy 错误码 $result）")
                        return@request
                    }
                    val saved = saveToGallery(context, bitmap)
                    bitmap.recycle()
                    onResult(
                        saved,
                        if (saved) "截图已保存到相册 Pictures/MobileBox" else "保存失败，请检查存储权限"
                    )
                },
                Handler(Looper.getMainLooper())
            )
        } catch (t: Throwable) {
            bitmap.recycle()
            onResult(false, "抓帧失败：${t.message ?: t.javaClass.simpleName}")
        }
    }

    private fun saveToGallery(context: Context, bitmap: Bitmap): Boolean {
        val time = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val name = "MobileBox_$time"
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$name.jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/MobileBox")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            return try {
                val ok = resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                } ?: false
                if (!ok) {
                    resolver.delete(uri, null, null)
                    return false
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                false
            }
        }

        // API 24~28：分区存储之前，用系统公开图片表写入（需要 WRITE_EXTERNAL_STORAGE）。
        return try {
            @Suppress("DEPRECATION")
            val path = MediaStore.Images.Media.insertImage(resolver, bitmap, name, "MobileBox 播放截图")
            !path.isNullOrBlank()
        } catch (t: Throwable) {
            false
        }
    }
}
