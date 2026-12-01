package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.QfAiAgentService
import com.example.data.remote.FarmRepository
import com.example.data.remote.WorkerGatewayClient
import com.example.data.telemetry.SystemTelemetryProvider
import com.example.security.CredentialVault
import com.example.security.configureAppCheck
import com.example.ui.QfCloudApp
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.QfCloudTheme
import com.example.ui.viewmodel.QfCloudViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            QfCloudRoot()
        }
    }
}

@Composable
private fun QfCloudRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        QfCloudTheme(darkTheme = true) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: QfCloudViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        QfCloudViewModel(
                            repository = FarmRepository(db),
                            currentUserId = uid,
                            telemetryProvider = SystemTelemetryProvider(app),
                            credentialVault = CredentialVault(app),
                            workerGatewayClient = WorkerGatewayClient(),
                            aiAgentService = QfAiAgentService()
                        )
                    }
                }
            )
            QfCloudApp(
                viewModel = viewModel,
                onSignedOut = { currentUser = null }
            )
        }
    }
}
