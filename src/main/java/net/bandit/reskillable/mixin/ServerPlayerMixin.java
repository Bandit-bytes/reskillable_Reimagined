package net.bandit.reskillable.mixin;

import net.bandit.reskillable.common.SophisticatedBackpacksCompat;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Blocks opening Sophisticated Backpacks menus (e.g. via the open-backpack keybind,
 * inventory shortcut, or nested backpack click) when the player lacks the skill to use
 * that backpack. Intercepting before ClientboundOpenScreenPacket avoids GUI flicker.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @ModifyVariable(
            method = "openMenu(Lnet/minecraft/world/MenuProvider;Ljava/util/function/Consumer;)Ljava/util/OptionalInt;",
            at = @At("STORE"),
            ordinal = 0
    )
    private AbstractContainerMenu reskillable$gateBackpackMenu(AbstractContainerMenu menu) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (menu != null && !SophisticatedBackpacksCompat.canOpenBackpack(self, menu)) {
            menu.removed(self);
            return null;
        }
        return menu;
    }
}
