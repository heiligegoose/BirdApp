@file:OptIn(ExperimentalTestApi::class, ExperimentalRoborazziApi::class)

package app.voelgids

import android.Manifest
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import app.voelgids.core.RoutePoint
import app.voelgids.data.Store
import app.voelgids.ui.App
import app.voelgids.ui.NavState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime

/** Taps through the app as a person would. Each step also leaves a picture behind when pictures are being recorded. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class ScreensTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var chosenFiles = emptyList<Uri>()

    private fun open(store: Store = testStore()): Store {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
        // stands in for Android's own permission and file screens
        val answers = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                    dispatchResult(requestCode, if (input is Array<*> && input.contentEquals(arrayOf("*/*"))) chosenFiles else mapOf<String, Boolean>())
                }
            }
        }
        compose.setContent { CompositionLocalProvider(LocalActivityResultRegistryOwner provides answers) { App(store, NavState()) } }
        see("My lewenslys")
        return store
    }

    private fun see(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 10_000)
    private fun tap(text: String) { see(text); compose.onAllNodesWithText(text).onFirst().performClick() }
    private fun tapIcon(label: String) = compose.onNodeWithContentDescription(label).performClick()
    private fun scrollTo(text: String) { compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text)) }
    private fun waitFor(what: () -> Boolean) = compose.waitUntil(10_000) { what() }
    private fun picture(name: String) { compose.waitForIdle(); compose.onRoot().captureRoboImage("$name.png") }
    private fun back() { compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }; compose.waitForIdle() }

    @Test fun groups() {
        open(); picture("01-tuis")
        tap("Wys almal"); see("Roofvoëls"); picture("02-groepe")
        tap("Roofvoëls"); see("Arende"); picture("03-roofvoels")
        tap("Aasvoëls"); see("Kransaasvoël"); picture("04-aasvoels")
        tap("Kransaasvoël"); see("Geslagte"); picture("05-voel")
        tap("Kaart"); see("Kom voor"); picture("06-voel-kaart")
        back(); see("Swartaasvoël"); back(); see("Arende"); back(); see("Suider-Afrika"); back(); see("My lewenslys")
        tap("Naguile"); compose.onRoot().performTouchInput { swipeLeft() }; picture("07-naguile")
        tapIcon("Wys almal as ’n lys"); picture("08-lys")
    }

    @Test fun search() {
        val store = open()
        tap("Soek ’n voël in Afrikaans of Engels"); picture("10-soek")
        compose.onNodeWithContentDescription("Soek ’n voël in Afrikaans of Engels").performTextInput("visarend")
        tap("African Fish Eagle"); see("Geslagte")
        tap("Gesien"); see("is nou op jou lewenslys"); see("Op lewenslys"); picture("11-gesien")
        tap("Herroep"); compose.waitUntilDoesNotExist(hasText("Op lewenslys"), 5000)
        waitFor { store.library.value!!.life.isEmpty() }
        back(); picture("12-soek-gevind"); tapIcon("Maak leeg"); see("Onlangs gesoek")
        compose.onNodeWithContentDescription("Soek ’n voël in Afrikaans of Engels").performTextInput("xqz"); see("Geen voël gevind"); picture("13-soek-niks")
    }

    @Test fun identify() {
        val store = open()
        tap("Identifiseer ’n voël"); see("Naby George"); picture("20-waar")
        tap("Volgende"); see("Vandag"); picture("21-wanneer")
        tap("Volgende"); see("Hadeda"); picture("22-grootte"); tap("Hadeda")
        see("Rooi"); tap("Swart"); tap("Wit"); picture("23-kleure"); tap("Volgende")
        see("In die lug"); picture("24-gedrag"); tap("In of by water")
        see("Begin oor"); picture("25-antwoorde")
        compose.onAllNodesWithText("Dis die een").onFirst().performClick(); see("Aangeteken")
        waitFor { store.library.value!!.sightings.singleOrNull()?.place == "George" }
        tap("Aangeteken"); waitFor { store.library.value!!.sightings.isEmpty() }
        tap("Hadeda"); see("Stap 3 van 5"); tap("Mossie of kleiner"); see("Begin oor"); picture("26-ander-grootte")
    }

    @Test fun lifeList() {
        val store = testStore()
        runBlocking { store.import(listOf(MadeUpLists.LISTS, MadeUpLists.LIFE, MadeUpLists.TRIP)); store.until { it.life.size == 3 } }
        open(store); picture("30-tuis-met-voels")
        compose.onAllNodesWithText("Lewenslys").onFirst().performClick(); see("Maart 2024"); picture("31-lewenslys")
        tap("Nuutste eerste"); see("Nog nie in die gids nie"); picture("32-per-groep")
        tap("Nog nie gesien"); compose.onNodeWithContentDescription("Merk Geelbekeend as gesien").performClick(); see("Geelbekeend is nou op jou lewenslys"); picture("33-nog-nie")
        waitFor { store.library.value!!.life.size == 4 }
    }

    @Test fun trips() {
        val store = open()
        tap("Begin reis"); see("Roete word opgeneem"); see("George")
        runBlocking {
            val id = store.activeTripId()!!
            for (i in 0..60) store.addRoutePoint(id, RoutePoint(-34.04 + i * 0.0004, 23.05 + (i % 20) * 0.0005, 1_000L + i * 60_000, 5f))
        }
        tap("Voeg voël by"); see("Watter voël het jy gesien?"); picture("40-voeg-by")
        compose.onNodeWithContentDescription("Watter voël het jy gesien?").performTextInput("pikkewyn"); tap("African Penguin")
        see("is nuut op jou lewenslys"); tapIcon("Nog ’n Brilpikkewyn"); see("2 keer, laas om"); picture("41-reis")
        tap("Tuis"); see("Roete word opgeneem"); compose.onNodeWithText("Voeg voël by").performScrollTo(); picture("42-tuis-op-reis")
        tap("Reise"); tap("Stop"); see("Reis gestoor"); tap("Gaan voort"); see("Roete word opgeneem"); tap("Stop"); see("Reis gestoor")
        tapIcon("Verander die naam"); compose.onNodeWithContentDescription("Naam van die reis").performTextInput("Naweek "); tapIcon("Verander die naam"); see("Naweek")
        back(); see("Neem jou roete op"); picture("43-reise")
    }

    @Test fun importedTrip() {
        open()
        tapIcon("Instellings"); see("Bring jou lyste oor")
        val folder = ApplicationProvider.getApplicationContext<Context>().cacheDir
        chosenFiles = listOf(MadeUpLists.LISTS, MadeUpLists.LIFE, MadeUpLists.TRIP).mapIndexed { i, text -> Uri.fromFile(File(folder, "$i.csv").apply { writeText(text) }) }
        tap("Kies lêers"); see("4 waarnemings en 1 reis bygevoeg."); picture("50-instellings")
        tap("Reise"); tap("Kusrit"); see("Emerald Cuckoo"); picture("51-ou-reis")
        tap("African Fish Eagle"); see("Lees oor die voël"); picture("52-voel-op-reis")
        tap("Lees oor die voël"); see("Geslagte"); compose.onNodeWithText("Jou waarnemings").performScrollTo().assertIsDisplayed(); picture("53-jou-waarnemings")
    }

    @Test fun oldAndEmpty() {
        val store = testStore(spot = null)
        runBlocking { store.addSighting(store.until { true }.book.bird("african-penguin")!!, LocalDateTime.of(2020, 1, 2, 3, 4)) }
        open(store)
        tap("Identifiseer ’n voël"); see("Tik om jou plek te gebruik"); tap("Weet nie, slaan oor"); tap("Volgende")
        repeat(3) { tap("Weet nie, slaan oor"); compose.waitForIdle() }
        see("Begin oor"); picture("60-niks-geantwoord")
    }

    /** A small phone, with the letters set large. */
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    @Test fun smallPhoneBigLetters() {
        RuntimeEnvironment.setFontScale(1.5f)
        val store = testStore()
        runBlocking { store.import(listOf(MadeUpLists.LISTS, MadeUpLists.LIFE, MadeUpLists.TRIP)); store.addSighting(store.until { it.life.size == 3 }.book.bird("african-penguin")!!) }
        open(store); picture("70-klein-tuis")
        tap("Groepe"); tap("Roofvoëls"); tap("Aasvoëls"); see("Kransaasvoël"); picture("71-klein-vergelyk"); tap("Kransaasvoël"); see("Geslagte"); picture("72-klein-voel")
        tap("Lewenslys"); see("Junie 2023"); picture("73-klein-lewenslys"); tap("Nog nie gesien"); see("Watervoëls"); picture("74-klein-nog-nie")
        tap("Reise"); tap("Kusrit"); see("Visarend"); picture("75-klein-reis")
        tap("Identifiseer"); see("Naby George"); picture("76-klein-waar"); tap("Volgende"); tap("Volgende"); see("Hoe groot"); picture("77-klein-grootte")
    }

    @Test fun tripWithoutPosition() {
        open(testStore(spot = null))
        tap("Begin reis"); see("Sonder roete: presiese plek is af"); see("Nog geen voëls op hierdie reis nie."); picture("80-reis-sonder-plek")
        tap("Tuis"); see("Sonder roete: presiese plek is af")
    }
}
