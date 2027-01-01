package net.bandit.reskillable.common;

import com.mojang.logging.LogUtils;
import net.bandit.reskillable.common.capabilities.SkillModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.slf4j.Logger;

import java.lang.reflect.Method;

/**
 * Legacy compatibility handler for Iron's Spells 'n Spellbooks 3.x on 1.21.1.
 * Uses reflection so this class stays safe to load when Iron's Spells 4.0+ is installed.
 */
public class IronsSpellbooksEventHandler extends AbsEventHandler {
    private static final Logger LOGGER = LogUtils.getLogger();

    @SuppressWarnings("unchecked")
    public static void registerLegacy(IEventBus eventBus) {
        try {
            Class<? extends Event> preCastClass = (Class<? extends Event>)
                    Class.forName("io.redspace.ironsspellbooks.api.events.SpellPreCastEvent");
            Method getEntity = preCastClass.getMethod("getEntity");
            Method getSpellId = preCastClass.getMethod("getSpellId");
            Method getSpellLevel = preCastClass.getMethod("getSpellLevel");
            Method getCastSource = preCastClass.getMethod("getCastSource");

            Class<?> spellContainerClass = Class.forName("io.redspace.ironsspellbooks.api.spells.ISpellContainer");
            Method isSpellContainer = spellContainerClass.getMethod("isSpellContainer", ItemStack.class);

            eventBus.addListener(EventPriority.HIGHEST, false, preCastClass, event -> {
                try {
                    Object entityObj = getEntity.invoke(event);
                    if (!(entityObj instanceof Player player)) return;
                    if (player.level().isClientSide || player.isCreative() || player instanceof FakePlayer) return;

                    SkillModel model = SkillModel.get(player);
                    if (model == null) return;

                    Object castSource = getCastSource.invoke(event);
                    if (castSource != null && "SWORD".equals(castSource.toString())) {
                        for (InteractionHand hand : InteractionHand.values()) {
                            ItemStack held = player.getItemInHand(hand);
                            if (!held.isEmpty()
                                    && Boolean.TRUE.equals(isSpellContainer.invoke(null, held))
                                    && !model.canUseItem(player, held)) {
                                cancel(event);
                                return;
                            }
                        }
                    }

                    String spellIdStr = (String) getSpellId.invoke(event);
                    if (spellIdStr == null) {
                        cancel(event);
                        return;
                    }
                    String[] split = spellIdStr.split(":");
                    if (split.length != 2) {
                        cancel(event);
                        return;
                    }

                    int spellLevel = (int) getSpellLevel.invoke(event);
                    ResourceLocation checkKey = ResourceLocation.fromNamespaceAndPath(
                            "irons_spellbooks",
                            "scroll__%s_%d".formatted(split[1], spellLevel)
                    );

                    if (!checkRequirements(model, player, checkKey)) {
                        cancel(event);
                    }
                } catch (Throwable t) {
                    LOGGER.warn("Failed to evaluate legacy Iron's Spells pre-cast requirements", t);
                }
            });
        } catch (Throwable t) {
            LOGGER.warn("Could not register legacy Iron's Spells 3.x listener: {}", t.toString());
        }
    }

    private static void cancel(Event event) {
        if (event instanceof ICancellableEvent cancellable) {
            cancellable.setCanceled(true);
        }
    }
}
