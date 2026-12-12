package hu.containerglow;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Vilagonkent (es dimenziónkent) megjegyzi:
 *  - hol latott mar chestet / furnace-t / stb. (igy messze, betoltetlen teruleten is jelolheto)
 *  - melyiket nyitotta mar ki (a meg ki nem nyitottakat masik szinnel lehet jelolni)
 * A config/containerglow-memory.json fajlba mentodik.
 */
public final class Memory {

	static final class WorldData {
		/** blokk pozicio (BlockPos.asLong) -> Kind.ordinal() */
		Map<Long, Integer> seen = new HashMap<>();
		/** mar kinyitott blokkok poziciojai */
		Set<Long> visited = new HashSet<>();
	}

	private static final Gson GSON = new GsonBuilder().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("containerglow-memory.json");
	private static final Type TYPE = new TypeToken<Map<String, WorldData>>() {}.getType();
	private static final long SAVE_INTERVAL_MS = 30_000L;

	private static Map<String, WorldData> worlds = new HashMap<>();
	private static WorldData current = new WorldData();
	private static String currentKey = "";
	private static Object lastLevel;
	private static boolean dirty;
	private static long lastSave = System.currentTimeMillis();

	// amire a jatekos utoljara nezett, mielott megnyitotta a menut
	private static BlockPos lastLooked;

	private Memory() {}

	public static void init() {
		try {
			if (Files.exists(FILE)) {
				Map<String, WorldData> loaded = GSON.fromJson(Files.readString(FILE), TYPE);
				if (loaded != null) {
					worlds = loaded;
				}
			}
		} catch (Exception e) {
			System.err.println("[containerglow] Nem sikerult betolteni a memoriat: " + e);
			worlds = new HashMap<>();
		}
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> saveNow());
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> saveNow());
	}

	/** A jelenlegi vilag + dimenzio kulcsa. */
	private static String computeKey(Minecraft mc) {
		String base = "unknown";
		ServerData server = mc.getCurrentServer();
		if (server != null) {
			base = "mp:" + server.ip;
		} else if (mc.getSingleplayerServer() != null) {
			Path root = mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).normalize();
			base = "sp:" + root.getFileName();
		}
		return base + "|" + mc.level.dimension();
	}

	/** Atvaltja a megfelelo vilag adataira, ha vilagot / dimenziot valtottunk. */
	public static void update(Minecraft mc) {
		if (mc.level == null || mc.level == lastLevel) {
			return;
		}
		lastLevel = mc.level;
		String key = computeKey(mc);
		if (!key.equals(currentKey)) {
			currentKey = key;
			current = worlds.computeIfAbsent(key, k -> new WorldData());
		}
	}

	public static Map<Long, Integer> seen() {
		return current.seen;
	}

	public static void rememberSeen(BlockPos pos, Kind kind) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !GlowConfig.get().remember) {
			return;
		}
		update(mc);
		Integer old = current.seen.put(pos.asLong(), kind.ordinal());
		if (old == null || old != kind.ordinal()) {
			dirty = true;
		}
	}

	public static void forget(long pos) {
		if (current.seen.remove(pos) != null) {
			dirty = true;
		}
	}

	public static boolean isVisited(BlockPos pos) {
		return current.visited.contains(pos.asLong());
	}

	private static void markVisited(BlockPos pos) {
		if (current.visited.add(pos.asLong())) {
			dirty = true;
		}
	}

	/** Mindig a kliens tick vegen fut: figyeli, mit nyitott ki a jatekos. */
	public static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			return;
		}
		update(mc);

		Screen screen = mc.gui.screen();
		if (screen == null) {
			if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
				lastLooked = hit.getBlockPos();
			} else {
				lastLooked = null;
			}
		} else if (screen instanceof AbstractContainerScreen<?> containerScreen
			&& !(containerScreen.getMenu() instanceof InventoryMenu)
			&& lastLooked != null
			&& GlowRenderer.isTracked(lastLooked)) {
			markVisited(lastLooked);
		}

		if (dirty && System.currentTimeMillis() - lastSave > SAVE_INTERVAL_MS) {
			saveNow();
		}
	}

	public static void saveNow() {
		if (!dirty) {
			return;
		}
		try {
			Files.createDirectories(FILE.getParent());
			Files.writeString(FILE, GSON.toJson(worlds, TYPE));
			dirty = false;
			lastSave = System.currentTimeMillis();
		} catch (IOException e) {
			System.err.println("[containerglow] Nem sikerult menteni a memoriat: " + e);
		}
	}
}
