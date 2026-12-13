package dev.travelboy.travelersrailways.stock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * One car of a Traveler's Railways train: one block of train length. A ready-made car is one block wide and up to two
 * high; a built car carries up to seven blocks in a T: one on the frame, then two rows of three above it.
 * The leading car of a train moves with ordinary minecart rail physics (so every station, signal, junction and curve
 * of the mod works with it); the other cars are placed on the leader's path by {@link Train}.
 */
public class TrainCar extends AbstractMinecart implements Container {
    private static final EntityDataAccessor<Integer> DATA_PART = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);
    /** The blocks of a built car, see {@link #SLOT_LATERAL} and {@link #SLOT_HEIGHT}. */
    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<BlockState>[] DATA_BLOCKS = new EntityDataAccessor[7];
    static {
        for (int i = 0; i < 7; i++) DATA_BLOCKS[i] = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BLOCK_STATE);
    }
    /** The right-hand side of a built car when it was assembled (2D direction index); its side blocks sit along it. */
    private static final EntityDataAccessor<Integer> DATA_SIDE = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_YAW = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PITCH = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BASE_YAW = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_GAP = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_LIT = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_STYLE = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);
    /** A modpack's own vehicle this car belongs to (its id, see {@link StockVariant}), or "" for the standard one. */
    private static final EntityDataAccessor<String> DATA_VARIANT = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.STRING);

    @Nullable UUID trainId;
    UUID vehicleId = UUID.randomUUID();
    private NonNullList<ItemStack> items = NonNullList.withSize(0, ItemStack.EMPTY);
    /**
     * Where each of a built car's seven blocks sits: 0 on the frame; 1-3 the row above it (left, middle, right);
     * 4-6 the row above that. Lateral is in blocks to the right of the way the train faced when it was built.
     */
    public static final int SLOTS = 7;
    public static final int[] SLOT_LATERAL = {0, -1, 0, 1, -1, 0, 1};
    public static final int[] SLOT_HEIGHT = {1, 2, 2, 2, 3, 3, 3};
    /** Block entity data of each block of a built car (restored when the train is taken apart). */
    final CompoundTag[] blockData = new CompoundTag[SLOTS];
    /** How many inventory slots each block had; their items are in this car's slots while assembled, each block's
     * share rounded up to whole rows of nine. */
    final int[] blockSlots = new int[SLOTS];
    /** Server only: furnaces and the like on this car, working while it rolls (saved back into blockData). */
    final net.minecraft.world.level.block.entity.BlockEntity[] live = new net.minecraft.world.level.block.entity.BlockEntity[SLOTS];
    int burn, burnMax;
    /** Faces the back of its train (a vehicle that was coupled the other way round). */
    boolean flipped;

    // client-side smoothing of the rotation
    public float clientYaw, clientYawO, clientPitch, clientPitchO;
    /** Client only: distance this car has rolled along its own length axis, for turning the wheels. */
    public double wheelDist, wheelDistO;
    private boolean clientInit;

    public TrainCar(EntityType<? extends TrainCar> type, Level level) {
        super(type, level);
    }

    public static TrainCar create(ServerLevel level, CarPart part, Vec3 pos) {
        TrainCar car = new TrainCar(StockRegistry.TRAIN_CAR.get(), level);
        car.setPart(part);
        car.setPos(pos.x, pos.y, pos.z);
        car.xo = pos.x;
        car.yo = pos.y;
        car.zo = pos.z;
        return car;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_PART, 0);
        for (EntityDataAccessor<BlockState> d : DATA_BLOCKS) entityData.define(d, Blocks.AIR.defaultBlockState());
        entityData.define(DATA_SIDE, Direction.SOUTH.get2DDataValue());
        entityData.define(DATA_YAW, 0f);
        entityData.define(DATA_PITCH, 0f);
        entityData.define(DATA_BASE_YAW, 0f);
        entityData.define(DATA_GAP, 0f);
        entityData.define(DATA_LIT, false);
        entityData.define(DATA_STYLE, 0);
        entityData.define(DATA_VARIANT, "");
    }

    // ------------------------------------------------------------------ data

    /** How this car looks (see {@link StockStyle}). */
    public int style() {
        return entityData.get(DATA_STYLE);
    }

    public void setStyle(int style) {
        entityData.set(DATA_STYLE, style);
    }

    /** The modpack's own vehicle this car belongs to, or null for a standard one (or one no longer defined). */
    @org.jetbrains.annotations.Nullable
    public StockVariant variant() {
        StockVariant v = StockVariants.get(entityData.get(DATA_VARIANT));
        return v != null && v.kind == part().kind() ? v : null;
    }

    public void setVariant(@org.jetbrains.annotations.Nullable StockVariant variant) {
        entityData.set(DATA_VARIANT, variant == null ? "" : variant.id.toString());
    }

    /** The item of this car's vehicle: the modpack's own, or the standard one. */
    private Item stockItem(StockKind kind) {
        StockVariant v = variant();
        return v != null && v.item() != null ? v.item() : kind.item();
    }

    /** The item this car's vehicle drops when picked up, keeping its look. */
    public ItemStack vehicleItem() {
        StockKind kind = part().kind();
        return kind == null ? new ItemStack(StockRegistry.TRAIN_FRAME.get()) : StockStyle.set(new ItemStack(stockItem(kind)), style());
    }

    public CarPart part() {
        return CarPart.byId(entityData.get(DATA_PART));
    }

    void setPart(CarPart part) {
        entityData.set(DATA_PART, part.ordinal());
        if (part != CarPart.FRAME) items = NonNullList.withSize(part.slots, ItemStack.EMPTY);
    }

    public BlockState block(int slot) {
        return entityData.get(DATA_BLOCKS[slot]);
    }

    /** The block on the frame. */
    public BlockState lower() {
        return block(0);
    }

    /** The middle block of the row above the frame. */
    public BlockState upper() {
        return block(2);
    }

    public void setBlock(int slot, BlockState state) {
        entityData.set(DATA_BLOCKS[slot], state);
    }

    /** The side the side blocks of a built car stand on (to the right, as it faced when built). */
    public Direction side() {
        return Direction.from2DDataValue(entityData.get(DATA_SIDE));
    }

    void setSide(Direction side) {
        entityData.set(DATA_SIDE, side.get2DDataValue());
    }

    /** True if this built car has blocks beside or above its middle column (it is wider or taller than one block). */
    public boolean wide() {
        for (int i = 1; i < SLOTS; i++) if (i != 2 && !block(i).isAir()) return true;
        return false;
    }

    static int rows(int slots) {
        return (slots + 8) / 9 * 9;
    }

    /** First of this car's slots holding the items of block {@code slot}. */
    public int regionStart(int slot) {
        int start = 0;
        for (int i = 0; i < slot; i++) start += rows(blockSlots[i]);
        return start;
    }

    /** Sets which blocks carry inventories and their contents (one list per block, in block order). */
    void setCargo(int[] slotsPerBlock, List<List<ItemStack>> contents) {
        System.arraycopy(slotsPerBlock, 0, blockSlots, 0, SLOTS);
        int size = 0;
        for (int n : slotsPerBlock) size += rows(n);
        items = NonNullList.withSize(size, ItemStack.EMPTY);
        for (int b = 0; b < SLOTS; b++) {
            int start = regionStart(b);
            List<ItemStack> list = b < contents.size() ? contents.get(b) : List.of();
            for (int i = 0; i < list.size() && i < blockSlots[b]; i++) items.set(start + i, list.get(i));
        }
    }

    NonNullList<ItemStack> items() {
        return items;
    }

    public float yaw() {
        return entityData.get(DATA_YAW);
    }

    public float pitch() {
        return entityData.get(DATA_PITCH);
    }

    public float baseYaw() {
        return entityData.get(DATA_BASE_YAW);
    }

    void setBaseYaw(float yaw) {
        entityData.set(DATA_BASE_YAW, Mth.wrapDegrees(yaw));
    }

    void flip() {
        flipped = !flipped;
        setBaseYaw(baseYaw() + 180);
    }

    public float gap() {
        return entityData.get(DATA_GAP);
    }

    void setGap(float gap) {
        if (Math.abs(gap() - gap) > 1.0E-3) entityData.set(DATA_GAP, gap);
    }

    void setOrientation(float yaw, float pitch) {
        if (Math.abs(Mth.wrapDegrees(yaw() - yaw)) > 0.05f) entityData.set(DATA_YAW, Mth.wrapDegrees(yaw));
        if (Math.abs(pitch() - pitch) > 0.05f) entityData.set(DATA_PITCH, pitch);
    }

    public boolean lit() {
        return entityData.get(DATA_LIT);
    }

    void setLit(boolean lit) {
        if (lit != lit()) entityData.set(DATA_LIT, lit);
    }

    @Nullable
    public UUID trainId() {
        return trainId;
    }

    public UUID vehicleId() {
        return vehicleId;
    }

    @Nullable
    public Train train() {
        if (!(level() instanceof ServerLevel server) || trainId == null) return null;
        return TrainRegistry.get(server).train(trainId);
    }

    /** True for the driver's place: the cab of a steam locomotive, or a built car carrying Train Controls. */
    public boolean hasControls() {
        CarPart p = part();
        if (p == CarPart.LOCO_CAB) return true;
        if (p != CarPart.FRAME) return false;
        for (int i = 0; i < SLOTS; i++) if (block(i).getBlock() instanceof TrainControlsBlock) return true;
        return false;
    }

    /** True if this car's storage is cargo (counted by station conditions and comparators); fuel stores are not. */
    public boolean isCargo() {
        CarPart p = part();
        return p == CarPart.WAGON || (p == CarPart.FRAME && !items.isEmpty());
    }

    /** How far a built car's blocks sit above its rails: the deck stands on the wheels. */
    public static final double FRAME_RAISE = 0.25;

    /** Seat height above the rail, or 0 if nobody can ride this car. */
    public double seatHeight() {
        CarPart p = part();
        if (p != CarPart.FRAME) return p.seat;
        double lowerSeat = seatTop(lower());
        if (lowerSeat > 0) return FRAME_RAISE + 0.0625 + lowerSeat - 0.1;
        if (lower().isAir()) {
            double upperSeat = seatTop(upper());
            if (upperSeat > 0) return FRAME_RAISE + 1.0625 + upperSeat - 0.1;
            return FRAME_RAISE + 0.0625; // an empty flatbed: sit on the deck
        }
        return 0;
    }

    private static double seatTop(BlockState s) {
        if (s.getBlock() instanceof StairBlock) return 0.5;
        if (s.getBlock() instanceof SlabBlock) return s.getValue(SlabBlock.TYPE) == SlabType.BOTTOM ? 0.5 : 0;
        if (s.getBlock() instanceof TrainControlsBlock) return 0.25;
        return 0;
    }

    // ------------------------------------------------------------------ minecart behaviour

    @Override
    public Type getMinecartType() {
        return Type.RIDEABLE;
    }

    @Override
    public boolean canBeRidden() {
        return false; // never picks up mobs; players get in with right-click
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(Entity entity) {
        // trains are moved only by their own engine
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public boolean isPoweredCart() {
        return hasControls() || part() == CarPart.LOCO_FRONT;
    }

    @Override
    protected Item getDropItem() {
        StockKind kind = part().kind();
        return kind == null ? StockRegistry.TRAIN_FRAME.get() : stockItem(kind);
    }

    @Override
    public ItemStack getPickResult() {
        return vehicleItem();
    }

    @Override
    public void moveMinecartOnRail(BlockPos pos) {
        // like vanilla, but a train is not slowed down by having a passenger
        double max = getMaxSpeedWithRail();
        Vec3 v = getDeltaMovement();
        move(MoverType.SELF, new Vec3(Mth.clamp(v.x, -max, max), 0.0, Mth.clamp(v.z, -max, max)));
    }

    @Override
    public double getPassengersRidingOffset() {
        return seatHeight() - 0.1875;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && seatHeight() > 0;
    }

    @Override
    public void tick() {
        if (level().isClientSide) {
            super.tick();
            clientTick();
            return;
        }
        Train t = train();
        if (t == null) {
            TrainRegistry.get((ServerLevel) level()).adopt(this);
            t = train();
        }
        if (part() == CarPart.FRAME) CarWorkstations.tick(this);
        if (t != null && t.runsPhysics(this)) {
            super.tick();
        } else {
            if (getHurtTime() > 0) setHurtTime(getHurtTime() - 1);
            if (getDamage() > 0) setDamage(getDamage() - 1);
            checkBelowWorld();
        }
    }

    private void clientTick() {
        float yaw = yaw(), pitch = pitch();
        if (!clientInit) {
            clientYaw = clientYawO = yaw;
            clientPitch = clientPitchO = pitch;
            clientInit = true;
        }
        clientYawO = clientYaw;
        clientPitchO = clientPitch;
        // roll the wheels by the distance moved along the car's own front direction (model +X)
        wheelDistO = wheelDist;
        // (built cars' wheels are drawn along the track itself, not turned by baseYaw: see TrainCarRenderer)
        double t = Math.toRadians((part() == CarPart.FRAME ? 0 : baseYaw()) - clientYaw);
        double moved = (getX() - xo) * Math.cos(t) - (getZ() - zo) * Math.sin(t);
        double horizontal = Math.sqrt((getX() - xo) * (getX() - xo) + (getZ() - zo) * (getZ() - zo));
        if (horizontal < 2) wheelDist += Math.copySign(Math.hypot(horizontal, getY() - yo), moved);
        // ease towards the synced rotation over a couple of ticks, the same way positions are interpolated
        clientYaw = clientYaw + Mth.wrapDegrees(yaw - clientYaw) * 0.5f;
        clientPitch = clientPitch + (pitch - clientPitch) * 0.5f;
        if (part() == CarPart.LOCO_FRONT && lit() && random.nextInt(3) == 0) {
            double r = Math.toRadians(yaw);
            double fx = Math.cos(r), fz = Math.sin(r);
            if (dev.travelboy.travelersrailways.config.RailClientConfig.SMOKE.get())
                level().addParticle(random.nextInt(4) == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CAMPFIRE_COSY_SMOKE,
                getX() + fx * 0.3, getY() + 2.05, getZ() + fz * 0.3, 0, 0.05, 0);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) return true;
        if (isInvulnerableTo(source)) return false;
        if (part() == CarPart.FRAME) {
            if (source.getEntity() instanceof Player p)
                p.displayClientMessage(Component.translatable("travelersrailways.train.take_apart_hint"), true);
            return false;
        }
        setHurtDir(-getHurtDir());
        setHurtTime(10);
        markHurt();
        setDamage(getDamage() + amount * 10.0F);
        gameEvent(GameEvent.ENTITY_DAMAGE, source.getEntity());
        boolean creative = source.getEntity() instanceof Player p && p.getAbilities().instabuild;
        if (creative || getDamage() > 40.0F) TrainRegistry.get((ServerLevel) level()).breakVehicle(this, !creative);
        return true;
    }

    @Override
    public void remove(RemovalReason reason) {
        boolean wasRemoved = isRemoved();
        super.remove(reason);
        if (!wasRemoved && reason.shouldDestroy() && level() instanceof ServerLevel server) {
            TrainRegistry.get(server).carRemoved(this);
        }
    }

    // ------------------------------------------------------------------ interaction

    @Override
    public InteractionResult interactAt(Player player, Vec3 hit, InteractionHand hand) {
        if (part() != CarPart.FRAME) return InteractionResult.PASS;
        if (player.getItemInHand(hand).getItem() instanceof CouplerItem || player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (player.getItemInHand(hand).is(net.minecraft.world.item.Items.NAME_TAG)) return InteractionResult.PASS; // names the train
        if (level().isClientSide) return InteractionResult.SUCCESS;
        // the click may have been given to a neighbouring car (wide cars can be clicked from around them): the
        // block the player is actually looking at decides, on whichever car it is
        TrainCar target = this;
        int slot = -1;
        double bestT = Double.MAX_VALUE;
        for (TrainCar c : level().getEntitiesOfClass(TrainCar.class, getBoundingBox().inflate(4))) {
            if (c.part() != CarPart.FRAME) continue;
            double[] aim = c.aimed(player);
            if (aim != null && aim[1] < bestT) {
                bestT = aim[1];
                target = c;
                slot = (int) aim[0];
            }
        }
        if (slot < 0) slot = clickedSlot(hit);
        return target.useSlot(player, hand, slot);
    }

    /** Right-click on block {@code slot} of this built car: open it, work it, or get on. */
    InteractionResult useSlot(Player player, InteractionHand hand, int slot) {
        BlockState clicked = block(slot);
        if (CarWorkstations.use(this, player, hand, slot)) return InteractionResult.CONSUME;
        // only a block that is itself a storage opens one (a lantern on a barrel is not the barrel)
        if (blockSlots[slot] > 0 && !(clicked.getBlock() instanceof TrainControlsBlock) && seatTop(clicked) == 0) {
            openBlockInventory(player, slot);
            return InteractionResult.CONSUME;
        }
        ride(player);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof CouplerItem) return CouplerItem.useOnCar(player, stack, this);
        if (stack.is(net.minecraft.world.item.Items.NAME_TAG) && stack.hasCustomHoverName()) {
            if (!dev.travelboy.travelersrailways.config.RailConfig.TRAIN_NAMING.get()) return InteractionResult.PASS;
            if (level().isClientSide) return InteractionResult.SUCCESS;
            Train t = train();
            if (t == null) return InteractionResult.PASS;
            String name = dev.travelboy.travelersrailways.api.RailEvents.naming((ServerLevel) level(), this, stack.getHoverName().getString(), player);
            if (name == null) return InteractionResult.CONSUME;
            t.setName(name);
            if (!player.getAbilities().instabuild) stack.shrink(1);
            player.displayClientMessage(Component.translatable("travelersrailways.train.named", t.name()), true);
            return InteractionResult.CONSUME;
        }
        if (level().isClientSide) return InteractionResult.SUCCESS;
        CarPart part = part();
        if (player.isSecondaryUseActive()) {
            Train t = train();
            if (part == CarPart.FRAME) {
                if (t != null) TrainAssembly.requestDisassembly((ServerLevel) level(), t, player);
                return InteractionResult.CONSUME;
            }
            if (part == CarPart.LOCO_CAB) {
                openInventory(player, Component.translatable("travelersrailways.train.firebox"));
                return InteractionResult.CONSUME;
            }
        }
        if ((part == CarPart.LOCO_CAB || part == CarPart.TENDER) && Fuel.isFuel(stack)) {
            ItemStack rest = Fuel.insert(this, stack.copy());
            if (rest.getCount() != stack.getCount()) {
                if (!player.getAbilities().instabuild) player.setItemInHand(hand, rest);
                return InteractionResult.CONSUME;
            }
        }
        if (part == CarPart.TENDER || part == CarPart.WAGON) {
            openInventory(player, getDisplayName());
            return InteractionResult.CONSUME;
        }
        if (part == CarPart.FRAME && !items.isEmpty() && seatHeight() == 0) {
            for (int i = 0; i < SLOTS; i++) if (blockSlots[i] > 0) {
                openBlockInventory(player, i);
                return InteractionResult.CONSUME;
            }
        }
        return ride(player);
    }

    private InteractionResult ride(Player player) {
        if (seatHeight() <= 0) return InteractionResult.PASS;
        if (isVehicle()) return InteractionResult.PASS;
        if (player.isPassenger()) return InteractionResult.PASS;
        return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    /**
     * Which block of a built car a click at {@code hit} (relative to the car) is on. A click on empty space picks the
     * nearest block that is there.
     */
    public int clickedSlot(Vec3 hit) {
        double a = Math.toRadians(baseYaw() - yaw());
        // undo the car's turn since it was built: the blocks keep the layout they were built with
        double lx = hit.x * Math.cos(a) - hit.z * Math.sin(a);
        double lz = hit.x * Math.sin(a) + hit.z * Math.cos(a);
        Direction side = side();
        double lateral = lx * side.getStepX() + lz * side.getStepZ();
        double up = hit.y - 0.0625 - FRAME_RAISE;
        int best = 0;
        double bestDist = Double.MAX_VALUE;
        for (int i = 0; i < SLOTS; i++) {
            if (block(i).isAir()) continue;
            double dl = lateral - SLOT_LATERAL[i], dh = up - (SLOT_HEIGHT[i] - 0.5);
            double d = dl * dl + dh * dh;
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        return best;
    }

    /**
     * The block of a built car the player is looking at: their line of sight is traced through each of the car's
     * blocks and the first one it enters wins. (The click point Minecraft reports is not enough: wide cars can be
     * clicked from up to 1.4 blocks around them, and from that close the reported point is the player's own eye.)
     */
    public int aimedSlot(Player player, Vec3 hit) {
        double[] aim = aimed(player);
        return aim != null ? (int) aim[0] : clickedSlot(hit);
    }

    /** {slot, distance} of the first of this car's blocks along the player's line of sight, or null if none. */
    @Nullable
    public double[] aimed(Player player) {
        Vec3 eye = player.getEyePosition().subtract(position());
        Vec3 look = player.getViewVector(1.0f);
        double a = Math.toRadians(baseYaw() - yaw());
        double cos = Math.cos(a), sin = Math.sin(a);
        // into the layout the car was built with: x along the built side, y up, z the other way
        Direction side = side();
        double sx = side.getStepX(), sz = side.getStepZ();
        double ox = eye.x * cos - eye.z * sin, oz = eye.x * sin + eye.z * cos;
        double dx = look.x * cos - look.z * sin, dz = look.x * sin + look.z * cos;
        double oLat = ox * sx + oz * sz, oAlong = -ox * sz + oz * sx;
        double dLat = dx * sx + dz * sz, dAlong = -dx * sz + dz * sx;
        double base = 0.0625 + FRAME_RAISE;
        int best = -1;
        double bestT = Double.MAX_VALUE;
        for (int i = 0; i < SLOTS; i++) {
            if (block(i).isAir()) continue;
            double[] lo = {SLOT_LATERAL[i] - 0.5, base + SLOT_HEIGHT[i] - 1, -0.5};
            double[] hi = {SLOT_LATERAL[i] + 0.5, base + SLOT_HEIGHT[i], 0.5};
            double[] o = {oLat, eye.y, oAlong}, d = {dLat, look.y, dAlong};
            double tMin = 0, tMax = 8;
            boolean miss = false;
            for (int k = 0; k < 3 && !miss; k++) {
                if (Math.abs(d[k]) < 1.0E-9) {
                    if (o[k] < lo[k] || o[k] > hi[k]) miss = true;
                    continue;
                }
                double t1 = (lo[k] - o[k]) / d[k], t2 = (hi[k] - o[k]) / d[k];
                tMin = Math.max(tMin, Math.min(t1, t2));
                tMax = Math.min(tMax, Math.max(t1, t2));
                if (tMin > tMax) miss = true;
            }
            if (!miss && tMin < bestT) {
                bestT = tMin;
                best = i;
            }
        }
        return best >= 0 ? new double[]{best, bestT} : null;
    }

    /** Opens the inventory of one block on a built car (a chest, a barrel, a hopper...). */
    private void openBlockInventory(Player player, int slot) {
        int size = rows(blockSlots[slot]);
        if (size == 0) return;
        int rowCount = Math.min(6, size / 9);
        MenuType<ChestMenu> type = switch (rowCount) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
        };
        Container view = new CarStorageView(this, regionStart(slot), rowCount * 9);
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new ChestMenu(type, id, inv, view, rowCount), block(slot).getBlock().getName()));
    }

    /** Wide and tall built cars can be clicked anywhere on their blocks, not only on the middle column. */
    @Override
    public float getPickRadius() {
        return part() == CarPart.FRAME && wide() ? 1.4f : 0f;
    }

    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return part() == CarPart.FRAME && wide() ? super.getBoundingBoxForCulling().inflate(1.5) : super.getBoundingBoxForCulling();
    }

    private void openInventory(Player player, Component title) {
        int rows = Math.max(1, Math.min(6, items.size() / 9));
        if (items.size() < 9) return;
        MenuType<ChestMenu> type = switch (rows) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
        };
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new ChestMenu(type, id, inv, this, rows), title));
    }

    // ------------------------------------------------------------------ inventory

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : items) if (!s.isEmpty()) return false;
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < items.size() ? items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        return ContainerHelper.removeItem(items, slot, amount);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot >= 0 && slot < items.size()) items.set(slot, stack);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        CarPart p = part();
        if (p == CarPart.TENDER || p == CarPart.LOCO_CAB) return Fuel.isFuel(stack);
        return true;
    }

    @Override
    public void setChanged() {
    }

    @Override
    public boolean stillValid(Player player) {
        return !isRemoved() && player.distanceToSqr(this) < 64;
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    // ------------------------------------------------------------------ capabilities

    private net.minecraftforge.common.util.LazyOptional<net.minecraftforge.items.IItemHandler> itemHandler =
        net.minecraftforge.common.util.LazyOptional.of(() -> new net.minecraftforge.items.wrapper.InvWrapper(this));

    @Override
    public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(net.minecraftforge.common.capabilities.Capability<T> cap, @Nullable net.minecraft.core.Direction side) {
        if (cap == net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER && !isRemoved()) {
            if (items.isEmpty()) return net.minecraftforge.common.util.LazyOptional.empty();
            return itemHandler.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Part", part().ordinal());
        if (trainId != null) tag.putUUID("Train", trainId);
        tag.putUUID("Vehicle", vehicleId);
        tag.putFloat("TrainYaw", yaw());
        tag.putFloat("TrainPitch", pitch());
        tag.putFloat("BaseYaw", baseYaw());
        CarWorkstations.flush(this);
        net.minecraft.nbt.ListTag blockList = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < SLOTS; i++) {
            CompoundTag b = new CompoundTag();
            b.put("State", NbtUtils.writeBlockState(block(i)));
            if (blockData[i] != null) b.put("Data", blockData[i]);
            if (blockSlots[i] > 0) b.putInt("Slots", blockSlots[i]);
            blockList.add(b);
        }
        tag.put("Blocks", blockList);
        tag.putInt("Side", entityData.get(DATA_SIDE));
        tag.putInt("Size", items.size());
        ContainerHelper.saveAllItems(tag, items);
        tag.putInt("Burn", burn);
        tag.putInt("BurnMax", burnMax);
        tag.putBoolean("Flipped", flipped);
        if (style() != 0) tag.putInt("Style", style());
        if (!entityData.get(DATA_VARIANT).isEmpty()) tag.putString("Variant", entityData.get(DATA_VARIANT));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DATA_PART, tag.getInt("Part"));
        trainId = tag.hasUUID("Train") ? tag.getUUID("Train") : null;
        if (tag.hasUUID("Vehicle")) vehicleId = tag.getUUID("Vehicle");
        entityData.set(DATA_YAW, tag.getFloat("TrainYaw"));
        entityData.set(DATA_PITCH, tag.getFloat("TrainPitch"));
        entityData.set(DATA_BASE_YAW, tag.getFloat("BaseYaw"));
        var blocks = level().holderLookup(Registries.BLOCK);
        java.util.Arrays.fill(blockData, null);
        java.util.Arrays.fill(blockSlots, 0);
        int size = Math.max(0, Math.min(SLOTS * 54, tag.getInt("Size")));
        if (tag.contains("Blocks")) {
            net.minecraft.nbt.ListTag list = tag.getList("Blocks", net.minecraft.nbt.Tag.TAG_COMPOUND);
            for (int k = 0; k < SLOTS && k < list.size(); k++) {
                CompoundTag b = list.getCompound(k);
                entityData.set(DATA_BLOCKS[k], NbtUtils.readBlockState(blocks, b.getCompound("State")));
                blockData[k] = b.contains("Data") ? b.getCompound("Data") : null;
                blockSlots[k] = b.getInt("Slots");
            }
            if (tag.contains("Side")) entityData.set(DATA_SIDE, tag.getInt("Side"));
            items = NonNullList.withSize(size, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag, items);
        } else {
            // a built car saved before cars had seven blocks: its two blocks are the frame block and the one above
            entityData.set(DATA_BLOCKS[0], NbtUtils.readBlockState(blocks, tag.getCompound("Lower")));
            entityData.set(DATA_BLOCKS[2], NbtUtils.readBlockState(blocks, tag.getCompound("Upper")));
            blockData[0] = tag.contains("LowerData") ? tag.getCompound("LowerData") : null;
            blockData[2] = tag.contains("UpperData") ? tag.getCompound("UpperData") : null;
            NonNullList<ItemStack> old = NonNullList.withSize(size, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag, old);
            if (part() == CarPart.FRAME) {
                int lowerSlots = tag.getInt("LowerSlots"), upperSlots = tag.getInt("UpperSlots");
                int[] counts = new int[SLOTS];
                counts[0] = lowerSlots;
                counts[2] = upperSlots;
                List<List<ItemStack>> contents = new java.util.ArrayList<>();
                for (int k = 0; k < SLOTS; k++) contents.add(new java.util.ArrayList<>());
                for (int k = 0; k < lowerSlots && k < old.size(); k++) contents.get(0).add(old.get(k));
                for (int k = 0; k < upperSlots && lowerSlots + k < old.size(); k++) contents.get(2).add(old.get(lowerSlots + k));
                setCargo(counts, contents);
            } else items = old;
        }
        burn = tag.getInt("Burn");
        burnMax = tag.getInt("BurnMax");
        flipped = tag.getBoolean("Flipped");
        entityData.set(DATA_STYLE, tag.getInt("Style"));
        entityData.set(DATA_VARIANT, tag.getString("Variant"));
    }
}
