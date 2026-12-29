package dev.aether;

import java.util.*;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class Combat {
    private record Mark(Element element, long until) { }
    private static final Map<UUID, Mark> MARKS = new HashMap<>();
    private static final Map<UUID, Integer> ENERGY = new HashMap<>();
    public static final int MAX = 60;

    /** Only hostile mobs, so skills never hurt pets, villagers or friends. */
    public static List<LivingEntity> targets(ServerWorld w, Vec3d c, double r) {
        Box box = new Box(c.x - r, c.y - r, c.z - r, c.x + r, c.y + r, c.z + r);
        return w.getEntitiesByClass(LivingEntity.class, box,
            e -> e.isAlive() && e instanceof Monster && e.getEntityPos().distanceTo(c) <= r);
    }

    public static void hit(ServerPlayerEntity p, LivingEntity target, Element el, float amount) {
        ServerWorld w = (ServerWorld) target.getEntityWorld();
        long now = w.getServer().getTicks();
        Mark mark = MARKS.get(target.getUuid());
        Vec3d at = target.getEntityPos().add(0, 1, 0);
        if (mark != null && mark.until > now && mark.element != el) {
            amount *= 1.6f;
            MARKS.remove(target.getUuid());
            Anim.play(6, t -> Anim.ring(w, ParticleTypes.END_ROD, at, 0.4 + t * 0.35, t));
            p.sendMessage(Text.literal("REACTION! " + mark.element + " + " + el), true);
        } else {
            MARKS.put(target.getUuid(), new Mark(el, now + 100));
        }
        if (el == Element.PYRO) target.setOnFireFor(3f);
        if (el == Element.FROST) target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2));
        target.damage(w, w.getDamageSources().indirectMagic(p, p), amount);
    }

    public static int energy(ServerPlayerEntity p) { return ENERGY.getOrDefault(p.getUuid(), 0); }

    public static void gain(ServerPlayerEntity p, int n) {
        int e = Math.min(MAX, energy(p) + n);
        ENERGY.put(p.getUuid(), e);
        p.sendMessage(Text.literal(e == MAX ? "BURST READY (sneak + right-click)" : "Energy " + e + "/" + MAX), true);
    }

    public static void drain(ServerPlayerEntity p) { ENERGY.put(p.getUuid(), 0); }
}
