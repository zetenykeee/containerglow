package hu.containerglow;

/** A kiemelheto blokk-tipusok. Mindegyiknek kulon kapcsoloja es szine van a menuben. */
public enum Kind {
	CHEST("Chest", 1, true, true),
	ENDER_CHEST("Ender chest", 6, true, true),
	FURNACE("Furnace", 0, true, true),
	BARREL("Barrel", 2, true, true),
	SHULKER("Shulker", 7, true, true),
	HOPPER("Hopper", 4, false, true),
	DISPENSER("Dispenser/Dropper", 5, false, true),
	BREWING_STAND("Brewing stand", 3, false, true),
	// a respawn anchornak nincs menuje, ezert "meg nem nyitott" jeloles sincs rajta
	RESPAWN_ANCHOR("Respawn anchor", 6, true, false);

	public final String label;
	/** index a GlowConfig.COLORS tombbe */
	public final int defaultColor;
	public final boolean defaultEnabled;
	/** kinyithato-e (ezeket lehet "meg nem nyitott"-kent jelolni) */
	public final boolean hasMenu;

	Kind(String label, int defaultColor, boolean defaultEnabled, boolean hasMenu) {
		this.label = label;
		this.defaultColor = defaultColor;
		this.defaultEnabled = defaultEnabled;
		this.hasMenu = hasMenu;
	}
}
