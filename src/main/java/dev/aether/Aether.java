package dev.aether;

import java.util.function.Function;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.entity.mob.Monster;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.gen.GenerationStep;

public class Aether implements ModInitializer {
    public static Item CRYSTAL, PYRO_SWORD, FROST_SWORD, STORM_SWORD;
    public static Block CRYSTAL_ORE, RUNE_STONE, ALTAR;

    private static Identifier id(String name) { return Identifier.of("aether", name); }

    private static Item item(String name, Function<Item.Settings, Item> make, Item.Settings s) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id(name));
        return Registry.register(Registries.ITEM, key, make.apply(s.registryKey(key)));
    }

    private static Item sword(String name, Element el) {
        return item(name, s -> new AetherSword(el, s),
            new Item.Settings().sword(ToolMaterial.DIAMOND, 3f, -2.4f).rarity(Rarity.EPIC));
    }

    private static Block block(String name, float strength, int light) {
        RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, id(name));
        Block b = Registry.register(Registries.BLOCK, key, new Block(AbstractBlock.Settings.create()
            .strength(strength, 6f).requiresTool().luminance(state -> light).registryKey(key)));
        item(name, s -> new BlockItem(b, s), new Item.Settings().useBlockPrefixedTranslationKey());
        return b;
    }

    @Override
    public void onInitialize() {
        CRYSTAL = item("aether_crystal", Item::new, new Item.Settings());
        PYRO_SWORD = sword("pyro_sword", Element.PYRO);
        FROST_SWORD = sword("frost_sword", Element.FROST);
        STORM_SWORD = sword("storm_sword", Element.STORM);
        CRYSTAL_ORE = block("crystal_ore", 3f, 5);
        RUNE_STONE = block("rune_stone", 2f, 12);
        ALTAR = block("altar", 4f, 8);

        Registry.register(Registries.ITEM_GROUP, id("main"), FabricItemGroup.builder()
            .icon(() -> new ItemStack(PYRO_SWORD))
            .displayName(Text.translatable("itemGroup.aether"))
            .entries((context, entries) -> {
                for (Item i : new Item[] {PYRO_SWORD, FROST_SWORD, STORM_SWORD, CRYSTAL}) entries.add(i);
                for (Block b : new Block[] {CRYSTAL_ORE, RUNE_STONE, ALTAR}) entries.add(b);
            })
            .build());

        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.UNDERGROUND_ORES,
            RegistryKey.of(RegistryKeys.PLACED_FEATURE, id("crystal_ore")));

        Anim.load();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Anim.tick();
            Bosses.tick(server.getTicks());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> { Anim.clear(); Bosses.clear(); });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> Bosses.track(entity));

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (Bosses.isBoss(entity)) Bosses.onDeath(entity);
            if (entity instanceof Monster && source.getAttacker() instanceof ServerPlayerEntity p) Quests.onKill(p, entity);
        });

        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            boolean npc = entity.getCommandTags().contains("aether_guide") || entity.getCommandTags().contains("aether_healer");
            // Command tags exist only on the server, so the check below never fires client side.
            if (!npc || !(player instanceof ServerPlayerEntity p)) return ActionResult.PASS;
            if (hand == net.minecraft.util.Hand.MAIN_HAND) Quests.talk(p, entity);
            return ActionResult.SUCCESS;
        });

        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (!world.getBlockState(hit.getBlockPos()).isOf(ALTAR) || !stack.isOf(CRYSTAL)) return ActionResult.PASS;
            if (player instanceof ServerPlayerEntity p) {
                boolean ember = p.isSneaking();
                if (!p.isCreative()) stack.decrement(1);
                Vec3d at = Vec3d.ofBottomCenter(hit.getBlockPos().up());
                Bosses.summon((net.minecraft.server.world.ServerWorld) world, at, !ember);
            }
            return ActionResult.SUCCESS;
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
            var quality = CommandManager.literal("quality");
            String[] names = {"low", "medium", "high"};
            for (int i = 0; i < names.length; i++) {
                int level = i;
                quality.then(CommandManager.literal(names[i]).executes(ctx -> {
                    Anim.quality = level;
                    Anim.save();
                    ctx.getSource().sendFeedback(() -> Text.literal("Effects quality: " + names[level]), false);
                    return 1;
                }));
            }
            dispatcher.register(CommandManager.literal("aether").then(quality));
        });
    }
}
