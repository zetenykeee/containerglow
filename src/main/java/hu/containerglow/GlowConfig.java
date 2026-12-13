package hu.containerglow;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Beallitasok, a config/containerglow.json fajlba mentve. */
public class GlowConfig {

	public record Preset(String hungarianName, String englishName, int rgb) {
		/** a menu nyelvenek megfelelo nev */
		public String name() {
			return Lang.t(hungarianName, englishName);
		}
	}

	public static final Preset[] COLORS = {
		new Preset("Piros", "Red", 0xFF3B30),
		new Preset("Narancs", "Orange", 0xFF9500),
		new Preset("Sarga", "Yellow", 0xFFD60A),
		new Preset("Zold", "Green", 0x30D158),
		new Preset("Cian", "Cyan", 0x32D4DE),
		new Preset("Kek", "Blue", 0x0A84FF),
		new Preset("Lila", "Purple", 0xBF5AF2),
		new Preset("Rozsaszin", "Pink", 0xFF6EB4),
		new Preset("Feher", "White", 0xFFFFFF),
	};

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("containerglow.json");
	private static GlowConfig instance = new GlowConfig();

	// fo kapcsolo
	public boolean enabled = true;
	// blokk-tipusonkent: be/ki es szin (index a COLORS tombbe), a Kind.ordinal() szerint
	public boolean[] kindEnabled = defaultEnabled();
	public int[] kindColor = defaultColors();
	// kitoltes atlatszosaga szazalekban (0 = csak keret)
	public int fillPercent = 20;
	// vonalvastagsag
	public int lineWidth = 2;
	// vonal a kepernyo kozepetol a blokkokhoz
	public boolean tracers = true;
	// falon at is latszik
	public boolean throughWalls = true;
	// maximum tavolsag blokkban
	public int range = 64;
	// megjegyzi a mar latott blokkok helyet, igy messze is megmaradnak
	public boolean remember = true;
	// jatekos figyelo: ertesit, ha egy megadott nevu jatekos a kozeledbe er
	public boolean watchEnabled = false;
	public int watchRange = 128;
	// freecam sebesseg blokk/masodperc
	public int freecamSpeed = 12;
	public java.util.List<String> watchNames = new java.util.ArrayList<>();

	private static boolean[] defaultEnabled() {
		Kind[] kinds = Kind.values();
		boolean[] result = new boolean[kinds.length];
		for (Kind k : kinds) {
			result[k.ordinal()] = k.defaultEnabled;
		}
		return result;
	}

	private static int[] defaultColors() {
		Kind[] kinds = Kind.values();
		int[] result = new int[kinds.length];
		for (Kind k : kinds) {
			result[k.ordinal()] = k.defaultColor;
		}
		return result;
	}

	public boolean isEnabled(Kind kind) {
		return kindEnabled[kind.ordinal()];
	}

	public int rgb(Kind kind) {
		return COLORS[kindColor[kind.ordinal()]].rgb();
	}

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
		// a tombok merete mindig egyezzen a blokk-tipusok szamaval (uj tipus eseten az alapertek marad)
		boolean[] enabledFixed = defaultEnabled();
		if (kindEnabled != null) {
			System.arraycopy(kindEnabled, 0, enabledFixed, 0, Math.min(kindEnabled.length, enabledFixed.length));
		}
		kindEnabled = enabledFixed;

		int[] colorsFixed = defaultColors();
		if (kindColor != null) {
			System.arraycopy(kindColor, 0, colorsFixed, 0, Math.min(kindColor.length, colorsFixed.length));
		}
		for (int i = 0; i < colorsFixed.length; i++) {
			colorsFixed[i] = Math.floorMod(colorsFixed[i], COLORS.length);
		}
		kindColor = colorsFixed;

		fillPercent = Math.max(0, Math.min(100, fillPercent));
		lineWidth = Math.max(1, Math.min(8, lineWidth));
		range = Math.max(8, Math.min(512, range));
		watchRange = Math.max(8, Math.min(512, watchRange));
		freecamSpeed = Math.max(1, Math.min(100, freecamSpeed));
		if (watchNames == null) {
			watchNames = new java.util.ArrayList<>();
		}
	}
}
