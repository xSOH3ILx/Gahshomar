package com.soh3il.calendar

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import com.soh3il.core.database.preferences.UserPreferences
import com.soh3il.core.scheduler.LiveIconHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class LiveIconHelperTest {

    private val context get() = RuntimeEnvironment.getApplication()

    private val aliases: List<ComponentName>
        get() = buildList {
            add(ComponentName(context, "com.soh3il.calendar.DefaultLauncherAlias"))
            for (day in 1..31) add(ComponentName(context, "com.soh3il.calendar.Day$day"))
        }

    private fun enabledAliases(): List<ComponentName> {
        val manager = context.packageManager
        return aliases.filter { alias ->
            val state = manager.getComponentEnabledSetting(alias)
            if (alias.className.endsWith(".DefaultLauncherAlias")) {
                state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            } else {
                state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            }
        }
    }

    @Test
    fun healsDamagedAliasStateToExactlyOneLauncherEntry() {
        val manager = context.packageManager
        aliases.forEach { alias ->
            manager.setComponentEnabledSetting(
                alias,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
        UserPreferences.setLiveIconEnabled(context, true)

        LiveIconHelper.validateAndHealLauncherAliases(context)

        assertEquals(1, enabledAliases().size)
    }

    @Test
    fun disablingLiveIconLeavesOnlyTheDefaultAlias() {
        UserPreferences.setLiveIconEnabled(context, false)

        LiveIconHelper.validateAndHealLauncherAliases(context)

        val enabled = enabledAliases()
        assertEquals(1, enabled.size)
        assertEquals("com.soh3il.calendar.DefaultLauncherAlias", enabled.single().className)
    }
}
