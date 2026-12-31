package app.voelgids

import android.app.Application
import android.content.Context
import app.voelgids.data.Store

class VoelgidsApp : Application() {
    val store by lazy { Store(this) }
}

val Context.store: Store get() = (applicationContext as VoelgidsApp).store
