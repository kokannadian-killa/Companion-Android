package com.kokannadian.companion.actions.apps

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.actions.ActionTools
import com.kokannadian.companion.actions.ActionsGraph
import com.kokannadian.companion.actions.ActionsStartup
import com.kokannadian.companion.actions.platform.AndroidAppCatalog
import com.kokannadian.companion.actions.platform.AndroidIntentLauncher
import com.kokannadian.companion.actions.platform.LaunchOutcome
import com.kokannadian.companion.actions.tools.GetAppTool
import com.kokannadian.companion.core.tools.ToolNames
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** get_app against Robolectric's PackageManager: real intent resolution, launcher-query install check, prefs store. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GetAppRobolectricTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val pm get() = shadowOf(app.packageManager)

    @Before fun setUp() {
        ActionsStartup.startupThread?.join(10_000)
        ActionsGraph.resetForTests()
        shadowOf(app).checkActivities(true) // startActivity throws ActivityNotFoundException when nothing resolves
    }

    @After fun tearDown() = ActionsGraph.resetForTests()

    private fun handle(
        scheme: String,
        component: ComponentName,
    ) {
        pm.addActivityIfNotPresent(component)
        pm.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataScheme(scheme)
            },
        )
    }

    private fun installLauncherApp(pkg: String) {
        val c = ComponentName(pkg, "$pkg.MainActivity")
        pm.addActivityIfNotPresent(c)
        pm.addIntentFilterForActivity(
            c,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
        )
    }

    private fun started(): Intent? = shadowOf(app).nextStartedActivity

    @Test fun marketDetailsOpensWhenThePlayStoreResolvesIt() {
        handle("market", ComponentName("com.android.vending", "com.android.vending.AssetBrowserActivity"))
        val spec = GetAppTool.storeSpecs("Spotify", "com.spotify.music").first()
        assertEquals(LaunchOutcome.LAUNCHED, AndroidIntentLauncher(app).launch(spec))
        val i = started()!!
        assertEquals(Intent.ACTION_VIEW, i.action)
        assertEquals("market://details?id=com.spotify.music", i.dataString)
        assertTrue("NEW_TASK", i.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test fun noPlayStoreFallsBackToTheHttpsPage() =
        runBlocking {
            handle("https", ComponentName("com.android.chrome", "com.google.android.apps.chrome.Main"))
            val graph = ActionsGraph.get(app)
            val tool = graph.tools.first { it.name == ToolNames.GET_APP }
            val r = tool.invoke("""{"app_name":"Spotify"}""")
            assertTrue(r.message, r.ok)
            val i = started()!!
            assertEquals("https://play.google.com/store/apps/details?id=com.spotify.music", i.dataString)
            assertTrue(i.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
            assertNull("only one activity started", started())
        }

    @Test fun searchFallsBackToTheHttpsSearch() =
        runBlocking {
            handle("https", ComponentName("com.android.chrome", "com.google.android.apps.chrome.Main"))
            val r =
                ActionsGraph
                    .get(app)
                    .tools
                    .first { it.name == ToolNames.GET_APP }
                    .invoke("""{"app_name":"Duolingo"}""")
            assertTrue(r.ok)
            assertEquals("https://play.google.com/store/search?q=Duolingo&c=apps", started()!!.dataString)
        }

    @Test fun nothingResolvesIsUnavailable() =
        runBlocking {
            val r =
                ActionsGraph
                    .get(app)
                    .tools
                    .first { it.name == ToolNames.GET_APP }
                    .invoke("""{"app_name":"Spotify"}""")
            assertFalse(r.ok)
            assertNull(started())
        }

    @Test fun installedCheckUsesTheLauncherQuery() {
        val catalog = AndroidAppCatalog(app)
        assertFalse(catalog.isInstalled("com.spotify.music"))
        installLauncherApp("com.spotify.music")
        assertTrue(catalog.isInstalled("com.spotify.music"))
    }

    @Test fun resumeOfferAppearsOnlyAfterInstallAndIsCleared() =
        runBlocking {
            handle("market", ComponentName("com.android.vending", "com.android.vending.AssetBrowserActivity"))
            val tool = ActionsGraph.get(app).tools.first { it.name == ToolNames.GET_APP }
            tool.invoke("""{"app_name":"Spotify","for_tool":"open_app","for_args":"{\"app_name\":\"Spotify\"}"}""")
            assertNull(ActionTools.readyResumeOffer(app))
            installLauncherApp("com.spotify.music")
            val offer = ActionTools.readyResumeOffer(app)
            assertNotNull(offer)
            assertEquals(ToolNames.OPEN_APP, offer!!.tool)
            assertEquals("""{"app_name":"Spotify"}""", offer.argsJson)
            ActionTools.clearResumeOffer(app)
            assertNull(ActionTools.readyResumeOffer(app))
        }

    /** The offer that was shown is cleared only while it is still the remembered one; a newer request survives. */
    @Test fun clearingTheShownOfferKeepsANewerRequest() =
        runBlocking {
            handle("market", ComponentName("com.android.vending", "com.android.vending.AssetBrowserActivity"))
            val tool = ActionsGraph.get(app).tools.first { it.name == ToolNames.GET_APP }
            tool.invoke("""{"app_name":"Spotify","for_tool":"open_app","for_args":"{\"app_name\":\"Spotify\"}"}""")
            installLauncherApp("com.spotify.music")
            val shown = ActionTools.readyResumeOffer(app)!!
            // While that card is up, the user asks for another app that isn't installed yet.
            ActionsGraph.get(app).appResume.remember(
                PendingResume(
                    ToolNames.OPEN_APP,
                    """{"app_name":"Spotify","x":2}""",
                    "Spotify",
                    "com.spotify.music",
                    shown.savedAtEpochMillis,
                ),
            )
            assertFalse("a newer request is not cleared", ActionTools.clearResumeOffer(app, shown))
            val newer = ActionTools.readyResumeOffer(app)
            assertEquals("""{"app_name":"Spotify","x":2}""", newer?.argsJson)
            assertTrue(ActionTools.clearResumeOffer(app, newer!!))
            assertNull(ActionTools.readyResumeOffer(app))
            assertFalse("nothing left to clear", ActionTools.clearResumeOffer(app, newer))
        }

    @Test fun prefsStoreRoundTripsAndSurvivesANewGraph() {
        val store = PrefsPendingResumeStore(app)
        val p = PendingResume(ToolNames.SET_ALARM, """{"hour":7,"minute":0}""", "Clock", "com.google.android.deskclock", 1234L)
        store.put(p)
        assertEquals(p, PrefsPendingResumeStore(app).get())
        store.put(p.copy(packageName = null))
        assertNull(PrefsPendingResumeStore(app).get()!!.packageName)
        store.clear()
        assertNull(PrefsPendingResumeStore(app).get())
    }

    /** Package visibility stays minimal: the actions manifest only queries MAIN/LAUNCHER and asks for no install perms. */
    @Test fun actionsManifestQueriesOnlyLauncherAndNoInstallPermissions() {
        val manifest = listOf(File("src/main/AndroidManifest.xml"), File("actions/src/main/AndroidManifest.xml")).first { it.exists() }
        val doc =
            DocumentBuilderFactory
                .newInstance()
                .apply { isNamespaceAware = true }
                .newDocumentBuilder()
                .parse(manifest)
        val ns = "http://schemas.android.com/apk/res/android"
        val perms = doc.getElementsByTagName("uses-permission")
        val names = (0 until perms.length).map { (perms.item(it) as org.w3c.dom.Element).getAttributeNS(ns, "name") }
        assertFalse(names.any { it.endsWith("REQUEST_INSTALL_PACKAGES") || it.endsWith("QUERY_ALL_PACKAGES") })
        val queries = doc.getElementsByTagName("queries")
        assertEquals(1, queries.length)
        val q = queries.item(0) as org.w3c.dom.Element
        assertEquals(0, q.getElementsByTagName("package").length)
        assertEquals(0, q.getElementsByTagName("provider").length)
        val actions = q.getElementsByTagName("action")
        val actionNames = (0 until actions.length).map { (actions.item(it) as org.w3c.dom.Element).getAttributeNS(ns, "name") }
        assertEquals(listOf(Intent.ACTION_MAIN), actionNames)
    }
}
