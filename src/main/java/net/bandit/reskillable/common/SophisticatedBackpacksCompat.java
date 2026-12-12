package net.bandit.reskillable.common;

import net.bandit.reskillable.common.capabilities.SkillModel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.lang.reflect.Method;

/**
 * Sophisticated Backpacks opens backpacks through its own keybind and inventory
 * packets (which go straight to openMenu without firing vanilla item use events).
 * Gate BackpackContainer opening against the backpack stack's USE requirement.
 */
public final class SophisticatedBackpacksCompat {
    private static final String MOD_ID = "sophisticatedbackpacks";
    private static final String BACKPACK_CONTAINER_CLASS =
            "net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer";

    private static volatile boolean initialized = false;
    private static Class<?> backpackContainerClass;
    private static Method getStorageWrapperMethod;
    private static Method getBackpackMethod;

    private SophisticatedBackpacksCompat() {}

    public static boolean canOpenBackpack(Player player, AbstractContainerMenu menu) {
        if (player == null || menu == null || player.isCreative() || player instanceof FakePlayer) {
            return true;
        }
        if (!ModList.get().isLoaded(MOD_ID)) {
            return true;
        }

        ensureInitialized();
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

    private static void ensureInitialized() {
        if (initialized) {
            return;
        }
        synchronized (SophisticatedBackpacksCompat.class) {
            if (initialized) {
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
                initialized = true;
            }
        }
    }
}
