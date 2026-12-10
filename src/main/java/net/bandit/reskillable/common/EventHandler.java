package net.bandit.reskillable.common;

import net.bandit.reskillable.Configuration;
import net.bandit.reskillable.common.capabilities.SkillModel;
import net.bandit.reskillable.common.skills.Requirement;
import net.bandit.reskillable.common.skills.Skill;
import net.bandit.reskillable.common.skills.SkillAttributeBonus;
import net.bandit.reskillable.common.network.payload.SyncGateStatus;
import net.bandit.reskillable.common.network.payload.SyncToClient;
import net.bandit.reskillable.common.network.payload.SyncSkillConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class EventHandler {
    private static final java.util.Set<UUID> rejectingArmorEquip = java.util.concurrent.ConcurrentHashMap.newKeySet();


    // Machines and mods act through fake players (Ars Nouveau spells, Create deployers, Just Dire Things
    // clickers). They have no skill levels of their own, so checking them just breaks those mods (issue #61).
    private static boolean shouldBypassSkillChecks(Player player) {
        return player instanceof FakePlayer;
    }

    // canUseItem already put the skills needed in the action bar. Sending this there too would replace them,
    // so in action bar mode the chat line is just left out. The totem message always stays in chat.
    private static void sendRequirementMessage(Player player, String message) {
        if (!Configuration.areRequirementMessagesInActionBar()) {
            player.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.RED));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (shouldBypassSkillChecks(player)) return;
        SkillModel model = SkillModel.get(player);
        if (model == null) return;

        ItemStack item = event.getItemStack();
        Block block = event.getLevel().getBlockState(event.getPos()).getBlock();

        if (!player.isCreative() && (!model.canUseItem(player, item) || !model.canUseBlock(player, block))) {
            event.setCanceled(true);
        }
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onStartUsingItem(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (shouldBypassSkillChecks(player)) return;

        SkillModel model = SkillModel.get(player);
        if (model == null || player.isCreative()) return;

        ItemStack item = event.getItem();
        if (!model.canUseItem(player, item)) {
            event.setCanceled(true);
            sendRequirementMessage(player, "You lack the skill to use this item.");
        }
    }


    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (shouldBypassSkillChecks(player)) return;
        SkillModel model = SkillModel.get(player);
        if (model == null) return;

        ItemStack item = event.getItemStack();
        Block block = event.getLevel().getBlockState(event.getPos()).getBlock();

        if (!player.isCreative() && (!model.canUseItem(player, item) || !model.canUseBlock(player, block))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (shouldBypassSkillChecks(player)) return;
        SkillModel model = SkillModel.get(player);
        if (model == null) return;

        ItemStack item = event.getItemStack();

        if (!player.isCreative() && !model.canUseItem(player, item)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRightClickEntity(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (shouldBypassSkillChecks(player)) return;
        SkillModel model = SkillModel.get(player);
        if (model == null) return;

        Entity entity = event.getTarget();
        ItemStack item = event.getItemStack();

        if (!player.isCreative() && (!model.canUseEntity(player, entity) || !model.canUseItem(player, item))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttackEntity(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (shouldBypassSkillChecks(player)) return;
        SkillModel model = SkillModel.get(player);
        if (model == null || player.isCreative()) return;

        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand = player.getOffhandItem();

        boolean canUseMain = model.canUseItem(player, mainHand);
        boolean canUseOff = model.canUseItem(player, offHand);

        if (!canUseMain || !canUseOff || !model.canAttackEntity(player, event.getTarget())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onChangeEquipment(LivingEquipmentChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (shouldBypassSkillChecks(player)) return;
        if (player.level().isClientSide()) return;
        if (event.getSlot().getType() != EquipmentSlot.Type.HUMANOID_ARMOR) return;

        SkillModel model = SkillModel.get(player);
        if (model == null || player.isCreative()) return;

        ItemStack newItem = event.getTo();
        if (newItem.isEmpty()) return;

        UUID uuid = player.getUUID();
        if (!rejectingArmorEquip.add(uuid)) return;

        try {
            if (!model.canUseItem(player, newItem)) {
                ItemStack rejected = newItem.copy();
                player.setItemSlot(event.getSlot(), ItemStack.EMPTY);

                if (!player.getInventory().add(rejected)) {
                    player.drop(rejected, false);
                }

                player.containerMenu.broadcastChanges();
                sendRequirementMessage(player, "You lack the skill to equip this armor.");
            }
        } finally {
            rejectingArmorEquip.remove(uuid);
        }
    }


    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onEntityDrops(LivingDropsEvent event) {
        if (Configuration.getDisableWool() && event.getEntity() instanceof Sheep) {
            event.getDrops().removeIf(item -> item.getItem().is(ItemTags.WOOL));
        }
    }

    @SubscribeEvent
    public void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide()) {
            SkillModel model = SkillModel.get(player);
            if (model == null) return;

            if (Configuration.getDeathReset()) {
                Map<String, Integer> before = new HashMap<>(model.getAllSkillLevels());
                model.resetSkills();
                model.fireLevelChanges(player, before);
            }
        }
    }


    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath()) return;
        SkillModel oldModel = SkillModel.get(event.getOriginal());
        SkillModel newModel = SkillModel.get(event.getEntity());

        if (oldModel != null && newModel != null) {
            newModel.cloneFrom(oldModel);
        }
    }


    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        ServerPlayer player = (ServerPlayer) event.getEntity();
        SkillModel model = SkillModel.get(player);
        if (model != null) {
            SyncSkillConfig.send(player);
            SyncToClient.send(player);
            SyncGateStatus.sendAll(player);
            model.updateSkillAttributeBonuses(player);
        }
    }

//    @SubscribeEvent(priority = EventPriority.HIGHEST)
//    public void onUseItemStart(LivingEntityUseItemEvent.Start event) {
//        if (!(event.getEntity() instanceof Player player)) return;
//
//        SkillModel model = SkillModel.get(player);
//        if (model == null || player.isCreative()) return;
//
//        ItemStack item = event.getItem();
//        if (!model.canUseItem(player, item)) {
//            player.sendSystemMessage(Component.literal("You lack the skill to use this item.").withStyle(ChatFormatting.RED));
//            event.setCanceled(true);
//        }
//    }


    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        if (player == null || shouldBypassSkillChecks(player)) return;
        SkillModel model = SkillModel.get(player);
        if (model == null || player.isCreative()) return;

        ItemStack tool = player.getMainHandItem();
        if (!model.canUseItem(player, tool)) {
            event.setCanceled(true);
            sendRequirementMessage(player, "You lack the skill to use this tool.");
            return;
        }

        Block block = event.getState().getBlock();
        if (!model.canUseBlock(player, block)) {
            event.setCanceled(true);
            sendRequirementMessage(player, "You lack the skill to break this block.");
        }
    }


    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
            SkillModel model = SkillModel.get(serverPlayer);
            if (model != null) {
                SyncToClient.send(serverPlayer);
                 model.updateSkillAttributeBonuses(serverPlayer);
            }
        }
    }

    @SubscribeEvent
    public void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        Player player = event.getEntity();

        if (!player.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
            SkillModel model = SkillModel.get(serverPlayer);
            if (model != null) {
                model.syncSkills(serverPlayer);
                 model.updateSkillAttributeBonuses(serverPlayer);
            }
        }
    }

    @SubscribeEvent
    public void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (Configuration.hasBuiltInPerkOverride(Skill.MINING)) return;
        Player player = event.getEntity();
        SkillModel model = SkillModel.get(player);
        if (model == null) return;

        if (!model.isPerkEnabled(Skill.MINING)) return;

        int miningLevel = model.getSkillLevel(Skill.MINING);
        SkillAttributeBonus bonus = SkillAttributeBonus.getBySkill(Skill.MINING);
        if (bonus == null) return;

        int steps = miningLevel / bonus.getPerkStep();
        if (steps <= 0) return;

        float perStep = (float) bonus.getBonusPerStep();
        float totalBonus = steps * perStep;
        event.setNewSpeed(event.getNewSpeed() * (1.0f + totalBonus));
    }


    @SubscribeEvent
    public void onCropGrow(CropGrowEvent.Pre event) {
        if (Configuration.hasBuiltInPerkOverride(Skill.FARMING)) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        SkillAttributeBonus farmingBonus = SkillAttributeBonus.getBySkill(Skill.FARMING);
        if (farmingBonus == null) return;

        float chancePerStep = (float) farmingBonus.getBonusPerStep();
        int perkStep = farmingBonus.getPerkStep();
        if (chancePerStep <= 0.0f || perkStep <= 0) return;

        double centerX = event.getPos().getX() + 0.5;
        double centerY = event.getPos().getY() + 0.5;
        double centerZ = event.getPos().getZ() + 0.5;

        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(centerX, centerY, centerZ) < 64.0) {
                SkillModel model = SkillModel.get(player);
                if (model != null && model.isPerkEnabled(Skill.FARMING)) {
                    int farmingLevel = model.getSkillLevel(Skill.FARMING);
                    if (farmingLevel >= perkStep) {
                        int steps = farmingLevel / perkStep;
                        float chance = Math.min(1.0f, steps * chancePerStep);

                        if (level.random.nextFloat() < chance) {
                            event.setResult(CropGrowEvent.Pre.Result.GROW);
                            return;
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onXpPickup(PlayerXpEvent.PickupXp event) {
        if (Configuration.hasBuiltInPerkOverride(Skill.GATHERING)) return;
        Player player = event.getEntity();
        if (player.level().isClientSide) return;

        SkillModel model = SkillModel.get(player);
        if (model == null || !model.isPerkEnabled(Skill.GATHERING)) return;

        int gatheringLevel = model.getSkillLevel(Skill.GATHERING);

        var bonus = SkillAttributeBonus.getBySkill(Skill.GATHERING);
        if (bonus != null) {
            int perkStep = bonus.getPerkStep();
            if (gatheringLevel < perkStep) return;

            double bonusPercentPerStep = bonus.getBonusPerStep();
            int bonusSteps = gatheringLevel / perkStep;
            float originalXp = event.getOrb().value;

            int bonusXp = Math.round(originalXp * (float)(bonusSteps * bonusPercentPerStep));
            if (bonusXp > 0) {
                player.giveExperiencePoints(bonusXp);
            }
        }
    }

    @SubscribeEvent
    public void onPlayerEquipmentChange(LivingEquipmentChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        SkillModel model = SkillModel.get(player);
        if (model == null || player.level().isClientSide) return;

        model.updateSkillAttributeBonuses(player);
    }
//    @SubscribeEvent
//    public void onPlayerTickAgility(PlayerTickEvent.Post event) {
//        Player player = event.getEntity();
//        SkillModel model = SkillModel.get(player);
//        if (model == null) return;
//
//        var attribute = player.getAttributes().getInstance(Attributes.MOVEMENT_SPEED);
//        if (attribute == null) return;
//
//        var bonus = SkillAttributeBonus.getBySkill(Skill.AGILITY);
//        if (bonus == null) return;
//
//        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("reskillable", "agility");
//
//        attribute.getModifiers().stream()
//                .filter(mod -> mod.id().equals(id))
//                .findFirst()
//                .ifPresent(attribute::removeModifier);
//
//        int agilityLevel = model.getSkillLevel(Skill.AGILITY);
//        if (agilityLevel >= 5 && model.isPerkEnabled(Skill.AGILITY)) {
//            double multiplier = (agilityLevel / 5.0) * bonus.getBonusPerStep();
//
//            if (multiplier > 0) {
//                AttributeModifier mod = new AttributeModifier(
//                        id,
//                        multiplier,
//                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
//                );
//                attribute.addTransientModifier(mod);
//            }
//        }
//    }
    @SubscribeEvent
    public void onUseTotem(LivingUseTotemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (shouldBypassSkillChecks(player) || player.isCreative()) return;

        ItemStack totem = event.getTotem();
        if (totem == null || totem.isEmpty()) return;

        if (!totem.is(Items.TOTEM_OF_UNDYING)) return;

        SkillModel model = SkillModel.get(player);
        if (model == null) return;

        var keyOpt = totem.getItem().builtInRegistryHolder().key();
        if (keyOpt == null) return;
        var id = keyOpt.location();

        Requirement[] reqs = Configuration.getRequirements(id);
        if (reqs == null || reqs.length == 0) return;

        for (Requirement req : reqs) {
            if (req == null) continue;
            if (model.getSkillLevel(req.skill) < req.level) {
                event.setCanceled(true);
                player.sendSystemMessage(
                        Component.literal("You lack the skill to use the Totem of Undying.")
                                .withStyle(ChatFormatting.RED)
                );
                return;
            }
        }
    }
}