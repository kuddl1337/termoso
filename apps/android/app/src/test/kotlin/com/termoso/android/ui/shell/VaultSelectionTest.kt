package com.termoso.android.ui.shell

import com.termoso.core.VaultAccess
import com.termoso.core.VaultInfo
import com.termoso.core.VaultKind
import org.junit.Assert.assertEquals
import org.junit.Test

class VaultSelectionTest {
    private fun vault(id: String, kind: VaultKind, locked: Boolean = false) =
        VaultInfo(id = id, kind = kind, name = id, teamId = null, access = VaultAccess.MANAGE, locked = locked)

    private val local = vault("local", VaultKind.LOCAL)
    private val personal = vault("personal", VaultKind.PERSONAL)

    @Test
    fun signedOutShowsTheLocalVault() {
        assertEquals("local", vaultToShow(listOf(local), null))
    }

    @Test
    fun signingInMovesAnUnpickedSelectionToThePersonalVault() {
        assertEquals("personal", vaultToShow(listOf(local, personal), null))
    }

    @Test
    fun aPickedVaultStays() {
        assertEquals("local", vaultToShow(listOf(local, personal), "local"))
    }

    @Test
    fun aPickThatIsGoneFallsBack() {
        assertEquals("personal", vaultToShow(listOf(local, personal), "left-team"))
    }

    @Test
    fun aLockedPersonalVaultIsNotTheDefault() {
        val locked = vault("personal", VaultKind.PERSONAL, locked = true)
        assertEquals("local", vaultToShow(listOf(local, locked), null))
    }
}
