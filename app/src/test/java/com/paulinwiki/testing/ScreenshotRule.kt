package com.paulinwiki.testing

import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers

/** Coil síncrono nos testes, para as imagens aparecerem nas capturas. */
@OptIn(DelicateCoilApi::class)
fun installSyncImageLoader(context: android.content.Context) {
    SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(context)
            .coroutineContext(Dispatchers.Unconfined)
            .build(),
    )
}

fun ComposeContentTestRule.capture(name: String) {
    waitForIdle()
    onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
}


fun ComposeContentTestRule.withRole(label: String, role: androidx.compose.ui.semantics.Role) =
    onNode(
        androidx.compose.ui.test.hasText(label) and
            androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, role),
    )

/** FilterChip tem papel de Checkbox na semântica. */
fun ComposeContentTestRule.chip(label: String) = withRole(label, androidx.compose.ui.semantics.Role.Checkbox)
