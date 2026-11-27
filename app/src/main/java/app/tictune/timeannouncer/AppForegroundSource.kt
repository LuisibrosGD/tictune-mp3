package app.tictune.timeannouncer

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Seam sobre el ciclo de vida de las pantallas, para probar sin actividades reales. */
fun interface AppForegroundSource {
    /** Emite cada vez que una pantalla de la app vuelve al frente, mientras se recoge. */
    fun returnsToForeground(): Flow<Unit>
}

/**
 * Escucha `onActivityResumed` desde la `Application`. A diferencia de `ON_START`, también avisa
 * si lo que tapaba la app era un diálogo (el instalador de algunos motores de voz).
 */
@Singleton
class ActivityAppForegroundSource @Inject constructor(
    @ApplicationContext context: Context,
) : AppForegroundSource {

    private val application = context.applicationContext as Application

    override fun returnsToForeground(): Flow<Unit> = callbackFlow {
        val callbacks = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                trySend(Unit)
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        }
        application.registerActivityLifecycleCallbacks(callbacks)
        awaitClose { application.unregisterActivityLifecycleCallbacks(callbacks) }
    }
}
