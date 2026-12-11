package com.moamen.edit

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Captures the app's own view tree to PNGs on the device, so screenshots do not
 * depend on the emulator's screen compositing (which renders this app blank on CI).
 */
@RunWith(AndroidJUnit4::class)
class ShotTest {

    private fun shoot(name: String, waitMs: Long) {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        val intent = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra("demo", name)
        val act = inst.startActivitySync(intent)
        Thread.sleep(waitMs)
        inst.runOnMainSync {
            val v = act.window.decorView
            if (v.width > 0 && v.height > 0) {
                val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
                v.draw(Canvas(bmp))
                val dir = File(ctx.getExternalFilesDir(null), "shots").apply { mkdirs() }
                FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        inst.runOnMainSync { act.finish() }
        Thread.sleep(1500)
    }

    @Test
    fun captureScreens() {
        for (n in listOf("home", "editor", "adjust", "filters", "text", "sticker", "draw", "crop", "cutout")) {
            shoot(n, if (n == "cutout") 25000 else 7000)
        }
    }
}
