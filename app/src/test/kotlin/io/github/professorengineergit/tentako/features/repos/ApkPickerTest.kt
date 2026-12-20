package io.github.professorengineergit.tentako.features.repos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApkPickerTest {
    private val phone = listOf("arm64-v8a", "armeabi-v7a", "armeabi")

    @Test fun readsAbiFromNames() {
        assertEquals("arm64-v8a", ApkPicker.abiOf("app-arm64-v8a-release.apk"))
        assertEquals("x86_64", ApkPicker.abiOf("app_x86_64.apk"))
        assertEquals("x86", ApkPicker.abiOf("app-x86.apk"))
        assertEquals("armeabi-v7a", ApkPicker.abiOf("Foo-armv7.apk"))
        assertNull(ApkPicker.abiOf("app-universal-release.apk"))
    }

    @Test fun picksTheMainAbi() {
        val names = listOf("a-x86.apk", "a-armeabi-v7a.apk", "a-arm64-v8a.apk", "a-universal.apk", "notes.txt")
        assertEquals("a-arm64-v8a.apk", ApkPicker.best(names, { it }, phone))
    }

    @Test fun fallsBackToUniversalThenOtherSupported() {
        assertEquals("a-universal.apk", ApkPicker.best(listOf("a-x86.apk", "a-universal.apk", "a-armeabi-v7a.apk"), { it }, phone))
        assertEquals("a-armeabi-v7a.apk", ApkPicker.best(listOf("a-x86.apk", "a-armeabi-v7a.apk"), { it }, phone))
        assertNull(ApkPicker.best(listOf("a-x86.apk", "a-x86_64.apk"), { it }, phone))
        assertNull(ApkPicker.best(listOf("source.zip"), { it }, phone))
    }

    @Test fun prefersReleaseOverDebug() {
        assertEquals("a-release.apk", ApkPicker.best(listOf("a-debug.apk", "a-release.apk"), { it }, phone))
    }
}
