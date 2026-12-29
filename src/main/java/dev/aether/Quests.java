package dev.aether;

import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

/** Progress is stored as tags on the player: aq_stage_N and aq_kills_N. */
public final class Quests {
    private static int read(ServerPlayerEntity p, String key) {
        for (String t : p.getCommandTags()) if (t.startsWith(key)) return Integer.parseInt(t.substring(key.length()));
        return 0;
    }

    private static void write(ServerPlayerEntity p, String key, int value) {
        p.getCommandTags().removeIf(t -> t.startsWith(key));
        p.addCommandTag(key + value);
    }

    private static void say(ServerPlayerEntity p, String who, String line) {
        p.sendMessage(Text.literal("<" + who + "> " + line));
    }

    public static void talk(ServerPlayerEntity p, Entity npc) {
        if (npc.getCommandTags().contains("aether_healer")) {
            p.setHealth(p.getMaxHealth());
            Combat.gain(p, Combat.MAX);
            say(p, "Sister Mira", "Rest a moment. Your strength returns.");
            celebrate(p);
            return;
        }
        switch (read(p, "aq_stage_")) {
            case 0 -> {
                write(p, "aq_stage_", 1);
                write(p, "aq_kills_", 0);
                say(p, "Lyra", "Monsters crowd the shrines. Defeat 5, then come back.");
            }
            case 1 -> {
                if (read(p, "aq_kills_") < 5) say(p, "Lyra", "Progress: " + read(p, "aq_kills_") + "/5");
                else {
                    write(p, "aq_stage_", 2);
                    p.giveItemStack(new ItemStack(Aether.CRYSTAL, 8));
                    say(p, "Lyra", "Take these crystals. Now wake a boss at an altar and defeat it.");
                    celebrate(p);
                }
            }
            case 2 -> say(p, "Lyra", "Use a crystal on an altar. Sneak while doing it to call the Ember Tyrant.");
            case 3 -> {
                write(p, "aq_stage_", 4);
                p.giveItemStack(new ItemStack(Aether.STORM_SWORD));
                say(p, "Lyra", "You did it. This blade is yours.");
                celebrate(p);
            }
            default -> say(p, "Lyra", "The skies are calm, traveler.");
        }
    }

    public static void onKill(ServerPlayerEntity p, Entity victim) {
        int stage = read(p, "aq_stage_");
        if (stage == 1) write(p, "aq_kills_", Math.min(5, read(p, "aq_kills_") + 1));
        if (stage == 2 && Bosses.isBoss(victim)) write(p, "aq_stage_", 3);
    }

    private static void celebrate(ServerPlayerEntity p) {
        ServerWorld w = (ServerWorld) p.getEntityWorld();
        Vec3d c = p.getEntityPos();
        Anim.sound(w, c, SoundEvents.ENTITY_PLAYER_LEVELUP, 1.2f);
        Anim.play(25, t -> Anim.ring(w, ParticleTypes.END_ROD, c.add(0, t * 0.1, 0), 1.0, t * 0.4));
    }
}
