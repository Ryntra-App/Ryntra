package com.ryntra.mobile.ui.dashboard.project.versions

import com.ryntra.mobile.platform.readVersionUploads as readVersionUploadsFromPlatform
import com.ryntra.shared.model.ProjectFileUpload
import java.io.File

/**
 * Desktop port: reads files chosen through the system file dialog into
 * uploads, enforcing the shared upload limit. The streaming reader lives in
 * com.ryntra.mobile.platform.
 */
internal suspend fun readVersionUploads(
    files: List<File>,
    existingFiles: List<ProjectFileUpload>,
): Result<List<ProjectFileUpload>> =
    readVersionUploadsFromPlatform(files, existingFiles)
