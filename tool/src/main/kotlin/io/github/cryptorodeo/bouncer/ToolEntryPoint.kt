package io.github.cryptorodeo.bouncer

import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightEntryPoint
import com.thelightphone.toolmanager.ClientLeafNode
import com.thelightphone.toolmanager.ClientToolManifest
import com.thelightphone.toolmanager.FileBrowserSpec
import io.github.cryptorodeo.bouncer.backup.AutoBackup

@EntryPoint
object ToolEntryPoint : LightEntryPoint {
    override fun getToolManagerManifest() = ClientToolManifest(
        title = "Bouncer",
        roots = listOf(
            ClientLeafNode(
                FileBrowserSpec(
                    label = "Backup",
                    path = AutoBackup.BACKUP_DIR,
                    headerText = "Bouncer's encrypted backup. It can only be opened with your backup password.",
                ),
                canBeBackedUp = true,
            ),
            ClientLeafNode(
                FileBrowserSpec(
                    label = "Import",
                    path = AutoBackup.IMPORT_DIR,
                    headerText = "Upload a Bouncer backup here, then open Bouncer > Backup > Restore.",
                ),
            ),
        ),
    )
}
