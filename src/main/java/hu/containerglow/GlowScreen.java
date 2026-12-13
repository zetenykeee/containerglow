package hu.containerglow;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** Az M gombbal nyithato beallito menu, fekete-feher stilusban. */
public class GlowScreen extends Screen {

	private static final int WHITE = 0xFFFFFFFF;
	private static final int BLACK = 0xFF000000;
	private static final int GRAY = 0xFF8A8A8A;
	private static final int DARK_GRAY = 0xFF2A2A2A;
	private static final int LINE_GRAY = 0xFF6A6A6A;

	private static final int W = 340;
	private static final int PAD = 12;
	private static final int ROW = 22;
	private static final int BTN_H = 18;

	/** 0 = blokkok, 1 = beallitasok (megjegyzi, melyik volt nyitva) */
	private static int page = 0;

	/** a figyelt jatekosok nevenek beviteli mezoje (csak a Jatekosok fulon van) */
	private EditBox nameBox;

	public GlowScreen() {
		super(Component.literal("Container Glow"));
	}

	@Override
	protected void init() {
		GlowConfig c = GlowConfig.get();

		int rows = page == 0 ? Kind.values().length : (page == 1 ? 6 : 9);
		int panelH = 50 + rows * ROW + 34;
		int x0 = (this.width - W) / 2;
		int y0 = Math.max(4, (this.height - panelH) / 2);
		int inner = W - PAD * 2;
		int cx = x0 + PAD;

		this.addRenderableWidget(new Panel(x0, y0, W, panelH, "CONTAINER GLOW"));

		// fulek
		int tabW = (inner - 12) / 3;
		button(cx, y0 + 22, tabW, () -> Lang.t("Blokkok", "Blocks"), () -> WHITE, () -> page == 0, () -> switchPage(0));
		button(cx + tabW + 6, y0 + 22, tabW, () -> Lang.t("Beallitasok", "Settings"), () -> WHITE, () -> page == 1, () -> switchPage(1));
		button(cx + (tabW + 6) * 2, y0 + 22, tabW, () -> Lang.t("Jatekosok", "Players"), () -> WHITE, () -> page == 2, () -> switchPage(2));

		int top = y0 + 50;

		if (page == 0) {
			int toggleW = 190;
			for (Kind k : Kind.values()) {
				int y = top + k.ordinal() * ROW;
				int i = k.ordinal();
				button(cx, y, toggleW,
					() -> k.label + ": " + onOff(c.kindEnabled[i]),
					() -> c.kindEnabled[i] ? (BLACK | c.rgb(k)) : GRAY,
					() -> false,
					() -> c.kindEnabled[i] = !c.kindEnabled[i]);
				button(cx + toggleW + 6, y, inner - toggleW - 6,
					() -> GlowConfig.COLORS[c.kindColor[i]].name(),
					() -> BLACK | c.rgb(k),
					() -> false,
					() -> c.kindColor[i] = (c.kindColor[i] + 1) % GlowConfig.COLORS.length);
			}
		} else if (page == 1) {
			int half = (inner - 6) / 2;
			int right = cx + half + 6;

			toggle(cx, top, half, "Mod", () -> c.enabled, () -> c.enabled = !c.enabled);
			toggle(right, top, half, Lang.t("Falon at", "Through walls"),() -> c.throughWalls, () -> c.throughWalls = !c.throughWalls);

			toggle(cx, top + ROW, half, Lang.t("Vonal", "Lines"),() -> c.tracers, () -> c.tracers = !c.tracers);
			toggle(right, top + ROW, half, Lang.t("Memoria", "Memory"),() -> c.remember, () -> c.remember = !c.remember);

			stepper(cx, top + ROW * 2, inner, () -> Lang.t("Kitoltes", "Fill") + ": " + c.fillPercent + "%",
				() -> c.fillPercent = Math.max(0, c.fillPercent - 10),
				() -> c.fillPercent = Math.min(100, c.fillPercent + 10));
			stepper(cx, top + ROW * 3, inner, () -> Lang.t("Vastagsag", "Thickness") + ": " + c.lineWidth,
				() -> c.lineWidth = Math.max(1, c.lineWidth - 1),
				() -> c.lineWidth = Math.min(8, c.lineWidth + 1));
			stepper(cx, top + ROW * 4, inner, () -> Lang.t("Tavolsag", "Range") + ": " + c.range + Lang.t(" blokk", " blocks"),
				() -> c.range = Math.max(8, c.range - 16),
				() -> c.range = Math.min(512, c.range + 16));
			stepper(cx, top + ROW * 5, inner, () -> Lang.t("Freecam sebesseg", "Freecam speed") + ": " + c.freecamSpeed,
				() -> c.freecamSpeed = Math.max(1, c.freecamSpeed - 2),
				() -> c.freecamSpeed = Math.min(100, c.freecamSpeed + 2));
		} else {
			// Jatekosok fül: figyelt nevek
			toggle(cx, top, inner, Lang.t("Jatekos figyelo", "Player alert"), () -> c.watchEnabled, () -> c.watchEnabled = !c.watchEnabled);
			stepper(cx, top + ROW, inner, () -> Lang.t("Tavolsag", "Range") + ": " + c.watchRange + Lang.t(" blokk", " blocks"),
				() -> c.watchRange = Math.max(8, c.watchRange - 8),
				() -> c.watchRange = Math.min(512, c.watchRange + 8));

			int addW = 80;
			nameBox = new EditBox(this.font, cx, top + ROW * 2, inner - addW - 6, BTN_H, Component.empty());
			nameBox.setMaxLength(16);
			this.addRenderableWidget(nameBox);
			button(cx + inner - addW, top + ROW * 2, addW, () -> Lang.t("HOZZAAD", "ADD"), () -> WHITE, () -> false, this::addWatchedName);

			// a figyelt nevek listaja (legfeljebb 6 latszik), x-szel torolheto
			for (int n = 0; n < Math.min(6, c.watchNames.size()); n++) {
				String name = c.watchNames.get(n);
				int y = top + ROW * (3 + n);
				this.addRenderableWidget(new Label(cx, y, inner - 28, BTN_H, () -> name));
				button(cx + inner - 24, y, 24, () -> "x", () -> WHITE, () -> false, () -> removeWatchedName(name));
			}
		}

		button(cx, y0 + panelH - 26, inner, () -> Lang.t("KESZ", "DONE"), () -> WHITE, () -> false, this::onClose);
	}

	private static String onOff(boolean value) {
		return value ? Lang.t("BE", "ON") : Lang.t("KI", "OFF");
	}

	private void addWatchedName() {
		if (nameBox == null) {
			return;
		}
		String name = nameBox.getValue().trim();
		// ervenyes Minecraft jatekosnev: betu, szam, alahuzas, max 16 karakter
		if (!name.matches("[A-Za-z0-9_]{1,16}")) {
			return;
		}
		GlowConfig c = GlowConfig.get();
		for (String existing : c.watchNames) {
			if (existing.equalsIgnoreCase(name)) {
				return;
			}
		}
		c.watchNames.add(name);
		this.rebuildWidgets();
	}

	private void removeWatchedName(String name) {
		GlowConfig.get().watchNames.remove(name);
		this.rebuildWidgets();
	}

	private void switchPage(int newPage) {
		page = newPage;
		this.rebuildWidgets();
	}

	private void toggle(int x, int y, int w, String label, BooleanSupplier value, Runnable flip) {
		button(x, y, w, () -> label + ": " + onOff(value.getAsBoolean()),
			() -> value.getAsBoolean() ? WHITE : GRAY, () -> false, flip);
	}

	private void stepper(int x, int y, int inner, Supplier<String> label, Runnable minus, Runnable plus) {
		this.addRenderableWidget(new Label(x, y, inner - 56, BTN_H, label));
		button(x + inner - 52, y, 24, () -> "-", () -> WHITE, () -> false, minus);
		button(x + inner - 24, y, 24, () -> "+", () -> WHITE, () -> false, plus);
	}

	/**
	 * Egy sajat kinezetu gomb: a rajzolast a FlatLook vegzi, a kattintast egy lathatatlan
	 * (atlatszo) vanilla gomb kezeli fole.
	 */
	private void button(int x, int y, int w, Supplier<String> text, IntSupplier textColor, BooleanSupplier selected, Runnable action) {
		this.addRenderableWidget(new FlatLook(x, y, w, BTN_H, text, textColor, selected));
		Button hit = Button.builder(Component.empty(), b -> action.run())
			.bounds(x, y, w, BTN_H)
			.build();
		hit.setAlpha(0f);
		this.addRenderableWidget(hit);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// ugyanaz a gomb (M) be is zarja a menut
		// ha a nevmezobe gepelsz, az M betu ne zarja be a menut
		boolean typing = this.getFocused() instanceof EditBox;
		if (!typing && ContainerGlowClient.OPEN_KEY != null && ContainerGlowClient.OPEN_KEY.matches(event)) {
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

	private static void drawText(GuiGraphicsExtractor g, String text, int x, int y, int color) {
		Font font = Minecraft.getInstance().font;
		g.text(font, text, x, y, color, false);
	}

	private static int textWidth(String text) {
		return Minecraft.getInstance().font.width(text);
	}

	/** A fekete hatter feher kerettel es cimmel. */
	private static final class Panel extends AbstractWidget {
		private final String title;

		Panel(int x, int y, int w, int h, String title) {
			super(x, y, w, h, Component.empty());
			this.title = title;
			this.active = false;
		}

		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
			int x = getX();
			int y = getY();
			int w = getWidth();
			int h = getHeight();
			g.fill(x, y, x + w, y + h, 0xF2000000);
			g.outline(x, y, w, h, WHITE);
			drawText(g, title, x + PAD, y + 8, WHITE);
			g.fill(x + PAD, y + 18, x + w - PAD, y + 19, LINE_GRAY);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {}
	}

	/** Balra igazitott szoveg. */
	private static final class Label extends AbstractWidget {
		private final Supplier<String> text;

		Label(int x, int y, int w, int h, Supplier<String> text) {
			super(x, y, w, h, Component.empty());
			this.text = text;
			this.active = false;
		}

		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
			drawText(g, text.get(), getX() + 4, getY() + (getHeight() - 8) / 2, WHITE);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {}
	}

	/** Lapos, fekete-feher gomb kinezet (csak rajzol, a kattintast mas kezeli). */
	private static final class FlatLook extends AbstractWidget {
		private final Supplier<String> text;
		private final IntSupplier textColor;
		private final BooleanSupplier selected;

		FlatLook(int x, int y, int w, int h, Supplier<String> text, IntSupplier textColor, BooleanSupplier selected) {
			super(x, y, w, h, Component.empty());
			this.text = text;
			this.textColor = textColor;
			this.selected = selected;
			this.active = false;
		}

		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
			int x = getX();
			int y = getY();
			int w = getWidth();
			int h = getHeight();
			boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
			boolean sel = selected.getAsBoolean();

			int background = sel ? WHITE : (hover ? DARK_GRAY : BLACK);
			int foreground = sel ? BLACK : textColor.getAsInt();
			g.fill(x, y, x + w, y + h, background);
			g.outline(x, y, w, h, (hover || sel) ? WHITE : LINE_GRAY);

			String s = text.get();
			drawText(g, s, x + (w - textWidth(s)) / 2, y + (h - 8) / 2, foreground);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {}
	}
}
