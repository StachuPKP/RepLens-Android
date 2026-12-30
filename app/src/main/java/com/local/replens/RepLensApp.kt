package com.local.replens

import android.app.Application
import com.local.replens.core.HapticsHelper
import com.local.replens.data.local.ActiveWorkoutStore
import com.local.replens.data.network.SupabaseModule

class RepLensApp : Application() {

    lateinit var haptics: HapticsHelper
        private set

    lateinit var workoutStore: ActiveWorkoutStore
        private set

    override fun onCreate() {
        super.onCreate()
        SupabaseModule.init(this)
        haptics = HapticsHelper(this)
        workoutStore = ActiveWorkoutStore(this)
    }
}
