package hu.containerglow;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Az M gombbal nyithato beallito menu. */
public class GlowScreen extends Screen {

	private static final int COL_W = 150;
	private static final int GAP = 10;
	private static final int ROW_H = 24;

	public GlowScreen() {
		super(Component.literal("Container Glow"));
	}

	@Override
	protected void init() {
		GlowConfig c = GlowConfig.get();

		int left = this.width / 2 - COL_W - GAP / 2;
		int right = this.width / 2 + GAP / 2;
		int full = COL_W * 2 + GAP;
		int top = this.height / 2 - 72;

		// a StringWidget alapbol kozepre igazit a megadott szelessegen belul
		StringWidget title = new StringWidget(left, top - 18, full, 9, this.title, this.font);
		this.addRenderableWidget(title);

		// 1. sor
		this.addRenderableWidget(toggle(left, top, "Mod", () -> c.enabled, v -> c.enabled = v));
		this.addRenderableWidget(toggle(right, top, "Falon at", () -> c.throughWalls, v -> c.throughWalls = v));

		// 2. sor
		this.addRenderableWidget(toggle(left, top + ROW_H, "Chest", () -> c.chests, v -> c.chests = v));
		this.addRenderableWidget(colorButton(right, top + ROW_H, "Chest szin", () -> c.chestColor, v -> c.chestColor = v));

		// 3. sor
		this.addRenderableWidget(toggle(left, top + ROW_H * 2, "Furnace", () -> c.furnaces, v -> c.furnaces = v));
		this.addRenderableWidget(colorButton(right, top + ROW_H * 2, "Furnace szin", () -> c.furnaceColor, v -> c.furnaceColor = v));

		// 4. sor
		this.addRenderableWidget(new ValueSlider(left, top + ROW_H * 3, COL_W, "Kitoltes", 0, 100, c.fillPercent, "%", v -> c.fillPercent = v));
		this.addRenderableWidget(new ValueSlider(right, top + ROW_H * 3, COL_W, "Vastagsag", 1, 8, c.lineWidth, "", v -> c.lineWidth = v));

		// 5. sor
		this.addRenderableWidget(new ValueSlider(left, top + ROW_H * 4, COL_W, "Tavolsag", 8, 128, c.range, "", v -> c.range = v));
		this.addRenderableWidget(toggle(right, top + ROW_H * 4, "Vonal", () -> c.tracers, v -> c.tracers = v));

		// 6. sor
		this.addRenderableWidget(Button.builder(Component.literal("Kesz"), b -> this.onClose())
			.bounds(left, top + ROW_H * 5 + 4, full, 20)
			.build());
	}

	private static Button toggle(int x, int y, String label, BooleanSupplier getter, java.util.function.Consumer<Boolean> setter) {
		return Button.builder(toggleText(label, getter.getAsBoolean()), b -> {
			boolean value = !getter.getAsBoolean();
			setter.accept(value);
			b.setMessage(toggleText(label, value));
		}).bounds(x, y, COL_W, 20).build();
	}

	private static Component toggleText(String label, boolean value) {
		return Component.literal(label + ": " + (value ? "BE" : "KI"));
	}

	private static Button colorButton(int x, int y, String label, IntSupplier getter, IntConsumer setter) {
		return Button.builder(colorText(label, getter.getAsInt()), b -> {
			int next = (getter.getAsInt() + 1) % GlowConfig.COLORS.length;
			setter.accept(next);
			b.setMessage(colorText(label, next));
		}).bounds(x, y, COL_W, 20).build();
	}

	private static Component colorText(String label, int index) {
		return Component.literal(label + ": " + GlowConfig.COLORS[index].name());
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// ugyanaz a gomb (M) be is zarja a menut
		if (ContainerGlowClient.OPEN_KEY != null && ContainerGlowClient.OPEN_KEY.matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		// ne alljon meg a jatek, igy elo kozben latszik a valtozas
		return false;
	}

	@Override
	public void removed() {
		GlowConfig.save();
	}

	/** Egesz szamos csuszka. */
	private static final class ValueSlider extends AbstractSliderButton {
		private final String label;
		private final int min;
		private final int max;
		private final String unit;
		private final IntConsumer setter;

		ValueSlider(int x, int y, int width, String label, int min, int max, int current, String unit, IntConsumer setter) {
			super(x, y, width, 20, Component.empty(), (double) (current - min) / (max - min));
			this.label = label;
			this.min = min;
			this.max = max;
			this.unit = unit;
			this.setter = setter;
			this.updateMessage();
		}

		private int current() {
			return min + (int) Math.round(this.value * (max - min));
		}

		@Override
		protected void updateMessage() {
			this.setMessage(Component.literal(label + ": " + current() + unit));
		}

		@Override
		protected void applyValue() {
			setter.accept(current());
		}
	}
}
