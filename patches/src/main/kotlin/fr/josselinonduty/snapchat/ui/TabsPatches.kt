package fr.josselinonduty.snapchat.ui

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import fr.josselinonduty.shared.prepend
import fr.josselinonduty.snapchat.SNAPCHAT
import fr.josselinonduty.snapchat.core.featureFlagPatch
import fr.josselinonduty.snapchat.core.spoofSignaturePatch
import fr.josselinonduty.snapchat.snapBytecodePatch
import org.w3c.dom.Element

private const val UI_TABS = "Lfr/josselinonduty/snapchat/UiTabs;"

private val TAB_CONTAINERS = setOf(
    "ngs_map_icon_container",
    "ngs_community_icon_container",
    "ngs_spotlight_icon_container",
)

// Read from the resource table at patch time: every Snapchat build reassigns the ids.
private var tabContainerIds = emptySet<Long>()

private val tabContainerIdsPatch = resourcePatch {
    compatibleWith(SNAPCHAT)
    execute {
        document("res/values/public.xml").use { document ->
            val entries = document.getElementsByTagName("public")
            tabContainerIds = (0 until entries.length)
                .map { entries.item(it) as Element }
                .filter { it.getAttribute("type") == "id" && it.getAttribute("name") in TAB_CONTAINERS }
                .map { it.getAttribute("id").removePrefix("0x").toLong(16) }
                .toSet()
        }
        check(tabContainerIds.size == TAB_CONTAINERS.size) { "Tab icon container ids not found" }
    }
}

// Anchor: the only list getter of the class that uses the tab icon containers. The tab bar adapts
// to the size of that list.
object TabListFingerprint : Fingerprint(
    returnType = "Ljava/util/List;",
    parameters = listOf(),
    custom = { _, classDef ->
        classDef.methods
            .flatMap { it.implementation?.instructions ?: emptyList() }
            .mapNotNullTo(mutableSetOf()) { (it as? WideLiteralInstruction)?.wideLiteral }
            .containsAll(tabContainerIds)
    },
)

// Shared hook (hidden dependency): filters the returned list through UiTabs.
val tabListHookPatch = bytecodePatch {
    compatibleWith(SNAPCHAT)
    dependsOn(spoofSignaturePatch, tabContainerIdsPatch)
    extendWith("extensions/snapchat.mpe")

    execute {
        val method = TabListFingerprint.method
        val (index, instruction) = method.implementation!!.instructions.withIndex()
            .last { it.value.opcode == Opcode.RETURN_OBJECT }
        val list = (instruction as OneRegisterInstruction).registerA
        method.addInstructions(
            index,
            """
                invoke-static/range { v$list .. v$list }, $UI_TABS->filter(Ljava/util/List;)Ljava/util/List;
                move-result-object v$list
            """,
        )
    }
}

// Runs before the hook (prepended => earlier in the method).
private fun hideTabs(mask: Int) = TabListFingerprint.method.prepend(
    """
        const/4 v0, 0x$mask
        invoke-static {v0}, $UI_TABS->hide(I)V
    """,
)

val removeMapTabPatch = snapBytecodePatch(
    name = "Remove Map tab",
    description = "Removes the Map tab from the tab bar.",
) {
    dependsOn(tabListHookPatch, featureFlagPatch("map_tab"))
    execute { hideTabs(1) }
}

val removeStoriesTabPatch = snapBytecodePatch(
    name = "Remove Stories tab",
    description = "Removes the Stories tab from the tab bar.",
) {
    dependsOn(tabListHookPatch, featureFlagPatch("stories_tab"))
    execute { hideTabs(2) }
}

val removeSpotlightTabPatch = snapBytecodePatch(
    name = "Remove Spotlight tab",
    description = "Removes the Spotlight tab from the tab bar.",
) {
    dependsOn(tabListHookPatch, featureFlagPatch("spotlight_tab"))
    execute { hideTabs(4) }
}
