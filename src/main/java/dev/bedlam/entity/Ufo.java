package dev.bedlam.entity;

import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Летающая тарелка. Две роли:
 *  - похититель: выбирает дружелюбное существо без имени (питомцы и именованные в безопасности),
 *    затягивает лучом, и оно исчезает;
 *  - стрелок: целится в игрока или враждебного моба, фиксирует точку (можно увернуться!) и бьёт лазером.
 * Тарелку можно сбить (стрелы, трезубец...) — выпадает инопланетный лут.
 */
public class Ufo extends FlyingMob {
    private static final EntityDataAccessor<Boolean> DATA_SHOOTER =
            SynchedEntityData.defineId(Ufo.class, EntityDataSerializers.BOOLEAN);
    private static final String TAG_ABDUCTING = "bedlam_abducting";
    private static final DustParticleOptions GREEN = new DustParticleOptions(new Vector3f(0.3F, 1.0F, 0.4F), 1.4F);
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1.0F, 0.1F, 0.1F), 1.6F);

    private int lifeTicks = 20 * 100;
    private boolean leaving;
    private int leaveTicks;
    private double angle = Math.random() * Math.PI * 2;
    private int cooldown = 40;
    private int abducted;
    private LivingEntity beamTarget;
    private Vec3 lockPos;
    private int charge;

    public Ufo(EntityType<? extends Ufo> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SHOOTER, false);
    }

    public boolean isShooter() {
        return this.entityData.get(DATA_SHOOTER);
    }

    public void setShooter(boolean shooter) {
        this.entityData.set(DATA_SHOOTER, shooter);
    }

    public void beginLeaving() {
        this.leaving = true;
        release();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // ------------------------------------------------------------------ поведение

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || !(this.level() instanceof ServerLevel sl)) {
            return;
        }
        if (--this.lifeTicks <= 0) {
            beginLeaving();
        }
        if (this.leaving) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.08, 0.0));
            if (++this.leaveTicks > 50) {
                sl.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 30, 1.5, 0.5, 1.5, 0.1);
                this.discard();
            }
            return;
        }

        Player anchor = sl.getNearestPlayer(this, 400.0);
        if (anchor == null) {
            return;
        }
        if (isShooter()) {
            shooterLogic(sl);
        } else {
            abductorLogic(sl);
        }
        move(sl, anchor);
    }

    private void move(ServerLevel sl, Player anchor) {
        double tx;
        double tz;
        if (!isShooter() && this.beamTarget != null && this.beamTarget.isAlive()) {
            tx = this.beamTarget.getX();
            tz = this.beamTarget.getZ();
        } else {
            this.angle += 0.02;
            tx = anchor.getX() + Math.cos(this.angle) * 22;
            tz = anchor.getZ() + Math.sin(this.angle) * 22;
        }
        double ground = anchor.getY();
        if (sl.hasChunkAt(new net.minecraft.core.BlockPos((int) tx, 64, (int) tz))) {
            ground = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) tx, (int) tz);
        }
        double ty = ground + 16 + Math.sin(this.tickCount * 0.1) * 1.0;
        Vec3 d = new Vec3(tx - getX(), ty - getY(), tz - getZ());
        double len = d.length();
        if (len > 0.01) {
            this.setDeltaMovement(d.scale(Math.min(0.9, len * 0.08) / len));
        }
    }

    // ------------------------------------------------------------------ похититель

    private static boolean isFriendly(LivingEntity e) {
        if (!e.isAlive() || e.hasCustomName() || e.isPassenger() || e.isVehicle() || e.getTags().contains(TAG_ABDUCTING)) {
            return false;
        }
        if (e instanceof TamableAnimal t && t.isTame()) {
            return false;
        }
        if (e instanceof AbstractHorse h && h.isTamed()) {
            return false;
        }
        if (e instanceof Mob m && m.isLeashed()) {
            return false;
        }
        return e instanceof Animal || e instanceof AbstractVillager || e instanceof IronGolem;
    }

    private void abductorLogic(ServerLevel sl) {
        if (this.beamTarget != null && (!this.beamTarget.isAlive() || this.beamTarget.isRemoved()
                || this.distanceToSqr(this.beamTarget) > 60.0 * 60.0)) {
            release();
        }
        if (this.beamTarget == null && --this.cooldown <= 0) {
            this.cooldown = 20;
            List<LivingEntity> list = sl.getEntitiesOfClass(LivingEntity.class,
                    this.getBoundingBox().inflate(48, 40, 48), Ufo::isFriendly);
            if (!list.isEmpty()) {
                this.beamTarget = list.get(this.random.nextInt(list.size()));
                this.beamTarget.addTag(TAG_ABDUCTING);
            }
        }
        if (this.beamTarget == null) {
            return;
        }
        double hd = Math.hypot(getX() - this.beamTarget.getX(), getZ() - this.beamTarget.getZ());
        if (hd < 4.0) {
            this.beamTarget.setNoGravity(true);
            this.beamTarget.setDeltaMovement(0.0, 0.22, 0.0);
            this.beamTarget.hurtMarked = true;
            this.beamTarget.setYRot(this.beamTarget.getYRot() + 14.0F);
            this.beamTarget.fallDistance = 0.0F;
            drawLine(sl, position().add(0, -0.4, 0),
                    this.beamTarget.position().add(0, this.beamTarget.getBbHeight() / 2, 0), GREEN, 0.7);
            if (this.beamTarget.getY() >= getY() - 2.0) {
                abduct(sl);
            }
        }
    }

    private void abduct(ServerLevel sl) {
        LivingEntity t = this.beamTarget;
        this.beamTarget = null;
        this.cooldown = 40;
        this.abducted++;
        sl.sendParticles(ParticleTypes.END_ROD, t.getX(), t.getY(), t.getZ(), 40, 0.5, 0.5, 0.5, 0.15);
        sl.playSound(null, t.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.5F, 0.6F);
        sl.playSound(null, t.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.5F, 1.2F);
        Component msg = Component.literal("Похищен: ").append(t.getDisplayName());
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(t) < 64.0 * 64.0) {
                p.displayClientMessage(msg, true);
            }
        }
        t.discard();
    }

    private void release() {
        if (this.beamTarget != null) {
            this.beamTarget.setNoGravity(false);
            this.beamTarget.removeTag(TAG_ABDUCTING);
            this.beamTarget = null;
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        release();
        super.remove(reason);
    }

    // ------------------------------------------------------------------ стрелок

    private void shooterLogic(ServerLevel sl) {
        if (this.charge > 0) {
            this.charge--;
            // телеграф: красное кольцо на земле и тонкий луч прицела
            for (int i = 0; i < 16; i++) {
                double a = Math.PI * 2 * i / 16 + this.tickCount * 0.2;
                sendDust(sl, RED, this.lockPos.x + Math.cos(a) * 2.5, this.lockPos.y + 0.2, this.lockPos.z + Math.sin(a) * 2.5);
            }
            if (this.charge == 0) {
                fire(sl);
            }
            return;
        }
        if (--this.cooldown > 0) {
            return;
        }
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class,
                this.getBoundingBox().inflate(46, 50, 46),
                e -> e.isAlive() && !(e instanceof Ufo)
                        && (e instanceof Player p ? !p.isSpectator() : e instanceof Enemy));
        if (targets.isEmpty()) {
            this.cooldown = 20;
            return;
        }
        LivingEntity t = targets.get(this.random.nextInt(targets.size()));
        this.lockPos = t.position();
        this.charge = 25;
        this.cooldown = 70 + this.random.nextInt(40);
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 3.0F, 1.4F);
    }

    private void fire(ServerLevel sl) {
        drawLine(sl, position().add(0, -0.4, 0), this.lockPos, RED, 0.4);
        sl.explode(null, this.lockPos.x, this.lockPos.y, this.lockPos.z, 1.8F, Level.ExplosionInteraction.NONE);
        sl.sendParticles(ParticleTypes.FLAME, this.lockPos.x, this.lockPos.y + 0.5, this.lockPos.z, 30, 0.8, 0.6, 0.8, 0.05);
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 3.0F, 1.6F);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(this.lockPos.x - 2.8, this.lockPos.y - 2, this.lockPos.z - 2.8,
                        this.lockPos.x + 2.8, this.lockPos.y + 3, this.lockPos.z + 2.8), x -> !(x instanceof Ufo))) {
            e.hurt(sl.damageSources().mobAttack(this), 7.0F);
            e.igniteForSeconds(3.0F);
        }
    }

    // ------------------------------------------------------------------ визуал

    private void drawLine(ServerLevel sl, Vec3 a, Vec3 b, DustParticleOptions dust, double step) {
        int n = Math.max(2, (int) (a.distanceTo(b) / step));
        for (int i = 0; i <= n; i++) {
            Vec3 p = a.lerp(b, (double) i / n);
            sendDust(sl, dust, p.x, p.y, p.z);
        }
    }

    private void sendDust(ServerLevel sl, DustParticleOptions dust, double x, double y, double z) {
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(x, y, z) < 96.0 * 96.0) {
                sl.sendParticles(p, dust, true, x, y, z, 1, 0.1, 0.1, 0.1, 0.0);
            }
        }
    }

    // ------------------------------------------------------------------ звуки, лут, сохранение

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.BEACON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        level.explode(null, getX(), getY(), getZ(), 2.0F, Level.ExplosionInteraction.NONE);
        this.spawnAtLocation(new ItemStack(Items.AMETHYST_SHARD, 4 + this.random.nextInt(5)));
        this.spawnAtLocation(new ItemStack(Items.GLOWSTONE_DUST, 3 + this.random.nextInt(6)));
        this.spawnAtLocation(new ItemStack(Items.REDSTONE, 4 + this.random.nextInt(8)));
        this.spawnAtLocation(new ItemStack(Items.ENDER_PEARL, 1 + this.random.nextInt(3)));
        if (this.random.nextInt(4) == 0) {
            this.spawnAtLocation(new ItemStack(Items.DIAMOND, 1 + this.random.nextInt(2)));
        }
        ExperienceOrb.award(level, position(), 25 + 6 * this.abducted);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Shooter", isShooter());
        tag.putInt("LifeTicks", this.lifeTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setShooter(tag.getBoolean("Shooter"));
        if (tag.contains("LifeTicks")) {
            this.lifeTicks = tag.getInt("LifeTicks");
        }
    }
}
