package com.example.aifriend;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(AiFriendMod.MODID)
public final class AiFriendMod {
    public static final String MODID = "aifriend";

    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);

    public static final RegistryObject<EntityType<FriendEntity>> FRIEND = ENTITIES.register("friend",
            () -> EntityType.Builder.of(FriendEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build(ENTITIES.key("friend")));

    public AiFriendMod(FMLJavaModLoadingContext context) {
        ENTITIES.register(context.getModBusGroup());
        EntityAttributeCreationEvent.BUS.addListener(
                event -> event.put(FRIEND.get(), FriendEntity.createAttributes().build()));
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(AiFriendMod::onLogin);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            FMLClientSetupEvent.getBus(context.getModBusGroup()).addListener(
                    event -> EntityRenderers.register(FRIEND.get(), FriendRenderer::new));
        }
    }

    /** Spawns one friend the first time each player joins a world. */
    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CompoundTag data = player.getPersistentData();
        CompoundTag saved = data.getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        if (saved.getBooleanOr("aifriend_spawned", false)) return;

        ServerLevel level = (ServerLevel) player.level();
        FriendEntity friend = FRIEND.get().create(level, EntitySpawnReason.EVENT);
        if (friend == null) return;
        friend.snapTo(player.getX() + 1, player.getY(), player.getZ(), 0, 0);
        friend.setup(player);
        level.addFreshEntity(friend);

        saved.putBoolean("aifriend_spawned", true);
        data.put(Player.PERSISTED_NBT_TAG, saved);
        player.sendSystemMessage(Component.literal("<Buddy> Hey! Right-click me to tell me what to do."));
    }
}
