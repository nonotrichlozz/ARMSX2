// SPDX-License-Identifier: GPL-3.0-or-later
// ARMSX2 fork addition: checks FrontendUri (a game sent by ES-DE, read through our game folder).
package com.armsx2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ES-DE's link to a disc, respelled under the game folder this app holds. */
class FrontendUriTest {
    private val held = "08C4-F90D:ES-DE/ROMs/PS2"

    @Test
    fun esDeFolderCaseIsRespelledAsHeld() {
        val game = "/Getaway, The (Europe) (En,Fr)/Getaway, The (Europe) (En,Fr).iso"
        assertEquals(held + game, FrontendUri.heldDocId("08C4-F90D:ES-DE/ROMs/ps2$game", held))
    }

    @Test
    fun siblingFolderSharingThePrefixIsNotInside() {
        assertNull(FrontendUri.heldDocId("08C4-F90D:ES-DE/ROMs/PS2X/game.iso", held))
    }

    @Test
    fun otherVolumeIsNotInside() {
        assertNull(FrontendUri.heldDocId("primary:ES-DE/ROMs/ps2/game.iso", held))
    }

    @Test
    fun volumeRootHoldsEverythingOnIt() {
        assertEquals(
            "08C4-F90D:ES-DE/ROMs/ps2/game.iso",
            FrontendUri.heldDocId("08C4-F90D:ES-DE/ROMs/ps2/game.iso", "08C4-F90D:"),
        )
    }
}
