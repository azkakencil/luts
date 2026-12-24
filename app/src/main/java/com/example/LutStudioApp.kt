package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import com.example.data.cloud.CloudLutRepository
import com.example.data.local.LutDatabase
import com.example.data.local.PreferencesManager
import com.example.data.preview.LutPreviewEngine
import com.example.data.repository.LutRepository
import com.example.data.repository.ProjectRepository
import com.example.data.repository.ReferenceRepository
import com.example.ui.components.FilmStripCache

class AppContainer(application: Application) {
    val database: LutDatabase = LutDatabase.getInstance(application)
    val preferencesManager: PreferencesManager = PreferencesManager(application)
    val previewEngine: LutPreviewEngine = LutPreviewEngine(application)
    val cloudLutRepository: CloudLutRepository = CloudLutRepository(application)
    val projectRepository: ProjectRepository = ProjectRepository(database.editProjectDao())
    val referenceRepository: ReferenceRepository = ReferenceRepository(application, database.referencePhotoDao())
    val lutRepository: LutRepository = LutRepository(
        context = application,
        dao = database.lutDao(),
        previewEngine = previewEngine,
        cloudRepository = cloudLutRepository
    )
}

class LutStudioApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            FilmStripCache.clear()
        }
    }
}
