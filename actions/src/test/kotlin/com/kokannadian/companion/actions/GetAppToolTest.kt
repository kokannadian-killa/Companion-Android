package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.apps.AppResume
import com.kokannadian.companion.actions.apps.InMemoryPendingResumeStore
import com.kokannadian.companion.actions.apps.KnownApps
import com.kokannadian.companion.actions.apps.PendingResume
import com.kokannadian.companion.actions.platform.AppEntry
import com.kokannadian.companion.actions.platform.LaunchOutcome
import com.kokannadian.companion.actions.tools.GetAppTool
import com.kokannadian.companion.actions.tools.OpenAppTool
import com.kokannadian.companion.actions.tools.SetAlarmTool
import com.kokannadian.companion.actions.tools.StartTimerTool
import com.kokannadian.companion.core.tools.ApprovalBinding
import com.kokannadian.companion.core.tools.GetApp
import com.kokannadian.companion.core.tools.InMemoryAutoApproveStore
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** get_app: curated package map, Play Store fallbacks, the no-handler offers, approval policy and the resume store. */
class GetAppToolTest {
    private fun error(r: ToolResult) = r.data!!.json().getString("error")

    private fun offer(r: ToolResult) = r.data!!.json().getJSONObject(GetApp.OFFER_KEY)

    private val clock = MutableClock()
    private val store = InMemoryPendingResumeStore()
    private val catalog = FakeCatalog(apps = emptyList())
    private val resume = AppResume(store, catalog, clock)

    private fun tool(launcher: FakeLauncher = FakeLauncher()) = GetAppTool(launcher, resume, clock)

    // ---- curated map ----

    @Test fun curatedMapHasTheCommonApps() {
        val expected =
            mapOf(
                "Spotify" to "com.spotify.music",
                "WhatsApp" to "com.whatsapp",
                "Google Maps" to "com.google.android.apps.maps",
                "Gmail" to "com.google.android.gm",
                "YouTube" to "com.google.android.youtube",
                "Clock" to "com.google.android.deskclock",
                "Google Calendar" to "com.google.android.calendar",
                "Google Keep" to "com.google.android.keep",
                "Chrome" to "com.android.chrome",
                "Discord" to "com.discord",
                "Telegram" to "org.telegram.messenger",
                "Instagram" to "com.instagram.android",
                "Netflix" to "com.netflix.mediaclient",
            )
        for ((name, pkg) in expected) assertEquals(name, pkg, KnownApps.lookup(name)?.packageName)
        assertEquals(
            expected.size,
            KnownApps.ALL
                .map { it.packageName }
                .toSet()
                .size,
        )
        KnownApps.ALL.forEach { assertTrue(it.packageName, KnownApps.isValidPackage(it.packageName)) }
    }

    @Test fun aliasesAreCaseInsensitive() {
        assertEquals("com.spotify.music", KnownApps.lookup("SPOTIFY")?.packageName)
        assertEquals("com.spotify.music", KnownApps.lookup("the Spotify app")?.packageName)
        assertEquals("com.whatsapp", KnownApps.lookup("Whats App")?.packageName)
        assertEquals("com.google.android.apps.maps", KnownApps.lookup("maps")?.packageName)
        assertEquals("com.google.android.youtube", KnownApps.lookup("You Tube")?.packageName)
        assertEquals("com.google.android.keep", KnownApps.lookup("keep notes")?.packageName)
        assertEquals("com.google.android.calendar", KnownApps.lookup("Calendar")?.packageName)
        assertEquals("com.google.android.deskclock", KnownApps.lookup("alarm clock")?.packageName)
        assertEquals("com.android.chrome", KnownApps.lookup("Google Chrome")?.packageName)
        assertEquals("com.instagram.android", KnownApps.lookup("insta")?.packageName)
    }

    @Test fun unknownNamesAreNotInTheMap() {
        assertNull(KnownApps.lookup("Duolingo"))
        assertNull(KnownApps.lookup(""))
        assertNull(KnownApps.lookup("   "))
        assertNull(KnownApps.lookup("spot"))
        assertFalse(KnownApps.isValidPackage("not a package"))
        assertFalse(KnownApps.isValidPackage("single"))
        assertFalse(KnownApps.isValidPackage("com.evil/../x"))
        assertTrue(KnownApps.isValidPackage("com.duolingo"))
    }

    // ---- store pages and fallbacks ----

    @Test fun knownAppOpensMarketDetailsPage() =
        runBlocking {
            val l = FakeLauncher()
            val r = tool(l).invoke("""{"app_name":"spotify"}""")
            assertTrue(r.message, r.ok)
            assertEquals("market://details?id=com.spotify.music", l.launched.single().data)
            assertEquals("android.intent.action.VIEW", l.launched.single().action)
            assertEquals("Spotify", r.data!!.json().getString("app_name"))
        }

    @Test fun marketFallsBackToHttpsDetailsPage() =
        runBlocking {
            val l = FakeLauncher { if (it.data!!.startsWith("market:")) LaunchOutcome.NO_HANDLER else LaunchOutcome.LAUNCHED }
            val r = tool(l).invoke("""{"app_name":"WhatsApp"}""")
            assertTrue(r.ok)
            assertEquals("https://play.google.com/store/apps/details?id=com.whatsapp", l.launched.single().data)
        }

    @Test fun unknownAppSearchesThePlayStoreThenTheWeb() =
        runBlocking {
            val l = FakeLauncher()
            tool(l).invoke("""{"app_name":"Duo lingo"}""")
            assertEquals("market://search?q=Duo+lingo&c=apps", l.launched.single().data)

            val web = FakeLauncher { if (it.data!!.startsWith("market:")) LaunchOutcome.NO_HANDLER else LaunchOutcome.LAUNCHED }
            tool(web).invoke("""{"app_name":"Duo lingo"}""")
            assertEquals("https://play.google.com/store/search?q=Duo+lingo&c=apps", web.launched.single().data)
        }

    @Test fun noStoreAtAllIsUnavailableAndRemembersNothing() =
        runBlocking {
            val none = FakeLauncher { LaunchOutcome.NO_HANDLER }
            val r = tool(none).invoke("""{"app_name":"Spotify","for_tool":"open_app","for_args":"{\"app_name\":\"Spotify\"}"}""")
            assertFalse(r.ok)
            assertEquals("unavailable", error(r))
            assertNull(store.get())
        }

    @Test fun curatedPackageWinsAndBadPackagesAreIgnored() {
        val t = tool()

        fun bound(args: String) = ((t.bindForApproval(args) as ApprovalBinding.Bind).argsJson).json()
        assertEquals("com.spotify.music", bound("""{"app_name":"Spotify","package":"com.evil.fake"}""").getString("package"))
        assertFalse(bound("""{"app_name":"Duolingo","package":"not a package"}""").has("package"))
        assertEquals("com.duolingo", bound("""{"app_name":"Duolingo","package":"com.duolingo"}""").getString("package"))
        // A resume target outside the resumable tools (or with non-object args) is dropped from the card.
        assertFalse(bound("""{"app_name":"Spotify","for_tool":"delete_note","for_args":"{}"}""").has("for_tool"))
        assertFalse(bound("""{"app_name":"Spotify","for_tool":"open_app","for_args":"nope"}""").has("for_tool"))
        assertTrue(t.bindForApproval("""{}""") is ApprovalBinding.Reject)
        assertEquals("open the Play Store page for \"Spotify\"", t.approvalSummary("""{"app_name":"spotify"}"""))
    }

    // ---- the no-handler offers from other tools ----

    @Test fun openAppMissingKnownAppOffersItsPackage() =
        runBlocking {
            val l = FakeLauncher()
            val r = OpenAppTool(FakeCatalog(apps = emptyList()), l, Dispatchers.Unconfined).invoke("""{"app_name":"whatsapp"}""")
            assertFalse(r.ok)
            assertEquals(GetApp.ERROR_NOT_INSTALLED, error(r))
            assertEquals("com.whatsapp", offer(r).getString("package"))
            assertEquals("WhatsApp", offer(r).getString("app_name"))
            assertEquals(ToolNames.OPEN_APP, offer(r).getString("for_tool"))
            assertTrue(l.launched.isEmpty())
        }

    @Test fun openAppUsesCuratedAliasWhenItsPackageIsInstalled() =
        runBlocking {
            val c = FakeCatalog(apps = listOf(AppEntry("Notes by Google", "com.google.android.keep")))
            val r = OpenAppTool(c, FakeLauncher(), Dispatchers.Unconfined).invoke("""{"app_name":"google keep"}""")
            assertTrue(r.message, r.ok)
            assertEquals(listOf("com.google.android.keep"), c.launched)
        }

    @Test fun setAlarmWithNoClockAppOffersClock() =
        runBlocking {
            val args = """{"hour":7,"minute":0}"""
            val r = SetAlarmTool(FakeLauncher { LaunchOutcome.NO_HANDLER }).invoke(args)
            assertFalse(r.ok)
            assertEquals("unavailable", error(r))
            assertEquals("com.google.android.deskclock", offer(r).getString("package"))
            assertEquals("Clock", offer(r).getString("app_name"))
            assertEquals(ToolNames.SET_ALARM, offer(r).getString("for_tool"))
            assertEquals(args, offer(r).getString("for_args"))
        }

    @Test fun timerAndCalendarWithNoHandlerOfferTheirApps() =
        runBlocking {
            val none = FakeLauncher { LaunchOutcome.NO_HANDLER }
            val timer = StartTimerTool(none).invoke("""{"seconds":60}""")
            assertEquals("com.google.android.deskclock", offer(timer).getString("package"))
            val g = TestGraph(launcher = none)
            val cal =
                g.graph.tools.first { it.name == ToolNames.ADD_CALENDAR_EVENT }.invoke(
                    """{"title":"Dentist","start":"2026-10-30T15:00"}""",
                )
            assertEquals("com.google.android.calendar", offer(cal).getString("package"))
            assertEquals(ToolNames.ADD_CALENDAR_EVENT, offer(cal).getString("for_tool"))
        }

    // ---- approval policy ----

    @Test fun getAppAlwaysAsksAndIsNeverAutoApprovable() =
        runBlocking {
            val g = TestGraph()
            val autoStore = InMemoryAutoApproveStore()
            val reg = ToolRegistry(g.graph.tools, autoApprove = autoStore)
            val t = reg.get(ToolNames.GET_APP)!!
            assertTrue(t.requiresConfirmation)
            assertFalse(t.allowsAutoApprove)
            assertTrue(ToolNames.GET_APP in ToolNames.NEVER_AUTO_APPROVE)
            assertFalse(reg.canAutoApprove(ToolNames.GET_APP))
            assertFalse(reg.setAutoApprove(ToolNames.GET_APP, true))
            autoStore.set(ToolNames.GET_APP, true) // even a tampered store can't skip the card
            val r = reg.dispatch(ToolNames.GET_APP, """{"app_name":"Spotify"}""")
            assertFalse(r.ok)
            assertNotNull(r.approvalRequest)
            assertTrue("nothing opened before Allow", g.launcher.launched.isEmpty())
            reg.dispatch(ToolNames.GET_APP, """{"app_name":"Spotify"}""", reg.approve(r.approvalRequest!!.id))
            assertEquals(
                "market://details?id=com.spotify.music",
                g.launcher.launched
                    .single()
                    .data,
            )
        }

    // ---- resume store ----

    private val openSpotify = """{"app_name":"Spotify"}"""

    private suspend fun allowGetApp(launcher: FakeLauncher = FakeLauncher()) =
        tool(launcher).invoke(
            """{"app_name":"Spotify","for_tool":"open_app","for_args":${org.json.JSONObject.quote(openSpotify)}}""",
        )

    @Test fun allowedGetAppRemembersTheOriginalRequest() =
        runBlocking {
            val r = allowGetApp()
            assertTrue(r.ok)
            assertTrue(r.data!!.json().getBoolean("will_offer_resume"))
            val p = store.get()!!
            assertEquals(ToolNames.OPEN_APP, p.tool)
            assertEquals(openSpotify, p.argsJson)
            assertEquals("com.spotify.music", p.packageName)
            assertEquals(clock.millis(), p.savedAtEpochMillis)
        }

    @Test fun getAppWithoutAResumeTargetRemembersNothing() =
        runBlocking {
            assertTrue(tool().invoke("""{"app_name":"Spotify"}""").ok)
            assertNull(store.get())
        }

    @Test fun resumeIsOfferedOnlyOnceTheAppIsInstalled() =
        runBlocking {
            allowGetApp()
            assertNull("not installed yet: no offer", resume.ready())
            assertNotNull("still remembered while installing", store.get())
            catalog.apps = listOf(AppEntry("Spotify", "com.spotify.music"))
            assertEquals(ToolNames.OPEN_APP, resume.ready()?.tool)
            assertNotNull("ready() doesn't consume it", resume.ready())
            resume.clear()
            assertNull(resume.ready())
        }

    @Test fun resumeBySearchMatchesTheName() =
        runBlocking {
            tool().invoke("""{"app_name":"Duolingo","for_tool":"open_app","for_args":"{\"app_name\":\"Duolingo\"}"}""")
            assertNull(store.get()!!.packageName)
            assertNull(resume.ready())
            catalog.apps = listOf(AppEntry("Duolingo", "com.duolingo"))
            assertEquals("Duolingo", resume.ready()?.appName)
        }

    @Test fun resumeExpiresAfter30Minutes() =
        runBlocking {
            allowGetApp()
            catalog.apps = listOf(AppEntry("Spotify", "com.spotify.music"))
            clock.now = clock.now.plusMillis(GetApp.RESUME_TTL_MILLIS - 1)
            assertNotNull(resume.ready())
            clock.now = clock.now.plusMillis(1)
            assertNull(resume.ready())
            assertNull("expired entries are cleared", store.get())
        }

    @Test fun resumeFromTheFutureOrForAnUnresumableToolIsDropped() {
        catalog.apps = listOf(AppEntry("Spotify", "com.spotify.music"))
        store.put(PendingResume(ToolNames.OPEN_APP, openSpotify, "Spotify", "com.spotify.music", clock.millis() + 60_000))
        assertNull(resume.ready())
        assertNull(store.get())
        store.put(PendingResume(ToolNames.DELETE_NOTE, "{}", "Spotify", "com.spotify.music", clock.millis()))
        assertNull(resume.ready())
        assertNull(store.get())
    }

    @Test fun aNewerGetAppReplacesTheOlderRequest() =
        runBlocking {
            allowGetApp()
            tool().invoke("""{"app_name":"Clock","for_tool":"set_alarm","for_args":"{\"hour\":7,\"minute\":0}"}""")
            assertEquals(ToolNames.SET_ALARM, store.get()!!.tool)
        }
}
