package com.beluuwuleo.itemappraiser

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.beluuwuleo.itemappraiser.ui.ItemAppraiserApp
import com.beluuwuleo.itemappraiser.ui.theme.ItemAppraiserTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ItemAppraiserTheme {
                ItemAppraiserApp(viewModel)
            }
        }
    }
}
