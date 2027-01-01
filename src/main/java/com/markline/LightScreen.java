package com.markline;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Everything the /light commands do, on one page. The game keeps running behind it. */
final class LightScreen extends Screen {
	private static final int WIDTH = 312;
	private static final int HEIGHT = 214;
	private static final int LEFT = 10;
	private static final int LEFT_WIDTH = 176;
	private static final int RIGHT = 196;
	private static final int RIGHT_WIDTH = 106;
	private static final int PAD_X = RIGHT + RIGHT_WIDTH / 2;
	private static final int PAD_Y = 68;

	/** Kept while the game runs, so the height survives closing the screen to walk to the second corner. */
	private static String chosenY = "";

	private final Minecraft game = Minecraft.getInstance();
	private int x;
	private int y;
	private EditBox heightBox;

	LightScreen() {
		super(Component.literal("MarkLine"));
	}

	@Override
	protected void init() {
		x = (width - WIDTH) / 2;
		y = (height - HEIGHT) / 2;

		add(WIDTH - 26, 8, 16, 16, () -> "ปิด", this::onClose, (p, w, hot) -> {
			p.circle(w.getX() + 8, w.getY() + 8, 8, hot ? Paint.PURPLE : Paint.NAVY);
			p.centered("×", w.getX() + 8.5, w.getY() + 4, Paint.WHITE);
		});

		for (int i = 0; i < 2; i++) {
			int which = i;
			add(LEFT, 30 + i * 28, LEFT_WIDTH, 28, () -> "จุด " + (which + 1), () -> usePoint(which), (p, w, hot) -> {
				BlockPos pos = MarkLineMod.point(which);
				p.circle(w.getX() + 17, w.getY() + 14, 8, pos != null || hot ? Paint.PURPLE : Paint.NAVY_LIGHT);
				p.centered(String.valueOf(which + 1), w.getX() + 17.5, w.getY() + 10, Paint.WHITE);
				p.text("จุด " + (which + 1), w.getX() + 32, w.getY() + 10, Paint.WHITE);
				p.rightAligned(pos == null ? "กดเพื่อใช้จุดที่ยืน" : pos.getX() + "  " + pos.getY() + "  " + pos.getZ(),
						w.getX() + LEFT_WIDTH - 10, w.getY() + 10, pos == null && !hot ? Paint.MUTED : Paint.WHITE);
			});
		}

		direction(MarkPlan.Dir.NORTH, "North", "N", 0, -1);
		direction(MarkPlan.Dir.SOUTH, "South", "S", 0, 1);
		direction(MarkPlan.Dir.EAST, "East", "E", 1, 0);
		direction(MarkPlan.Dir.WEST, "West", "W", -1, 0);

		String[] names = {"บิน", "เดิน", "อัตโนมัติ"};
		BuildJob.Mode[] modes = BuildJob.Mode.values();

		for (int i = 0; i < modes.length; i++) {
			BuildJob.Mode mode = modes[i];
			String name = names[i];
			int from = LEFT + 2 + i * (LEFT_WIDTH - 4) / 3;
			int to = LEFT + 2 + (i + 1) * (LEFT_WIDTH - 4) / 3;
			choice(from, 96, to - from, 18, name, () -> MarkLineMod.mode() == mode, () -> MarkLineMod.chooseMode(mode));
		}

		roundButton(LEFT + 42, 122, "-", () -> changeHeight(-1));
		heightBox = new EditBox(font, x + LEFT + 72, y + 128, 36, 10, Component.literal("y"));
		heightBox.setBordered(false);
		heightBox.setTextShadow(false);
		heightBox.setTextColor(Paint.WHITE);
		heightBox.setMaxLength(5);
		heightBox.addFormatter((text, offset) -> FormattedCharSequence.forward(text, Paint.STYLE));
		heightBox.setValue(chosenY);
		heightBox.setResponder(text -> chosenY = text.trim());
		addRenderableWidget(heightBox);
		roundButton(LEFT + 112, 122, "+", () -> changeHeight(1));
		add(LEFT + 138, 122, 38, 20, () -> "ที่ยืน", () -> setHeight(game.player.blockPosition().getY()), (p, w, hot) -> {
			p.pill(w.getX(), w.getY(), w.getWidth(), w.getHeight(), hot ? Paint.PURPLE_LIGHT : Paint.PURPLE);
			p.centered(w.getMessage().getString(), w.getX() + w.getWidth() / 2.0, w.getY() + 6, Paint.WHITE);
		});

		addRenderableWidget(new Slider(x + RIGHT, y + 114, RIGHT_WIDTH, (MarkLineMod.placeSpeed() - 1) / 19.0) {
			@Override
			String title() {
				return "ความเร็ววาง";
			}

			@Override
			String amount() {
				return String.valueOf(MarkLineMod.placeSpeed());
			}

			@Override
			void choose(double position) {
				MarkLineMod.choosePlaceSpeed(1 + (int) Math.round(position * 19));
			}
		});
		addRenderableWidget(new Slider(x + RIGHT, y + 146, RIGHT_WIDTH, (MarkLineMod.flySpeed() - 0.1) / 1.9) {
			@Override
			String title() {
				return "ความเร็วบิน";
			}

			@Override
			String amount() {
				return String.format(Locale.ROOT, "%.2f", MarkLineMod.flySpeed());
			}

			@Override
			void choose(double position) {
				MarkLineMod.chooseFlySpeed(0.1 + position * 1.9);
			}
		});

		add(LEFT, 184, WIDTH - 2 * LEFT, 22, () -> MarkLineMod.job() == null ? "เริ่มวาง" : "หยุด", this::act, (p, w, hot) -> {
			boolean usable = MarkLineMod.job() != null || problem() == null;
			int color = MarkLineMod.job() != null ? hot ? Paint.NAVY_LIGHT : Paint.NAVY : !usable ? 0xFFD3D0E6 : hot ? Paint.PURPLE_LIGHT : Paint.PURPLE;

			if (usable) p.shadow(w.getX(), w.getY(), w.getWidth(), w.getHeight(), 11);

			p.pill(w.getX(), w.getY(), w.getWidth(), w.getHeight(), color);
			p.centered(w.getMessage().getString(), w.getX() + w.getWidth() / 2.0, w.getY() + 7, usable ? Paint.WHITE : Paint.MUTED);
		});
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		Paint p = new Paint(graphics);
		p.shadow(x, y, WIDTH, HEIGHT, 14);
		p.round(x, y, WIDTH, HEIGHT, 14, Paint.PANEL);
		p.text("MarkLine", x + LEFT + 4, y + 12, Paint.NAVY);

		p.shadow(x + LEFT, y + 30, LEFT_WIDTH, 56, 9);
		p.round(x + LEFT, y + 30, LEFT_WIDTH, 56, 9, Paint.NAVY);
		p.round(x + LEFT + 10, y + 57.5, LEFT_WIDTH - 20, 0.8, 0.4, Paint.NAVY_LIGHT);

		p.shadow(x + PAD_X - 38, y + PAD_Y - 38, 76, 76, 38);
		p.circle(x + PAD_X, y + PAD_Y, 38, Paint.NAVY);
		p.circle(x + PAD_X, y + PAD_Y, 12, Paint.NAVY_LIGHT);
		p.centered("ทิศ", x + PAD_X, y + PAD_Y - 4, Paint.WHITE);

		p.shadow(x + LEFT, y + 94, LEFT_WIDTH, 22, 11);
		p.pill(x + LEFT, y + 94, LEFT_WIDTH, 22, Paint.NAVY);

		p.text("ความสูง", x + LEFT + 2, y + 128, Paint.NAVY);
		p.pill(x + LEFT + 66, y + 122, 42, 20, Paint.NAVY);
		status(p);
	}

	/** White card with the progress, or with what is still missing. */
	private void status(Paint p) {
		int left = x + LEFT;
		int top = y + 149;
		p.shadow(left, top, LEFT_WIDTH, 28, 8);
		p.round(left, top, LEFT_WIDTH, 28, 8, Paint.WHITE);
		BuildJob job = MarkLineMod.job();

		if (job != null) {
			double part = Math.min(1, job.placedCount() / (double) job.blockCount());
			p.text("กำลังวาง " + job.placedCount() + "/" + job.blockCount(), left + 10, top + 5, Paint.NAVY);
			p.rightAligned(Math.round(part * 100) + "%", left + LEFT_WIDTH - 10, top + 5, Paint.NAVY);
			p.pill(left + 10, top + 18, LEFT_WIDTH - 20, 4, 0xFFE2DFF2);
			p.pill(left + 10, top + 18, Math.max(4, (LEFT_WIDTH - 20) * part), 4, Paint.PURPLE);
			return;
		}

		String problem = problem();

		if (problem != null) {
			p.circle(left + 13, top + 14, 3, Paint.RED);
			int split = p.width(problem) > LEFT_WIDTH - 28 ? middleSpace(problem) : -1;

			if (split < 0) {
				p.text(problem, left + 21, top + 10, Paint.NAVY);
			} else {
				p.text(problem.substring(0, split), left + 21, top + 4, Paint.NAVY);
				p.text(problem.substring(split + 1), left + 21, top + 16, Paint.NAVY);
			}
		} else {
			MarkPlan plan = MarkLineMod.plan();
			p.circle(left + 13, top + 14, 3, Paint.PURPLE);
			p.text("พร้อม  " + plan.lineCount + " เส้น  " + plan.blockCount() + " บล็อก", left + 21, top + 10, Paint.NAVY);
		}
	}

	private static int middleSpace(String text) {
		int best = -1;

		for (int i = text.indexOf(' '); i >= 0; i = text.indexOf(' ', i + 1)) {
			if (best < 0 || Math.abs(i - text.length() / 2) < Math.abs(best - text.length() / 2)) best = i;
		}

		return best;
	}

	private void usePoint(int which) {
		MarkLineMod.storePoint(game.player, game.level, which);

		if (which == 0 || chosenY.isEmpty()) {
			setHeight(MarkLineMod.point(which).getY());
		}
	}

	private void setHeight(int value) {
		heightBox.setValue(String.valueOf(value));
	}

	private void changeHeight(int by) {
		Integer now = heightNumber();
		setHeight((now == null ? game.player.blockPosition().getY() : now) + by);
	}

	private static Integer heightNumber() {
		try {
			return Integer.valueOf(chosenY);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	/** Short versions of the reasons, to fit the card. */
	private String problem() {
		if (MarkLineMod.job() != null) return null;
		if (MarkLineMod.point(0) == null) return "ยืนมุมแรก แล้วกดจุด 1";
		if (MarkLineMod.point(1) == null) return "ไปมุมตรงข้าม แล้วกดจุด 2";
		if (MarkLineMod.direction() == null) return "เลือกทิศ";
		if (MarkLineMod.mode() == null) return "เลือกบินหรือเดิน";

		Integer value = heightNumber();
		return value == null ? "ใส่ความสูงเป็นตัวเลข" : MarkLineMod.problem(game.player, game.level, value);
	}

	private void act() {
		if (MarkLineMod.job() != null) {
			MarkLineMod.cancel();
		} else if (problem() == null) {
			MarkLineMod.begin(game.player, game.level, heightNumber());
			onClose();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private void direction(MarkPlan.Dir dir, String name, String letter, int dx, int dy) {
		add(PAD_X + dx * 25 - 10, PAD_Y + dy * 25 - 10, 20, 20, () -> name, () -> MarkLineMod.chooseDirection(dir), (p, w, hot) -> {
			boolean chosen = MarkLineMod.direction() == dir;
			double cx = w.getX() + 10;
			double cy = w.getY() + 10;

			if (chosen || hot) p.circle(cx, cy, 10, chosen ? Paint.PURPLE : Paint.NAVY_LIGHT);

			p.centered(letter, cx + 0.5, cy - 4, Paint.WHITE);
		});
	}

	private void choice(int left, int top, int w, int h, String name, BooleanSupplier chosen, Runnable onPress) {
		add(left, top, w, h, () -> name, onPress, (p, widget, hot) -> {
			if (chosen.getAsBoolean() || hot) {
				p.pill(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), chosen.getAsBoolean() ? Paint.PURPLE : Paint.NAVY_LIGHT);
			}

			p.centered(name, widget.getX() + widget.getWidth() / 2.0, widget.getY() + 5, Paint.WHITE);
		});
	}

	private void roundButton(int left, int top, String sign, Runnable onPress) {
		add(left, top, 20, 20, () -> sign, onPress, (p, w, hot) -> {
			p.shadow(w.getX(), w.getY(), 20, 20, 10);
			p.circle(w.getX() + 10, w.getY() + 10, 10, Paint.WHITE);
			int color = hot ? Paint.PURPLE_LIGHT : Paint.PURPLE;
			p.pill(w.getX() + 6, w.getY() + 9.25, 8, 1.5, color);

			if (sign.equals("+")) p.pill(w.getX() + 9.25, w.getY() + 6, 1.5, 8, color);
		});
	}

	private void add(int left, int top, int w, int h, Supplier<String> name, Runnable onPress, Look look) {
		addRenderableWidget(new SoftButton(x + left, y + top, w, h, name, onPress, look));
	}

	private interface Look {
		void draw(Paint paint, AbstractWidget widget, boolean hot);
	}

	private static final class SoftButton extends AbstractWidget {
		private final Supplier<String> name;
		private final Runnable onPress;
		private final Look look;

		SoftButton(int x, int y, int width, int height, Supplier<String> name, Runnable onPress, Look look) {
			super(x, y, width, height, Component.literal(name.get()));
			this.name = name;
			this.onPress = onPress;
			this.look = look;
		}

		@Override
		public Component getMessage() {
			return Component.literal(name.get());
		}

		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
			look.draw(new Paint(graphics), this, isHovered());
		}

		@Override
		public void onClick(MouseButtonEvent event, boolean doubleClick) {
			onPress.run();
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			defaultButtonNarrationText(output);
		}
	}

	private abstract static class Slider extends AbstractSliderButton {
		Slider(int x, int y, int width, double value) {
			super(x, y, width, 26, Component.empty(), value);
			updateMessage();
		}

		abstract String title();

		abstract String amount();

		abstract void choose(double position);

		@Override
		protected void updateMessage() {
			setMessage(Component.literal(title() + " " + amount()));
		}

		@Override
		protected void applyValue() {
			choose(value);
		}

		@Override
		public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
			Paint p = new Paint(graphics);
			p.text(title(), getX() + 2, getY() + 1, Paint.NAVY);
			p.rightAligned(amount(), getX() + getWidth() - 2, getY() + 1, Paint.PURPLE);
			double knob = getX() + 5 + value * (getWidth() - 10);
			p.pill(getX(), getY() + 15, getWidth(), 7, Paint.NAVY);
			p.pill(getX() + 1, getY() + 16, knob - getX() + 2, 5, Paint.PURPLE);
			p.shadow(knob - 5, getY() + 13.5, 10, 10, 5);
			p.circle(knob, getY() + 18.5, 5, isHovered() ? 0xFFF3DDFF : Paint.WHITE);
		}
	}
}
