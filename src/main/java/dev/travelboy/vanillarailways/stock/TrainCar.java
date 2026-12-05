package dev.travelboy.vanillarailways.stock;

import net.minecraft.core.BlockPos;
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

import java.util.UUID;

/**
 * One car of a Vanilla Railways train: one block of train length, one block wide and up to two blocks high.
 * The leading car of a train moves with ordinary minecart rail physics (so every station, signal, junction and curve
 * of the mod works with it); the other cars are placed on the leader's path by {@link Train}.
 */
public class TrainCar extends AbstractMinecart implements Container {
    private static final EntityDataAccessor<Integer> DATA_PART = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockState> DATA_LOWER = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<BlockState> DATA_UPPER = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Float> DATA_YAW = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PITCH = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BASE_YAW = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_GAP = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_LIT = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_STYLE = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);

    @Nullable UUID trainId;
    UUID vehicleId = UUID.randomUUID();
    private NonNullList<ItemStack> items = NonNullList.withSize(0, ItemStack.EMPTY);
    /** Block entity data of the lower and upper block of a built car (restored when the train is taken apart). */
    @Nullable CompoundTag lowerData, upperData;
    /** Which of the built car's blocks had an inventory (their items are in this car's slots while assembled). */
    int lowerSlots, upperSlots;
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
        entityData.define(DATA_LOWER, Blocks.AIR.defaultBlockState());
        entityData.define(DATA_UPPER, Blocks.AIR.defaultBlockState());
        entityData.define(DATA_YAW, 0f);
        entityData.define(DATA_PITCH, 0f);
        entityData.define(DATA_BASE_YAW, 0f);
        entityData.define(DATA_GAP, 0f);
        entityData.define(DATA_LIT, false);
        entityData.define(DATA_STYLE, 0);
    }

    // ------------------------------------------------------------------ data

    /** How this car looks (see {@link StockStyle}). */
    public int style() {
        return entityData.get(DATA_STYLE);
    }

    public void setStyle(int style) {
        entityData.set(DATA_STYLE, style);
    }

    /** The item this car's vehicle drops when picked up, keeping its look. */
    public ItemStack vehicleItem() {
        StockKind kind = part().kind();
        return kind == null ? new ItemStack(StockRegistry.TRAIN_FRAME.get()) : StockStyle.set(new ItemStack(kind.item()), style());
    }

    public CarPart part() {
        return CarPart.byId(entityData.get(DATA_PART));
    }

    void setPart(CarPart part) {
        entityData.set(DATA_PART, part.ordinal());
        if (part != CarPart.FRAME) items = NonNullList.withSize(part.slots, ItemStack.EMPTY);
    }

    public BlockState lower() {
        return entityData.get(DATA_LOWER);
    }

    public BlockState upper() {
        return entityData.get(DATA_UPPER);
    }

    void setBlocks(BlockState lower, BlockState upper) {
        entityData.set(DATA_LOWER, lower);
        entityData.set(DATA_UPPER, upper);
    }

    void setCargoSlots(int lowerSlots, int upperSlots, NonNullList<ItemStack> contents) {
        this.lowerSlots = lowerSlots;
        this.upperSlots = upperSlots;
        int size = lowerSlots + upperSlots;
        int rounded = size == 0 ? 0 : Math.min(54, ((size + 8) / 9) * 9);
        items = NonNullList.withSize(rounded, ItemStack.EMPTY);
        for (int i = 0; i < contents.size() && i < rounded; i++) items.set(i, contents.get(i));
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
        return p == CarPart.FRAME && (lower().getBlock() instanceof TrainControlsBlock || upper().getBlock() instanceof TrainControlsBlock);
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
        return kind == null ? StockRegistry.TRAIN_FRAME.get() : kind.item();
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
        double t = Math.toRadians(baseYaw() - clientYaw);
        double moved = (getX() - xo) * Math.cos(t) - (getZ() - zo) * Math.sin(t);
        double horizontal = Math.sqrt((getX() - xo) * (getX() - xo) + (getZ() - zo) * (getZ() - zo));
        if (horizontal < 2) wheelDist += Math.copySign(Math.hypot(horizontal, getY() - yo), moved);
        // ease towards the synced rotation over a couple of ticks, the same way positions are interpolated
        clientYaw = clientYaw + Mth.wrapDegrees(yaw - clientYaw) * 0.5f;
        clientPitch = clientPitch + (pitch - clientPitch) * 0.5f;
        if (part() == CarPart.LOCO_FRONT && lit() && random.nextInt(3) == 0) {
            double r = Math.toRadians(yaw);
            double fx = Math.cos(r), fz = Math.sin(r);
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
                p.displayClientMessage(Component.translatable("vanillarailways.train.take_apart_hint"), true);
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
        if (level().isClientSide) return InteractionResult.SUCCESS;
        // which of the two blocks was clicked
        boolean upperClicked = hit.y > 1.0625 + FRAME_RAISE;
        BlockState clicked = upperClicked ? upper() : lower();
        int slots = upperClicked ? upperSlots : lowerSlots;
        if (clicked.isAir()) { // clicked empty space: use the block that is there
            upperClicked = !upperClicked;
            clicked = upperClicked ? upper() : lower();
            slots = upperClicked ? upperSlots : lowerSlots;
        }
        // only a block that is itself a storage opens one (a lantern on a barrel is not the barrel)
        if (slots > 0 && !(clicked.getBlock() instanceof TrainControlsBlock) && seatTop(clicked) == 0) {
            openInventory(player, clicked.getBlock().getName());
            return InteractionResult.CONSUME;
        }
        ride(player);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof CouplerItem) return CouplerItem.useOnCar(player, stack, this);
        if (level().isClientSide) return InteractionResult.SUCCESS;
        CarPart part = part();
        if (player.isSecondaryUseActive()) {
            Train t = train();
            if (part == CarPart.FRAME) {
                if (t != null) TrainAssembly.requestDisassembly((ServerLevel) level(), t, player);
                return InteractionResult.CONSUME;
            }
            if (part == CarPart.LOCO_CAB) {
                openInventory(player, Component.translatable("vanillarailways.train.firebox"));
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
            openInventory(player, getDisplayName());
            return InteractionResult.CONSUME;
        }
        return ride(player);
    }

    private InteractionResult ride(Player player) {
        if (seatHeight() <= 0) return InteractionResult.PASS;
        if (isVehicle()) return InteractionResult.PASS;
        if (player.isPassenger()) return InteractionResult.PASS;
        return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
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
        tag.put("Lower", NbtUtils.writeBlockState(lower()));
        tag.put("Upper", NbtUtils.writeBlockState(upper()));
        if (lowerData != null) tag.put("LowerData", lowerData);
        if (upperData != null) tag.put("UpperData", upperData);
        tag.putInt("LowerSlots", lowerSlots);
        tag.putInt("UpperSlots", upperSlots);
        tag.putInt("Size", items.size());
        ContainerHelper.saveAllItems(tag, items);
        tag.putInt("Burn", burn);
        tag.putInt("BurnMax", burnMax);
        tag.putBoolean("Flipped", flipped);
        if (style() != 0) tag.putInt("Style", style());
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
        entityData.set(DATA_LOWER, NbtUtils.readBlockState(blocks, tag.getCompound("Lower")));
        entityData.set(DATA_UPPER, NbtUtils.readBlockState(blocks, tag.getCompound("Upper")));
        lowerData = tag.contains("LowerData") ? tag.getCompound("LowerData") : null;
        upperData = tag.contains("UpperData") ? tag.getCompound("UpperData") : null;
        lowerSlots = tag.getInt("LowerSlots");
        upperSlots = tag.getInt("UpperSlots");
        items = NonNullList.withSize(Math.max(0, Math.min(54, tag.getInt("Size"))), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items);
        burn = tag.getInt("Burn");
        burnMax = tag.getInt("BurnMax");
        flipped = tag.getBoolean("Flipped");
        entityData.set(DATA_STYLE, tag.getInt("Style"));
    }
}
