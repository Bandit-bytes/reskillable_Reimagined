package net.bandit.reskillable.event;

import net.bandit.reskillable.common.capabilities.SkillModel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.event.CurioAttributeModifierEvent;
import top.theillusivec4.curios.api.event.CurioChangeEvent;
import top.theillusivec4.curios.api.event.CurioEquipEvent;

public class CuriosCompat
{

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onCurioEquip(CurioEquipEvent event)
    {
        if (event.getSlotContext() == null) return;
        if (!(event.getSlotContext().entity() instanceof Player player)) return;
        if (player.isCreative() || player instanceof FakePlayer) return;

        ItemStack stack = event.getStack();
        if (stack.isEmpty()) return;

        SkillModel model = SkillModel.get(player);
        if (model != null && !model.meetsItemUseRequirements(stack))
        {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onChangeCurio(CurioChangeEvent event)
    {
        if (event.getEntity() instanceof Player player)
        {
            if (!player.level().isClientSide() && !player.isCreative() && !(player instanceof FakePlayer))
            {
                SkillModel model = SkillModel.get(player);
                ItemStack item = event.getTo();

                if (model != null && !item.isEmpty() && !model.canUseItem(player, item))
                {
                    ItemStack rejected = item.copy();
                    CuriosApi.getCuriosInventory(player).ifPresent(inv ->
                            inv.getStacksHandler(event.getIdentifier()).ifPresent(handler -> {
                                int slot = event.getSlotIndex();
                                if (slot >= 0 && slot < handler.getSlots()) {
                                    handler.getStacks().setStackInSlot(slot, ItemStack.EMPTY);
                                }
                            })
                    );
                    if (!player.getInventory().add(rejected))
                    {
                        player.drop(rejected, false);
                    }
                    player.containerMenu.broadcastChanges();
                }
            }
        }
    }

    // A curio that slips past onChangeCurio still shouldn't give its attributes (issue #63).
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onCurioAttributes(CurioAttributeModifierEvent event)
    {
        if (event.getSlotContext() == null) return;
        if (!(event.getSlotContext().entity() instanceof Player player)) return;
        if (player.isCreative() || player instanceof FakePlayer) return;

        SkillModel model = SkillModel.get(player);
        if (model != null && !model.meetsItemUseRequirements(event.getItemStack()))
        {
            event.clearModifiers();
        }
    }
}
