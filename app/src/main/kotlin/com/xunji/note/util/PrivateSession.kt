package com.xunji.note.util

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 私密空间的「解锁状态」。
 *
 * 以前这个状态是 `PrivateNotesScreen` 里的 `remember` —— 只活在这一次进页面，
 * 切后台再回来还是解锁的（页面没被销毁的话），别人拿过去就看到了。
 *
 * 提到这里当进程级状态，是为了做到三件事：
 *  · **切后台自动上锁**：`MainActivity.onStop` 里直接 [lock]（不依赖 Compose 还活着）；
 *  · **一键立即锁定**：页面顶栏那颗锁按钮直接 [lock]；
 *  · **防截屏**：开着的时候窗口加 `FLAG_SECURE`（见 XunjiApp），
 *    这样系统截图、录屏、最近任务里的缩略图都拍不到内容。
 */
object PrivateSession {

    /** 是否已经通过验证。 */
    var unlocked by mutableStateOf(false)
        private set

    fun unlock() {
        unlocked = true
    }

    fun lock() {
        unlocked = false
    }
}
