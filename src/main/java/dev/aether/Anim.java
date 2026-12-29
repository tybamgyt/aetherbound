package dev.aether;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.function.IntConsumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Vec3d;

/** Tick-based particle animations. */
public final class Anim {
    private static final List<Task> TASKS = new ArrayList<>();
    private static final List<Task> ADDED = new ArrayList<>();
    /** 0 = low, 1 = medium, 2 = high */
    public static int quality = 1;

    private static final class Task {
        int age;
        final int length;
        final IntConsumer step;
        Task(int length, IntConsumer step) { this.length = length; this.step = step; }
    }

    public static void play(int ticks, IntConsumer step) { ADDED.add(new Task(ticks, step)); }

    public static void later(int ticks, Runnable r) {
        play(ticks + 1, t -> { if (t == ticks) r.run(); });
    }

    public static void tick() {
        TASKS.addAll(ADDED);
        ADDED.clear();
        TASKS.removeIf(t -> {
            t.step.accept(t.age++);
            return t.age >= t.length;
        });
    }

    public static void clear() { TASKS.clear(); ADDED.clear(); }

    public static void dot(ServerWorld w, ParticleEffect p, Vec3d at) {
        w.spawnParticles(p, at.x, at.y, at.z, 1, 0, 0, 0, 0);
    }

    public static void ring(ServerWorld w, ParticleEffect p, Vec3d c, double r, double spin) {
        int n = 12 << quality;
        for (int i = 0; i < n; i++) {
            double a = spin + Math.PI * 2 * i / n;
            dot(w, p, c.add(Math.cos(a) * r, 0, Math.sin(a) * r));
        }
    }

    public static void line(ServerWorld w, ParticleEffect p, Vec3d a, Vec3d b, double jitter) {
        int n = 6 + 6 * quality;
        for (int i = 0; i <= n; i++) {
            double f = (double) i / n;
            dot(w, p, new Vec3d(
                a.x + (b.x - a.x) * f + (Math.random() - 0.5) * jitter,
                a.y + (b.y - a.y) * f + (Math.random() - 0.5) * jitter,
                a.z + (b.z - a.z) * f + (Math.random() - 0.5) * jitter));
        }
    }

    /** Crescent slash in front of a position, drawn over 4 ticks. */
    public static void slash(ServerWorld w, ParticleEffect p, Vec3d origin, float yaw, double tilt) {
        double base = Math.toRadians(yaw + 90);
        play(4, t -> {
            for (int i = 0; i < 3 + 3 * quality; i++) {
                double f = (t + i / (3.0 + 3 * quality)) / 4.0;
                double a = base - 1.3 + 2.6 * f;
                for (double r = 2.0; r <= 2.6; r += 0.3) {
                    dot(w, p, origin.add(Math.cos(a) * r, (f - 0.5) * tilt, Math.sin(a) * r));
                }
            }
        });
    }

    public static void sound(ServerWorld w, Vec3d at, SoundEvent s, float pitch) {
        w.playSound(null, at.x, at.y, at.z, s, SoundCategory.PLAYERS, 1f, pitch);
    }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("aether-quality.txt"); }

    public static void load() {
        try { quality = Math.clamp(Integer.parseInt(Files.readString(file()).trim()), 0, 2); }
        catch (IOException | NumberFormatException ignored) { }
    }

    public static void save() {
        try { Files.writeString(file(), Integer.toString(quality)); }
        catch (IOException ignored) { }
    }
}
