package cn.xm1221.hexanime.client

import cn.xm1221.hexanime.HexAnime
import cn.xm1221.hexanime.casting.MishapFlavor
import cn.xm1221.hexanime.casting.item.CastItemProfiles
import cn.xm1221.hexanime.casting.item.CastItemState
import cn.xm1221.hexanime.casting.item.CastItems
import cn.xm1221.hexanime.casting.item.CastPulseKind
import cn.xm1221.hexanime.client.anim.CastAnimationTuning
import cn.xm1221.hexanime.client.anim.CastHandFrame
import cn.xm1221.hexanime.client.anim.CastItemAnimation
import cn.xm1221.hexanime.client.anim.CastItemLayer
import cn.xm1221.hexanime.client.anim.ElytraFirstPersonPose
import cn.xm1221.hexanime.client.vfx.ArcaneGeometryRenderer
import cn.xm1221.hexanime.client.vfx.MaterialFeedbackClient
import cn.xm1221.hexanime.config.HexAnimeClientConfig
import cn.xm1221.hexanime.networking.msg.MsgCastPulseS2C
import cn.xm1221.hexanime.networking.msg.MsgOvercastStrainS2C
import cn.xm1221.hexanime.networking.msg.MsgStaffAimS2C
import dev.architectury.event.events.client.ClientTickEvent
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory
import net.minecraft.client.Minecraft
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.world.InteractionHand

object CastAnimationClient {
    val LAYER_ID = HexAnime.id("cast_item")

    fun init() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
            LAYER_ID,
            CastAnimationTuning.LAYER_PRIORITY,
        ) { player -> CastItemLayer(player) }
        AnimationPreferencesClient.init()
        MishapScreenEffectClient.init()
        ArcaneGeometryRenderer.init()
        CursorSampler.init()
        StaffPatternClient.init()
        ClientTickEvent.CLIENT_POST.register { minecraft ->
            minecraft.level?.players()?.forEach { player ->
                animation(player)?.observeHeldItems()
            }
            StaffTipParticles.tick(minecraft)
            CameraShakeClient.tickAim(minecraft)
            ArcaneGeometryRenderer.tick(minecraft)
        }
        HexAnime.LOGGER.info("Registered cast-item animation layer {}", LAYER_ID)
    }

    fun apply(
        player: AbstractClientPlayer,
        active: Boolean,
        normX: Float,
        normY: Float,
        hand: InteractionHand,
        state: CastItemState?,
    ) {
        animation(player)?.setAim(active, normX, normY, hand, state)
    }

    fun onRemote(msg: MsgStaffAimS2C) {
        if (!HexAnimeClientConfig.config.receiveRemoteAim) return
        val minecraft = Minecraft.getInstance()
        if (minecraft.player?.id == msg.entityId) return
        val entity = minecraft.level?.getEntity(msg.entityId) as? AbstractClientPlayer ?: return
        val resolved = CastItemProfiles.byId(msg.profileId)
            ?: CastItems.snapshot(entity.getItemInHand(msg.hand))?.profile
        animation(entity)?.setAim(
            active = msg.active,
            normX = msg.normX,
            normY = msg.normY,
            hand = msg.hand,
            profile = resolved,
            variant = msg.variant,
            strain = msg.strain,
            remote = true,
        )
    }

    fun onOvercast(msg: MsgOvercastStrainS2C) {
        val minecraft = Minecraft.getInstance()
        val entity = minecraft.level?.getEntity(msg.entityId) as? AbstractClientPlayer ?: return
        val isSelf = minecraft.player?.id == msg.entityId
        if (!HexAnimeClientConfig.config.receiveRemoteEvents && !isSelf) return
        animation(entity)?.setOvercast(msg.strain)
    }

    fun onPulse(msg: MsgCastPulseS2C) {
        val minecraft = Minecraft.getInstance()
        val entity = minecraft.level?.getEntity(msg.entityId) as? AbstractClientPlayer ?: return
        val isSelf = minecraft.player?.id == msg.entityId
        if (!HexAnimeClientConfig.config.receiveRemoteEvents && !isSelf) return
        val profile = CastItemProfiles.byId(msg.profileId) ?: return
        val kind = CastPulseKind.fromNetwork(msg.kind) ?: return
        val anim = animation(entity)
        anim?.triggerPulse(
            hand = msg.hand,
            profile = profile,
            variant = msg.variant,
            strain = msg.strain,
            kind = kind,
        )
        val resonance = anim?.maxResonance(1f) ?: 0f
        MaterialFeedbackClient.onPulse(
            player = entity,
            hand = msg.hand,
            profile = profile,
            variant = msg.variant,
            strain = msg.strain,
            kind = kind,
            resonance = resonance,
        )
        if (kind == CastPulseKind.MISHAP) {
            ArcaneGeometryRenderer.triggerShatter(entity, MishapFlavor.fromVariant(msg.variant))
        }
        if (isSelf) {
            CastItemActivation.show(msg.displayStack, profile, kind, msg.strain)
            if (kind == CastPulseKind.MISHAP) {
                MishapScreenEffectClient.trigger(
                    MishapFlavor.fromVariant(msg.variant),
                    msg.forceScreenEffect,
                )
            }
            CameraShakeClient.trigger(kind, msg.variant, resonance)
        }
    }

    fun frame(player: AbstractClientPlayer, hand: InteractionHand, partialTick: Float): CastHandFrame =
        animation(player)?.frame(hand, partialTick) ?: CastHandFrame.EMPTY

    fun isMishapActive(player: AbstractClientPlayer, hand: InteractionHand): Boolean =
        animation(player)?.isMishapActive(hand) == true

    fun isEquipDrawActive(player: AbstractClientPlayer, hand: InteractionHand): Boolean =
        animation(player)?.isEquipDrawActive(hand) == true

    fun resonanceOf(player: AbstractClientPlayer, partialTick: Float): Float =
        animation(player)?.maxResonance(partialTick) ?: 0f

    fun elytraPose(player: AbstractClientPlayer, partialTick: Float): ElytraFirstPersonPose.Result =
        animation(player)?.elytraPose(partialTick) ?: ElytraFirstPersonPose.Result.ZERO

    fun animationOf(player: AbstractClientPlayer): CastItemAnimation? = animation(player)

    private fun animation(player: AbstractClientPlayer): CastItemAnimation? {
        val found = PlayerAnimationAccess.getPlayerAssociatedData(player).get(LAYER_ID)
        return (found as? CastItemLayer)?.animation
    }
}
