package com.storyverse.ai.data

data class MediaEntry(
    val path: String,
    val name: String,
    val kind: String,
    val projectId: Long?,
    val projectTitle: String,
    val modifiedAt: Long
)
