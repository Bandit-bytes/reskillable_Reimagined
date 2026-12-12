package net.bandit.reskillable.compat;

import net.bandit.reskillable.common.capabilities.SkillModel;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;

/**
 * Sophisticated Backpacks opens backpacks through its own keybind and inventory
 * packets (which go straight to openMenu without firing vanilla item use events),
 * and on Fabric can also be equipped into Trinkets slots.
 */
public final class SophisticatedBackpacksCompat {
    private static final String MOD_ID = "sophisticatedbackpacks";
    private static final String TRINKETS_MOD_ID = "trinkets";
    private static final String BACKPACK_CONTAINER_CLASS =
            "net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer";
    private static final String TRINKETS_API_CLASS = "dev.emi.trinkets.api.TrinketsApi";

    private static volatile boolean backpackInit = false;
    private static Class<?> backpackContainerClass;
    private static Method getStorageWrapperMethod;
    private static Method getBackpackMethod;

    private static volatile boolean trinketsInit = false;
    private static Method getTrinketComponentMethod;
    private static Method getInventoryMethod;

    private SophisticatedBackpacksCompat() {}

    public static boolean canOpenBackpack(Player player, AbstractContainerMenu menu) {
        if (player == null || menu == null || player.isCreative()) {
            return true;
        }
        if (!FabricLoader.getInstance().isModLoaded(MOD_ID)) {
            return true;
        }

        ensureBackpackInitialized();
        if (backpackContainerClass == null || !backpackContainerClass.isInstance(menu)) {
            return true;
        }

        ItemStack backpack = extractBackpackStack(menu);
        if (backpack.isEmpty()) {
            return true;
        }

        SkillModel model = SkillModel.get(player);
        return model == null || model.canUseItem(player, backpack);
    }

    public static void validateTrinkets(ServerPlayer player) {
        if (player == null || player.isCreative()) {
            return;
        }
        if (!FabricLoader.getInstance().isModLoaded(TRINKETS_MOD_ID)) {
            return;
        }

        ensureTrinketsInitialized();
        if (getTrinketComponentMethod == null) {
            return;
        }

        try {
            Object optObj = getTrinketComponentMethod.invoke(null, player);
            if (!(optObj instanceof Optional<?> opt) || opt.isEmpty()) {
                return;
            }
            Object component = opt.get();
            Method invMethod = getInventoryMethod;
            if (invMethod == null || !invMethod.getDeclaringClass().isInstance(component)) {
                invMethod = component.getClass().getMethod("getInventory");
                getInventoryMethod = invMethod;
            }
            Object groupsObj = invMethod.invoke(component);
            if (!(groupsObj instanceof Map<?, ?> groups)) {
                return;
            }

            SkillModel model = SkillModel.get(player);
            if (model == null) {
                return;
            }

            for (Object slotsObj : groups.values()) {
                if (!(slotsObj instanceof Map<?, ?> slots)) continue;
                for (Object invObj : slots.values()) {
                    if (!(invObj instanceof Container container)) continue;
                    int size = container.getContainerSize();
                    for (int i = 0; i < size; i++) {
                        ItemStack stack = container.getItem(i);
                        if (stack.isEmpty() || model.canUseItem(player, stack)) continue;

                        ItemStack rejected = stack.copy();
                        container.setItem(i, ItemStack.EMPTY);
                        if (!player.getInventory().add(rejected)) {
                            player.drop(rejected, false);
                        }
                        player.containerMenu.broadcastChanges();
                    }
                }
            }
        } catch (ReflectiveOperationException ignored) {
        }
    }

    private static ItemStack extractBackpackStack(AbstractContainerMenu menu) {
        if (getStorageWrapperMethod == null) {
            return ItemStack.EMPTY;
        }
        try {
            Object wrapper = getStorageWrapperMethod.invoke(menu);
            if (wrapper == null) {
                return ItemStack.EMPTY;
            }
            Method backpackMethod = getBackpackMethod;
            if (backpackMethod == null || !backpackMethod.getDeclaringClass().isInstance(wrapper)) {
                backpackMethod = wrapper.getClass().getMethod("getBackpack");
                getBackpackMethod = backpackMethod;
            }
            Object result = backpackMethod.invoke(wrapper);
            return result instanceof ItemStack stack ? stack : ItemStack.EMPTY;
        } catch (ReflectiveOperationException ignored) {
            return ItemStack.EMPTY;
        }
    }

    private static void ensureBackpackInitialized() {
        if (backpackInit) {
            return;
        }
        synchronized (SophisticatedBackpacksCompat.class) {
            if (backpackInit) {
                return;
            }
            try {
                Class<?> containerClass = Class.forName(BACKPACK_CONTAINER_CLASS);
                Method wrapperMethod = containerClass.getMethod("getStorageWrapper");
                backpackContainerClass = containerClass;
                getStorageWrapperMethod = wrapperMethod;
            } catch (ReflectiveOperationException ignored) {
                backpackContainerClass = null;
                getStorageWrapperMethod = null;
            } finally {
                backpackInit = true;
            }
        }
    }

    private static void ensureTrinketsInitialized() {
        if (trinketsInit) {
            return;
        }
        synchronized (SophisticatedBackpacksCompat.class) {
            if (trinketsInit) {
                return;
            }
            try {
                Class<?> apiClass = Class.forName(TRINKETS_API_CLASS);
                getTrinketComponentMethod = apiClass.getMethod("getTrinketComponent", LivingEntity.class);
            } catch (ReflectiveOperationException ignored) {
                getTrinketComponentMethod = null;
            } finally {
                trinketsInit = true;
            }
        }
    }
}
