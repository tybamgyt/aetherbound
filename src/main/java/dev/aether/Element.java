package dev.aether;

import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;

public enum Element {
    PYRO, FROST, STORM;

    public ParticleEffect particle() {
        return switch (this) {
            case PYRO -> ParticleTypes.FLAME;
            case FROST -> ParticleTypes.SNOWFLAKE;
            case STORM -> ParticleTypes.ELECTRIC_SPARK;
        };
    }
}
