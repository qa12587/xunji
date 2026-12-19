package com.xunji.note.data

import android.content.Context

object AppGraph {
    private var repository: NoteRepository? = null

    val repo: NoteRepository
        get() = repository ?: error("AppGraph 未初始化")

    fun init(context: Context) {
        if (repository == null) {
            repository = NoteRepository(context.applicationContext).also { it.load() }
        }
    }
}
