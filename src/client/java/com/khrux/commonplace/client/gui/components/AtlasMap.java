package com.khrux.commonplace.client.gui.components;

import com.khrux.commonplace.Commonplace;
import com.khrux.commonplace.CommonplaceConfig;
import com.khrux.commonplace.client.ClientHandbook;
import com.khrux.commonplace.client.ClientSheen;
import com.khrux.commonplace.client.atlas.AtlasTextures;
import com.khrux.commonplace.client.atlas.AtlasTileRenderer;
import com.khrux.commonplace.client.atlas.ClientAtlas;
import com.khrux.commonplace.client.atlas.InkMap;
import com.khrux.commonplace.client.atlas.InkTiles;
import com.khrux.commonplace.client.gui.screens.RecipesPage;
import com.khrux.commonplace.client.renderer.InkMasks;
import com.khrux.commonplace.network.protocol.RemoveAtlasMarkerPayload;
import com.khrux.commonplace.network.protocol.SaveAtlasMarkerPayload;
import com.khrux.commonplace.world.level.atlas.AtlasMarker;
import com.khrux.commonplace.world.level.atlas.MapColumn;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

public class AtlasMap extends AbstractWidget {
	private static final float INK_DEPTH = 0.2F;
	public static final float INK_BELOW = 0.35F;
	private static final int SUBTILE_TEXELS = 8;
	private static final int CHUNK_TEXELS = 16;
	private static final float BLEED_TEXELS = 7.0F;
	private static final float WOBBLE_TEXELS = 6.0F;
	private static final float WOBBLE_PERIOD = 9.0F;
	private static final int DIMMED_ALPHA = 112;
	private static final Identifier RASTER_LOCATION = Commonplace.id("atlas_raster");
	private static final Identifier PLAYER_LOCATION = Commonplace.id("textures/gui/atlas/player.png");
	private static final int[] ZOOM_LEVELS = {1, 2, 3, 4, 5, 6, 8, 10, 12, 16};
	private static final int NEAR_CLIP_SUBTILE = 8;
	private static final Identifier PIN_FILL_LOCATION = Commonplace.id("textures/gui/atlas/waypoint_fill.png");
	private static final Identifier PIN_OUTLINE_LOCATION = Commonplace.id("textures/gui/atlas/waypoint_outline.png");
	private static final Identifier SWATCH_FILL_LOCATION = Commonplace.id("textures/gui/atlas/swatch_fill.png");
	private static final Identifier SWATCH_OUTLINE_LOCATION = Commonplace.id("textures/gui/atlas/swatch_outline.png");
	private static final Identifier SWATCH_SELECTED_LOCATION = Commonplace.id("textures/gui/atlas/swatch_selected.png");
	private static final Identifier EYE_OPEN_LOCATION = Commonplace.id("textures/gui/atlas/eye_open.png");
	private static final Identifier EYE_CLOSED_LOCATION = Commonplace.id("textures/gui/atlas/eye_closed.png");
	private static final Identifier REMOVE_LOCATION = Commonplace.id("textures/gui/atlas/remove.png");
	private static final Identifier EDITOR_CARD_LOCATION = Commonplace.id("textures/gui/atlas/waypoint_card.png");
	private static final Identifier LIST_CARD_LOCATION = Commonplace.id("textures/gui/atlas/waypoint_list_card.png");
	private static final Identifier LIST_BUTTON_LOCATION = Commonplace.id("textures/gui/atlas/list_button.png");
	private static final Identifier LIST_BUTTON_HOVERED_LOCATION = Commonplace.id("textures/gui/atlas/list_button_hovered.png");
	private static final Identifier LIST_ICON_LOCATION = Commonplace.id("textures/gui/atlas/waypoint_list.png");
	private static final int[] WAYPOINT_COLORS = {0xB0302A, 0xC8702A, 0xC9A227, 0x4E7A2E, 0x2F7F7A, 0x2F4F8F, 0x6E3F8A, 0x2A1A10};
	private static final int PIN_WIDTH = 21;
	private static final int PIN_HEIGHT = 27;
	private static final float PIN_TIP_X = 10.5F;
	private static final float PIN_TIP_Y = 26.4F;
	private static final float PIN_MIN_SCALE = 0.65F;
	private static final float PIN_MAX_SCALE = 1.0F;
	private static final int EDITOR_WIDTH = 100;
	private static final int EDITOR_HEIGHT = 42;
	private static final int SWATCH_SIZE = 7;
	private static final int SWATCH_STEP = 11;
	private static final int SWATCH_LEFT = 7;
	private static final int SWATCH_TOP = 21;
	private static final int LIST_BUTTON_WIDTH = 12;
	private static final int LIST_WIDTH = 110;
	private static final int LIST_HEIGHT = 96;
	private static final int LIST_TOP = 21;
	private static final int LIST_ROW_HEIGHT = 10;
	private static final int LIST_ROWS = 7;
	private static final double CLICK_SLOP = 3.0;
	private static final double NETHER_SCALE = 8.0;
	private static final int HIGHLIGHT = 0x303F2A1C;
	private static final int HINT_COLOR = 0x903F2A1C;
	private static final Identifier PENCIL_LOCATION = Commonplace.id("textures/gui/atlas/colour_pencil.png");
	private static final Identifier STYLE_INK_LOCATION = Commonplace.id("textures/gui/atlas/style_ink.png");
	private static final Identifier STYLE_ANTIQUE_ATLAS_LOCATION = Commonplace.id("textures/gui/atlas/style_antique_atlas.png");
	private static final Identifier SLIDER_LOCATION = Commonplace.id("textures/gui/atlas/colour_slider.png");
	private static final int ICON_SHADOW = 0x70000000;
	private static final int SPRITE_SCALE = 3;
	private static final int PENCIL_WIDTH = 18;
	private static final int PENCIL_HEIGHT = 19;
	private static final float PENCIL_TIP_X = 1.0F;
	private static final float PENCIL_TIP_Y = 18.5F;
	private static final int SLIDER_WIDTH = 40;
	private static final int ROW_HEIGHT = 12;
	private static final int SLIDER_MARGIN = 4;
	private static final int TRACK_INSET = 5;
	private static final int STYLE_WIDTH = 16;
	private static final int ICON_SCALE = 2;
	private static final int STYLE_GAP = 2;
	private static final int INK_ICON_WIDTH = 23;
	private static final int INK_ICON_HEIGHT = 20;
	private static final int ANTIQUE_ICON_WIDTH = 18;
	private static final int ANTIQUE_ICON_HEIGHT = 18;
	private static final int SEA_LEVEL = 63;
	private static int subtile = 4;
	private static int lastColor = AtlasMarker.DEFAULT_COLOR;
	private static @Nullable DynamicTexture raster;
	private static AtlasMap.@Nullable RasterKey rasterKey;
	private double centerX;
	private double centerRow;
	private double leftBlock;
	private double topBlock;
	private AtlasMap.@Nullable Editing editing;
	private @Nullable AtlasMarker hoveredWaypoint;
	private boolean listOpen;
	private int listScroll;
	private boolean pressed;
	private double dragged;
	private int cardX;
	private int cardY;
	private boolean ink;
	private boolean sliding;

	public AtlasMap(final int x, final int y, final int width, final int height) {
		super(x, y, width, height, Component.translatable("commonplace.tab.atlas"));
		Player player = Minecraft.getInstance().player;
		this.ink = usesInk();
		this.centerTo(player);
		AtlasTextures.reload(Minecraft.getInstance().getResourceManager());
		rasterKey = null;
	}

	public static boolean usesInk() {
		return CommonplaceConfig.get().mapStyle == CommonplaceConfig.MapStyle.INK && hasInk();
	}

	private static boolean hasInk() {
		return Minecraft.getInstance().level.dimension() == Level.OVERWORLD || Minecraft.getInstance().level.dimension() == Level.NETHER;
	}

	private void centerTo(final Player player) {
		if (this.isOverworldMap()) {
			this.centerX = player.getX() * NETHER_SCALE;
			this.centerRow = this.getRow(this.centerX, player.getZ() * NETHER_SCALE);
		} else {
			this.centerX = player.getX();
			this.centerRow = this.ink ? InkMap.getV(player.getZ(), player.getY()) : player.getZ();
		}
	}

	private double blocksPerPixel() {
		return 16.0 / (subtile * 2);
	}

	@Override
	protected void extractWidgetRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float a) {
		if (this.ink) {
			this.extractInkMap(graphics, mouseX, mouseY, a);
			return;
		}

		double scale = this.blocksPerPixel();
		double leftBlock = this.centerX - this.width / 2.0 * scale;
		double topBlock = this.centerRow - this.height / 2.0 * scale;
		int minChunkX = Mth.floor(leftBlock / 16.0) - 1;
		int minChunkZ = Mth.floor(topBlock / 16.0) - 1;
		int maxChunkX = Mth.floor((leftBlock + this.width * scale) / 16.0) + 1;
		int maxChunkZ = Mth.floor((topBlock + this.height * scale) / 16.0) + 1;
		int originX = this.getX() + (int)Math.round((minChunkX * 16 - leftBlock) / scale);
		int originY = this.getY() + (int)Math.round((minChunkZ * 16 - topBlock) / scale);
		graphics.enableScissor(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height);
		String dimension = Minecraft.getInstance().level.dimension().identifier().toString();
		AtlasMap.RasterKey key = new AtlasMap.RasterKey(
			dimension, minChunkX, minChunkZ, maxChunkX, maxChunkZ, originX - this.getX(), originY - this.getY(), subtile, ClientHandbook.get().atlas().getVersion(), ClientHandbook.get().sheen().getVersion(), ClientHandbook.get().sheen().getHighlighted(), Minecraft.getInstance().getWindow().getGuiScale()
		);
		if (!key.equals(rasterKey) || raster == null) {
			this.rasterize(key);
			rasterKey = key;
		}

		graphics.blit(
			RenderPipelines.GUI_TEXTURED, RASTER_LOCATION, this.getX(), this.getY(), 0.0F, 0.0F, this.width, this.height, this.width * key.guiScale(), this.height * key.guiScale(), this.width * key.guiScale(), this.height * key.guiScale()
		);
		this.extractOverlays(graphics, leftBlock, topBlock, scale, mouseX, mouseY, a);
	}

	private void extractOverlays(final GuiGraphicsExtractor graphics, final double leftBlock, final double topBlock, final double scale, final int mouseX, final int mouseY, final float a) {
		this.leftBlock = leftBlock;
		this.topBlock = topBlock;
		if (!this.ink) {
			this.extractStructureMarkers(graphics, leftBlock, topBlock, scale);
		}

		this.extractWaypoints(graphics, mouseX, mouseY);
		this.extractPlayer(graphics, leftBlock, topBlock, scale);
		if (this.ink) {
			this.extractSlider(graphics, mouseX, mouseY);
		}

		if (hasInk()) {
			this.extractStyleButton(graphics, mouseX, mouseY);
		}

		this.extractListButton(graphics, mouseX, mouseY);
		if (this.listOpen) {
			this.extractList(graphics, mouseX, mouseY);
		}

		graphics.disableScissor();
		if (this.editing != null) {
			this.extractEditor(graphics, mouseX, mouseY, a);
		} else if (this.hoveredWaypoint != null && !this.hoveredWaypoint.label().isEmpty() && this.isIdle()) {
			graphics.setTooltipForNextFrame(Minecraft.getInstance().font, Component.literal(this.hoveredWaypoint.label()), mouseX, mouseY);
		}
	}

	private void extractInkMap(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float a) {
		double scale = this.blocksPerPixel();
		double leftBlock = this.centerX - this.width / 2.0 * scale;
		double topRow = this.centerRow - this.height / 2.0 * scale;
		int guiScale = Minecraft.getInstance().getWindow().getGuiScale();
		InkTiles tiles = ClientHandbook.get().atlas().inkTiles();
		this.rasterizeInk(tiles, leftBlock, topRow, scale, guiScale, InkTiles.getLevel(guiScale / scale));
		graphics.enableScissor(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height);
		graphics.blit(
			RenderPipelines.GUI_TEXTURED, RASTER_LOCATION, this.getX(), this.getY(), 0.0F, 0.0F, this.width, this.height, this.width * guiScale, this.height * guiScale, this.width * guiScale, this.height * guiScale
		);
		this.extractOverlays(graphics, leftBlock, topRow, scale, mouseX, mouseY, a);
	}

	private void rasterizeInk(final InkTiles tiles, final double leftBlock, final double topRow, final double scale, final int guiScale, final int level) {
		int imageWidth = this.width * guiScale;
		int imageHeight = this.height * guiScale;
		this.ensureRaster(imageWidth, imageHeight);
		double tileScale = InkTiles.getScale(level);
		double step = scale / guiScale * tileScale;
		double originX = leftBlock * tileScale + step * 0.5 - 0.5;
		double originY = topRow * tileScale + step * 0.5 - 0.5;
		int minTileX = Mth.floor(originX / InkTiles.SIZE);
		int minTileY = Mth.floor(originY / InkTiles.SIZE);
		int maxTileX = Mth.floor((originX + step * imageWidth + 1.0) / InkTiles.SIZE);
		int maxTileY = Mth.floor((originY + step * imageHeight + 1.0) / InkTiles.SIZE);
		int columns = maxTileX - minTileX + 1;
		InkTiles.Pixels[] visible = new InkTiles.Pixels[columns * (maxTileY - minTileY + 1)];
		for (int tileY = minTileY; tileY <= maxTileY; tileY++) {
			for (int tileX = minTileX; tileX <= maxTileX; tileX++) {
				visible[tileX - minTileX + (tileY - minTileY) * columns] = tiles.get(level, tileX, tileY);
			}
		}

		AtlasMap.RasterKey key = new AtlasMap.RasterKey(
			"ink", Double.hashCode(leftBlock), Double.hashCode(topRow), level, Float.floatToIntBits(CommonplaceConfig.get().mapColour), 0, 0, subtile, tiles.getVersion(), 0, 0, guiScale
		);
		if (key.equals(rasterKey)) {
			return;
		}

		rasterKey = key;
		float colour = CommonplaceConfig.get().mapColour / CommonplaceConfig.MAX_MAP_COLOUR;
		NativeImage image = raster.getPixels();
		int[] samples = new int[4];
		for (int py = 0; py < imageHeight; py++) {
			double y = originY + py * step;
			int y0 = Mth.floor(y);
			float fy = (float)(y - y0);
			for (int px = 0; px < imageWidth; px++) {
				double x = originX + px * step;
				int x0 = Mth.floor(x);
				float fx = (float)(x - x0);
				samples[0] = sample(visible, columns, minTileX, minTileY, x0, y0, colour);
				samples[1] = sample(visible, columns, minTileX, minTileY, x0 + 1, y0, colour);
				samples[2] = sample(visible, columns, minTileX, minTileY, x0, y0 + 1, colour);
				samples[3] = sample(visible, columns, minTileX, minTileY, x0 + 1, y0 + 1, colour);
				image.setPixel(px, py, bilinear(samples, fx, fy));
			}
		}

		raster.upload();
	}

	private static int sample(final InkTiles.Pixels[] visible, final int columns, final int minTileX, final int minTileY, final int x, final int y, final float colour) {
		int tileX = Math.floorDiv(x, InkTiles.SIZE);
		int tileY = Math.floorDiv(y, InkTiles.SIZE);
		int index = tileX - minTileX + (tileY - minTileY) * columns;
		if (tileX < minTileX || tileX - minTileX >= columns || index < 0 || index >= visible.length || visible[index] == null) {
			return 0;
		}

		int i = Math.floorMod(x, InkTiles.SIZE) + Math.floorMod(y, InkTiles.SIZE) * InkTiles.SIZE;
		return mixLayers(visible[index].plain()[i], visible[index].coloured()[i], colour);
	}

	private static int mixLayers(final int plain, final int coloured, final float colour) {
		float plainWeight = ARGB.alpha(plain) * (1.0F - colour);
		float colouredWeight = ARGB.alpha(coloured) * colour;
		float alpha = plainWeight + colouredWeight;
		if (alpha <= 0.0F) {
			return 0;
		}

		return ARGB.color(
			Math.round(alpha),
			Math.round((ARGB.red(plain) * plainWeight + ARGB.red(coloured) * colouredWeight) / alpha),
			Math.round((ARGB.green(plain) * plainWeight + ARGB.green(coloured) * colouredWeight) / alpha),
			Math.round((ARGB.blue(plain) * plainWeight + ARGB.blue(coloured) * colouredWeight) / alpha)
		);
	}

	private static int bilinear(final int[] samples, final float fx, final float fy) {
		float[] weights = {(1.0F - fx) * (1.0F - fy), fx * (1.0F - fy), (1.0F - fx) * fy, fx * fy};
		float alpha = 0.0F;
		float red = 0.0F;
		float green = 0.0F;
		float blue = 0.0F;
		for (int i = 0; i < 4; i++) {
			float weight = ARGB.alpha(samples[i]) * weights[i];
			alpha += weight;
			red += ARGB.red(samples[i]) * weight;
			green += ARGB.green(samples[i]) * weight;
			blue += ARGB.blue(samples[i]) * weight;
		}

		if (alpha <= 0.0F) {
			return 0;
		}

		return ARGB.color(Math.round(alpha), Math.round(red / alpha), Math.round(green / alpha), Math.round(blue / alpha));
	}

	private void ensureRaster(final int imageWidth, final int imageHeight) {
		if (raster == null || raster.getPixels().getWidth() != imageWidth || raster.getPixels().getHeight() != imageHeight) {
			if (raster != null) {
				Minecraft.getInstance().getTextureManager().release(RASTER_LOCATION);
			}

			raster = new DynamicTexture(RASTER_LOCATION::toString, imageWidth, imageHeight, true);
			Minecraft.getInstance().getTextureManager().register(RASTER_LOCATION, raster);
			rasterKey = null;
		}
	}

	private int getSliderX() {
		return this.getStyleX() - STYLE_GAP - SLIDER_WIDTH;
	}

	private int getSliderY() {
		return this.getY() + this.height - ROW_HEIGHT - SLIDER_MARGIN;
	}

	private boolean isOverSlider(final double mouseX, final double mouseY) {
		return this.ink && mouseX >= this.getSliderX() && mouseY >= this.getSliderY() && mouseX < this.getSliderX() + SLIDER_WIDTH && mouseY < this.getSliderY() + ROW_HEIGHT;
	}

	private void slide(final double mouseX) {
		float position = (float)Mth.clamp((mouseX - this.getSliderX() - TRACK_INSET) / (SLIDER_WIDTH - TRACK_INSET * 2), 0.0, 1.0);
		CommonplaceConfig.get().mapColour = Math.round(position * 30.0F) / 100.0F;
	}

	private void extractSlider(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		int x = this.getSliderX();
		int y = this.getSliderY();
		graphics.blit(
			RenderPipelines.GUI_TEXTURED, SLIDER_LOCATION, x, y, 0.0F, 0.0F, SLIDER_WIDTH, ROW_HEIGHT, SLIDER_WIDTH * SPRITE_SCALE, ROW_HEIGHT * SPRITE_SCALE, SLIDER_WIDTH * SPRITE_SCALE, ROW_HEIGHT * SPRITE_SCALE
		);
		float position = CommonplaceConfig.get().mapColour / CommonplaceConfig.MAX_MAP_COLOUR;
		float tipX = x + TRACK_INSET + position * (SLIDER_WIDTH - TRACK_INSET * 2);
		extractSprite(graphics, PENCIL_LOCATION, tipX - PENCIL_TIP_X / SPRITE_SCALE, y + ROW_HEIGHT / 2.0F - PENCIL_TIP_Y / SPRITE_SCALE, PENCIL_WIDTH, PENCIL_HEIGHT);
		if (this.sliding || this.isOverSlider(mouseX, mouseY) && this.editing == null) {
			graphics.setTooltipForNextFrame(Minecraft.getInstance().font, Component.translatable("commonplace.atlas.colour", Math.round(CommonplaceConfig.get().mapColour * 100.0F)), mouseX, mouseY);
		}
	}

	private static void extractSprite(final GuiGraphicsExtractor graphics, final Identifier sprite, final float x, final float y, final int width, final int height) {
		extractSprite(graphics, sprite, x, y, width, height, -1);
	}

	private static void extractSprite(final GuiGraphicsExtractor graphics, final Identifier sprite, final float x, final float y, final int width, final int height, final int color) {
		extractSprite(graphics, sprite, x, y, width, height, color, 1);
	}

	private static void extractSprite(
		final GuiGraphicsExtractor graphics, final Identifier sprite, final float x, final float y, final int width, final int height, final int color, final int texelSize
	) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(Math.round(x * SPRITE_SCALE) / (float)SPRITE_SCALE, Math.round(y * SPRITE_SCALE) / (float)SPRITE_SCALE);
		graphics.pose().scale((float)texelSize / SPRITE_SCALE);
		graphics.blit(RenderPipelines.GUI_TEXTURED, sprite, 0, 0, 0.0F, 0.0F, width, height, width, height, color);
		graphics.pose().popMatrix();
	}

	private int getStyleX() {
		return this.getListX() - STYLE_GAP - STYLE_WIDTH;
	}

	private boolean isOverStyleButton(final double mouseX, final double mouseY) {
		return hasInk()
			&& mouseX >= this.getStyleX()
			&& mouseY >= this.getSliderY()
			&& mouseX < this.getStyleX() + STYLE_WIDTH
			&& mouseY < this.getSliderY() + ROW_HEIGHT;
	}

	private void extractStyleButton(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		int x = this.getStyleX();
		int y = this.getSliderY();
		boolean hovered = this.isOverStyleButton(mouseX, mouseY) && this.isIdle();
		int iconWidth = this.ink ? ANTIQUE_ICON_WIDTH : INK_ICON_WIDTH;
		int iconHeight = this.ink ? ANTIQUE_ICON_HEIGHT : INK_ICON_HEIGHT;
		Identifier icon = this.ink ? STYLE_ANTIQUE_ATLAS_LOCATION : STYLE_INK_LOCATION;
		float iconX = x + (STYLE_WIDTH - (float)iconWidth * ICON_SCALE / SPRITE_SCALE) / 2.0F;
		float iconY = y + (ROW_HEIGHT - (float)iconHeight * ICON_SCALE / SPRITE_SCALE) / 2.0F - (hovered ? 1.0F / SPRITE_SCALE : 0.0F);
		float shadow = (hovered ? 3.0F : 2.0F) / SPRITE_SCALE;
		extractSprite(graphics, icon, iconX + shadow, iconY + shadow, iconWidth, iconHeight, ICON_SHADOW, ICON_SCALE);
		extractSprite(graphics, icon, iconX, iconY, iconWidth, iconHeight, -1, ICON_SCALE);
		if (hovered) {
			graphics.setTooltipForNextFrame(Minecraft.getInstance().font, Component.translatable(this.ink ? "commonplace.atlas.show_antique_atlas" : "commonplace.atlas.show_ink"), mouseX, mouseY);
		}
	}

	private void switchStyle() {
		double x = this.centerX;
		double z = this.getBlockZ(this.centerX, this.centerRow);
		boolean overworldMap = this.isOverworldMap();
		CommonplaceConfig config = CommonplaceConfig.get();
		config.mapStyle = this.ink ? CommonplaceConfig.MapStyle.ANTIQUE_ATLAS : CommonplaceConfig.MapStyle.INK;
		config.save();
		this.ink = !this.ink;
		if (overworldMap != this.isOverworldMap()) {
			double factor = overworldMap ? 1.0 / NETHER_SCALE : NETHER_SCALE;
			x *= factor;
			z *= factor;
		}

		this.closeEditor(true);
		this.centerX = x;
		this.centerRow = this.getRow(x, z);
		rasterKey = null;
	}

	private double getGroundY(final double x, final double z) {
		int column = ClientHandbook.get().atlas().getColumn(Mth.floor(x), Mth.floor(z));
		return column == MapColumn.UNKNOWN ? SEA_LEVEL : MapColumn.getTopY(column) + 1;
	}

	private double getRow(final double x, final double z, final double y) {
		return this.ink ? InkMap.getV(z, y) : z;
	}

	private double getRow(final double x, final double z) {
		return this.ink ? InkMap.getV(z, this.getGroundY(x, z)) : z;
	}

	private double getBlockZ(final double x, final double row) {
		if (!this.ink) {
			return row;
		}

		double z = InkMap.getZ(row, SEA_LEVEL);
		for (int i = 0; i < 4; i++) {
			z = InkMap.getZ(row, this.getGroundY(x, z));
		}

		return z;
	}

	private void rasterize(final AtlasMap.RasterKey key) {
		int scale = key.guiScale();
		int imageWidth = this.width * scale;
		int imageHeight = this.height * scale;
		if (raster == null || raster.getPixels().getWidth() != imageWidth || raster.getPixels().getHeight() != imageHeight) {
			if (raster != null) {
				Minecraft.getInstance().getTextureManager().release(RASTER_LOCATION);
			}

			raster = new DynamicTexture(RASTER_LOCATION::toString, imageWidth, imageHeight, true);
			Minecraft.getInstance().getTextureManager().register(RASTER_LOCATION, raster);
		}

		NativeImage image = raster.getPixels();
		image.fillRect(0, 0, imageWidth, imageHeight, 0);
		Long2IntMap sheens = new Long2IntOpenHashMap();
		for (int chunkZ = key.minChunkZ() - 1; chunkZ <= key.maxChunkZ() + 1; chunkZ++) {
			for (int chunkX = key.minChunkX() - 1; chunkX <= key.maxChunkX() + 1; chunkX++) {
				long pos = ChunkPos.pack(chunkX, chunkZ);
				sheens.put(pos, ClientHandbook.get().atlas().getTexture(chunkX, chunkZ) == null ? ClientSheen.NONE : ClientHandbook.get().sheen().getChunkSheen(key.dimension(), pos));
			}
		}

		AtlasTileRenderer.render(
			(texture, chunkX, chunkZ, x, y, size, u0, u1, v0, v1) -> {
				int localX = x - (key.originX() + (chunkX - key.minChunkX()) * size * 2) == 0 ? 0 : SUBTILE_TEXELS;
				int localZ = y - (key.originY() + (chunkZ - key.minChunkZ()) * size * 2) == 0 ? 0 : SUBTILE_TEXELS;
				this.rasterizeSubtile(image, texture, sheens, chunkX, chunkZ, localX, localZ, x * scale, y * scale, size * scale, u0, v0);
			},
			key.minChunkX(),
			key.minChunkZ(),
			key.maxChunkX(),
			key.maxChunkZ(),
			key.originX(),
			key.originY(),
			key.subtile()
		);
		raster.upload();
	}

	private void rasterizeSubtile(
		final NativeImage image,
		final Identifier texture,
		final Long2IntMap sheens,
		final int chunkX,
		final int chunkZ,
		final int localX,
		final int localZ,
		final int x,
		final int y,
		final int size,
		final float u0,
		final float v0
	) {
		InkMasks.Mask mask = InkMasks.get(texture, INK_BELOW);
		if (mask == null) {
			return;
		}

		int regionX = Math.round(u0 * mask.width());
		int regionZ = Math.round(v0 * mask.height());
		int sheen = sheens.get(ChunkPos.pack(chunkX, chunkZ));
		int[] neighbours = {
			sheens.get(ChunkPos.pack(chunkX - 1, chunkZ)),
			sheens.get(ChunkPos.pack(chunkX + 1, chunkZ)),
			sheens.get(ChunkPos.pack(chunkX, chunkZ - 1)),
			sheens.get(ChunkPos.pack(chunkX, chunkZ + 1))
		};
		boolean border = neighbours[0] != sheen || neighbours[1] != sheen || neighbours[2] != sheen || neighbours[3] != sheen;
		for (int py = Math.max(0, y); py < Math.min(image.getHeight(), y + size); py++) {
			int texelZ = (py - y) * SUBTILE_TEXELS / size;
			for (int px = Math.max(0, x); px < Math.min(image.getWidth(), x + size); px++) {
				int texelX = (px - x) * SUBTILE_TEXELS / size;
				int color = mask.original()[regionX + texelX + (regionZ + texelZ) * mask.width()];
				if (ARGB.alpha(color) == 0) {
					continue;
				}

				int shape = mask.getShape(regionX + texelX, regionZ + texelZ);
				int chosen = sheen;
				if (border) {
					float centerX = shape >= 0 ? localX + mask.centerX()[shape] - regionX + 0.5F : localX + texelX + 0.5F;
					float centerZ = shape >= 0 ? localZ + mask.centerY()[shape] - regionZ + 0.5F : localZ + texelZ + 0.5F;
					chosen = chooseSheen(sheen, neighbours, chunkX, chunkZ, centerX, centerZ);
				}

				if (chosen == ClientSheen.DIMMED) {
					color = ARGB.color(ARGB.alpha(color) * DIMMED_ALPHA / 255, color);
				} else if (chosen != ClientSheen.NONE && shape >= 0) {
					color = ARGB.color(ARGB.alpha(color), getInkColor(chosen));
				}

				image.setPixel(px, py, color);
			}
		}
	}

	private static int chooseSheen(final int sheen, final int[] neighbours, final int chunkX, final int chunkZ, final float texelX, final float texelZ) {
		int worldX = chunkX * CHUNK_TEXELS + (int)texelX;
		int worldZ = chunkZ * CHUNK_TEXELS + (int)texelZ;
		float roll = noise(worldX, worldZ);
		int chosen = sheen;
		float nearest = BLEED_TEXELS;
		for (int side = 0; side < 4; side++) {
			int neighbour = neighbours[side];
			if (neighbour == sheen) {
				continue;
			}

			float distance = side == 0 ? texelX : side == 1 ? CHUNK_TEXELS - texelX : side == 2 ? texelZ : CHUNK_TEXELS - texelZ;
			int edge = side == 0 ? chunkX * CHUNK_TEXELS : side == 1 ? (chunkX + 1) * CHUNK_TEXELS : side == 2 ? chunkZ * CHUNK_TEXELS : (chunkZ + 1) * CHUNK_TEXELS;
			float wobble = wobble(side < 2 ? worldZ : worldX, edge, side < 2) * WOBBLE_TEXELS;
			float score = distance + (side % 2 == 0 ? -wobble : wobble);
			float chance = 0.5F - score / (BLEED_TEXELS * 2.0F);
			if (distance < nearest && roll < chance) {
				chosen = neighbour;
				nearest = distance;
			}
		}

		return chosen;
	}

	public static int getInkColor(final int sheen) {
		return ARGB.srgbLerp(INK_DEPTH, sheen, 0xFF000000);
	}

	private static float noise(final int x, final int z) {
		int hash = x * 374761393 + z * 668265263;
		hash = (hash ^ hash >>> 13) * 1274126177;
		return ((hash ^ hash >>> 16) & 0xFFFFFF) / 16777216.0F;
	}

	private static float wobble(final int along, final int edge, final boolean vertical) {
		float position = along / WOBBLE_PERIOD;
		int step = Mth.floor(position);
		float blend = position - step;
		blend = blend * blend * (3.0F - 2.0F * blend);
		int salt = vertical ? edge * 31 : edge * 31 + 17;
		return Mth.lerp(blend, noise(step, salt), noise(step + 1, salt)) * 2.0F - 1.0F;
	}

	private void extractStructureMarkers(final GuiGraphicsExtractor graphics, final double leftBlock, final double topBlock, final double scale) {
		AtlasTextures textures = AtlasTextures.get(Minecraft.getInstance().getResourceManager());
		for (Long2ObjectMap.Entry<String> entry : ClientHandbook.get().atlas().getStructures().long2ObjectEntrySet()) {
			AtlasTextures.StructureMarker marker = textures.getStructureMarker(entry.getValue());
			if (marker == null || marker.nearClip() && subtile >= NEAR_CLIP_SUBTILE) {
				continue;
			}

			ChunkPos chunk = ChunkPos.unpack(entry.getLongKey());
			int x = (int)Math.round(this.getX() + (chunk.getMiddleBlockX() - leftBlock) / scale) + marker.offsetX();
			int y = (int)Math.round(this.getY() + (this.getRow(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ()) - topBlock) / scale) + marker.offsetY();
			graphics.blit(RenderPipelines.GUI_TEXTURED, marker.texture(), x, y, 0.0F, 0.0F, marker.width(), marker.height(), marker.textureWidth(), marker.textureHeight());
		}
	}

	private boolean isOverworldMap() {
		return this.ink && Minecraft.getInstance().level.dimension() == Level.NETHER;
	}

	private List<AtlasMarker> getWaypoints() {
		return ClientHandbook.get().atlas().getMarkers(this.isOverworldMap());
	}

	private static float getPinScale() {
		int level = 0;
		while (level < ZOOM_LEVELS.length - 1 && ZOOM_LEVELS[level] < subtile) {
			level++;
		}

		return PIN_MIN_SCALE + (PIN_MAX_SCALE - PIN_MIN_SCALE) * level / (ZOOM_LEVELS.length - 1);
	}

	private float getScreenX(final double x) {
		return (float)(this.getX() + (x + 0.5 - this.leftBlock) / this.blocksPerPixel());
	}

	private float getScreenY(final double x, final double z) {
		return (float)(this.getY() + (this.getRow(x + 0.5, z + 0.5) - this.topBlock) / this.blocksPerPixel());
	}

	private void extractWaypoints(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		this.hoveredWaypoint = null;
		float scale = getPinScale();
		for (AtlasMarker marker : this.getWaypoints()) {
			boolean edited = this.editing != null && this.editing.id.equals(marker.id());
			if (marker.hidden() && !edited) {
				continue;
			}

			int color = edited ? this.editing.color : marker.color();
			float x = this.getScreenX(marker.x());
			float y = this.getScreenY(marker.x(), marker.z());
			extractPin(graphics, x, y, scale, color);
			if (this.isOverPin(x, y, scale, mouseX, mouseY)) {
				this.hoveredWaypoint = marker;
			}
		}

		if (this.editing != null && this.editing.added) {
			extractPin(graphics, this.getScreenX(this.editing.x), this.getScreenY(this.editing.x, this.editing.z), scale, this.editing.color);
		}
	}

	private static void extractPin(final GuiGraphicsExtractor graphics, final float x, final float y, final float scale, final int color) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale / SPRITE_SCALE);
		graphics.pose().translate(-PIN_TIP_X, -PIN_TIP_Y);
		graphics.blit(RenderPipelines.GUI_TEXTURED, PIN_FILL_LOCATION, 0, 0, 0.0F, 0.0F, PIN_WIDTH, PIN_HEIGHT, PIN_WIDTH, PIN_HEIGHT, ARGB.opaque(color));
		graphics.blit(RenderPipelines.GUI_TEXTURED, PIN_OUTLINE_LOCATION, 0, 0, 0.0F, 0.0F, PIN_WIDTH, PIN_HEIGHT, PIN_WIDTH, PIN_HEIGHT);
		graphics.pose().popMatrix();
	}

	private boolean isOverPin(final float x, final float y, final float scale, final double mouseX, final double mouseY) {
		float width = PIN_WIDTH * scale / SPRITE_SCALE;
		float height = PIN_HEIGHT * scale / SPRITE_SCALE;
		return mouseX >= x - width / 2.0F && mouseX < x + width / 2.0F && mouseY >= y - height && mouseY < y + 1.0F && this.isMouseOver(mouseX, mouseY);
	}

	private @Nullable AtlasMarker waypointAt(final double mouseX, final double mouseY) {
		float scale = getPinScale();
		List<AtlasMarker> waypoints = this.getWaypoints();
		for (int i = waypoints.size() - 1; i >= 0; i--) {
			AtlasMarker marker = waypoints.get(i);
			if (!marker.hidden() && this.isOverPin(this.getScreenX(marker.x()), this.getScreenY(marker.x(), marker.z()), scale, mouseX, mouseY)) {
				return marker;
			}
		}

		return null;
	}

	private void edit(final AtlasMarker marker) {
		this.openEditor(new AtlasMap.Editing(marker.id(), marker.x(), marker.z(), marker.label(), marker.color(), marker.hidden(), false));
	}

	private void addWaypoint(final double mouseX, final double mouseY) {
		double scale = this.blocksPerPixel();
		int x = Mth.floor(this.centerX + (mouseX - this.getX() - this.width / 2.0) * scale);
		int z = Mth.floor(this.getBlockZ(x + 0.5, this.centerRow + (mouseY - this.getY() - this.height / 2.0) * scale));
		this.openEditor(new AtlasMap.Editing(UUID.randomUUID(), x, z, "", lastColor, false, true));
	}

	private void openEditor(final AtlasMap.Editing editing) {
		this.editing = editing;
		float x = this.getScreenX(editing.x);
		float y = this.getScreenY(editing.x, editing.z);
		this.cardX = Mth.clamp(Math.round(x) + 6, this.getX(), this.getX() + this.width - EDITOR_WIDTH);
		this.cardY = Mth.clamp(Math.round(y) - EDITOR_HEIGHT / 2, this.getY(), this.getY() + this.height - EDITOR_HEIGHT);
		EditBox name = new EditBox(Minecraft.getInstance().font, this.cardX + 7, this.cardY + 7, EDITOR_WIDTH - 14, 10, Component.translatable("commonplace.atlas.label"));
		name.setMaxLength(AtlasMarker.MAX_LABEL_LENGTH);
		name.setBordered(false);
		name.setTextColor(RecipesPage.INK_COLOR);
		name.setTextShadow(false);
		name.setValue(editing.name);
		name.setFocused(true);
		editing.box = name;
	}

	private void closeEditor(final boolean save) {
		AtlasMap.Editing editing = this.editing;
		this.editing = null;
		if (editing == null || !save) {
			return;
		}

		lastColor = editing.color;
		ClientPlayNetworking.send(new SaveAtlasMarkerPayload(editing.id, this.isOverworldMap(), editing.x, editing.z, editing.box.getValue(), editing.color, editing.hidden));
	}

	private void extractEditor(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float a) {
		AtlasMap.Editing editing = this.editing;
		extractCard(graphics, EDITOR_CARD_LOCATION, this.cardX, this.cardY, EDITOR_WIDTH, EDITOR_HEIGHT);
		graphics.fill(this.cardX + 6, this.cardY + 17, this.cardX + EDITOR_WIDTH - 6, this.cardY + 18, HINT_COLOR);
		editing.box.extractRenderState(graphics, mouseX, mouseY, a);
		if (editing.box.getValue().isEmpty()) {
			graphics.text(Minecraft.getInstance().font, Component.translatable("commonplace.atlas.label"), this.cardX + 7, this.cardY + 7, HINT_COLOR, false);
		}

		for (int i = 0; i < WAYPOINT_COLORS.length; i++) {
			int x = this.cardX + SWATCH_LEFT + i * SWATCH_STEP;
			int y = this.cardY + SWATCH_TOP;
			extractSprite(graphics, SWATCH_FILL_LOCATION, x, y, SWATCH_SIZE * SPRITE_SCALE, SWATCH_SIZE * SPRITE_SCALE, ARGB.opaque(WAYPOINT_COLORS[i]));
			extractSprite(graphics, SWATCH_OUTLINE_LOCATION, x, y, SWATCH_SIZE * SPRITE_SCALE, SWATCH_SIZE * SPRITE_SCALE, -1);
			if (WAYPOINT_COLORS[i] == editing.color) {
				extractSprite(graphics, SWATCH_SELECTED_LOCATION, x - 1, y - 1, (SWATCH_SIZE + 2) * SPRITE_SCALE, (SWATCH_SIZE + 2) * SPRITE_SCALE, -1);
			}
		}

		int iconY = this.cardY + EDITOR_HEIGHT - 11;
		extractSprite(graphics, editing.hidden ? EYE_CLOSED_LOCATION : EYE_OPEN_LOCATION, this.cardX + 7, iconY + 1, 21, 15, -1);
		graphics.text(
			Minecraft.getInstance().font, Component.translatable(editing.hidden ? "commonplace.atlas.hidden" : "commonplace.atlas.shown"), this.cardX + 17, iconY, RecipesPage.INK_COLOR, false
		);
		if (!editing.added) {
			extractSprite(graphics, REMOVE_LOCATION, this.cardX + EDITOR_WIDTH - 13, iconY, 18, 21, -1);
			if (isInside(mouseX, mouseY, this.cardX + EDITOR_WIDTH - 15, iconY - 1, 10, 10)) {
				graphics.setTooltipForNextFrame(Minecraft.getInstance().font, Component.translatable("commonplace.atlas.remove_marker"), mouseX, mouseY);
			}
		}
	}

	private boolean clickEditor(final double mouseX, final double mouseY) {
		AtlasMap.Editing editing = this.editing;
		if (!isInside(mouseX, mouseY, this.cardX, this.cardY, EDITOR_WIDTH, EDITOR_HEIGHT)) {
			return false;
		}

		for (int i = 0; i < WAYPOINT_COLORS.length; i++) {
			if (isInside(mouseX, mouseY, this.cardX + SWATCH_LEFT + i * SWATCH_STEP - 1, this.cardY + SWATCH_TOP - 1, SWATCH_SIZE + 2, SWATCH_SIZE + 2)) {
				editing.color = WAYPOINT_COLORS[i];
				return true;
			}
		}

		int iconY = this.cardY + EDITOR_HEIGHT - 11;
		if (isInside(mouseX, mouseY, this.cardX + 5, iconY - 1, 50, 10)) {
			editing.hidden = !editing.hidden;
		} else if (!editing.added && isInside(mouseX, mouseY, this.cardX + EDITOR_WIDTH - 15, iconY - 1, 10, 10)) {
			ClientPlayNetworking.send(new RemoveAtlasMarkerPayload(editing.id));
			this.closeEditor(false);
		}

		return true;
	}

	private int getListX() {
		return this.getX() + this.width - SLIDER_MARGIN - LIST_BUTTON_WIDTH;
	}

	private int getListPanelX() {
		return this.getX() + this.width - SLIDER_MARGIN - LIST_WIDTH;
	}

	private int getListPanelY() {
		return this.getSliderY() - 2 - LIST_HEIGHT;
	}

	private void extractListButton(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		int x = this.getListX();
		int y = this.getSliderY();
		boolean hovered = this.isIdle() && isInside(mouseX, mouseY, x, y, LIST_BUTTON_WIDTH, ROW_HEIGHT);
		extractCard(graphics, hovered || this.listOpen ? LIST_BUTTON_HOVERED_LOCATION : LIST_BUTTON_LOCATION, x, y, LIST_BUTTON_WIDTH, ROW_HEIGHT);
		extractSprite(graphics, LIST_ICON_LOCATION, x + 1.5F, y + 2.5F, 27, 21, -1);
		if (hovered) {
			graphics.setTooltipForNextFrame(Minecraft.getInstance().font, Component.translatable("commonplace.atlas.waypoints"), mouseX, mouseY);
		}
	}

	private void extractList(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		int x = this.getListPanelX();
		int y = this.getListPanelY();
		Font font = Minecraft.getInstance().font;
		extractCard(graphics, LIST_CARD_LOCATION, x, y, LIST_WIDTH, LIST_HEIGHT);
		graphics.text(font, Component.translatable("commonplace.atlas.waypoints"), x + 7, y + 6, RecipesPage.INK_COLOR, false);
		graphics.fill(x + 6, y + 16, x + LIST_WIDTH - 6, y + 17, HINT_COLOR);
		List<AtlasMarker> waypoints = this.getWaypoints();
		if (waypoints.isEmpty()) {
			graphics.text(font, Component.translatable("commonplace.atlas.no_waypoints"), x + 7, y + 21, HINT_COLOR, false);
			return;
		}

		this.listScroll = Mth.clamp(this.listScroll, 0, Math.max(0, waypoints.size() - LIST_ROWS));
		for (int row = 0; row < LIST_ROWS && row + this.listScroll < waypoints.size(); row++) {
			AtlasMarker marker = waypoints.get(row + this.listScroll);
			int rowY = y + LIST_TOP + row * LIST_ROW_HEIGHT;
			if (this.isIdle() && isInside(mouseX, mouseY, x + 4, rowY - 1, LIST_WIDTH - 8, LIST_ROW_HEIGHT)) {
				graphics.fill(x + 4, rowY - 1, x + LIST_WIDTH - 4, rowY + LIST_ROW_HEIGHT - 1, HIGHLIGHT);
			}

			extractSprite(graphics, SWATCH_FILL_LOCATION, x + 6, rowY, 21, 21, ARGB.opaque(marker.color()));
			extractSprite(graphics, SWATCH_OUTLINE_LOCATION, x + 6, rowY, 21, 21, -1);
			String name = marker.label().isEmpty() ? Component.translatable("commonplace.atlas.unnamed").getString() : marker.label();
			graphics.text(font, font.plainSubstrByWidth(name, LIST_WIDTH - 36), x + 16, rowY, marker.hidden() ? HINT_COLOR : RecipesPage.INK_COLOR, false);
			extractSprite(graphics, marker.hidden() ? EYE_CLOSED_LOCATION : EYE_OPEN_LOCATION, x + LIST_WIDTH - 15, rowY + 1, 21, 15, -1);
		}
	}

	private boolean clickList(final double mouseX, final double mouseY) {
		int x = this.getListPanelX();
		int y = this.getListPanelY();
		if (!isInside(mouseX, mouseY, x, y, LIST_WIDTH, LIST_HEIGHT)) {
			return false;
		}

		List<AtlasMarker> waypoints = this.getWaypoints();
		int row = Mth.floor((mouseY - y - LIST_TOP + 1) / LIST_ROW_HEIGHT);
		if (mouseY < y + LIST_TOP - 1 || row < 0 || row >= LIST_ROWS || row + this.listScroll >= waypoints.size()) {
			return true;
		}

		AtlasMarker marker = waypoints.get(row + this.listScroll);
		if (mouseX >= x + LIST_WIDTH - 18) {
			ClientPlayNetworking.send(new SaveAtlasMarkerPayload(marker.id(), this.isOverworldMap(), marker.x(), marker.z(), marker.label(), marker.color(), !marker.hidden()));
		} else {
			this.centerX = marker.x() + 0.5;
			this.centerRow = this.getRow(marker.x() + 0.5, marker.z() + 0.5);
		}

		return true;
	}

	private boolean isIdle() {
		return this.editing == null && !this.sliding;
	}

	private static boolean isInside(final double mouseX, final double mouseY, final int x, final int y, final int width, final int height) {
		return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
	}

	private static void extractCard(final GuiGraphicsExtractor graphics, final Identifier sprite, final int x, final int y, final int width, final int height) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, sprite, x, y, 0.0F, 0.0F, width, height, width * SPRITE_SCALE, height * SPRITE_SCALE, width * SPRITE_SCALE, height * SPRITE_SCALE);
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		this.pressed = false;
		if (!this.isMouseOver(event.x(), event.y())) {
			this.closeEditor(true);
			return false;
		}

		if (this.editing != null) {
			if (!this.clickEditor(event.x(), event.y())) {
				this.closeEditor(true);
			}

			return true;
		}

		boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
		if (left && this.isOverStyleButton(event.x(), event.y())) {
			this.switchStyle();
			return true;
		}

		if (left && isInside(event.x(), event.y(), this.getListX(), this.getSliderY(), LIST_BUTTON_WIDTH, ROW_HEIGHT)) {
			this.listOpen = !this.listOpen;
			return true;
		}

		if (this.listOpen && this.clickList(event.x(), event.y())) {
			return true;
		}

		if (left && this.isOverSlider(event.x(), event.y())) {
			this.sliding = true;
			this.slide(event.x());
			return true;
		}

		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			this.clickMap(event.x(), event.y());
			return true;
		}

		this.pressed = left;
		this.dragged = 0.0;
		return super.mouseClicked(event, doubleClick);
	}

	private void clickMap(final double mouseX, final double mouseY) {
		AtlasMarker marker = this.waypointAt(mouseX, mouseY);
		if (marker != null) {
			this.edit(marker);
		} else {
			this.addWaypoint(mouseX, mouseY);
		}
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (this.editing == null) {
			return false;
		}

		if (event.key() == InputConstants.KEY_ESCAPE) {
			this.closeEditor(false);
			return true;
		}

		if (event.key() == InputConstants.KEY_RETURN) {
			this.closeEditor(true);
			return true;
		}

		return this.editing.box.keyPressed(event);
	}

	@Override
	public boolean charTyped(final CharacterEvent event) {
		return this.editing != null && this.editing.box.charTyped(event);
	}

	private void extractPlayer(final GuiGraphicsExtractor graphics, final double leftBlock, final double topBlock, final double scale) {
		Player player = Minecraft.getInstance().player;
		double worldScale = this.isOverworldMap() ? NETHER_SCALE : 1.0;
		double playerX = player.getX() * worldScale;
		double playerZ = player.getZ() * worldScale;
		float x = (float)(this.getX() + (playerX - leftBlock) / scale);
		float y = (float)(this.getY() + (this.getRow(playerX, playerZ, this.isOverworldMap() ? this.getGroundY(playerX, playerZ) : player.getY()) - topBlock) / scale);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().rotate((float)Math.toRadians(player.getYRot() + 180.0F));
		graphics.blit(RenderPipelines.GUI_TEXTURED, PLAYER_LOCATION, -4, -4, 0.0F, 0.0F, 7, 8, 7, 8);
		graphics.pose().popMatrix();
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		if (this.sliding) {
			this.sliding = false;
			CommonplaceConfig.get().save();
			return true;
		}

		if (this.pressed && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			this.pressed = false;
			if (this.dragged < CLICK_SLOP) {
				this.clickMap(event.x(), event.y());
			}

			return true;
		}

		return super.mouseReleased(event);
	}

	@Override
	protected void onDrag(final MouseButtonEvent event, final double dx, final double dy) {
		if (this.sliding) {
			this.slide(event.x());
			return;
		}

		if (!this.pressed) {
			return;
		}

		this.dragged += Math.abs(dx) + Math.abs(dy);
		this.centerX -= dx * this.blocksPerPixel();
		this.centerRow -= dy * this.blocksPerPixel();
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		if (this.listOpen && isInside(x, y, this.getListPanelX(), this.getListPanelY(), LIST_WIDTH, LIST_HEIGHT)) {
			this.listScroll -= (int)Math.signum(scrollY);
			return true;
		}

		int level = 0;
		while (level < ZOOM_LEVELS.length - 1 && ZOOM_LEVELS[level] < subtile) {
			level++;
		}

		subtile = ZOOM_LEVELS[Mth.clamp(level + (scrollY > 0 ? 1 : scrollY < 0 ? -1 : 0), 0, ZOOM_LEVELS.length - 1)];
		return true;
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}

	private static class Editing {
		private final UUID id;
		private final int x;
		private final int z;
		private final String name;
		private final boolean added;
		private int color;
		private boolean hidden;
		private EditBox box;

		private Editing(final UUID id, final int x, final int z, final String name, final int color, final boolean hidden, final boolean added) {
			this.id = id;
			this.x = x;
			this.z = z;
			this.name = name;
			this.color = color;
			this.hidden = hidden;
			this.added = added;
		}
	}

	private record RasterKey(
		String dimension, int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ, int originX, int originY, int subtile, int atlasVersion, int sheenVersion, int highlighted, int guiScale
	) {
	}
}
