package com.flex.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.flex.ui.theme.FlexTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class FlexQuickActionsDialogActivity : ComponentActivity() {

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
                                this@FlexQuickActionsDialogActivity,
                                state,
                                location
                            )
                            finish()
                        }
                    },
                    onPauseResumeClick = { isPaused ->
                        lifecycleScope.launch {
                            actionHandler.handlePauseResumeAction(
                                this@FlexQuickActionsDialogActivity,
                                isPaused
                            )
                            finish()
                        }
                    },
                    onStopClick = {
                        lifecycleScope.launch {
                            actionHandler.handleStopAction(this@FlexQuickActionsDialogActivity)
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
