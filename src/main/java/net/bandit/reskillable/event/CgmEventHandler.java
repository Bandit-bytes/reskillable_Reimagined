package net.bandit.reskillable.event;

import net.bandit.reskillable.common.capabilities.SkillModel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;

import java.lang.reflect.Method;

/**
 * MrCrayfish's Gun Mod (and its unofficial 1.20.1 ports) fires and reloads guns via its own
 * client input and network packets instead of vanilla item use. Listen reflectively to its
 * cancelable Pre events so locked guns cannot be fired or reloaded without a hard dependency.
 */
public final class CgmEventHandler {
    private static final String[] GUN_EVENT_CLASSES = {
            "com.mrcrayfish.guns.event.GunFireEvent$Pre",
            "com.mrcrayfish.guns.event.GunReloadEvent$Pre"
    };

    private CgmEventHandler() {
    }

    public static void register() {
        for (String className : GUN_EVENT_CLASSES) {
            registerReflectiveListener(className);
        }
    }

    @SuppressWarnings("unchecked")
    private static void registerReflectiveListener(String className) {
        try {
            Class<?> rawClass = Class.forName(className);
            if (!Event.class.isAssignableFrom(rawClass)) {
                return;
            }
            Class<? extends Event> eventClass = (Class<? extends Event>) rawClass;
            Method getEntity = findMethod(eventClass, "getEntity", "getPlayer", "getShooter");
            Method getStack = findMethod(eventClass, "getStack", "getGunItem");
            if (getEntity == null || getStack == null) {
                return;
            }

            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, eventClass, event -> {
                try {
                    Object entityObj = getEntity.invoke(event);
                    if (!(entityObj instanceof Player player)) return;
                    if (player.isCreative() || player instanceof FakePlayer) return;

                    Object stackObj = getStack.invoke(event);
                    if (!(stackObj instanceof ItemStack gun) || gun.isEmpty()) return;

                    SkillModel model = SkillModel.get(player);
                    if (model != null && !model.canUseItem(player, gun)) {
                        event.setCanceled(true);
                    }
                } catch (ReflectiveOperationException ignored) {
                }
            });
        } catch (ReflectiveOperationException ignored) {
        }
    }

    private static Method findMethod(Class<?> type, String... candidates) {
        for (String name : candidates) {
            try {
                return type.getMethod(name);
            } catch (NoSuchMethodException ignored) {
            }
        }
        return null;
    }
}
