package hu.containerglow;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Nyomon koveti a betoltott chest / furnace / barrel / shulker / stb. block entity-ket es a
 * respawn anchorokat, es a vanilla Gizmos rendszerrel rajzol koruluk keretet + kitoltest
 * (opcionalisan falon at), plusz egy vonalat a kepernyo kozepetol.
 * A mar latott, de messze levo (betoltetlen) blokkokat a Memory-bol rajzolja.
 */
public final class GlowRenderer {

	private static final Map<BlockPos, BlockEntity> TRACKED = new HashMap<>();

	// respawn anchor nem block entity, ezert a betoltott chunkokat vegigkeressuk
	private static final Set<LevelChunk> LOADED_CHUNKS = new HashSet<>();
	private static final Map<LevelChunk, List<BlockPos>> ANCHORS = new HashMap<>();
	private static final Set<BlockPos> ANCHOR_SET = new HashSet<>();
	private static int tickCounter;

	private GlowRenderer() {}

	public static boolean isTracked(BlockPos pos) {
		return TRACKED.containsKey(pos);
	}

	public static void init() {
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> {
			Kind kind = kindOf(blockEntity);
			if (kind != null) {
				TRACKED.put(blockEntity.getBlockPos(), blockEntity);
				Memory.rememberSeen(blockEntity.getBlockPos(), kind);
			}
		});
		// remove(key, value): csak akkor torol, ha ugyanaz az objektum van ott (csere eseten nem torli az ujat)
		ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((blockEntity, level) ->
			TRACKED.remove(blockEntity.getBlockPos(), blockEntity));

		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
			LOADED_CHUNKS.add(chunk);
			if (GlowConfig.get().isEnabled(Kind.RESPAWN_ANCHOR)) {
				scanChunk(chunk);
			}
		});
		ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
			LOADED_CHUNKS.remove(chunk);
			dropAnchors(chunk);
		});

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			TRACKED.clear();
			LOADED_CHUNKS.clear();
			ANCHORS.clear();
			ANCHOR_SET.clear();
		});

		// ketmasodpercenkent ujrakeressuk a respawn anchorokat (lerakas / felszedes miatt)
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			Memory.tick(client);
			if (++tickCounter % 40 == 0 && GlowConfig.get().isEnabled(Kind.RESPAWN_ANCHOR)) {
				for (LevelChunk chunk : new ArrayList<>(LOADED_CHUNKS)) {
					scanChunk(chunk);
				}
			}
		});

		LevelRenderEvents.BEFORE_GIZMOS.register(context -> render());
	}

	private static Kind kindOf(BlockEntity be) {
		if (be instanceof EnderChestBlockEntity) {
			return Kind.ENDER_CHEST;
		}
		if (be instanceof ChestBlockEntity) {
			return Kind.CHEST; // trapped chest is
		}
		if (be instanceof AbstractFurnaceBlockEntity) {
			return Kind.FURNACE; // furnace, blast furnace, smoker
		}
		if (be instanceof BarrelBlockEntity) {
			return Kind.BARREL;
		}
		if (be instanceof ShulkerBoxBlockEntity) {
			return Kind.SHULKER;
		}
		if (be instanceof HopperBlockEntity) {
			return Kind.HOPPER;
		}
		if (be instanceof DispenserBlockEntity) {
			return Kind.DISPENSER; // dropper is
		}
		if (be instanceof BrewingStandBlockEntity) {
			return Kind.BREWING_STAND;
		}
		return null;
	}

	private static void dropAnchors(LevelChunk chunk) {
		List<BlockPos> old = ANCHORS.remove(chunk);
		if (old != null) {
			ANCHOR_SET.removeAll(old);
		}
	}

	private static void scanChunk(LevelChunk chunk) {
		dropAnchors(chunk);

		List<BlockPos> found = null;
		LevelChunkSection[] sections = chunk.getSections();
		int minSectionY = chunk.getMinSectionY();
		int baseX = chunk.getPos().getMinBlockX();
		int baseZ = chunk.getPos().getMinBlockZ();

		for (int i = 0; i < sections.length; i++) {
			LevelChunkSection section = sections[i];
			if (section == null || section.hasOnlyAir() || !section.maybeHas(state -> state.is(Blocks.RESPAWN_ANCHOR))) {
				continue;
			}
			int baseY = (minSectionY + i) << 4;
			for (int x = 0; x < 16; x++) {
				for (int y = 0; y < 16; y++) {
					for (int z = 0; z < 16; z++) {
						if (section.getBlockState(x, y, z).is(Blocks.RESPAWN_ANCHOR)) {
							if (found == null) {
								found = new ArrayList<>();
							}
							found.add(new BlockPos(baseX + x, baseY + y, baseZ + z));
						}
					}
				}
			}
		}

		if (found != null) {
			ANCHORS.put(chunk, found);
			ANCHOR_SET.addAll(found);
			for (BlockPos pos : found) {
				Memory.rememberSeen(pos, Kind.RESPAWN_ANCHOR);
			}
		}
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
		Memory.update(mc);

		BlockPos playerPos = mc.player.blockPosition();
		double maxDistSq = (double) config.range * config.range;
		int fillAlpha = Math.round(config.fillPercent * 255f / 100f);

		// a vonal kezdete: kicsit a szemed elott es lejjebb, hogy a kozepen is latszodjon
		Vec3 tracerStart = mc.player.getEyePosition()
			.add(mc.player.getLookAngle().scale(0.6))
			.add(0, -0.15, 0);

		// 1) betoltott block entity-k
		Iterator<Map.Entry<BlockPos, BlockEntity>> it = TRACKED.entrySet().iterator();
		while (it.hasNext()) {
			BlockEntity be = it.next().getValue();
			// kiloptek, ledobtek, masik dimenzioban maradtak -> takaritas
			if (be.isRemoved() || be.getLevel() != mc.level) {
				it.remove();
				continue;
			}

			Kind kind = kindOf(be);
			if (kind == null || !config.isEnabled(kind)) {
				continue;
			}

			BlockPos pos = be.getBlockPos();
			if (pos.distSqr(playerPos) > maxDistSq) {
				continue;
			}

			AABB box = new AABB(pos).inflate(0.002);
			boolean visited = Memory.isVisited(pos);

			if (kind == Kind.CHEST) {
				// dupla chest: egy kozos doboz, ne ketto kulon
				BlockState state = be.getBlockState();
				if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
					BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
					if (TRACKED.containsKey(other)) {
						if (state.getValue(ChestBlock.TYPE) == ChestType.RIGHT) {
							continue; // a masik fele rajzolja ki
						}
						box = box.minmax(new AABB(other).inflate(0.002));
						visited = visited || Memory.isVisited(other);
					}
				}
			}

			draw(config, tracerStart, fillAlpha, kind, box, visited);
		}

		// 2) respawn anchorok
		if (config.isEnabled(Kind.RESPAWN_ANCHOR)) {
			for (BlockPos pos : ANCHOR_SET) {
				if (pos.distSqr(playerPos) > maxDistSq) {
					continue;
				}
				draw(config, tracerStart, fillAlpha, Kind.RESPAWN_ANCHOR, new AABB(pos).inflate(0.002), true);
			}
		}

		// 3) messze levo, mar latott blokkok (betoltetlen chunkban) a memoriabol
		if (config.remember) {
			Kind[] kinds = Kind.values();
			List<Long> stale = null;
			for (Map.Entry<Long, Integer> entry : Memory.seen().entrySet()) {
				long packed = entry.getKey();
				double dx = BlockPos.getX(packed) - playerPos.getX();
				double dy = BlockPos.getY(packed) - playerPos.getY();
				double dz = BlockPos.getZ(packed) - playerPos.getZ();
				if (dx * dx + dy * dy + dz * dz > maxDistSq) {
					continue;
				}
				int ordinal = entry.getValue();
				if (ordinal < 0 || ordinal >= kinds.length) {
					continue;
				}
				Kind kind = kinds[ordinal];
				if (!config.isEnabled(kind)) {
					continue;
				}

				BlockPos pos = BlockPos.of(packed);
				boolean live = kind == Kind.RESPAWN_ANCHOR ? ANCHOR_SET.contains(pos) : TRACKED.containsKey(pos);
				if (live) {
					continue; // fent mar kirajzoltuk
				}
				if (mc.level.hasChunkAt(pos)) {
					// a chunk be van toltve, de nincs ott a blokk -> eltunt (kitoroltek), felejtsuk el
					if (stale == null) {
						stale = new ArrayList<>();
					}
					stale.add(packed);
					continue;
				}
				draw(config, tracerStart, fillAlpha, kind, new AABB(pos).inflate(0.002), Memory.isVisited(pos));
			}
			if (stale != null) {
				for (long packed : stale) {
					Memory.forget(packed);
				}
			}
		}
	}

	private static void draw(GlowConfig config, Vec3 tracerStart, int fillAlpha, Kind kind, AABB box, boolean visited) {
		// a blokk sajat szine mindig latszik (kitoltes + vonal); a meg ki nem nyitott
		// (kinyithato) blokk kerete a "meg nem nyitott" szinu, es erosebb a kitoltese
		int rgb = config.rgb(kind);
		boolean unvisited = config.markUnvisited && kind.hasMenu && !visited;
		int strokeRgb = unvisited ? GlowConfig.COLORS[config.unvisitedColor].rgb() : rgb;
		int effectiveFill = unvisited ? Math.max(fillAlpha, 80) : fillAlpha;

		GizmoStyle style = effectiveFill > 0
			? GizmoStyle.strokeAndFill(argb(255, strokeRgb), config.lineWidth, argb(effectiveFill, rgb))
			: GizmoStyle.stroke(argb(255, strokeRgb), config.lineWidth);

		var props = Gizmos.cuboid(box, style);
		if (config.throughWalls) {
			props.setAlwaysOnTop();
		}

		// vonal a kepernyo kozepetol a blokk kozepeig
		if (config.tracers) {
			var lineProps = Gizmos.line(tracerStart, box.getCenter(), argb(255, rgb), config.lineWidth);
			if (config.throughWalls) {
				lineProps.setAlwaysOnTop();
			}
		}
	}
}
