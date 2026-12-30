package com.example.aifriend;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class FriendEntity extends PathfinderMob {
    private final SimpleContainer backpack = new SimpleContainer(27);
    private Jobs.Task task = Jobs.Task.FOLLOW;
    private String option = "";
    private String owner = "";
    private BlockPos anchor = BlockPos.ZERO;   // farm centre
    private BlockPos goal;                     // place found from the world seed
    private Direction digDirection = Direction.NORTH;
    private final ArrayDeque<BlockPos> treeQueue = new ArrayDeque<>();
    private int cooldown;
    private int stuck;

    public FriendEntity(EntityType<? extends FriendEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6.0F));
    }

    public void setup(Player player) {
        owner = player.getUUID().toString();
        setCustomName(Component.literal("Buddy"));
        setCustomNameVisible(true);
        setPersistenceRequired();
        setInvulnerable(true);
        for (Jobs.Crop crop : Jobs.Crop.values()) {
            backpack.addItem(new ItemStack(crop.seed, 8));
        }
    }

    private Player ownerPlayer() {
        for (Player player : level().players()) {
            if (player.getUUID().toString().equals(owner)) return player;
        }
        return null;
    }

    private void say(String text) {
        Player player = ownerPlayer();
        if (player != null) player.sendSystemMessage(Component.literal("<Buddy> " + text));
    }

    // ---------------- interaction ----------------

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        if (!player.getUUID().toString().equals(owner)) return InteractionResult.PASS;

        ItemStack held = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && !held.isEmpty()) {
            // sneak + right-click hands him whatever you are holding
            ItemStack left = backpack.addItem(held.copy());
            player.setItemInHand(hand, left);
            say("Thanks!");
        } else {
            FriendMenu.openMain(player, this);
        }
        return InteractionResult.SUCCESS;
    }

    public void openBackpack(Player player) {
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> ChestMenu.threeRows(id, inventory, backpack),
                Component.literal("Buddy's backpack")));
    }

    public void assign(Jobs.Task newTask, String newOption, Player player) {
        task = newTask;
        option = newOption;
        anchor = player.blockPosition();
        digDirection = player.getDirection();
        goal = null;
        stuck = 0;
        treeQueue.clear();
        getNavigation().stop();
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(switch (newTask) {
            case MINE -> Items.DIAMOND_PICKAXE;
            case WOOD -> Items.DIAMOND_AXE;
            case FARM -> Items.DIAMOND_HOE;
            case TRADE -> Items.EMERALD;
            default -> Items.AIR;
        }));
        say("On it!");
    }

    private void finish(String message) {
        say(message);
        task = Jobs.Task.FOLLOW;
        goal = null;
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    // ---------------- brain ----------------

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (--cooldown > 0) return;
        cooldown = 10;
        switch (task) {
            case FOLLOW -> follow();
            case STAY -> getNavigation().stop();
            case MINE -> mine(level, Jobs.Ore.valueOf(option));
            case WOOD -> chop(level, Jobs.Wood.valueOf(option));
            case FARM -> farm(level, Jobs.Crop.valueOf(option));
            case TRADE -> trade(level, Jobs.Trade.valueOf(option));
        }
    }

    private void follow() {
        Player player = ownerPlayer();
        if (player == null) return;
        double distance = distanceToSqr(player);
        if (distance > 24 * 24) {
            teleportTo(player.getX(), player.getY(), player.getZ());
        } else if (distance > 9) {
            getNavigation().moveTo(player, 1.1);
        } else {
            getNavigation().stop();
        }
    }

    /** Walks toward a far away place, waiting for the player so the chunks stay loaded. */
    private void lead() {
        Player player = ownerPlayer();
        if (player == null) return;
        if (distanceToSqr(player) > 20 * 20) {
            getNavigation().stop();
            return;
        }
        double dx = goal.getX() - getX();
        double dz = goal.getZ() - getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 8) {
            goal = null;
            return;
        }
        double step = Math.min(12, length);
        double x = getX() + dx / length * step;
        double z = getZ() + dz / length * step;
        getNavigation().moveTo(x, getY(), z, 1.1);
    }

    private boolean canBreak(BlockPos pos) {
        BlockState state = level().getBlockState(pos);
        return !state.isAir() && state.getFluidState().isEmpty()
                && state.getDestroySpeed(level(), pos) >= 0 && !state.hasBlockEntity();
    }

    /** Breaks a block and puts the drops in the backpack. */
    private void collect(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        for (ItemStack drop : Block.getDrops(state, level, pos, null, this, getMainHandItem())) {
            ItemStack left = backpack.addItem(drop);
            if (!left.isEmpty()) spawnAtLocation(level, left);
        }
        level.destroyBlock(pos, false, this);
        swing(InteractionHand.MAIN_HAND);
    }

    private boolean walkTo(BlockPos pos, double reach) {
        if (blockPosition().distSqr(pos) <= reach * reach) {
            stuck = 0;
            getNavigation().stop();
            return true;
        }
        getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.0);
        if (++stuck > 30) {
            stuck = 0;
            teleportTo(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
        }
        return false;
    }

    // ---------------- mining ----------------

    private boolean exposed(BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (level().getBlockState(pos.relative(side)).isAir()) return true;
        }
        return false;
    }

    private void mine(ServerLevel level, Jobs.Ore ore) {
        // Only ores he can actually see (touching air) count. No x-ray.
        BlockPos here = blockPosition();
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(here.offset(-4, -2, -4), here.offset(4, 4, 4))) {
            if (ore.matches(level.getBlockState(pos).getBlock()) && exposed(pos)
                    && (best == null || pos.distSqr(here) < best.distSqr(here))) {
                best = pos.immutable();
            }
        }
        if (best != null) {
            collect(level, best);
            return;
        }

        BlockPos next = here.relative(digDirection);
        if (here.getY() > ore.bestY) next = next.below();
        if (next.getY() <= level.getMinY() + 5) next = next.above();

        BlockPos[] space = { next.above(2), next.above(), next };
        for (BlockPos pos : space) {
            if (dangerous(level, pos)) {
                digDirection = digDirection.getClockWise();
                return;
            }
        }
        for (BlockPos pos : space) {
            if (canBreak(pos)) collect(level, pos);
        }
        for (BlockPos pos : space) {
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                digDirection = digDirection.getClockWise(); // something unbreakable
                return;
            }
        }
        if (level.getBlockState(next.below()).getCollisionShape(level, next.below()).isEmpty()) {
            level.setBlockAndUpdate(next.below(), Blocks.COBBLESTONE.defaultBlockState());
        }
        getNavigation().stop();
        teleportTo(next.getX() + 0.5, next.getY(), next.getZ() + 0.5);
    }

    private boolean dangerous(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (!level.getBlockState(pos.relative(side)).getFluidState().isEmpty()) return true;
        }
        return !level.getBlockState(pos).getFluidState().isEmpty();
    }

    // ---------------- wood ----------------

    private void chop(ServerLevel level, Jobs.Wood wood) {
        if (!treeQueue.isEmpty()) {
            BlockPos log = treeQueue.poll();
            if (level.getBlockState(log).is(wood.log)) collect(level, log);
            return;
        }
        BlockPos here = blockPosition();
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(here.offset(-20, -5, -20), here.offset(20, 10, 20))) {
            if (level.getBlockState(pos).is(wood.log)
                    && !level.getBlockState(pos.below()).is(wood.log)
                    && (best == null || pos.distSqr(here) < best.distSqr(here))
                    && hasLeaves(level, pos)) {
                best = pos.immutable();
            }
        }
        if (best != null) {
            goal = null;
            if (walkTo(best, 3)) queueTree(level, best, wood.log);
            return;
        }
        if (goal == null) {
            var found = level.findClosestBiome3d(biome -> biome.is(wood.biome), here, 6400, 32, 64);
            if (found == null) {
                finish("I can't find any " + wood.label + " trees in this world nearby.");
                return;
            }
            goal = found.getFirst();
            if (goal.distSqr(here) < 40 * 40) {
                finish("This is the right biome, but I can't see a " + wood.label + " tree. Move me a bit.");
                return;
            }
            say(wood.label + " trees are near X " + goal.getX() + ", Z " + goal.getZ() + ". Follow me!");
        }
        lead();
    }

    /** A trunk with leaves above it is a real tree, not part of a house. */
    private boolean hasLeaves(ServerLevel level, BlockPos base) {
        for (int y = 2; y <= 12; y++) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (level.getBlockState(base.above(y).relative(side)).is(BlockTags.LEAVES)) return true;
            }
        }
        return false;
    }

    private void queueTree(ServerLevel level, BlockPos base, Block log) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(base);
        seen.add(base);
        while (!open.isEmpty() && treeQueue.size() < 96) {
            BlockPos pos = open.poll();
            treeQueue.add(pos);
            for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 1, 1))) {
                if (level.getBlockState(near).is(log) && seen.add(near.immutable())) {
                    open.add(near.immutable());
                }
            }
        }
    }

    // ---------------- farming ----------------

    private void farm(ServerLevel level, Jobs.Crop crop) {
        BlockPos harvest = null, plant = null, till = null;
        for (BlockPos pos : BlockPos.betweenClosed(anchor.offset(-5, -2, -5), anchor.offset(5, 2, 5))) {
            BlockState state = level.getBlockState(pos);
            boolean ripe = crop.fruit != null ? state.is(crop.fruit)
                    : state.is(crop.plant) && ((CropBlock) crop.plant).isMaxAge(state);
            if (ripe) {
                harvest = pos.immutable();
                break;
            }
            if (!level.getBlockState(pos.above()).isAir()) continue;
            // pumpkins and melons need empty space beside them, so plant every other row
            if (crop.fruit != null && Math.floorMod(pos.getZ() - anchor.getZ(), 2) != 0) continue;
            if (state.is(Blocks.FARMLAND)) {
                plant = pos.above().immutable();
            } else if ((state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK)) && nearWater(level, pos)) {
                till = pos.immutable();
            }
        }

        boolean haveSeeds = backpack.countItem(crop.seed) > 0;
        if (harvest != null) {
            if (walkTo(harvest, 2.5)) collect(level, harvest);
        } else if (plant != null && haveSeeds) {
            if (walkTo(plant, 2.5)) {
                level.setBlockAndUpdate(plant, crop.plant.defaultBlockState());
                backpack.removeItemType(crop.seed, 1);
                swing(InteractionHand.MAIN_HAND);
            }
        } else if (till != null && haveSeeds) {
            if (walkTo(till, 2.5)) {
                level.setBlockAndUpdate(till, Blocks.FARMLAND.defaultBlockState());
                swing(InteractionHand.MAIN_HAND);
            }
        }
    }

    private boolean nearWater(ServerLevel level, BlockPos pos) {
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-4, 0, -4), pos.offset(4, 0, 4))) {
            if (level.getBlockState(near).is(Blocks.WATER)) return true;
        }
        return false;
    }

    // ---------------- trading ----------------

    private void trade(ServerLevel level, Jobs.Trade kind) {
        var villagers = level.getEntitiesOfClass(Villager.class, getBoundingBox().inflate(24, 8, 24));
        if (villagers.isEmpty()) {
            if (goal == null) {
                BlockPos village = level.findNearestMapStructure(StructureTags.VILLAGE, blockPosition(), 100, false);
                if (village == null || village.distSqr(blockPosition().atY(village.getY())) < 48 * 48) {
                    finish("I can't find any villagers.");
                    return;
                }
                goal = village;
                say("There's a village near X " + village.getX() + ", Z " + village.getZ() + ". Follow me!");
            }
            lead();
            return;
        }
        goal = null;
        for (Villager villager : villagers) {
            for (MerchantOffer offer : villager.getOffers()) {
                if (offer.isOutOfStock() || !wanted(kind, offer.getResult())) continue;

                // the "good deal": 30% off the first price, at least 1 item
                offer.addToSpecialPriceDiff(-Math.max(1, offer.getBaseCostA().getCount() * 3 / 10));
                ItemStack first = offer.getCostA().copy();
                ItemStack second = offer.getCostB().copy();
                offer.resetSpecialPriceDiff();

                if (!has(first) || !has(second)) continue;
                if (!walkTo(villager.blockPosition(), 3)) return;

                backpack.removeItemType(first.getItem(), first.getCount());
                if (!second.isEmpty()) backpack.removeItemType(second.getItem(), second.getCount());
                ItemStack result = offer.getResult().copy();
                say("Got " + result.getCount() + "x " + result.getHoverName().getString() + "!");
                ItemStack left = backpack.addItem(result);
                if (!left.isEmpty()) spawnAtLocation(level, left);
                villager.notifyTrade(offer);
                cooldown = 30;
                return;
            }
        }
        finish("No more deals I can afford. Sneak + right-click me to give me emeralds or goods.");
    }

    private boolean has(ItemStack cost) {
        return cost.isEmpty() || backpack.countItem(cost.getItem()) >= cost.getCount();
    }

    private boolean wanted(Jobs.Trade kind, ItemStack result) {
        Item item = result.getItem();
        return switch (kind) {
            case SELL -> item == Items.EMERALD;
            case FOOD -> item == Items.BREAD || item == Items.GOLDEN_CARROT || item == Items.COOKED_PORKCHOP
                    || item == Items.COOKED_CHICKEN || item == Items.APPLE || item == Items.PUMPKIN_PIE;
            case BOOKS -> item == Items.ENCHANTED_BOOK;
            case GEAR -> item == Items.DIAMOND_PICKAXE || item == Items.DIAMOND_AXE || item == Items.DIAMOND_SWORD
                    || item == Items.DIAMOND_HELMET || item == Items.DIAMOND_CHESTPLATE
                    || item == Items.DIAMOND_LEGGINGS || item == Items.DIAMOND_BOOTS;
        };
    }

    // ---------------- saving ----------------

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Owner", owner);
        output.putString("Task", task.name());
        output.putString("Option", option);
        output.putLong("Anchor", anchor.asLong());
        output.putString("Dig", digDirection.name());
        backpack.storeAsItemList(output.list("Backpack", ItemStack.CODEC));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        owner = input.getStringOr("Owner", "");
        task = Jobs.Task.valueOf(input.getStringOr("Task", "FOLLOW"));
        option = input.getStringOr("Option", "");
        anchor = BlockPos.of(input.getLongOr("Anchor", 0));
        digDirection = Direction.valueOf(input.getStringOr("Dig", "NORTH"));
        backpack.fromItemList(input.listOrEmpty("Backpack", ItemStack.CODEC));
    }
}
