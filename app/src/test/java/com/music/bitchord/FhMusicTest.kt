package com.music.bitchord

import com.music.bitchord.data.AppUpdateChecker
import com.music.bitchord.data.settings.AppSettings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class FhMusicTest {

    @Test
    fun folderName_dropsWhatAFileSystemRefuses() {
        assertEquals("Moja muzyka", AppSettings.cleanFolderName("  Moja/muzyka. "))
        assertEquals("a b", AppSettings.cleanFolderName("a%:*b"))
        assertEquals("FH Music", AppSettings.cleanFolderName(" ../ "))
        assertEquals("FH Music", AppSettings.cleanFolderName(""))
    }

    /** Aplikacja jest tylko po polsku: żadnych innych katalogów z tekstami ani wpisów w systemie. */
    @Test
    fun polishIsTheOnlyLanguage() {
        val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }
        val translated = res.listFiles()!!.filter { it.name.startsWith("values-") && File(it, "strings.xml").exists() }
        assertEquals(emptyList<File>(), translated)
        val locales = Regex("""android:name="([^"]+)"""").findAll(File(res, "xml/locales_config.xml").readText())
        assertEquals(listOf("pl"), locales.map { it.groupValues[1] }.toList())
    }

    /** Nazwy z tools/zbierz-apk.sh muszą pasować do tego, czego szuka aktualizator. */
    @Test
    fun updater_findsTheApkForThisPhone() {
        fun asset(name: String) = """{"name":"$name","browser_download_url":"https://x/$name","state":"uploaded"}"""
        val release = Json.parseToJsonElement(
            """{"assets":[${asset("FHMusic-v1.0.1.apk")},${asset("FHMusic-v1.0.1_arm64-v8a.apk")}]}""",
        ).jsonObject
        fun pick(abi: String, prefix: String = BuildConfig.UPDATE_APK_PREFIX) =
            AppUpdateChecker.selectUpdateApk(release, listOf(abi), prefix)?.name
        assertEquals("FHMusic-v1.0.1_arm64-v8a.apk", pick("arm64-v8a"))
        assertEquals("FHMusic-v1.0.1.apk", pick("x86"))
        assertNull(pick("arm64-v8a", "BitChord-"))
    }
}
