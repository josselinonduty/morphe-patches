package fr.josselinonduty.snapchat.ui

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.TypeReference
import fr.josselinonduty.snapchat.SNAPCHAT
import fr.josselinonduty.snapchat.core.featureFlagPatch
import fr.josselinonduty.snapchat.core.spoofSignaturePatch
import fr.josselinonduty.shared.prepend
import fr.josselinonduty.snapchat.snapBytecodePatch

private const val UI_CHAT = "Lfr/josselinonduty/snapchat/UiChatList;"

// Anchor: the trace section name of the Chat-feed row binder's onBind(model, previous).
object ChatRowBindFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("L", "L"),
    strings = listOf("FriendFeedItemViewBinding:onBind"),
)

// Anchor: the static builder of the shortcut bar's items (Games, Near Me, My AI...), the only one
// that makes the "send to list" picker icon.
object ShortcutBarFingerprint : Fingerprint(
    custom = { method: Method, _ ->
        AccessFlags.STATIC.isSet(method.accessFlags) &&
            method.returnType != "Ljava/util/ArrayList;" &&
            method.parameterTypes.any { it == "Ljava/util/List;" } &&
            (method.implementation?.instructions?.toList() ?: emptyList()).any {
                it.opcode == Opcode.NEW_INSTANCE &&
                    ((it as ReferenceInstruction).reference as? TypeReference)?.type ==
                    "Lcom/snap/modules/send_to_lists/SendToListPickerIcon;"
            }
    },
)

// Shared hook (hidden dependency): hides the row when its name is enabled by a patch below.
// p0/p1 are v16/v17 here: copy to v0/v1 (invoke-static cannot address them).
val chatRowHookPatch = bytecodePatch {
    compatibleWith(SNAPCHAT)
    dependsOn(spoofSignaturePatch)
    extendWith("extensions/snapchat.mpe")

    execute {
        // The shortcut list parameter is swapped for the same list without the hidden shortcuts.
        val shortcuts = ShortcutBarFingerprint.method
        val list = "p${shortcuts.parameterTypes.indexOfFirst { it == "Ljava/util/List;" }}"
        shortcuts.addInstructions(
            0,
            """
                invoke-static {$list}, $UI_CHAT->filterShortcuts(Ljava/util/List;)Ljava/util/List;
                move-result-object $list
            """,
        )
        ChatRowBindFingerprint.method.prepend(
            """
                move-object/from16 v0, p0
                move-object/from16 v1, p1
                invoke-static {v0, v1}, $UI_CHAT->bind(Ljava/lang/Object;Ljava/lang/Object;)V
            """,
        )
    }
}

// Runs before the hook (prepended later => earlier in the method).
private fun enableRows(mask: Int) = ChatRowBindFingerprint.method.prepend(
    """
        const/4 v0, 0x$mask
        invoke-static {v0}, $UI_CHAT->enable(I)V
    """,
)

val hideMyAiPatch = snapBytecodePatch(
    name = "Hide My AI",
    description = "Removes My AI from the Chat list and from the contacts (new chat, send to...).",
) {
    dependsOn(chatRowHookPatch, contactFilterHookPatch, featureFlagPatch("my_ai"))
    execute {
        enableRows(1)
        removeContact(1)
    }
}

val hideTeamSnapchatPatch = snapBytecodePatch(
    name = "Hide Team Snapchat",
    description = "Removes Team Snapchat from the Chat list and from the contacts (new chat, send to...).",
) {
    dependsOn(chatRowHookPatch, contactFilterHookPatch, featureFlagPatch("team_snapchat"))
    execute {
        enableRows(2)
        removeContact(2)
    }
}

val hideGamesPatch = snapBytecodePatch(
    name = "Hide Games",
    description = "Removes Games from the shortcut bar at the top of the Chat list.",
) {
    dependsOn(chatRowHookPatch, featureFlagPatch("hide_games"))
    execute { enableRows(4) }
}
