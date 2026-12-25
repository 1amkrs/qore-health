package com.qorehealth.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import com.qorehealth.android.ui.QoreAppRoot
import com.qorehealth.android.ui.QoreViewModel
import com.qorehealth.android.workout.RestTimerReceiver
import com.qorehealth.android.workout.WorkoutTrackingService
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {
    private val viewModel: QoreViewModel by viewModel()
    private val openWorkoutSignal = mutableIntStateOf(0)
    private val openGymSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleWorkoutIntent(intent)
        setContent {
            QoreAppRoot(
                viewModel = viewModel,
                openWorkoutSignal = openWorkoutSignal.intValue,
                openGymSignal = openGymSignal.intValue
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWorkoutIntent(intent)
    }

    private fun handleWorkoutIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(WorkoutTrackingService.EXTRA_OPEN_WORKOUT, false) == true) {
            openWorkoutSignal.intValue += 1
        }
        if (intent?.getBooleanExtra(RestTimerReceiver.EXTRA_OPEN_GYM, false) == true) {
            openGymSignal.intValue += 1
        }
    }
}
