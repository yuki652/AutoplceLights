package com.markline;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** The panel, page tabs and controls that the MarkLine pages share. */
abstract class SoftScreen extends Screen {
	protected static final int WIDTH = 312;
	protected static final int HEIGHT = 214;
	protected static final int LEFT = 10;
	protected static final int LEFT_WIDTH = 176;
	protected static final int RIGHT = 196;
	protected static final int RIGHT_WIDTH = 106;
	protected static final int PAD_X = RIGHT + RIGHT_WIDTH / 2;
	protected static final int PAD_Y = 68;
	private static final String[] PAGES = {"วางบล็อก", "ปลูกไผ่"};

	protected final Minecraft game = Minecraft.getInstance();
	protected int x;
	protected int y;
	private final int page;

	SoftScreen(int page) {
		super(Component.literal("MarkLine"));
		this.page = page;
	}

	/** Draws the fixed parts of the page, below the controls. */
	protected abstract void paint(Paint p);

	@Override
	protected void init() {
		x = (width - WIDTH) / 2;
		y = (height - HEIGHT) / 2;

		add(WIDTH - 26, 8, 16, 16, () -> "ปิด", this::onClose, (p, w, hot) -> {
			p.circle(w.getX() + 8, w.getY() + 8, 8, hot ? Paint.PURPLE : Paint.NAVY);
			p.centered("×", w.getX() + 8.5, w.getY() + 4, Paint.WHITE);
		});

		for (int i = 0; i < PAGES.length; i++) {
			int to = i;
			add(LEFT + 4 + i * 62, 7, 58, 18, () -> PAGES[to], () -> {
				if (to != page) game.gui.setScreen(to == 0 ? new LightScreen() : new BambooScreen());
			}, (p, w, hot) -> {
				p.centered(PAGES[to], w.getX() + w.getWidth() / 2.0, w.getY() + 4, to == page || hot ? Paint.NAVY : Paint.MUTED);

				if (to == page) p.pill(w.getX() + 12, w.getY() + 15, w.getWidth() - 24, 2, Paint.PURPLE);
			});
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		Paint p = new Paint(graphics);
		p.shadow(x, y, WIDTH, HEIGHT, 14);
		p.round(x, y, WIDTH, HEIGHT, 14, Paint.PANEL);
		paint(p);
	}

	/** The two corners, as rows of the navy card. */
	protected void points(IntFunction<BlockPos> point, String hint, IntConsumer onPress) {
		for (int i = 0; i < 2; i++) {
			int which = i;
			add(LEFT, 30 + i * 28, LEFT_WIDTH, 28, () -> "จุด " + (which + 1), () -> onPress.accept(which), (p, w, hot) -> {
				BlockPos pos = point.apply(which);
				p.circle(w.getX() + 17, w.getY() + 14, 8, pos != null || hot ? Paint.PURPLE : Paint.NAVY_LIGHT);
				p.centered(String.valueOf(which + 1), w.getX() + 17.5, w.getY() + 10, Paint.WHITE);
				p.text("จุด " + (which + 1), w.getX() + 32, w.getY() + 10, Paint.WHITE);
				p.rightAligned(pos == null ? hint : pos.getX() + "  " + pos.getY() + "  " + pos.getZ(),
						w.getX() + LEFT_WIDTH - 10, w.getY() + 10, pos == null && !hot ? Paint.MUTED : Paint.WHITE);
			});
		}
	}

	protected void pointsCard(Paint p) {
		p.shadow(x + LEFT, y + 30, LEFT_WIDTH, 56, 9);
		p.round(x + LEFT, y + 30, LEFT_WIDTH, 56, 9, Paint.NAVY);
		p.round(x + LEFT + 10, y + 57.5, LEFT_WIDTH - 20, 0.8, 0.4, Paint.NAVY_LIGHT);
	}

	protected void choiceBar(Paint p) {
		p.shadow(x + LEFT, y + 94, LEFT_WIDTH, 22, 11);
		p.pill(x + LEFT, y + 94, LEFT_WIDTH, 22, Paint.NAVY);
	}

	protected void choice(int i, int count, String name, BooleanSupplier chosen, Runnable onPress) {
		int from = LEFT + 2 + i * (LEFT_WIDTH - 4) / count;
		int to = LEFT + 2 + (i + 1) * (LEFT_WIDTH - 4) / count;
		add(from, 96, to - from, 18, () -> name, onPress, (p, widget, hot) -> {
			if (chosen.getAsBoolean() || hot) {
				p.pill(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), chosen.getAsBoolean() ? Paint.PURPLE : Paint.NAVY_LIGHT);
			}

			p.centered(name, widget.getX() + widget.getWidth() / 2.0, widget.getY() + 5, Paint.WHITE);
		});
	}

	protected void mainButton(Supplier<String> name, BooleanSupplier running, BooleanSupplier ready, Runnable onPress) {
		add(LEFT, 184, WIDTH - 2 * LEFT, 22, name, onPress, (p, w, hot) -> {
			boolean busy = running.getAsBoolean();
			boolean usable = busy || ready.getAsBoolean();
			int color = busy ? hot ? Paint.NAVY_LIGHT : Paint.NAVY : !usable ? 0xFFD3D0E6 : hot ? Paint.PURPLE_LIGHT : Paint.PURPLE;

			if (usable) p.shadow(w.getX(), w.getY(), w.getWidth(), w.getHeight(), 11);

			p.pill(w.getX(), w.getY(), w.getWidth(), w.getHeight(), color);
			p.centered(w.getMessage().getString(), w.getX() + w.getWidth() / 2.0, w.getY() + 7, usable ? Paint.WHITE : Paint.MUTED);
		});
	}

	private void statusCard(Paint p) {
		p.shadow(x + LEFT, y + 149, LEFT_WIDTH, 28, 8);
		p.round(x + LEFT, y + 149, LEFT_WIDTH, 28, 8, Paint.WHITE);
	}

	protected void progressCard(Paint p, String text, double part) {
		statusCard(p);
		int left = x + LEFT;
		int top = y + 149;
		double shown = Math.max(0, Math.min(1, part));
		p.text(text, left + 10, top + 5, Paint.NAVY);
		p.rightAligned(Math.round(shown * 100) + "%", left + LEFT_WIDTH - 10, top + 5, Paint.NAVY);
		p.pill(left + 10, top + 18, LEFT_WIDTH - 20, 4, 0xFFE2DFF2);
		p.pill(left + 10, top + 18, Math.max(4, (LEFT_WIDTH - 20) * shown), 4, Paint.PURPLE);
	}

	protected void messageCard(Paint p, String text, boolean good) {
		statusCard(p);
		int left = x + LEFT;
		int top = y + 149;
		p.circle(left + 13, top + 14, 3, good ? Paint.PURPLE : Paint.RED);
		int split = p.width(text) > LEFT_WIDTH - 28 ? middleSpace(text) : -1;

		if (split < 0) {
			p.text(text, left + 21, top + 10, Paint.NAVY);
		} else {
			p.text(text.substring(0, split), left + 21, top + 4, Paint.NAVY);
			p.text(text.substring(split + 1), left + 21, top + 16, Paint.NAVY);
		}
	}

	private static int middleSpace(String text) {
		int best = -1;

		for (int i = text.indexOf(' '); i >= 0; i = text.indexOf(' ', i + 1)) {
			if (best < 0 || Math.abs(i - text.length() / 2) < Math.abs(best - text.length() / 2)) best = i;
		}

		return best;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	protected void roundButton(int left, int top, String sign, Runnable onPress) {
		add(left, top, 20, 20, () -> sign, onPress, (p, w, hot) -> {
			p.shadow(w.getX(), w.getY(), 20, 20, 10);
			p.circle(w.getX() + 10, w.getY() + 10, 10, Paint.WHITE);
			int color = hot ? Paint.PURPLE_LIGHT : Paint.PURPLE;
			p.pill(w.getX() + 6, w.getY() + 9.25, 8, 1.5, color);

			if (sign.equals("+")) p.pill(w.getX() + 9.25, w.getY() + 6, 1.5, 8, color);
		});
	}

	protected void add(int left, int top, int w, int h, Supplier<String> name, Runnable onPress, Look look) {
		addRenderableWidget(new SoftButton(x + left, y + top, w, h, name, onPress, look));
	}

	protected interface Look {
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

	protected abstract static class Slider extends AbstractSliderButton {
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
