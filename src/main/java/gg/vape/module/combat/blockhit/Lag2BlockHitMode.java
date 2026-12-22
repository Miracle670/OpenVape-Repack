package gg.vape.module.combat.blockhit;

import gg.vape.Vape;
import gg.vape.config.ClientSettings;
import gg.vape.event.EventHandler;
import gg.vape.event.EventPriority;
import gg.vape.event.impl.EventMouseButton;
import gg.vape.event.impl.EventPacketReceive;
import gg.vape.event.impl.EventPacketSend;
import gg.vape.event.impl.EventPostMotion;
import gg.vape.event.impl.EventTickBase;
import gg.vape.mapping.MappedClasses;
import gg.vape.module.Mod;
import gg.vape.module.combat.BlockHit;
import gg.vape.rotation.RotationManager;
import gg.vape.utils.ItemStackScoreUtil;
import gg.vape.utils.network.PacketDispatchGuard;
import gg.vape.value.BooleanValue;
import gg.vape.value.NumberValue;
import gg.vape.wrapper.impl.CPacketPlayerBlockPlacement;
import gg.vape.wrapper.impl.Entity;
import gg.vape.wrapper.impl.EntityLivingBase;
import gg.vape.wrapper.impl.EntityPlayerSP;
import gg.vape.wrapper.impl.ItemStack;
import gg.vape.wrapper.impl.Minecraft;
import gg.vape.wrapper.impl.Packet;
import gg.vape.wrapper.impl.RayTraceResult;
import gg.vape.wrapper.impl.RayTraceResult_type;
import gg.vape.wrapper.impl.SPacketEntityVelocity;
import gg.vape.wrapper.impl.UseEntityPacketBridge;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.Map;
import java.util.Queue;
import java.util.Random;

/**
 * Port of RavenB4's AutoBlock module.
 * Blocks while the hurt-time window is near its end, holds for a configured
 * duration (plus a skewed random bonus), releases on knockback, and can queue
 * outgoing packets (optionally flushing on attack or item interaction).
 */
public class Lag2BlockHitMode
extends BlockHitMode {
    private static final long TICK_MILLIS = 50L;
    private static final Random RANDOM = new Random();

    private final NumberValue maxHurtTime;
    private final NumberValue maxHoldDuration;
    private final NumberValue randomHoldDuration;
    private final NumberValue cooldown;
    private final NumberValue range;
    private final NumberValue lagChance;
    private final NumberValue lagDuration;
    private final BooleanValue disableBlockOutOfRange;
    private final BooleanValue disableWhileChasing;
    private final BooleanValue forceBlockAnimation;
    private final BooleanValue ignoreMobs;
    private final BooleanValue ignoreTeammates;
    private final BooleanValue onlyWhileLeftClicking;
    private final BooleanValue onlyWhileRightClicking;
    private final BooleanValue onlyWhileTargeting;
    private final BooleanValue flushOnAttack;
    private final BooleanValue flushOnInteractItem;

    private final Queue<EventPacketSend> queuedPackets = new LinkedList<EventPacketSend>();
    private final Map<Integer, double[]> lastTargetPositions = new HashMap<Integer, double[]>();
    private final PacketDispatchGuard dispatchGuard = PacketDispatchGuard.b;

    private int holdTicks;
    private int cooldownTicks;
    private boolean hadSword;
    private boolean blocking;
    private boolean fakeBlocking;
    private boolean lagging;
    private long lagUntil;
    private boolean startLag;
    private boolean flushLag;
    private int lagAccumulator;

    public Lag2BlockHitMode(Mod parent, String name) {
        super(parent, name);
        this.getSelectionValue().setDescription("\u00a7cBlatant\u00a7r: this mode might cause you got banned");
        this.maxHurtTime = NumberValue.create(this, "Max hurt time", "#", "ms", 0.0, 200.0, 500.0, 10.0,
                "Maximum remaining hurt time to start blocking");
        this.maxHoldDuration = NumberValue.create(this, "Max hold duration", "#", "ms", 0.0, 400.0, 1000.0, 10.0,
                "Base duration to hold block");
        this.randomHoldDuration = NumberValue.create(this, "Random hold duration", "#", "ms", 0.0, 0.0, 500.0, 10.0,
                "Random extra block hold duration");
        this.cooldown = NumberValue.create(this, "Cooldown", "#", "ms", 0.0, 100.0, 1000.0, 10.0,
                "Delay before blocking again after releasing");
        this.range = NumberValue.create(this, "Range", "#.#", "", 0.0, 3.0, 6.0, 0.1,
                "Enemy search range; setting it to the maximum disables the range check");
        this.lagChance = NumberValue.create(this, "Lag chance", "#", "%", 0.0, 0.0, 100.0, 1.0,
                "Chance to start lagging after a sword block packet");
        this.lagDuration = NumberValue.create(this, "Lag duration", "#", "ms", 0.0, 200.0, 1000.0, 10.0,
                "How long outgoing packets are queued when lag triggers");
        this.disableBlockOutOfRange = BooleanValue.create(this, "Disable block out of range", true,
                "Cancel manual right click when not looking at an interactable or bot");
        this.disableWhileChasing = BooleanValue.create(this, "Disable while chasing", false,
                "Skip targets that are moving away from you");
        this.forceBlockAnimation = BooleanValue.create(this, "Force block animation", false,
                "Keep the fake blocking state while conditions are met");
        this.ignoreMobs = BooleanValue.create(this, "Ignore mobs", true,
                "Exclude hostile mobs from target selection");
        this.ignoreTeammates = BooleanValue.create(this, "Ignore teammates", true,
                "Exclude teammates from target selection");
        this.onlyWhileLeftClicking = BooleanValue.create(this, "Only while left clicking", false,
                "Only block while the attack button is held");
        this.onlyWhileRightClicking = BooleanValue.create(this, "Only while right clicking", false,
                "Only block while the use item button is held");
        this.onlyWhileTargeting = BooleanValue.create(this, "Only while targeting", false,
                "Only block while looking at a valid target");
        this.flushOnAttack = BooleanValue.create(this, "Flush on attack", true,
                "Stop lagging and release queued packets when attacking");
        this.flushOnInteractItem = BooleanValue.create(this, "Flush on interact item", true,
                "Stop lagging and release queued packets when using a non-sword item");
        this.addValue(this.maxHurtTime, this.maxHoldDuration, this.randomHoldDuration, this.cooldown,
                this.range, this.lagChance, this.lagDuration,
                this.disableBlockOutOfRange, this.disableWhileChasing, this.forceBlockAnimation,
                this.ignoreMobs, this.ignoreTeammates, this.onlyWhileLeftClicking,
                this.onlyWhileRightClicking, this.onlyWhileTargeting,
                this.flushOnAttack, this.flushOnInteractItem);
    }

    private BlockHit parent() {
        return (BlockHit)this.getParent();
    }

    @Override
    public boolean shouldBlock() {
        return false;
    }

    @Override
    public boolean isBlocking() {
        return this.blocking;
    }

    @Override
    public void onDisable() {
        this.hadSword = false;
        this.flushLag = false;
        this.startLag = false;
        this.fakeBlocking = false;
        if (this.lagging) {
            this.stopLag();
        }
        if (this.holdTicks > 0 || this.blocking) {
            this.holdTicks = 0;
            this.release();
        }
        this.cooldownTicks = 0;
        this.lastTargetPositions.clear();
    }

    @EventHandler
    public void onPostMotion(EventPostMotion event) {
        if (Minecraft.thePlayer().isNull()) {
            return;
        }
        if (this.flushLag) {
            this.flushLag = false;
            if (this.lagging) {
                this.stopLag();
            }
        }
        if (this.startLag) {
            this.startLag = false;
            if (!this.lagging) {
                this.lagging = true;
            }
            this.lagUntil = System.currentTimeMillis() + Math.round(this.lagDuration.getValue());
        }
        if (this.lagging && System.currentTimeMillis() >= this.lagUntil) {
            this.stopLag();
        }
        boolean right = ClientSettings.isUseItemButtonDown();
        boolean sword = this.parent().isHoldingSword();
        boolean onlyRight = this.onlyWhileRightClicking.getEffectiveValue().booleanValue();
        boolean manual = right && !onlyRight;
        boolean keepHeld = right && (!onlyRight || !sword);
        boolean block;
        if (!this.forceBlockAnimation.getEffectiveValue().booleanValue()) {
            block = this.canBlock() && this.hurtTimeOk() && this.conditions();
            this.fakeBlocking = false;
        } else {
            this.fakeBlocking = this.canBlock() && this.conditions();
            block = this.fakeBlocking && this.hurtTimeOk();
        }
        if (this.cooldownTicks > 0) {
            --this.cooldownTicks;
        }
        if (this.holdTicks > 0) {
            --this.holdTicks;
            if (!block || this.holdTicks == 0) {
                this.holdTicks = 0;
                if (!keepHeld) {
                    this.release();
                }
            }
        } else if (block && !manual && this.cooldownTicks == 0) {
            int baseTicks = (int)Math.ceil(this.maxHoldDuration.getValue() / (double)TICK_MILLIS);
            int randomTicks = 0;
            if (this.randomHoldDuration.getValue() > this.randomHoldDuration.getMinimum()) {
                int maxRandomTicks = (int)Math.ceil(this.randomHoldDuration.getValue() / (double)TICK_MILLIS);
                randomTicks = Math.min(RANDOM.nextInt(maxRandomTicks + 1), RANDOM.nextInt(maxRandomTicks + 1));
            }
            this.holdTicks = baseTicks + randomTicks;
            this.press();
        }
        if (onlyRight && right && !sword && this.hadSword) {
            this.press();
        }
        this.hadSword = sword;
    }

    @EventHandler
    public void onPacketReceive(EventPacketReceive event) {
        Packet packet = event.getPacket();
        if (!packet.isInstance(MappedClasses.YX) || Minecraft.thePlayer().isNull()) {
            return;
        }
        SPacketEntityVelocity velocity = new SPacketEntityVelocity(packet);
        if (velocity.getEntityId() != Minecraft.thePlayer().S()) {
            return;
        }
        if (this.holdTicks > 0) {
            this.holdTicks = 0;
            this.release();
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void onPacketSend(EventPacketSend event) {
        if (event.isCanceled() || event.wasModified()) {
            return;
        }
        Packet packet = event.getPacket();
        if (this.dispatchGuard.R(packet)) {
            return;
        }
        if (Minecraft.thePlayer().isNull() || packet.isInstance(MappedClasses.VP)) {
            return;
        }
        if (!Thread.currentThread().equals(EventTickBase.PRE_TICK_EXECUTOR.getOwnerThread())) {
            return;
        }
        if (this.lagging) {
            if (this.flushOnAttack.getEffectiveValue().booleanValue() && this.isAttackPacket(packet)) {
                this.flushLag = true;
            } else if (this.flushOnInteractItem.getEffectiveValue().booleanValue() && this.isNonSwordBlockUsePacket(packet)) {
                this.flushLag = true;
            }
            this.queuedPackets.add(event);
            event.setCancelled(true);
            return;
        }
        if (this.isSwordBlockUsePacket(packet) && this.rollLag()) {
            this.startLag = true;
        }
        if (!this.lagging && this.queuedPackets.isEmpty()) {
            this.dispatchGuard.J(packet);
        }
    }

    @EventHandler
    public void onMouseButton(EventMouseButton event) {
        if (event.getButton() != 1 || !event.getButtonState()) {
            return;
        }
        if (Minecraft.theWorld().isNull() || Minecraft.thePlayer().isNull()) {
            return;
        }
        if (!this.disableBlockOutOfRange.getEffectiveValue().booleanValue()) {
            return;
        }
        if (this.canBlock() && !this.lookingAtInteractable() && !this.lookingAtBot()) {
            event.setCancelled(true);
        }
    }

    private void press() {
        Minecraft.gameSettings().b$src$Lgg_vape_wrapper_impl_KeyBinding_$1yi3362().setPressed(true);
        this.blocking = true;
    }

    private void release() {
        Minecraft.gameSettings().b$src$Lgg_vape_wrapper_impl_KeyBinding_$1yi3362().setPressed(false);
        this.blocking = false;
        if (this.cooldown.getValue() > this.cooldown.getMinimum()) {
            this.cooldownTicks = (int)Math.ceil(this.cooldown.getValue() / (double)TICK_MILLIS);
        }
    }

    private boolean hurtTimeOk() {
        int limitTicks = (int)Math.ceil(this.maxHurtTime.getValue() / (double)TICK_MILLIS);
        return Minecraft.thePlayer().c$src$I$15a9iwo() <= limitTicks;
    }

    private boolean canBlock() {
        return Minecraft.currentScreen().isNull() && this.parent().isHoldingSword();
    }

    private boolean conditions() {
        if (this.onlyWhileTargeting.getEffectiveValue().booleanValue()
                && !this.hasCrosshairTarget(this.ignoreMobs.getEffectiveValue().booleanValue())) {
            return false;
        }
        if (this.onlyWhileLeftClicking.getEffectiveValue().booleanValue() && !ClientSettings.isAttackButtonDown()) {
            return false;
        }
        if (this.onlyWhileRightClicking.getEffectiveValue().booleanValue() && !ClientSettings.isUseItemButtonDown()) {
            return false;
        }
        return this.enemyInRange();
    }

    private boolean hasCrosshairTarget(boolean ignoreMobs) {
        RayTraceResult trace = RotationManager.INSTANCE.getExtendedReachRayTrace();
        if (trace == null || trace.isNull() || !trace.getTypeOfHit().equals(RayTraceResult_type.entity())) {
            return false;
        }
        Entity hit = trace.getEntity();
        if (!hit.isInstance(MappedClasses.zm)) {
            return false;
        }
        return !ignoreMobs || hit.isInstance(MappedClasses.lG);
    }

    private boolean enemyInRange() {
        double rangeValue = this.range.getValue();
        if (rangeValue >= this.range.getMaximum()) {
            return true;
        }
        double effectiveRange = rangeValue + 1.2;
        double rangeSq = effectiveRange * effectiveRange;
        EntityPlayerSP player = Minecraft.thePlayer();
        for (Object raw : Minecraft.theWorld().z()) {
            if (!MappedClasses.zm.isInstance(raw)) {
                continue;
            }
            EntityLivingBase target = new EntityLivingBase(raw);
            if (target.equals(player) || target.M$src$Z$ff28xj() || target.w$src$F$15l9epb() <= 0.0f) {
                continue;
            }
            if (Vape.INSTANCE.getClientSettings().isBot(target)) {
                continue;
            }
            double distance = target.getDistanceToEntity(player);
            if (distance * distance > rangeSq) {
                continue;
            }
            if (target.isInstance(MappedClasses.lG)) {
                if (Vape.INSTANCE.getFriendManager().isFriend(target)) {
                    continue;
                }
                if (this.ignoreTeammates.getEffectiveValue().booleanValue()
                        && Vape.INSTANCE.getClientSettings().isTeammate(player, target)) {
                    continue;
                }
            } else if (this.ignoreMobs.getEffectiveValue().booleanValue() || !this.isMobEntity(target)) {
                continue;
            }
            if (this.disableWhileChasing.getEffectiveValue().booleanValue() && this.isMovingAway(target)) {
                continue;
            }
            if (!player.canEntityBeSeen(target)) {
                continue;
            }
            return true;
        }
        return false;
    }

    private boolean isMobEntity(EntityLivingBase target) {
        return target.isInstance(MappedClasses.Fr)
                || target.isInstance(MappedClasses.Y3)
                || target.isInstance(MappedClasses.Zo)
                || target.isInstance(MappedClasses.ur)
                || target.isInstance(MappedClasses.Z8)
                || target.isInstance(MappedClasses.Z_);
    }

    private boolean isMovingAway(EntityLivingBase target) {
        EntityPlayerSP player = Minecraft.thePlayer();
        int entityId = target.S();
        double x = target.z();
        double z = target.h();
        long now = System.currentTimeMillis();
        double[] last = this.lastTargetPositions.put(entityId, new double[]{x, z, (double)now});
        if (last == null) {
            return false;
        }
        long elapsed = now - (long)last[2];
        if (elapsed <= 0L || elapsed > 500L) {
            return false;
        }
        double dx = x - last[0];
        double dz = z - last[1];
        if (dx == 0.0 && dz == 0.0) {
            return false;
        }
        double awayX = x - player.z();
        double awayZ = z - player.h();
        return dx * awayX + dz * awayZ > 0.0;
    }

    private boolean lookingAtInteractable() {
        RayTraceResult trace = RotationManager.INSTANCE.getExtendedReachRayTrace();
        return trace != null && trace.isNotNull() && trace.getTypeOfHit().equals(RayTraceResult_type.block());
    }

    private boolean lookingAtBot() {
        RayTraceResult trace = RotationManager.INSTANCE.getExtendedReachRayTrace();
        if (trace == null || trace.isNull() || !trace.getTypeOfHit().equals(RayTraceResult_type.entity())) {
            return false;
        }
        return Vape.INSTANCE.getClientSettings().isBot(trace.getEntity());
    }

    private boolean isAttackPacket(Packet packet) {
        if (!UseEntityPacketBridge.isUseEntityPacket(packet)) {
            return false;
        }
        return new UseEntityPacketBridge(packet).isAttack();
    }

    private boolean isBlockUsePacket(Packet packet) {
        return packet.isInstance(MappedClasses.YB);
    }

    private boolean isSwordBlockUsePacket(Packet packet) {
        if (!this.isBlockUsePacket(packet)) {
            return false;
        }
        CPacketPlayerBlockPlacement placement = new CPacketPlayerBlockPlacement(packet);
        if (placement.getPlacedBlockDirection() != 255) {
            return false;
        }
        ItemStack stack = placement.getItemStack();
        return stack.isNotNull() && ItemStackScoreUtil.h(stack.getItem());
    }

    private boolean isNonSwordBlockUsePacket(Packet packet) {
        if (!this.isBlockUsePacket(packet)) {
            return false;
        }
        CPacketPlayerBlockPlacement placement = new CPacketPlayerBlockPlacement(packet);
        ItemStack stack = placement.getItemStack();
        boolean sword = stack.isNotNull() && ItemStackScoreUtil.h(stack.getItem());
        return !sword;
    }

    private boolean rollLag() {
        double chance = this.lagChance.getValue();
        if (chance <= this.lagChance.getMinimum()) {
            return false;
        }
        this.lagAccumulator += (int)chance;
        if (this.lagAccumulator >= 100) {
            this.lagAccumulator -= 100;
            return true;
        }
        return false;
    }

    private void stopLag() {
        this.flushLag = false;
        this.lagging = false;
        this.lagUntil = 0L;
        for (EventPacketSend event : this.queuedPackets) {
            this.dispatchGuard.o(event);
        }
        this.queuedPackets.clear();
    }
}
