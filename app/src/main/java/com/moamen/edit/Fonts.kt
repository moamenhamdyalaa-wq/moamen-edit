package com.moamen.edit

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat

object Fonts {

    private var app: Context? = null
    private val cache = HashMap<String, Typeface>()

    fun init(ctx: Context) {
        if (app == null) app = ctx.applicationContext
    }

    fun typeface(font: FontKind, bold: Boolean, italic: Boolean): Typeface {
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val key = "${font.name}-$style"
        cache[key]?.let { return it }
        val ctx = app
        val base: Typeface? = if (ctx == null) null else when (font) {
            FontKind.SERIF -> fontRes(ctx, R.font.amiri_regular)
            FontKind.SANS -> fontRes(ctx, if (bold) R.font.tajawal_bold else R.font.tajawal_regular)
            FontKind.CURSIVE -> fontRes(ctx, R.font.aref_regular)
            FontKind.MONO -> Typeface.create("monospace", Typeface.NORMAL)
            FontKind.SYSTEM -> Typeface.DEFAULT
        }
        val tf = when {
            base == null -> Typeface.create(font.family, style)
            else -> Typeface.create(base, style)
        }
        cache[key] = tf
        return tf
    }

    private fun fontRes(ctx: Context, id: Int): Typeface? =
        runCatching { ResourcesCompat.getFont(ctx, id) }.getOrNull()

    private val FontKind.family: String
        get() = when (this) {
            FontKind.SERIF -> "serif"
            FontKind.SANS -> "sans-serif"
            FontKind.MONO -> "monospace"
            FontKind.CURSIVE -> "casual"
            FontKind.SYSTEM -> "sans-serif"
        }
}
