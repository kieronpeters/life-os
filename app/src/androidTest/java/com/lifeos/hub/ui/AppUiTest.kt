package com.lifeos.hub.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lifeos.hub.LifeOsApplication
import com.lifeos.hub.MainActivity
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun skipOnboardingAndWaitForDashboard() {
        val application = ApplicationProvider.getApplicationContext<LifeOsApplication>()
        application.container.settings.update { it.copy(onboardingComplete = true) }
        composeRule.waitUntil(timeoutMillis = 20_000) {
            composeRule.onAllNodesWithText("Portfolio").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun dashboardShowsTheGreetingCardsAndNavigation() {
        composeRule.onNodeWithText("LifeOS").assertIsDisplayed()
        composeRule.onAllNodesWithText("Portfolio").onFirst().assertExists()
        composeRule.onAllNodesWithText("Expenses").onFirst().assertExists()
        composeRule.onAllNodesWithText("Shopping").onFirst().assertExists()
        composeRule.onNodeWithContentDescription("Dashboard").assertExists()
        composeRule.onNodeWithContentDescription("My Day").assertExists()
        composeRule.onNodeWithContentDescription("Services").assertExists()
        composeRule.onNodeWithContentDescription("Sync").assertExists()
    }

    @Test
    fun addingAReminderFromTheDashboardShowsItInMyDay() {
        composeRule.onAllNodesWithText("Add task").onFirst().performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("New reminder").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Automation test reminder")
        composeRule.onNodeWithText("Save reminder").performClick()

        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Automation test reminder").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("Automation test reminder").onFirst().assertExists()
    }

    @Test
    fun servicesAndSyncTabsOpenTheirScreens() {
        composeRule.onNodeWithContentDescription("Services").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Service discovery").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Service discovery").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Sync").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodes(hasText("Manual", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("Approvals").onFirst().assertExists()
    }

    @Test
    fun settingsOpensAndBackReturnsToTheDashboard() {
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Personal and local by default").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Personal and local by default").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("LifeOS").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("LifeOS").assertIsDisplayed()
    }

    @Test
    fun fitnessScreenOpensFromTheDashboardCard() {
        composeRule.onAllNodesWithText("Fitness").onFirst().performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodes(hasText("This week", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Back").performClick()
    }
}
