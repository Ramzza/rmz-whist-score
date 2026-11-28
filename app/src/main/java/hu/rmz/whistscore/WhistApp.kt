package hu.rmz.whistscore

import android.app.Application
import hu.rmz.whistscore.data.GameRepository
import hu.rmz.whistscore.ui.AppState

class WhistApp : Application() {
    val state: AppState by lazy { AppState(GameRepository(filesDir)) }
}
