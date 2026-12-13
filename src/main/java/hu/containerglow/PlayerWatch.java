package hu.containerglow;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Jatekos figyelo: ha egy megadott nevu jatekos a beallitott tavolsagon belulre er,
 * chat uzenetet kuld, es amig kozel van, kiirja a tavolsagat a kepernyo aljara.
 * Csak azokat a jatekosokat latja, akiket a szerver elkuld a kliensnek (latotavolsagon belul).
 */
public final class PlayerWatch {

	// akikrol mar szolt (kisbetus nev)
	private static final Set<String> ALERTED = new HashSet<>();
	private static int ticks;

	private PlayerWatch() {}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(PlayerWatch::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ALERTED.clear());
	}

	private static void tick(Minecraft mc) {
		GlowConfig config = GlowConfig.get();
		if (!config.watchEnabled || config.watchNames.isEmpty() || mc.player == null || mc.level == null) {
			ALERTED.clear();
			return;
		}

		// a figyelt nevek kozul amelyik jatekos jelenleg betoltve van: nev -> tavolsag
		Map<String, Float> distances = new LinkedHashMap<>();
		Map<String, String> display = new HashMap<>();
		for (Player other : mc.level.players()) {
			if (other == mc.player) {
				continue;
			}
			String name = other.getName().getString();
			for (String watched : config.watchNames) {
				if (watched.equalsIgnoreCase(name)) {
					String key = name.toLowerCase(Locale.ROOT);
					distances.put(key, other.distanceTo(mc.player));
					display.put(key, name);
				}
			}
		}

		// kicsit tagabb hatar a visszaleptetesre, hogy a szelen ne villogjon az ertesites
		double range = config.watchRange;
		ALERTED.removeIf(key -> {
			Float distance = distances.get(key);
			return distance == null || distance > range + 8;
		});

		StringBuilder bar = new StringBuilder();
		for (Map.Entry<String, Float> entry : distances.entrySet()) {
			if (entry.getValue() > range) {
				continue;
			}
			String name = display.get(entry.getKey());
			int distance = Math.round(entry.getValue());

			if (ALERTED.add(entry.getKey())) {
				mc.player.displayClientMessage(Component.literal(
					"[Container Glow] " + name + " " + Lang.t("kozeledben van", "is nearby")
						+ " (" + distance + " " + Lang.t("blokk", "blocks") + ")"), false);
			}
			if (bar.length() > 0) {
				bar.append("  ");
			}
			bar.append(name).append(": ").append(distance).append("m");
		}

		// a kepernyo aljan folyamatosan frissitett tavolsag
		if (bar.length() > 0 && ++ticks % 10 == 0) {
			mc.player.displayClientMessage(Component.literal(bar.toString()), true);
		}
	}
}
