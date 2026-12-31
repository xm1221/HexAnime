package cn.xm1221.hexanime.client

import at.petrak.hexcasting.client.gui.GuiSpellcasting
import cn.xm1221.MieLib.client.mielib
import cn.xm1221.MieLib.registry.SpellcastingClientEvents
import cn.xm1221.hexanime.HexAnime
import cn.xm1221.hexanime.casting.item.CastItems
import cn.xm1221.hexanime.config.HexAnimeClientConfig
import cn.xm1221.hexanime.config.HexAnimeServerConfig
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.world.InteractionHand

/**
 * Client half of a staff pattern acknowledgement. The micro-pulse is local.
 * A stack-clear finish is only a backup for spells that never played a casting sound;
 * an in-progress cast flourish is left alone.
 */
object StaffPatternClient {
    fun init() {
        SpellcastingClientEvents.registerServerUpdatePre(HexAnime.id("staff_pattern_ack")) { info, _, screen ->
            onServerView(info.resolutionType.success, info.isStackClear, screen)
        }
    }

    @JvmStatic
    fun onServerView(success: Boolean, stackClear: Boolean, screen: Screen? = Minecraft.getInstance().screen) {
        if (!success) return
        val minecraft = Minecraft.getInstance()
        val player = minecraft.player ?: return
        if (!HexAnimeClientConfig.config.enabled) return

        val gui = screen as? GuiSpellcasting
        val hand = gui?.mielib()?.handOpenedWith ?: InteractionHand.MAIN_HAND
        val snapshot = CastItems.snapshot(player.getItemInHand(hand)) ?: return
        if (!snapshot.profile.animatesAsStaff) return

        val animation = CastAnimationClient.animationOf(player) ?: return
        animation.recordPatternSuccess(hand)
        animation.triggerMicroPulse(hand)
        val server = HexAnimeServerConfig.config
        if (stackClear && server.enabled && server.staffPulse) {
            animation.triggerLocalStaffCast(hand, snapshot.profile, snapshot.strain)
        }
    }
}
