package com.markline;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Everything the /light commands do, on one page. The game keeps running behind it. */
final class LightScreen extends Screen {
	private static final int WIDTH = 300;
	private static final int ROW = 24;
	private static final int GAP = 4;

	/** Kept while the game runs, so the height survives closing the screen to walk to the second corner. */
	private static String chosenY = "";

	private final Minecraft game = Minecraft.getInstance();
	private StringWidget status;
	private Button action;
	private boolean wasRunning;

	LightScreen() {
		super(Component.literal("MarkLine"));
	}

	@Override
	protected void init() {
		int left = (width - WIDTH) / 2;
		int y = Math.max(4, (height - ROW * 8) / 2);
		wasRunning = MarkLineMod.job() != null;

		label(left, y, WIDTH, Component.literal("MarkLine - วางบล็อกเป็นเส้น"));
		y += ROW - 8;

		for (int which = 0; which < 2; which++) {
			int point = which;
			BlockPos pos = MarkLineMod.point(which);
			String text = "จุด " + (which + 1) + ": " + (pos == null ? "กดเพื่อใช้ที่ยืน" : pos.getX() + " " + pos.getY() + " " + pos.getZ());
			button(left, y, 2, which, text, pos != null, () -> {
				MarkLineMod.storePoint(game.player, game.level, point);

				if (point == 0 || chosenY.isEmpty()) {
					chosenY = String.valueOf(MarkLineMod.point(point).getY());
				}
			});
		}

		y += ROW;
		MarkPlan.Dir[] directions = MarkPlan.Dir.values();
		String[] directionNames = {"North", "South", "East", "West"};

		for (int i = 0; i < directions.length; i++) {
			MarkPlan.Dir dir = directions[i];
			button(left, y, 4, i, directionNames[i], MarkLineMod.direction() == dir, () -> MarkLineMod.chooseDirection(dir));
		}

		y += ROW;
		BuildJob.Mode[] modes = BuildJob.Mode.values();
		String[] modeNames = {"บินวาง", "เดินวาง", "อัตโนมัติ"};

		for (int i = 0; i < modes.length; i++) {
			BuildJob.Mode mode = modes[i];
			button(left, y, 3, i, modeNames[i], MarkLineMod.mode() == mode, () -> MarkLineMod.chooseMode(mode));
		}

		y += ROW;
		label(left, y + 6, 60, Component.literal("ความสูง y"));
		small(left + 64, y, "-", () -> changeHeight(-1));
		EditBox box = new EditBox(font, left + 88, y, 60, 20, Component.literal("y"));
		box.setMaxLength(6);
		box.setValue(chosenY);
		box.setResponder(text -> chosenY = text.trim());
		addRenderableWidget(box);
		small(left + 152, y, "+", () -> changeHeight(1));
		addRenderableWidget(Button.builder(Component.literal("วางบนพื้นที่ยืน"), b -> {
			chosenY = String.valueOf(game.player.blockPosition().getY());
			rebuildWidgets();
		}).bounds(left + 180, y, WIDTH - 180, 20).build());

		y += ROW;
		int half = (WIDTH - GAP) / 2;
		addRenderableWidget(new Slider(left, y, half, (MarkLineMod.placeSpeed() - 1) / 19.0) {
			@Override
			String text() {
				return "วาง " + MarkLineMod.placeSpeed() + " เดิน " + BuildJob.walkBlocksPerSecond(MarkLineMod.placeSpeed()) + " /วิ";
			}

			@Override
			void choose(double position) {
				MarkLineMod.choosePlaceSpeed(1 + (int) Math.round(position * 19));
			}
		});
		addRenderableWidget(new Slider(left + half + GAP, y, half, (MarkLineMod.flySpeed() - 0.1) / 1.9) {
			@Override
			String text() {
				return String.format(Locale.ROOT, "ความเร็วบิน %.3f", MarkLineMod.flySpeed());
			}

			@Override
			void choose(double position) {
				MarkLineMod.chooseFlySpeed(0.1 + position * 1.9);
			}
		});

		y += ROW;
		status = label(left, y + 4, WIDTH, Component.empty());
		y += ROW - 4;
		action = addRenderableWidget(Button.builder(Component.literal(wasRunning ? "หยุด" : "เริ่มวาง"), b -> act()).bounds(left, y, half, 20).build());
		addRenderableWidget(Button.builder(Component.literal("ปิด"), b -> onClose()).bounds(left + half + GAP, y, half, 20).build());
		refresh();
	}

	private StringWidget label(int x, int y, int labelWidth, Component text) {
		return addRenderableWidget(new StringWidget(x, y, labelWidth, 9, text, font));
	}

	private void button(int left, int y, int columns, int column, String text, boolean chosen, Runnable onPress) {
		int size = (WIDTH - GAP * (columns - 1)) / columns;
		addRenderableWidget(Button.builder(Chat.text(text, chosen ? Chat.GREEN : 0xFFFFFF), b -> {
			onPress.run();
			rebuildWidgets();
		}).bounds(left + column * (size + GAP), y, size, 20).build());
	}

	private void small(int x, int y, String text, Runnable onPress) {
		addRenderableWidget(Button.builder(Component.literal(text), b -> {
			onPress.run();
			rebuildWidgets();
		}).bounds(x, y, 20, 20).build());
	}

	private void changeHeight(int by) {
		Integer y = chosenHeight();
		chosenY = String.valueOf((y == null ? game.player.blockPosition().getY() : y) + by);
	}

	private static Integer chosenHeight() {
		try {
			return Integer.valueOf(chosenY);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private String problem() {
		Integer y = chosenHeight();
		return y == null ? "ใส่ความสูง y เป็นตัวเลข" : MarkLineMod.problem(game.player, game.level, y);
	}

	private void act() {
		if (MarkLineMod.job() != null) {
			MarkLineMod.cancel();
			rebuildWidgets();
		} else if (problem() == null) {
			MarkLineMod.begin(game.player, game.level, chosenHeight());
			onClose();
		}
	}

	@Override
	public void tick() {
		if (wasRunning != (MarkLineMod.job() != null)) {
			rebuildWidgets();
		} else {
			refresh();
		}
	}

	private void refresh() {
		BuildJob job = MarkLineMod.job();

		if (job != null) {
			status.setMessage(Chat.text("กำลังวาง " + job.placedCount() + " / " + job.blockCount(), Chat.YELLOW));
			return;
		}

		String problem = problem();
		action.active = problem == null;

		if (problem != null) {
			status.setMessage(Chat.text(problem, Chat.RED));
		} else {
			MarkPlan plan = MarkLineMod.plan();
			status.setMessage(Chat.text("พร้อม: " + plan.lineCount + " เส้น ใช้ไม่เกิน " + plan.blockCount() + " บล็อก", Chat.GREEN));
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private abstract static class Slider extends AbstractSliderButton {
		Slider(int x, int y, int width, double value) {
			super(x, y, width, 20, Component.empty(), value);
			updateMessage();
		}

		abstract String text();

		abstract void choose(double position);

		@Override
		protected void updateMessage() {
			setMessage(Component.literal(text()));
		}

		@Override
		protected void applyValue() {
			choose(value);
		}
	}
}
