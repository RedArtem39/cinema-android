package red.artem.cinema

import android.app.Application
import red.artem.cinema.data.ProgressStore

class CinemaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ProgressStore.init(this)
    }
}
