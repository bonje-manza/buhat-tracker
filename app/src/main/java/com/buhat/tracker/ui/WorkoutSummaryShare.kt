package com.buhat.tracker.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.buhat.tracker.R
import com.buhat.tracker.domain.HistorySession
import com.buhat.tracker.domain.WeightUnit
import com.buhat.tracker.domain.formatElapsed
import com.buhat.tracker.domain.formatWeight
import com.buhat.tracker.domain.rirLabel
import com.buhat.tracker.domain.workoutSummaryTotals
import com.buhat.tracker.ui.components.label
import com.buhat.tracker.ui.screens.sideLabel
import com.buhat.tracker.ui.screens.weightAndReps
import com.buhat.tracker.ui.screens.workingPositions
import com.buhat.tracker.ui.screens.workoutDate
import com.buhat.tracker.ui.theme.BuhatBackground
import com.buhat.tracker.ui.theme.BuhatOnSurface
import com.buhat.tracker.ui.theme.BuhatOnSurfaceVariant
import com.buhat.tracker.ui.theme.BuhatOrange
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal data class WorkoutSharePage(val file: File, val description: String)

private const val WIDTH = 1080
private const val HEIGHT = 1350
private const val MARGIN = 54
private const val FOOTER_TOP = 1256
private val renderDispatcher = Dispatchers.IO.limitedParallelism(1)

private data class Line(val layout: StaticLayout, val gap: Int) {
    val height get() = layout.height + gap
}

internal suspend fun renderWorkoutPages(
    context: Context,
    workout: HistorySession,
    units: Map<String, WeightUnit>,
    globalUnit: WeightUnit,
    full: Boolean,
): List<WorkoutSharePage> = withContext(renderDispatcher) {
    fun paint(size: Float, font: Int, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        typeface = context.resources.getFont(font)
        this.color = color
    }
    val title = paint(46f, R.font.inter_extrabold, BuhatOnSurface.toArgb())
    val heading = paint(38f, R.font.inter_semibold, BuhatOnSurface.toArgb())
    val body = paint(32f, R.font.inter_regular, BuhatOnSurface.toArgb())
    val meta = paint(30f, R.font.inter_regular, BuhatOnSurfaceVariant.toArgb())
    val brand = paint(32f, R.font.inter_extrabold, BuhatOrange.toArgb())
    fun line(text: String, style: TextPaint, gap: Int) = Line(
        StaticLayout.Builder.obtain(text, 0, text.length, style, WIDTH - 2 * MARGIN)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).build(), gap,
    )
    // Names can include pasted newlines. Preserve words without letting blank lines exhaust a page.
    val whitespace = Regex("\\s+")
    val totals = workoutSummaryTotals(workout.exercises)
    val nameSnapshot = workout.templateNameSnapshot.replace(whitespace, " ")
    val header = listOf(
        line("BUHAT", brand, 10),
        line(nameSnapshot, title, 6),
        line("${workoutDate(workout.finishedAt)}   ·   ${formatElapsed(workout.startedAt, workout.finishedAt)}", meta, 12),
        line("${totals.exerciseCount} exercises   ·   ${totals.setCount} sets   ·   ${totals.reps} reps", body, 4),
        line("${formatWeight(totals.volumeKg, globalUnit)} volume", body, 20),
    )
    val shortName = TextUtils.ellipsize(nameSnapshot, heading, (WIDTH - 2 * MARGIN).toFloat(), TextUtils.TruncateAt.END)
    val continuedHeader = listOf(header.first(), line(shortName.toString(), heading, 6), header[2])
    val pages = mutableListOf<MutableList<Line>>()
    var remaining = 0
    fun newPage() {
        val rows = if (pages.isEmpty()) header else continuedHeader
        pages.add(rows.toMutableList())
        remaining = FOOTER_TOP - MARGIN - rows.sumOf { it.height }
    }
    fun add(row: Line) {
        check(row.height <= remaining) { "Workout text does not fit the page" }
        pages.last().add(row)
        remaining -= row.height
    }
    newPage()
    for (exercise in workout.exercises) {
        ensureActive()
        if (exercise.sets.isEmpty()) continue
        val name = exercise.exerciseNameSnapshot.replace(whitespace, " ")
        val label = line(name, heading, if (full) 4 else 12)
        val positions = if (full) workingPositions(exercise.sets) else emptyMap()
        val unit = units[exercise.exerciseId] ?: globalUnit
        val records = if (!full) emptyList() else exercise.sets.map { set ->
            ensureActive()
            val text = listOfNotNull(set.sideLabel(positions[set.id]), set.setType.label,
                set.weightAndReps(unit), set.rir?.let { "RIR ${rirLabel(it)}" }).joinToString("  ")
            line(text, body, 8)
        }
        if (label.height + (records.firstOrNull()?.height ?: 0) > remaining) newPage()
        add(label)
        for (record in records) {
            ensureActive()
            if (record.height > remaining) {
                newPage()
                add(line("$name (continued)", heading, 4))
            }
            add(record)
        }
    }

    val cache = File(context.cacheDir, "workout-share")
    val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
    cache.listFiles()?.filter { it.isDirectory && it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
    val directory = File(cache, UUID.randomUUID().toString())
    if (!directory.mkdirs()) throw IOException("Cannot create workout share directory")
    var complete = false
    try {
        val files = pages.mapIndexed { index, rows ->
            ensureActive()
            val footer = line("Page ${index + 1} of ${pages.size}", meta, 0)
            val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val file = File(directory, "page-${index + 1}.png")
            try {
                val canvas = Canvas(bitmap)
                canvas.drawColor(BuhatBackground.toArgb())
                canvas.translate(MARGIN.toFloat(), MARGIN.toFloat())
                canvas.save()
                for (row in rows) {
                    row.layout.draw(canvas)
                    canvas.translate(0f, row.height.toFloat())
                }
                canvas.restore()
                canvas.translate(0f, (FOOTER_TOP - MARGIN).toFloat())
                footer.layout.draw(canvas)
                file.outputStream().buffered().use {
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("PNG write failed")
                }
            } finally {
                bitmap.recycle()
            }
            WorkoutSharePage(file, (rows + footer).joinToString("\n") { it.layout.text })
        }
        ensureActive()
        complete = true
        files
    } finally {
        if (!complete) directory.deleteRecursively()
    }
}

internal suspend fun workoutShareChooser(context: Context, pages: List<WorkoutSharePage>): Intent =
    withContext(Dispatchers.IO) {
        val directory = pages.first().file.parentFile!!
        val uris = pages.mapTo(ArrayList()) {
            if (!it.file.isFile || it.file.length() == 0L) throw IOException("Missing workout image")
            FileProvider.getUriForFile(context, "${context.packageName}.workout-share", it.file)
        }
        val send = Intent().apply {
            type = "image/png"
            if (uris.size == 1) {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_STREAM, uris.first())
            } else {
                action = Intent.ACTION_SEND_MULTIPLE
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
            clipData = ClipData.newUri(context.contentResolver, "Workout", uris.first()).also { clip ->
                uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (send.resolveActivity(context.packageManager) == null) throw ActivityNotFoundException()
        directory.setLastModified(System.currentTimeMillis())
        Intent.createChooser(send, "Share workout")
    }
