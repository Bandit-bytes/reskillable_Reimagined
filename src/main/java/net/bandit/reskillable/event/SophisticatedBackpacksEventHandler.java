package net.bandit.reskillable.event;

import net.bandit.reskillable.common.capabilities.SkillModel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Method;

/**
 * Sophisticated Backpacks opens backpacks via its own keybind and inventory packets
 * (calling NetworkHooks.openScreen directly without firing vanilla item use events).
 * Gate BackpackContainer opening against the backpack stack's USE requirement.
 */
public class SophisticatedBackpacksEventHandler {
    private static final String BACKPACK_CONTAINER_CLASS =
            "net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer";

    private static volatile boolean initialized = false;
    private static Class<?> backpackContainerClass;
    private static Method getStorageWrapperMethod;
    private static Method getBackpackMethod;

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onContainerOpen(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player instanceof FakePlayer) return;

        AbstractContainerMenu menu = event.getContainer();
        if (menu == null) return;

        ensureInitialized();
        if (backpackContainerClass == null || !backpackContainerClass.isInstance(menu)) return;

        ItemStack backpack = extractBackpackStack(menu);
        if (backpack.isEmpty()) return;

        SkillModel model = SkillModel.get(player);
        if (model != null && !model.canUseItem(player, backpack)) {
            player.closeContainer();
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

    private static void ensureInitialized() {
        if (initialized) {
            return;
        }
        synchronized (SophisticatedBackpacksEventHandler.class) {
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
