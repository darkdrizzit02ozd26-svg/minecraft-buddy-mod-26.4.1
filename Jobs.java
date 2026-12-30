package com.example.aifriend;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Every option that can be picked in the menus. */
public final class Jobs {
    private Jobs() {}

    public enum Task { FOLLOW, STAY, MINE, WOOD, FARM, TRADE }

    public enum Ore {
        DIAMOND("Diamonds", Items.DIAMOND, -54, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE),
        GOLD("Gold", Items.RAW_GOLD, -16, Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE),
        IRON("Iron", Items.RAW_IRON, 16, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE),
        COAL("Coal", Items.COAL, 48, Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE),
        REDSTONE("Redstone", Items.REDSTONE, -54, Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE),
        LAPIS("Lapis", Items.LAPIS_LAZULI, 0, Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE),
        EMERALD("Emeralds", Items.EMERALD, -16, Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE);

        public final String label;
        public final Item icon;
        public final int bestY;
        private final Block stone, deep;

        Ore(String label, Item icon, int bestY, Block stone, Block deep) {
            this.label = label; this.icon = icon; this.bestY = bestY; this.stone = stone; this.deep = deep;
        }

        public boolean matches(Block block) { return block == stone || block == deep; }
    }

    public enum Wood {
        OAK("Oak", Items.OAK_LOG, Blocks.OAK_LOG, Biomes.FOREST),
        SPRUCE("Spruce", Items.SPRUCE_LOG, Blocks.SPRUCE_LOG, Biomes.TAIGA),
        BIRCH("Birch", Items.BIRCH_LOG, Blocks.BIRCH_LOG, Biomes.BIRCH_FOREST),
        DARK_OAK("Dark Oak", Items.DARK_OAK_LOG, Blocks.DARK_OAK_LOG, Biomes.DARK_FOREST),
        JUNGLE("Jungle", Items.JUNGLE_LOG, Blocks.JUNGLE_LOG, Biomes.JUNGLE),
        ACACIA("Acacia", Items.ACACIA_LOG, Blocks.ACACIA_LOG, Biomes.SAVANNA),
        CHERRY("Cherry", Items.CHERRY_LOG, Blocks.CHERRY_LOG, Biomes.CHERRY_GROVE),
        MANGROVE("Mangrove", Items.MANGROVE_LOG, Blocks.MANGROVE_LOG, Biomes.MANGROVE_SWAMP),
        PALE_OAK("Pale Oak", Items.PALE_OAK_LOG, Blocks.PALE_OAK_LOG, Biomes.PALE_GARDEN);

        public final String label;
        public final Item icon;
        public final Block log;
        public final ResourceKey<Biome> biome;

        Wood(String label, Item icon, Block log, ResourceKey<Biome> biome) {
            this.label = label; this.icon = icon; this.log = log; this.biome = biome;
        }
    }

    public enum Crop {
        WHEAT("Wheat", Items.WHEAT_SEEDS, Blocks.WHEAT, null),
        CARROT("Carrots", Items.CARROT, Blocks.CARROTS, null),
        POTATO("Potatoes", Items.POTATO, Blocks.POTATOES, null),
        BEETROOT("Beetroot", Items.BEETROOT_SEEDS, Blocks.BEETROOTS, null),
        PUMPKIN("Pumpkins", Items.PUMPKIN_SEEDS, Blocks.PUMPKIN_STEM, Blocks.PUMPKIN),
        MELON("Melons", Items.MELON_SEEDS, Blocks.MELON_STEM, Blocks.MELON);

        public final String label;
        public final Item seed;
        public final Block plant;
        public final Block fruit; // only for pumpkins and melons

        Crop(String label, Item seed, Block plant, Block fruit) {
            this.label = label; this.seed = seed; this.plant = plant; this.fruit = fruit;
        }
    }

    public enum Trade {
        SELL("Sell my goods for emeralds", Items.EMERALD),
        FOOD("Buy food", Items.BREAD),
        BOOKS("Buy enchanted books", Items.ENCHANTED_BOOK),
        GEAR("Buy diamond gear", Items.DIAMOND_PICKAXE);

        public final String label;
        public final Item icon;

        Trade(String label, Item icon) { this.label = label; this.icon = icon; }
    }
}
