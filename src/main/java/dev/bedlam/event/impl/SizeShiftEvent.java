package dev.bedlam.event.impl;

import dev.bedlam.Bedlam;
import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** 8. Размерный сдвиг: игроки становятся крошечными, все остальные существа вокруг — огромными. */
public class SizeShiftEvent extends BedlamEvent {
    private static final ResourceLocation ID = Bedlam.id("size_shift");
    private final List<UUID> touched = new ArrayList<>();

    @Override
    public Component title() {
        return Component.literal("РАЗМЕРНЫЙ СДВИГ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Вы стали маленькими. Мир — нет.").withStyle(ChatFormatting.DARK_PURPLE);
    }

    @Override
    public int durationTicks() {
        return 20 * 60;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 40 != 0) {
            return;
        }
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            scale(p, -0.6); // 1.0 -> 0.4
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                    p.getBoundingBox().inflate(40), x -> !(x instanceof Player))) {
                scale(e, 1.2); // 1.0 -> 2.2
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (UUID id : touched) {
            Entity e = level.getEntity(id);
            if (e instanceof LivingEntity living) {
                AttributeInstance inst = living.getAttribute(Attributes.SCALE);
                if (inst != null) {
                    inst.removeModifier(ID);
                }
            }
        }
        touched.clear();
    }

    private void scale(LivingEntity entity, double amount) {
        AttributeInstance inst = entity.getAttribute(Attributes.SCALE);
        if (inst == null || inst.hasModifier(ID)) {
            return;
        }
        // transient: не сохраняется в мир, при перезаходе сам исчезнет
        inst.addTransientModifier(new AttributeModifier(ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        touched.add(entity.getUUID());
    }
}
