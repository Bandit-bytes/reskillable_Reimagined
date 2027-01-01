package net.bandit.reskillable.common;

import io.redspace.ironsspellbooks.item.spell_containers.ImbuedContainer;
import io.redspace.ironsspellbooks.spells.AbstractSpell;
import io.redspace.ironsspellbooks.spells.SpellCastSources;
import io.redspace.skillcasting.cast.CastContext;
import io.redspace.skillcasting.cast.CastSource;
import io.redspace.skillcasting.event.SkillCastEvent;
import net.bandit.reskillable.common.capabilities.SkillModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Compatibility handler for Iron's Spells 'n Spellbooks 4.0+ (powered by Skillcasting).
 */
public class IronsSpellbooksV4EventHandler extends AbsEventHandler {

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onSkillPreCast(SkillCastEvent.PreCast event) {
        CastContext ctx = event.getCastContext();
        if (ctx == null) return;
        if (!(ctx.entityOwner() instanceof Player player)) return;
        if (player.level().isClientSide || player.isCreative() || player instanceof FakePlayer) return;

        // Only apply Iron's Spells requirements to Iron's Spells spells.
        if (!(ctx.skill().value() instanceof AbstractSpell spell)) return;

        SkillModel model = SkillModel.get(player);
        if (model == null) return;

        // Imbued weapons cast their spell directly, so check the weapon's own requirement too.
        CastSource source = ctx.getCastSource();
        if (source != null && source.isType(SpellCastSources.IMBUE)) {
            if (!checkImbuedWeaponRequirement(player, model, source)) {
                event.setCanceled(true);
                return;
            }
        }

        ResourceLocation spellId = spell.getSkillId();
        if (spellId == null) {
            event.setCanceled(true);
            return;
        }

        ResourceLocation checkKey = ResourceLocation.fromNamespaceAndPath(
                "irons_spellbooks",
                "scroll__%s_%d".formatted(spellId.getPath(), ctx.getSkillLevel())
        );

        if (!checkRequirements(model, player, checkKey)) {
            event.setCanceled(true);
        }
    }

    private static boolean checkImbuedWeaponRequirement(Player player, SkillModel model, CastSource source) {
        if (source.isFromSlot(EquipmentSlot.MAINHAND)) {
            ItemStack main = player.getMainHandItem();
            return main.isEmpty() || !ImbuedContainer.has(main) || model.canUseItem(player, main);
        }
        if (source.isFromSlot(EquipmentSlot.OFFHAND)) {
            ItemStack off = player.getOffhandItem();
            return off.isEmpty() || !ImbuedContainer.has(off) || model.canUseItem(player, off);
        }

        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (!held.isEmpty() && ImbuedContainer.has(held) && !model.canUseItem(player, held)) {
                return false;
            }
        }
        return true;
    }
}
