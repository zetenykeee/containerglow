package hu.containerglow;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Beallitasok, a config/containerglow.json fajlba mentve. */
public class GlowConfig {

	public record Preset(String name, int rgb) {}

	public static final Preset[] COLORS = {
		new Preset("Piros", 0xFF3B30),
		new Preset("Narancs", 0xFF9500),
		new Preset("Sarga", 0xFFD60A),
		new Preset("Zold", 0x30D158),
		new Preset("Cian", 0x32D4DE),
		new Preset("Kek", 0x0A84FF),
		new Preset("Lila", 0xBF5AF2),
		new Preset("Rozsaszin", 0xFF6EB4),
		new Preset("Feher", 0xFFFFFF),
	};

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("containerglow.json");
	private static GlowConfig instance = new GlowConfig();

	// fo kapcsolo
	public boolean enabled = true;
	// mit emeljen ki
	public boolean chests = true;
	public boolean furnaces = true;
	// szinek (index a COLORS tombbe)
	public int chestColor = 1;
	public int furnaceColor = 0;
	// kitoltes atlatszosaga szazalekban (0 = csak keret)
	public int fillPercent = 20;
	// vonalvastagsag
	public int lineWidth = 2;
	// vonal a kepernyo kozepetol a chestekhez / furnace-ekhez
	public boolean tracers = true;
	// falon at is latszik
	public boolean throughWalls = true;
	// maximum tavolsag blokkban
	public int range = 64;

	public static GlowConfig get() {
		return instance;
	}

	public static void load() {
		try {
			if (Files.exists(FILE)) {
				GlowConfig loaded = GSON.fromJson(Files.readString(FILE), GlowConfig.class);
				if (loaded != null) {
					instance = loaded;
				}
			}
		} catch (Exception e) {
			System.err.println("[containerglow] Nem sikerult betolteni a configot, alapertekek: " + e);
			instance = new GlowConfig();
		}
		instance.clamp();
		save();
	}

	public static void save() {
		try {
			instance.clamp();
			Files.createDirectories(FILE.getParent());
			Files.writeString(FILE, GSON.toJson(instance));
		} catch (IOException e) {
			System.err.println("[containerglow] Nem sikerult menteni a configot: " + e);
		}
	}

	private void clamp() {
		chestColor = Math.floorMod(chestColor, COLORS.length);
		furnaceColor = Math.floorMod(furnaceColor, COLORS.length);
		fillPercent = Math.max(0, Math.min(100, fillPercent));
		lineWidth = Math.max(1, Math.min(8, lineWidth));
		range = Math.max(8, Math.min(128, range));
	}
}
