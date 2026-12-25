package gg.vape.module.blatant;

import gg.vape.Vape;
import gg.vape.event.EventHandler;
import gg.vape.event.EventPriority;
import gg.vape.event.impl.EventPostRenderWorldPass;
import gg.vape.event.impl.EventPreRenderWorldPass;
import gg.vape.event.impl.EventPreTick;
import gg.vape.event.impl.EventRightClickMouse;
import gg.vape.event.impl.EventSetSprinting;
import gg.vape.module.Category;
import gg.vape.module.Mod;
import gg.vape.module.blatant.autoanchor.AnchorBlockHitTarget;
import gg.vape.module.blatant.autoanchor.AnchorMacroState;
import gg.vape.module.blatant.autoanchor.AnchorObstructionPlacementCandidate;
import gg.vape.module.control.SharedModuleControlClaims;
import gg.vape.module.utility.clutch.ClutchPlacementPathUtils;
import gg.vape.module.utility.inventory.cleaner.DescribedOption;
import gg.vape.notification.NotificationText;
import gg.vape.notification.NotificationType;
import gg.vape.rotation.AdaptiveRotationController;
import gg.vape.rotation.FixedRotationController;
import gg.vape.rotation.PointRotationController;
import gg.vape.rotation.RotationAngles;
import gg.vape.rotation.RotationControlClaim;
import gg.vape.rotation.RotationManager;
import gg.vape.unmap.ItemLimitData;
import gg.vape.unmap.ModeOption;
import gg.vape.unmap.ModeSelection;
import gg.vape.utils.BlockUtil;
import gg.vape.utils.MathUtil;
import gg.vape.utils.RayTraceUtil;
import gg.vape.utils.RotationVectorMath;
import gg.vape.utils.TimerUtil;
import gg.vape.utils.datas.BlockData;
import gg.vape.value.BooleanValue;
import gg.vape.value.LimitValue;
import gg.vape.value.ModeValue;
import gg.vape.value.NumberValue;
import gg.vape.value.RandomValue;
import gg.vape.wrapper.impl.AxisAlignedBB;
import gg.vape.wrapper.impl.Block;
import gg.vape.wrapper.impl.BlockPos;
import gg.vape.wrapper.impl.BlockRayTraceResult;
import gg.vape.wrapper.impl.C06PacketPlayerPositionLook;
import gg.vape.wrapper.impl.CPacketAnimation;
import gg.vape.wrapper.impl.CPacketHeldItemChange;
import gg.vape.wrapper.impl.Entity;
import gg.vape.wrapper.impl.EntityPlayerSP;
import gg.vape.wrapper.impl.EnumFacing;
import gg.vape.wrapper.impl.EnumHand;
import gg.vape.wrapper.impl.InventoryPlayer;
import gg.vape.wrapper.impl.Item;
import gg.vape.wrapper.impl.ItemStack;
import gg.vape.wrapper.impl.KeyBinding;
import gg.vape.wrapper.impl.Minecraft;
import gg.vape.wrapper.impl.RayTraceResult;
import gg.vape.wrapper.impl.Vec3;
import gg.vape.wrapper.impl.Vec3i;
import gg.vape.wrapper.impl.World;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public class AutoAnchor
extends Mod {
    private enum PacketPhase {
        IDLE,
        FIND_ITEMS,
        PLACE_SHIELD,
        WAIT_SHIELD,
        PLACE_ANCHOR,
        WAIT_ANCHOR,
        CHARGE_ANCHOR,
        DETONATE_ANCHOR,
        WAIT_DETONATE
    }

    private static final class DescribedModeOption
    extends ModeOption
    implements DescribedOption {
        private final String description;

        private DescribedModeOption(String name, String description) {
            super(name);
            this.description = description;
        }

        @Override
        public String getDescription() {
            return this.description;
        }
    }

    private final DescribedModeOption legitAction = new DescribedModeOption("Legit", "A safe mode,can let you bypass anticheat.");
    private final DescribedModeOption packetAction = new DescribedModeOption("Packet", "\u00a7cBlatant\u00a7r:this mode isn't safe,it can cause you to get banned！");
    private final ModeValue actionMode;
    private final NumberValue packetTimeout;
    private final NumberValue packetRetries;
    private final BooleanValue packetSwing;
    private final BooleanValue packetSilentAim;
    private final NumberValue packetSmooth;
    private final BooleanValue moveFix;
    private boolean moveFixActive;
    private boolean moveFixWasSprinting;
    private boolean packetViewActive;
    private boolean packetViewSilent;
    private boolean packetReturnActive;
    private int packetSequenceTicks;
    private int packetSequenceLimit;
    private float packetYaw;
    private float packetPitch;
    private boolean renderRotationActive;
    private float savedRenderYaw;
    private float savedRenderPrevYaw;
    private float savedRenderPitch;
    private float savedRenderPrevPitch;
    private float savedRenderBodyYaw;
    private float savedRenderPrevBodyYaw;
    private int pendingUseSlot = -1;
    private boolean pendingUseHeld;
    private double pendingUseX;
    private double pendingUseY;
    private double pendingUseZ;
    private PacketPhase packetPhase = PacketPhase.IDLE;
    private int packetWaitTicks;
    private int packetAttempts;
    private final BooleanValue explosionItemWhitelist;
    private final BooleanValue safeAnchor;
    private BlockPos anchorPos;
    private boolean anchorPlaced;
    private final NumberValue aimSpeed;
    private int chargeRetries;
    private AnchorMacroState state;
    private final BooleanValue aimAssist;
    private EnumFacing hitFacing;
    private final RotationControlClaim rotationClaim = SharedModuleControlClaims.rotation;
    private BlockData shieldBlock;
    private int glowstoneSlot = -1;
    private static final int MAX_ANCHOR_FACE_RETRIES;
    private static final int SHIELD_MAX_TICKS;
    private final ModeOption onBindMode = new ModeOption("On bind");
    private final BooleanValue silentAim;
    private final TimerUtil timer;
    private int anchorSlot = -1;
    private static final int MAX_CHARGE_RETRIES;
    private int shieldChargeRetries;
    private int retries;
    private final RandomValue delay;
    private BlockPos baseBlockPos;
    private final ModeValue mode;
    private boolean doubleAnchorDone;
    private int shieldStep;
    private static final int MAX_PLACE_RETRIES;
    private final ModeOption onPlaceMode = new ModeOption("On place");
    private int waitRetries;
    private EnumFacing shieldFacing;
    private boolean shieldStarted;
    private boolean shieldPlaced;
    private final BooleanValue doubleAnchor;
    private FixedRotationController rotationController;
    private BlockPos shieldSupportPos;
    private int explosionSlot = -1;
    private int prevSlot = -1;
    private final LimitValue explosionItem;
    private long actionDelay;
    private static final int MAX_DETONATE_RETRIES;
    private static final double PACKET_PLACE_MIN_DISTANCE = 2.0;

    private float computeVisibilityRatio(Vec3 viewOrigin, BlockData obstruction,
                                         EntityPlayerSP player) {
        AxisAlignedBB playerBounds = player.R$src$Lgg_vape_wrapper_impl_AxisAlignedBB_$r19dfl();
        AxisAlignedBB obstructionBounds = AxisAlignedBB.create(
                obstruction.D(), obstruction.B(), obstruction.G(),
                (double)obstruction.D() + 1.0, (double)obstruction.B() + 1.0,
                (double)obstruction.G() + 1.0);
        double minX = playerBounds.getMinX();
        double minY = playerBounds.getMinY();
        double minZ = playerBounds.getMinZ();
        double maxX = playerBounds.getMaxX();
        double maxY = playerBounds.getMaxY();
        double maxZ = playerBounds.getMaxZ();
        double xStep = 1.0 / ((maxX - minX) * 2.0 + 1.0);
        double yStep = 1.0 / ((maxY - minY) * 2.0 + 1.0);
        double zStep = 1.0 / ((maxZ - minZ) * 2.0 + 1.0);
        if (xStep < 0.0 || yStep < 0.0 || zStep < 0.0) {
            return 0.0f;
        }
        double xOffset = (1.0 - Math.floor(1.0 / xStep) * xStep) / 2.0;
        double zOffset = (1.0 - Math.floor(1.0 / zStep) * zStep) / 2.0;
        int obstructedSamples = 0;
        int totalSamples = 0;
        for (double xFraction = 0.0; xFraction <= 1.0; xFraction += xStep) {
            for (double yFraction = 0.0; yFraction <= 1.0; yFraction += yStep) {
                for (double zFraction = 0.0; zFraction <= 1.0; zFraction += zStep) {
                    double sampleX = minX + (maxX - minX) * xFraction + xOffset;
                    double sampleY = minY + (maxY - minY) * yFraction;
                    double sampleZ = minZ + (maxZ - minZ) * zFraction + zOffset;
                    Vec3 samplePoint = Vec3.create(sampleX, sampleY, sampleZ);
                    RayTraceResult intercept = obstructionBounds.calculateIntercept(viewOrigin, samplePoint);
                    if (intercept != null && intercept.isNotNull()) {
                        ++obstructedSamples;
                    }
                    ++totalSamples;
                }
            }
        }
        return totalSamples > 0 ? (float)obstructedSamples / (float)totalSamples : 0.0f;
    }


    private Vec3 centerOf(BlockPos blockPos) {
        return Vec3.create((double)blockPos.getX() + 0.5, (double)blockPos.getY() + 0.5, (double)blockPos.getZ() + 0.5);
    }

    private boolean hasSlotItem(InventoryPlayer inventory, int slot, String nameFragment) {
        if (inventory == null || inventory.isNull() || slot < 0) {
            return false;
        }
        ItemStack stack = inventory.c(slot);
        if (stack.isNull() || stack.t() <= 0) {
            return false;
        }
        Item item = stack.getItem();
        if (item.isNull()) {
            return false;
        }
        String itemName = item.A();
        return itemName != null && itemName.toLowerCase().contains(nameFragment);
    }

    private boolean isBlockPlacementValid(EntityPlayerSP player, BlockPos supportPos,
                                          EnumFacing facing, BlockPos targetPos) {
        if (player == null || player.isNull() || supportPos == null || facing == null || targetPos == null) {
            return false;
        }
        World world = player.getWorld();
        if (world.isNull()) {
            return false;
        }
        Block support = world.getBlockByPos(supportPos.getX(), supportPos.getY(), supportPos.getZ());
        if (support.isNull() || BlockUtil.u(support)) {
            return false;
        }
        if (this.anchorPos != null && !this.anchorPos.isNull() && supportPos.equals(this.anchorPos)) {
            return false;
        }
        Block target = world.getBlockByPos(targetPos.getX(), targetPos.getY(), targetPos.getZ());
        if (target.isNull() || !BlockUtil.u(target)) {
            return false;
        }
        Vec3 eyePosition = Vec3.create(player.z(), player.N() + (double)player.X(), player.h());
        Vec3 clickPoint = this.faceCenter(supportPos, facing);
        double reach = (double)Minecraft.playerController().N() + 1.0;
        if (eyePosition.distanceTo(clickPoint) > reach) {
            return false;
        }
        AxisAlignedBB targetBounds = AxisAlignedBB.create(
                targetPos.getX(), targetPos.getY(), targetPos.getZ(),
                (double)targetPos.getX() + 1.0, (double)targetPos.getY() + 1.0,
                (double)targetPos.getZ() + 1.0);
        AxisAlignedBB playerBounds = player.R$src$Lgg_vape_wrapper_impl_AxisAlignedBB_$r19dfl();
        if (playerBounds != null && playerBounds.isNotNull() && targetBounds.intersects(playerBounds)) {
            return false;
        }
        try {
            for (Object entityObject : new ArrayList<Object>(world.z())) {
                Entity entity = new Entity(entityObject);
                if (entity.isNull() || entity.S() == player.S()) {
                    continue;
                }
                AxisAlignedBB entityBounds = entity.R$src$Lgg_vape_wrapper_impl_AxisAlignedBB_$r19dfl();
                if (entityBounds != null && entityBounds.isNotNull()
                        && targetBounds.intersects(entityBounds)) {
                    return false;
                }
            }
        } catch (Throwable throwable) {
            // 实体列表不可用时跳过额外碰撞检查
        }
        return true;
    }

    public AutoAnchor() {
        super("AutoAnchor", -8109323, Category.UTILITY, "Places, charges, and detonates a respawn anchor");
        this.mode = ModeValue.create((Object)this, "Mode", "On bind - places, charges, and detonates on keybind press\nOn place - automatically charges and detonates after you place an anchor", (ModeSelection)this.onBindMode, this.onBindMode, this.onPlaceMode);
        this.actionMode = ModeValue.create((Object)this, "Action mode",
                "Legit: A safe mode,can let you bypass anticheat.\nPacket: \u00a7cBlatant\u00a7r:this mode isn't safe,it can cause you to get banned！",
                this.legitAction, this.legitAction, this.packetAction);
        this.packetTimeout = NumberValue.create(this, "Packet timeout", "#", "ticks", 1.0, 15.0, 40.0, 1.0,
                "Ticks to wait for the client world to confirm each packet action before retrying");
        this.packetRetries = NumberValue.create(this, "Packet attempts", "#", "", 1.0, 2.0, 10.0, 1.0,
                "Maximum packet attempts per action in Packet mode");
        this.packetSwing = BooleanValue.create(this, "Swing packet", true,
                "Sends an arm swing packet after every packet action");
        this.packetSilentAim = BooleanValue.createFull(this, "packet-silent-aim", "Silent aim", true,
                "Rotates only the packets sent to the server, your camera stays where you look");
        this.packetSmooth = NumberValue.create(this, "Smooth", "#", "%", 0.0, 35.0, 100.0, 1.0,
                "Smoothness of the forced packet rotation\n0% = instant turn, higher = slower and smoother");
        this.moveFix = BooleanValue.create(this, "Move-fix", false,
                "Temporarily disables sprinting while AutoAnchor is running\nRestores sprinting after the sequence finishes");
        this.doubleAnchor = BooleanValue.create(this, "Double anchor", false, "Places a second anchor on detonation, then charges it\nWill require lower delay to work reliably");
        this.safeAnchor = BooleanValue.create(this, "Safe anchor", false, "Places a glowstone block between you and the anchor before charging\nto reduce explosion damage by providing block cover");
        this.explosionItemWhitelist = BooleanValue.create(this, "Explosion item whitelist", false, "Swaps to the first whitelisted hotbar item before exploding\ninstead of swapping back to the anchor");
        this.explosionItem = LimitValue.create(this, "autoanchor-explosionitemwhitelist", "Explosion item", LimitValue.ALLOW_LIST_COLOR, new ItemLimitData("totem of undying"));
        this.aimAssist = BooleanValue.create(this, "Aim assist", true, "Holds center of the anchor target");
        this.silentAim = BooleanValue.create(this, "Silent aim", true, "Uses Silent Aim system");
        this.aimSpeed = NumberValue.create(this, "Aim speed", "#.#", "", 1.0, 12.0, 15.0, 0.1, "Speed of aim when placing/charging anchors");
        this.delay = RandomValue.createWithDescription(this, "Delay", "#", "ms", 0.0, 80.0, 150.0, 500.0, 1.0, "Delay between each action");
        this.timer = new TimerUtil();
        this.state = AnchorMacroState.FINDING_ITEMS;
        this.addValue(this.mode, this.actionMode, this.packetTimeout, this.packetRetries, this.packetSwing,
                this.packetSilentAim, this.packetSmooth, this.moveFix,
                this.doubleAnchor, this.safeAnchor, this.explosionItemWhitelist, this.explosionItem,
                this.aimAssist, this.silentAim, this.aimSpeed, this.delay);
        this.explosionItemWhitelist.addDependentValues(this.explosionItem);
        this.aimAssist.addDependentValues(this.silentAim, this.aimSpeed);
        this.actionMode.addModeDependentValues(this.legitAction, this.aimAssist, this.silentAim, this.aimSpeed);
        this.actionMode.addModeDependentValues(this.packetAction, this.packetTimeout, this.packetRetries,
                this.packetSwing, this.packetSilentAim, this.packetSmooth);
        this.rotationClaim.setPriority(this, 8);
    }

    static {
        SHIELD_MAX_TICKS = 20;
        MAX_CHARGE_RETRIES = 4;
        MAX_ANCHOR_FACE_RETRIES = 4;
        MAX_PLACE_RETRIES = 4;
        MAX_DETONATE_RETRIES = 4;
    }

    private boolean hasRotationClaim() {
        return this.rotationClaim.isOwnedBy(this) || this.rotationClaim.acquire(this, this.silentAim.getEffectiveValue());
    }

    private boolean isShieldBlockClear() {
        if (this.shieldBlock == null) {
            return false;
        }
        Block block = Minecraft.thePlayer().getWorld().getBlockByPos(this.shieldBlock.D(), this.shieldBlock.B(), this.shieldBlock.G());
        return block.isNotNull() && !BlockUtil.u(block);
    }

    private Vec3 computeAnchorAimPoint(EntityPlayerSP entityPlayerSP) {
        if (this.anchorPos == null || this.anchorPos.isNull()) {
            return this.computeBaseAimPoint();
        }
        Vec3 aimPoint = this.findBestAnchorFace(entityPlayerSP, this.shieldBlock);
        if (aimPoint != null) {
            return aimPoint;
        }
        return this.centerOf(this.anchorPos);
    }

    private void finishSequence() {
        this.stopMoveFix(Minecraft.thePlayer());
        this.releaseRotation();
        this.restorePrevSlot();
        if (this.onPlaceMode.isSelected()) {
            this.resetState();
            this.state = AnchorMacroState.IDLE;
        } else {
            this.setEnabled(false, true);
        }
    }

    private BlockPos findRespawnAnchor() {
        RayTraceResult rayTraceResult = RotationManager.INSTANCE.getNormalReachRayTrace();
        if (rayTraceResult.isNull() || !rayTraceResult.isBlockHit()) {
            return null;
        }
        BlockPos blockPos = rayTraceResult.getBlockPos();
        if (blockPos == null || blockPos.isNull()) {
            return null;
        }
        Block block = rayTraceResult.Z$src$Lgg_vape_wrapper_impl_Block_$6x2c9a();
        if (block.isNull()) {
            return null;
        }
        String blockName = block.U();
        if (blockName == null || !blockName.toLowerCase().contains("respawn_anchor")) {
            return null;
        }
        return blockPos;
    }

    private boolean isLookingAtAnchor() {
        RayTraceResult rayTraceResult = RotationManager.INSTANCE.getNormalReachRayTrace();
        if (rayTraceResult.isNull() || !rayTraceResult.isBlockHit() || this.baseBlockPos == null || this.hitFacing == null) {
            return false;
        }
        BlockPos blockPos = rayTraceResult.getBlockPos();
        if (blockPos == null || blockPos.isNull()) {
            return false;
        }
        if (blockPos.equals(this.baseBlockPos)) {
            return true;
        }
        return this.anchorPos != null && blockPos.equals(this.anchorPos);
    }

    private Vec3 computeBaseAimPoint() {
        if (this.baseBlockPos != null && this.hitFacing != null) {
            return this.faceCenter(this.baseBlockPos, this.hitFacing);
        }
        return this.topCenterOf(this.baseBlockPos);
    }

    private void restorePrevSlot() {
        if (this.prevSlot == -1) {
            return;
        }
        EntityPlayerSP entityPlayerSP = Minecraft.thePlayer();
        if (entityPlayerSP.isNotNull() && entityPlayerSP.V$src$Lgg_vape_wrapper_impl_InventoryPlayer_$erqak6().isNotNull()) {
            entityPlayerSP.V$src$Lgg_vape_wrapper_impl_InventoryPlayer_$erqak6().g(this.prevSlot);
        }
        if (this.isPacketAction() && entityPlayerSP.isNotNull() && entityPlayerSP.sendQueue().isNotNull()) {
            entityPlayerSP.sendQueue().addToSendQueue(CPacketHeldItemChange.create(this.prevSlot));
        }
        this.prevSlot = -1;
    }

    private void releaseRotation() {
        if (this.rotationController != null) {
            RotationManager.INSTANCE.releaseController(this.rotationController);
            this.rotationController = null;
        }
        this.rotationClaim.release(this);
    }

    @Override
    public void onEnable() {
        this.resetState();
        this.resetPacketState();
        if (this.onPlaceMode.isSelected()) {
            this.state = AnchorMacroState.IDLE;
        } else if (this.isPacketAction()) {
            this.packetPhase = PacketPhase.FIND_ITEMS;
        }
    }

    private boolean isMacroRunning() {
        return this.isPacketAction() ? this.packetPhase != PacketPhase.IDLE : this.state != AnchorMacroState.IDLE;
    }

    private void updateMoveFix(EntityPlayerSP player) {
        boolean shouldSuppress = this.moveFix.getEffectiveValue().booleanValue() && this.isMacroRunning();
        if (shouldSuppress) {
            if (!this.moveFixActive) {
                this.moveFixActive = true;
                this.moveFixWasSprinting = player.B$src$Z$f90iek();
            }
            if (player.B$src$Z$f90iek()) {
                player.R(false);
            }
            return;
        }
        if (this.moveFixActive) {
            this.stopMoveFix(player);
        }
    }

    private void stopMoveFix(EntityPlayerSP player) {
        if (!this.moveFixActive) {
            return;
        }
        this.moveFixActive = false;
        if (this.moveFixWasSprinting && player != null && !player.isNull() && !player.B$src$Z$f90iek()) {
            player.R(true);
        }
        this.moveFixWasSprinting = false;
    }

    @EventHandler
    public void onSetSprinting(EventSetSprinting eventSetSprinting) {
        if (!this.moveFixActive || !this.moveFix.getEffectiveValue().booleanValue()
                || !eventSetSprinting.isNewStateSprinting()) {
            return;
        }
        EntityPlayerSP player = Minecraft.thePlayer();
        if (player.isNull() || eventSetSprinting.getEntity().isNull()) {
            return;
        }
        if (eventSetSprinting.getEntity().S() == player.S()) {
            eventSetSprinting.setCancelled(true);
        }
    }

    private boolean isRotationDone() {
        return this.rotationController == null || this.rotationController.isComplete();
    }

    private AnchorBlockHitTarget findAnchorPlacementNearby(EntityPlayerSP player) {
        World world = player.getWorld();
        if (world.isNull()) {
            return null;
        }
        Vec3 eyePosition = Vec3.create(player.z(), player.N() + (double)player.X(), player.h());
        int baseX = (int)Math.floor(player.z());
        int baseY = (int)Math.floor(player.N());
        int baseZ = (int)Math.floor(player.h());
        double reach = (double)Minecraft.playerController().N();
        float currentYaw = this.packetViewActive ? this.packetYaw : player.J();
        String[][] facePairs = new String[][]{
                {"up", "down"}, {"north", "south"}, {"south", "north"},
                {"east", "west"}, {"west", "east"}, {"down", "up"}
        };
        int scanRange = (int)Math.ceil(reach);
        AxisAlignedBB playerBounds = player.R$src$Lgg_vape_wrapper_impl_AxisAlignedBB_$r19dfl();
        AnchorBlockHitTarget bestTarget = null;
        double bestScore = Double.MAX_VALUE;
        for (int dx = -scanRange; dx <= scanRange; ++dx) {
            for (int dz = -scanRange; dz <= scanRange; ++dz) {
                if (dx == 0 && dz == 0 || (double)(dx * dx + dz * dz) > (reach + 1.0) * (reach + 1.0)) {
                    continue;
                }
                for (int dy = -scanRange; dy <= scanRange; ++dy) {
                    int targetX = baseX + dx;
                    int targetY = baseY + dy;
                    int targetZ = baseZ + dz;
                    Block targetBlock = world.getBlockByPos(targetX, targetY, targetZ);
                    if (targetBlock.isNull() || !BlockUtil.u(targetBlock)) {
                        continue;
                    }
                    double ddx = (double)targetX + 0.5 - player.z();
                    double ddy = (double)targetY + 0.5 - player.N();
                    double ddz = (double)targetZ + 0.5 - player.h();
                    double targetDistance = Math.sqrt(ddx * ddx + ddy * ddy + ddz * ddz);
                    double horizontalDistance = Math.sqrt(ddx * ddx + ddz * ddz);
                    if (targetDistance > reach + 0.5 || horizontalDistance < PACKET_PLACE_MIN_DISTANCE) {
                        continue;
                    }
                    AxisAlignedBB targetBounds = AxisAlignedBB.create(
                            targetX, targetY, targetZ,
                            (double)targetX + 1.0, (double)targetY + 1.0, (double)targetZ + 1.0);
                    if (playerBounds != null && playerBounds.isNotNull() && targetBounds.intersects(playerBounds)) {
                        continue;
                    }
                    BlockPos targetPos = BlockPos.create(targetX, targetY, targetZ);
                    for (String[] facePair : facePairs) {
                        EnumFacing facing = EnumFacing.g(facePair[0]);
                        EnumFacing opposite = EnumFacing.g(facePair[1]);
                        BlockPos supportPos = targetPos.offset(opposite);
                        Vec3 clickPoint = this.faceCenter(supportPos, facing);
                        double distance = eyePosition.distanceTo(clickPoint);
                        if (distance > reach - 0.05 || distance <= 1.0E-4) {
                            continue;
                        }
                        RotationAngles angles = RotationVectorMath.H(eyePosition, clickPoint, currentYaw, false);
                        float yawDiff = Math.abs(MathUtil.wrapAngleTo180(angles.getYaw() - currentYaw));
                        if (!this.isBlockPlacementValid(player, supportPos, facing, targetPos)) {
                            continue;
                        }
                        Vec3 direction = clickPoint.q(eyePosition);
                        double reachScale = reach / distance;
                        Vec3 reachPoint = eyePosition.addVector(
                                direction.getX() * reachScale,
                                direction.getY() * reachScale,
                                direction.getZ() * reachScale);
                        RayTraceResult rayTraceResult = RayTraceUtil.b(
                                eyePosition, reachPoint, world, player, false, false, false, null);
                        if (rayTraceResult == null || rayTraceResult.isNull() || !rayTraceResult.isBlockHit()) {
                            continue;
                        }
                        BlockPos hitPos = rayTraceResult.getBlockPos();
                        if (hitPos == null || hitPos.isNull()
                                || hitPos.getX() != supportPos.getX()
                                || hitPos.getY() != supportPos.getY()
                                || hitPos.getZ() != supportPos.getZ()) {
                            continue;
                        }
                        double score = (reach - targetDistance) + (double)yawDiff * 0.05;
                        if (!"up".equals(facePair[0])) {
                            score += 0.8;
                        }
                        if (score < bestScore) {
                            bestScore = score;
                            bestTarget = new AnchorBlockHitTarget(supportPos, facing);
                        }
                    }
                }
            }
        }
        return bestTarget;
    }

    private AnchorBlockHitTarget findAnchorBlockHit() {
        RayTraceResult rayTraceResult = RayTraceUtil.p(Minecraft.thePlayer().getWorld(), Minecraft.thePlayer(), false);
        if (rayTraceResult.isNull() || !rayTraceResult.isBlockHit()) {
            return null;
        }
        BlockPos blockPos = rayTraceResult.getBlockPos();
        EnumFacing hitFace = rayTraceResult.getSideHit();
        if (blockPos == null || blockPos.isNull() || hitFace == null || hitFace.isNull()) {
            return null;
        }
        return new AnchorBlockHitTarget(blockPos, hitFace);
    }

    private void notifyMissingItem(String itemName) {
        Vape.INSTANCE.getNotificationManager().show("AutoAnchor", itemName + " " + NotificationText.localize("not in hotbar"), NotificationType.WARNING, 3000L);
    }

    private boolean isAnchorFullyVisible(Vec3 viewOrigin, BlockData obstruction) {
        AxisAlignedBB obstructionBounds = AxisAlignedBB.create(
                obstruction.D(), obstruction.B(), obstruction.G(),
                (double)obstruction.D() + 1.0, (double)obstruction.B() + 1.0,
                (double)obstruction.G() + 1.0);
        int anchorX = this.anchorPos.getX();
        int anchorY = this.anchorPos.getY();
        int anchorZ = this.anchorPos.getZ();
        Vec3[] samplePoints = new Vec3[]{
                Vec3.create((double)anchorX + 0.5, (double)anchorY + 0.5, (double)anchorZ + 0.5),
                Vec3.create((double)anchorX + 0.5, (double)anchorY + 1.0, (double)anchorZ + 0.5),
                Vec3.create((double)anchorX + 0.5, anchorY, (double)anchorZ + 0.5),
                Vec3.create(anchorX, (double)anchorY + 0.5, (double)anchorZ + 0.5),
                Vec3.create((double)anchorX + 1.0, (double)anchorY + 0.5, (double)anchorZ + 0.5),
                Vec3.create((double)anchorX + 0.5, (double)anchorY + 0.5, anchorZ),
                Vec3.create((double)anchorX + 0.5, (double)anchorY + 0.5, (double)anchorZ + 1.0)};
        for (Vec3 samplePoint : samplePoints) {
            RayTraceResult rayTraceResult = obstructionBounds.calculateIntercept(viewOrigin, samplePoint);
            if (rayTraceResult != null && !rayTraceResult.isNull()) continue;
            return false;
        }
        return true;
    }

    private void aimAt(Vec3 target) {
        if (!this.aimAssist.getEffectiveValue().booleanValue() || target == null || target.isNull()) {
            return;
        }
        if (this.rotationController == null) {
            if (this.silentAim.getEffectiveValue().booleanValue()) {
                AdaptiveRotationController adaptiveRotationController = new AdaptiveRotationController();
                adaptiveRotationController.setNormalizeTargetYaw(false);
                this.rotationController = adaptiveRotationController;
            } else {
                PointRotationController pointRotationController = new PointRotationController(target);
                pointRotationController.setNormalizeYaw(false);
                this.rotationController = pointRotationController;
            }
            this.rotationController.setRetainAfterCompletion(true);
            this.rotationController.setClampStepToRemaining(true);
            this.rotationController.setTolerance(0.0f);
            this.rotationController.setSpeed(((Double)this.aimSpeed.getValue()).floatValue());
            this.rotationController.setAngleBasedAcceleration(true);
            this.rotationController.setScaleAxesProportionally(false);
            this.rotationController.setLinearAcceleration(true);
            this.rotationController.setCubicAcceleration(true);
        }
        this.rotationController.setSpeed(((Double)this.aimSpeed.getValue()).floatValue());
        if (this.rotationController instanceof PointRotationController) {
            ((PointRotationController)this.rotationController).setTarget(target);
        } else if (this.rotationController instanceof AdaptiveRotationController) {
            ((AdaptiveRotationController)this.rotationController).setTarget(target);
        }
        RotationManager.INSTANCE.setController(this.rotationController);
    }

    private int findHotbarSlot(String itemNameFragment) {
        InventoryPlayer inventoryPlayer = Minecraft.thePlayer().V$src$Lgg_vape_wrapper_impl_InventoryPlayer_$erqak6();
        for (int slot = 0; slot < 9; ++slot) {
            String itemName;
            Item item;
            ItemStack itemStack = inventoryPlayer.c(slot);
            if (itemStack.isNull() || (item = itemStack.getItem()).isNull() || (itemName = item.A()) == null || !itemName.toLowerCase().contains(itemNameFragment)) continue;
            return slot;
        }
        return -1;
    }

    @Override
    public void onDisable() {
        this.finishPacketReturnImmediately(Minecraft.thePlayer());
        this.stopMoveFix(Minecraft.thePlayer());
        this.restorePacketView(Minecraft.thePlayer(), false);
        this.releaseRotation();
        this.restorePrevSlot();
        this.resetState();
        this.resetPacketState();
    }

    private void placeShield(EntityPlayerSP player, InventoryPlayer inventory) {
        if (!this.shieldStarted) {
            this.shieldStarted = true;
            ItemStack heldStack = inventory.c(this.glowstoneSlot);
            if (heldStack.isNull() || heldStack.t() < 2) {
                this.state = AnchorMacroState.CHARGING_ANCHOR;
                this.resetActionTimer();
                this.retries = 0;
                return;
            }
            AnchorObstructionPlacementCandidate candidate = this.findShieldCandidate(player);
            if (candidate == null) {
                this.state = AnchorMacroState.CHARGING_ANCHOR;
                this.resetActionTimer();
                this.retries = 0;
                return;
            }
            this.shieldBlock = candidate.getBlock();
            this.shieldSupportPos = BlockPos.d(candidate.getObstructionBlock());
            this.shieldFacing = candidate.getFacing();
            this.shieldPlaced = false;
            this.shieldChargeRetries = 0;
            this.shieldStep = 0;
        }
        if (this.shieldBlock == null || this.shieldSupportPos == null || this.shieldFacing == null) {
            this.state = AnchorMacroState.CHARGING_ANCHOR;
            this.resetActionTimer();
            this.retries = 0;
            return;
        }
        Vec3 aimPoint = this.faceCenter(this.shieldSupportPos, this.shieldFacing);
        this.aimAt(aimPoint);
        if (!this.timer.hasTimeElapsed(this.actionDelay)) {
            return;
        }
        if (this.shieldStep < 1) {
            ++this.shieldStep;
            return;
        }
        if (!this.shieldPlaced) {
            RayTraceResult rayTraceResult = RotationManager.INSTANCE.getNormalReachRayTrace();
            if (rayTraceResult.isNull() || !rayTraceResult.isBlockHit()) {
                if (++this.retries > 4) {
                    this.state = AnchorMacroState.CHARGING_ANCHOR;
                    this.resetActionTimer();
                    this.retries = 0;
                }
                return;
            }
            inventory.g(this.glowstoneSlot);
            this.rightClick();
            this.shieldPlaced = true;
            this.shieldChargeRetries = 0;
            return;
        }
        if (!this.isShieldBlockClear()) {
            if (++this.shieldChargeRetries > 4) {
                this.state = AnchorMacroState.CHARGING_ANCHOR;
                this.resetActionTimer();
                this.retries = 0;
            }
            return;
        }
        this.state = AnchorMacroState.CHARGING_ANCHOR;
        this.resetActionTimer();
        this.retries = 0;
    }

    private boolean isHoldingAnchor(InventoryPlayer inventory) {
        ItemStack itemStack = inventory.c(inventory.v());
        if (itemStack.isNull()) {
            return false;
        }
        Item item = itemStack.getItem();
        if (item.isNull()) {
            return false;
        }
        String itemName = item.A();
        return itemName != null && itemName.toLowerCase().contains("respawn_anchor");
    }

    private Vec3 findBestAnchorFace(EntityPlayerSP player, BlockData obstruction) {
        if (this.anchorPos == null || this.anchorPos.isNull()) {
            return null;
        }
        World world = player.getWorld();
        if (world.isNull()) {
            return null;
        }
        int anchorX = this.anchorPos.getX();
        int anchorY = this.anchorPos.getY();
        int anchorZ = this.anchorPos.getZ();
        Vec3 eyePosition = Vec3.create(player.z(), player.N() + (double)player.X(), player.h());
        Vec3[] candidatePoints = new Vec3[]{
                Vec3.create((double)anchorX + 0.5, (double)anchorY + 1.0, (double)anchorZ + 0.5),
                Vec3.create((double)anchorX + 0.5, anchorY, (double)anchorZ + 0.5),
                Vec3.create(anchorX, (double)anchorY + 0.5, (double)anchorZ + 0.5),
                Vec3.create((double)anchorX + 1.0, (double)anchorY + 0.5, (double)anchorZ + 0.5),
                Vec3.create((double)anchorX + 0.5, (double)anchorY + 0.5, anchorZ),
                Vec3.create((double)anchorX + 0.5, (double)anchorY + 0.5, (double)anchorZ + 1.0),
                Vec3.create((double)anchorX + 0.25, (double)anchorY + 1.0, (double)anchorZ + 0.5),
                Vec3.create((double)anchorX + 0.75, (double)anchorY + 1.0, (double)anchorZ + 0.5),
                Vec3.create(anchorX, (double)anchorY + 0.25, (double)anchorZ + 0.5),
                Vec3.create((double)anchorX + 1.0, (double)anchorY + 0.75, (double)anchorZ + 0.5),
                Vec3.create((double)anchorX + 0.5, (double)anchorY + 0.25, anchorZ),
                Vec3.create((double)anchorX + 0.5, (double)anchorY + 0.75, (double)anchorZ + 1.0),
                Vec3.create((double)anchorX + 0.25, anchorY, (double)anchorZ + 0.5),
                Vec3.create((double)anchorX + 0.75, anchorY, (double)anchorZ + 0.5)};
        AxisAlignedBB obstructionBounds = null;
        if (obstruction != null) {
            obstructionBounds = AxisAlignedBB.create(
                    obstruction.D(), obstruction.B(), obstruction.G(),
                    (double)obstruction.D() + 1.0, (double)obstruction.B() + 1.0,
                    (double)obstruction.G() + 1.0);
        }
        float currentYaw = this.isPacketAction() && this.packetViewActive ? this.packetYaw : player.J();
        float currentPitch = this.isPacketAction() && this.packetViewActive ? this.packetPitch : player.V();
        double reachDistance = Minecraft.playerController().N();
        Vec3 bestPoint = null;
        double bestAngularDistance = Double.MAX_VALUE;
        for (Vec3 candidatePoint : candidatePoints) {
            if (obstructionBounds != null) {
                RayTraceResult obstructionHit = obstructionBounds.calculateIntercept(eyePosition, candidatePoint);
                if (obstructionHit != null && obstructionHit.isNotNull()) continue;
            }
            double candidateDistance = eyePosition.distanceTo(candidatePoint);
            if (candidateDistance <= 1.0E-4) continue;
            Vec3 direction = candidatePoint.q(eyePosition);
            double reachScale = reachDistance / candidateDistance;
            Vec3 reachPoint = eyePosition.addVector(
                    direction.getX() * reachScale,
                    direction.getY() * reachScale,
                    direction.getZ() * reachScale);
            RayTraceResult rayTraceResult = RayTraceUtil.b(
                    eyePosition, reachPoint, world, player, false, false, false, null);
            if (rayTraceResult == null || rayTraceResult.isNull() || !rayTraceResult.isBlockHit()) continue;
            BlockPos hitPos = rayTraceResult.getBlockPos();
            if (hitPos == null || hitPos.isNull() || hitPos.getX() != anchorX
                    || hitPos.getY() != anchorY || hitPos.getZ() != anchorZ) continue;
            RotationAngles targetRotation = RotationVectorMath.H(
                    eyePosition, candidatePoint, currentYaw, false);
            float yawDelta = MathUtil.wrapAngleTo180(targetRotation.getYaw() - currentYaw);
            float pitchDelta = targetRotation.getPitch() - currentPitch;
            double angularDistance = Math.sqrt(yawDelta * yawDelta + pitchDelta * pitchDelta);
            if (angularDistance >= bestAngularDistance) continue;
            bestAngularDistance = angularDistance;
            bestPoint = candidatePoint;
        }
        return bestPoint;
    }

    private Vec3 topCenterOf(BlockPos blockPos) {
        return Vec3.create((double)blockPos.getX() + 0.5, (double)blockPos.getY() + 1.0, (double)blockPos.getZ() + 0.5);
    }

    private int findExplosionSlot(InventoryPlayer inventory) {
        int whitelistedSlot;
        if (this.explosionItemWhitelist.getEffectiveValue().booleanValue() && (whitelistedSlot = this.findLimitSlot(this.explosionItem, inventory)) != -1) {
            return whitelistedSlot;
        }
        return this.anchorSlot;
    }

    private Vec3 faceCenter(BlockPos blockPos, EnumFacing facing) {
        Vec3i direction = facing.getDirectionVector();
        return Vec3.create((double)blockPos.getX() + 0.5 + (double)direction.getX() * 0.5, (double)blockPos.getY() + 0.5 + (double)direction.getY() * 0.5, (double)blockPos.getZ() + 0.5 + (double)direction.getZ() * 0.5);
    }

    private AnchorMacroState nextChargeState() {
        if (this.safeAnchor.getEffectiveValue().booleanValue()) {
            return AnchorMacroState.PLACING_SHIELD;
        }
        return AnchorMacroState.CHARGING_ANCHOR;
    }

    private void resetActionTimer() {
        this.timer.reset();
        this.actionDelay = (long)this.delay.getRandomValue();
    }

    private boolean isLookingAtBaseFace() {
        RayTraceResult rayTraceResult = RotationManager.INSTANCE.getNormalReachRayTrace();
        if (rayTraceResult.isNull() || !rayTraceResult.isBlockHit() || this.baseBlockPos == null || this.hitFacing == null) {
            return false;
        }
        BlockPos blockPos = rayTraceResult.getBlockPos();
        EnumFacing hitFace = rayTraceResult.getSideHit();
        if (blockPos == null || blockPos.isNull() || hitFace == null || hitFace.isNull()) {
            return false;
        }
        return blockPos.equals(this.baseBlockPos) && hitFace.equals(this.hitFacing);
    }

    @EventHandler
    public void onTick(EventPreTick eventPreTick) {
        EntityPlayerSP player = eventPreTick.getThePlayer();
        if (player.isNull()) {
            return;
        }
        InventoryPlayer inventory = player.V$src$Lgg_vape_wrapper_impl_InventoryPlayer_$erqak6();
        if (inventory.isNull()) {
            return;
        }
        this.updateMoveFix(player);
        this.updatePacketReturn(player);
        if (this.isPacketAction()) {
            this.tickPacketMode(player, inventory);
            return;
        }
        if (this.state == AnchorMacroState.IDLE) {
            if (this.onBindMode.isSelected()) {
                this.setEnabled(false, true);
            }
            return;
        }
        if (!this.aimAssist.getEffectiveValue().booleanValue() && this.rotationController != null) {
            this.releaseRotation();
        }
        if (this.aimAssist.getEffectiveValue().booleanValue() && !this.hasRotationClaim()) {
            return;
        }
        switch (this.state) {
            case FINDING_ITEMS: {
                this.anchorSlot = this.findHotbarSlot("respawn_anchor");
                this.glowstoneSlot = this.findHotbarSlot("glowstone");
                if (this.anchorSlot == -1 || this.glowstoneSlot == -1) {
                    if (this.anchorSlot == -1) {
                        this.notifyMissingItem("Respawn anchor");
                    }
                    if (this.glowstoneSlot == -1) {
                        this.notifyMissingItem("Glowstone");
                    }
                    this.setEnabled(false, true);
                    return;
                }
                this.prevSlot = inventory.v();
                this.state = AnchorMacroState.PLACING_ANCHOR;
                break;
            }
            case PLACING_ANCHOR: {
                if (this.anchorPos == null || this.baseBlockPos == null || this.hitFacing == null) {
                    if (this.isLookingAtRespawnAnchor()) {
                        RayTraceResult rayTraceResult = RotationManager.INSTANCE.getNormalReachRayTrace();
                        this.baseBlockPos = this.anchorPos = rayTraceResult.getBlockPos();
                        this.state = this.nextChargeState();
                        this.resetActionTimer();
                        this.retries = 0;
                        break;
                    }
                    AnchorBlockHitTarget hitTarget = this.findAnchorBlockHit();
                    if (hitTarget == null) {
                        if (++this.retries <= 20) break;
                        this.state = AnchorMacroState.FINISH;
                        break;
                    }
                    this.baseBlockPos = hitTarget.getHitPos();
                    this.hitFacing = hitTarget.getHitFace();
                    this.anchorPos = this.baseBlockPos.offset(this.hitFacing);
                    if (!this.isBlockPlacementValid(player, this.baseBlockPos, this.hitFacing, this.anchorPos)) {
                        this.state = AnchorMacroState.FINISH;
                        break;
                    }
                    this.retries = 0;
                }
                this.aimAt(this.computeBaseAimPoint());
                if (!this.anchorPlaced && !this.isLookingAtAnchor()) {
                    if (++this.retries <= 20) break;
                    this.state = AnchorMacroState.FINISH;
                    break;
                }
                if (!this.anchorPlaced) {
                    inventory.g(this.anchorSlot);
                    this.rightClick();
                    this.anchorPlaced = true;
                    this.waitRetries = 0;
                    break;
                }
                if (!this.isAnchorPresent()) {
                    if (++this.waitRetries <= 4) break;
                    this.anchorPlaced = false;
                    this.waitRetries = 0;
                    if (++this.chargeRetries <= 4) break;
                    this.state = AnchorMacroState.FINISH;
                    break;
                }
                this.anchorPlaced = false;
                this.waitRetries = 0;
                this.chargeRetries = 0;
                this.state = this.nextChargeState();
                this.resetActionTimer();
                this.retries = 0;
                break;
            }
            case WAITING_FOR_ANCHOR: {
                if (this.isAnchorPresent()) {
                    this.state = this.nextChargeState();
                    this.resetActionTimer();
                    this.retries = 0;
                    break;
                }
                BlockPos locatedAnchor = this.findRespawnAnchor();
                if (locatedAnchor != null && locatedAnchor.isNotNull()) {
                    this.anchorPos = locatedAnchor;
                    this.state = this.nextChargeState();
                    this.resetActionTimer();
                    this.retries = 0;
                    break;
                }
                if (++this.waitRetries <= 4) break;
                this.finishSequence();
                break;
            }
            case PLACING_SHIELD: {
                this.placeShield(player, inventory);
                break;
            }
            case CHARGING_ANCHOR: {
                this.aimAt(this.computeAnchorAimPoint(player));
                if (!this.timer.hasTimeElapsed(this.actionDelay)) break;
                if (!this.isLookingAtRespawnAnchor()) {
                    ++this.retries;
                    if (this.retries <= 4) break;
                    this.state = AnchorMacroState.FINISH;
                    break;
                }
                inventory.g(this.glowstoneSlot);
                this.rightClick();
                this.state = AnchorMacroState.SWAPPING_TO_EXPLOSION_ITEM;
                this.resetActionTimer();
                this.retries = 0;
                break;
            }
            case SWAPPING_TO_EXPLOSION_ITEM: {
                this.aimAt(this.computeAnchorAimPoint(player));
                if (!this.timer.hasTimeElapsed(this.actionDelay)) break;
                if (!this.isLookingAtRespawnAnchor()) {
                    ++this.retries;
                    if (this.retries <= 4) break;
                    this.state = AnchorMacroState.FINISH;
                    break;
                }
                this.explosionSlot = this.findExplosionSlot(inventory);
                inventory.g(this.explosionSlot);
                this.state = AnchorMacroState.DETONATING_ANCHOR;
                this.resetActionTimer();
                this.retries = 0;
                break;
            }
            case DETONATING_ANCHOR: {
                this.aimAt(this.computeAnchorAimPoint(player));
                if (!this.timer.hasTimeElapsed(this.actionDelay)) break;
                if (!this.isLookingAtRespawnAnchor()) {
                    ++this.retries;
                    if (this.retries <= 4) break;
                    this.state = AnchorMacroState.FINISH;
                    break;
                }
                this.rightClick();
                if (this.doubleAnchor.getEffectiveValue().booleanValue() && !this.doubleAnchorDone) {
                    this.aimAt(this.computeAnchorAimPoint(player));
                    this.rightClick();
                    this.doubleAnchorDone = true;
                    this.state = AnchorMacroState.CHARGING_ANCHOR;
                    this.resetActionTimer();
                    this.retries = 0;
                    break;
                }
                this.state = AnchorMacroState.FINISH;
                break;
            }
            case FINISH: {
                this.finishSequence();
            }
        }
    }

    private int findLimitSlot(LimitValue limitValue, InventoryPlayer inventory) {
        for (int slot = 0; slot < 9; ++slot) {
            ItemStack itemStack = inventory.c(slot);
            if (itemStack.isNull()) continue;
            for (Object value : (List<?>)limitValue.getValue()) {
                ItemLimitData itemLimitData = (ItemLimitData)value;
                if (!itemLimitData.matches(itemStack)) continue;
                return slot;
            }
        }
        return -1;
    }

    @Override
    public boolean isRequiresBind() {
        return this.onBindMode.isSelected();
    }

    @EventHandler
    public void onRightClick(EventRightClickMouse eventRightClickMouse) {
        if (!this.onPlaceMode.isSelected()) {
            return;
        }
        if (this.isPacketAction() ? this.packetPhase != PacketPhase.IDLE : this.state != AnchorMacroState.IDLE) {
            return;
        }
        EntityPlayerSP player = Minecraft.thePlayer();
        if (player.isNull()) {
            return;
        }
        InventoryPlayer inventory = player.V$src$Lgg_vape_wrapper_impl_InventoryPlayer_$erqak6();
        if (inventory.isNull()) {
            return;
        }
        if (!this.isHoldingAnchor(inventory)) {
            return;
        }
        RayTraceResult rayTraceResult = RotationManager.INSTANCE.getNormalReachRayTrace();
        if (rayTraceResult.isNull() || !rayTraceResult.isBlockHit()) {
            return;
        }
        BlockPos hitPos = rayTraceResult.getBlockPos();
        EnumFacing hitFace = rayTraceResult.getSideHit();
        if (hitPos == null || hitPos.isNull() || hitFace == null || hitFace.isNull()) {
            return;
        }
        this.glowstoneSlot = this.findHotbarSlot("glowstone");
        if (this.glowstoneSlot == -1) {
            this.notifyMissingItem("Glowstone");
            return;
        }
        this.anchorSlot = inventory.v();
        this.baseBlockPos = hitPos;
        this.hitFacing = hitFace;
        this.anchorPos = hitPos.offset(hitFace);
        this.prevSlot = inventory.v();
        if (this.isPacketAction()) {
            this.doubleAnchorDone = false;
            this.explosionSlot = -1;
            this.packetAttempts = 0;
            this.packetWaitTicks = this.getPacketWaitTicks();
            this.packetPhase = PacketPhase.WAIT_ANCHOR;
            return;
        }
        this.state = AnchorMacroState.WAITING_FOR_ANCHOR;
        this.retries = 0;
        this.waitRetries = 0;
    }

    private void rightClick() {
        KeyBinding keyBinding = Minecraft.gameSettings().b$src$Lgg_vape_wrapper_impl_KeyBinding_$1yi3362();
        KeyBinding.setKeyBindState(keyBinding, true);
        KeyBinding.onTick(keyBinding);
        KeyBinding.setKeyBindState(keyBinding, false);
    }

    private boolean isLookingAtRespawnAnchor() {
        RayTraceResult rayTraceResult = RotationManager.INSTANCE.getNormalReachRayTrace();
        if (rayTraceResult.isNull() || !rayTraceResult.isBlockHit()) {
            return false;
        }
        String blockName = rayTraceResult.Z$src$Lgg_vape_wrapper_impl_Block_$6x2c9a().U();
        return blockName != null && blockName.toLowerCase().contains("respawn_anchor");
    }

    private void resetState() {
        this.state = AnchorMacroState.FINDING_ITEMS;
        this.anchorSlot = -1;
        this.glowstoneSlot = -1;
        this.explosionSlot = -1;
        this.retries = 0;
        this.doubleAnchorDone = false;
        this.anchorPlaced = false;
        this.waitRetries = 0;
        this.chargeRetries = 0;
        this.baseBlockPos = null;
        this.hitFacing = null;
        this.anchorPos = null;
        this.shieldBlock = null;
        this.shieldSupportPos = null;
        this.shieldFacing = null;
        this.shieldPlaced = false;
        this.shieldChargeRetries = 0;
        this.shieldStarted = false;
        this.shieldStep = 0;
        this.moveFixActive = false;
        this.moveFixWasSprinting = false;
    }

    private boolean isPacketAction() {
        return this.packetAction.isSelected();
    }

    private void resetPacketState() {
        this.packetPhase = PacketPhase.IDLE;
        this.packetAttempts = 0;
        this.packetWaitTicks = 0;
        this.packetViewActive = false;
        this.pendingUseSlot = -1;
        this.pendingUseHeld = false;
        this.packetSequenceTicks = 0;
        this.packetSequenceLimit = 0;
    }

    private void resetPacketSequenceWindow() {
        this.packetSequenceTicks = 0;
        this.packetSequenceLimit = Math.max(300,
                (this.getPacketTimeoutTicks() + 10) * (this.getPacketRetryLimit() + 1) * 8);
    }

    private int getPacketTimeoutTicks() {
        return (int)Math.round((Double)this.packetTimeout.getValue());
    }

    private int getPacketWaitTicks() {
        int base = this.getPacketTimeoutTicks();
        int jitter = Math.max(1, base / 5);
        int wait = base + (int)Math.round((Math.random() * 2.0 - 1.0) * (double)jitter);
        return Math.max(1, wait);
    }

    private int getPacketRetryLimit() {
        return (int)Math.round((Double)this.packetRetries.getValue());
    }

    private void tickPacketMode(EntityPlayerSP player, InventoryPlayer inventory) {
        if (this.packetPhase != PacketPhase.IDLE) {
            if (this.packetSequenceLimit <= 0) {
                this.resetPacketSequenceWindow();
            }
            if (++this.packetSequenceTicks > this.packetSequenceLimit) {
                this.finishPacketSequence();
                return;
            }
        }
        switch (this.packetPhase) {
            case IDLE: {
                if (this.onBindMode.isSelected()) {
                    this.setEnabled(false, true);
                }
                return;
            }
            case FIND_ITEMS: {
                this.packetFindItems(player, inventory);
                return;
            }
            case PLACE_SHIELD: {
                if (!this.timer.hasTimeElapsed(this.actionDelay)) {
                    return;
                }
                if (this.shieldSupportPos == null || this.shieldFacing == null
                        || !this.isBlockPlacementValid(player, this.shieldSupportPos, this.shieldFacing,
                        this.shieldSupportPos.offset(this.shieldFacing))) {
                    this.resetActionTimer();
                    this.packetPhase = PacketPhase.CHARGE_ANCHOR;
                    return;
                }
                if (!this.sendForcedUse(player, inventory, this.glowstoneSlot, this.shieldSupportPos,
                        this.shieldFacing, this.faceCenter(this.shieldSupportPos, this.shieldFacing))) {
                    return;
                }
                this.packetAttempts = 0;
                this.packetWaitTicks = this.getPacketWaitTicks();
                this.packetPhase = PacketPhase.WAIT_SHIELD;
                return;
            }
            case WAIT_SHIELD: {
                if (this.isShieldBlockClear()) {
                    this.resetActionTimer();
                    this.packetPhase = PacketPhase.CHARGE_ANCHOR;
                    return;
                }
                if (this.shieldSupportPos == null || this.shieldFacing == null
                        || !this.isBlockPlacementValid(player, this.shieldSupportPos, this.shieldFacing,
                        this.shieldSupportPos.offset(this.shieldFacing))) {
                    this.resetActionTimer();
                    this.packetPhase = PacketPhase.CHARGE_ANCHOR;
                    return;
                }
                if (this.packetWaitTicks > 0) {
                    --this.packetWaitTicks;
                    return;
                }
                if (++this.packetAttempts > this.getPacketRetryLimit()) {
                    this.resetActionTimer();
                    this.packetPhase = PacketPhase.CHARGE_ANCHOR;
                    return;
                }
                this.resetActionTimer();
                this.packetPhase = PacketPhase.PLACE_SHIELD;
                return;
            }
            case PLACE_ANCHOR: {
                if (!this.timer.hasTimeElapsed(this.actionDelay)) {
                    return;
                }
                if (this.baseBlockPos == null || this.hitFacing == null || this.anchorPos == null) {
                    this.finishPacketSequence();
                    return;
                }
                if (this.isAnchorPresent()) {
                    this.packetAttempts = 0;
                    this.packetProceedAfterAnchor(player, inventory);
                    return;
                }
                if (!this.isBlockPlacementValid(player, this.baseBlockPos, this.hitFacing, this.anchorPos)) {
                    this.finishPacketSequence();
                    return;
                }
                if (!this.sendForcedUse(player, inventory, this.anchorSlot, this.baseBlockPos,
                        this.hitFacing, this.faceCenter(this.baseBlockPos, this.hitFacing))) {
                    return;
                }
                this.packetAttempts = 0;
                this.packetWaitTicks = this.getPacketWaitTicks();
                this.packetPhase = PacketPhase.WAIT_ANCHOR;
                return;
            }
            case WAIT_ANCHOR: {
                if (this.isAnchorPresent()) {
                    this.packetAttempts = 0;
                    this.packetProceedAfterAnchor(player, inventory);
                    return;
                }
                if (this.baseBlockPos == null || this.hitFacing == null || this.anchorPos == null
                        || !this.isBlockPlacementValid(player, this.baseBlockPos, this.hitFacing, this.anchorPos)) {
                    this.finishPacketSequence();
                    return;
                }
                if (this.packetWaitTicks > 0) {
                    --this.packetWaitTicks;
                    return;
                }
                if (++this.packetAttempts > this.getPacketRetryLimit()) {
                    this.finishPacketSequence();
                    return;
                }
                this.resetActionTimer();
                this.packetPhase = PacketPhase.PLACE_ANCHOR;
                return;
            }
            case CHARGE_ANCHOR: {
                if (!this.timer.hasTimeElapsed(this.actionDelay)) {
                    return;
                }
                if (this.anchorPos == null || !this.isAnchorPresent()
                        || !this.hasSlotItem(inventory, this.glowstoneSlot, "glowstone")) {
                    this.finishPacketSequence();
                    return;
                }
                if (!this.packetSendAnchorUse(player, inventory, this.glowstoneSlot)) {
                    return;
                }
                this.resetActionTimer();
                this.packetPhase = PacketPhase.DETONATE_ANCHOR;
                return;
            }
            case DETONATE_ANCHOR: {
                if (!this.timer.hasTimeElapsed(this.actionDelay)) {
                    return;
                }
                if (this.anchorPos == null || !this.isAnchorPresent()) {
                    this.finishPacketSequence();
                    return;
                }
                this.explosionSlot = this.findExplosionSlot(inventory);
                if (!this.packetSendAnchorUse(player, inventory, this.explosionSlot)) {
                    return;
                }
                this.packetAttempts = 0;
                this.packetWaitTicks = this.getPacketWaitTicks();
                this.packetPhase = PacketPhase.WAIT_DETONATE;
                return;
            }
            case WAIT_DETONATE: {
                if (!this.isAnchorPresent()) {
                    if (this.doubleAnchor.getEffectiveValue().booleanValue() && !this.doubleAnchorDone) {
                        this.doubleAnchorDone = true;
                        this.resetActionTimer();
                        this.actionDelay = Math.max(this.actionDelay, 100L);
                        this.packetPhase = PacketPhase.PLACE_ANCHOR;
                        return;
                    }
                    this.finishPacketSequence();
                    return;
                }
                if (this.packetWaitTicks > 0) {
                    --this.packetWaitTicks;
                    return;
                }
                if (++this.packetAttempts > this.getPacketRetryLimit()) {
                    this.finishPacketSequence();
                    return;
                }
                this.resetActionTimer();
                this.packetPhase = PacketPhase.CHARGE_ANCHOR;
                return;
            }
            default: {
                this.finishPacketSequence();
            }
        }
    }

    private void packetFindItems(EntityPlayerSP player, InventoryPlayer inventory) {
        this.anchorSlot = this.findHotbarSlot("respawn_anchor");
        this.glowstoneSlot = this.findHotbarSlot("glowstone");
        if (this.anchorSlot == -1 || this.glowstoneSlot == -1) {
            if (this.anchorSlot == -1) {
                this.notifyMissingItem("Respawn anchor");
            }
            if (this.glowstoneSlot == -1) {
                this.notifyMissingItem("Glowstone");
            }
            this.setEnabled(false, true);
            return;
        }
        this.prevSlot = inventory.v();
        this.explosionSlot = -1;
        AnchorBlockHitTarget hitTarget = this.findAnchorPlacementNearby(player);
        if (hitTarget == null) {
            if (++this.packetAttempts > 20) {
                this.finishPacketSequence();
            }
            return;
        }
        this.baseBlockPos = hitTarget.getHitPos();
        this.hitFacing = hitTarget.getHitFace();
        this.anchorPos = this.baseBlockPos.offset(this.hitFacing);
        if (!this.isBlockPlacementValid(player, this.baseBlockPos, this.hitFacing, this.anchorPos)) {
            this.finishPacketSequence();
            return;
        }
        this.packetAttempts = 0;
        this.resetActionTimer();
        this.packetPhase = PacketPhase.PLACE_ANCHOR;
    }

    private void packetProceedAfterAnchor(EntityPlayerSP player, InventoryPlayer inventory) {
        if (this.packetStartShield(player, inventory)) {
            this.resetActionTimer();
            this.packetPhase = PacketPhase.PLACE_SHIELD;
            return;
        }
        this.resetActionTimer();
        this.packetPhase = PacketPhase.CHARGE_ANCHOR;
    }

    private boolean packetStartShield(EntityPlayerSP player, InventoryPlayer inventory) {
        if (!this.safeAnchor.getEffectiveValue().booleanValue()) {
            return false;
        }
        if (this.shieldBlock != null && this.isShieldBlockClear()) {
            return false;
        }
        if (this.glowstoneSlot < 0) {
            return false;
        }
        ItemStack glowstone = inventory.c(this.glowstoneSlot);
        if (glowstone.isNull() || glowstone.t() < 2) {
            return false;
        }
        AnchorObstructionPlacementCandidate candidate = this.findShieldCandidate(player);
        if (candidate == null) {
            return false;
        }
        this.shieldBlock = candidate.getBlock();
        this.shieldSupportPos = BlockPos.d(candidate.getObstructionBlock());
        this.shieldFacing = candidate.getFacing();
        return true;
    }

    private boolean packetSendAnchorUse(EntityPlayerSP player, InventoryPlayer inventory, int slot) {
        Vec3 hitPoint;
        if (this.pendingUseSlot == slot) {
            hitPoint = Vec3.create(this.pendingUseX, this.pendingUseY, this.pendingUseZ);
        } else {
            hitPoint = this.findBestAnchorFace(player, this.shieldBlock);
        }
        EnumFacing facing;
        if (hitPoint == null) {
            facing = EnumFacing.g("up");
            hitPoint = this.faceCenter(this.anchorPos, facing);
        } else {
            facing = this.deriveFacing(this.anchorPos, hitPoint);
        }
        return this.sendForcedUse(player, inventory, slot, this.anchorPos, facing, hitPoint);
    }

    private EnumFacing deriveFacing(BlockPos pos, Vec3 point) {
        double localX = point.getX() - (double)pos.getX();
        double localY = point.getY() - (double)pos.getY();
        double localZ = point.getZ() - (double)pos.getZ();
        if (localY > 0.999) {
            return EnumFacing.g("up");
        }
        if (localY < 0.001) {
            return EnumFacing.g("down");
        }
        if (localX < 0.001) {
            return EnumFacing.g("west");
        }
        if (localX > 0.999) {
            return EnumFacing.g("east");
        }
        if (localZ < 0.001) {
            return EnumFacing.g("north");
        }
        if (localZ > 0.999) {
            return EnumFacing.g("south");
        }
        double dx = Math.abs(localX - 0.5);
        double dy = Math.abs(localY - 0.5);
        double dz = Math.abs(localZ - 0.5);
        if (dy >= dx && dy >= dz) {
            return EnumFacing.g(localY >= 0.5 ? "up" : "down");
        }
        if (dx >= dz) {
            return EnumFacing.g(localX >= 0.5 ? "east" : "west");
        }
        return EnumFacing.g(localZ >= 0.5 ? "south" : "north");
    }

    private double clampJitteredFaceCoord(double coord) {
        double shifted = coord + (Math.random() * 2.0 - 1.0) * 0.25;
        return Math.max(0.15, Math.min(0.85, shifted));
    }

    private Vec3 jitterHitPoint(BlockPos blockPos, EnumFacing facing, Vec3 point) {
        double localX = point.getX() - (double)blockPos.getX();
        double localY = point.getY() - (double)blockPos.getY();
        double localZ = point.getZ() - (double)blockPos.getZ();
        Vec3i direction = facing.getDirectionVector();
        if (direction.getX() == 0) {
            localX = this.clampJitteredFaceCoord(localX);
        } else {
            localX = direction.getX() > 0 ? 1.0 : 0.0;
        }
        if (direction.getY() == 0) {
            localY = this.clampJitteredFaceCoord(localY);
        } else {
            localY = direction.getY() > 0 ? 1.0 : 0.0;
        }
        if (direction.getZ() == 0) {
            localZ = this.clampJitteredFaceCoord(localZ);
        } else {
            localZ = direction.getZ() > 0 ? 1.0 : 0.0;
        }
        return Vec3.create((double)blockPos.getX() + localX,
                (double)blockPos.getY() + localY, (double)blockPos.getZ() + localZ);
    }

    private boolean sendForcedUse(EntityPlayerSP player, InventoryPlayer inventory, int slot,
                                  BlockPos blockPos, EnumFacing facing, Vec3 hitPoint) {
        if (slot < 0 || blockPos == null || facing == null || hitPoint == null) {
            return false;
        }
        if (this.pendingUseSlot != slot) {
            Vec3 aimPoint = this.jitterHitPoint(blockPos, facing, hitPoint);
            this.pendingUseSlot = slot;
            this.pendingUseHeld = false;
            this.pendingUseX = aimPoint.getX();
            this.pendingUseY = aimPoint.getY();
            this.pendingUseZ = aimPoint.getZ();
        }
        Vec3 aimPoint = Vec3.create(this.pendingUseX, this.pendingUseY, this.pendingUseZ);
        if (!this.pendingUseHeld) {
            if (inventory.v() != slot) {
                inventory.g(slot);
                if (player.sendQueue().isNotNull()) {
                    player.sendQueue().addToSendQueue(CPacketHeldItemChange.create(slot));
                }
            }
            this.pendingUseHeld = true;
        }
        if (!this.stepPacketRotation(player, aimPoint)) {
            return false;
        }
        BlockRayTraceResult hitResult = BlockRayTraceResult.create(aimPoint, facing, blockPos);
        Vape.INSTANCE.getMappings().hj.e(
                Minecraft.playerController().getObject(),
                player.getObject(),
                null,
                EnumHand.mainHand().getObject(),
                hitResult.getObject());
        if (this.packetSwing.getEffectiveValue().booleanValue() && player.sendQueue().isNotNull()) {
            player.sendQueue().addToSendQueue(CPacketAnimation.create());
        }
        this.pendingUseSlot = -1;
        this.pendingUseHeld = false;
        return true;
    }

    private float maxPacketTurnStep() {
        double smoothPercent = (Double)this.packetSmooth.getValue();
        if (smoothPercent <= 0.5) {
            return 180.0f;
        }
        return (float)(2.0 + (100.0 - smoothPercent) * 0.25);
    }

    private boolean stepPacketRotation(EntityPlayerSP player, Vec3 targetPoint) {
        Vec3 eyePosition = Vec3.create(player.z(), player.N() + (double)player.X(), player.h());
        RotationAngles angles = RotationVectorMath.H(eyePosition, targetPoint, player.J(), false);
        float targetYaw = angles.getYaw();
        float targetPitch = angles.getPitch();
        boolean silent = this.packetSilentAim.getEffectiveValue().booleanValue();
        if (!this.packetViewActive) {
            if (this.packetReturnActive) {
                this.packetReturnActive = false;
            } else {
                this.packetYaw = player.J();
                this.packetPitch = player.V();
            }
            this.packetViewActive = true;
            this.packetViewSilent = silent;
        }
        double smoothPercent = (Double)this.packetSmooth.getValue();
        float yaw;
        float pitch;
        boolean aligned;
        if (smoothPercent <= 0.5) {
            yaw = targetYaw;
            pitch = targetPitch;
            aligned = true;
        } else {
            float alpha = (float)(1.0 - 0.85 * Math.min(1.0, smoothPercent / 100.0));
            float maxStep = this.maxPacketTurnStep();
            float yawDelta = MathUtil.wrapAngleTo180(targetYaw - this.packetYaw);
            float pitchDelta = targetPitch - this.packetPitch;
            float yawStep = Math.max(-maxStep, Math.min(maxStep, yawDelta * alpha));
            float pitchStep = Math.max(-maxStep, Math.min(maxStep, pitchDelta * alpha));
            this.packetYaw += yawStep;
            this.packetPitch += pitchStep;
            float remainingYaw = Math.abs(MathUtil.wrapAngleTo180(targetYaw - this.packetYaw));
            float remainingPitch = Math.abs(targetPitch - this.packetPitch);
            aligned = remainingYaw < 0.75f && remainingPitch < 0.75f;
            if (aligned) {
                this.packetYaw = targetYaw;
                this.packetPitch = targetPitch;
            }
            yaw = this.packetYaw;
            pitch = this.packetPitch;
        }
        this.packetYaw = yaw;
        this.packetPitch = pitch;
        float sendYaw = yaw;
        float sendPitch = pitch;
        if (!aligned) {
            sendYaw = MathUtil.wrapAngleTo180(sendYaw + (float)((Math.random() - 0.5) * 0.5));
            sendPitch = (float)Math.max(-90.0, Math.min(90.0, (double)sendPitch + (Math.random() - 0.5) * 0.5));
        }
        if (!silent) {
            player.H(sendYaw);
            player.z(sendYaw);
            player.C(sendPitch);
        }
        if (player.sendQueue().isNotNull()) {
            player.sendQueue().addToSendQueue(C06PacketPlayerPositionLook.create(
                    player.z(), player.N(), player.h(),
                    sendYaw, sendPitch, player.b$src$Z$fqlxe4()));
        }
        return aligned;
    }

    private void updatePacketReturn(EntityPlayerSP player) {
        if (!this.packetReturnActive) {
            return;
        }
        if (player == null || player.isNull()) {
            this.packetReturnActive = false;
            return;
        }
        float targetYaw = player.J();
        float targetPitch = player.V();
        double smoothPercent = (Double)this.packetSmooth.getValue();
        float alpha = smoothPercent <= 0.5 ? 1.0f
                : (float)(1.0 - 0.85 * Math.min(1.0, smoothPercent / 100.0));
        float maxStep = this.maxPacketTurnStep();
        float yawDelta = MathUtil.wrapAngleTo180(targetYaw - this.packetYaw);
        float pitchDelta = targetPitch - this.packetPitch;
        float yawStep = Math.max(-maxStep, Math.min(maxStep, yawDelta * alpha));
        float pitchStep = Math.max(-maxStep, Math.min(maxStep, pitchDelta * alpha));
        this.packetYaw += yawStep;
        this.packetPitch += pitchStep;
        boolean done = Math.abs(MathUtil.wrapAngleTo180(targetYaw - this.packetYaw)) < 0.75f
                && Math.abs(targetPitch - this.packetPitch) < 0.75f;
        if (done) {
            this.packetYaw = targetYaw;
            this.packetPitch = targetPitch;
            this.packetReturnActive = false;
        }
        if (player.sendQueue().isNotNull()) {
            player.sendQueue().addToSendQueue(C06PacketPlayerPositionLook.create(
                    player.z(), player.N(), player.h(),
                    this.packetYaw, this.packetPitch, player.b$src$Z$fqlxe4()));
        }
    }

    private void finishPacketReturnImmediately(EntityPlayerSP player) {
        if (!this.packetReturnActive) {
            return;
        }
        this.packetReturnActive = false;
        if (player != null && !player.isNull() && player.sendQueue().isNotNull()) {
            player.sendQueue().addToSendQueue(C06PacketPlayerPositionLook.create(
                    player.z(), player.N(), player.h(),
                    player.J(), player.V(), player.b$src$Z$fqlxe4()));
        }
    }

    private void restorePacketView(EntityPlayerSP player, boolean smoothReturn) {
        if (!this.packetViewActive) {
            return;
        }
        boolean wasSilent = this.packetViewSilent;
        this.packetViewActive = false;
        this.packetViewSilent = false;
        this.restorePacketRenderRotation(player);
        if (!wasSilent || player == null || player.isNull() || player.sendQueue().isNull()) {
            return;
        }
        double smoothPercent = (Double)this.packetSmooth.getValue();
        if (smoothReturn && smoothPercent > 0.5) {
            this.packetReturnActive = true;
            return;
        }
        this.packetReturnActive = false;
        player.sendQueue().addToSendQueue(C06PacketPlayerPositionLook.create(
                player.z(), player.N(), player.h(),
                player.J(), player.V(), player.b$src$Z$fqlxe4()));
    }

    private void applyPacketRenderRotation(EntityPlayerSP player) {
        if (player == null || player.isNull() || this.renderRotationActive) {
            return;
        }
        this.savedRenderYaw = player.J();
        this.savedRenderPrevYaw = player.j();
        this.savedRenderPitch = player.V();
        this.savedRenderPrevPitch = player.D();
        this.savedRenderBodyYaw = player.W$src$F$153nzpr();
        this.savedRenderPrevBodyYaw = player.S$src$F$151gtcb();
        this.renderRotationActive = true;
        player.z(this.packetYaw);
        player.o(this.packetYaw);
        player.X(this.packetYaw);
        player.Y(this.packetYaw);
        player.C(this.packetPitch);
        player.l(this.packetPitch);
    }

    private void restorePacketRenderRotation(EntityPlayerSP player) {
        if (!this.renderRotationActive) {
            return;
        }
        this.renderRotationActive = false;
        if (player == null || player.isNull()) {
            return;
        }
        player.H(this.savedRenderYaw);
        player.D(this.savedRenderPrevYaw);
        player.X(this.savedRenderBodyYaw);
        player.Y(this.savedRenderPrevBodyYaw);
        player.C(this.savedRenderPitch);
        player.l(this.savedRenderPrevPitch);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreRenderWorldPass(EventPreRenderWorldPass event) {
        if (!this.isPacketAction()) {
            return;
        }
        if (!(this.packetViewActive && this.packetViewSilent) && !this.packetReturnActive) {
            return;
        }
        this.applyPacketRenderRotation(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPostRenderWorldPass(EventPostRenderWorldPass event) {
        if (!this.renderRotationActive) {
            return;
        }
        this.restorePacketRenderRotation(event.getPlayer());
    }

    private void finishPacketSequence() {
        EntityPlayerSP player = Minecraft.thePlayer();
        boolean keepEnabled = this.onPlaceMode.isSelected();
        this.stopMoveFix(player);
        this.restorePacketView(player, keepEnabled);
        this.restorePrevSlot();
        this.releaseRotation();
        this.resetState();
        this.resetPacketState();
        if (keepEnabled) {
            this.state = AnchorMacroState.IDLE;
            this.packetPhase = PacketPhase.IDLE;
        } else {
            this.setEnabled(false, true);
        }
    }

    private AnchorObstructionPlacementCandidate findShieldCandidate(EntityPlayerSP player) {
        if (this.anchorPos == null) {
            return null;
        }
        World world = player.getWorld();
        if (world.isNull()) {
            return null;
        }
        double playerX = player.z();
        double playerY = player.N();
        double playerZ = player.h();
        Vec3 eyePosition = Vec3.create(playerX, playerY + (double)player.X(), playerZ);
        Vec3 anchorAimPoint = this.findBestAnchorFace(player, null);
        if (anchorAimPoint == null) {
            return null;
        }
        double deltaX = anchorAimPoint.getX() - playerX;
        double deltaY = anchorAimPoint.getY() - playerY;
        double deltaZ = anchorAimPoint.getZ() - playerZ;
        double distance = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
        if (distance < 1.5) {
            return null;
        }
        double directionX = deltaX / distance;
        double directionY = deltaY / distance;
        double directionZ = deltaZ / distance;
        HashSet<Long> visitedPositions = new HashSet<Long>();
        ArrayList<BlockData> candidateBlocks = new ArrayList<BlockData>();
        for (double offset = 0.8; offset < distance - 0.5; offset += 0.4) {
            int blockX = (int)Math.floor(playerX + directionX * offset);
            int blockY = (int)Math.floor(playerY + directionY * offset);
            int blockZ = (int)Math.floor(playerZ + directionZ * offset);
            long packedPosition = ((long)blockX & 0x3FFFFFFL) << 38
                    | ((long)blockY & 0xFFFL) << 26
                    | (long)blockZ & 0x3FFFFFFL;
            if (!visitedPositions.add(packedPosition)
                    || blockX == this.anchorPos.getX() && blockY == this.anchorPos.getY()
                    && blockZ == this.anchorPos.getZ()) continue;
            candidateBlocks.add(new BlockData(blockX, blockY, blockZ));
        }
        AnchorObstructionPlacementCandidate bestCandidate = null;
        float bestVisibilityRatio = 0.0f;
        AxisAlignedBB playerBounds = player.R$src$Lgg_vape_wrapper_impl_AxisAlignedBB_$r19dfl();
        for (BlockData candidateBlock : candidateBlocks) {
            Block block = world.getBlockByPos(candidateBlock.D(), candidateBlock.B(), candidateBlock.G());
            if (block.isNull() || !BlockUtil.u(block)
                    || !ClutchPlacementPathUtils.isPlacementSpaceClear(world, player, candidateBlock)) continue;
            AxisAlignedBB candidateBounds = AxisAlignedBB.create(
                    candidateBlock.D(), candidateBlock.B(), candidateBlock.G(),
                    (double)candidateBlock.D() + 1.0, (double)candidateBlock.B() + 1.0,
                    (double)candidateBlock.G() + 1.0);
            if (playerBounds.isNotNull() && candidateBounds.isNotNull()
                    && playerBounds.intersects(candidateBounds)) continue;
            EnumFacing[] supportFacing = new EnumFacing[1];
            BlockData[] supportBlock = new BlockData[1];
            if (!this.findAdjacentSupport(world, candidateBlock, supportFacing, supportBlock)
                    || this.isAnchorFullyVisible(eyePosition, candidateBlock)) continue;
            if (!this.isBlockPlacementValid(player, BlockPos.d(supportBlock[0]), supportFacing[0],
                    BlockPos.d(candidateBlock))) {
                continue;
            }
            Vec3 visibleAimPoint = this.findBestAnchorFace(player, candidateBlock);
            if (visibleAimPoint == null) continue;
            float visibilityRatio = this.computeVisibilityRatio(visibleAimPoint, candidateBlock, player);
            if (visibilityRatio >= 0.15f) {
                return new AnchorObstructionPlacementCandidate(
                        candidateBlock, supportBlock[0], supportFacing[0]);
            }
            if (visibilityRatio <= bestVisibilityRatio) continue;
            bestVisibilityRatio = visibilityRatio;
            bestCandidate = new AnchorObstructionPlacementCandidate(
                    candidateBlock, supportBlock[0], supportFacing[0]);
        }
        return bestCandidate;
    }

    private boolean isAnchorPresent() {
        if (this.anchorPos == null || this.anchorPos.isNull()) {
            return false;
        }
        String blockName = Minecraft.thePlayer().getWorld().getBlockByPos(this.anchorPos.getX(), this.anchorPos.getY(), this.anchorPos.getZ()).U();
        return blockName != null && blockName.toLowerCase().contains("respawn_anchor");
    }

    private boolean findAdjacentSupport(World world, BlockData candidateBlock,
                                        EnumFacing[] supportFacing, BlockData[] supportBlock) {
        int[][] offsets = new int[][]{{0, -1, 0}, {0, 1, 0}, {-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1}};
        EnumFacing[] facings = new EnumFacing[]{EnumFacing.F$src$Lgg_vape_wrapper_impl_EnumFacing_$glfxl5(), EnumFacing.B(), EnumFacing.g$src$Lgg_vape_wrapper_impl_EnumFacing_$1ii8mzu(), EnumFacing.X(), EnumFacing.M(), EnumFacing.w()};
        for (int index = 0; index < offsets.length; ++index) {
            int supportX = candidateBlock.D() + offsets[index][0];
            int supportY = candidateBlock.B() + offsets[index][1];
            int supportZ = candidateBlock.G() + offsets[index][2];
            Block block = world.getBlockByPos(supportX, supportY, supportZ);
            if (!block.isNotNull() || !BlockUtil.b(block) || BlockUtil.u(block)) continue;
            if (this.anchorPos != null && !this.anchorPos.isNull()
                    && supportX == this.anchorPos.getX() && supportY == this.anchorPos.getY()
                    && supportZ == this.anchorPos.getZ()) continue;
            String supportName = block.U();
            if (supportName != null && supportName.toLowerCase().contains("respawn_anchor")) continue;
            supportBlock[0] = new BlockData(supportX, supportY, supportZ);
            supportFacing[0] = facings[index];
            return true;
        }
        return false;
    }
}
