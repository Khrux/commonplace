package com.khrux.commonplace.client.renderer;

import com.khrux.commonplace.Commonplace;
import com.khrux.commonplace.CommonplaceConfig;
import com.khrux.commonplace.client.ClientHandbook;
import com.khrux.commonplace.client.ClientNotebook;
import com.khrux.commonplace.client.ClientSheen;
import com.khrux.commonplace.client.atlas.AtlasTextures;
import com.khrux.commonplace.client.atlas.AtlasTileRenderer;
import com.khrux.commonplace.client.atlas.ClientAtlas;
import com.khrux.commonplace.client.gui.components.AtlasMap;
import com.khrux.commonplace.client.gui.components.EnderInk;
import com.khrux.commonplace.client.gui.components.NoteCanvas;
import com.khrux.commonplace.client.gui.screens.EnderPage;
import com.khrux.commonplace.client.gui.screens.HandbookScreen;
import com.khrux.commonplace.client.gui.screens.HandbookTab;
import com.khrux.commonplace.client.gui.screens.NotesPage;
import com.khrux.commonplace.client.gui.screens.RecipesPage;
import com.khrux.commonplace.world.entity.player.NotePage;
import com.khrux.commonplace.world.item.HandbookItem;
import com.khrux.commonplace.world.level.atlas.AtlasMarker;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;

public class HeldHandbookRenderer {
	private static final RenderType BOOK = RenderTypes.text(Commonplace.id("textures/gui/book.png"));
	private static final RenderType ATLAS_BOOK = RenderTypes.text(HandbookScreen.ATLAS_BOOK_LOCATION);
	private static final RenderType COVER = RenderTypes.text(HandbookScreen.COVER_LOCATION);
	private static final RenderType INK = RenderTypes.text(Commonplace.id("textures/gui/ink.png"));
	private static final float HELD_PIN_WIDTH = 7.0F;
	private static final float HELD_PIN_HEIGHT = 9.0F;
	private static final RenderType PIN_FILL = RenderTypes.text(Commonplace.id("textures/gui/atlas/waypoint_fill.png"));
	private static final RenderType PIN_OUTLINE = RenderTypes.text(Commonplace.id("textures/gui/atlas/waypoint_outline.png"));
	private static final RenderType ATLAS_PLAYER = RenderTypes.text(Commonplace.id("textures/gui/atlas/player.png"));
	private static final int MAP_LEFT = 14;
	private static final int MAP_TOP = 7;
	private static final int MAP_RIGHT = 281;
	private static final int MAP_BOTTOM = 173;
	private static final int HELD_SUBTILE = 4;
	private static final float BOOK_WIDTH = 295.0F;
	private static final float BOOK_HEIGHT = 180.0F;
	private static final float MAP_SIZE = 142.0F;
	private static final int LEFT_PAGE_X = 13;
	private static final int RIGHT_PAGE_X = 153;
	private static final int PAGE_Y = 7;
	private static final int PAGE_WIDTH = 128;
	private static final float SEAM = 147.0F;
	private static final float TURNING_PAGE_WIDTH = 141.0F;
	private static final float TURNING_PAGE_TOP = 6.0F;
	private static final float TURNING_PAGE_BOTTOM = 174.0F;
	private static final long TURN_MILLIS = 350L;
	private static final int DIMMED_TILE_COLOR = 0x50FFFFFF;
	private static final int SHIMMER_COLUMNS = 8;
	private static final int SHIMMER_ROWS = 6;
	private static long turnStart = -TURN_MILLIS;
	private static int turnDirection;
	private static HandbookTab previousTab = HandbookTab.RECIPES;

	public static void turnPage(final HandbookTab from, final int direction) {
		long elapsed = Util.getMillis() - turnStart;
		previousTab = elapsed < TURN_MILLIS ? previousTab : from;
		turnStart = Util.getMillis();
		turnDirection = direction;
	}

	public static void render(final PoseStack poseStack, final SubmitNodeCollector submitNodeCollector, final int lightCoords) {
		poseStack.rotateDegrees(Axis.YP, 180.0F);
		poseStack.rotateDegrees(Axis.ZP, 180.0F);
		poseStack.scale(0.38F, 0.38F, 0.38F);
		poseStack.translate(-0.5F, -0.5F, 0.0F);
		poseStack.scale(0.0078125F, 0.0078125F, 0.0078125F);
		float scale = MAP_SIZE / BOOK_WIDTH;
		poseStack.translate(-7.0F, 64.0F - BOOK_HEIGHT * scale / 2.0F, 0.0F);
		poseStack.scale(scale, scale, 1.0F);
		HandbookTab current = HandbookScreen.getLastTab();
		renderBook(poseStack, submitNodeCollector, current == HandbookTab.ATLAS ? ATLAS_BOOK : BOOK, lightCoords, -1);
		poseStack.translate(0.0F, 0.0F, -0.005F);
		renderBook(poseStack, submitNodeCollector.order(1), COVER, lightCoords, HandbookItem.getColor(Minecraft.getInstance().player));
		poseStack.translate(0.0F, 0.0F, -0.02F);
		long elapsed = Util.getMillis() - turnStart;
		if (elapsed >= TURN_MILLIS || previousTab == current) {
			renderSide(poseStack, submitNodeCollector, 2, lightCoords, current, true);
			renderSide(poseStack, submitNodeCollector, 2, lightCoords, current, false);
			return;
		}

		boolean forward = turnDirection > 0;
		renderSide(poseStack, submitNodeCollector, 2, lightCoords, forward ? previousTab : current, true);
		renderSide(poseStack, submitNodeCollector, 2, lightCoords, forward ? current : previousTab, false);
		float progress = Mth.sin(elapsed / (float)TURN_MILLIS * Mth.HALF_PI);
		float angle = (forward ? progress : 1.0F - progress) * Mth.PI;
		boolean front = angle < Mth.HALF_PI;
		poseStack.pushPose();
		poseStack.scale(1.0F, 1.0F, scale);
		poseStack.translate(SEAM, 0.0F, 0.0F);
		poseStack.rotateDegrees(Axis.YP, angle * Mth.RAD_TO_DEG);
		if (!front) {
			poseStack.scale(-1.0F, 1.0F, 1.0F);
		}

		poseStack.translate(-SEAM, 0.0F, 0.0F);
		int shade = (int)(255.0F - Mth.sin(angle) * 60.0F);
		renderTurningPage(poseStack, submitNodeCollector.order(5), lightCoords, front, ARGB.color(255, shade, shade, shade));
		poseStack.translate(0.0F, 0.0F, front ? -0.02F : 0.02F);
		renderSide(poseStack, submitNodeCollector, 6, lightCoords, front ? (forward ? previousTab : current) : (forward ? current : previousTab), !front);
		poseStack.popPose();
	}

	private static void renderBook(final PoseStack poseStack, final OrderedSubmitNodeCollector submitNodeCollector, final RenderType renderType, final int lightCoords, final int color) {
		submitNodeCollector.submitCustomGeometry(poseStack, renderType, (pose, buffer) -> {
			float u0 = HandbookScreen.COVER_LEFT / (float)HandbookScreen.WIDTH;
			float v0 = HandbookScreen.COVER_TOP / (float)HandbookScreen.HEIGHT;
			float u1 = (HandbookScreen.COVER_LEFT + BOOK_WIDTH) / HandbookScreen.WIDTH;
			float v1 = (HandbookScreen.COVER_TOP + BOOK_HEIGHT) / HandbookScreen.HEIGHT;
			buffer.addVertex(pose, 0.0F, BOOK_HEIGHT, 0.0F).setColor(color).setUv(u0, v1).setLight(lightCoords);
			buffer.addVertex(pose, BOOK_WIDTH, BOOK_HEIGHT, 0.0F).setColor(color).setUv(u1, v1).setLight(lightCoords);
			buffer.addVertex(pose, BOOK_WIDTH, 0.0F, 0.0F).setColor(color).setUv(u1, v0).setLight(lightCoords);
			buffer.addVertex(pose, 0.0F, 0.0F, 0.0F).setColor(color).setUv(u0, v0).setLight(lightCoords);
		});
	}

	private static void renderTurningPage(final PoseStack poseStack, final OrderedSubmitNodeCollector submitNodeCollector, final int lightCoords, final boolean front, final int color) {
		float x0 = front ? SEAM : SEAM - TURNING_PAGE_WIDTH;
		float x1 = front ? SEAM + TURNING_PAGE_WIDTH : SEAM;
		float u0 = (HandbookScreen.COVER_LEFT + x0) / HandbookScreen.WIDTH;
		float u1 = (HandbookScreen.COVER_LEFT + x1) / HandbookScreen.WIDTH;
		float v0 = (HandbookScreen.COVER_TOP + TURNING_PAGE_TOP) / HandbookScreen.HEIGHT;
		float v1 = (HandbookScreen.COVER_TOP + TURNING_PAGE_BOTTOM) / HandbookScreen.HEIGHT;
		submitNodeCollector.submitCustomGeometry(poseStack, BOOK, (pose, buffer) -> {
			buffer.addVertex(pose, x0, TURNING_PAGE_BOTTOM, 0.0F).setColor(color).setUv(u0, v1).setLight(lightCoords);
			buffer.addVertex(pose, x1, TURNING_PAGE_BOTTOM, 0.0F).setColor(color).setUv(u1, v1).setLight(lightCoords);
			buffer.addVertex(pose, x1, TURNING_PAGE_TOP, 0.0F).setColor(color).setUv(u1, v0).setLight(lightCoords);
			buffer.addVertex(pose, x0, TURNING_PAGE_TOP, 0.0F).setColor(color).setUv(u0, v0).setLight(lightCoords);
			buffer.addVertex(pose, x0, TURNING_PAGE_TOP, 0.0F).setColor(color).setUv(u0, v0).setLight(lightCoords);
			buffer.addVertex(pose, x1, TURNING_PAGE_TOP, 0.0F).setColor(color).setUv(u1, v0).setLight(lightCoords);
			buffer.addVertex(pose, x1, TURNING_PAGE_BOTTOM, 0.0F).setColor(color).setUv(u1, v1).setLight(lightCoords);
			buffer.addVertex(pose, x0, TURNING_PAGE_BOTTOM, 0.0F).setColor(color).setUv(u0, v1).setLight(lightCoords);
		});
	}

	private static void renderSide(
		final PoseStack poseStack, final SubmitNodeCollector collector, final int order, final int lightCoords, final HandbookTab tab, final boolean left
	) {
		OrderedSubmitNodeCollector submitNodeCollector = collector.order(order);
		switch (tab) {
			case ATLAS -> renderAtlas(poseStack, submitNodeCollector, lightCoords, left ? MAP_LEFT : SEAM, left ? SEAM : MAP_RIGHT);
			case NOTES -> {
				int page = NotesPage.getSpread() * 2 + (left ? 0 : 1);
				renderNotePage(poseStack, submitNodeCollector, lightCoords, ClientHandbook.get().notebook().get(NotesPage.getBook(), page), left ? LEFT_PAGE_X : RIGHT_PAGE_X);
			}
			case ENDER, RECIPES, FIELD_GUIDE -> {
				Identifier snapshot = PageSnapshot.get(tab);
				Identifier teal = PageSnapshot.getEnderTeal();
				if (snapshot != null) {
					renderSnapshot(poseStack, submitNodeCollector, lightCoords, snapshot, left);
					if (tab == HandbookTab.ENDER && teal != null && CommonplaceConfig.get().enderPageMotion) {
						poseStack.pushPose();
						poseStack.translate(0.0F, 0.0F, -0.002F);
						renderShimmer(poseStack, collector.order(order + 1), lightCoords, teal, left);
						poseStack.translate(0.0F, 0.0F, -0.002F);
						renderStars(poseStack, collector.order(order + 2), lightCoords, left);
						poseStack.popPose();
					}
				} else if (left) {
					renderHeading(poseStack, submitNodeCollector, lightCoords, tab.getName(), LEFT_PAGE_X);
				}
			}
		}
	}

	private static void renderSnapshot(final PoseStack poseStack, final OrderedSubmitNodeCollector submitNodeCollector, final int lightCoords, final Identifier snapshot, final boolean left) {
		float pageLeft = PageSnapshot.LEFT - HandbookScreen.COVER_LEFT;
		float pageTop = PageSnapshot.TOP - HandbookScreen.COVER_TOP;
		float half = (SEAM - pageLeft) / PageSnapshot.WIDTH;
		float x0 = left ? pageLeft : SEAM;
		float x1 = left ? SEAM : pageLeft + PageSnapshot.WIDTH;
		float u0 = left ? 0.0F : half;
		float u1 = left ? half : 1.0F;
		float y0 = pageTop;
		float y1 = pageTop + PageSnapshot.HEIGHT;
		submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.text(snapshot), (pose, buffer) -> {
			buffer.addVertex(pose, x0, y1, 0.0F).setColor(-1).setUv(u0, 1.0F).setLight(lightCoords);
			buffer.addVertex(pose, x1, y1, 0.0F).setColor(-1).setUv(u1, 1.0F).setLight(lightCoords);
			buffer.addVertex(pose, x1, y0, 0.0F).setColor(-1).setUv(u1, 0.0F).setLight(lightCoords);
			buffer.addVertex(pose, x0, y0, 0.0F).setColor(-1).setUv(u0, 0.0F).setLight(lightCoords);
		});
	}

	private static void renderShimmer(final PoseStack poseStack, final OrderedSubmitNodeCollector submitNodeCollector, final int lightCoords, final Identifier teal, final boolean left) {
		float pageLeft = PageSnapshot.LEFT - HandbookScreen.COVER_LEFT;
		float pageTop = PageSnapshot.TOP - HandbookScreen.COVER_TOP;
		float x0 = left ? pageLeft : SEAM;
		float x1 = left ? SEAM : pageLeft + PageSnapshot.WIDTH;
		float y0 = pageTop;
		float y1 = pageTop + PageSnapshot.HEIGHT;
		submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.text(teal), (pose, buffer) -> {
			for (int row = 0; row < SHIMMER_ROWS; row++) {
				float top = Mth.lerp((float)row / SHIMMER_ROWS, y0, y1);
				float bottom = Mth.lerp((float)(row + 1) / SHIMMER_ROWS, y0, y1);
				for (int column = 0; column < SHIMMER_COLUMNS; column++) {
					float columnLeft = Mth.lerp((float)column / SHIMMER_COLUMNS, x0, x1);
					float columnRight = Mth.lerp((float)(column + 1) / SHIMMER_COLUMNS, x0, x1);
					shimmerVertex(buffer, pose, columnLeft, bottom, lightCoords);
					shimmerVertex(buffer, pose, columnRight, bottom, lightCoords);
					shimmerVertex(buffer, pose, columnRight, top, lightCoords);
					shimmerVertex(buffer, pose, columnLeft, top, lightCoords);
				}
			}
		});
	}

	private static void shimmerVertex(final VertexConsumer buffer, final PoseStack.Pose pose, final float x, final float y, final int lightCoords) {
		float u = (x - (PageSnapshot.LEFT - HandbookScreen.COVER_LEFT)) / PageSnapshot.WIDTH;
		float v = (y - (PageSnapshot.TOP - HandbookScreen.COVER_TOP)) / PageSnapshot.HEIGHT;
		float teal = EnderInk.getTeal(x + HandbookScreen.COVER_LEFT, y + HandbookScreen.COVER_TOP);
		buffer.addVertex(pose, x, y, 0.0F).setColor(ARGB.white(teal)).setUv(u, v).setLight(lightCoords);
	}

	private static void renderStars(final PoseStack poseStack, final OrderedSubmitNodeCollector submitNodeCollector, final int lightCoords, final boolean left) {
		float starsLeft = EnderPage.STARS_X - HandbookScreen.COVER_LEFT;
		float starsTop = EnderPage.STARS_Y - HandbookScreen.COVER_TOP;
		submitNodeCollector.submitCustomGeometry(
			poseStack,
			INK,
			(pose, buffer) -> EnderInk.forEachStar(EnderPage.STARS_WIDTH, EnderPage.STARS_HEIGHT, HandbookScreen.SEAM_X - EnderPage.STARS_X, (x, y, color, faint) -> {
				float starX = starsLeft + x;
				float starY = starsTop + y;
				if (starX < SEAM != left) {
					return;
				}

				quad(buffer, pose, starX, starY, starX + 1.0F, starY + 1.0F, color, lightCoords);
				if (faint != 0) {
					quad(buffer, pose, starX - 1.0F, starY, starX, starY + 1.0F, faint, lightCoords);
					quad(buffer, pose, starX + 1.0F, starY, starX + 2.0F, starY + 1.0F, faint, lightCoords);
					quad(buffer, pose, starX, starY - 1.0F, starX + 1.0F, starY, faint, lightCoords);
					quad(buffer, pose, starX, starY + 1.0F, starX + 1.0F, starY + 2.0F, faint, lightCoords);
				}
			})
		);
	}

	private static void renderAtlas(final PoseStack poseStack, final OrderedSubmitNodeCollector submitNodeCollector, final int lightCoords, final float minX, final float maxX) {
		Player player = Minecraft.getInstance().player;
		double blocksPerUnit = 16.0 / (HELD_SUBTILE * 2);
		double leftBlock = player.getX() - (MAP_RIGHT - MAP_LEFT) / 2.0 * blocksPerUnit;
		double topBlock = player.getZ() - (MAP_BOTTOM - MAP_TOP) / 2.0 * blocksPerUnit;
		int minChunkX = Mth.floor(leftBlock / 16.0) - 1;
		int minChunkZ = Mth.floor(topBlock / 16.0) - 1;
		int maxChunkX = Mth.floor((leftBlock + (MAP_RIGHT - MAP_LEFT) * blocksPerUnit) / 16.0) + 1;
		int maxChunkZ = Mth.floor((topBlock + (MAP_BOTTOM - MAP_TOP) * blocksPerUnit) / 16.0) + 1;
		int originX = MAP_LEFT + (int)Math.round((minChunkX * 16 - leftBlock) / blocksPerUnit);
		int originY = MAP_TOP + (int)Math.round((minChunkZ * 16 - topBlock) / blocksPerUnit);
		renderAtlasTiles(poseStack, submitNodeCollector, lightCoords, minX, maxX, player, minChunkX, minChunkZ, maxChunkX, maxChunkZ, originX, originY);
		renderStructureMarkers(poseStack, submitNodeCollector, lightCoords, minX, maxX, leftBlock, topBlock, blocksPerUnit);
		renderMarkers(poseStack, submitNodeCollector, lightCoords, minX, maxX, leftBlock, topBlock, blocksPerUnit);
		float playerX = (MAP_LEFT + MAP_RIGHT) / 2.0F;
		if (playerX >= minX && playerX < maxX) {
			poseStack.pushPose();
			poseStack.translate(playerX, (MAP_TOP + MAP_BOTTOM) / 2.0F, -0.01F);
			poseStack.rotateDegrees(Axis.ZP, player.getYRot() + 180.0F);
			quad(poseStack, submitNodeCollector, ATLAS_PLAYER, -3.5F, -4.0F, 3.5F, 4.0F, lightCoords, -1);
			poseStack.popPose();
		}
	}

	private static void renderAtlasTiles(
		final PoseStack poseStack,
		final OrderedSubmitNodeCollector submitNodeCollector,
		final int lightCoords,
		final float minX,
		final float maxX,
		final Player player,
		final int minChunkX,
		final int minChunkZ,
		final int maxChunkX,
		final int maxChunkZ,
		final int originX,
		final int originY
	) {
		String dimension = player.level().dimension().identifier().toString();
		Map<Identifier, List<HeldHandbookRenderer.Quad>> subtiles = new HashMap<>();
		AtlasTileRenderer.render((texture, chunkX, chunkZ, x, y, size, u0, u1, v0, v1) -> {
			float x0 = Math.max(x, minX);
			float x1 = Math.min(x + size, maxX);
			if (x1 > x0 && x >= MAP_LEFT && y >= MAP_TOP && x + size <= MAP_RIGHT && y + size <= MAP_BOTTOM) {
				float clippedU0 = u0 + (u1 - u0) * (x0 - x) / size;
				float clippedU1 = u0 + (u1 - u0) * (x1 - x) / size;
				int sheen = ClientHandbook.get().sheen().getChunkSheen(dimension, ChunkPos.pack(chunkX, chunkZ));
				InkMasks.Mask mask = sheen == ClientSheen.NONE || sheen == ClientSheen.DIMMED ? null : InkMasks.get(texture, AtlasMap.INK_BELOW);
				Identifier drawn = mask == null ? texture : mask.location();
				int color = mask != null ? AtlasMap.getInkColor(sheen) : sheen == ClientSheen.DIMMED ? DIMMED_TILE_COLOR : -1;
				subtiles.computeIfAbsent(drawn, key -> new ArrayList<>()).add(new HeldHandbookRenderer.Quad(x0, y, x1, y + size, clippedU0, clippedU1, v0, v1, color));
			}
		}, minChunkX, minChunkZ, maxChunkX, maxChunkZ, originX, originY, HELD_SUBTILE);
		subtiles.forEach((texture, quads) -> submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.text(texture), (pose, buffer) -> {
			for (HeldHandbookRenderer.Quad quad : quads) {
				buffer.addVertex(pose, quad.x0(), quad.y1(), 0.0F).setColor(quad.color()).setUv(quad.u0(), quad.v1()).setLight(lightCoords);
				buffer.addVertex(pose, quad.x1(), quad.y1(), 0.0F).setColor(quad.color()).setUv(quad.u1(), quad.v1()).setLight(lightCoords);
				buffer.addVertex(pose, quad.x1(), quad.y0(), 0.0F).setColor(quad.color()).setUv(quad.u1(), quad.v0()).setLight(lightCoords);
				buffer.addVertex(pose, quad.x0(), quad.y0(), 0.0F).setColor(quad.color()).setUv(quad.u0(), quad.v0()).setLight(lightCoords);
			}
		}));
	}

	private static void renderStructureMarkers(
		final PoseStack poseStack,
		final OrderedSubmitNodeCollector submitNodeCollector,
		final int lightCoords,
		final float minX,
		final float maxX,
		final double leftBlock,
		final double topBlock,
		final double blocksPerUnit
	) {
		AtlasTextures textures = AtlasTextures.get(Minecraft.getInstance().getResourceManager());
		for (Long2ObjectMap.Entry<String> entry : ClientHandbook.get().atlas().getStructures().long2ObjectEntrySet()) {
			AtlasTextures.StructureMarker marker = textures.getStructureMarker(entry.getValue());
			if (marker == null) {
				continue;
			}

			ChunkPos chunk = ChunkPos.unpack(entry.getLongKey());
			float x = (float)(MAP_LEFT + (chunk.getMiddleBlockX() - leftBlock) / blocksPerUnit) + marker.offsetX() / 2.0F;
			float y = (float)(MAP_TOP + (chunk.getMiddleBlockZ() - topBlock) / blocksPerUnit) + marker.offsetY() / 2.0F;
			float width = marker.width() / 2.0F;
			float height = marker.height() / 2.0F;
			float center = x + width / 2.0F;
			if (center < minX || center >= maxX || x < MAP_LEFT || y < MAP_TOP || x + width > MAP_RIGHT || y + height > MAP_BOTTOM) {
				continue;
			}

			float u1 = (float)marker.width() / marker.textureWidth();
			float v1 = (float)marker.height() / marker.textureHeight();
			poseStack.pushPose();
			poseStack.translate(0.0F, 0.0F, -0.004F);
			submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.text(marker.texture()), (pose, buffer) -> {
				buffer.addVertex(pose, x, y + height, 0.0F).setColor(-1).setUv(0.0F, v1).setLight(lightCoords);
				buffer.addVertex(pose, x + width, y + height, 0.0F).setColor(-1).setUv(u1, v1).setLight(lightCoords);
				buffer.addVertex(pose, x + width, y, 0.0F).setColor(-1).setUv(u1, 0.0F).setLight(lightCoords);
				buffer.addVertex(pose, x, y, 0.0F).setColor(-1).setUv(0.0F, 0.0F).setLight(lightCoords);
			});
			poseStack.popPose();
		}
	}

	private static void renderMarkers(
		final PoseStack poseStack,
		final OrderedSubmitNodeCollector submitNodeCollector,
		final int lightCoords,
		final float minX,
		final float maxX,
		final double leftBlock,
		final double topBlock,
		final double blocksPerUnit
	) {
		for (AtlasMarker marker : ClientHandbook.get().atlas().getMarkers(false)) {
			if (marker.hidden()) {
				continue;
			}

			float x = (float)(MAP_LEFT + (marker.x() + 0.5 - leftBlock) / blocksPerUnit) - HELD_PIN_WIDTH / 2.0F;
			float y = (float)(MAP_TOP + (marker.z() + 0.5 - topBlock) / blocksPerUnit) - HELD_PIN_HEIGHT;
			float center = x + HELD_PIN_WIDTH / 2.0F;
			if (center >= minX && center < maxX && x >= MAP_LEFT && y >= MAP_TOP && x + HELD_PIN_WIDTH <= MAP_RIGHT && y + HELD_PIN_HEIGHT <= MAP_BOTTOM) {
				poseStack.pushPose();
				poseStack.translate(0.0F, 0.0F, -0.005F);
				quad(poseStack, submitNodeCollector, PIN_FILL, x, y, x + HELD_PIN_WIDTH, y + HELD_PIN_HEIGHT, lightCoords, ARGB.opaque(marker.color()));
				quad(poseStack, submitNodeCollector, PIN_OUTLINE, x, y, x + HELD_PIN_WIDTH, y + HELD_PIN_HEIGHT, lightCoords, -1);
				poseStack.popPose();
			}
		}
	}

	private static void quad(
		final PoseStack poseStack, final OrderedSubmitNodeCollector submitNodeCollector, final RenderType renderType, final float x0, final float y0, final float x1, final float y1, final int lightCoords,
		final int color
	) {
		submitNodeCollector.submitCustomGeometry(poseStack, renderType, (pose, buffer) -> {
			buffer.addVertex(pose, x0, y1, 0.0F).setColor(color).setUv(0.0F, 1.0F).setLight(lightCoords);
			buffer.addVertex(pose, x1, y1, 0.0F).setColor(color).setUv(1.0F, 1.0F).setLight(lightCoords);
			buffer.addVertex(pose, x1, y0, 0.0F).setColor(color).setUv(1.0F, 0.0F).setLight(lightCoords);
			buffer.addVertex(pose, x0, y0, 0.0F).setColor(color).setUv(0.0F, 0.0F).setLight(lightCoords);
		});
	}

	private static void quad(
		final VertexConsumer buffer, final PoseStack.Pose pose, final float x0, final float y0, final float x1, final float y1, final int color, final int lightCoords
	) {
		buffer.addVertex(pose, x0, y1, 0.0F).setColor(color).setUv(0.0F, 1.0F).setLight(lightCoords);
		buffer.addVertex(pose, x1, y1, 0.0F).setColor(color).setUv(1.0F, 1.0F).setLight(lightCoords);
		buffer.addVertex(pose, x1, y0, 0.0F).setColor(color).setUv(1.0F, 0.0F).setLight(lightCoords);
		buffer.addVertex(pose, x0, y0, 0.0F).setColor(color).setUv(0.0F, 0.0F).setLight(lightCoords);
	}

	private static void renderNotePage(
		final PoseStack poseStack, final OrderedSubmitNodeCollector submitNodeCollector, final int lightCoords, final NotePage notePage, final int x
	) {
		if (notePage.drawing().length > 0) {
			submitNodeCollector.submitCustomGeometry(poseStack, INK, (pose, buffer) -> {
				for (int py = 0; py < NotePage.CANVAS_HEIGHT; py++) {
					for (int px = 0; px < NotePage.CANVAS_WIDTH; px++) {
						int color = notePage.getPixel(px, py);
						if (color == 0) {
							continue;
						}

						int ink = NoteCanvas.getInkColor(color);
						float x0 = x + px * 2;
						float y0 = PAGE_Y + py * 2;
						buffer.addVertex(pose, x0, y0 + 2.0F, 0.0F).setColor(ink).setUv(0.0F, 1.0F).setLight(lightCoords);
						buffer.addVertex(pose, x0 + 2.0F, y0 + 2.0F, 0.0F).setColor(ink).setUv(1.0F, 1.0F).setLight(lightCoords);
						buffer.addVertex(pose, x0 + 2.0F, y0, 0.0F).setColor(ink).setUv(1.0F, 0.0F).setLight(lightCoords);
						buffer.addVertex(pose, x0, y0, 0.0F).setColor(ink).setUv(0.0F, 0.0F).setLight(lightCoords);
					}
				}
			});
		}

		Font font = Minecraft.getInstance().font;
		poseStack.pushPose();
		poseStack.translate(0.0F, 0.0F, -0.01F);
		int y = PAGE_Y + 4;
		for (FormattedCharSequence line : font.split(FormattedText.of(notePage.text()), PAGE_WIDTH - 8)) {
			submitNodeCollector.submitText(poseStack, x + 4, y, line, false, Font.DisplayMode.NORMAL, lightCoords, RecipesPage.INK_COLOR, 0, 0);
			y += font.lineHeight;
		}

		poseStack.popPose();
	}

	private static void renderHeading(
		final PoseStack poseStack, final OrderedSubmitNodeCollector submitNodeCollector, final int lightCoords, final Component heading, final int x
	) {
		Font font = Minecraft.getInstance().font;
		float width = font.width(heading);
		submitNodeCollector.submitText(
			poseStack, x + (PAGE_WIDTH - width) / 2.0F, PAGE_Y + 8, heading.getVisualOrderText(), false, Font.DisplayMode.NORMAL, lightCoords, RecipesPage.INK_COLOR, 0, 0
		);
	}

	private record Quad(float x0, float y0, float x1, float y1, float u0, float u1, float v0, float v1, int color) {
	}
}
