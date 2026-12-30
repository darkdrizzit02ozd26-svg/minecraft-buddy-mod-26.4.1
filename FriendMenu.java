package com.example.aifriend;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A chest screen whose items act as buttons, so no custom GUI or networking is needed. */
public class FriendMenu extends ChestMenu {
    private record Button(Item icon, String label, Runnable action) {}

    private final List<Button> buttons;
    private final FriendEntity friend;

    private FriendMenu(int id, Inventory inventory, SimpleContainer icons, List<Button> buttons, FriendEntity friend) {
        super(MenuType.GENERIC_9x3, id, inventory, icons, 3);
        this.buttons = buttons;
        this.friend = friend;
    }

    @Override
    public void clicked(int slot, int mouseButton, ContainerInput input, Player player) {
        if (slot >= 0 && slot < buttons.size() && input == ContainerInput.PICKUP) {
            buttons.get(slot).action().run();
        }
        sendAllDataToRemote(); // never let the icons be taken
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return friend.isAlive() && player.distanceToSqr(friend) < 100;
    }

    private static void show(Player player, FriendEntity friend, String title, List<Button> buttons) {
        SimpleContainer icons = new SimpleContainer(27);
        for (int i = 0; i < buttons.size(); i++) {
            ItemStack stack = new ItemStack(buttons.get(i).icon());
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(buttons.get(i).label()));
            icons.setItem(i, stack);
        }
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> new FriendMenu(id, inventory, icons, buttons, friend),
                Component.literal(title)));
    }

    private static Button start(Player player, FriendEntity friend, Item icon, String label,
                                Jobs.Task task, String option) {
        return new Button(icon, label, () -> {
            player.closeContainer();
            friend.assign(task, option, player);
        });
    }

    public static void openMain(Player player, FriendEntity friend) {
        show(player, friend, "What should I do?", List.of(
                start(player, friend, Items.LEAD, "Follow me", Jobs.Task.FOLLOW, ""),
                start(player, friend, Items.OAK_FENCE, "Stay here", Jobs.Task.STAY, ""),
                new Button(Items.IRON_PICKAXE, "Go mining...", () -> openMining(player, friend)),
                new Button(Items.IRON_AXE, "Get wood...", () -> openWood(player, friend)),
                new Button(Items.IRON_HOE, "Farm...", () -> openFarm(player, friend)),
                new Button(Items.EMERALD, "Trade with villagers...", () -> openTrade(player, friend)),
                new Button(Items.CHEST, "Open backpack", () -> friend.openBackpack(player))));
    }

    private static void openMining(Player player, FriendEntity friend) {
        List<Button> list = new ArrayList<>();
        for (Jobs.Ore ore : Jobs.Ore.values()) {
            list.add(start(player, friend, ore.icon, ore.label, Jobs.Task.MINE, ore.name()));
        }
        show(player, friend, "Mine what?", list);
    }

    private static void openWood(Player player, FriendEntity friend) {
        List<Button> list = new ArrayList<>();
        for (Jobs.Wood wood : Jobs.Wood.values()) {
            list.add(start(player, friend, wood.icon, wood.label, Jobs.Task.WOOD, wood.name()));
        }
        show(player, friend, "Which wood?", list);
    }

    private static void openFarm(Player player, FriendEntity friend) {
        List<Button> list = new ArrayList<>();
        for (Jobs.Crop crop : Jobs.Crop.values()) {
            list.add(start(player, friend, crop.seed, crop.label, Jobs.Task.FARM, crop.name()));
        }
        show(player, friend, "Plant what?", list);
    }

    private static void openTrade(Player player, FriendEntity friend) {
        List<Button> list = new ArrayList<>();
        for (Jobs.Trade trade : Jobs.Trade.values()) {
            list.add(start(player, friend, trade.icon, trade.label, Jobs.Task.TRADE, trade.name()));
        }
        show(player, friend, "Trade how?", list);
    }
}
