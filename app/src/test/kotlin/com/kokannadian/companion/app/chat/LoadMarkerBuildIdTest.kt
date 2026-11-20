package com.kokannadian.companion.app.chat

import com.kokannadian.companion.chat.llm.LoadMarker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Every test APK so far is versionCode 1: the LoadMarker id must still change from one commit to the next. */
class LoadMarkerBuildIdTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun sameVersionCodeDifferentCommitIsADifferentBuild() {
        assertNotEquals(loadMarkerBuildId(1, "0.0.1+2e5fd46"), loadMarkerBuildId(1, "0.0.1+be0577f"))
        assertEquals(loadMarkerBuildId(1, "0.0.1+be0577f"), loadMarkerBuildId(1, "0.0.1+be0577f"))
        assertNotEquals(loadMarkerBuildId(1, "0.0.1+x"), loadMarkerBuildId(2, "0.0.1+x"))
    }

    @Test fun aCrashCountFromTheOldTestApkDoesNotCarryOverToTheNewOne() {
        val dir = tmp.newFolder("models")
        val old = LoadMarker(dir, loadMarkerBuildId(1, "0.0.1+2e5fd46"))
        old.begin()
        old.begin()
        assertEquals(LoadMarker.MAX_CRASHES, old.unfinished)
        assertEquals(0, LoadMarker(dir, loadMarkerBuildId(1, "0.0.1+be0577f")).unfinished)
    }
}
