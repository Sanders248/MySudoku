package com.example.mysudoku

import android.app.Application
import android.content.Context
import androidx.datastore.dataStore
import com.example.mysudoku.data.GameRepository
import com.example.mysudoku.data.PlayerDataSerializer

private val Context.sudokuStore by dataStore(fileName = "my_sudoku.json", serializer = PlayerDataSerializer)

class SudokuApplication : Application() {
    internal val gameRepository by lazy { GameRepository(sudokuStore) }
}
