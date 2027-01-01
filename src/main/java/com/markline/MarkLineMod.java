package com.markline;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import java.util.Locale;

import com.autobamboo.AutoBambooClient;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Client-only: works on any server without installing anything there. */
public final class MarkLineMod implements ClientModInitializer {
	private static final long MAX_BLOCKS = 1_000_000;

	private static final BlockPos[] POINTS = new BlockPos[2];
	private static final ClientLevel[] LEVELS = new ClientLevel[2];
	private static MarkPlan.Dir direction;
	private static BuildJob.Mode mode;
	private static int blocksPerSecond = 20;
	private static double flySpeed = 0.977;
	private static BuildJob job;
	private static KeyMapping openKey;
	private static KeyMapping openBambooKey;
	private static boolean openScreen;
	private static boolean openBamboo;

	@Override
	public void onInitializeClient() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> register(dispatcher));
		ClientTickEvents.END_CLIENT_TICK.register(MarkLineMod::tick);
		openKey = key("key.markline.open", InputConstants.KEY_M);
		openBambooKey = key("key.markline.open_bamboo", InputConstants.KEY_B);
	}

	private static KeyMapping key(String name, int key) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.Type.KEYBOARD, key, KeyMapping.Category.MISC));
	}

	/** Used by the bamboo planter: both move the player, so only one may run at a time. */
	public static boolean isBuilding() {
		return job != null;
	}

	public static void openBambooPage() {
		openBamboo = true;
	}

	private static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		// Both names do the same; the messages show /light because the game has a /place command of its own.
		dispatcher.register(commands("light"));
		dispatcher.register(commands("place"));
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> commands(String name) {
		LiteralArgumentBuilder<FabricClientCommandSource> root = literal(name);
		// The chat closes after a command and would take the new screen with it, so open it on the next tick.
		root.executes(c -> {
			openScreen = true;
			return 1;
		});
		LiteralArgumentBuilder<FabricClientCommandSource> mark = literal("mark");
		mark.then(literal("1").executes(c -> setPoint(c.getSource().getPlayer(), c.getSource().getLevel(), 0)));
		mark.then(literal("2").executes(c -> setPoint(c.getSource().getPlayer(), c.getSource().getLevel(), 1)));
		root.then(mark);

		for (MarkPlan.Dir dir : MarkPlan.Dir.values()) {
			root.then(literal(dir.name().toLowerCase(Locale.ROOT)).executes(c -> setDirection(dir)));
		}

		root.then(literal("y").then(argument("y", IntegerArgumentType.integer())
				.executes(c -> start(c.getSource().getPlayer(), c.getSource().getLevel(), IntegerArgumentType.getInteger(c, "y")))));
		root.then(literal("speed").then(argument("blocks", IntegerArgumentType.integer(1, 20))
				.executes(c -> setSpeed(IntegerArgumentType.getInteger(c, "blocks")))));
		root.then(literal("walk").executes(c -> setMode(BuildJob.Mode.WALK)));
		root.then(literal("auto").executes(c -> setMode(BuildJob.Mode.AUTO)));
		root.then(literal("fly").executes(c -> setMode(BuildJob.Mode.FLY)).then(argument("speed", DoubleArgumentType.doubleArg(0.1, 2))
				.executes(c -> setFlySpeed(DoubleArgumentType.getDouble(c, "speed")))));
		root.then(literal("stop").executes(c -> stop()));
		return root;
	}

	private static int fail(String message) {
		Chat.send(message, Chat.RED);
		return 0;
	}

	static void storePoint(LocalPlayer player, ClientLevel level, int which) {
		POINTS[which] = player.blockPosition();
		LEVELS[which] = level;
	}

	private static int setPoint(LocalPlayer player, ClientLevel level, int which) {
		storePoint(player, level, which);
		BlockPos pos = POINTS[which];
		direction = null;
		Chat.send("จุด " + (which + 1) + " = " + pos.getX() + " " + pos.getY() + " " + pos.getZ(), Chat.GREEN);

		if (!ready()) {
			Chat.send("ไปอีกมุมแล้วพิมพ์ /light mark " + (which == 0 ? 2 : 1), Chat.YELLOW);
			return 1;
		}

		Chat.show(Chat.text("[Mark] เลือกทิศ:", Chat.YELLOW)
				.append(Chat.button("North", "/light north"))
				.append(Chat.button("South", "/light south"))
				.append(Chat.button("East", "/light east"))
				.append(Chat.button("West", "/light west")));
		return 1;
	}

	private static boolean ready() {
		return POINTS[0] != null && POINTS[1] != null && LEVELS[0] == LEVELS[1];
	}

	private static int setDirection(MarkPlan.Dir dir) {
		if (!ready()) {
			return fail("เลือก /light mark 1 และ /light mark 2 ในมิติเดียวกันก่อน");
		}

		if (job != null) return fail("กำลังวางอยู่ พิมพ์ /light stop ก่อน");

		direction = dir;
		mode = null;
		Chat.send("ทิศ " + dir + " แล้ว", Chat.GREEN);
		askMode();
		return 1;
	}

	private static void askMode() {
		Chat.show(Chat.text("[Mark] จะวางแบบไหน:", Chat.YELLOW)
				.append(Chat.button("บินวาง", "/light fly"))
				.append(Chat.button("เดินวาง", "/light walk"))
				.append(Chat.button("อัตโนมัติ", "/light auto")));
	}

	private static int setMode(BuildJob.Mode chosen) {
		String name = switch (chosen) {
			case FLY -> "บินวาง";
			case WALK -> "เดินวาง";
			case AUTO -> "อัตโนมัติ (เดินถึงให้เดิน ไม่ถึงให้บิน)";
		};

		if (job != null) {
			mode = chosen;
			Chat.send("เปลี่ยนเป็น " + name, Chat.GREEN);
			return 1;
		}

		if (!ready() || direction == null) {
			return fail("เลือก /light mark 1, /light mark 2 และทิศก่อน");
		}

		mode = chosen;
		int feet = POINTS[0].getY();
		Chat.send("เลือก " + name + " แล้ว ถือบล็อกที่จะวางไว้มือหลัก", Chat.GREEN);
		Chat.show(Chat.text("[Mark] วางที่ y เท่าไหร่:", Chat.YELLOW)
				.append(Chat.button("y=" + feet + " วางบนพื้น", "/light y " + feet))
				.append(Chat.button("y=" + (feet - 1) + " ระดับเดียวกับพื้น", "/light y " + (feet - 1)))
				.append(Chat.input("พิมพ์เอง", "/light y ")));
		return 1;
	}

	private static int start(LocalPlayer player, ClientLevel level, int y) {
		String problem = problem(player, level, y);

		if (problem != null) {
			if (job == null && ready() && direction != null && mode == null) askMode();
			return fail(problem);
		}

		begin(player, level, y);
		return 1;
	}

	/** Why a build cannot start right now, or null when it can. */
	static String problem(LocalPlayer player, ClientLevel level, int y) {
		if (job != null) return "กำลังวางอยู่ กดหยุดหรือพิมพ์ /light stop ก่อน";
		if (AutoBambooClient.get().isRunning()) return "กำลังปลูกไผ่อยู่ หยุดก่อน";
		if (!ready()) return "เลือกจุด 1 และจุด 2 ในมิติเดียวกันก่อน";
		if (LEVELS[0] != level) return "จุดอยู่คนละมิติ เลือกจุดใหม่";
		if (direction == null) return "เลือกทิศก่อน";
		if (mode == null) return "เลือกก่อนว่าจะบินหรือเดิน";
		if (mode == BuildJob.Mode.FLY && !BuildJob.hasWings(player)) return "บินไม่ได้ ใส่ Elytra ก่อน หรือเลือกเดินวาง";
		if (player.isSpectator()) return "ใช้ในโหมด Spectator ไม่ได้";
		if (!level.isInsideBuildHeight(new BlockPos(POINTS[0].getX(), y, POINTS[0].getZ()))) return "y=" + y + " อยู่นอกความสูงของโลก";
		if (placeable(player.getMainHandItem()) == null) return "ถือบล็อกที่จะวางไว้มือหลักก่อน";

		MarkPlan plan = plan();
		return plan.blockCount() > MAX_BLOCKS ? "พื้นที่ใหญ่เกินไป: " + plan.blockCount() + " บล็อก (สูงสุด " + MAX_BLOCKS + ")" : null;
	}

	static MarkPlan plan() {
		return new MarkPlan(POINTS[0].getX(), POINTS[0].getZ(), POINTS[1].getX(), POINTS[1].getZ(), direction);
	}

	static void begin(LocalPlayer player, ClientLevel level, int y) {
		BlockItem item = placeable(player.getMainHandItem());
		MarkPlan plan = plan();
		job = new BuildJob(level, plan, y, item);
		Chat.send("เริ่ม! " + plan.lineCount + " เส้น ยาวเส้นละ " + plan.lineLength + " ที่ y=" + y
				+ " ใช้ " + Chat.nameOf(item) + " ไม่เกิน " + plan.blockCount()
				+ " (อย่างน้อย " + (plan.blockCount() / blocksPerSecond + 1) + " วินาที)", Chat.GREEN);
		Chat.show(Chat.text("[Mark]", Chat.YELLOW).append(Chat.button("หยุด", "/light stop")));
	}

	static BlockPos point(int which) {
		return POINTS[which];
	}

	static MarkPlan.Dir direction() {
		return direction;
	}

	static void chooseDirection(MarkPlan.Dir chosen) {
		direction = chosen;
	}

	static BuildJob.Mode mode() {
		return mode;
	}

	static void chooseMode(BuildJob.Mode chosen) {
		mode = chosen;
	}

	static int placeSpeed() {
		return blocksPerSecond;
	}

	static void choosePlaceSpeed(int speed) {
		blocksPerSecond = speed;
	}

	static double flySpeed() {
		return flySpeed;
	}

	static void chooseFlySpeed(double speed) {
		flySpeed = speed;
	}

	static BuildJob job() {
		return job;
	}

	static void cancel() {
		job = null;
	}

	/** Multi-part blocks and containers cannot be laid safely one cell at a time. */
	private static BlockItem placeable(ItemStack stack) {
		if (!(stack.getItem() instanceof BlockItem item)) {
			return null;
		}

		BlockState state = item.getBlock().defaultBlockState();

		if (state.hasBlockEntity()
				|| state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
				|| state.hasProperty(BlockStateProperties.BED_PART)) {
			return null;
		}

		return item;
	}

	private static int setSpeed(int speed) {
		blocksPerSecond = speed;
		Chat.send("วาง " + speed + " บล็อก/วินาที, เดิน " + BuildJob.walkBlocksPerSecond(speed) + " บล็อก/วินาที", Chat.GREEN);
		return 1;
	}

	private static int setFlySpeed(double speed) {
		flySpeed = speed;
		Chat.send("ความเร็วบิน " + speed + " (" + Math.round(speed * 20) + " บล็อก/วินาที)", Chat.GREEN);
		return 1;
	}

	private static int stop() {
		if (job == null) return fail("ไม่มีงานที่กำลังทำอยู่");

		job = null;
		Chat.send("หยุดแล้ว", Chat.YELLOW);
		return 1;
	}

	private static void tick(Minecraft client) {
		if (client.level == null || client.player == null) {
			// Left the world: forget everything so the old level can be freed.
			POINTS[0] = POINTS[1] = null;
			LEVELS[0] = LEVELS[1] = null;
			direction = null;
			mode = null;
			job = null;
			return;
		}

		while (openKey.consumeClick()) openScreen = true;
		while (openBambooKey.consumeClick()) openBamboo = true;

		if (openScreen || openBamboo) {
			client.gui.setScreen(openBamboo ? new BambooScreen() : new LightScreen());
			openScreen = false;
			openBamboo = false;
		}

		if (job == null || client.isPaused()) return;

		if (!client.player.isAlive() || client.player.isSpectator() || client.level != job.level) {
			job = null;
			Chat.send("หยุดงาน เพราะตาย เปลี่ยนมิติ หรือเปลี่ยนโหมด", Chat.RED);
		} else if (job.tick(client, client.player, blocksPerSecond, flySpeed, mode)) {
			job = null;
		}
	}
}
