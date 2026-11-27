package com.flex.tile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.flex.ui.theme.FlexTheme
import com.flex.widget.QuickActionsActionHandler
import com.flex.widget.QuickActionsSheetContent
import com.flex.widget.configureQuickActionWindowOnCreate
import com.flex.widget.disableQuickActionCloseTransition
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class QuickSettingsDialogActivity : ComponentActivity() {

    @Inject lateinit var actionHandler: QuickActionsActionHandler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureQuickActionWindowOnCreate()

        setContent {
            FlexTheme {
                val currentState by actionHandler.widgetStateFlow.collectAsState(initial = null)
                QuickActionsSheetContent(
                    state = currentState,
                    onLocationClick = { location ->
                        val state = currentState ?: return@QuickActionsSheetContent
                        lifecycleScope.launch {
                            actionHandler.handleLocationAction(
                                this@QuickSettingsDialogActivity,
                                state,
                                location
                            )
                            finish()
                        }
                    },
                    onPauseResumeClick = { isPaused ->
                        lifecycleScope.launch {
                            actionHandler.handlePauseResumeAction(
                                this@QuickSettingsDialogActivity,
                                isPaused
                            )
                            finish()
                        }
                    },
                    onStopClick = {
                        lifecycleScope.launch {
                            actionHandler.handleStopAction(this@QuickSettingsDialogActivity)
                            finish()
                        }
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }

    override fun finish() {
        super.finish()
        disableQuickActionCloseTransition()
    }
}
