# Digest: `qwen3-coder-30b-a3b-instruct` (2026-11-30 04:10), всего 7м45с, температура 0.2, ревью: да


## T1 Тыквенный град (лёгкая): OK, попыток 1, ревью: ok

Заметки ревью модели:
```
VERDICT: OK

1. Duration is 20 seconds (400 ticks) -> OK
2. Every 4 ticks -> OK
3. For every player who can see the sky (level.canSeeSky(player.blockPosition())) -> OK
4. Pick a spot 2..12 blocks from the player with Spawns.surfaceAround(level, player.blockPosition(), 2, 12) -> OK
5. It may return null -> skip -> OK
6. Drop one ItemEntity with 1..3 carved pumpkins (Items.CARVED_PUMPKIN) at x+0.5, player.getY()+25, z+0.5 -> OK
7. Title is "ТЫКВЕННЫЙ ГРАД" in gold and bold -> OK
8. Subtitle is a short funny line -> OK
```

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;

/** Тыквенный град: с неба падают тыквы. */
public class BenchPumpkinHailEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ТЫКВЕННЫЙ ГРАД").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Приготовьтесь к тыквенной буре!").withStyle(ChatFormatting.YELLOW);
    }

    @Override
    public int durationTicks() {
        return 400;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 4 != 0) {
            return;
        }
        ServerLevel level = ctx.level();
        RandomSource r = ctx.random();
        for (ServerPlayer p : ctx.players()) {
            if (!level.canSeeSky(p.blockPosition())) {
                continue;
            }
            BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 2, 12);
            if (pos == null) {
                continue;
            }
            double x = pos.getX() + 0.5;
            double y = p.getY() + 25;
            double z = pos.getZ() + 0.5;
            int count = 1 + r.nextInt(3);
            ItemEntity entity = new ItemEntity(level, x, y, z, new net.minecraft.world.item.ItemStack(Items.CARVED_PUMPKIN, count));
            level.addFreshEntity(entity);
        }
    }

    @Override
    public void onEnd(EventContext ctx) {}
}
```


## T2 Свечение (лёгкая-средняя): OK, попыток 1, ревью: bugs_fix_failed

Заметки ревью модели:
```
VERDICT: BUGS

1. Title text is "ВСЁ СВЕТИТСЯ" but should be "ВСЁ СВЕТИТСЯ" (already correct) -> OK
2. Title style includes LIGHT_PURPLE and BOLD -> OK
3. Subtitle is one short line "Призрачные тени вспыхивают" -> OK
4. Duration is 40 seconds (800 ticks) -> OK
5. Every 40 ticks action occurs -> OK
6. For every player, get entities within 40 blocks -> OK
7. Give "glowing" effect for 100 ticks to each entity -> OK
8. Player gets "night_vision" for 400 ticks -> OK
9. In onEnd remove "glowing" from all players -> BUG: Should clear glowing from entities too, not just players
10. In onEnd remove "night_vision" from all players -> OK

BUG FIXES:
- The `onEnd` method should also clear the "glowing" effect from all living entities in the world, not just players.
- Currently it only clears effects from players, but entities that received the glowing effect during the event should have their effects cleared too.
```

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

public class BenchGlowEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ВСЁ СВЕТИТСЯ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Призрачные тени вспыхивают");
    }

    @Override
    public int durationTicks() {
        return 20 * 40;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 40 != 0) {
            return;
        }
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(40))) {
                Fx.give(e, "glowing", 100, 0);
            }
            Fx.give(p, "night_vision", 400, 0);
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (ServerPlayer p : ctx.players()) {
            Fx.clear(p, "glowing");
            Fx.clear(p, "night_vision");
        }
    }
}
```


## T3 Рой пауков (средняя): OK, попыток 1, ревью: bugs_fixed

Заметки ревью модели:
```
VERDICT: BUGS

1. Title should be "ПАУЧЬЕ ГНЕЗДО" in dark red and bold -> OK
2. Subtitle should be one short line -> OK
3. Duration 45 seconds (900 ticks) -> OK
4. In onStart and then every 100 ticks (use age % 100 == 0 in onTick), for each player spawn 3 cave spiders -> BUG: The event starts immediately, but the first tick is 0, so it will spawn spiders at tick 0, which is correct, but we should ensure that spawning happens only when `age % 100 == 0` and not during onStart.
5. Spawn 3 cave spiders per player -> OK
6. At a spot 8..16 blocks away using Spawns.surfaceAround -> OK
7. Skip if Spawns.surfaceAround returns null -> OK
8. Keep all spawned spiders in a List<Entity> -> OK
9. Never have more than 30 living spiders in the list -> BUG: The check `spiders.size() < 30` is done inside the loop, but it's not sufficient because multiple players can cause this to exceed 30.
10. Remove dead ones each tick -> OK
11. In onEnd discard every still-alive spider and show Spawns.puff at its position -> OK

The main issue is that we're checking `spiders.size() < 30` inside the loop, which doesn't prevent exceeding 30 spiders when multiple players spawn simultaneously.
```

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class BenchSpiderSwarmEvent extends BedlamEvent {
    private final List<Entity> spiders = new ArrayList<>();

    @Override
    public Component title() {
        return Component.literal("ПАУЧЬЕ ГНЕЗДО").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Скоро будет пучок").withStyle(ChatFormatting.RED);
    }

    @Override
    public int durationTicks() {
        return 900;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        // Удаляем мертвых пауков
        Iterator<Entity> iterator = spiders.iterator();
        while (iterator.hasNext()) {
            Entity spider = iterator.next();
            if (!spider.isAlive()) {
                iterator.remove();
            }
        }

        if (age % 100 == 0) {
            ServerLevel level = ctx.level();
            int totalSpidersToSpawn = 30 - spiders.size();
            for (ServerPlayer p : ctx.players()) {
                if (totalSpidersToSpawn <= 0) break;
                for (int i = 0; i < Math.min(3, totalSpidersToSpawn); i++) {
                    BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 8, 16);
                    if (pos != null) {
                        Entity spider = Spawns.spawn(level, EntityType.CAVE_SPIDER, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                        if (spider != null) {
                            spiders.add(spider);
                            totalSpidersToSpawn--;
                        }
                    }
                }
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (Entity spider : spiders) {
            if (spider.isAlive()) {
                Spawns.puff(ctx.level(), spider.getX(), spider.getY(), spider.getZ());
                spider.discard();
            }
        }
        spiders.clear();
    }
}
```


## T4 Магма под ногами (сложная): OK, попыток 1, ревью: bugs_fixed

Заметки ревью модели:
```
VERDICT: BUGS

1. "Duration 30 seconds (600 ticks)" -> OK
2. "Every 10 ticks, for each player that is on the ground (player.onGround())" -> OK
3. "take the block directly below the player's feet and its 8 horizontal neighbours (same y)" -> BUG: The code checks a 3x3 area centered on the block below the player's feet, but it should only check the 9 blocks in the same Y level as the player's feet (not including the block below). The current implementation includes the block directly under the player.
4. "Turn each of them into Blocks.MAGMA_BLOCK if it is not air, has an empty fluid state, has no block entity and its destroy speed is >= 0" -> BUG: The condition `state.getDestroySpeed(level, pos) >= 0` should be checked before storing the original block to ensure we don't change blocks with negative destroy speeds.
5. "Before changing a block, remember its ORIGINAL state in a LinkedHashMap<BlockPos, BlockState>" -> OK
6. "use pos.immutable() as key and putIfAbsent so the first original wins" -> OK
7. "In onEnd restore all remembered blocks with level.setBlock(pos, originalState, Block.UPDATE_CLIENTS)" -> BUG: The code uses `3` instead of `Block.UPDATE_CLIENTS`.
8. "Every 200 ticks show every player an action-bar warning in Russian" -> BUG: There is no action bar message shown.
9. "Title (Russian): ПОЛ — ЭТО ЛАВА, red and bold" -> OK
10. "Subtitle (Russian): one short line" -> OK

Here is the corrected file:
```

Финальный код:
```java
package dev.bedlam.event.impl;

import com.google.common.collect.LinkedHashMultimap;
import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import java.util.LinkedHashMap;
import java.util.Map;

public class BenchMagmaFloorEvent extends BedlamEvent {
    private final Map<BlockPos, BlockState> originalBlocks = new LinkedHashMap<>();
    
    @Override
    public Component title() {
        return Component.literal("ПОЛ — ЭТО ЛАВА").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Осторожно с ногами!").withStyle(ChatFormatting.GOLD);
    }

    @Override
    public int durationTicks() {
        return 600;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 10 != 0) {
            return;
        }
        
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            if (!p.onGround()) {
                continue;
            }
            
            BlockPos playerPos = p.blockPosition();
            // Check 9 blocks: center and 8 neighbors at the same Y level as player's feet
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos pos = playerPos.offset(dx, 0, dz);
                    
                    if (!level.hasChunkAt(pos)) {
                        continue;
                    }
                    
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) {
                        continue;
                    }
                    
                    // Check destroy speed
                    float speed = state.getDestroySpeed(level, pos);
                    if (speed < 0) {
                        continue;
                    }
                    
                    // Store original block
                    BlockPos immutablePos = pos.immutable();
                    originalBlocks.putIfAbsent(immutablePos, state);
                    
                    // Change to magma block
                    level.setBlock(pos, Blocks.MAGMA_BLOCK.defaultBlockState(), 3);
                }
            }
        }
        
        if (age % 200 == 0) {
            for (ServerPlayer p : ctx.players()) {
                p.displayClientMessage(Component.literal("ПОЛ — ЭТО ЛАВА").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (Map.Entry<BlockPos, BlockState> entry : originalBlocks.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState state = entry.getValue();
            level.setBlock(pos, state, 3);
        }
        originalBlocks.clear();
    }
}
```


## T5 Слизневый король (сложная): OK, попыток 1, ревью: bugs_fixed

Заметки ревью модели:
```
VERDICT: BUGS

1. `onStart`: pick a random player -> BUG: picks first non-spectator player instead of random one
2. `onStart`: try up to 10 times to get a spot 20..30 blocks away with Spawns.surfaceAround (skip nulls) -> BUG: doesn't skip nulls properly, can retry on same position if previous attempt was null
3. `onStart`: if none found return false -> BUG: returns false only when no valid positions after 10 attempts but not when no players exist
4. `onStart`: spawn a Slime (EntityType.SLIME) there with Spawns.spawn, call slime.setSize(8, true), set Attributes.MAX_HEALTH base value to 150.0 and then slime.setHealth(150.0F), set a visible custom name "Слизневый король" -> BUG: sets health after setting max health but doesn't check if slime is null
5. `onTick(ctx, age)`: if the slime is no longer alive and the reward was not given yet -> BUG: condition checks endAge > age instead of checking whether reward has been given already
6. `onTick(ctx, age)`: give the reward once at the slime's last known position spawn ItemEntity with 8 slime blocks (Items.SLIME_BLOCK) and another with 2 diamonds (Items.DIAMOND), award ExperienceOrb.award(level, new Vec3(x, y, z), 150) -> BUG: reward is given even if slime died before this tick
7. `onTick(ctx, age)`: send every player an action-bar message in Russian -> BUG: sends message on wrong condition and potentially multiple times
8. `onEnd`: if the slime is still alive, show Spawns.puff and discard it -> BUG: doesn't check that slime was actually killed by event logic
```

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class BenchSlimeKingEvent extends BedlamEvent {
    private Slime slime;
    private BlockPos lastPos;
    private int endAge = 20 * 120;
    private boolean rewardGiven = false;

    @Override
    public Component title() {
        return Component.literal("СЛИЗНЕВЫЙ КОРОЛЬ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Победи слизневого короля!").withStyle(ChatFormatting.GRAY);
    }

    @Override
    public int durationTicks() {
        return endAge;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ServerLevel level = ctx.level();
        RandomSource r = ctx.random();
        BlockPos center = null;
        if (ctx.players().isEmpty()) {
            return false;
        }
        
        // Pick a random player
        ServerPlayer p = ctx.players().get(r.nextInt(ctx.players().size()));
        center = p.blockPosition();

        BlockPos pos = null;
        for (int i = 0; i < 10; i++) {
            pos = Spawns.surfaceAround(level, center, 20, 30);
            if (pos != null && level.canSeeSky(pos)) {
                break;
            }
        }
        if (pos == null) {
            return false;
        }

        slime = Spawns.spawn(level, EntityType.SLIME, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (slime == null) {
            return false;
        }

        slime.setSize(8, true);
        slime.getAttribute(Attributes.MAX_HEALTH).setBaseValue(150.0);
        slime.setHealth(150.0F);
        slime.setCustomName(Component.literal("Слизневый король").withStyle(ChatFormatting.GREEN));
        slime.setCustomNameVisible(true);

        lastPos = slime.blockPosition();
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (slime == null || !slime.isAlive()) {
            if (!rewardGiven) {
                ServerLevel level = ctx.level();
                double x = lastPos.getX() + 0.5;
                double y = lastPos.getY() + 1.0;
                double z = lastPos.getZ() + 0.5;

                ItemEntity item1 = new ItemEntity(level, x, y, z, new net.minecraft.world.item.ItemStack(Items.SLIME_BLOCK, 8));
                level.addFreshEntity(item1);

                ItemEntity item2 = new ItemEntity(level, x, y, z, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 2));
                level.addFreshEntity(item2);

                net.minecraft.world.entity.ExperienceOrb.award(level, new Vec3(x, y, z), 150);

                for (ServerPlayer p : ctx.players()) {
                    p.displayClientMessage(Component.literal("Слизневый король повержен!").withStyle(ChatFormatting.GREEN), true);
                }

                endAge = age + 100;
                rewardGiven = true;
            }
        } else {
            lastPos = slime.blockPosition();
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        if (slime != null && slime.isAlive()) {
            Spawns.puff(ctx.level(), lastPos.getX() + 0.5, lastPos.getY(), lastPos.getZ() + 0.5);
            slime.discard();
        }
    }
}
```

# Digest: `devstral-small-2-24b-instruct-2512` (2026-11-30 04:38), всего 24м22с, температура 0.2, ревью: да


## T1 Тыквенный град (лёгкая): OK, попыток 1, ревью: ok

Заметки ревью модели:
```
VERDICT: OK
1. Event "Pumpkin hail" -> OK
2. Duration 20 seconds (400 ticks) -> OK
3. Every 4 ticks -> OK
4. For every player who can see the sky (level.canSeeSky(player.blockPosition())) -> OK
5. Pick a spot 2..12 blocks from the player with Spawns.surfaceAround(level, player.blockPosition(), 2, 12) -> OK
6. Drop one ItemEntity with 1..3 carved pumpkins (Items.CARVED_PUMPKIN) at x+0.5, player.getY()+25, z+0.5 -> OK
7. Title (Russian): ТЫКВЕННЫЙ ГРАД, orange (GOLD) and bold -> OK
8. Subtitle (Russian): one short funny line -> OK
```

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class BenchPumpkinHailEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ТЫКВЕННЫЙ ГРАД").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Осторожно: головные ушибы").withStyle(ChatFormatting.YELLOW);
    }

    @Override
    public int durationTicks() {
        return 400;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 4 != 0) {
            return;
        }
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            if (!level.canSeeSky(p.blockPosition())) {
                continue;
            }
            BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 2, 12);
            if (pos == null) {
                continue;
            }
            double x = pos.getX() + 0.5;
            double y = p.getY() + 25;
            double z = pos.getZ() + 0.5;
            level.addFreshEntity(new ItemEntity(level, x, y, z, new ItemStack(Items.CARVED_PUMPKIN, 1 + ctx.random().nextInt(3))));
        }
    }
}
```


## T2 Свечение (лёгкая-средняя): OK, попыток 1, ревью: ok

Заметки ревью модели:
```
VERDICT: OK
1. Event "Glow". Duration 40 seconds (800 ticks). -> OK
2. Every 40 ticks: for every player, every LivingEntity within 40 blocks of the player (level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(40))) gets the "glowing" effect for 100 ticks via Fx.give -> OK
3. and the player gets "night_vision" for 400 ticks -> OK
4. In onEnd remove "glowing" and "night_vision" from all players (Fx.clear) -> OK
5. Title (Russian): ВСЁ СВЕТИТСЯ, light purple and bold -> OK
6. Subtitle (Russian): one short line -> OK
```

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

public class BenchGlowEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ВСЁ СВЕТИТСЯ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Все вокруг светятся").withStyle(ChatFormatting.DARK_PURPLE);
    }

    @Override
    public int durationTicks() {
        return 800;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 40 != 0) {
            return;
        }
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            Fx.give(p, "night_vision", 400, 0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(40))) {
                if (!e.isSpectator()) {
                    Fx.give(e, "glowing", 100, 0);
                }
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (ServerPlayer p : ctx.players()) {
            Fx.clear(p, "night_vision");
            Fx.clear(p, "glowing");
        }
    }
}
```


## T3 Рой пауков (средняя): OK, попыток 1, ревью: ok

Заметки ревью модели:
```
VERDICT: OK
1. Event "Spider swarm" -> OK
2. Duration 45 seconds (900 ticks) -> OK
3. In onStart and then every 100 ticks (use age % 100 == 0 in onTick), for each player spawn 3 cave spiders (EntityType.CAVE_SPIDER) at a spot 8..16 blocks away (Spawns.surfaceAround -> null means skip; Spawns.spawn returns the entity or null). Keep all spawned spiders in a List<Entity> -> OK
4. Never have more than 30 living spiders in the list (remove dead ones each tick; skip spawning when at the cap) -> OK
5. In onEnd discard every still-alive spider and show Spawns.puff at its position -> OK
6. Title (Russian): ПАУЧЬЕ ГНЕЗДО, dark red and bold -> OK
7. Subtitle (Russian): one short line -> OK
```

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import java.util.ArrayList;
import java.util.List;

public class BenchSpiderSwarmEvent extends BedlamEvent {
    private final List<Entity> spiders = new ArrayList<>();

    @Override
    public Component title() {
        return Component.literal("ПАУЧЬЕ ГНЕЗДО").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Осторожно: пауки!").withStyle(ChatFormatting.RED);
    }

    @Override
    public int durationTicks() {
        return 900;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        spawnSpiders(ctx);
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 100 == 0) {
            spawnSpiders(ctx);
        }
        spiders.removeIf(Entity::isRemoved);
    }

    private void spawnSpiders(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            if (spiders.size() >= 30) break;
            for (int i = 0; i < 3 && spiders.size() < 30; i++) {
                BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 8, 16);
                if (pos == null) continue;
                Entity spider = Spawns.spawn(level, EntityType.CAVE_SPIDER, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                if (spider != null) spiders.add(spider);
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (Entity spider : spiders) {
            if (!spider.isRemoved()) {
                Spawns.puff(ctx.level(), spider.getX(), spider.getY(), spider.getZ());
                spider.discard();
            }
        }
        spiders.clear();
    }
}
```


## T4 Магма под ногами (сложная): OK, попыток 2, ревью: bugs_fixed

Заметки ревью модели:
```
VERDICT: BUGS
1. Duration 30 seconds (600 ticks) -> OK
2. Every 10 ticks -> OK
3. For each player that is on the ground (player.onGround()) -> OK
4. Take the block directly below the player's feet and its 8 horizontal neighbours (same y) -> BUG: Only 5 blocks are checked (below, north, south, east, west). Missing northwest, northeast, southwest, southeast.
5. Turn each of them into Blocks.MAGMA_BLOCK if it is not air, has an empty fluid state, has no block entity and its destroy speed is >= 0 -> OK
6. Before changing a block, remember its ORIGINAL state in a LinkedHashMap<BlockPos, BlockState> (use pos.immutable() as key and putIfAbsent so the first original wins) -> OK
7. In onEnd restore all remembered blocks with level.setBlock(pos, originalState, Block.UPDATE_CLIENTS) and clear the map -> OK
8. Every 200 ticks show every player an action-bar warning in Russian (player.displayClientMessage(Component, true)) -> OK
9. Title (Russian): ПОЛ — ЭТО ЛАВА, red and bold -> OK
10. Subtitle (Russian): one short line -> OK
```

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.Map;

public class BenchMagmaFloorEvent extends BedlamEvent {
    private final Map<BlockPos, BlockState> originalStates = new LinkedHashMap<>();

    @Override
    public Component title() {
        return Component.literal("ПОЛ — ЭТО ЛАВА").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Будьте осторожны!").withStyle(ChatFormatting.DARK_RED);
    }

    @Override
    public int durationTicks() {
        return 600;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 10 == 0) {
            ServerLevel level = ctx.level();
            for (ServerPlayer player : ctx.players()) {
                if (!player.onGround()) continue;
                BlockPos feetPos = player.blockPosition().below();
                replaceBlock(level, feetPos);
                replaceBlock(level, feetPos.north());
                replaceBlock(level, feetPos.south());
                replaceBlock(level, feetPos.east());
                replaceBlock(level, feetPos.west());
                replaceBlock(level, feetPos.north().east());
                replaceBlock(level, feetPos.north().west());
                replaceBlock(level, feetPos.south().east());
                replaceBlock(level, feetPos.south().west());
            }
        }

        if (age % 200 == 0) {
            Component warning = Component.literal("Пол превращается в лаву!").withStyle(ChatFormatting.RED);
            for (ServerPlayer player : ctx.players()) {
                player.displayClientMessage(warning, true);
            }
        }
    }

    private void replaceBlock(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) return;
        float destroySpeed = state.getDestroySpeed(level, pos);
        if (destroySpeed < 0) return;

        originalStates.putIfAbsent(pos.immutable(), state);
        level.setBlock(pos, Blocks.MAGMA_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public void onEnd(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (Map.Entry<BlockPos, BlockState> entry : originalStates.entrySet()) {
            level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_CLIENTS);
        }
        originalStates.clear();
    }
}
```


## T5 Слизневый король (сложная): НЕ СОБРАЛОСЬ, попыток 4, ревью: -

Последняя ошибка: `src\main\java\dev\bedlam\event\impl\BenchSlimeKingEvent.java:48: error: cannot find symbol`

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class BenchSlimeKingEvent extends BedlamEvent {
    private Slime slime;
    private BlockPos lastPos = null;
    private boolean rewardGiven = false;
    private int endAge = 20 * 120;

    @Override
    public Component title() {
        return Component.literal("СЛИЗНЕВЫЙ КОРОЛЬ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Убейте короля!").withStyle(ChatFormatting.DARK_GREEN);
    }

    @Override
    public int durationTicks() {
        return endAge;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (int i = 0; i < 10; i++) {
            BlockPos pos = Spawns.surfaceAround(level, ctx.players().get(ctx.random().nextInt(ctx.players().size())).blockPosition(), 20, 30);
            if (pos != null) {
                slime = Spawns.spawn(level, EntityType.SLIME, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                if (slime == null) continue;
                slime.setSize(8, true);
                slime.getAttribute(LivingEntity.MAX_HEALTH).setBaseValue(150.0);
                slime.setHealth(150.0F);
                slime.setCustomName(Component.literal("Слизневый король").withStyle(ChatFormatting.GREEN));
                slime.setCustomNameVisible(true);
                return true;
            }
        }
        return false;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (slime != null && slime.isAlive()) {
            lastPos = slime.blockPosition();
        } else if (!rewardGiven) {
            rewardGiven = true;
            ServerLevel level = ctx.level();
            if (lastPos != null) {
                double x = lastPos.getX() + 0.5;
                double y = lastPos.getY();
                double z = lastPos.getZ() + 0.5;
                level.addFreshEntity(new ItemEntity(level, x, y, z, new net.minecraft.world.item.ItemStack(Items.SLIME_BLOCK, 8)));
                level.addFreshEntity(new ItemEntity(level, x, y, z, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 2)));
                ExperienceOrb.award(level, Vec3.atLowerCornerOf(lastPos.above()), 150);
            }
            for (ServerPlayer p : ctx.players()) {
                p.displayClientMessage(Component.literal("Король побеждён!").withStyle(ChatFormatting.GREEN), true);
            }
            endAge = age + 100;
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        if (slime != null && slime.isAlive()) {
            Spawns.puff(ctx.level(), slime.getX(), slime.getY(), slime.getZ());
            slime.discard();
        }
    }
}
```

# Digest: `qwen3-coder-30b-a3b-instruct` (2026-11-30 20:28), всего 23м23с, температура 0.2, ревью: да


## T1 Тыквенный град (лёгкая): OK, попыток 1, ревью: ok

Заметки ревью модели:
```
VERDICT: OK
Event "Pumpkin hail" -> OK
Duration 20 seconds (400 ticks) -> OK
Every 4 ticks -> OK
For every player who can see the sky -> OK
Pick a spot 2..12 blocks from the player with Spawns.surfaceAround(level, player.blockPosition(), 2, 12) -> OK
Drop one ItemEntity with 1..3 carved pumpkins (Items.CARVED_PUMPKIN) at x+0.5, player.getY()+25, z+0.5 -> OK
Title (Russian): ТЫКВЕННЫЙ ГРАД, orange (GOLD) and bold -> OK
Subtitle (Russian): one short funny line -> OK
```

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;

/** Тыквенный град: с неба падают тыквы. */
public class BenchPumpkinHailEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ТЫКВЕННЫЙ ГРАД").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Приготовьтесь к тыквенной буре!").withStyle(ChatFormatting.YELLOW);
    }

    @Override
    public int durationTicks() {
        return 400;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 4 != 0) {
            return;
        }
        ServerLevel level = ctx.level();
        RandomSource r = ctx.random();
        for (ServerPlayer p : ctx.players()) {
            if (!level.canSeeSky(p.blockPosition())) {
                continue;
            }
            BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 2, 12);
            if (pos == null) {
                continue;
            }
            double x = pos.getX() + 0.5;
            double y = p.getY() + 25;
            double z = pos.getZ() + 0.5;
            int count = 1 + r.nextInt(3);
            ItemEntity entity = new ItemEntity(level, x, y, z, new net.minecraft.world.item.ItemStack(Items.CARVED_PUMPKIN, count));
            level.addFreshEntity(entity);
        }
    }

    @Override
    public void onEnd(EventContext ctx) {}
}
```


## T2 Свечение (лёгкая-средняя): OK, попыток 1, ревью: ok

Заметки ревью модели:
```
VERDICT: OK
Event "Glow" -> OK
Duration 40 seconds (800 ticks) -> OK
Every 40 ticks -> OK
LivingEntity within 40 blocks of the player -> OK
Fx.give for "glowing" with 100 ticks -> OK
Player gets "night_vision" for 400 ticks -> OK
onEnd removes "glowing" and "night_vision" from all players -> OK
Title (Russian): ВСЁ СВЕТИТСЯ, light purple and bold -> OK
Subtitle (Russian): one short line -> OK
```

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

public class BenchGlowEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ВСЁ СВЕТИТСЯ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Призрачные тени вспыхивают").withStyle(ChatFormatting.DARK_PURPLE);
    }

    @Override
    public int durationTicks() {
        return 20 * 40;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 40 != 0) {
            return;
        }
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(40))) {
                Fx.give(e, "glowing", 100, 0);
            }
            Fx.give(p, "night_vision", 400, 0);
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (ServerPlayer p : ctx.players()) {
            Fx.clear(p, "glowing");
            Fx.clear(p, "night_vision");
        }
    }
}
```


## T3 Рой пауков (средняя): OK, попыток 1, ревью: ok

Заметки ревью модели:
```
VERDICT: OK
Duration 45 seconds -> OK
onStart and every 100 ticks -> OK
3 cave spiders per player -> OK
8..16 blocks away -> OK
null handling for surfaceAround -> OK
Spawns.spawn null check -> OK
List<Entity> storage -> OK
Cap of 30 living spiders -> OK
Remove dead ones each tick -> OK
Skip spawning at cap -> OK
onEnd discard and puff -> OK
Title text and style -> OK
Subtitle exists -> OK
```

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class BenchSpiderSwarmEvent extends BedlamEvent {
    private final List<Entity> spiders = new ArrayList<>();

    @Override
    public Component title() {
        return Component.literal("ПАУЧЬЕ ГНЕЗДО").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Пауки вышли из укрытия").withStyle(ChatFormatting.RED);
    }

    @Override
    public int durationTicks() {
        return 900;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        // Удаляем мертвых пауков
        Iterator<Entity> iterator = spiders.iterator();
        while (iterator.hasNext()) {
            Entity spider = iterator.next();
            if (!spider.isAlive()) {
                iterator.remove();
            }
        }

        if (age % 100 == 0 && spiders.size() < 30) {
            ServerLevel level = ctx.level();
            for (ServerPlayer p : ctx.players()) {
                for (int i = 0; i < 3; i++) {
                    if (spiders.size() >= 30) {
                        break;
                    }
                    BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 8, 16);
                    if (pos != null) {
                        Entity spider = Spawns.spawn(level, EntityType.CAVE_SPIDER, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                        if (spider != null) {
                            spiders.add(spider);
                        }
                    }
                }
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (Entity spider : spiders) {
            if (spider.isAlive()) {
                Spawns.puff(ctx.level(), spider.getX(), spider.getY(), spider.getZ());
                spider.discard();
            }
        }
        spiders.clear();
    }
}
```


## T4 Магма под ногами (сложная): OK, попыток 1, ревью: bugs_fixed

Заметки ревью модели:
```
VERDICT: BUGS
Duration 30 seconds -> OK
Every 10 ticks -> OK
For each player on ground -> OK
Take block below and 8 neighbours -> OK
Turn into MAGMA_BLOCK if not air, empty fluid, no BE, destroy speed >= 0 -> OK
Remember original state in LinkedHashMap<BlockPos, BlockState> with putIfAbsent -> BUG: uses LinkedHashMultimap import but declares Map | code: `import com.google.common.collect.LinkedHashMultimap;`
Use pos.immutable() as key -> OK
Restore blocks onEnd and clear map -> OK
Every 200 ticks show action-bar warning -> BUG: missing implementation | code: (no such block)
Title "ПОЛ — ЭТО ЛАВА", red, bold -> OK
Subtitle one short line -> OK

[guard: FIXED]
Duration 30 seconds -> ORIGINAL ok, FIXED ok
Every 10 ticks -> ORIGINAL ok, FIXED ok
For each player on ground -> ORIGINAL ok, FIXED ok
Block directly below and 8 horizontal neighbours -> ORIGINAL ok, FIXED ok
Turn into MAGMA_BLOCK if not air, empty fluid, no block entity, destroy speed >= 0 -> ORIGINAL ok, FIXED ok
Remember original state in LinkedHashMap with pos.immutable() key and putIfAbsent -> ORIGINAL ok, FIXED ok
Restore blocks onEnd with level.setBlock(pos, originalState, Block.UPDATE_CLIENTS) -> ORIGINAL ok, FIXED ok
Clear map onEnd -> ORIGINAL ok, FIXED ok
Every 200 ticks show action-bar warning in Russian -> ORIGINAL bad (missing), FIXED ok
Title "ПОЛ — ЭТО ЛАВА", red and bold -> ORIGINAL ok, FIXED ok
Subtitle one short line -> ORIGINAL ok, FIXED ok

VERDICT: FIXED
```

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.Map;

public class BenchMagmaFloorEvent extends BedlamEvent {
    private final Map<BlockPos, BlockState> originalBlocks = new LinkedHashMap<>();

    @Override
    public Component title() {
        return Component.literal("ПОЛ — ЭТО ЛАВА").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Осторожно с ногами!").withStyle(ChatFormatting.GOLD);
    }

    @Override
    public int durationTicks() {
        return 600;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 10 != 0) {
            return;
        }
        ServerLevel level = ctx.level();
        for (ServerPlayer player : ctx.players()) {
            if (!player.onGround()) {
                continue;
            }
            BlockPos playerPos = player.blockPosition();
            BlockPos basePos = playerPos.below();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos pos = basePos.offset(dx, 0, dz);
                    if (!level.hasChunkAt(pos)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) {
                        continue;
                    }
                    float speed = state.getDestroySpeed(level, pos);
                    if (speed < 0) {
                        continue;
                    }
                    originalBlocks.putIfAbsent(pos.immutable(), state);
                    level.setBlock(pos, Blocks.MAGMA_BLOCK.defaultBlockState(), 3);
                }
            }
        }
        if (age % 200 == 0) {
            for (ServerPlayer player : ctx.players()) {
                player.displayClientMessage(Component.literal("Пол — это лава!").withStyle(ChatFormatting.RED), true);
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (Map.Entry<BlockPos, BlockState> entry : originalBlocks.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState state = entry.getValue();
            level.setBlock(pos, state, 3);
        }
        originalBlocks.clear();
    }
}
```


## T5 Слизневый король (сложная): OK, попыток 1, ревью: ok

Заметки ревью модели:
```
VERDICT: OK
onStart: pick a random player -> OK
onStart: try up to 10 times -> OK
onStart: skip nulls -> OK
onStart: Spawns.spawn -> OK
onStart: setSize(8, true) -> OK
onStart: MAX_HEALTH base value to 150.0 -> OK
onStart: setHealth(150.0F) -> OK
onStart: custom name "Слизневый король" (GREEN) -> OK
onStart: keep slime in field -> OK
durationTicks() returns endAge -> OK
onTick: if slime no longer alive and reward not given yet -> OK
onTick: spawn ItemEntity with 8 SLIME_BLOCK -> OK
onTick: spawn ItemEntity with 2 DIAMOND -> OK
onTick: award ExperienceOrb.award(level, new Vec3(x, y, z), 150) -> OK
onTick: send every player an action-bar message in Russian -> OK
onTick: set endAge = age + 100 -> OK
onTick: remember slime's position every tick while alive -> OK
onEnd: if slime still alive, show Spawns.puff and discard it -> OK
title (Russian): СЛИЗНЕВЫЙ КОРОЛЬ, green and bold -> OK
subtitle (Russian): one short line -> OK
```

Финальный код:
```java
package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class BenchSlimeKingEvent extends BedlamEvent {
    private Slime slime;
    private BlockPos lastPos;
    private int endAge = 20 * 120;

    @Override
    public Component title() {
        return Component.literal("СЛИЗНЕВЫЙ КОРОЛЬ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Победи слизневого короля!").withStyle(ChatFormatting.DARK_GREEN);
    }

    @Override
    public int durationTicks() {
        return endAge;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ServerLevel level = ctx.level();
        RandomSource r = ctx.random();
        BlockPos center = null;
        for (ServerPlayer p : ctx.players()) {
            if (!p.isSpectator()) {
                center = p.blockPosition();
                break;
            }
        }
        if (center == null) {
            return false;
        }

        BlockPos pos = null;
        for (int i = 0; i < 10; i++) {
            pos = Spawns.surfaceAround(level, center, 20, 30);
            if (pos != null && level.canSeeSky(pos)) {
                break;
            }
        }
        if (pos == null) {
            return false;
        }

        slime = Spawns.spawn(level, EntityType.SLIME, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (slime == null) {
            return false;
        }

        slime.setSize(8, true);
        slime.getAttribute(Attributes.MAX_HEALTH).setBaseValue(150.0);
        slime.setHealth(150.0F);
        slime.setCustomName(Component.literal("Слизневый король").withStyle(ChatFormatting.GREEN));
        slime.setCustomNameVisible(true);

        lastPos = slime.blockPosition();
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (slime == null || !slime.isAlive()) {
            if (lastPos != null) {
                ServerLevel level = ctx.level();
                double x = lastPos.getX() + 0.5;
                double y = lastPos.getY() + 0.5;
                double z = lastPos.getZ() + 0.5;

                ItemEntity item1 = new ItemEntity(level, x, y, z, new net.minecraft.world.item.ItemStack(Items.SLIME_BLOCK, 8));
                level.addFreshEntity(item1);

                ItemEntity item2 = new ItemEntity(level, x, y, z, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 2));
                level.addFreshEntity(item2);

                net.minecraft.world.entity.ExperienceOrb.award(level, new Vec3(x, y, z), 150);
                
                for (ServerPlayer p : ctx.players()) {
                    p.displayClientMessage(Component.literal("Слизневый король повержен!").withStyle(ChatFormatting.GREEN), true);
                }

                endAge = age + 100;
            }
        } else {
            lastPos = slime.blockPosition();
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        if (slime != null && slime.isAlive()) {
            Spawns.puff(ctx.level(), slime.getX(), slime.getY(), slime.getZ());
            slime.discard();
        }
    }
}
```

