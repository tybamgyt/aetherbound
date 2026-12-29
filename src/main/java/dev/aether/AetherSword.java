package dev.aether;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class AetherSword extends Item {
    private final Element element;

    public AetherSword(Element element, Settings settings) {
        super(settings);
        this.element = element;
    }

    @Override
    public void postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.postHit(stack, target, attacker);
        if (attacker instanceof ServerPlayerEntity p) {
            ServerWorld w = (ServerWorld) p.getEntityWorld();
            Anim.slash(w, element.particle(), p.getEntityPos().add(0, 1.1, 0), p.getYaw(), Math.random() * 2 - 1);
            Combat.gain(p, 8);
        }
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        if (!(user instanceof ServerPlayerEntity p)) return ActionResult.SUCCESS;
        ServerWorld w = (ServerWorld) world;
        ItemStack stack = p.getStackInHand(hand);
        if (p.isSneaking()) {
            if (Combat.energy(p) < Combat.MAX) {
                p.sendMessage(Text.literal("Not enough energy"), true);
                return ActionResult.FAIL;
            }
            Combat.drain(p);
            burst(w, p);
            p.getItemCooldownManager().set(stack, 100);
        } else {
            skill(w, p);
            p.getItemCooldownManager().set(stack, 80);
        }
        p.swingHand(hand, true);
        return ActionResult.SUCCESS;
    }

    private void skill(ServerWorld w, ServerPlayerEntity p) {
        Vec3d start = p.getEntityPos();
        Vec3d look = p.getRotationVector();
        switch (element) {
            case PYRO -> {
                // Flame dash with a double helix trail
                p.takeKnockback(1.6, -look.x, -look.z);
                p.knockedBack = true;
                Anim.sound(w, start, SoundEvents.ENTITY_BLAZE_SHOOT, 0.8f);
                Anim.play(12, t -> {
                    Vec3d c = p.getEntityPos().add(0, 1, 0);
                    for (int s = 0; s < 2; s++) {
                        double a = t * 0.9 + s * Math.PI;
                        Anim.dot(w, element.particle(), c.add(Math.cos(a), Math.sin(a) * 0.8, Math.sin(a)));
                    }
                    if (t % 4 == 0) for (LivingEntity e : Combat.targets(w, c, 2.5)) Combat.hit(p, e, element, 5);
                });
            }
            case FROST -> {
                // Expanding ice ring
                Anim.sound(w, start, SoundEvents.BLOCK_GLASS_BREAK, 1.4f);
                Anim.play(10, t -> Anim.ring(w, element.particle(), start.add(0, 0.3, 0), 0.6 * (t + 1), t * 0.2));
                Anim.later(5, () -> { for (LivingEntity e : Combat.targets(w, start, 6)) Combat.hit(p, e, element, 7); });
            }
            case STORM -> {
                // Chain lightning
                Vec3d from = start.add(0, 1.2, 0);
                int delay = 0;
                for (LivingEntity e : Combat.targets(w, start, 10).stream().limit(4).toList()) {
                    Vec3d a = from;
                    Vec3d b = e.getEntityPos().add(0, 1, 0);
                    Anim.later(delay, () -> {
                        Anim.line(w, element.particle(), a, b, 0.6);
                        Anim.sound(w, b, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.8f);
                        if (e.isAlive()) Combat.hit(p, e, element, 6);
                    });
                    from = b;
                    delay += 3;
                }
                Anim.ring(w, element.particle(), start.add(0, 1, 0), 1.2, 0);
            }
        }
    }

    private void burst(ServerWorld w, ServerPlayerEntity p) {
        Vec3d c = p.getEntityPos();
        Anim.sound(w, c, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1.6f);
        // Charge-up: rising spiral
        Anim.play(20, t -> {
            for (int s = 0; s < 3; s++) {
                double a = t * 0.5 + s * Math.PI * 2 / 3;
                double r = 2.5 - t * 0.1;
                Anim.dot(w, element.particle(), c.add(Math.cos(a) * r, t * 0.15, Math.sin(a) * r));
            }
        });
        switch (element) {
            case PYRO -> {
                // Meteor, then shockwave
                Vec3d f = p.getRotationVector();
                Vec3d aim = c.add(f.x * 6, 0, f.z * 6);
                Anim.later(20, () -> Anim.play(12, t -> {
                    Vec3d m = aim.add(8 - t * 0.7, 14 - t * 1.2, 0);
                    w.spawnParticles(ParticleTypes.FLAME, m.x, m.y, m.z, 10 << Anim.quality, 0.5, 0.5, 0.5, 0.02);
                }));
                Anim.later(32, () -> {
                    Anim.dot(w, ParticleTypes.EXPLOSION_EMITTER, aim);
                    Anim.play(10, t -> Anim.ring(w, element.particle(), aim.add(0, 0.2, 0), t * 0.8, 0));
                    for (LivingEntity e : Combat.targets(w, aim, 8)) Combat.hit(p, e, element, 22);
                });
            }
            case FROST -> Anim.later(20, () -> Anim.play(80, t -> {
                // Spinning blizzard dome
                for (int k = 0; k < 4; k++) {
                    double h = k * 1.3;
                    Anim.ring(w, element.particle(), c.add(0, h, 0), 7 - k * 1.2, t * (k % 2 == 0 ? 0.15 : -0.15));
                }
                if (t % 20 == 0) for (LivingEntity e : Combat.targets(w, c, 7)) Combat.hit(p, e, element, 6);
            }));
            case STORM -> Anim.later(20, () -> Anim.play(60, t -> {
                // Orbiting blades plus sky strikes
                Vec3d now = p.getEntityPos();
                for (int k = 0; k < 6; k++) {
                    double a = t * 0.3 + k * Math.PI / 3;
                    Vec3d blade = now.add(Math.cos(a) * 3, 1, Math.sin(a) * 3);
                    Anim.line(w, element.particle(), blade, blade.add(0, 1.2, 0), 0);
                }
                if (t % 15 == 0) for (LivingEntity e : Combat.targets(w, now, 9)) {
                    Vec3d at = e.getEntityPos();
                    Anim.line(w, ParticleTypes.END_ROD, at.add(0, 10, 0), at, 0.8);
                    Anim.sound(w, at, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.2f);
                    Combat.hit(p, e, element, 7);
                }
            }));
        }
    }
}
