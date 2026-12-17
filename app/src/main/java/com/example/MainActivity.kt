package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import com.example.ui.GojeyAppRoot
import com.example.ui.theme.GojeyEqubTheme
import com.example.ui.viewmodel.GojeyEqubViewModel

class MainActivity : FragmentActivity() {

    private val viewModel: GojeyEqubViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GojeyEqubTheme {
                GojeyAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkAutoLockOnResume()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        viewModel.securityManager.recordUserActivity()
    }
}
