/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.muzikgroup.music.R
import com.muzikgroup.music.ui.component.LyricsBackgroundStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

object ComposeToImage {
    suspend fun createLyricsImage(
        context: Context,
        coverArtUrl: String?,
        songTitle: String,
        artistName: String,
        lyrics: String,
        width: Int,
        height: Int,
        backgroundColor: Int? = null,
        backgroundStyle: LyricsBackgroundStyle = LyricsBackgroundStyle.SOLID,
        textColor: Int? = null,
        secondaryTextColor: Int? = null,
        lyricsAlignment: Layout.Alignment = Layout.Alignment.ALIGN_CENTER,
    ): Bitmap =
        withContext(Dispatchers.Default) {
            // Use fixed high resolution as requested (2160x2160)
            // This ensures consistent high-quality output regardless of the device screen
            val imageWidth = 2160
            val imageHeight = 2160

            val bitmap = createBitmap(imageWidth, imageHeight)
            val canvas = Canvas(bitmap)
            val backgroundRect = RectF(0f, 0f, imageWidth.toFloat(), imageHeight.toFloat())

            // Base scale on width relative to the reference design (340dp)
            // 2160 / 340 ≈ 6.35
            val scale = imageWidth / 340f
            val cornerRadius = 20f * scale
            val exportPath =
                Path().apply {
                    addRoundRect(backgroundRect, cornerRadius, cornerRadius, Path.Direction.CW)
                }
            canvas.clipPath(exportPath)

            val defaultBackgroundColor = 0xFF121212.toInt()
            val defaultTextColor = 0xFFFFFFFF.toInt()
            val defaultSecondaryTextColor = 0xB3FFFFFF.toInt()

            val bgColor = backgroundColor ?: defaultBackgroundColor
            val mainTextColor = textColor ?: defaultTextColor
            val secondaryTxtColor = secondaryTextColor ?: defaultSecondaryTextColor

            // Pre-load cover art if needed for Blur/Gradient or just for the header
            var coverArtBitmap: Bitmap? = null
            if (coverArtUrl != null) {
                try {
                    val imageLoader = ImageLoader(context)
                    val request =
                        ImageRequest
                            .Builder(context)
                            .data(coverArtUrl)
                            .size(1024)
                            .allowHardware(false)
                            .build()
                    val result = imageLoader.execute(request)
                    coverArtBitmap = result.image?.toBitmap()
                } catch (_: Exception) {
                }
            }

            // Draw Background
            val backgroundPaint =
                Paint().apply {
                    isAntiAlias = true
                }

            when (backgroundStyle) {
                LyricsBackgroundStyle.SOLID -> {
                    backgroundPaint.color = bgColor
                    canvas.drawRect(backgroundRect, backgroundPaint)
                }

                LyricsBackgroundStyle.BLUR -> {
                    // Draw black base
                    backgroundPaint.color = 0xFF000000.toInt()
                    canvas.drawRect(backgroundRect, backgroundPaint)

                    if (coverArtBitmap != null) {
                        try {
                            // Create a scaled down version for blurring (performance)
                            val scaledBitmap = Bitmap.createScaledBitmap(coverArtBitmap, imageWidth / 10, imageHeight / 10, true)
                            val blurredBitmap = fastBlur(scaledBitmap, 1f, 20) // Radius 20 on small image is large blur

                            if (blurredBitmap != null) {
                                val blurRect = RectF(0f, 0f, imageWidth.toFloat(), imageHeight.toFloat())
                                canvas.drawBitmap(blurredBitmap, null, blurRect, null)

                                // Dark overlay for readability
                                val overlayPaint =
                                    Paint().apply {
                                        color = 0x4D000000 // 30% black overlay
                                    }
                                canvas.drawRect(blurRect, overlayPaint)
                            }
                        } catch (e: Exception) {
                            // Fallback to solid
                            backgroundPaint.color = bgColor
                            canvas.drawRect(backgroundRect, backgroundPaint)
                        }
                    } else {
                        backgroundPaint.color = bgColor
                        canvas.drawRect(backgroundRect, backgroundPaint)
                    }
                }

                LyricsBackgroundStyle.GRADIENT -> {
                    if (coverArtBitmap != null) {
                        val palette = Palette.from(coverArtBitmap).generate()
                        val vibrant = palette.getVibrantColor(bgColor)
                        val darkVibrant = palette.getDarkVibrantColor(bgColor)

                        val gradient =
                            LinearGradient(
                                0f,
                                0f,
                                imageWidth.toFloat(),
                                imageHeight.toFloat(),
                                intArrayOf(vibrant, darkVibrant),
                                null,
                                Shader.TileMode.CLAMP,
                            )
                        backgroundPaint.shader = gradient
                        canvas.drawRect(backgroundRect, backgroundPaint)
                    } else {
                        backgroundPaint.color = bgColor
                        canvas.drawRect(backgroundRect, backgroundPaint)
                    }
                }
            }

            // Draw inner border
            val borderPaint =
                Paint().apply {
                    color = mainTextColor
                    alpha = (255 * 0.09).toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 1f * scale
                    isAntiAlias = true
                }
            canvas.drawRoundRect(backgroundRect, cornerRadius, cornerRadius, borderPaint)

            val padding = 28f * scale

            // --- Header Section ---
            val coverArtSize = 64f * scale
            val headerBottomPadding = 12f * scale

            val coverCornerRadius = 3f * scale
            coverArtBitmap?.let {
                val rect = RectF(padding, padding, padding + coverArtSize, padding + coverArtSize)
                val path =
                    Path().apply {
                        addRoundRect(rect, coverCornerRadius, coverCornerRadius, Path.Direction.CW)
                    }

                // Draw border for cover art
                val coverBorderPaint =
                    Paint().apply {
                        color = mainTextColor
                        alpha = (255 * 0.16).toInt()
                        style = Paint.Style.STROKE
                        strokeWidth = 1f * scale
                        isAntiAlias = true
                    }

                canvas.withClip(path) {
                    drawBitmap(it, null, rect, null)
                }
                canvas.drawRoundRect(rect, coverCornerRadius, coverCornerRadius, coverBorderPaint)
            }

            val textStartX = padding + coverArtSize + (16f * scale)
            val textMaxWidth = imageWidth - textStartX - padding

            val titlePaint =
                TextPaint().apply {
                    color = mainTextColor
                    textSize = 20f * scale
                    typeface = Typeface.DEFAULT_BOLD
                    isAntiAlias = true
                }

            val artistPaint =
                TextPaint().apply {
                    color = secondaryTxtColor
                    textSize = 16f * scale
                    typeface = Typeface.DEFAULT
                    isAntiAlias = true
                }

            val titleLayout =
                StaticLayout.Builder
                    .obtain(songTitle, 0, songTitle.length, titlePaint, textMaxWidth.toInt())
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setMaxLines(1)
                    .setEllipsize(android.text.TextUtils.TruncateAt.END)
                    .build()

            val artistLayout =
                StaticLayout.Builder
                    .obtain(artistName, 0, artistName.length, artistPaint, textMaxWidth.toInt())
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setMaxLines(1)
                    .setEllipsize(android.text.TextUtils.TruncateAt.END)
                    .build()

            // Vertically align text block with cover art
            val headerTextHeight = titleLayout.height + artistLayout.height + (2f * scale) // +2dp padding between title and artist
            val headerCenterY = padding + coverArtSize / 2f
            val titleY = headerCenterY - headerTextHeight / 2f

            canvas.save()
            canvas.translate(textStartX, titleY)
            titleLayout.draw(canvas)
            canvas.translate(0f, titleLayout.height.toFloat() + (2f * scale))
            artistLayout.draw(canvas)
            canvas.restore()

            // --- Footer Section ---
            val logoBoxSize = 22f * scale
            val logoIconSize = 16f * scale
            val footerY = imageHeight - padding - logoBoxSize

            // Draw Logo Background Box
            val logoBgPaint =
                Paint().apply {
                    color = secondaryTxtColor
                    isAntiAlias = true
                }
            val logoBoxRect = RectF(padding, footerY, padding + logoBoxSize, footerY + logoBoxSize)
            // Since it's a circle in preview: .clip(RoundedCornerShape(50)) which is usually circle for square box
            canvas.drawOval(logoBoxRect, logoBgPaint)

            // Draw Logo Icon
            val rawLogo = ContextCompat.getDrawable(context, R.drawable.ic_launcher_app)?.toBitmap()
            rawLogo?.let {
                val logoPaint =
                    Paint().apply {
                        isAntiAlias = true
                    }

                // Center logo in box
                val logoOffset = (logoBoxSize - logoIconSize) / 2f
                val logoRect =
                    RectF(
                        padding + logoOffset,
                        footerY + logoOffset,
                        padding + logoBoxSize - logoOffset,
                        footerY + logoBoxSize - logoOffset,
                    )
                canvas.drawBitmap(it, null, logoRect, logoPaint)
            }

            // Draw App Name
            val appName = context.getString(R.string.app_name)
            val appNamePaint =
                TextPaint().apply {
                    color = secondaryTxtColor
                    textSize = 14f * scale
                    typeface = Typeface.DEFAULT_BOLD
                    isAntiAlias = true
                }

            val appNameX = padding + logoBoxSize + (8f * scale)
            // Center text vertically relative to logo box
            val appNameY = footerY + logoBoxSize / 2f - (appNamePaint.descent() + appNamePaint.ascent()) / 2f
            canvas.drawText(appName, appNameX, appNameY, appNamePaint)

            // --- Lyrics Section ---
            // Calculate available space
            val lyricsTop = padding + coverArtSize + headerBottomPadding
            val lyricsBottom = footerY - (12f * scale) // Add some padding above footer
            val lyricsHeight = lyricsBottom - lyricsTop
            val lyricsWidth = imageWidth - (padding * 2)

            val lyricsPaint =
                TextPaint().apply {
                    color = mainTextColor
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                    letterSpacing = 0.005f
                }

            // Adaptive font size calculation
            // Start with a large size (e.g. 50sp equivalent) and scale down until it fits
            var lyricsTextSize = 50f * scale
            val minLyricsSize = 13f * scale
            var lyricsLayout: StaticLayout

            while (lyricsTextSize > minLyricsSize) {
                lyricsPaint.textSize = lyricsTextSize
                lyricsLayout =
                    StaticLayout.Builder
                        .obtain(lyrics, 0, lyrics.length, lyricsPaint, lyricsWidth.toInt())
                        .setAlignment(lyricsAlignment)
                        .setLineSpacing(0f, 1.2f)
                        .setIncludePad(false)
                        .build()

                if (lyricsLayout.height <= lyricsHeight) {
                    break
                }

                lyricsTextSize -= 1f * scale // Decrease by ~1sp equivalent steps
            }

            // One final rebuild with the determined size
            lyricsPaint.textSize = lyricsTextSize
            lyricsLayout =
                StaticLayout.Builder
                    .obtain(lyrics, 0, lyrics.length, lyricsPaint, lyricsWidth.toInt())
                    .setAlignment(lyricsAlignment)
                    .setLineSpacing(0f, 1.2f)
                    .setIncludePad(false)
                    .build()

            // Center vertically in the available space
            val lyricsContentHeight = lyricsLayout.height
            val lyricsY =
                if (lyricsContentHeight < lyricsHeight) {
                    lyricsTop + (lyricsHeight - lyricsContentHeight) / 2f
                } else {
                    lyricsTop
                }

            canvas.withTranslation(padding, lyricsY) {
                lyricsLayout.draw(this)
            }

            return@withContext bitmap
        }

    /**
     * Builds a 1080x1920 Muzik Wrapped recap card ready for social sharing.
     * The background gradient is derived from the top song's cover art palette,
     * falling back to the brand purple when no artwork is available. All
     * sections degrade gracefully: with no listening history the card simply
     * shows the header and the (zero) minutes stat.
     */
    suspend fun createWrappedImage(
        context: Context,
        year: Int,
        totalMinutes: Long,
        uniqueSongCount: Int,
        uniqueArtistCount: Int,
        topSongTitle: String?,
        topSongArtist: String?,
        topSongThumbnailUrl: String?,
        topArtistName: String?,
        topArtistThumbnailUrl: String?,
        topFiveSongs: List<Pair<String, String>>,
    ): Bitmap =
        withContext(Dispatchers.Default) {
            val imageWidth = 1080
            val imageHeight = 1920
            val bitmap = createBitmap(imageWidth, imageHeight)
            val canvas = Canvas(bitmap)
            val backgroundRect = RectF(0f, 0f, imageWidth.toFloat(), imageHeight.toFloat())

            val displayTypeface =
                ResourcesCompat.getFont(context, R.font.bbh_bartle_regular) ?: Typeface.DEFAULT_BOLD

            var coverArtBitmap: Bitmap? = null
            if (topSongThumbnailUrl != null) {
                try {
                    val imageLoader = ImageLoader(context)
                    val request =
                        ImageRequest
                            .Builder(context)
                            .data(topSongThumbnailUrl)
                            .size(512)
                            .allowHardware(false)
                            .build()
                    coverArtBitmap = imageLoader.execute(request).image?.toBitmap()
                } catch (_: Exception) {
                }
            }

            var artistBitmap: Bitmap? = null
            if (topArtistThumbnailUrl != null) {
                try {
                    val imageLoader = ImageLoader(context)
                    val request =
                        ImageRequest
                            .Builder(context)
                            .data(topArtistThumbnailUrl)
                            .size(512)
                            .allowHardware(false)
                            .build()
                    artistBitmap = imageLoader.execute(request).image?.toBitmap()
                } catch (_: Exception) {
                }
            }

            // Background: vertical gradient driven by the cover palette (brand purple fallback)
            val fallbackTop = 0xFF5B2E91.toInt()
            val fallbackBottom = 0xFF170B26.toInt()
            val palette = coverArtBitmap?.let { Palette.from(it).generate() }
            val topColor = palette?.getVibrantColor(fallbackTop) ?: fallbackTop
            val bottomColor = palette?.getDarkVibrantColor(fallbackBottom) ?: fallbackBottom
            val backgroundPaint =
                Paint().apply {
                    isAntiAlias = true
                    shader =
                        LinearGradient(
                            0f,
                            0f,
                            0f,
                            imageHeight.toFloat(),
                            intArrayOf(topColor, bottomColor),
                            null,
                            Shader.TileMode.CLAMP,
                        )
                }
            canvas.drawRect(backgroundRect, backgroundPaint)

            val mainTextColor = 0xFFFFFFFF.toInt()
            val secondaryTextColor = 0xB3FFFFFF.toInt()
            val accentColor = 0xFFFFC94D.toInt()

            val pad = 64f
            val contentWidth = imageWidth - pad * 2

            var cursor = 104f

            fun singleLine(
                text: String,
                paint: TextPaint,
                width: Float,
            ): StaticLayout =
                StaticLayout.Builder
                    .obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setMaxLines(1)
                    .setEllipsize(android.text.TextUtils.TruncateAt.END)
                    .setIncludePad(false)
                    .build()

            fun sectionLabel(text: String) {
                val paint =
                    TextPaint().apply {
                        color = accentColor
                        textSize = 42f
                        typeface = displayTypeface
                        isAntiAlias = true
                    }
                canvas.withTranslation(pad, cursor) {
                    singleLine(text.uppercase(), paint, contentWidth).draw(this)
                }
                cursor += 44f + 24f
            }

            // --- Header ---
            val headerText = context.getString(R.string.wrapped_intro_title) + " WRAPPED"
            val headerPaint =
                TextPaint().apply {
                    color = mainTextColor
                    textSize = 84f
                    typeface = displayTypeface
                    isAntiAlias = true
                }
            canvas.withTranslation(pad, cursor) {
                singleLine(headerText, headerPaint, contentWidth).draw(this)
            }
            cursor += 96f

            val yearPaint =
                TextPaint().apply {
                    color = accentColor
                    textSize = 44f
                    typeface = displayTypeface
                    isAntiAlias = true
                }
            canvas.withTranslation(pad, cursor) {
                singleLine(year.toString(), yearPaint, contentWidth).draw(this)
            }
            cursor += 44f + 52f

            // --- Minutes listened ---
            val minutesText = NumberFormat.getIntegerInstance().format(totalMinutes)
            val minutesPaint =
                TextPaint().apply {
                    color = mainTextColor
                    textSize = 150f
                    typeface = Typeface.DEFAULT_BOLD
                    isAntiAlias = true
                }
            canvas.withTranslation(pad, cursor) {
                singleLine(minutesText, minutesPaint, contentWidth).draw(this)
            }
            cursor += 168f

            val minutesLabelPaint =
                TextPaint().apply {
                    color = secondaryTextColor
                    textSize = 44f
                    typeface = Typeface.DEFAULT_BOLD
                    isAntiAlias = true
                }
            canvas.withTranslation(pad, cursor) {
                singleLine(context.getString(R.string.wrapped_share_minutes), minutesLabelPaint, contentWidth).draw(this)
            }
            cursor += 46f + 48f

            // --- #1 song ---
            if (!topSongTitle.isNullOrBlank()) {
                sectionLabel(context.getString(R.string.wrapped_share_top_song))

                val coverSize = 216f
                val hasCover = coverArtBitmap != null
                if (hasCover) {
                    val coverRect = RectF(pad, cursor, pad + coverSize, cursor + coverSize)
                    val coverPath =
                        Path().apply {
                            addRoundRect(coverRect, 28f, 28f, Path.Direction.CW)
                        }
                    canvas.withClip(coverPath) {
                        drawBitmap(coverArtBitmap!!, null, coverRect, null)
                    }
                }

                val songTitlePaint =
                    TextPaint().apply {
                        color = mainTextColor
                        textSize = 54f
                        typeface = Typeface.DEFAULT_BOLD
                        isAntiAlias = true
                    }
                val songArtistPaint =
                    TextPaint().apply {
                        color = secondaryTextColor
                        textSize = 44f
                        typeface = Typeface.DEFAULT
                        isAntiAlias = true
                    }

                val textLeft = if (hasCover) pad + coverSize + 36f else pad
                val textWidth = imageWidth - textLeft - pad
                val titleLayout = singleLine(topSongTitle, songTitlePaint, textWidth)
                val artistLayout =
                    topSongArtist?.takeIf { it.isNotBlank() }?.let { singleLine(it, songArtistPaint, textWidth) }
                val blockHeight = titleLayout.height + 12f + (artistLayout?.height ?: 0)
                val textTop = if (hasCover) cursor + (coverSize - blockHeight) / 2f else cursor

                canvas.withTranslation(textLeft, textTop) { titleLayout.draw(this) }
                artistLayout?.let {
                    canvas.withTranslation(textLeft, textTop + titleLayout.height + 12f) { it.draw(this) }
                }
                cursor += if (hasCover) coverSize + 48f else blockHeight + 48f
            }

            // --- #1 artist ---
            if (!topArtistName.isNullOrBlank()) {
                sectionLabel(context.getString(R.string.wrapped_share_top_artist))

                val avatarSize = 152f
                val hasAvatar = artistBitmap != null
                if (hasAvatar) {
                    val avatarRect = RectF(pad, cursor, pad + avatarSize, cursor + avatarSize)
                    val avatarPath =
                        Path().apply {
                            addCircle(avatarRect.centerX(), avatarRect.centerY(), avatarSize / 2f, Path.Direction.CW)
                        }
                    canvas.withClip(avatarPath) {
                        drawBitmap(artistBitmap!!, null, avatarRect, null)
                    }
                }

                val artistNamePaint =
                    TextPaint().apply {
                        color = mainTextColor
                        textSize = 54f
                        typeface = Typeface.DEFAULT_BOLD
                        isAntiAlias = true
                    }
                val nameLeft = if (hasAvatar) pad + avatarSize + 36f else pad
                val nameLayout = singleLine(topArtistName, artistNamePaint, imageWidth - nameLeft - pad)
                val nameTop =
                    if (hasAvatar) cursor + avatarSize / 2f - nameLayout.height / 2f else cursor
                canvas.withTranslation(nameLeft, nameTop) { nameLayout.draw(this) }
                cursor += if (hasAvatar) avatarSize + 48f else nameLayout.height + 48f
            }

            // --- Top 5 songs ---
            val topFive = topFiveSongs.take(5).filter { it.first.isNotBlank() }
            if (topFive.isNotEmpty()) {
                sectionLabel(context.getString(R.string.wrapped_top_5_songs_title))

                val rowNumberPaint =
                    TextPaint().apply {
                        color = accentColor
                        textSize = 44f
                        typeface = Typeface.DEFAULT_BOLD
                        isAntiAlias = true
                    }
                val rowPaint =
                    TextPaint().apply {
                        color = mainTextColor
                        textSize = 44f
                        typeface = Typeface.DEFAULT_BOLD
                        isAntiAlias = true
                    }

                topFive.forEachIndexed { index, (title, artist) ->
                    val numberLayout = singleLine((index + 1).toString(), rowNumberPaint, 72f)
                    canvas.withTranslation(pad, cursor) { numberLayout.draw(this) }

                    val rowText = if (artist.isBlank()) title else "$title · $artist"
                    val rowLeft = pad + 72f
                    canvas.withTranslation(rowLeft, cursor) {
                        singleLine(rowText, rowPaint, imageWidth - rowLeft - pad).draw(this)
                    }
                    cursor += 68f
                }
                cursor += 20f
            }

            // --- Unique counts ---
            val uniqueText =
                listOf(
                    context.getString(R.string.wrapped_share_unique_songs, uniqueSongCount),
                    context.getString(R.string.wrapped_share_unique_artists, uniqueArtistCount),
                ).joinToString("  ·  ")
            val uniquePaint =
                TextPaint().apply {
                    color = secondaryTextColor
                    textSize = 40f
                    typeface = Typeface.DEFAULT_BOLD
                    isAntiAlias = true
                }
            canvas.withTranslation(pad, cursor) {
                singleLine(uniqueText, uniquePaint, contentWidth).draw(this)
            }

            // --- Footer (logo + app name) ---
            val logoBoxSize = 56f
            val logoIconSize = 40f
            val footerY = imageHeight - pad - logoBoxSize
            val logoBgPaint =
                Paint().apply {
                    color = secondaryTextColor
                    isAntiAlias = true
                }
            canvas.drawOval(RectF(pad, footerY, pad + logoBoxSize, footerY + logoBoxSize), logoBgPaint)

            val rawLogo = ContextCompat.getDrawable(context, R.drawable.ic_launcher_app)?.toBitmap()
            rawLogo?.let {
                val logoOffset = (logoBoxSize - logoIconSize) / 2f
                val logoRect =
                    RectF(
                        pad + logoOffset,
                        footerY + logoOffset,
                        pad + logoBoxSize - logoOffset,
                        footerY + logoBoxSize - logoOffset,
                    )
                canvas.drawBitmap(it, null, logoRect, Paint().apply { isAntiAlias = true })
            }

            val appNamePaint =
                TextPaint().apply {
                    color = secondaryTextColor
                    textSize = 40f
                    typeface = Typeface.DEFAULT_BOLD
                    isAntiAlias = true
                }
            val appName = context.getString(R.string.app_name)
            val appNameY = footerY + logoBoxSize / 2f - (appNamePaint.descent() + appNamePaint.ascent()) / 2f
            canvas.drawText(appName, pad + logoBoxSize + 24f, appNameY, appNamePaint)

            return@withContext bitmap
        }
    // Stack Blur v1.0 from http://www.quasimondo.com/StackBlurForCanvas/StackBlurDemo.html
    // Java Author: Mario Klingemann <mario at quasimondo.com>
    // http://incubator.quasimondo.com
    //
    // created Feburary 29, 2004
    // Android port : Yahel Bouaziz <yahel at kayenko.com>
    // http://www.kayenko.com
    // ported to Kotlin and adapted
    private fun fastBlur(
        sentBitmap: Bitmap,
        scale: Float,
        radius: Int,
    ): Bitmap? {
        val width = (sentBitmap.width * scale).roundToInt()
        val height = (sentBitmap.height * scale).roundToInt()

        if (width <= 0 || height <= 0) return null

        val bitmap = Bitmap.createScaledBitmap(sentBitmap, width, height, false)
        val w = bitmap.width
        val h = bitmap.height
        val pix = IntArray(w * h)
        bitmap.getPixels(pix, 0, w, 0, 0, w, h)
        val wm = w - 1
        val hm = h - 1
        val wh = w * h
        val div = radius + radius + 1
        val r = IntArray(wh)
        val g = IntArray(wh)
        val b = IntArray(wh)
        var rsum: Int
        var gsum: Int
        var bsum: Int
        var x: Int
        var y: Int
        var i: Int
        var p: Int
        var yp: Int
        var yi: Int
        var yw: Int
        val vmin = IntArray(Math.max(w, h))
        var divsum = div + 1 shr 1
        divsum *= divsum
        val dv = IntArray(256 * divsum)
        i = 0
        while (i < 256 * divsum) {
            dv[i] = i / divsum
            i++
        }
        yw = 0
        yi = 0
        val stack = Array(div) { IntArray(3) }
        var stackpointer: Int
        var stackstart: Int
        var sir: IntArray
        var rbs: Int
        var r1 = radius + 1
        var routsum: Int
        var goutsum: Int
        var boutsum: Int
        var rinsum: Int
        var ginsum: Int
        var binsum: Int
        y = 0
        while (y < h) {
            bsum = 0
            gsum = 0
            rsum = 0
            boutsum = 0
            goutsum = 0
            routsum = 0
            binsum = 0
            ginsum = 0
            rinsum = 0
            i = -radius
            while (i <= radius) {
                p = pix[yi + Math.min(wm, Math.max(i, 0))]
                sir = stack[i + radius]
                sir[0] = p and 0xff0000 shr 16
                sir[1] = p and 0x00ff00 shr 8
                sir[2] = p and 0x0000ff
                rbs = r1 - Math.abs(i)
                rsum += sir[0] * rbs
                gsum += sir[1] * rbs
                bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
                }
                i++
            }
            stackpointer = radius
            x = 0
            while (x < w) {
                r[yi] = dv[rsum]
                g[yi] = dv[gsum]
                b[yi] = dv[bsum]
                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum
                stackstart = stackpointer - radius + div
                sir = stack[stackstart % div]
                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]
                if (y == 0) {
                    vmin[x] = Math.min(x + radius + 1, wm)
                }
                p = pix[yw + vmin[x]]
                sir[0] = p and 0xff0000 shr 16
                sir[1] = p and 0x00ff00 shr 8
                sir[2] = p and 0x0000ff
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
                rsum += rinsum
                gsum += ginsum
                bsum += binsum
                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer % div]
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]
                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]
                yi++
                x++
            }
            yw += w
            y++
        }
        x = 0
        while (x < w) {
            bsum = 0
            gsum = 0
            rsum = 0
            boutsum = 0
            goutsum = 0
            routsum = 0
            binsum = 0
            ginsum = 0
            rinsum = 0
            yp = -radius * w
            i = -radius
            while (i <= radius) {
                yi = Math.max(0, yp) + x
                sir = stack[i + radius]
                sir[0] = r[yi]
                sir[1] = g[yi]
                sir[2] = b[yi]
                rbs = r1 - Math.abs(i)
                rsum += sir[0] * rbs
                gsum += sir[1] * rbs
                bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
                }
                if (i < hm) {
                    yp += w
                }
                i++
            }
            yi = x
            stackpointer = radius
            y = 0
            while (y < h) {
                pix[yi] = -0x1000000 or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]
                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum
                stackstart = stackpointer - radius + div
                sir = stack[stackstart % div]
                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]
                if (x == 0) {
                    vmin[y] = Math.min(y + r1, hm) * w
                }
                p = x + vmin[y]
                sir[0] = r[p]
                sir[1] = g[p]
                sir[2] = b[p]
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
                rsum += rinsum
                gsum += ginsum
                bsum += binsum
                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer % div]
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]
                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]
                yi += w
                y++
            }
            x++
        }
        bitmap.setPixels(pix, 0, w, 0, 0, w, h)
        return bitmap
    }

    fun saveBitmapAsFile(
        context: Context,
        bitmap: Bitmap,
        fileName: String,
    ): Uri =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues =
                ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "$fileName.png")
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Muzik")
                }
            val uri =
                context.contentResolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    contentValues,
                ) ?: throw IllegalStateException("Failed to create new MediaStore record")

            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            }
            uri
        } else {
            val cachePath = File(context.cacheDir, "images")
            cachePath.mkdirs()
            val imageFile = File(cachePath, "$fileName.png")
            FileOutputStream(imageFile).use { outputStream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.FileProvider",
                imageFile,
            )
        }

    /**
     * Renders a shareable "listening receipt" - the thermal-printer style
     * stats card (Receiptify-like) showing the listener's top songs and
     * totals for a period. Monospace type on paper-white, dashed
     * separators, a seeded barcode footer and a thank-you line.
     */
    suspend fun createReceiptImage(
        context: Context,
        periodLabel: String,
        dateLabel: String,
        topSongs: List<Triple<String, String, Int>>,
        uniqueSongCount: Int,
        uniqueArtistCount: Int,
        totalMinutes: Long,
        topArtistName: String?,
    ): Bitmap =
        withContext(Dispatchers.Default) {
            val imageWidth = 1080
            val draftHeight = 3600
            val draft = createBitmap(imageWidth, draftHeight)
            val canvas = Canvas(draft)

            val paperColor = 0xFFFBFAF7.toInt()
            val inkColor = 0xFF161514.toInt()
            val fadedColor = 0xFF8A8783.toInt()

            val mono = Typeface.MONOSPACE
            val monoBold = Typeface.create(mono, Typeface.BOLD)
            canvas.drawColor(paperColor)

            val pad = 84f
            val contentWidth = imageWidth - pad * 2
            var cursor = 96f

            fun singleLine(
                text: String,
                paint: TextPaint,
                width: Float,
            ): StaticLayout =
                StaticLayout.Builder
                    .obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setMaxLines(1)
                    .setEllipsize(android.text.TextUtils.TruncateAt.END)
                    .setIncludePad(false)
                    .build()

            fun centerLine(text: String, paint: TextPaint) {
                canvas.withTranslation(pad, cursor) {
                    singleLine(text, paint, contentWidth).draw(this)
                }
            }

            fun ink(
                size: Float,
                face: Typeface = monoBold,
                color: Int = inkColor,
            ): TextPaint =
                TextPaint().apply {
                    this.color = color
                    this.typeface = face
                    textSize = size
                    isAntiAlias = true
                }

            fun dashedSeparator() {
                val paint =
                    Paint().apply {
                        color = inkColor
                        strokeWidth = 4f
                        isAntiAlias = true
                        pathEffect =
                            android.graphics.DashPathEffect(floatArrayOf(28f, 22f), 0f)
                    }
                canvas.drawLine(pad, cursor, imageWidth - pad, cursor, paint)
            }

            // --- Header ---
            centerLine("MUZIK", ink(108f))
            cursor += 120f
            centerLine("* LISTENING RECEIPT *", ink(44f))
            cursor += 52f
            centerLine(
                "$dateLabel  -  $periodLabel",
                ink(34f, face = mono, color = fadedColor),
            )
            cursor += 44f
            dashedSeparator()
            cursor += 48f

            // --- Line items ---
            val itemPaint =
                TextPaint().apply {
                    color = inkColor
                    typeface = monoBold
                    textSize = 36f
                    isAntiAlias = true
                }
            val artistPaint =
                TextPaint().apply {
                    color = fadedColor
                    typeface = mono
                    textSize = 30f
                    isAntiAlias = true
                }

            val numberFormat = NumberFormat.getIntegerInstance()
            topSongs.forEachIndexed { index, (title, artist, plays) ->
                val rowWidth = contentWidth.toInt()
                val countText = "${numberFormat.format(plays)}x"
                val countWidth = itemPaint.measureText(countText)
                val nameWidth = rowWidth - countWidth - 24f

                fun leftLine(
                    text: String,
                    paint: TextPaint,
                    width: Float,
                ): StaticLayout =
                    StaticLayout.Builder
                        .obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setMaxLines(1)
                        .setEllipsize(android.text.TextUtils.TruncateAt.END)
                        .setIncludePad(false)
                        .build()

                canvas.withTranslation(pad, cursor) {
                    leftLine(String.format("%02d. %s", index + 1, title), itemPaint, nameWidth).draw(this)
                    withTranslation(nameWidth, 0f) {
                        StaticLayout.Builder
                            .obtain(countText, 0, countText.length, itemPaint, countWidth.toInt())
                            .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
                            .setMaxLines(1)
                            .setIncludePad(false)
                            .build()
                            .draw(this)
                    }
                }
                cursor += 44f
                canvas.withTranslation(pad + 64f, cursor) {
                    leftLine(artist, artistPaint, nameWidth - 64f).draw(this)
                }
                cursor += 40f + 22f
            }

            dashedSeparator()
            cursor += 44f

            // --- Totals ---
            fun totalLine(label: String, value: String) {
                val valueWidth = itemPaint.measureText(value)
                canvas.withTranslation(pad, cursor) {
                    StaticLayout.Builder
                        .obtain(label, 0, label.length, artistPaint, (contentWidth - valueWidth - 24f).toInt().coerceAtLeast(1))
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setMaxLines(1)
                        .setIncludePad(false)
                        .build()
                        .draw(this)
                    withTranslation(contentWidth - valueWidth, 0f) {
                        StaticLayout.Builder
                            .obtain(value, 0, value.length, itemPaint, valueWidth.toInt())
                            .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
                            .setMaxLines(1)
                            .setIncludePad(false)
                            .build()
                            .draw(this)
                    }
                }
                cursor += 48f
            }

            totalLine(context.getString(R.string.receipt_total_songs), numberFormat.format(uniqueSongCount))
            totalLine(context.getString(R.string.receipt_total_artists), numberFormat.format(uniqueArtistCount))
            totalLine(context.getString(R.string.receipt_total_minutes), numberFormat.format(totalMinutes))
            if (!topArtistName.isNullOrBlank()) {
                totalLine(context.getString(R.string.receipt_top_artist), topArtistName)
            }

            cursor += 16f
            dashedSeparator()
            cursor += 64f

            // --- Barcode footer (stable for a given date) ---
            val barSeed = (periodLabel + dateLabel).hashCode()
            val bars = Random(barSeed)
            var barX = pad + 40f
            val barTop = cursor
            val barPaint = Paint().apply { color = inkColor; isAntiAlias = false }
            while (barX < imageWidth - pad - 40f) {
                val barWidth = 4f + bars.nextInt(14)
                canvas.drawRect(barX, barTop, barX + barWidth, barTop + 150f, barPaint)
                barX += barWidth + 4f + bars.nextInt(10)
            }
            cursor += 150f + 36f

            centerLine(context.getString(R.string.receipt_thanks), ink(34f))
            cursor += 44f
            centerLine(
                "MUZIK - MUZIKGROUP.DEV",
                ink(28f, face = mono, color = fadedColor),
            )
            cursor += 96f

            val finalHeight = cursor.toInt().coerceAtMost(draftHeight)
            Bitmap.createBitmap(draft, 0, 0, imageWidth, finalHeight)
        }
}
