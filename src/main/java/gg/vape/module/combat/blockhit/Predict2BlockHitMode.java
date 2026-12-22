package gg.vape.module.combat.blockhit;

import gg.vape.Vape;
import gg.vape.combat.AttackPacketTimingTracker;
import gg.vape.config.ClientSettings;
import gg.vape.event.EventHandler;
import gg.vape.event.EventPriority;
import gg.vape.event.impl.EventPacketReceive;
import gg.vape.event.impl.EventPacketSend;
import gg.vape.event.impl.EventPostTick;
import gg.vape.event.impl.EventPreTick;
import gg.vape.event.impl.EventTickBase;
import gg.vape.mapping.MappedClasses;
import gg.vape.module.Mod;
import gg.vape.module.combat.BlockHit;
import gg.vape.module.combat.LeftClicker;
import gg.vape.module.combat.SilentAura;
import gg.vape.unmap.ModeOption;
import gg.vape.utils.RotationUtil;
import gg.vape.utils.network.PacketDispatchGuard;
import gg.vape.value.BooleanValue;
import gg.vape.value.ModeValue;
import gg.vape.value.NumberValue;
import gg.vape.wrapper.impl.EntityLivingBase;
import gg.vape.wrapper.impl.EntityPlayerSP;
import gg.vape.wrapper.impl.Minecraft;
import gg.vape.wrapper.impl.Packet;
import gg.vape.wrapper.impl.SPacketEntityStatus;
import java.util.LinkedList;
import java.util.Queue;
import java.util.Random;

/**
 * Port of Expo BlockHit's PREDICT mode.
 * An incoming S19 entity status (hurt) packet for the local player anchors the
 * vanilla 10-tick hurt-resistance window; the mode waits hurt-resist minus an
 * early/random offset, then holds block for a fixed number of ticks with an
 * optional latency compensation. Optionally queues outgoing packets for a
 * short time after releasing block.
 */
public class Predict2BlockHitMode
extends BlockHitMode {
    private static final long TICK_MILLIS = 50L;
    private static final int ENTITY_STATUS_HURT = 2;
    private static final Random RANDOM = new Random();

    private final NumberValue range;
    private final NumberValue fov;
    private final NumberValue predictHurtResistTicks;
    private final NumberValue predictEarlyTicks;
    private final NumberValue predictBlockTicks;
    private final NumberValue predictRandomEarlyTicks;
    private final NumberValue predictMaxPingCompTicks;
    private final ModeOption lagModeNone = new ModeOption("None");
    private final ModeOption lagModePost = new ModeOption("Post");
    private final ModeOption lagModePre = new ModeOption("Pre");
    private final ModeValue lagAfterBlockMode;
    private final NumberValue lagAfterBlockTime;
    private final BooleanValue requireLeftClick;
    private final BooleanValue requireRightClick;
    private final BooleanValue onlyAutoClicker;
    private final BooleanValue targetPlayers;
    private final BooleanValue targetMobs;
    private final BooleanValue targetAnimals;
    private final BooleanValue targetBosses;
    private final BooleanValue targetFriends;
    private final BooleanValue targetEnemies;
    private final BooleanValue targetTeammates;
    private final BooleanValue targetBots;

    private final Queue<EventPacketSend> queuedPackets = new LinkedList<EventPacketSend>();
    private final PacketDispatchGuard dispatchGuard = PacketDispatchGuard.b;

    private boolean blocking;
    private boolean blockingPhase;
    private boolean pendingBlock;
    private int pendingWaitTicks;
    private int remainingBlockTicks;
    private boolean lagging;
    private long lagMillisRemaining;

    public Predict2BlockHitMode(Mod parent, String name) {
        super(parent, name);
        this.getSelectionValue().setDescription("A new blockhit mode from expo.");
        this.range = NumberValue.create(this, "Range", "#.#", "", 0.0, 6.0, 10.0, 0.1,
                "Maximum distance to look for a target");
        this.fov = NumberValue.create(this, "FOV", "#", "°", 0.0, 180.0, 360.0, 1.0,
                "Maximum field of view angle to look for a target");
        this.predictHurtResistTicks = NumberValue.create(this, "Predict hurt resist ticks", "#", "ticks", 1.0, 10.0, 20.0, 1.0,
                "Ticks of the hurt-resistance window to wait from");
        this.predictEarlyTicks = NumberValue.create(this, "Predict early ticks", "#", "ticks", 0.0, 3.0, 8.0, 1.0,
                "Ticks to start blocking before the predicted hit");
        this.predictBlockTicks = NumberValue.create(this, "Predict block ticks", "#", "ticks", 1.0, 5.0, 12.0, 1.0,
                "Ticks to hold block when prediction triggers");
        this.predictRandomEarlyTicks = NumberValue.create(this, "Predict random early ticks", "#", "ticks", 0.0, 1.0, 4.0, 1.0,
                "Random extra early ticks added to the prediction delay");
        this.predictMaxPingCompTicks = NumberValue.create(this, "Predict max ping comp ticks", "#", "ticks", 0.0, 4.0, 8.0, 1.0,
                "Maximum ping compensation ticks added to block hold");
        this.lagAfterBlockMode = ModeValue.create(this, "Lag after block mode",
                "Queue outgoing packets after a block ends\nNone: disabled\nPost: flush after player update\nPre: flush before player update",
                this.lagModeNone, this.lagModeNone, this.lagModePost, this.lagModePre);
        this.lagAfterBlockTime = NumberValue.create(this, "Lag after block time", "#", "ms", 0.0, 100.0, 1000.0, 1.0,
                "Time to queue outgoing packets after releasing block");
        this.requireLeftClick = BooleanValue.create(this, "Require left click", true,
                "Only block while the attack button is held");
        this.requireRightClick = BooleanValue.create(this, "Require right click", false,
                "Only block while the use item button is held");
        this.onlyAutoClicker = BooleanValue.create(this, "Only AutoClicker", true,
                "Only block while an auto clicker module is enabled");
        this.targetPlayers = BooleanValue.create(this, "Players", true, "Target regular players");
        this.targetMobs = BooleanValue.create(this, "Mobs", false, "Target hostile mobs");
        this.targetAnimals = BooleanValue.create(this, "Animals", false, "Target passive animals");
        this.targetBosses = BooleanValue.create(this, "Bosses", false, "Target bosses");
        this.targetFriends = BooleanValue.create(this, "Friends", false, "Target friends");
        this.targetEnemies = BooleanValue.create(this, "Enemies", true, "Target players marked as enemies");
        this.targetTeammates = BooleanValue.create(this, "Teammates", false, "Target teammates");
        this.targetBots = BooleanValue.create(this, "Bots", false, "Target detected bots");
        this.addValue(this.range, this.fov,
                this.predictHurtResistTicks, this.predictEarlyTicks, this.predictBlockTicks,
                this.predictRandomEarlyTicks, this.predictMaxPingCompTicks,
                this.lagAfterBlockMode, this.lagAfterBlockTime,
                this.requireLeftClick, this.requireRightClick, this.onlyAutoClicker,
                this.targetPlayers, this.targetMobs, this.targetAnimals, this.targetBosses,
                this.targetFriends, this.targetEnemies, this.targetTeammates, this.targetBots);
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

    @EventHandler
    public void onTick(EventPreTick event) {
        if (Minecraft.thePlayer().isNull() || Minecraft.theWorld().isNull()) {
            this.resetState(true);
            return;
        }
        if (this.lagging) {
            this.lagMillisRemaining -= TICK_MILLIS;
            if (this.lagAfterBlockMode.getValue() == this.lagModePre && this.lagMillisRemaining <= 0L) {
                this.flushLag();
            }
        }
        if (!this.canOperate()) {
            this.resetState(true);
            return;
        }
        boolean wasBlocking = this.blocking;
        if (this.blockingPhase) {
            this.setBlocking(true);
            --this.remainingBlockTicks;
            if (this.remainingBlockTicks <= 0) {
                this.blockingPhase = false;
                this.remainingBlockTicks = 0;
            }
        } else {
            this.setBlocking(false);
            if (this.pendingBlock) {
                if (this.pendingWaitTicks > 0) {
                    --this.pendingWaitTicks;
                }
                if (this.pendingWaitTicks <= 0) {
                    this.pendingBlock = false;
                    this.blockingPhase = true;
                    this.remainingBlockTicks = this.getBlockHoldTicks();
                    this.pendingWaitTicks = 0;
                    this.setBlocking(true);
                }
            }
        }
        if (wasBlocking && !this.blocking && !this.lagging && this.lagAfterBlockMode.getValue() != this.lagModeNone) {
            this.lagging = true;
            this.lagMillisRemaining = Math.round(this.lagAfterBlockTime.getValue());
        }
    }

    @EventHandler
    public void onPostTick(EventPostTick event) {
        if (this.lagging && this.lagAfterBlockMode.getValue() == this.lagModePost && this.lagMillisRemaining <= 0L) {
            this.flushLag();
        }
    }

    @EventHandler
    public void onPacketReceive(EventPacketReceive event) {
        Packet packet = event.getPacket();
        if (!packet.isInstance(MappedClasses.lU) || Minecraft.thePlayer().isNull() || Minecraft.theWorld().isNull()) {
            return;
        }
        SPacketEntityStatus status = new SPacketEntityStatus(packet);
        if (status.getLogicOpcode() != ENTITY_STATUS_HURT || status.getEntityId() != Minecraft.thePlayer().S()) {
            return;
        }
        this.blockingPhase = false;
        this.remainingBlockTicks = 0;
        this.pendingWaitTicks = this.getInitialWaitTicks();
        this.pendingBlock = true;
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void onPacketSend(EventPacketSend event) {
        if (!this.lagging || event.isCanceled() || event.wasModified()) {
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
        this.queuedPackets.add(event);
        event.setCancelled(true);
    }

    @Override
    public void onDisable() {
        this.resetState(true);
    }

    private int getInitialWaitTicks() {
        int hurtResist = (int)Math.round(this.predictHurtResistTicks.getValue());
        int early = (int)Math.round(this.predictEarlyTicks.getValue());
        int randomMax = (int)Math.round(this.predictRandomEarlyTicks.getValue());
        int random = randomMax > 0 ? Math.round(RANDOM.nextFloat() * (float)randomMax) : 0;
        return Math.max(0, hurtResist - early - random);
    }

    private int getBlockHoldTicks() {
        int blockTicks = (int)Math.round(this.predictBlockTicks.getValue());
        return Math.max(1, blockTicks + this.getPingCompensationTicks());
    }

    private int getPingCompensationTicks() {
        long delay = AttackPacketTimingTracker.INSTANCE.getAverageHitDelay();
        if (delay <= 0L) {
            return 0;
        }
        int ticks = (int)Math.ceil(delay / (double)TICK_MILLIS);
        int maxComp = (int)Math.round(this.predictMaxPingCompTicks.getValue());
        return Math.max(0, Math.min(ticks, maxComp));
    }

    private boolean isAutoClickerActive() {
        LeftClicker leftClicker = Vape.INSTANCE.getModManager().getMod(LeftClicker.class);
        if (leftClicker != null && leftClicker.isEnabled()) {
            return true;
        }
        SilentAura silentAura = Vape.INSTANCE.getModManager().getMod(SilentAura.class);
        return silentAura != null && silentAura.isEnabled();
    }

    private boolean canOperate() {
        if (!this.parent().isHoldingSword()) {
            return false;
        }
        if (this.requireLeftClick.getEffectiveValue().booleanValue() && !ClientSettings.isAttackButtonDown()) {
            return false;
        }
        if (this.requireRightClick.getEffectiveValue().booleanValue() && !ClientSettings.isUseItemButtonDown()) {
            return false;
        }
        if (this.onlyAutoClicker.getEffectiveValue().booleanValue() && !this.isAutoClickerActive()) {
            return false;
        }
        return this.hasValidTarget();
    }

    private boolean hasValidTarget() {
        if (Minecraft.theWorld().isNull()) {
            return false;
        }
        EntityPlayerSP player = Minecraft.thePlayer();
        double maxRange = this.range.getValue();
        double maxFov = this.fov.getValue();
        for (Object raw : Minecraft.theWorld().z()) {
            if (!MappedClasses.zm.isInstance(raw)) {
                continue;
            }
            EntityLivingBase target = new EntityLivingBase(raw);
            if (target.equals(player) || target.M$src$Z$ff28xj() || target.w$src$F$15l9epb() <= 0.0f) {
                continue;
            }
            if ((double)target.getDistanceToEntity(player) > maxRange) {
                continue;
            }
            if ((double)RotationUtil.a(player, target) > maxFov) {
                continue;
            }
            if (this.matchesTargetFilter(target)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesTargetFilter(EntityLivingBase target) {
        if (target.isInstance(MappedClasses.lG)) {
            if (Vape.INSTANCE.getFriendManager().isFriend(target)) {
                return this.targetFriends.getEffectiveValue();
            }
            if (Vape.INSTANCE.getClientSettings().isTeammate(Minecraft.thePlayer(), target)) {
                return this.targetTeammates.getEffectiveValue();
            }
            if (Vape.INSTANCE.getClientSettings().isBot(target)) {
                return this.targetBots.getEffectiveValue();
            }
            if (Vape.INSTANCE.getEnemyManager().isEnemy(target)) {
                return this.targetEnemies.getEffectiveValue();
            }
            return this.targetPlayers.getEffectiveValue();
        }
        if (this.isBoss(target)) {
            return this.targetBosses.getEffectiveValue();
        }
        if (this.isAnimal(target)) {
            return this.targetAnimals.getEffectiveValue();
        }
        if (this.isMob(target)) {
            return this.targetMobs.getEffectiveValue();
        }
        return false;
    }

    private boolean isBoss(EntityLivingBase target) {
        return target.isInstance(MappedClasses.Z8);
    }

    private boolean isAnimal(EntityLivingBase target) {
        return target.isInstance(MappedClasses.ZP) || target.isInstance(MappedClasses.zS);
    }

    private boolean isMob(EntityLivingBase target) {
        return target.isInstance(MappedClasses.Fr)
                || target.isInstance(MappedClasses.Y3)
                || target.isInstance(MappedClasses.Zo)
                || target.isInstance(MappedClasses.ur)
                || target.isInstance(MappedClasses.Z_);
    }

    private void resetState(boolean releaseKey) {
        this.blockingPhase = false;
        this.pendingBlock = false;
        this.pendingWaitTicks = 0;
        this.remainingBlockTicks = 0;
        if (releaseKey) {
            this.setBlocking(false);
            this.flushLag();
        }
    }

    private void setBlocking(boolean blocking) {
        if (this.blocking == blocking) {
            return;
        }
        this.blocking = blocking;
        Minecraft.gameSettings().b$src$Lgg_vape_wrapper_impl_KeyBinding_$1yi3362().setPressed(blocking);
    }

    private void flushLag() {
        this.lagging = false;
        this.lagMillisRemaining = 0L;
        this.flushQueuedPackets();
    }

    private void flushQueuedPackets() {
        for (EventPacketSend event : this.queuedPackets) {
            this.dispatchGuard.o(event);
        }
        this.queuedPackets.clear();
    }
}
