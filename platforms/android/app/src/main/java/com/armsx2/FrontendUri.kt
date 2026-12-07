// SPDX-License-Identifier: GPL-3.0-or-later
// ARMSX2 fork addition (see PANNEAU-ECRAN-BAS.md): a game sent by ES-DE is opened through the game
// folder this app was given, so it reads the same file as a launch from the library.
package com.armsx2

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

/**
 * GT3 map fork. ES-DE's `%ROMSAF%` names the disc through ES-DE's own ROM folder, e.g.
 * `…/tree/08C4-F90D:ES-DE/ROMs/ps2/document/08C4-F90D:ES-DE/ROMs/ps2/Game/Game.iso`, and sends it
 * without a read grant (the intent has no FLAG_GRANT_READ_URI_PERMISSION). Android then lets us read
 * it only through a folder grant of our own, compared letter for letter: a game folder picked as
 * `…/ROMs/PS2` does not cover `…/ROMs/ps2`, although the exFAT SD card treats both as one folder.
 * The core then fails with "Requested filename … does not exist".
 *
 * When the disc lies inside a folder we hold (whatever the case), the link is rebuilt through that
 * folder: the same link the library uses for that disc. Anything else comes back unchanged.
 */
object FrontendUri {
    private const val STORAGE = "com.android.externalstorage.documents"

    fun throughHeldFolder(context: Context, uri: Uri): Uri {
        if (uri.authority != STORAGE) return uri
        return runCatching {
            val doc = DocumentsContract.getDocumentId(uri)
            context.contentResolver.persistedUriPermissions
                .filter { it.isReadPermission && it.uri.authority == STORAGE && DocumentsContract.isTreeUri(it.uri) }
                .firstNotNullOfOrNull { grant ->
                    heldDocId(doc, DocumentsContract.getTreeDocumentId(grant.uri))
                        ?.let { DocumentsContract.buildDocumentUriUsingTree(grant.uri, it) }
                }
        }.getOrNull() ?: uri
    }

    /** [doc] spelled under [tree] when it lies inside it, ignoring case; null otherwise. The '/'
     *  boundary keeps `…/ROMs` from claiming `…/ROMs2/x.iso`; a volume root (`08C4-F90D:`) holds all. */
    internal fun heldDocId(doc: String, tree: String): String? {
        if (!doc.startsWith(tree, ignoreCase = true)) return null
        val rest = doc.substring(tree.length)
        return if (tree.endsWith(':') || rest.startsWith('/')) tree + rest else null
    }
}
