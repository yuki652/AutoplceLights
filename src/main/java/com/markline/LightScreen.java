package com.markline;

import java.util.Locale;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Everything the /light commands do, on one page. The game keeps running behind it. */
final class LightScreen extends SoftScreen {
	/** Kept while the game runs, so the height survives closing the screen to walk to the second corner. */
	private static String chosenY = "";

	private EditBox heightBox;

	LightScreen() {
		super(0);
	}

	@Override
	protected void init() {
		super.init();

		points(MarkLineMod::point, "กดเพื่อใช้จุดที่ยืน", this::usePoint);
		direction(MarkPlan.Dir.NORTH, "North", "N", 0, -1);
		direction(MarkPlan.Dir.SOUTH, "South", "S", 0, 1);
		direction(MarkPlan.Dir.EAST, "East", "E", 1, 0);
		direction(MarkPlan.Dir.WEST, "West", "W", -1, 0);

		String[] names = {"บิน", "เดิน", "อัตโนมัติ"};
		BuildJob.Mode[] modes = BuildJob.Mode.values();

		for (int i = 0; i < modes.length; i++) {
			BuildJob.Mode mode = modes[i];
			choice(i, 3, names[i], () -> MarkLineMod.mode() == mode, () -> MarkLineMod.chooseMode(mode));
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

		mainButton(() -> MarkLineMod.job() == null ? "เริ่มวาง" : "หยุด", () -> MarkLineMod.job() != null, () -> problem() == null, this::act);
	}

	@Override
	protected void paint(Paint p) {
		pointsCard(p);

		p.shadow(x + PAD_X - 38, y + PAD_Y - 38, 76, 76, 38);
		p.circle(x + PAD_X, y + PAD_Y, 38, Paint.NAVY);
		p.circle(x + PAD_X, y + PAD_Y, 12, Paint.NAVY_LIGHT);
		p.centered("ทิศ", x + PAD_X, y + PAD_Y - 4, Paint.WHITE);

		choiceBar(p);

		p.text("ความสูง", x + LEFT + 2, y + 128, Paint.NAVY);
		p.pill(x + LEFT + 66, y + 122, 42, 20, Paint.NAVY);
		status(p);
	}

	/** White card with the progress, or with what is still missing. */
	private void status(Paint p) {
		BuildJob job = MarkLineMod.job();

		if (job != null) {
			progressCard(p, "กำลังวาง " + job.placedCount() + "/" + job.blockCount(), job.placedCount() / (double) job.blockCount());
			return;
		}

		String problem = problem();

		if (problem != null) {
			messageCard(p, problem, false);
		} else {
			MarkPlan plan = MarkLineMod.plan();
			messageCard(p, "พร้อม  " + plan.lineCount + " เส้น  " + plan.blockCount() + " บล็อก", true);
		}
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

	private void direction(MarkPlan.Dir dir, String name, String letter, int dx, int dy) {
		add(PAD_X + dx * 25 - 10, PAD_Y + dy * 25 - 10, 20, 20, () -> name, () -> MarkLineMod.chooseDirection(dir), (p, w, hot) -> {
			boolean chosen = MarkLineMod.direction() == dir;
			double cx = w.getX() + 10;
			double cy = w.getY() + 10;

			if (chosen || hot) p.circle(cx, cy, 10, chosen ? Paint.PURPLE : Paint.NAVY_LIGHT);

			p.centered(letter, cx + 0.5, cy - 4, Paint.WHITE);
		});
	}
}
