package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.event.EventManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Один кусок еды за ивент на игрока: поймал беглеца — получил свой кусок обратно. */
@EventBusSubscriber(modid = "bedlam")
public final class RunawayDinnerEvent extends BedlamEvent {
    public static final String ID = "runaway_dinner";
    private static final String RUNNER_TAG = "bedlam_runaway_dinner";
    private static final String DISPLAY_TAG = "bedlam_runaway_dinner_display";
    private static final int RUNNER_LIFETIME = 20 * 12;

    // Загруженный после перезапуска или выгрузки чанка беглец возвращает еду.
    // Делаем это на тике, а не посреди загрузки сущности и её пассажиров.
    private static final List<Chicken> RELOADED = new ArrayList<>();
    private final Set<UUID> surprised = new HashSet<>();
    private final Map<Chicken, Chase> runners = new HashMap<>();

    private record Chase(UUID player, long expiresAt) {}

    @EventBusSubscriber(modid = "bedlam", bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void onCommonSetup(FMLCommonSetupEvent event) {
            // Добавляем событие после регистрации базового набора Bedlam.
            event.enqueueWork(() -> EventManager.register(ID, 6, RunawayDinnerEvent::new));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onUseStart(LivingEntityUseItemEvent.Start event) {
        if (event.getDuration() > 0 && event.getEntity() instanceof ServerPlayer player
                && EventManager.currentEvent() instanceof RunawayDinnerEvent dinner
                && dinner.tryEscape(player, event.getItem())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isSpectator()
                && isRunner(event.getTarget())) {
            Chicken runner = (Chicken) event.getTarget();
            restore(runner, runner.position());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer && isRunner(event.getTarget())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (isRunner(event.getEntity())) {
            Chicken runner = (Chicken) event.getEntity();
            restore(runner, runner.position());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && isRunner(event.getEntity())) {
            RELOADED.add((Chicken) event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Pre event) {
        RELOADED.removeIf(chicken -> chicken.isRemoved()
                || !(chicken.level() instanceof ServerLevel level)
                || level.getEntity(chicken.getUUID()) != chicken
                || restore(chicken, chicken.position()));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        RELOADED.clear();
    }

    private static boolean isRunner(Entity entity) {
        return entity instanceof Chicken && entity.getTags().contains(RUNNER_TAG);
    }

    @Override
    public Component title() {
        return Component.literal("СБЕЖАВШИЙ УЖИН").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("На этот раз за едой придётся побегать").withStyle(ChatFormatting.YELLOW);
    }

    @Override
    public int durationTicks() {
        return 20 * 60;
    }

    private boolean tryEscape(ServerPlayer player, ItemStack stack) {
        var food = stack.get(DataComponents.FOOD);
        if (food == null || player.level().dimension() != Level.OVERWORLD || !player.isAlive()
                || player.isSpectator() || player.isCreative() || !player.canEat(food.canAlwaysEat())
                || player.getCooldowns().isOnCooldown(stack.getItem()) || surprised.contains(player.getUUID())) {
            return false;
        }

        ServerLevel level = player.serverLevel();
        Chicken chicken = EntityType.CHICKEN.create(level);
        Display.ItemDisplay display = EntityType.ITEM_DISPLAY.create(level);
        if (chicken == null || display == null) {
            return false;
        }

        ItemStack portion = stack.copyWithCount(1);
        chicken.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
        chicken.setBaby(true);
        // Ванильная курица служит ножками, а исходный предмет хранится в её экипировке.
        chicken.setItemSlot(EquipmentSlot.MAINHAND, portion);
        chicken.setCanPickUpLoot(false);
        chicken.setDropChance(EquipmentSlot.MAINHAND, 2.0F);
        chicken.setPersistenceRequired();

        display.setPos(chicken.getX(), chicken.getY(), chicken.getZ());
        if (!display.getSlot(0).set(portion.copy())) {
            return false;
        }
        display.addTag(DISPLAY_TAG);
        if (!level.addFreshEntity(chicken)) {
            return false;
        }
        if (!level.addFreshEntity(display) || !display.startRiding(chicken, true)) {
            display.discard();
            chicken.discard();
            return false;
        }

        chicken.addTag(RUNNER_TAG);
        stack.shrink(1);
        surprised.add(player.getUUID());
        runners.put(chicken, new Chase(player.getUUID(), level.getGameTime() + RUNNER_LIFETIME));
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
        chicken.setDeltaMovement(forward.scale(0.52).add(0.0, 0.27, 0.0));
        level.playSound(null, chicken.blockPosition(), SoundEvents.CHICKEN_AMBIENT, SoundSource.NEUTRAL, 1.0F, 1.65F);
        player.displayClientMessage(Component.literal("Твой ужин сбежал! Догони и ударь его."), true);
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        runners.entrySet().removeIf(entry -> {
            Chicken chicken = entry.getKey();
            if (chicken.isRemoved()) {
                return true;
            }
            Chase chase = entry.getValue();
            ServerPlayer target = ctx.server().getPlayerList().getPlayer(chase.player());
            if (target == null || !target.isAlive() || target.isSpectator() || target.level() != chicken.level()) {
                return restore(chicken, chicken.position());
            }
            if (ctx.level().getGameTime() >= chase.expiresAt() || target.distanceToSqr(chicken) > 24 * 24) {
                return restore(chicken, target.position());
            }
            if (age % 5 == 0) {
                Vec3 away = DefaultRandomPos.getPosAway(chicken, 7, 3, target.position());
                if (away != null) {
                    chicken.getNavigation().moveTo(away.x, away.y, away.z, 1.65);
                }
            }
            return false;
        });
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (var entry : runners.entrySet()) {
            Chicken chicken = entry.getKey();
            ServerPlayer target = ctx.server().getPlayerList().getPlayer(entry.getValue().player());
            Vec3 drop = target != null && target.isAlive() && target.level() == chicken.level()
                    ? target.position() : chicken.position();
            if (!chicken.isRemoved() && !restore(chicken, drop)) {
                RELOADED.add(chicken);
            }
        }
        runners.clear();
    }

    private static boolean restore(Chicken chicken, Vec3 pos) {
        if (chicken.isRemoved() || !(chicken.level() instanceof ServerLevel level)) {
            return false;
        }
        ItemStack portion = chicken.getItemBySlot(EquipmentSlot.MAINHAND);
        if (!portion.isEmpty()) {
            ItemEntity drop = new ItemEntity(level, pos.x, pos.y + 0.2, pos.z, portion.copy());
            drop.setDefaultPickUpDelay();
            if (!level.addFreshEntity(drop)) {
                return false;
            }
            chicken.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        for (Entity passenger : List.copyOf(chicken.getPassengers())) {
            if (passenger.getTags().contains(DISPLAY_TAG)) {
                passenger.discard();
            }
        }
        chicken.discard();
        return true;
    }
}
