package com.opencode.habitflow

import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.opencode.habitflow.sync.SyncManager
import com.opencode.habitflow.sync.SyncScheduler
import com.opencode.habitflow.ui.HabitFlowRoot
import com.opencode.habitflow.ui.HabitViewModel
import com.opencode.habitflow.ui.screens.AppLockScreen
import com.opencode.habitflow.ui.theme.HabitFlowTheme
import com.opencode.habitflow.util.AppLock
import com.opencode.habitflow.widget.HabitWidgetProvider

class MainActivity : ComponentActivity() {

    private var onCredentialUnlocked: (() -> Unit)? = null

    private val credentialLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            onCredentialUnlocked?.invoke()
        } else {
            Toast.makeText(this, "Não foi possível confirmar sua identidade", Toast.LENGTH_SHORT).show()
        }
        onCredentialUnlocked = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        boostRefreshRate()
        setContent {
            val viewModel: HabitViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val appIcon by viewModel.appIcon.collectAsStateWithLifecycle()
            val lockEnabled by viewModel.lockEnabled.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            var unlocked by rememberSaveable { mutableStateOf(false) }
            var backgroundAt by rememberSaveable { mutableLongStateOf(0L) }
            var lockMessage by remember { mutableStateOf<String?>(null) }
            val activity = this
            var deviceSecure by remember { mutableStateOf(AppLock.isDeviceSecure(activity)) }
            val effectiveLock = lockEnabled == true && deviceSecure
            val biometricAvailable = remember { AppLock.hasBiometric(activity) }

            DisposableEffect(lifecycleOwner, lockEnabled) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> backgroundAt = SystemClock.elapsedRealtime()
                        Lifecycle.Event.ON_START -> {
                            deviceSecure = AppLock.isDeviceSecure(activity)
                            if (lockEnabled == true && backgroundAt > 0 &&
                                SystemClock.elapsedRealtime() - backgroundAt >= 30_000L
                            ) {
                                unlocked = false
                            }
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            SideEffect {
                if (lockEnabled == true) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            HabitFlowTheme(themeMode) {
                when {
                    lockEnabled == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        )
                    }
                    effectiveLock && !unlocked -> {
                        AppLockScreen(
                            appEmoji = appIcon.emoji,
                            biometricAvailable = biometricAvailable,
                            message = lockMessage,
                            onBiometric = {
                                lockMessage = null
                                val started = AppLock.authenticateBiometric(activity) { ok, _ ->
                                    if (ok) {
                                        unlocked = true
                                        lockMessage = null
                                    }
                                }
                                if (!started) {
                                    lockMessage = "Biometria indisponível. Use o PIN do aparelho."
                                }
                            },
                            onPin = {
                                lockMessage = null
                                val intent = AppLock.credentialIntent(activity)
                                if (intent == null) {
                                    lockMessage = "Configure um PIN, padrão ou senha no aparelho."
                                } else {
                                    onCredentialUnlocked = {
                                        unlocked = true
                                        lockMessage = null
                                    }
                                    runCatching { credentialLauncher.launch(intent) }
                                        .onFailure {
                                            lockMessage = "Não foi possível abrir a confirmação do aparelho."
                                        }
                                }
                            },
                        )
                    }
                    else -> HabitFlowRoot(viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        runCatching {
            (application as HabitFlowApp).repository.refreshAsync()
            HabitWidgetProvider.refresh(this)
            if (SyncManager(this).isConfigured()) SyncScheduler.schedule(this)
        }
    }

    private fun boostRefreshRate() {
        try {
            val d = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay
            d?.supportedModes?.maxByOrNull { it.refreshRate }?.let {
                window.attributes = window.attributes.apply { preferredDisplayModeId = it.modeId }
            }
        } catch (_: Throwable) {
        }
    }
}
