package com.termoso.android.ui.shell

import com.termoso.core.VaultInfo
import com.termoso.core.VaultKind

/**
 * The vault to show: the one the user picked while it still exists, otherwise
 * the synced personal vault (as on the desktop), otherwise the first one.
 * Without this a fresh sign-in would stay on the local vault and hosts from
 * other devices would seem to be missing. [vaults] must not be empty.
 */
internal fun vaultToShow(vaults: List<VaultInfo>, picked: String?): String =
    (
        vaults.firstOrNull { it.id == picked }
            ?: vaults.firstOrNull { it.kind == VaultKind.PERSONAL && !it.locked }
            ?: vaults.first()
    ).id
