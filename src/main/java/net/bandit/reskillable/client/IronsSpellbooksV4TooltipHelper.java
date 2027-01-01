package net.bandit.reskillable.client;

import io.redspace.ironsspellbooks.item.Scroll;
import io.redspace.ironsspellbooks.item.spell_containers.ScrollContainer;
import io.redspace.skillcasting.skill.SkillData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Isolated Iron's Spells 4.0+ scroll key resolver. Only loaded when Skillcasting is present.
 */
final class IronsSpellbooksV4TooltipHelper {
    private IronsSpellbooksV4TooltipHelper() {
    }

    @Nullable
    static ResourceLocation resolveScrollKey(ItemStack stack) {
        if (!(stack.getItem() instanceof Scroll)) {
            return null;
        }
        SkillData data = ScrollContainer.getScrollData(stack);
        if (data == null || data.getSkill() == null) {
            return null;
        }
        ResourceLocation skillId = data.getSkill().getSkillId();
        if (skillId == null) {
            return null;
        }
        return ResourceLocation.fromNamespaceAndPath(
                "irons_spellbooks",
                "scroll__%s_%d".formatted(skillId.getPath(), data.getLevel())
        );
    }
}
