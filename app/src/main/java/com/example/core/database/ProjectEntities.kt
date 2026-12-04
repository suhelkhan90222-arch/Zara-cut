package com.example.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val aspectRatio: String,
    val resolution: String,
    val frameRate: Int,
    val durationMs: Long,
    val thumbnailPath: String?,
    val timelineManifestJson: String,
    val createdAt: Long,
    val updatedAt: Long,
    val hasPendingRecovery: Boolean,
    val isCloudSynced: Boolean
)

@Entity(
    tableName = "project_versions",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ProjectVersionEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val label: String,
    val snapshotJson: String,
    val createdAt: Long
)
