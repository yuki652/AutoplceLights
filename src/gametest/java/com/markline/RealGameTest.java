package com.markline;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.Base64;

import javax.imageio.ImageIO;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.BlockPos;

public class RealGameTest implements FabricClientGameTest {
	private ClientGameTestContext context;
	private TestServerContext server;
	private int floor;

	@Override
	public void runTest(ClientGameTestContext context) {
		this.context = context;

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			server = world.getServer();
			context.waitTicks(60);
			server.runCommand("gamerule spawn_mobs false");
			floor = context.computeOnClient(c -> c.player.blockPosition().getY());
			log("floor y=" + floor + " at " + context.computeOnClient(c -> c.player.position().toString()));

			context.getInput().pressKey(InputConstants.KEY_M);
			context.waitForScreen(LightScreen.class);
			context.waitTicks(5);
			widgets();
			picture("screen-empty");

			run("walk survival stone", "survival", "stone", "North", "เดิน", 20, false, 0);
			bamboo(5);
			bamboo(12);
			run("walk survival log speed14", "survival", "oak_log", "East", "เดิน", 14, false, 0);
			run("fly creative", "creative", "stone", "South", "บิน", 20, false, 0);
			run("fly survival elytra", "survival", "stone", "North", "บิน", 20, true, 0);
			run("fly survival elytra high", "survival", "stone", "West", "บิน", 20, true, 8);
			run("auto survival elytra high", "survival", "stone", "North", "อัตโนมัติ", 20, true, 8);
		}
	}

	private void run(String name, String gamemode, String block, String direction, String mode, int speed, boolean elytra, int up) {
		try {
			context.setScreen(() -> null);
			server.runCommand("fill -5 " + floor + " -5 20 " + (floor + 15) + " 25 air");
			server.runCommand("gamemode " + gamemode + " @a");
			server.runCommand("clear @a");
			for (int i = 0; i < 4; i++) server.runCommand("item replace entity @a hotbar." + i + " with " + block + " 64");
			if (elytra) server.runCommand("item replace entity @a armor.chest with elytra");
			server.runCommand("tp @a 0.5 " + floor + " 0.5 0 0");
			context.waitTicks(20);
			open();
			click("จุด 1");
			context.setScreen(() -> null);
			server.runCommand("tp @a 10.5 " + floor + " 20.5 180 0");
			context.waitTicks(20);
			open();
			click("จุด 2");
			click(direction);
			if (name.startsWith("walk survival stone")) {
				click("บิน");
				picture("screen-long");
			}
			click(mode);
			context.runOnClient(c -> MarkLineMod.choosePlaceSpeed(speed));
			for (int i = 0; i < up; i++) click("+");
			context.waitTicks(3);
			if (name.startsWith("walk survival stone")) picture("screen-ready");
			click("เริ่มวาง");
			context.waitTicks(2);
			boolean started = context.computeOnClient(c -> MarkLineMod.job() != null);
			double yaw = 0, pitch = 0;
			int ticks = 0, turns = 0;
			double lastYaw = context.computeOnClient(c -> (double) c.player.getYRot()), lastPitch = context.computeOnClient(c -> (double) c.player.getXRot());

			while (ticks < 1500 && context.computeOnClient(c -> MarkLineMod.job() != null)) {
				context.waitTick();
				ticks++;
				double y = context.computeOnClient(c -> (double) c.player.getYRot()), p = context.computeOnClient(c -> (double) c.player.getXRot());
				if (Math.abs(y - lastYaw) > 5) turns++;
				yaw += Math.abs(y - lastYaw);
				pitch += Math.abs(p - lastPitch);
				lastYaw = y;
				lastPitch = p;
				if (ticks == 40 || ticks % 300 == 0) log(name + " t=" + ticks + " pos=" + context.computeOnClient(c -> c.player.position().toString()) + " glide=" + context.computeOnClient(c -> c.player.isFallFlying()) + " placed=" + context.computeOnClient(c -> MarkLineMod.job() == null ? -1 : MarkLineMod.job().placedCount()));
				if (ticks == 40 && name.equals("walk survival stone")) { open(); picture("screen-running"); }
			}

			context.waitTicks(20);
			int lineY = floor + up;
			boolean alongZ = direction.equals("North") || direction.equals("South");
			String result = server.computeOnServer(s -> {
				int want = 0, have = 0, extra = 0;
				StringBuilder gone = new StringBuilder();

				for (int x = -5; x <= 20; x++) for (int z = -5; z <= 25; z++) {
					boolean wanted = x >= 0 && x <= 10 && z >= 0 && z <= 20 && (alongZ ? x % 5 == 0 : z % 5 == 0);
					boolean there = !s.overworld().getBlockState(new BlockPos(x, lineY, z)).isAir();
					if (wanted) want++;
					if (wanted && there) have++;
					if (wanted && !there) gone.append(' ').append(x).append(',').append(z);
					if (!wanted && there) extra++;
				}

				return have + "/" + want + " extra=" + extra + " missing:" + gone;
			});
			log("RESULT " + name + " started=" + started + " ticks=" + ticks + " blocks=" + result + " yaw=" + Math.round(yaw) + " pitch=" + Math.round(pitch) + " turnTicks=" + turns
					+ " health=" + context.computeOnClient(c -> c.player.getHealth()));
			context.runOnClient(c -> MarkLineMod.cancel());
		} catch (Throwable t) {
			log("FAILED " + name + " " + t);
			for (int i = 0; i < Math.min(12, t.getStackTrace().length); i++) log("   " + t.getStackTrace()[i]);
			context.runOnClient(c -> MarkLineMod.cancel());
		}
	}

	private void bamboo(int speed) {
		try {
			context.setScreen(() -> null);
			server.runCommand("fill -5 " + floor + " -5 20 " + (floor + 15) + " 25 air");
			server.runCommand("clear @a");
			server.runCommand("gamemode survival @a");
			for (int i = 0; i < 4; i++) server.runCommand("item replace entity @a hotbar." + i + " with bamboo 64");
			server.runCommand("tp @a 0.5 " + floor + " 0.5 0 90");
			context.waitTicks(20);
			context.getInput().pressKey(InputConstants.KEY_B);
			context.waitForScreen(BambooScreen.class);
			context.waitTicks(3);
			if (speed == 5) picture("bamboo-empty");
			click("จุด 1");
			context.setScreen(() -> null);
			server.runCommand("tp @a 10.5 " + floor + " 8.5 0 90");
			context.waitTicks(20);
			open();
			click("ปลูกไผ่");
			context.waitForScreen(BambooScreen.class);
			click("จุด 2");
			click("ไม่เติม");
			context.runOnClient(c -> com.autobamboo.AutoBambooClient.get().chooseSpeed(speed));
			context.waitTicks(3);
			if (speed == 5) picture("bamboo-ready");
			log("bamboo to plant " + context.computeOnClient(c -> com.autobamboo.AutoBambooClient.get().left()));
			click("เริ่มปลูก");
			int ticks = 0;

			while (ticks < 2400 && context.computeOnClient(c -> com.autobamboo.AutoBambooClient.get().isRunning())) {
				context.waitTick();
				ticks++;

				if (ticks == 60 && speed == 5) {
					context.getInput().pressKey(InputConstants.KEY_B);
					context.waitForScreen(BambooScreen.class);
					context.waitTicks(2);
					picture("bamboo-running");
					log("blocked while planting: " + context.computeOnClient(c -> MarkLineMod.problem(c.player, c.level, floor)));
					context.setScreen(() -> null);
				}
			}

			context.waitTicks(20);
			log("RESULT bamboo speed " + speed + " ticks=" + ticks + " planted=" + server.computeOnServer(s -> {
				int have = 0;
				for (int x = -5; x <= 20; x++) for (int z = -5; z <= 25; z++) if (!s.overworld().getBlockState(new BlockPos(x, floor, z)).isAir()) have++;
				return have;
			}) + "/99 health=" + context.computeOnClient(c -> c.player.getHealth()));
			context.runOnClient(c -> com.autobamboo.AutoBambooClient.get().pressClear());
		} catch (Throwable e) {
			log("FAILED bamboo " + e);
			for (int i = 0; i < Math.min(12, e.getStackTrace().length); i++) log("   " + e.getStackTrace()[i]);
			context.runOnClient(c -> com.autobamboo.AutoBambooClient.get().pressClear());
		}
	}

	private void open() {
		context.getInput().pressKey(InputConstants.KEY_M);
		context.waitForScreen(LightScreen.class);
		context.waitTicks(2);
	}

	private void click(String text) {
		double[] at = context.computeOnClient(c -> {
			for (var child : c.gui.screen().children()) {
				if (child instanceof AbstractWidget w && w.getMessage().getString().startsWith(text)) {
					double scale = c.getWindow().getGuiScale();
					return new double[] {(w.getX() + w.getWidth() / 2.0) * scale, (w.getY() + w.getHeight() / 2.0) * scale};
				}
			}

			return null;
		});

		if (at == null) throw new AssertionError("no button " + text);

		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
	}

	private void widgets() {
		context.runOnClient(c -> {
			log("window " + c.getWindow().getGuiScaledWidth() + "x" + c.getWindow().getGuiScaledHeight());
			for (var child : c.gui.screen().children()) if (child instanceof AbstractWidget w) {
				log("widget " + w.getX() + "," + w.getY() + " " + w.getWidth() + "x" + w.getHeight() + " text=" + c.font.width(w.getMessage()) + " " + w.getMessage().getString());
			}
		});
	}

	private void picture(String name) {
		try {
			Path file = context.takeScreenshot(name);
			BufferedImage full = ImageIO.read(file.toFile());
			BufferedImage small = new BufferedImage(full.getWidth(), full.getHeight(), BufferedImage.TYPE_INT_RGB);
			small.getGraphics().drawImage(full.getScaledInstance(small.getWidth(), small.getHeight(), Image.SCALE_SMOOTH), 0, 0, null);
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			ImageIO.write(small, "jpg", out);
			String data = Base64.getEncoder().encodeToString(out.toByteArray());
			for (int i = 0; i < data.length(); i += 4000) System.out.println("IMG " + name + " " + i / 4000 + " " + data.substring(i, Math.min(data.length(), i + 4000)));
		} catch (Exception e) {
			log("picture failed " + e);
		}
	}

	private static void log(String text) {
		System.out.println("MLTEST " + text);
	}
}
