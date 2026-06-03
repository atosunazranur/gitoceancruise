package com.info.oceancruise.activities

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.info.oceancruise.data.CharacterType
import com.info.oceancruise.core.GameView
import com.info.oceancruise.managers.DataManager

class MainActivity : AppCompatActivity() {
    private lateinit var gameView: GameView
    private lateinit var dataManager: DataManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Geri tuşunu engelle — uygulamayı kapat, menüye gitme
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finishAffinity()
            }
        })

        dataManager = DataManager(this)
        val karakterAdi = intent.getStringExtra("CHAR_TYPE") ?: "TERS"
        val seciliTip = try {
            CharacterType.valueOf(karakterAdi)
        } catch (e: IllegalArgumentException) {
            CharacterType.TERS
        }
        gameView = GameView(this, seciliTip)
        setContentView(gameView)
    }

    override fun onPause() {
        super.onPause()
        if (::gameView.isInitialized) {
            gameView.pause()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::gameView.isInitialized) {
            gameView.resume()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::gameView.isInitialized) {
            gameView.temizle()
        }
    }
}