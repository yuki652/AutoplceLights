package com.markline;

import com.autobamboo.AutoBambooClient;

/** The page of the bamboo planter: everything /mark, /plant and /restock do. */
final class BambooScreen extends SoftScreen {
	private static final int RING_DOTS = 72;

	private final AutoBambooClient bamboo = AutoBambooClient.get();

	BambooScreen() {
		super(1);
	}

	@Override
	protected void init() {
		super.init();
		points(bamboo::markAt, "เล็งพื้นแล้วกด", bamboo::pressMark);

		String[] sources = {"ไม่เติม", "/home stock", "/order"};

		for (int i = 0; i < sources.length; i++) {
			int source = i;
			choice(i, sources.length, sources[i], () -> bamboo.restockChoice() == source, () -> bamboo.chooseRestock(source));
		}

		roundButton(LEFT + 74, 122, "-", () -> changeStacks(-1));
		roundButton(LEFT + 156, 122, "+", () -> changeStacks(1));

		addRenderableWidget(new Slider(x + RIGHT, y + 114, RIGHT_WIDTH, (bamboo.speed() - 1) / (AutoBambooClient.maxSpeed() - 1.0)) {
			@Override
			String title() {
				return bamboo.turnsView() ? "ความเร็ว" : "เร็ว ไม่หันกล้อง";
			}

			@Override
			String amount() {
				return String.valueOf(bamboo.speed());
			}

			@Override
			void choose(double position) {
				bamboo.chooseSpeed(1 + (int) Math.round(position * (AutoBambooClient.maxSpeed() - 1)));
			}
		});

		add(RIGHT, 152, RIGHT_WIDTH, 20, () -> "ล้างจุด", bamboo::pressClear, (p, w, hot) -> {
			p.shadow(w.getX(), w.getY(), w.getWidth(), w.getHeight(), 10);
			p.pill(w.getX(), w.getY(), w.getWidth(), w.getHeight(), Paint.WHITE);
			p.centered(w.getMessage().getString(), w.getX() + w.getWidth() / 2.0, w.getY() + 6, hot ? Paint.PURPLE : Paint.NAVY);
		});

		mainButton(() -> bamboo.isRunning() ? "หยุด" : bamboo.canResume() ? "ปลูกต่อ" : "เริ่มปลูก", bamboo::isRunning, () -> problem() == null, this::act);
	}

	@Override
	protected void paint(Paint p) {
		pointsCard(p);
		choiceBar(p);
		ring(p);

		boolean restocks = bamboo.restockChoice() != 0;
		p.text("เติมครั้งละ", x + LEFT + 2, y + 128, restocks ? Paint.NAVY : Paint.MUTED);
		p.pill(x + LEFT + 98, y + 122, 54, 20, restocks ? Paint.NAVY : 0xFFD3D0E6);
		p.centered(restocks ? bamboo.stacks() + " สแตก" : "-", x + LEFT + 125, y + 128, restocks ? Paint.WHITE : Paint.MUTED);

		String problem = problem();

		if (bamboo.isRestocking()) {
			messageCard(p, "กำลังไปเติมไผ่", true);
		} else if (bamboo.isRunning()) {
			progressCard(p, "เหลือ " + bamboo.left() + " บล็อก", bamboo.done());
		} else if (problem != null) {
			messageCard(p, problem, false);
		} else {
			messageCard(p, "พร้อม  ต้องปลูก " + bamboo.left() + " บล็อก", true);
		}
	}

	/** White dial whose ring fills up as the field is planted. */
	private void ring(Paint p) {
		double centerX = x + PAD_X;
		double centerY = y + PAD_Y;
		p.shadow(centerX - 36, centerY - 36, 72, 72, 36);
		p.circle(centerX, centerY, 36, Paint.WHITE);
		int filled = (int) Math.round(bamboo.done() * RING_DOTS);

		for (int pass = 0; pass < 2; pass++) {
			for (int i = pass == 0 ? filled : 0; i < (pass == 0 ? RING_DOTS : filled); i++) {
				double angle = Math.PI * 2 * i / RING_DOTS;
				p.circle(centerX + Math.sin(angle) * 27, centerY - Math.cos(angle) * 27, 2.5, pass == 0 ? 0xFFE2DFF2 : Paint.PURPLE);
			}
		}

		p.centered(Math.round(bamboo.done() * 100) + "%", centerX, centerY - 9, Paint.NAVY);
		p.centered("ปลูกแล้ว", centerX, centerY + 3, Paint.MUTED);
	}

	private void changeStacks(int by) {
		if (bamboo.restockChoice() != 0) {
			bamboo.addStacks(by);
		}
	}

	private String problem() {
		if (MarkLineMod.isBuilding()) return "กำลังวางบล็อกอยู่ หยุดก่อน";
		if (bamboo.markAt(0) == null) return "เล็งมุมแรก แล้วกดจุด 1";
		if (bamboo.markAt(1) == null) return "เล็งมุมตรงข้าม แล้วกดจุด 2";
		if (bamboo.left() < 0) return "พื้นที่ใหญ่หรือสูงต่างกันเกินไป เลือกจุดใหม่";
		return bamboo.left() == 0 ? "ไม่มีช่องที่ต้องปลูก" : null;
	}

	private void act() {
		if (bamboo.isRunning()) {
			bamboo.pressStop();
		} else if (problem() == null) {
			bamboo.pressStart();
			onClose();
		}
	}
}
