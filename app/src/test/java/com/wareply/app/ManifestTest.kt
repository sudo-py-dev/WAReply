package com.wareply.app

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class ManifestTest {
    // Screens are edge to edge and place their own keyboard padding. Without adjustResize the system
    // also pans the whole window, which pushes the top bar and content under the status bar.
    @Test fun `the main activity resizes for the keyboard instead of panning`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val main = manifest.substringAfter("android:name=\".MainActivity\"").substringBefore(">")
        assertTrue(main.contains("android:windowSoftInputMode=\"adjustResize\""))
    }
}
