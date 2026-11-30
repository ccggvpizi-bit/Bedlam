package dev.bedlam.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Оживший блок: блок с ручками и ножками и именем. Бывает добрым (идёт за игроком, бьёт врагов)
 * или злым (нападает на игроков). Через какое-то время засыпает и снова становится блоком.
 */
public class LivingBlock extends PathfinderMob {
    private static final EntityDataAccessor<BlockState> DATA_BLOCK =
            SynchedEntityData.defineId(LivingBlock.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Boolean> DATA_HOSTILE =
            SynchedEntityData.defineId(LivingBlock.class, EntityDataSerializers.BOOLEAN);

    private int lifeTicks = 20 * 120;

    public LivingBlock(EntityType<? extends LivingBlock> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 22.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BLOCK, Blocks.STONE.defaultBlockState());
        builder.define(DATA_HOSTILE, false);
    }

    public void setup(BlockState state, boolean hostile, String name) {
        this.entityData.set(DATA_BLOCK, state);
        this.entityData.set(DATA_HOSTILE, hostile);
        this.setCustomName(Component.literal(name));
        this.setCustomNameVisible(true);
    }

    public BlockState blockState() {
        return this.entityData.get(DATA_BLOCK);
    }

    public boolean isHostile() {
        return this.entityData.get(DATA_HOSTILE);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, false));
        this.goalSelector.addGoal(4, new FollowPlayerGoal(this, () -> !this.isHostile()));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this, LivingEntity.class, 10, true, false, this::wantsToAttack));
    }

    private boolean wantsToAttack(LivingEntity t) {
        if (t == this) {
            return false;
        }
        if (this.isHostile()) {
            return t instanceof Player || t instanceof Goblin
                    || (t instanceof LivingBlock b && !b.isHostile());
        }
        return t instanceof Enemy || (t instanceof LivingBlock b && b.isHostile());
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && --this.lifeTicks <= 0) {
            fallAsleep();
        }
    }

    /** Снова становится обычным блоком (или выпадает предметом, если место занято). */
    public void fallAsleep() {
        if (this.level() instanceof ServerLevel sl && this.isAlive()) {
            BlockPos p = this.blockPosition();
            if (sl.getBlockState(p).canBeReplaced()) {
                sl.setBlock(p, this.blockState(), 3);
            } else {
                this.spawnAtLocation(new ItemStack(this.blockState().getBlock()));
            }
            sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.5, getZ(), 8, 0.2, 0.3, 0.2, 0.02);
            this.discard();
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        this.spawnAtLocation(new ItemStack(this.blockState().getBlock()));
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.STONE_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.STONE_BREAK;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.STONE_STEP, 0.15F, 1.0F);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Block", BuiltInRegistries.BLOCK.getKey(this.blockState().getBlock()).toString());
        tag.putBoolean("Hostile", this.isHostile());
        tag.putInt("LifeTicks", this.lifeTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Block")) {
            Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(tag.getString("Block")));
            this.entityData.set(DATA_BLOCK, b.defaultBlockState());
        }
        this.entityData.set(DATA_HOSTILE, tag.getBoolean("Hostile"));
        if (tag.contains("LifeTicks")) {
            this.lifeTicks = tag.getInt("LifeTicks");
        }
    }
}
