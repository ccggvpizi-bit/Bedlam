package dev.bedlam.animations;

import dev.bedlam.animations.client.GunPoses;
import dev.bedlam.item.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = "bedlam")
public final class BedlamAnimations {
    public static final int USE_TICKS = 32;
    public static final int OPEN_TICK = 7;
    public static final int LIFT_TICK = 9;
    public static final int LIFT_TICKS = 6;
    public static final int LOWER_TICKS = 5;

    private BedlamAnimations() {}

    @EventBusSubscriber(modid = "bedlam", bus = EventBusSubscriber.Bus.MOD)
    public static final class Networking {
        @SubscribeEvent
        public static void registerPayloads(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToClient(GunMotion.TYPE, GunMotion.CODEC,
                    (payload, context) -> GunPoses.receive(payload));
        }
    }

    @SubscribeEvent
    public static void onUseTick(LivingEntityUseItemEvent.Tick event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getItem().is(ModItems.MONSTER_CAN)
                && event.getItem().getUseDuration(player) - event.getDuration() == OPEN_TICK) {
            player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                    SoundEvents.COPPER_BULB_TURN_ON, SoundSource.PLAYERS, 0.6F, 1.65F);
            HumanoidArm hand = player.getUsedItemHand() == InteractionHand.MAIN_HAND
                    ? player.getMainArm() : player.getMainArm().getOpposite();
            Vec3 forward = Vec3.directionFromRotation(0F, player.getYRot());
            Vec3 right = new Vec3(-forward.z, 0F, forward.x);
            Vec3 fizz = player.getEyePosition().add(forward.scale(0.35))
                    .add(right.scale(hand == HumanoidArm.RIGHT ? 0.18 : -0.18)).add(0, -0.4, 0);
            player.serverLevel().sendParticles(ParticleTypes.POOF, fizz.x, fizz.y, fizz.z,
                    3, 0.03, 0.04, 0.03, 0.015);
        }
    }
}
