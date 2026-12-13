package hu.containerglow;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Cinematic freecam: a kamera szabadon repul, a karakter a helyen marad.
 * Egyjatekosban korlatlan. Szerveren a kamera nem megy blokkba (nincs fold ala nezes)
 * es legfeljebb SERVER_MAX_DISTANCE blokkra tavolodhat a karaktertol.
 */
public class Freecam {

	private static final double SERVER_MAX_DISTANCE = 48.0;

	private static boolean active = false;
	private static LocalPlayer owner;
	private static RemotePlayer camera;
	private static ClientInput savedInput;
	private static Vec3 eye = Vec3.ZERO;
	private static float yaw;
	private static float pitch;
	private static float lockedYaw;
	private static float lockedPitch;
	private static long lastNanos;
	private static boolean restricted;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (ContainerGlowClient.FREECAM_KEY.consumeClick()) {
				if (active) {
					stop(client);
				} else if (client.player != null && client.level != null && client.gui.screen() == null) {
					start(client);
				}
			}
			if (active) {
				if (client.player == null || client.level == null || client.player != owner) {
					reset(client);
				} else {
					// a karakter ne mozogjon: a bemenetet folyamatosan tiltjuk
					if (!(client.player.input == blockedInput)) {
						client.player.input = blockedInput;
					}
				}
			}
		});

		LevelRenderEvents.BEFORE_GIZMOS.register(context -> frame(Minecraft.getInstance()));

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset(client));
	}

	private static final ClientInput blockedInput = new ClientInput() {};

	private static void start(Minecraft mc) {
		owner = mc.player;
		camera = new RemotePlayer(mc.level, owner.getGameProfile());
		savedInput = owner.input;
		owner.input = blockedInput;
		eye = owner.getEyePosition();
		yaw = owner.getYRot();
		pitch = owner.getXRot();
		lockedYaw = yaw;
		lockedPitch = pitch;
		restricted = mc.getSingleplayerServer() == null;
		lastNanos = System.nanoTime();
		active = true;
		place();
		mc.setCameraEntity(camera);
		owner.displayClientMessage(Component.literal(restricted
			? Lang.t("Freecam BE (szerveren: nem megy blokkba, max " + (int) SERVER_MAX_DISTANCE + " blokk)",
				"Freecam ON (server: no clipping, max " + (int) SERVER_MAX_DISTANCE + " blocks)")
			: Lang.t("Freecam BE", "Freecam ON")), true);
	}

	private static void stop(Minecraft mc) {
		if (owner != null) {
			owner.input = savedInput;
			owner.displayClientMessage(Component.literal(Lang.t("Freecam KI", "Freecam OFF")), true);
		}
		reset(mc);
	}

	private static void reset(Minecraft mc) {
		if (active && mc != null && owner != null) {
			if (owner.input == blockedInput && savedInput != null) {
				owner.input = savedInput;
			}
			mc.setCameraEntity(owner);
		}
		active = false;
		owner = null;
		camera = null;
		savedInput = null;
	}

	private static void place() {
		camera.setPos(eye.x, eye.y - camera.getEyeHeight(), eye.z);
		camera.setYRot(yaw);
		camera.setXRot(pitch);
		camera.setOldPosAndRot();
	}

	private static void frame(Minecraft mc) {
		if (!active || owner == null || camera == null || mc.level == null || mc.player != owner) {
			return;
		}
		long now = System.nanoTime();
		double dt = Math.min(0.1, (now - lastNanos) / 1.0e9);
		lastNanos = now;

		// az egerrel elforgatott jatekos-szog atvetele a kameranak, a karakter marad
		yaw += owner.getYRot() - lockedYaw;
		pitch = Mth.clamp(pitch + (owner.getXRot() - lockedPitch), -90f, 90f);
		owner.setYRot(lockedYaw);
		owner.setXRot(lockedPitch);
		owner.yRotO = lockedYaw;
		owner.xRotO = lockedPitch;
		owner.setYHeadRot(lockedYaw);

		var o = mc.options;
		double yawR = Math.toRadians(yaw);
		double pitchR = Math.toRadians(pitch);
		Vec3 forward = new Vec3(-Math.sin(yawR) * Math.cos(pitchR), -Math.sin(pitchR), Math.cos(yawR) * Math.cos(pitchR));
		Vec3 right = new Vec3(-Math.cos(yawR), 0, -Math.sin(yawR));

		Vec3 dir = Vec3.ZERO;
		if (o.keyUp.isDown()) dir = dir.add(forward);
		if (o.keyDown.isDown()) dir = dir.subtract(forward);
		if (o.keyRight.isDown()) dir = dir.add(right);
		if (o.keyLeft.isDown()) dir = dir.subtract(right);
		if (o.keyJump.isDown()) dir = dir.add(0, 1, 0);
		if (o.keyShift.isDown()) dir = dir.add(0, -1, 0);

		if (dir.lengthSqr() > 1.0e-6) {
			double speed = GlowConfig.get().freecamSpeed * (o.keySprint.isDown() ? 4.0 : 1.0);
			Vec3 step = dir.normalize().scale(speed * dt);
			if (restricted) {
				move(mc, step);
			} else {
				eye = eye.add(step);
			}
		}
		place();
	}

	/** szerveren: tengelyenkent mozgat, utkozo blokkba nem lep, a tavolsag korlatos */
	private static void move(Minecraft mc, Vec3 step) {
		Vec3 base = owner.getEyePosition();
		double[] d = {step.x, step.y, step.z};
		for (int axis = 0; axis < 3; axis++) {
			Vec3 next = new Vec3(
				eye.x + (axis == 0 ? d[0] : 0),
				eye.y + (axis == 1 ? d[1] : 0),
				eye.z + (axis == 2 ? d[2] : 0));
			if (next.distanceTo(base) > SERVER_MAX_DISTANCE) {
				continue;
			}
			BlockPos bp = BlockPos.containing(next);
			if (!mc.level.getBlockState(bp).getCollisionShape(mc.level, bp).isEmpty()) {
				continue;
			}
			eye = next;
		}
	}
}
