package com.moamen.edit

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Fonts.init(this)
        val demo = intent?.getStringExtra("demo")
        val incoming = extractImage(intent)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MoamenTheme {
                    AppRoot(this, incoming, demo)
                }
            }
        }
    }

    private fun extractImage(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
            }
            Intent.ACTION_VIEW -> intent.data
            else -> null
        }
    }
}

@Composable
fun AppRoot(activity: ComponentActivity, incoming: Uri?, demo: String?) {
    val scope = rememberCoroutineScope()
    val state = remember { EditorState(activity) }
    var screen by remember { mutableStateOf(0) }
    var splashDone by remember { mutableStateOf(demo != null && demo != "splash") }
    var update by remember { mutableStateOf<Updater.Info?>(null) }
    var updateBusy by remember { mutableStateOf<String?>(null) }
    var hasProject by remember { mutableStateOf(false) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    // Timer-based handover: leaves the splash even if the Compose frame clock stalls
    // (seen on software-rendered emulators).
    val handler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    DisposableEffect(Unit) {
        val r = Runnable { splashDone = true }
        if (demo == null) handler.postDelayed(r, 1800)
        onDispose { handler.removeCallbacks(r) }
    }

    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                state.open(uri)
                screen = 1
            }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = cameraUri
        if (ok && u != null) {
            scope.launch {
                state.open(u)
                screen = 1
            }
        }
    }

    LaunchedEffect(Unit) {
        hasProject = state.hasProject()
        if (demo != null) {
            val asset = if (demo == "cutout") "sample2.jpg" else "sample.jpg"
            val bmp = loadSample(activity, asset)
            if (bmp != null) {
                state.setBitmap(bmp, null)
                applyDemo(state, demo)
                screen = if (demo == "home") 0 else 1
            }
        } else if (incoming != null) {
            state.open(incoming)
            screen = 1
        }
        val info = Updater.check(BuildConfig.VERSION_NAME)
        if (info != null && Updater.isNewer(BuildConfig.VERSION_NAME, info.version)) update = info
    }

    if (splashDone) {
        if (screen == 1) {
            EditorScreen(
                state = state,
                version = BuildConfig.VERSION_NAME,
                demo = demo,
                onBack = {
                    screen = 0
                    hasProject = state.hasProject()
                },
                onProjectChanged = { hasProject = state.hasProject() }
            )
        } else {
            HomeScreen(
                version = BuildConfig.VERSION_NAME,
                hasProject = hasProject,
                update = update,
                updateBusy = updateBusy,
                onPick = {
                    pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onCamera = {
                    runCatching {
                        val dir = File(activity.cacheDir, "share")
                        if (!dir.exists()) dir.mkdirs()
                        val f = File(dir, "cam_" + System.currentTimeMillis() + ".jpg")
                        val uri = FileProvider.getUriForFile(activity, activity.packageName + ".fileprovider", f)
                        cameraUri = uri
                        cameraLauncher.launch(uri)
                    }
                },
                onBlank = {},
                onBlankSize = { w, h, c ->
                    state.blank(w, h, c)
                    screen = 1
                },
                onResume = {
                    if (state.loadProject()) screen = 1
                },
                onUpdate = {
                    val info = update
                    if (info != null) {
                        scope.launch {
                            updateBusy = "بنزّل…"
                            val f = Updater.download(activity, info) { p -> updateBusy = "بنزّل $p%" }
                            updateBusy = null
                            if (f != null) Updater.install(activity, f)
                        }
                    }
                }
            )
        }
    }
    if (!splashDone) {
        SplashScreen(hold = demo == "splash", onDone = { splashDone = true })
    }
}

private suspend fun loadSample(activity: ComponentActivity, name: String): Bitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            activity.assets.open(name).use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }

private suspend fun applyDemo(state: EditorState, demo: String) {
    when (demo) {
        "adjust" -> {
            state.adjust = Adjust(brightness = 0.10f, contrast = 0.18f, saturation = 0.25f, warmth = 0.15f, vignette = 0.22f)
            state.tool = Tool.ADJUST
        }
        "filters" -> {
            state.filter = FilterKind.VIVID
            state.filterIntensity = 0.9f
            state.tool = Tool.FILTER
        }
        "crop" -> {
            state.tool = Tool.CROP
            state.cropAspect = 1f
            state.crop = RectF(0.06f, 0.13f, 0.94f, 0.87f)
        }
        "text" -> {
            state.tool = Tool.TEXT
            state.addLayer(
                TextLayer(
                    text = "أهلاً بيك في Moamen Edit",
                    cy = 0.74f,
                    size = 0.075f,
                    color = 0xFFFFE9B8.toInt(),
                    font = FontKind.SERIF
                )
            )
            state.addLayer(
                TextLayer(
                    text = "عدّل صورك بسهولة",
                    cy = 0.86f,
                    size = 0.045f,
                    color = 0xFFFFFFFF.toInt(),
                    font = FontKind.SANS
                )
            )
        }
        "sticker" -> {
            state.tool = Tool.STICKER
            state.addLayer(StickerLayer(emoji = "🔥", cx = 0.22f, cy = 0.22f, scale = 0.17f))
            state.addLayer(
                ShapeLayer(
                    kind = ShapeKind.CIRCLE,
                    cx = 0.78f,
                    cy = 0.76f,
                    scale = 0.30f,
                    color = 0xFF7C5CFF.toInt(),
                    filled = false,
                    strokeWidth = 0.014f
                )
            )
        }
        "draw" -> {
            state.tool = Tool.DRAW
            val pts = ArrayList<Float>()
            var i = 0
            while (i <= 60) {
                val t = i / 60f
                pts.add(0.12f + t * 0.76f)
                pts.add(0.55f + 0.16f * kotlin.math.sin(t * 9.0).toFloat())
                i++
            }
            state.addStroke(BrushStroke(pts.toFloatArray(), 0xFFFF3B30.toInt(), 0.018f))
        }
        "cutout" -> {
            state.tool = Tool.CUTOUT
            state.removeBackground()
        }
        "layers" -> {
            state.tool = Tool.LAYERS
            state.addLayer(
                TextLayer(text = "طبقة نص", cy = 0.22f, size = 0.06f, color = 0xFFFFE9B8.toInt(), font = FontKind.SERIF)
            )
            state.addLayer(StickerLayer(emoji = "⭐", cx = 0.3f, cy = 0.55f, scale = 0.14f))
            state.addLayer(
                ShapeLayer(kind = ShapeKind.RECT, cx = 0.72f, cy = 0.72f, scale = 0.22f, color = 0xFF7C5CFF.toInt())
            )
        }
        else -> {
            state.tool = Tool.NONE
        }
    }
    state.bump()
}
