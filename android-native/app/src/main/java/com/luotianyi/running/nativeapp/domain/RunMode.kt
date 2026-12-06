package com.luotianyi.running.nativeapp.domain

enum class RunMode(val label: String, val description: String) {
    GUIDE("跟天依跑", "按歌单时长分配热身、主体和放松"),
    FOLLOW("天依跟你跑", "稳定节拍陪跑，心率独立提醒"),
    DISTANCE("定距离跑", "主体距离单独累计，热身与放松另记"),
    CUSTOM("自定义 BPM", "按你设定的固定节奏"),
    TIMED("定时跑", "主体 5–60 分钟，热身与放松另记");

    val hasGoal get() = this == TIMED || this == DISTANCE

    companion object {
        fun fromStored(value: String?) = entries.firstOrNull { it.name == value } ?: GUIDE
    }
}
