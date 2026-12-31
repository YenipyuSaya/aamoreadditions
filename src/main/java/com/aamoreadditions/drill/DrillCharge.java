package com.aamoreadditions.drill;

import de.ellpeck.actuallyadditions.mod.items.DrillItem;
import de.ellpeck.actuallyadditions.mod.items.base.ItemEnergy;
import com.aamoreadditions.chainsaw.ChainsawItem;
import com.aamoreadditions.chainsaw.ChainsawUpgrades;
import com.aamoreadditions.combat.ToolCombatProfile;
import com.aamoreadditions.combat.Laceration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.IntUnaryOperator;

/** Server-authoritative, power-consuming drill contact mode. */
@EventBusSubscriber(modid = "aamoreadditions")
public final class DrillCharge {
    public static final int ENERGY_PER_TICK = 50;
    public static final int USE_DURATION = 72000;
    public static final int HIT_INTERVAL = ToolCombatProfile.DRILL.contactInterval;
    public static final double CONTACT_MARGIN = 0.3;
    public static final float CONTACT_DAMAGE = 5f;
    public static final float SPEED_DAMAGE = 1.2f;
    public static final float MAX_DAMAGE = 100f;
    public static final double MOVEMENT_MULTIPLIER = 0.8;
    private static final ResourceLocation SPRINTING_ID = ResourceLocation.withDefaultNamespace("sprinting");
    private static final AttributeModifier SPRINTING_MODIFIER = new AttributeModifier(
            SPRINTING_ID, 0.3f, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final ResourceLocation MOVEMENT_ID =
            ResourceLocation.fromNamespaceAndPath("aamoreadditions", "drill_charge_movement");

    private record ContactKey(ToolCombatProfile tool, UUID target) {}
    private static final Map<Player, Map<ContactKey, Long>> LAST_CONTACT = new WeakHashMap<>();

    private DrillCharge() {}

    public static boolean isChargeTool(ItemStack stack) { return stack.getItem() instanceof DrillItem || stack.getItem() instanceof ChainsawItem; }
    public static boolean hasCharge(ItemStack stack) {
        return isChargeTool(stack) && ((ItemEnergy)stack.getItem()).getEnergyStored(stack) >= ENERGY_PER_TICK;
    }

    public static boolean isActive(LivingEntity user) {
        return user.isUsingItem() && user.getUsedItemHand() == InteractionHand.MAIN_HAND
                && isChargeTool(user.getUseItem());
    }

    public static boolean tryStart(Player player, InteractionHand hand, ItemStack stack) {
        if (hand != InteractionHand.MAIN_HAND || player.isShiftKeyDown() || player.isSpectator()
                || player.isUsingItem() || player.getCooldowns().isOnCooldown(stack.getItem())
                || !hasCharge(stack)) return false;
        player.startUsingItem(hand);
        updateMovement(player, true);
        return true;
    }

    /** The server owns the charge, but the local client predicts the same
     * id immediately. This avoids frame/tick jumps while attribute packets
     * are in flight. Sprint and other modifiers still apply multiplicatively. */
    public static void updateMovement(Player player, boolean active) {
        if (player.level().isClientSide && !player.isLocalPlayer()) return;
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        if (player.level().isClientSide) {
            reconcilePredictedMovement(speed, active, player.isSprinting());
        } else {
            applyMovementModifier(speed, active);
        }
    }

    /** Vanilla replaces the complete modifier set when it receives a speed
     * attribute snapshot. During a predicted charge, preserve current local
     * sprint state rather than letting an older server snapshot change it.
     * Never force the sprint flag; vanilla still handles collisions, hunger,
     * key release, swimming and all normal sprint rules. */
    static void reconcilePredictedMovement(net.minecraft.world.entity.ai.attributes.AttributeInstance speed,
                                           boolean active, boolean sprinting) {
        applyMovementModifier(speed, active);
        if (!active) return;
        if (sprinting && !speed.hasModifier(SPRINTING_ID)) {
            speed.addTransientModifier(SPRINTING_MODIFIER);
        } else if (!sprinting && speed.hasModifier(SPRINTING_ID)) {
            speed.removeModifier(SPRINTING_ID);
        }
    }

    /**
     * Camera-only movement speed. Discard the charge's physical slowdown and
     * the packet-driven sprint modifier from an isolated copy, then install
     * the stable visual sprint modifier. All unrelated movement effects are
     * retained, and the actual movement attribute/network state is untouched.
     */
    public static double cameraMovementSpeed(net.minecraft.world.entity.ai.attributes.AttributeInstance actual,
                                             boolean visualSprint) {
        var camera = new net.minecraft.world.entity.ai.attributes.AttributeInstance(actual.getAttribute(), ignored -> {});
        camera.replaceFrom(actual);
        camera.removeModifier(MOVEMENT_ID);
        camera.removeModifier(SPRINTING_ID);
        if (visualSprint) camera.addTransientModifier(SPRINTING_MODIFIER);
        return camera.getValue();
    }

    /** Called after an authoritative attribute packet and before local travel.
     * Charge termination is controlled by the use state, not by transient
     * client inventory energy snapshots. */
    public static void refreshLocalMovement(Player player) {
        if (player.level().isClientSide && player.isLocalPlayer())
            updateMovement(player, player.isAlive() && !player.isSpectator() && isActive(player));
    }

    static void applyMovementModifier(net.minecraft.world.entity.ai.attributes.AttributeInstance speed, boolean active) {
        if (active && !speed.hasModifier(MOVEMENT_ID)) {
            speed.addTransientModifier(new AttributeModifier(MOVEMENT_ID, MOVEMENT_MULTIPLIER - 1,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else if (!active && speed.hasModifier(MOVEMENT_ID)) {
            speed.removeModifier(MOVEMENT_ID);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) {
            refreshLocalMovement(player);
        } else {
            updateMovement(player, player.isAlive() && !player.isSpectator()
                    && isActive(player) && hasCharge(player.getUseItem()));
        }
    }

    private static void stop(Player player) {
        player.stopUsingItem();
        updateMovement(player, false);
    }

    /** Relative motion projected along the drill's current facing, blocks/sec. */
    public static double closingSpeed(Vec3 facing, Vec3 userPerTick, Vec3 targetPerTick) {
        return Math.max(0, facing.normalize().dot(userPerTick.subtract(targetPerTick)) * 20.0);
    }

    public static float damageForSpeed(double blocksPerSecond) {
        return ToolCombatProfile.DRILL.damageForSpeed(blocksPerSecond);
    }

    public static boolean canContactAgain(long now, Long previous) {
        return ToolCombatProfile.DRILL.canContactAgain(now, previous);
    }

    static boolean payTick(int available, IntUnaryOperator simulate, IntUnaryOperator extract) {
        return available >= ENERGY_PER_TICK
                && simulate.applyAsInt(ENERGY_PER_TICK) == ENERGY_PER_TICK
                && extract.applyAsInt(ENERGY_PER_TICK) == ENERGY_PER_TICK;
    }

    private static Vec3 motion(Entity e) {
        Entity mover = e instanceof Player || !e.isPassenger() ? e : e.getRootVehicle();
        Vec3 movement = mover.getKnownMovement();
        return mover.onGround() ? new Vec3(movement.x, 0, movement.z) : movement;
    }

    static boolean withinContact(Vec3 eye, Vec3 end, AABB targetBox) {
        AABB hitbox = targetBox.inflate(CONTACT_MARGIN);
        return hitbox.contains(eye) || hitbox.clip(eye, end).isPresent();
    }

    public static boolean legalTarget(Player player, LivingEntity target) {
        return target != player && target.isAlive() && target.isAttackable()
                && !target.isSpectator() && !player.isAlliedTo(target)
                && !player.isPassengerOfSameVehicle(target)
                && (!(target instanceof Player other) || player.canHarmPlayer(other));
    }

    public static void tick(ServerLevel level, Player player, ItemStack stack) {
        if (!isActive(player) || player.isSpectator() || !hasCharge(stack)
                || !(stack.getItem() instanceof ItemEnergy drill)) {
            stop(player);
            return;
        }
        if (!payTick(drill.getEnergyStored(stack),
                amount -> drill.extractEnergy(stack, amount, true),
                amount -> drill.extractEnergy(stack, amount, false))) {
            stop(player);
            return;
        }
        double reach = player.entityInteractionRange();
        if (!Double.isFinite(reach) || reach <= 0) {
            if (!hasCharge(stack)) stop(player);
            return;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 facing = player.getLookAngle().normalize();
        Vec3 end = eye.add(facing.scale(reach));
        var block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
        AABB search = new AABB(eye, end).inflate(CONTACT_MARGIN);
        ToolCombatProfile profile = ToolCombatProfile.of(stack);
        if (profile == null) { stop(player); return; }
        var last = LAST_CONTACT.computeIfAbsent(player, unused -> new HashMap<>());
        long now = level.getGameTime();
        // Retain contact timestamps for the longest (unupgraded) interval,
        // so changing tools or tiers cannot discard a still-active cooldown.
        last.entrySet().removeIf(e -> e.getKey().tool().canContactAgain(now, e.getValue()));
        int speedTier = ChainsawUpgrades.speedTier(stack);
        Vec3 playerMotion = motion(player);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, search,
                e -> legalTarget(player, e))) {
            if (!player.canInteractWithEntity(target, 0.0)
                    || !withinContact(eye, end, target.getBoundingBox())
                    || !player.hasLineOfSight(target)) continue;
            ContactKey key = new ContactKey(profile, target.getUUID());
            if (!profile.canContactAgain(now, last.get(key), speedTier)) continue;
            // Reserve the contact interval BEFORE ordinary damage; immunity may reject the hit.
            last.put(key, now);
            float damage = profile.damageForSpeed(closingSpeed(facing, playerMotion, motion(target)));
            var source = level.damageSources().playerAttack(player);
            float finalDamage = EnchantmentHelper.modifyDamage(level, stack, target, source, damage);
            if (target.hurt(source, finalDamage)) {
                player.setLastHurtMob(target);
            }
            Laceration.contact(player, target, profile);
        }
        if (!hasCharge(stack)) stop(player);
    }
}
