package app.tictune.timeannouncer

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/**
 * Desde Android 11 la app solo ve los motores de voz si su manifiesto lo pide en `<queries>`
 * (documentación de [TextToSpeech]). Ningún test con el motor falso lo notaría, así que se mira
 * el manifiesto ya fusionado que va dentro del APK.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TtsManifestTest {

    @Test
    fun `el manifiesto pide ver los motores de voz`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var packageName: String? = null
        val queriedActions = mutableListOf<String?>()

        context.assets.openXmlResourceParser("AndroidManifest.xml").use { parser ->
            val path = mutableListOf<String>()
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                when (parser.eventType) {
                    XmlPullParser.START_TAG -> {
                        path += parser.name
                        if (path == listOf("manifest")) {
                            packageName = parser.getAttributeValue(null, "package")
                        }
                        if (path == listOf("manifest", "queries", "intent", "action")) {
                            queriedActions += parser.getAttributeValue(ANDROID_NAMESPACE, "name")
                        }
                    }
                    XmlPullParser.END_TAG -> path.removeAt(path.lastIndex)
                }
            }
        }

        assertEquals(context.packageName, packageName)
        assertTrue(
            "acciones declaradas en <queries>: $queriedActions",
            TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE in queriedActions,
        )
    }

    private companion object {
        const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
    }
}
