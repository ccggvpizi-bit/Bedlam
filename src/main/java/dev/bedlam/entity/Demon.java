package dev.bedlam.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Демоны адского вторжения. Один класс, четыре вида:
 * 0 — бес (мелкий, быстрый, поджигает), 1 — палач (огромный, медленный, бьёт очень больно),
 * 2 — инфернал (колдун: огненные столпы по месту, где вы стояли), 3 — владыка бездны (босс).
 */
public class Demon extends Monster {
    public static final int IMP = 0;
    public static final int BRUTE = 1;
    public static final int CASTER = 2;
    public static final int LORD = 3;

    private static final EntityDataAccessor<Integer> DATA_VARIANT =
            SynchedEntityData.defineId(Demon.class, EntityDataSerializers.INT);

    private int lifeTicks = 20 * 150;
    private Vec3 lock;
    private int charge;
    private int cooldown = 60;

    public Demon(EntityType<? extends Demon> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, IMP);
    }

    public int variant() {
        return this.entityData.get(DATA_VARIANT);
    }

    /** Задаёт вид, характеристики (включая размер), снаряжение и имя. */
    public void setup(int variant, String name) {
        this.entityData.set(DATA_VARIANT, variant);
        double scale;
        double hp;
        double dmg;
        double speed;
        double kb;
        switch (variant) {
            case BRUTE -> { scale = 1.5; hp = 70; dmg = 12; speed = 0.23; kb = 0.6; }
            case CASTER -> { scale = 1.1; hp = 32; dmg = 5; speed = 0.27; kb = 0.0; }
            case LORD -> { scale = 2.2; hp = 240; dmg = 16; speed = 0.26; kb = 1.0; }
            default -> { scale = 0.65; hp = 10; dmg = 3; speed = 0.40; kb = 0.0; }
        }
        this.getAttribute(Attributes.SCALE).setBaseValue(scale);
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        this.setHealth((float) hp);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(dmg);
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
        this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(kb);
        if (variant == BRUTE || variant == LORD) {
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(variant == LORD ? Items.NETHERITE_AXE : Items.IRON_AXE));
        } else if (variant == CASTER) {
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BLAZE_ROD));
        }
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        this.setCustomName(Component.literal(name));
        this.setCustomNameVisible(true);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            target.igniteForSeconds(variant() == IMP ? 4.0F : 3.0F);
        }
        return hit;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide && this.random.nextInt(4) == 0) {
            this.level().addParticle(ParticleTypes.FLAME, this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0, 0.02, 0);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || !(this.level() instanceof ServerLevel sl)) {
            return;
        }
        if (--this.lifeTicks <= 0) {
            sl.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1, getZ(), 30, 0.4, 0.8, 0.4, 0.05);
            this.discard();
            return;
        }
        if (variant() >= CASTER) {
            hellfire(sl);
        }
    }

    /** Огненный столп: фиксирует место под целью, 30 тиков предупреждения (красно-оранжевое кольцо), потом удар. */
    private void hellfire(ServerLevel sl) {
        LivingEntity t = this.getTarget();
        if (this.charge > 0) {
            this.charge--;
            double radius = variant() == LORD ? 4.5 : 2.5;
            for (int i = 0; i < 18; i++) {
                double a = Math.PI * 2 * i / 18 + this.tickCount * 0.25;
                sl.sendParticles(ParticleTypes.FLAME, this.lock.x + Math.cos(a) * radius, this.lock.y + 0.15,
                        this.lock.z + Math.sin(a) * radius, 1, 0.0, 0.0, 0.0, 0.0);
            }
            if (this.charge == 0) {
                erupt(sl);
            }
            return;
        }
        double minD = 5.0 * 5.0;
        double maxD = 28.0 * 28.0;
        if (--this.cooldown <= 0 && t != null && this.distanceToSqr(t) > minD && this.distanceToSqr(t) < maxD) {
            this.lock = t.position();
            this.charge = 30;
            this.cooldown = (variant() == LORD ? 70 : 100) + this.random.nextInt(50);
            sl.playSound(null, getX(), getY(), getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2.0F, 0.6F);
        }
    }

    private void erupt(ServerLevel sl) {
        boolean lord = variant() == LORD;
        double radius = lord ? 4.5 : 2.5;
        sl.sendParticles(ParticleTypes.LAVA, lock.x, lock.y + 0.5, lock.z, 40, radius * 0.5, 0.5, radius * 0.5, 0.0);
        sl.sendParticles(ParticleTypes.FLAME, lock.x, lock.y + 2, lock.z, 120, radius * 0.4, 2.5, radius * 0.4, 0.08);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, lock.x, lock.y + 3, lock.z, 40, radius * 0.4, 2.0, radius * 0.4, 0.05);
        sl.explode(null, lock.x, lock.y, lock.z, lord ? 3.0F : 1.8F, Level.ExplosionInteraction.NONE);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class,
                new AABB(lock.x - radius, lock.y - 2, lock.z - radius, lock.x + radius, lock.y + 4, lock.z + radius),
                x -> !(x instanceof Demon))) {
            e.hurt(sl.damageSources().mobAttack(this), lord ? 12.0F : 8.0F);
            e.igniteForSeconds(5.0F);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        this.spawnAtLocation(new ItemStack(Items.BLAZE_POWDER, 1 + this.random.nextInt(3)));
        this.spawnAtLocation(new ItemStack(Items.MAGMA_CREAM, this.random.nextInt(3)));
        this.spawnAtLocation(new ItemStack(Items.GOLD_NUGGET, 2 + this.random.nextInt(6)));
        if (variant() == CASTER && this.random.nextInt(4) == 0) {
            this.spawnAtLocation(new ItemStack(Items.NETHERITE_SCRAP));
        }
        if (variant() == LORD) {
            this.spawnAtLocation(new ItemStack(Items.NETHERITE_SCRAP, 3));
            this.spawnAtLocation(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
            this.spawnAtLocation(new ItemStack(Items.NETHER_STAR));
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.PIGLIN_BRUTE_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PIGLIN_BRUTE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PIGLIN_BRUTE_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", variant());
        tag.putInt("LifeTicks", this.lifeTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_VARIANT, tag.getInt("Variant"));
        if (tag.contains("LifeTicks")) {
            this.lifeTicks = tag.getInt("LifeTicks");
        }
    }
}
