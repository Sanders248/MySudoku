package com.example.mysudoku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.mysudoku.ui.SudokuApp
import com.example.mysudoku.ui.SudokuViewModel

class MainActivity : ComponentActivity() {
    private val sudokuViewModel by viewModels<SudokuViewModel> {
        viewModelFactory {
            initializer { SudokuViewModel((application as SudokuApplication).gameRepository) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SudokuApp(sudokuViewModel) { darkTheme ->
                val systemBars = WindowCompat.getInsetsController(window, window.decorView)
                systemBars.isAppearanceLightStatusBars = !darkTheme
                systemBars.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
}
