package net.bandit.reskillable.client;

import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.item.Scroll;
import net.bandit.reskillable.Configuration;
import net.bandit.reskillable.Configuration.CustomSkillSlot;
import net.bandit.reskillable.common.capabilities.SkillModel;
import net.bandit.reskillable.common.commands.skills.Requirement;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Objects;

public class Tooltip {
    private static final boolean IS_TACZ_LOADED =
            ModList.get().isLoaded("tacz");

    private static final boolean IS_IRONS_LOADED =
            ModList.get().isLoaded("irons_spellbooks");

    private static final boolean IS_TCONSTRUCT_LOADED =
            ModList.get().isLoaded("tconstruct");

    @SubscribeEvent
    public void onTooltipDisplay(ItemTooltipEvent event) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        SkillModel skillModel = SkillModel.get(player);
        if (skillModel == null) {
            return;
        }

        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }

        ResourceLocation itemRegistryName =
                ForgeRegistries.ITEMS.getKey(stack.getItem());

        if (itemRegistryName == null) {
            return;
        }

        // TACZ: tacz:<gun type>__<gun id>
        if (IS_TACZ_LOADED
                && Objects.equals(itemRegistryName.getNamespace(), "tacz")) {

            CompoundTag tag = stack.getTag();

            if (tag != null && tag.contains("GunId", Tag.TAG_STRING)) {
                String gunId = tag.getString("GunId")
                        .replace(":", "_")
                        .replace("/", "_")
                        .replace("#", "_");

                itemRegistryName = new ResourceLocation(
                        "tacz",
                        "%s__%s".formatted(
                                itemRegistryName.getPath(),
                                gunId
                        )
                );
            }
        }

        // TConstruct: tconstruct:<tool>__<material1>__<material2>__...
        if (IS_TCONSTRUCT_LOADED) {
            CompoundTag tag = stack.getTag();

            if (tag != null
                    && tag.contains("tic_materials", Tag.TAG_LIST)) {

                ListTag materials =
                        tag.getList("tic_materials", Tag.TAG_STRING);

                if (!materials.isEmpty()) {
                    StringBuilder path =
                            new StringBuilder(itemRegistryName.getPath());

                    for (int i = 0; i < materials.size(); i++) {
                        String materialId = materials.getString(i);

                        path.append("__")
                                .append(
                                        materialId
                                                .replace(":", "_")
                                                .replace("/", "_")
                                                .replace("#", "_")
                                );
                    }

                    itemRegistryName = new ResourceLocation(
                            itemRegistryName.getNamespace(),
                            path.toString()
                    );
                }
            }
        }

        // ISS: irons_spellbooks:scroll__<spell id>_<level>
        if (IS_IRONS_LOADED && stack.getItem() instanceof Scroll) {
            ISpellContainer spellContainer = ISpellContainer.get(stack);

            if (spellContainer != null) {
                SpellData spellAtIndex =
                        spellContainer.getSpellAtIndex(0);

                if (spellAtIndex != null
                        && spellAtIndex.getSpell() != null) {

                    AbstractSpell spell = spellAtIndex.getSpell();

                    ResourceLocation spellId =
                            ResourceLocation.tryParse(spell.getSpellId());

                    if (spellId != null) {
                        itemRegistryName = new ResourceLocation(
                                "irons_spellbooks",
                                "scroll__%s_%d".formatted(
                                        spellId.getPath(),
                                        spellAtIndex.getLevel()
                                )
                        );
                    }
                }
            }
        }

        Requirement[] requirements = null;
        for (String subKey : SkillModel.getItemSubRequirementKeys(stack, itemRegistryName)) {
            requirements = Configuration.getRequirementsForKey(subKey);
            if (requirements != null && requirements.length > 0) {
                break;
            }
        }

        if (requirements == null || requirements.length == 0) {
            requirements = Configuration.getRequirements(itemRegistryName);
        }

        if (requirements == null || requirements.length == 0) {
            return;
        }

        List<Component> tooltips = event.getToolTip();

        tooltips.add(Component.empty());
        tooltips.add(
                Component.translatable("tooltip.requirements")
                        .append(":")
                        .withStyle(ChatFormatting.GRAY)
        );

        for (Requirement requirement : requirements) {
            if (requirement == null) {
                continue;
            }

            int currentLevel = 0;
            Component skillName =
                    Component.literal("Unknown Skill");

            if (requirement.isVanillaSkill()) {
                currentLevel =
                        skillModel.getSkillLevel(requirement.skill);

                String configuredName = Configuration.getBuiltInSkillDisplayName(requirement.skill);
                skillName = configuredName.isBlank()
                        ? Component.translatable(requirement.skill.getDisplayName())
                        : Component.literal(configuredName);
            } else if (requirement.isCustomSkill()) {
                currentLevel =
                        skillModel.getCustomSkillLevel(
                                requirement.customSkillId
                        );

                CustomSkillSlot slot =
                        Configuration.findCustomSkillById(
                                requirement.customSkillId
                        );

                if (slot != null) {
                    skillName =
                            Component.literal(slot.getDisplayName());
                } else {
                    skillName =
                            Component.literal(
                                    requirement.customSkillId
                            );
                }
            }

            ChatFormatting colour =
                    currentLevel >= requirement.level
                            ? ChatFormatting.GREEN
                            : ChatFormatting.RED;

            tooltips.add(
                    skillName.copy()
                            .append(" " + requirement.level)
                            .withStyle(colour)
            );
        }
    }
}