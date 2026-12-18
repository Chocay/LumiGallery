package com.chocay.lumigallery.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeEditorFollowShotTest {

    @Test
    fun autoEnablesWhenModifyShownAndUntouched() {
        assertTrue(
            shouldAutoEnableFollowShot(
                showModify = true,
                currentlyFollowing = false,
                userDismissedFollow = false,
                modifyText = ""
            )
        )
        assertTrue(
            shouldAutoEnableFollowShot(
                showModify = true,
                currentlyFollowing = false,
                userDismissedFollow = false,
                modifyText = "   "
            )
        )
    }

    @Test
    fun skipsAutoEnableWhenUserDismissedOrAlreadySet() {
        assertFalse(
            shouldAutoEnableFollowShot(
                showModify = false,
                currentlyFollowing = false,
                userDismissedFollow = false,
                modifyText = ""
            )
        )
        assertFalse(
            shouldAutoEnableFollowShot(
                showModify = true,
                currentlyFollowing = true,
                userDismissedFollow = false,
                modifyText = ""
            )
        )
        assertFalse(
            shouldAutoEnableFollowShot(
                showModify = true,
                currentlyFollowing = false,
                userDismissedFollow = true,
                modifyText = ""
            )
        )
        assertFalse(
            shouldAutoEnableFollowShot(
                showModify = true,
                currentlyFollowing = false,
                userDismissedFollow = false,
                modifyText = "2026-12-12 00:00:00"
            )
        )
    }
}
