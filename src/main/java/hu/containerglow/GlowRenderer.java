package hu.containerglow;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Nyomon koveti a betoltott chest / furnace block entity-ket, es a vanilla Gizmos
 * rendszerrel rajzol koruluk keretet + kitoltest (opcionalisan falon at).
 */
public final class GlowRenderer {

	private static final Map<BlockPos, BlockEntity> TRACKED = new HashMap<>();

	private GlowRenderer() {}

	public static void init() {
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> {
			if (isInteresting(blockEntity)) {
				TRACKED.put(blockEntity.getBlockPos(), blockEntity);
			}
		});
		// remove(key, value): csak akkor torol, ha ugyanaz az objektum van ott (csere eseten nem torli az ujat)
		ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((blockEntity, level) ->
			TRACKED.remove(blockEntity.getBlockPos(), blockEntity));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> TRACKED.clear());

		LevelRenderEvents.BEFORE_GIZMOS.register(context -> render());
	}

	private static boolean isChest(BlockEntity be) {
		return be instanceof ChestBlockEntity || be instanceof EnderChestBlockEntity;
	}

	private static boolean isFurnace(BlockEntity be) {
		// furnace, blast furnace, smoker
		return be instanceof AbstractFurnaceBlockEntity;
	}

	private static boolean isInteresting(BlockEntity be) {
		return isChest(be) || isFurnace(be);
	}

	private static int argb(int alpha, int rgb) {
		return (alpha << 24) | (rgb & 0xFFFFFF);
	}

	private static void render() {
		GlowConfig config = GlowConfig.get();
		if (!config.enabled) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			return;
		}

		BlockPos playerPos = mc.player.blockPosition();
		double maxDistSq = (double) config.range * config.range;
		int fillAlpha = Math.round(config.fillPercent * 255f / 100f);

		// a vonal kezdete: kicsit a szemed elott es lejjebb, hogy a kozepen is latszodjon
		Vec3 tracerStart = mc.player.getEyePosition()
			.add(mc.player.getLookAngle().scale(0.6))
			.add(0, -0.15, 0);

		Iterator<Map.Entry<BlockPos, BlockEntity>> it = TRACKED.entrySet().iterator();
		while (it.hasNext()) {
			BlockEntity be = it.next().getValue();
			// kiloptek, ledobtek, masik dimenzioban maradtak -> takaritas
			if (be.isRemoved() || be.getLevel() != mc.level) {
				it.remove();
				continue;
			}

			BlockPos pos = be.getBlockPos();
			if (pos.distSqr(playerPos) > maxDistSq) {
				continue;
			}

			int rgb;
			AABB box = new AABB(pos).inflate(0.002);

			if (isChest(be)) {
				if (!config.chests) {
					continue;
				}
				rgb = GlowConfig.COLORS[config.chestColor].rgb();

				// dupla chest: egy kozos doboz, ne ketto kulon
				BlockState state = be.getBlockState();
				if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
					BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
					if (TRACKED.containsKey(other)) {
						if (state.getValue(ChestBlock.TYPE) == ChestType.RIGHT) {
							continue; // a masik fele rajzolja ki
						}
						box = box.minmax(new AABB(other).inflate(0.002));
					}
				}
			} else if (isFurnace(be)) {
				if (!config.furnaces) {
					continue;
				}
				rgb = GlowConfig.COLORS[config.furnaceColor].rgb();
			} else {
				continue;
			}

			GizmoStyle style = fillAlpha > 0
				? GizmoStyle.strokeAndFill(argb(255, rgb), config.lineWidth, argb(fillAlpha, rgb))
				: GizmoStyle.stroke(argb(255, rgb), config.lineWidth);

			var props = Gizmos.cuboid(box, style);
			if (config.throughWalls) {
				props.setAlwaysOnTop();
			}

			// vonal a kepernyo kozepetol a chest / furnace kozepeig
			if (config.tracers) {
				var lineProps = Gizmos.line(tracerStart, box.getCenter(), argb(255, rgb), config.lineWidth);
				if (config.throughWalls) {
					lineProps.setAlwaysOnTop();
				}
			}
		}
	}
}
