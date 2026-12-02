package com.xgames

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.xgames.core.engine.GameHostContext
import com.xgames.core.engine.GameScoreStore
import com.xgames.core.engine.HapticsHelper
import com.xgames.core.engine.SynthAudioEngine
import com.xgames.core.theme.XGamesTheme
import com.xgames.hub.ArcadeHubScreen
import com.xgames.registry.GameRegistry

class MainActivity : ComponentActivity() {
    private lateinit var scoreStore: GameScoreStore
    private lateinit var audioEngine: SynthAudioEngine
    private lateinit var hapticsHelper: HapticsHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        scoreStore = GameScoreStore(this)
        audioEngine = SynthAudioEngine(scoreStore)
        hapticsHelper = HapticsHelper(this, scoreStore)

        setContent {
            XGamesTheme {
                var activeGameId by remember { mutableStateOf<String?>(null) }

                BackHandler(enabled = activeGameId != null) {
                    activeGameId = null
                }

                Crossfade(
                    targetState = activeGameId,
                    animationSpec = tween(durationMillis = 220),
                    label = "xGamesRouter"
                ) { gameId ->
                    val game = gameId?.let { GameRegistry.findById(it) }
                    val screen = game?.screen
                    if (game != null && screen != null) {
                        val host = remember(game.id) {
                            GameHostContext(
                                scoreStore = scoreStore,
                                audio = audioEngine,
                                haptics = hapticsHelper,
                                onExitToHub = { activeGameId = null }
                            )
                        }
                        screen(host)
                    } else {
                        ArcadeHubScreen(
                            scoreStore = scoreStore,
                            onLaunchGame = { selected ->
                                if (selected.isPlayable && selected.screen != null) {
                                    hapticsHelper.tick()
                                    activeGameId = selected.id
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        audioEngine.release()
    }
}
