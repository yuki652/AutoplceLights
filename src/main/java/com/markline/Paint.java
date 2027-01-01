package com.markline;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** Smooth rounded shapes, soft shadows and text for the MarkLine screen. */
final class Paint {
	static final int PANEL = 0xFFF1EFFB;
	static final int WHITE = 0xFFFFFFFF;
	static final int NAVY = 0xFF2E3050;
	static final int NAVY_LIGHT = 0xFF3D4068;
	static final int PURPLE = 0xFFB93CFF;
	static final int PURPLE_LIGHT = 0xFFCB6BFF;
	static final int MUTED = 0xFF8E90B0;
	static final int RED = 0xFFE0335E;

	static final Style STYLE = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("markline", "ui")));
	private static final Map<String, Identifier> DISCS = new HashMap<>();

	private final GuiGraphicsExtractor graphics;
	private final Font font = Minecraft.getInstance().font;
	private final int scale = Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()));

	Paint(GuiGraphicsExtractor graphics) {
		this.graphics = graphics;
	}

	void pill(double x, double y, double w, double h, int color) {
		round(x, y, w, h, Math.min(w, h) / 2, color);
	}

	void circle(double centerX, double centerY, double radius, int color) {
		round(centerX - radius, centerY - radius, radius * 2, radius * 2, radius, color);
	}

	void round(double x, double y, double w, double h, double radius, int color) {
		int r = Math.max(1, (int) Math.round(radius * scale));
		shape(px(x), px(y), px(x + w) - px(x), px(y + h) - px(y), r, 0, color);
	}

	/** A raised look: a soft lilac shadow below the shape. */
	void shadow(double x, double y, double w, double h, double radius) {
		int blur = 5 * scale;
		int r = (int) Math.round(radius * scale) + blur;
		shape(px(x) - blur, px(y + 2) - blur, px(x + w) - px(x) + 2 * blur, px(y + h) - px(y) + 2 * blur, r, 2 * blur, 0x50423A78);
	}

	private int px(double gui) {
		return (int) Math.round(gui * scale);
	}

	/** Draws in real screen pixels, as nine pieces of a disc. */
	private void shape(int x, int y, int w, int h, int radius, int blur, int color) {
		int r = Math.min(radius, Math.min(w, h) / 2);

		if (w <= 0 || h <= 0 || r <= 0) return;

		Identifier disc = disc(r, blur);
		int size = 2 * r;
		graphics.pose().pushMatrix();
		graphics.pose().scale(1F / scale, 1F / scale);
		int right = x + w - r;
		int bottom = y + h - r;
		piece(disc, x, y, r, r, 0, 0, r, r, size, color);
		piece(disc, right, y, r, r, r, 0, r, r, size, color);
		piece(disc, x, bottom, r, r, 0, r, r, r, size, color);
		piece(disc, right, bottom, r, r, r, r, r, r, size, color);
		piece(disc, x + r, y, w - size, r, r, 0, 1, r, size, color);
		piece(disc, x + r, bottom, w - size, r, r, r, 1, r, size, color);
		piece(disc, x, y + r, r, h - size, 0, r, r, 1, size, color);
		piece(disc, right, y + r, r, h - size, r, r, r, 1, size, color);

		if (w > size && h > size) graphics.fill(x + r, y + r, right, bottom, color);

		graphics.pose().popMatrix();
	}

	private void piece(Identifier disc, int x, int y, int w, int h, int u, int v, int fromW, int fromH, int size, int color) {
		if (w > 0 && h > 0) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, disc, x, y, u, v, w, h, fromW, fromH, size, size, color);
		}
	}

	/** A white disc with a smooth edge, or one fading out over the blur distance. Made once for each size. */
	private static Identifier disc(int r, int blur) {
		return DISCS.computeIfAbsent(r + "_" + blur, key -> {
			NativeImage image = new NativeImage(2 * r, 2 * r, true);

			for (int i = 0; i < 2 * r; i++) {
				for (int j = 0; j < 2 * r; j++) {
					double inside = r - Math.hypot(i + 0.5 - r, j + 0.5 - r);
					double alpha = Math.max(0, Math.min(1, blur == 0 ? inside + 0.5 : inside / blur));

					if (blur > 0) alpha = alpha * alpha * (3 - 2 * alpha);

					image.setPixel(i, j, (int) Math.round(alpha * 255) << 24 | 0xFFFFFF);
				}
			}

			Identifier id = Identifier.fromNamespaceAndPath("markline", "disc_" + key);
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "markline disc " + key, image));
			return id;
		});
	}

	/** Small triangle pointing in a direction; dx and dy are -1, 0 or 1. */
	void arrow(double centerX, double centerY, int dx, int dy, int color) {
		graphics.pose().pushMatrix();
		graphics.pose().scale(1F / scale, 1F / scale);
		int half = Math.round(3.5F * scale);
		int cx = px(centerX);
		int cy = px(centerY);

		for (int i = 0; i < half; i++) {
			int along = i - half / 2;
			int across = half - i;

			if (dx != 0) graphics.fill(cx + dx * along, cy - across, cx + dx * along + 1, cy + across, color);
			else graphics.fill(cx - across, cy + dy * along, cx + across, cy + dy * along + 1, color);
		}

		graphics.pose().popMatrix();
	}

	void text(String text, double x, double y, int color) {
		graphics.text(font, styled(text), (int) Math.round(x), (int) Math.round(y), color, false);
	}

	void centered(String text, double centerX, double y, int color) {
		text(text, centerX - font.width(styled(text)) / 2.0, y, color);
	}

	void rightAligned(String text, double right, double y, int color) {
		text(text, right - font.width(styled(text)), y, color);
	}

	static Component styled(String text) {
		return Component.literal(raiseTones(text)).withStyle(STYLE);
	}

	/** The game does not stack Thai marks, so a tone above an upper vowel uses a raised copy from our font. */
	private static String raiseTones(String text) {
		StringBuilder out = new StringBuilder(text);

		for (int i = 1; i < out.length(); i++) {
			char mark = out.charAt(i);
			char before = out.charAt(i - 1);
			boolean upperVowel = before == '\u0E31' || before >= '\u0E34' && before <= '\u0E37';
			boolean beforeAm = i + 1 < out.length() && out.charAt(i + 1) == '\u0E33';

			if (mark >= '\u0E48' && mark <= '\u0E4C' && (upperVowel || beforeAm)) {
				out.setCharAt(i, (char) (mark - '\u0E48' + '\uF700'));
			}
		}

		return out.toString();
	}
}
