package dev.pookie.gui;

import com.mojang.authlib.GameProfile;
import dev.pookie.PookieManager;
import dev.pookie.config.PookieConfig;
import dev.pookie.config.PookieSettings;
import dev.pookie.data.LastSeenEntry;
import dev.pookie.data.Pookie;
import dev.pookie.util.MojangApi;
import dev.pookie.util.PookieText;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntConsumer;

/** The main Pookie GUI: Pookies, Add and Settings tabs (vanilla style). */
public class PookieScreen extends Screen {

	private enum Tab {POOKIES, ADD, SETTINGS}

	private final Screen parent;
	private Tab tab = Tab.POOKIES;

	// Shared list (Pookies + Add tabs).
	private PlayerRowList list;

	// Search field — used by both the Pookies and Add tabs.
	private TextFieldWidget search;

	// Add tab: debounced Mojang lookup.
	private long lastEditMillis;
	private boolean searchPending;
	private String lastLookup = "";
	private MojangApi.Profile mojangResult;
	private String mojangResultQuery = "";

	// Settings color buttons (swatches drawn over them).
	private ButtonWidget addColorButton;
	private ButtonWidget removeColorButton;

	public PookieScreen(Screen parent) {
		super(Text.literal("Pookie"));
		this.parent = parent;
	}

	private int contentTop() {
		return 46;
	}

	private int contentBottom() {
		return this.height - 34;
	}

	private int panelLeft() {
		int w = Math.min(this.width - 40, 320);
		return this.width / 2 - w / 2;
	}

	private int panelWidth() {
		return Math.min(this.width - 40, 320);
	}

	@Override
	protected void init() {
		// Tab bar.
		int tabW = 90;
		int gap = 4;
		int totalW = tabW * 3 + gap * 2;
		int tx = this.width / 2 - totalW / 2;
		int ty = 22;
		addTab(tx, ty, tabW, "Pookies", Tab.POOKIES);
		addTab(tx + (tabW + gap), ty, tabW, "Add", Tab.ADD);
		addTab(tx + (tabW + gap) * 2, ty, tabW, "Settings", Tab.SETTINGS);

		switch (tab) {
			case POOKIES -> initPookies();
			case ADD -> initAdd();
			case SETTINGS -> initSettings();
		}

		addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
				.dimensions(this.width / 2 - 60, this.height - 28, 120, 20)
				.build());
	}

	private void addTab(int x, int y, int w, String label, Tab target) {
		ButtonWidget button = ButtonWidget.builder(Text.literal(label), b -> {
			if (tab != target) {
				tab = target;
				clearAndInit();
			}
		}).dimensions(x, y, w, 20).build();
		button.active = (tab != target); // current tab shown as pressed/disabled
		addDrawableChild(button);
	}

	// ---- Pookies tab -------------------------------------------------------

	private void initPookies() {
		search = new TextFieldWidget(this.textRenderer, panelLeft(), contentTop(), panelWidth(), 20,
				Text.literal("Search"));
		search.setMaxLength(16);
		search.setPlaceholder(Text.literal("Filter your pookies...").formatted(Formatting.DARK_GRAY));
		search.setChangedListener(text -> refreshPookieRows());
		addDrawableChild(search);

		list = new PlayerRowList(panelLeft(), contentTop() + 26, panelWidth(),
				contentBottom() - contentTop() - 26);
		list.setEmptyMessage(Text.literal("No pookies yet. Add some in the Add tab."));
		refreshPookieRows();
		addDrawableChild(list);
	}

	private void refreshPookieRows() {
		String q = query().toLowerCase(Locale.ROOT);
		Set<UUID> online = PookieManager.onlinePookieUuids();
		List<PlayerRowList.Row> rows = new ArrayList<>();
		for (Pookie p : PookieManager.all()) {
			String name = p.lastKnownName() == null ? "" : p.lastKnownName();
			if (!q.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(q)) {
				continue;
			}
			UUID uuid = p.uuid();
			rows.add(new PlayerRowList.Row(uuid, name, online.contains(uuid), true,
					"Remove", 0xFF5555, () -> {
				PookieManager.remove(uuid);
				refreshPookieRows();
			}));
		}
		if (list != null) {
			list.setRows(rows);
			if (rows.isEmpty() && !q.isEmpty()) {
				list.setEmptyMessage(Text.literal("No pookies match \"" + query() + "\"."));
			} else {
				list.setEmptyMessage(Text.literal("No pookies yet. Add some in the Add tab."));
			}
		}
	}

	// ---- Add tab -----------------------------------------------------------

	private void initAdd() {
		search = new TextFieldWidget(this.textRenderer, panelLeft(), contentTop(), panelWidth(), 20,
				Text.literal("Search"));
		search.setMaxLength(16);
		search.setPlaceholder(Text.literal("Search players...").formatted(Formatting.DARK_GRAY));
		search.setChangedListener(text -> {
			lastEditMillis = System.currentTimeMillis();
			searchPending = true;
			refreshAddRows();
		});
		addDrawableChild(search);
		setInitialFocus(search);

		list = new PlayerRowList(panelLeft(), contentTop() + 26, panelWidth(), contentBottom() - contentTop() - 26);
		list.setEmptyMessage(Text.literal("No matching players."));
		refreshAddRows();
		addDrawableChild(list);
	}

	private String query() {
		return search == null ? "" : search.getText().trim();
	}

	private void refreshAddRows() {
		String q = query().toLowerCase(Locale.ROOT);
		Set<UUID> pookieUuids = PookieManager.all().stream().map(Pookie::uuid).collect(java.util.stream.Collectors.toSet());
		Set<UUID> onlineUuids = PookieManager.onlineUuids();

		// Preserve insertion order; dedupe by UUID.
		Map<UUID, PlayerRowList.Row> result = new LinkedHashMap<>();

		// 1. Online players (matching), excluding existing pookies.
		for (GameProfile profile : PookieManager.onlineProfiles()) {
			UUID uuid = profile.id();
			String name = profile.name();
			if (uuid == null || name == null || pookieUuids.contains(uuid)) {
				continue;
			}
			if (q.isEmpty() || name.toLowerCase(Locale.ROOT).contains(q)) {
				result.put(uuid, addRow(uuid, name, true));
			}
		}

		// 2. Last-seen cache (matching), only when searching.
		if (!q.isEmpty()) {
			for (Map.Entry<UUID, LastSeenEntry> entry : PookieConfig.data().lastSeen.entrySet()) {
				UUID uuid = entry.getKey();
				String name = entry.getValue().name();
				if (pookieUuids.contains(uuid) || result.containsKey(uuid) || name == null) {
					continue;
				}
				if (name.toLowerCase(Locale.ROOT).contains(q)) {
					result.put(uuid, addRow(uuid, name, onlineUuids.contains(uuid)));
				}
			}
		}

		List<PlayerRowList.Row> rows = new ArrayList<>();

		// 3. Authoritative Mojang result for the exact typed name — at the very top.
		if (mojangResult != null && mojangResultQuery.equalsIgnoreCase(query())
				&& !pookieUuids.contains(mojangResult.uuid())) {
			result.remove(mojangResult.uuid()); // avoid duplicate lower down
			rows.add(addRow(mojangResult.uuid(), mojangResult.name(), onlineUuids.contains(mojangResult.uuid())));
		} else if (mojangResult == null && !query().isEmpty() && mojangResultQuery.equalsIgnoreCase(query())) {
			// Mojang confirmed no such account — still let the user add it (no head).
			UUID offline = MojangApi.offlineUuid(query());
			if (!pookieUuids.contains(offline)) {
				rows.add(addRow(offline, query(), false));
			}
		}
		rows.addAll(result.values());

		if (list != null) {
			list.setRows(rows);
		}
	}

	private PlayerRowList.Row addRow(UUID uuid, String name, boolean online) {
		return new PlayerRowList.Row(uuid, name, online, false, "Add", 0x55FF55, () -> {
			PookieManager.add(uuid, name);
			refreshAddRows();
		});
	}

	@Override
	public void tick() {
		super.tick();
		if (tab != Tab.ADD || !searchPending) {
			return;
		}
		if (System.currentTimeMillis() - lastEditMillis < 300) {
			return; // debounce
		}
		searchPending = false;
		String q = query();
		if (q.isEmpty() || q.equalsIgnoreCase(lastLookup)) {
			return;
		}
		lastLookup = q;
		MojangApi.resolve(q).thenAccept(opt -> this.client.execute(() -> {
			if (this.client.currentScreen != this || tab != Tab.ADD || !query().equalsIgnoreCase(q)) {
				return;
			}
			mojangResult = opt.orElse(null);
			mojangResultQuery = q;
			refreshAddRows();
		}));
	}

	// ---- Settings tab ------------------------------------------------------

	private void initSettings() {
		PookieSettings s = PookieConfig.settings();
		int cx = this.width / 2;
		int colW = 150;
		int leftX = cx - colW - 6;
		int rightX = cx + 6;
		int y0 = contentTop() + 6;
		int step = 24;

		// Left column.
		addDrawableChild(toggle(leftX, y0, colW, "Mod enabled", s.modEnabled, v -> s.modEnabled = v));
		addDrawableChild(toggle(leftX, y0 + step, colW, "Pet protection", s.petProtection, v -> s.petProtection = v));
		addDrawableChild(toggle(leftX, y0 + step * 2, colW, "Confirmations", s.confirmationMessages, v -> s.confirmationMessages = v));
		addDrawableChild(toggle(leftX, y0 + step * 3, colW, "Chat name prefix", s.pookieNamePrefix, v -> s.pookieNamePrefix = v));
		addDrawableChild(new IntSlider(leftX, y0 + step * 4, colW, "Look-at", "deg", 1, 15,
				(int) Math.round(s.lookAtToleranceDegrees), v -> {
			s.lookAtToleranceDegrees = v;
			save();
		}));
		addDrawableChild(new IntSlider(leftX, y0 + step * 5, colW, "Last-seen window", "d", 1, 30,
				s.lastSeenWindowDays, v -> {
			s.lastSeenWindowDays = v;
			save();
		}));

		// Right column.
		addDrawableChild(new IntSlider(rightX, y0, colW, "Hold to add", "t", 0, 40,
				s.holdToAddTicks, v -> {
			s.holdToAddTicks = v;
			save();
		}));
		addColorButton = ButtonWidget.builder(Text.literal("Add glow color"),
				b -> this.client.setScreen(new ColorEditScreen(this, Text.literal("Add glow color"),
						s.aboutToAddColor, s.aboutToAddAlpha,
						applyColor(c -> s.aboutToAddColor = c),
						applyColor(a -> s.aboutToAddAlpha = a))))
				.dimensions(rightX, y0 + step, colW, 20).build();
		addDrawableChild(addColorButton);

		addDrawableChild(new IntSlider(rightX, y0 + step * 2, colW, "Hold to remove", "t", 0, 40,
				s.holdToRemoveTicks, v -> {
			s.holdToRemoveTicks = v;
			save();
		}));
		removeColorButton = ButtonWidget.builder(Text.literal("Remove glow color"),
				b -> this.client.setScreen(new ColorEditScreen(this, Text.literal("Remove glow color"),
						s.aboutToRemoveColor, s.aboutToRemoveAlpha,
						applyColor(c -> s.aboutToRemoveColor = c),
						applyColor(a -> s.aboutToRemoveAlpha = a))))
				.dimensions(rightX, y0 + step * 3, colW, 20).build();
		addDrawableChild(removeColorButton);

		addDrawableChild(new IntSlider(rightX, y0 + step * 4, colW, "Flash", "t", 1, 20,
				s.feedbackFlashTicks, v -> {
			s.feedbackFlashTicks = v;
			save();
		}));
	}

	private IntConsumer applyColor(IntConsumer setter) {
		return value -> {
			setter.accept(value);
			save();
		};
	}

	private CyclingButtonWidget<Boolean> toggle(int x, int y, int w, String label, boolean value, java.util.function.Consumer<Boolean> setter) {
		return CyclingButtonWidget.onOffBuilder(value)
				.build(x, y, w, 20, Text.literal(label), (button, v) -> {
					setter.accept(v);
					save();
				});
	}

	private void save() {
		PookieConfig.saveSettings();
	}

	// ---- render ------------------------------------------------------------

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		context.drawCenteredTextWithShadow(this.textRenderer,
				PookieText.prefix().append(Text.literal("Friends").formatted(Formatting.WHITE)),
				this.width / 2, 8, 0xFFFFFFFF);

		if (tab == Tab.SETTINGS) {
			PookieSettings s = PookieConfig.settings();
			drawSwatch(context, addColorButton, s.aboutToAddColor, s.aboutToAddAlpha);
			drawSwatch(context, removeColorButton, s.aboutToRemoveColor, s.aboutToRemoveAlpha);
		}
	}

	private void drawSwatch(DrawContext context, ButtonWidget button, int rgb, int alpha) {
		if (button == null) {
			return;
		}
		int sx = button.getX() + button.getWidth() - 18;
		int sy = button.getY() + 4;
		// Checker behind so alpha is visible.
		context.fill(sx, sy, sx + 12, sy + 12, 0xFF555555);
		context.fill(sx, sy, sx + 6, sy + 6, 0xFF888888);
		context.fill(sx + 6, sy + 6, sx + 12, sy + 12, 0xFF888888);
		int argb = (MathHelper.clamp(alpha, 0, 255) << 24) | (rgb & 0xFFFFFF);
		context.fill(sx, sy, sx + 12, sy + 12, argb);
		GuiUtil.drawBorder(context, sx, sy, 12, 12, 0xFFFFFFFF);
	}

	@Override
	public void close() {
		this.client.setScreen(parent);
	}

	// ---- integer slider ----------------------------------------------------

	private static final class IntSlider extends SliderWidget {
		private final String label;
		private final String unit;
		private final int min;
		private final int max;
		private final IntConsumer setter;

		IntSlider(int x, int y, int width, String label, String unit, int min, int max, int current, IntConsumer setter) {
			super(x, y, width, 20, Text.empty(),
					(double) (MathHelper.clamp(current, min, max) - min) / (max - min));
			this.label = label;
			this.unit = unit;
			this.min = min;
			this.max = max;
			this.setter = setter;
			updateMessage();
		}

		private int current() {
			return min + (int) Math.round(this.value * (max - min));
		}

		@Override
		protected void updateMessage() {
			setMessage(Text.literal(label + ": " + current() + unit));
		}

		@Override
		protected void applyValue() {
			setter.accept(current());
		}
	}
}
