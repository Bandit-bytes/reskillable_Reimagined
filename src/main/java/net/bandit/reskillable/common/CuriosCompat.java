package net.bandit.reskillable.common;

import net.bandit.reskillable.common.capabilities.SkillModel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.TriState;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.event.CurioAttributeModifierEvent;
import top.theillusivec4.curios.api.event.CurioCanEquipEvent;
import top.theillusivec4.curios.api.event.CurioChangeEvent;

public class CuriosCompat {

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onCurioCanEquip(CurioCanEquipEvent event) {
        if (event.getSlotContext() == null) return;
        if (!(event.getSlotContext().entity() instanceof Player player)) return;
        if (player.isCreative() || player instanceof FakePlayer) return;

        ItemStack stack = event.getStack();
        if (stack.isEmpty()) return;

        SkillModel model = SkillModel.get(player);
        if (model != null && !model.meetsItemUseRequirements(stack)) {
            event.setEquipResult(TriState.FALSE);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onChangeCurio(CurioChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (player.level().isClientSide() || player.isCreative() || player instanceof FakePlayer) return;

        ItemStack item = event.getTo();
        if (item.isEmpty()) return;

        SkillModel model = SkillModel.get(player);
        if (model != null && !model.canUseItem(player, item)) {
            ItemStack rejected = item.copy();
            CuriosApi.getCuriosInventory(player).ifPresent(inv ->
                    inv.getStacksHandler(event.getIdentifier()).ifPresent(handler -> {
                        int slot = event.getSlotIndex();
                        if (slot >= 0 && slot < handler.getSlots()) {
                            handler.getStacks().setStackInSlot(slot, ItemStack.EMPTY);
                        }
                    })
            );
            if (!player.getInventory().add(rejected)) {
                player.drop(rejected, false);
            }
            player.containerMenu.broadcastChanges();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onCurioAttributes(CurioAttributeModifierEvent event) {
        if (event.getSlotContext() == null) return;
        if (!(event.getSlotContext().entity() instanceof Player player)) return;
        if (player.isCreative() || player instanceof FakePlayer) return;

        SkillModel model = SkillModel.get(player);
        if (model != null && !model.meetsItemUseRequirements(event.getItemStack())) {
            event.clearModifiers();
        }
    }
}
