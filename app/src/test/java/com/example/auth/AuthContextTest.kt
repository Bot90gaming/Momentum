package com.example.auth

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthContextTest {
    @Test
    fun findsActivityThroughNestedContextWrappers() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val context = ContextWrapper(ContextWrapper(activity))

        assertSame(activity, context.findActivity())
    }

    @Test
    fun returnsNullWhenContextChainHasNoActivity() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        assertNull(context.findActivity())
    }
}
