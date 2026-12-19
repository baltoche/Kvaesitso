package de.mm20.launcher2.searchactions.actions

import android.content.ComponentName
import android.content.Intent
import de.mm20.launcher2.searchactions.CustomIntentTarget
import de.mm20.launcher2.searchactions.TextClassificationResult
import de.mm20.launcher2.searchactions.builders.CustomIntentActionBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CustomIntentActionTest {
    private val context = RuntimeEnvironment.getApplication()
    private val component = ComponentName("com.termux", "com.termux.app.RunCommandService")

    @Test
    fun activityTargetKeepsLegacyBehavior() {
        val action = CustomIntentAction(
            label = "SSH",
            query = "ssh plop@test",
            queryKey = COMMAND_STDIN,
            baseIntent = Intent().setComponent(component),
        )

        action.start(context)

        val shadow = shadowOf(context)
        val started = shadow.nextStartedActivity
        assertNotNull(started)
        assertEquals(component, started.component)
        assertEquals("ssh plop@test", started.getStringExtra(COMMAND_STDIN))
        assertTrue((started.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
        assertNull(shadow.nextStartedService)
    }

    @Test
    fun serviceTargetStartsServiceWithoutActivityFlags() {
        val action = CustomIntentAction(
            label = "SSH",
            query = "ssh plop@test",
            queryKey = COMMAND_STDIN,
            baseIntent = Intent().setComponent(component),
            target = CustomIntentTarget.Service,
        )

        action.start(context)

        val shadow = shadowOf(context)
        val started = shadow.nextStartedService
        assertNotNull(started)
        assertEquals(component, started.component)
        assertEquals("ssh plop@test", started.getStringExtra(COMMAND_STDIN))
        assertTrue((started.flags and Intent.FLAG_ACTIVITY_NEW_TASK) == 0)
        assertNull(shadow.nextStartedActivity)
    }

    @Test
    fun termuxBuilderResolvesCaptureAndStartsService() {
        val action = termuxBuilder().build(
            context,
            TextClassificationResult(text = "ssh plop@test"),
        )
        assertNotNull(action)

        action!!.start(context)

        val started = shadowOf(context).nextStartedService
        assertNotNull(started)
        assertEquals("com.termux.RUN_COMMAND", started.action)
        assertEquals(component, started.component)
        assertEquals("ssh plop@test", started.getStringExtra(COMMAND_STDIN))
        assertEquals("\$PREFIX/bin/bash", started.getStringExtra(COMMAND_PATH))
        assertFalse(started.getBooleanExtra(COMMAND_BACKGROUND, true))
        assertEquals("0", started.getStringExtra(COMMAND_SESSION_ACTION))
    }

    @Test
    fun termuxBuilderHidesActionWhenRegexDoesNotMatch() {
        val action = termuxBuilder().build(
            context,
            TextClassificationResult(text = "ls"),
        )

        assertNull(action)
        assertNull(shadowOf(context).nextStartedService)
    }

    @Test
    fun targetSerializationDefaultsToActivity() {
        assertEquals(CustomIntentTarget.Activity, CustomIntentTarget.fromInt(null))
        assertEquals(CustomIntentTarget.Activity, CustomIntentTarget.fromInt(0))
        assertEquals(CustomIntentTarget.Activity, CustomIntentTarget.fromInt(42))
        assertEquals(CustomIntentTarget.Service, CustomIntentTarget.fromInt(1))
        assertEquals(0, CustomIntentTarget.Activity.toInt())
        assertEquals(1, CustomIntentTarget.Service.toInt())
    }

    private fun termuxBuilder() = CustomIntentActionBuilder(
        label = "SSH",
        queryKey = COMMAND_STDIN,
        queryTemplate = "ssh \${g1}",
        baseIntent = Intent()
            .setAction("com.termux.RUN_COMMAND")
            .setComponent(component)
            .putExtra(COMMAND_PATH, "\$PREFIX/bin/bash")
            .putExtra(COMMAND_BACKGROUND, false)
            .putExtra(COMMAND_SESSION_ACTION, "0"),
        queryRegex = "^ssh\\s+(.+)$",
        target = CustomIntentTarget.Service,
    )

    companion object {
        private const val COMMAND_STDIN = "com.termux.RUN_COMMAND_STDIN"
        private const val COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
        private const val COMMAND_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
        private const val COMMAND_SESSION_ACTION = "com.termux.RUN_COMMAND_SESSION_ACTION"
    }
}
