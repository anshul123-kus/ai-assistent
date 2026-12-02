package com.personal.jarvis

import android.app.Application
import com.personal.jarvis.core.ai.GeminiLiveClient
import com.personal.jarvis.core.ai.GeminiRestClient
import com.personal.jarvis.core.data.MemoryDatabase
import com.personal.jarvis.core.data.UserConfigStore
import com.personal.jarvis.core.skills.SkillCatalog
import com.personal.jarvis.core.skills.SkillRegistry
import com.personal.jarvis.core.voice.LiveAudioEngine
import com.personal.jarvis.core.voice.TtsHelper

class JarvisApp : Application() {

    lateinit var configStore: UserConfigStore
        private set
    lateinit var memoryDb: MemoryDatabase
        private set
    lateinit var skillRegistry: SkillRegistry
        private set
    lateinit var audioEngine: LiveAudioEngine
        private set
    lateinit var liveClient: GeminiLiveClient
        private set
    lateinit var restClient: GeminiRestClient
        private set
    lateinit var ttsHelper: TtsHelper
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        configStore = UserConfigStore(this)
        memoryDb = MemoryDatabase(this)
        skillRegistry = SkillCatalog.buildRegistry(memoryDb)
        audioEngine = LiveAudioEngine()
        liveClient = GeminiLiveClient(this, skillRegistry, memoryDb, audioEngine)
        restClient = GeminiRestClient(this, skillRegistry, memoryDb)
        ttsHelper = TtsHelper(this)
    }

    companion object {
        lateinit var instance: JarvisApp
            private set
    }
}
