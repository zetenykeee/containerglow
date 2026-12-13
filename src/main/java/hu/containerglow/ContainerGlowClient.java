package hu.containerglow;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class ContainerGlowClient implements ClientModInitializer {

	public static final String MOD_ID = "containerglow";
	public static KeyMapping OPEN_KEY;
	public static KeyMapping FREECAM_KEY;

	@Override
	public void onInitializeClient() {
		GlowConfig.load();

		KeyMapping.Category category = KeyMapping.Category.register(
			Identifier.fromNamespaceAndPath(MOD_ID, "main"));

		OPEN_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
			"key.containerglow.open",
			InputConstants.Type.KEYSYM,
			InputConstants.KEY_M,
			category));

		FREECAM_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
			"key.containerglow.freecam",
			InputConstants.Type.KEYSYM,
			InputConstants.KEY_F7,
			category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (OPEN_KEY.consumeClick()) {
				if (client.gui.screen() == null && client.player != null) {
					client.gui.setScreen(new GlowScreen());
				}
			}
		});

		Memory.init();
		PlayerWatch.init();
		GlowRenderer.init();
		Freecam.init();
	}
}
