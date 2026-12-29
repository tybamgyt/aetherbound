package dev.aether;

import java.util.*;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

public final class Bosses {
    private static final Map<MobEntity, ServerBossBar> ACTIVE = new HashMap<>();

    public static void summon(ServerWorld w, Vec3d at, boolean storm) {
        Anim.sound(w, at, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 0.6f);
        Anim.play(40, t -> {
            Anim.ring(w, storm ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.FLAME, at.add(0, t * 0.2, 0), 3 - t * 0.06, t * 0.3);
            Anim.line(w, ParticleTypes.END_ROD, at, at.add(0, 8, 0), 0.3);
        });
        Anim.later(40, () -> {
            Entity e = (storm ? EntityType.WITHER_SKELETON : EntityType.HUSK).create(w, SpawnReason.EVENT);
            if (!(e instanceof MobEntity boss)) return;
            boss.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
            boss.addCommandTag(storm ? "aether_boss_storm" : "aether_boss_ember");
            boss.setCustomName(Text.literal(storm ? "Vael, Storm Warden" : "Ignar, Ember Tyrant"));
            boss.setPersistent();
            boss.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(300);
            boss.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(9);
            boss.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(2.2);
            boss.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            boss.getAttributeInstance(EntityAttributes.FOLLOW_RANGE).setBaseValue(40);
            boss.setHealth(300);
            w.spawnEntity(boss);
        });
    }

    /** Called on entity load, so boss bars survive a restart. */
    public static void track(Entity e) {
        if (e instanceof MobEntity m && isBoss(m)) {
            ACTIVE.put(m, new ServerBossBar(m.getDisplayName(), BossBar.Color.PURPLE, BossBar.Style.NOTCHED_10));
        }
    }

    public static boolean isBoss(Entity e) {
        return e.getCommandTags().contains("aether_boss_storm") || e.getCommandTags().contains("aether_boss_ember");
    }

    public static void tick(int time) {
        ACTIVE.entrySet().removeIf(entry -> {
            MobEntity boss = entry.getKey();
            ServerBossBar bar = entry.getValue();
            if (boss.isRemoved() || !boss.isAlive()) {
                bar.clearPlayers();
                return true;
            }
            ServerWorld w = (ServerWorld) boss.getEntityWorld();
            float hp = boss.getHealth() / boss.getMaxHealth();
            bar.setPercent(hp);
            for (ServerPlayerEntity p : w.getServer().getPlayerManager().getPlayerList()) {
                if (p.getEntityWorld() == w && p.squaredDistanceTo(boss) < 2500) bar.addPlayer(p);
                else bar.removePlayer(p);
            }
            boolean enraged = hp < 0.5f;
            if (time % (enraged ? 70 : 120) == 0) attack(w, boss, enraged);
            return false;
        });
    }

    /** Every attack shows a warning first so it can be dodged. */
    private static void attack(ServerWorld w, MobEntity boss, boolean enraged) {
        boolean storm = boss.getCommandTags().contains("aether_boss_storm");
        var particle = storm ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.FLAME;
        List<ServerPlayerEntity> near = w.getPlayers(p -> !p.isSpectator() && !p.isCreative() && p.squaredDistanceTo(boss) < 900);
        if (near.isEmpty()) return;
        boolean slam = Math.random() < 0.4;
        List<Vec3d> spots = slam ? List.of(boss.getEntityPos()) : near.stream().map(Entity::getEntityPos).toList();
        double radius = slam ? (enraged ? 8 : 6) : 2.5;
        for (Vec3d spot : spots) {
            Anim.play(30, t -> {
                if (t % 3 == 0) {
                    Anim.ring(w, particle, spot.add(0, 0.2, 0), radius, t * 0.1);
                    Anim.ring(w, particle, spot.add(0, 0.2, 0), radius * t / 30.0, 0);
                }
            });
            Anim.later(30, () -> {
                if (!boss.isAlive()) return;
                Anim.line(w, ParticleTypes.END_ROD, spot.add(0, 12, 0), spot, storm ? 1.0 : 0.2);
                Anim.dot(w, ParticleTypes.EXPLOSION_EMITTER, spot);
                Anim.sound(w, spot, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, storm ? 1.3f : 0.6f);
                for (ServerPlayerEntity p : near) {
                    if (p.getEntityWorld() == w && p.getEntityPos().distanceTo(spot) <= radius) {
                        p.damage(w, w.getDamageSources().mobAttack(boss), 10);
                        if (!storm) p.setOnFireFor(3f);
                    }
                }
            });
        }
    }

    public static void onDeath(LivingEntity boss) {
        ServerWorld w = (ServerWorld) boss.getEntityWorld();
        Vec3d c = boss.getEntityPos();
        Anim.sound(w, c, SoundEvents.ENTITY_PLAYER_LEVELUP, 0.7f);
        Anim.play(50, t -> Anim.ring(w, ParticleTypes.END_ROD, c.add(0, t * 0.1, 0), t * 0.2, t * 0.2));
        w.spawnEntity(new ItemEntity(w, c.x, c.y + 1, c.z, new ItemStack(Aether.CRYSTAL, 16)));
    }

    public static void clear() {
        ACTIVE.values().forEach(ServerBossBar::clearPlayers);
        ACTIVE.clear();
    }
}
