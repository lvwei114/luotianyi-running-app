package com.luotianyi.running.nativeapp.domain

/** Goal time/distance belongs to MAIN only. This class never estimates recorded distance. */
enum class WorkoutSection(val label: String) { NONE(""), WARMUP("热身"), MAIN("主体跑步"), COOLDOWN("放松"), DONE("已结束") }

data class GoalProgress(
    val section: WorkoutSection = WorkoutSection.WARMUP,
    val elapsedMs: Long = 0,
    val warmupMs: Long = 0, val mainMs: Long = 0, val cooldownMs: Long = 0,
    val warmupMeters: Double = 0.0, val mainMeters: Double = 0.0, val cooldownMeters: Double = 0.0,
    val sectionRemainingMs: Long = 0, val etaMs: Long? = null,
    val completed: Boolean = false,
)

class GoalTimeline(
    private val targetMs: Long,
    private val targetMeters: Double,
    warmupMs: Long,
    private val cooldownMs: Long,
) {
    private var warmEnd = warmupMs
    private var mainEnd: Long? = null
    private var warmMeters: Double? = null
    private var mainEndMeters: Double? = null
    private var lastMeters = 0.0
    private var mainStage = 1
    private var speed: Double? = null
    private val points = ArrayDeque<Pair<Long, Double>>()
    private var lastEtaUpdate = -10_000L
    var progress = GoalProgress(sectionRemainingMs = warmupMs); private set

    init { require((targetMs > 0) xor (targetMeters > 0)); require(warmupMs >= 0 && cooldownMs >= 0) }

    fun resetEta() { points.clear(); speed = null; lastEtaUpdate = -10_000L }

    fun advance(elapsedMs: Long, meters: Double, gpsFresh: Boolean): GoalProgress {
        val elapsed = elapsedMs.coerceAtLeast(progress.elapsedMs)
        lastMeters = meters.takeIf { it.isFinite() }?.coerceAtLeast(lastMeters) ?: lastMeters
        if (elapsed >= warmEnd && warmMeters == null) warmMeters = lastMeters
        val mainDistance = (lastMeters - (warmMeters ?: lastMeters)).coerceAtLeast(0.0)
        if (warmMeters != null && mainEnd == null) {
            if (targetMs > 0 && elapsed >= warmEnd + targetMs) mainEnd = warmEnd + targetMs
            if (targetMeters > 0 && mainDistance >= targetMeters) mainEnd = elapsed
            if (mainEnd != null) mainEndMeters = lastMeters
        }
        val end = mainEnd
        val effective = if (end != null) elapsed.coerceAtMost(end + cooldownMs) else elapsed
        val done = end != null && effective >= end + cooldownMs
        val section = when { done -> WorkoutSection.DONE; end != null -> WorkoutSection.COOLDOWN; elapsed < warmEnd -> WorkoutSection.WARMUP; else -> WorkoutSection.MAIN }
        if (!gpsFresh || section != WorkoutSection.MAIN) resetEta()
        else if (elapsed - lastEtaUpdate >= 10_000) {
            lastEtaUpdate = elapsed
            if (points.lastOrNull()?.let { elapsed - it.first > 15_000 } == true) resetEta()
            lastEtaUpdate = elapsed
            points.addLast(elapsed to mainDistance)
            while (points.size > 1 && elapsed - points.first().first > 120_000) points.removeFirst()
            val first = points.first()
            if (elapsed - first.first >= 30_000) {
                val measured = (mainDistance - first.second) / ((elapsed - first.first) / 1000.0)
                speed = if (measured > .5) speed?.let { .2 * measured + .8 * it } ?: measured else null
            }
        }
        val eta = if (targetMeters > 0 && section == WorkoutSection.MAIN && gpsFresh)
            speed?.let { ((targetMeters-mainDistance).coerceAtLeast(0.0)/it*1000).toLong() } else null
        progress = GoalProgress(section, effective,
            minOf(effective, warmEnd), (minOf(effective, end ?: effective) - warmEnd).coerceAtLeast(0),
            if (end == null) 0 else (effective-end).coerceAtLeast(0),
            warmMeters ?: lastMeters, (mainEndMeters ?: lastMeters)-(warmMeters ?: lastMeters),
            if (mainEndMeters == null) 0.0 else lastMeters-mainEndMeters!!,
            when(section) { WorkoutSection.WARMUP -> warmEnd-effective; WorkoutSection.MAIN -> if(targetMs>0)(targetMs-(effective-warmEnd)).coerceAtLeast(0) else 0; WorkoutSection.COOLDOWN -> (end!!+cooldownMs-effective).coerceAtLeast(0); else -> 0 },
            eta, end != null)
        return progress
    }

    fun skipWarmup() { if(progress.section == WorkoutSection.WARMUP) { warmEnd=progress.elapsedMs; warmMeters=lastMeters; resetEta() } }

    fun stageIndex(): Int = when(progress.section) {
        WorkoutSection.WARMUP -> 0
        WorkoutSection.MAIN -> {
            val ratio = if(targetMs>0)progress.mainMs.toDouble()/targetMs else progress.mainMeters/targetMeters
            if(ratio >= .7)mainStage=2
            mainStage
        }
        else -> 3
    }
}
