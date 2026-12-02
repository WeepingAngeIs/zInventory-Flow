package dev.anya.inventoryflow.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Binds a vanilla storage menu to a recent, observed interaction with its actual block.
 * Command-opened menus, entities, custom blocks and unrecognized layouts never obtain a token.
 * This is not proof against a server plugin that deliberately replaces a vanilla block's menu;
 * those server-specific semantics remain outside the client-only compatibility claim.
 */
public final class ContainerOriginGuard {
    private static final long OPEN_WINDOW_TICKS = 60;
    private static final double MAX_DISTANCE_SQUARED = 8.0 * 8.0;
    private static long ticks;
    private static Origin pending;
    private static Bound bound;

    private ContainerOriginGuard() {}

    /** Register at LOWEST priority, after other mods have decided whether block use is denied. */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getSide() != LogicalSide.CLIENT) return;
        Minecraft mc = Minecraft.getInstance();
        if (event.getEntity() != mc.player || event.getLevel() != mc.level) return;
        // Any newer block interaction invalidates the prior unopened token, including an unknown block.
        pending = null;
        if (event.isCanceled() || event.getUseBlock() == TriState.FALSE || mc.screen != null
                || mc.player == null || mc.level == null || mc.getConnection() == null
                || !mc.isWindowActive() || !mc.player.isAlive()) return;

        BlockPos position = event.getPos().immutable();
        if (!mc.level.hasChunkAt(position) || mc.player.distanceToSqr(position.getCenter()) > MAX_DISTANCE_SQUARED) return;
        BlockState state = mc.level.getBlockState(position);
        Kind kind;
        int rows = 0;
        BlockPos partner = null;
        BlockState partnerState = null;

        if (state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST)) {
            kind = Kind.CHEST;
            ChestType type = state.getValue(ChestBlock.TYPE);
            rows = type == ChestType.SINGLE ? 3 : 6;
            if (type != ChestType.SINGLE) {
                partner = position.relative(ChestBlock.getConnectedDirection(state));
                if (!mc.level.hasChunkAt(partner)) return;
                partnerState = mc.level.getBlockState(partner);
                if (!partnerState.is(state.getBlock())
                        || partnerState.getValue(ChestBlock.TYPE) == ChestType.SINGLE
                        || partnerState.getValue(ChestBlock.TYPE) == type
                        || partnerState.getValue(ChestBlock.FACING) != state.getValue(ChestBlock.FACING)
                        || !partner.relative(ChestBlock.getConnectedDirection(partnerState)).equals(position)) return;
            }
        } else if (state.is(Blocks.BARREL) || state.is(Blocks.ENDER_CHEST)) {
            kind = Kind.CHEST;
            rows = 3;
        } else if (state.is(Blocks.HOPPER)) {
            kind = Kind.HOPPER;
        } else if (state.is(Blocks.DISPENSER) || state.is(Blocks.DROPPER)) {
            kind = Kind.DISPENSER;
        } else if (NativeScreenPolicy.storageBlock(state)) {
            kind = Kind.STORAGE_CUBE;
        } else {
            return;
        }

        pending = new Origin(mc.level, mc.getConnection(), position, stableState(state),
                partner, partnerState, kind, rows, ticks);
    }

    /** Register at LOWEST priority so the final chosen screen is the object being bound. */
    public static void onOpening(ScreenEvent.Opening event) {
        if (event.isCanceled()) {
            pending = null;
            return;
        }
        Screen next = event.getNewScreen();
        if (bound != null && next == bound.screen && valid(bound.origin)
                && compatible(bound.origin, bound.screen)) return;
        bound = null;
        Origin candidate = pending;
        pending = null; // one observed interaction can authorize at most one screen opening
        if (candidate == null || ticks - candidate.createdTick > OPEN_WINDOW_TICKS
                || !valid(candidate) || event.getCurrentScreen() != null
                || !(next instanceof AbstractContainerScreen<?> container)
                || !compatible(candidate, container)) return;
        bound = new Bound(candidate, container, container.getMenu());
    }

    public static void tick(ClientTickEvent.Pre event) {
        ticks++;
        if (pending != null && (ticks - pending.createdTick > OPEN_WINDOW_TICKS || !valid(pending))) pending = null;
        if (bound != null) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen != bound.screen || mc.player == null || mc.player.containerMenu != bound.menu
                    || !valid(bound.origin) || !compatible(bound.origin, bound.screen)) bound = null;
        }
    }

    public static boolean accepts(AbstractContainerScreen<?> screen) {
        if (screen == null) return false;
        if (screen.getClass() == InventoryScreen.class) return true;
        Bound current = bound;
        Minecraft mc = Minecraft.getInstance();
        return current != null && screen == current.screen && screen.getMenu() == current.menu
                && mc.screen == screen && mc.player != null && mc.player.containerMenu == current.menu && mc.isWindowActive()
                && valid(current.origin) && compatible(current.origin, screen);
    }

    private static boolean valid(Origin origin) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != origin.level || mc.getConnection() != origin.connection || mc.player == null
                || !mc.player.isAlive()
                || mc.player.distanceToSqr(origin.position.getCenter()) > MAX_DISTANCE_SQUARED
                || !origin.level.hasChunkAt(origin.position)
                || !stableState(origin.level.getBlockState(origin.position)).equals(origin.state)) return false;
        return origin.partner == null || origin.level.hasChunkAt(origin.partner)
                && origin.level.getBlockState(origin.partner).equals(origin.partnerState);
    }

    private static boolean compatible(Origin origin, AbstractContainerScreen<?> screen) {
        AbstractContainerMenu menu = screen.getMenu();
        return switch (origin.kind) {
            case CHEST -> screen.getClass() == ContainerScreen.class && menu.getClass() == ChestMenu.class
                    && ((ChestMenu) menu).getRowCount() == origin.rows && menu.slots.size() == origin.rows * 9 + 36;
            case HOPPER -> screen.getClass() == HopperScreen.class && menu.getClass() == HopperMenu.class
                    && menu.slots.size() == 5 + 36;
            case DISPENSER -> screen.getClass() == DispenserScreen.class && menu.getClass() == DispenserMenu.class
                    && menu.slots.size() == 9 + 36;
            case STORAGE_CUBE -> NativeScreenPolicy.storagePair(screen);
        };
    }

    private static BlockState stableState(BlockState state) {
        // Vanilla itself flips this one visual state when a barrel is opened and closed.
        return state.is(Blocks.BARREL) ? state.setValue(BarrelBlock.OPEN, false) : state;
    }

    private enum Kind { CHEST, HOPPER, DISPENSER, STORAGE_CUBE }
    private record Origin(ClientLevel level, ClientPacketListener connection, BlockPos position,
                          BlockState state, BlockPos partner, BlockState partnerState,
                          Kind kind, int rows, long createdTick) {}
    private record Bound(Origin origin, AbstractContainerScreen<?> screen, AbstractContainerMenu menu) {}
}
