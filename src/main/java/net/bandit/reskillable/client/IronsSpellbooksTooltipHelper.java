package net.bandit.reskillable.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * Dispatches Iron's Spells scroll tooltip key resolution for both 4.0+ (Skillcasting) and 3.x.
 */
final class IronsSpellbooksTooltipHelper {
    private static final boolean HAS_SKILLCASTING = ModList.get().isLoaded("skillcasting");

    private static boolean legacyInitAttempted;
    private static Class<?> legacyScrollClass;
    private static Method legacyGetContainer;
    private static Method legacyGetSpellAtIndex;
    private static Method legacyGetSpell;
    private static Method legacyGetLevel;
    private static Method legacyGetSpellId;

    private IronsSpellbooksTooltipHelper() {
    }

    @Nullable
    static ResourceLocation resolveScrollKey(ItemStack stack) {
        if (HAS_SKILLCASTING) {
            return IronsSpellbooksV4TooltipHelper.resolveScrollKey(stack);
        }
        return resolveLegacyScrollKey(stack);
    }

    @Nullable
    private static ResourceLocation resolveLegacyScrollKey(ItemStack stack) {
        if (!legacyInitAttempted) {
            legacyInitAttempted = true;
            try {
                legacyScrollClass = Class.forName("io.redspace.ironsspellbooks.item.Scroll");
                Class<?> containerClass = Class.forName("io.redspace.ironsspellbooks.api.spells.ISpellContainer");
                Class<?> spellDataClass = Class.forName("io.redspace.ironsspellbooks.api.spells.SpellData");
                Class<?> abstractSpellClass = Class.forName("io.redspace.ironsspellbooks.api.spells.AbstractSpell");
                legacyGetContainer = containerClass.getMethod("get", ItemStack.class);
                legacyGetSpellAtIndex = containerClass.getMethod("getSpellAtIndex", int.class);
                legacyGetSpell = spellDataClass.getMethod("getSpell");
                legacyGetLevel = spellDataClass.getMethod("getLevel");
                legacyGetSpellId = abstractSpellClass.getMethod("getSpellId");
            } catch (Throwable ignored) {
                legacyScrollClass = null;
            }
        }

        if (legacyScrollClass == null || !legacyScrollClass.isInstance(stack.getItem())) {
            return null;
        }

        try {
            Object container = legacyGetContainer.invoke(null, stack);
            if (container == null) return null;
            Object spellData = legacyGetSpellAtIndex.invoke(container, 0);
            if (spellData == null) return null;
            Object spell = legacyGetSpell.invoke(spellData);
            if (spell == null) return null;
            String spellId = (String) legacyGetSpellId.invoke(spell);
            if (spellId == null) return null;
            String[] split = spellId.split(":");
            if (split.length != 2) return null;
            int level = (int) legacyGetLevel.invoke(spellData);
            return ResourceLocation.fromNamespaceAndPath(
                    "irons_spellbooks",
                    "scroll__%s_%d".formatted(split[1], level)
            );
        } catch (Throwable ignored) {
            return null;
        }
    }
}
