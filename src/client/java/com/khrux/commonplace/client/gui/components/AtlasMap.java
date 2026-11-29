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
import com.khrux.commonplace.network.protocol.PlaceAtlasMarkerPayload;
import com.khrux.commonplace.network.protocol.RemoveAtlasMarkerPayload;
import com.khrux.commonplace.world.level.atlas.AtlasMarker;
import com.khrux.commonplace.world.level.atlas.MapColumn;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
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
	private static final Identifier REMOVE_LOCATION = Commonplace.id("textures/gui/atlas/del_marker.png");
	private static final int MARKER_TEXTURE_SIZE = 32;
	private static final int NEAR_CLIP_SUBTILE = 8;
	private static final int MARKER_PADDING = 8;
	private static final int MARKER_SIZE = 16;
	private static final int CELL = 18;
	private static final int COLUMNS = 6;
	private static final int CARD_WIDTH = COLUMNS * CELL + 8;
	private static final int CARD_HEIGHT = 2 * CELL + 24;
	private static final int REMOVE_WIDTH = 74;
	private static final int REMOVE_HEIGHT = 22;
	private static final int CARD_FILL = 0xFFF1E2BE;
	private static final int CARD_EDGE = 0xFF8A5F38;
	private static final int HIGHLIGHT = 0x303F2A1C;
	private static final int HINT_COLOR = 0x903F2A1C;
	private static final Identifier PENCIL_LOCATION = Commonplace.id("textures/gui/atlas/colour_pencil.png");
	private static final Identifier STYLE_INK_LOCATION = Commonplace.id("textures/gui/atlas/style_ink.png");
	private static final Identifier STYLE_ANTIQUE_ATLAS_LOCATION = Commonplace.id("textures/gui/atlas/style_antique_atlas.png");
	private static final Identifier SLIDER_LOCATION = Commonplace.id("textures/gui/atlas/colour_slider.png");
	private static final Identifier STYLE_BUTTON_LOCATION = Commonplace.id("textures/gui/atlas/style_button.png");
	private static final Identifier STYLE_BUTTON_HOVERED_LOCATION = Commonplace.id("textures/gui/atlas/style_button_hovered.png");
	private static final int SPRITE_SCALE = 3;
	private static final int PENCIL_WIDTH = 18;
	private static final int PENCIL_HEIGHT = 19;
	private static final float PENCIL_TIP_X = 1.0F;
	private static final float PENCIL_TIP_Y = 18.5F;
	private static final int SLIDER_WIDTH = 40;
	private static final int SLIDER_HEIGHT = 9;
	private static final int SLIDER_MARGIN = 4;
	private static final int TRACK_INSET = 5;
	private static final int STYLE_WIDTH = 11;
	private static final int STYLE_GAP = 2;
	private static final int INK_ICON_WIDTH = 23;
	private static final int INK_ICON_HEIGHT = 20;
	private static final int ANTIQUE_ICON_WIDTH = 18;
	private static final int ANTIQUE_ICON_HEIGHT = 18;
	private static final int SEA_LEVEL = 63;
	private static int subtile = 4;
	private static @Nullable DynamicTexture raster;
	private static AtlasMap.@Nullable RasterKey rasterKey;
	private double centerX;
	private double centerRow;
	private @Nullable EditBox label;
	private @Nullable AtlasMarker removing;
	private int cardX;
	private int cardY;
	private int markerX;
	private int markerZ;
	private boolean ink;
	private boolean sliding;

	public AtlasMap(final int x, final int y, final int width, final int height) {
		super(x, y, width, height, Component.translatable("commonplace.tab.atlas"));
		Player player = Minecraft.getInstance().player;
		this.ink = usesInk();
		this.centerX = player.getX();
		this.centerRow = this.ink ? InkMap.getV(player.getZ(), player.getY()) : player.getZ();
		AtlasTextures.reload(Minecraft.getInstance().getResourceManager());
		rasterKey = null;
	}

	public static boolean usesInk() {
		return CommonplaceConfig.get().mapStyle == CommonplaceConfig.MapStyle.INK && Minecraft.getInstance().level.dimension() == Level.OVERWORLD;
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
		this.extractStructureMarkers(graphics, leftBlock, topBlock, scale);
		AtlasMarker hovered = this.extractMarkers(graphics, leftBlock, topBlock, scale, mouseX, mouseY);
		this.extractPlayer(graphics, leftBlock, topBlock, scale);
		if (this.ink) {
			this.extractSlider(graphics, mouseX, mouseY);
		}

		if (Minecraft.getInstance().level.dimension() == Level.OVERWORLD) {
			this.extractStyleButton(graphics, mouseX, mouseY);
		}

		graphics.disableScissor();
		if (this.label != null) {
			this.extractPlaceCard(graphics, mouseX, mouseY, a);
		} else if (this.removing != null) {
			this.extractRemoveCard(graphics, mouseX, mouseY);
		} else if (hovered != null) {
			graphics.setTooltipForNextFrame(Minecraft.getInstance().font, markerName(hovered), mouseX, mouseY);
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
		return this.getX() + this.width - SLIDER_WIDTH - SLIDER_MARGIN;
	}

	private int getSliderY() {
		return this.getY() + this.height - SLIDER_HEIGHT - SLIDER_MARGIN;
	}

	private boolean isOverSlider(final double mouseX, final double mouseY) {
		return this.ink && mouseX >= this.getSliderX() && mouseY >= this.getSliderY() && mouseX < this.getSliderX() + SLIDER_WIDTH && mouseY < this.getSliderY() + SLIDER_HEIGHT;
	}

	private void slide(final double mouseX) {
		float position = (float)Mth.clamp((mouseX - this.getSliderX() - TRACK_INSET) / (SLIDER_WIDTH - TRACK_INSET * 2), 0.0, 1.0);
		CommonplaceConfig.get().mapColour = Math.round(position * 30.0F) / 100.0F;
	}

	private void extractSlider(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		int x = this.getSliderX();
		int y = this.getSliderY();
		graphics.blit(
			RenderPipelines.GUI_TEXTURED, SLIDER_LOCATION, x, y, 0.0F, 0.0F, SLIDER_WIDTH, SLIDER_HEIGHT, SLIDER_WIDTH * SPRITE_SCALE, SLIDER_HEIGHT * SPRITE_SCALE, SLIDER_WIDTH * SPRITE_SCALE, SLIDER_HEIGHT * SPRITE_SCALE
		);
		float position = CommonplaceConfig.get().mapColour / CommonplaceConfig.MAX_MAP_COLOUR;
		float tipX = x + TRACK_INSET + position * (SLIDER_WIDTH - TRACK_INSET * 2);
		extractSprite(graphics, PENCIL_LOCATION, tipX - PENCIL_TIP_X / SPRITE_SCALE, y + SLIDER_HEIGHT / 2.0F - PENCIL_TIP_Y / SPRITE_SCALE, PENCIL_WIDTH, PENCIL_HEIGHT);
		if (this.sliding || this.isOverSlider(mouseX, mouseY) && this.label == null && this.removing == null) {
			graphics.setTooltipForNextFrame(Minecraft.getInstance().font, Component.translatable("commonplace.atlas.colour", Math.round(CommonplaceConfig.get().mapColour * 100.0F)), mouseX, mouseY);
		}
	}

	private static void extractSprite(final GuiGraphicsExtractor graphics, final Identifier sprite, final float x, final float y, final int width, final int height) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(Math.round(x * SPRITE_SCALE) / (float)SPRITE_SCALE, Math.round(y * SPRITE_SCALE) / (float)SPRITE_SCALE);
		graphics.pose().scale(1.0F / SPRITE_SCALE);
		graphics.blit(RenderPipelines.GUI_TEXTURED, sprite, 0, 0, 0.0F, 0.0F, width, height, width, height);
		graphics.pose().popMatrix();
	}

	private int getStyleX() {
		return this.getSliderX() - STYLE_GAP - STYLE_WIDTH;
	}

	private boolean isOverStyleButton(final double mouseX, final double mouseY) {
		return Minecraft.getInstance().level.dimension() == Level.OVERWORLD
			&& mouseX >= this.getStyleX()
			&& mouseY >= this.getSliderY()
			&& mouseX < this.getStyleX() + STYLE_WIDTH
			&& mouseY < this.getSliderY() + SLIDER_HEIGHT;
	}

	private void extractStyleButton(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		int x = this.getStyleX();
		int y = this.getSliderY();
		boolean hovered = this.isOverStyleButton(mouseX, mouseY) && this.label == null && this.removing == null;
		graphics.blit(
			RenderPipelines.GUI_TEXTURED,
			hovered ? STYLE_BUTTON_HOVERED_LOCATION : STYLE_BUTTON_LOCATION,
			x,
			y,
			0.0F,
			0.0F,
			STYLE_WIDTH,
			SLIDER_HEIGHT,
			STYLE_WIDTH * SPRITE_SCALE,
			SLIDER_HEIGHT * SPRITE_SCALE,
			STYLE_WIDTH * SPRITE_SCALE,
			SLIDER_HEIGHT * SPRITE_SCALE
		);
		int iconWidth = this.ink ? ANTIQUE_ICON_WIDTH : INK_ICON_WIDTH;
		int iconHeight = this.ink ? ANTIQUE_ICON_HEIGHT : INK_ICON_HEIGHT;
		float iconX = x + (STYLE_WIDTH - (float)iconWidth / SPRITE_SCALE) / 2.0F;
		float iconY = y + (SLIDER_HEIGHT - (float)iconHeight / SPRITE_SCALE) / 2.0F;
		extractSprite(graphics, this.ink ? STYLE_ANTIQUE_ATLAS_LOCATION : STYLE_INK_LOCATION, iconX, iconY, iconWidth, iconHeight);
		if (hovered) {
			graphics.setTooltipForNextFrame(Minecraft.getInstance().font, Component.translatable(this.ink ? "commonplace.atlas.show_antique_atlas" : "commonplace.atlas.show_ink"), mouseX, mouseY);
		}
	}

	private void switchStyle() {
		double z = this.getBlockZ(this.centerX, this.centerRow);
		CommonplaceConfig config = CommonplaceConfig.get();
		config.mapStyle = this.ink ? CommonplaceConfig.MapStyle.ANTIQUE_ATLAS : CommonplaceConfig.MapStyle.INK;
		config.save();
		this.ink = !this.ink;
		this.centerRow = this.getRow(this.centerX, z);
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

	private static Component markerName(final AtlasMarker marker) {
		return marker.label().isEmpty() ? Component.translatable("commonplace.marker." + marker.type().getSerializedName()) : Component.literal(marker.label());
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

	private @Nullable AtlasMarker extractMarkers(
		final GuiGraphicsExtractor graphics, final double leftBlock, final double topBlock, final double scale, final int mouseX, final int mouseY
	) {
		AtlasMarker hovered = null;
		for (AtlasMarker marker : ClientHandbook.get().atlas().getMarkers()) {
			int x = (int)Math.round(this.getX() + (marker.x() + 0.5 - leftBlock) / scale) - marker.type().getAnchorX();
			int y = (int)Math.round(this.getY() + (this.getRow(marker.x() + 0.5, marker.z() + 0.5) - topBlock) / scale) - marker.type().getAnchorY();
			graphics.blit(RenderPipelines.GUI_TEXTURED, marker.type().getTexture(), x, y, 0.0F, 0.0F, MARKER_TEXTURE_SIZE, MARKER_TEXTURE_SIZE, MARKER_TEXTURE_SIZE, MARKER_TEXTURE_SIZE);
			graphics.blit(RenderPipelines.GUI_TEXTURED, marker.type().getAccentTexture(), x, y, 0.0F, 0.0F, MARKER_TEXTURE_SIZE, MARKER_TEXTURE_SIZE, MARKER_TEXTURE_SIZE, MARKER_TEXTURE_SIZE, marker.type().getAccentColor());
			x += MARKER_PADDING;
			y += MARKER_PADDING;
			if (mouseX >= x && mouseY >= y && mouseX < x + MARKER_SIZE && mouseY < y + MARKER_SIZE && this.isMouseOver(mouseX, mouseY)) {
				hovered = marker;
			}
		}

		return hovered;
	}

	private static void extractIcon(final GuiGraphicsExtractor graphics, final AtlasMarker.Type type, final int x, final int y) {
		int padding = (MARKER_TEXTURE_SIZE - CELL) / 2;
		graphics.blit(RenderPipelines.GUI_TEXTURED, type.getTexture(), x, y, padding, padding, CELL, CELL, MARKER_TEXTURE_SIZE, MARKER_TEXTURE_SIZE);
		graphics.blit(RenderPipelines.GUI_TEXTURED, type.getAccentTexture(), x, y, padding, padding, CELL, CELL, MARKER_TEXTURE_SIZE, MARKER_TEXTURE_SIZE, type.getAccentColor());
	}

	private void extractCard(final GuiGraphicsExtractor graphics, final int width, final int height) {
		graphics.fill(this.cardX, this.cardY, this.cardX + width, this.cardY + height, CARD_EDGE);
		graphics.fill(this.cardX + 1, this.cardY + 1, this.cardX + width - 1, this.cardY + height - 1, CARD_FILL);
	}

	private void extractPlaceCard(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float a) {
		this.extractCard(graphics, CARD_WIDTH, CARD_HEIGHT);
		graphics.fill(this.cardX + 4, this.cardY + 16, this.cardX + CARD_WIDTH - 4, this.cardY + 17, HINT_COLOR);
		this.label.extractRenderState(graphics, mouseX, mouseY, a);
		if (this.label.getValue().isEmpty()) {
			graphics.text(Minecraft.getInstance().font, Component.translatable("commonplace.atlas.label"), this.cardX + 5, this.cardY + 5, HINT_COLOR, false);
		}

		AtlasMarker.Type[] types = AtlasMarker.Type.values();
		for (int i = 0; i < types.length; i++) {
			int x = this.cardX + 4 + i % COLUMNS * CELL;
			int y = this.cardY + 20 + i / COLUMNS * CELL;
			boolean hovered = mouseX >= x && mouseY >= y && mouseX < x + CELL && mouseY < y + CELL;
			if (hovered) {
				graphics.fill(x, y, x + CELL, y + CELL, HIGHLIGHT);
				graphics.setTooltipForNextFrame(Minecraft.getInstance().font, Component.translatable("commonplace.marker." + types[i].getSerializedName()), mouseX, mouseY);
			}

			extractIcon(graphics, types[i], x, y);
		}
	}

	private void extractRemoveCard(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		this.extractCard(graphics, REMOVE_WIDTH, REMOVE_HEIGHT);
		if (mouseX >= this.cardX && mouseY >= this.cardY && mouseX < this.cardX + REMOVE_WIDTH && mouseY < this.cardY + REMOVE_HEIGHT) {
			graphics.fill(this.cardX + 1, this.cardY + 1, this.cardX + REMOVE_WIDTH - 1, this.cardY + REMOVE_HEIGHT - 1, HIGHLIGHT);
		}

		graphics.blit(RenderPipelines.GUI_TEXTURED, REMOVE_LOCATION, this.cardX + 3, this.cardY + 3, 0.0F, 0.0F, 16, 16, 16, 16);
		graphics.text(Minecraft.getInstance().font, Component.translatable("commonplace.atlas.remove_marker"), this.cardX + 22, this.cardY + 7, RecipesPage.INK_COLOR, false);
	}

	private void openCard(final int x, final int y, final int width, final int height) {
		this.cardX = Mth.clamp(x, this.getX(), this.getX() + this.width - width);
		this.cardY = Mth.clamp(y, this.getY(), this.getY() + this.height - height);
	}

	private void closeCard() {
		this.label = null;
		this.removing = null;
	}

	private @Nullable AtlasMarker markerAt(final double mouseX, final double mouseY) {
		double scale = this.blocksPerPixel();
		double leftBlock = this.centerX - this.width / 2.0 * scale;
		double topBlock = this.centerRow - this.height / 2.0 * scale;
		for (AtlasMarker marker : ClientHandbook.get().atlas().getMarkers().reversed()) {
			double x = this.getX() + (marker.x() + 0.5 - leftBlock) / scale - marker.type().getAnchorX() + MARKER_PADDING;
			double y = this.getY() + (this.getRow(marker.x() + 0.5, marker.z() + 0.5) - topBlock) / scale - marker.type().getAnchorY() + MARKER_PADDING;
			if (mouseX >= x && mouseY >= y && mouseX < x + MARKER_SIZE && mouseY < y + MARKER_SIZE) {
				return marker;
			}
		}

		return null;
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (!this.isMouseOver(event.x(), event.y())) {
			this.closeCard();
			return false;
		}

		if (this.label != null && this.clickPlaceCard(event)) {
			return true;
		}

		if (this.label == null && this.removing == null && event.button() == InputConstants.MOUSE_BUTTON_LEFT && this.isOverStyleButton(event.x(), event.y())) {
			this.switchStyle();
			return true;
		}

		if (this.label == null && this.removing == null && event.button() == InputConstants.MOUSE_BUTTON_LEFT && this.isOverSlider(event.x(), event.y())) {
			this.sliding = true;
			this.slide(event.x());
			return true;
		}

		if (this.removing != null && event.x() >= this.cardX && event.y() >= this.cardY && event.x() < this.cardX + REMOVE_WIDTH && event.y() < this.cardY + REMOVE_HEIGHT) {
			ClientPlayNetworking.send(new RemoveAtlasMarkerPayload(this.removing.id()));
			this.closeCard();
			return true;
		}

		this.closeCard();
		if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT) {
			return super.mouseClicked(event, doubleClick);
		}

		AtlasMarker marker = this.markerAt(event.x(), event.y());
		if (marker != null) {
			this.removing = marker;
			this.openCard((int)event.x(), (int)event.y(), REMOVE_WIDTH, REMOVE_HEIGHT);
			return true;
		}

		double scale = this.blocksPerPixel();
		this.markerX = Mth.floor(this.centerX + (event.x() - this.getX() - this.width / 2.0) * scale);
		this.markerZ = Mth.floor(this.getBlockZ(this.markerX + 0.5, this.centerRow + (event.y() - this.getY() - this.height / 2.0) * scale));
		this.openCard((int)event.x(), (int)event.y(), CARD_WIDTH, CARD_HEIGHT);
		this.label = new EditBox(Minecraft.getInstance().font, this.cardX + 5, this.cardY + 5, CARD_WIDTH - 10, 10, Component.translatable("commonplace.atlas.label"));
		this.label.setMaxLength(AtlasMarker.MAX_LABEL_LENGTH);
		this.label.setBordered(false);
		this.label.setTextColor(RecipesPage.INK_COLOR);
		this.label.setTextShadow(false);
		this.label.setFocused(true);
		return true;
	}

	private boolean clickPlaceCard(final MouseButtonEvent event) {
		double x = event.x() - this.cardX - 4;
		double y = event.y() - this.cardY - 20;
		if (event.x() < this.cardX || event.y() < this.cardY || event.x() >= this.cardX + CARD_WIDTH || event.y() >= this.cardY + CARD_HEIGHT) {
			return false;
		}

		AtlasMarker.Type[] types = AtlasMarker.Type.values();
		int index = x >= 0 && y >= 0 && x < COLUMNS * CELL ? (int)(y / CELL) * COLUMNS + (int)(x / CELL) : -1;
		if (index >= 0 && index < types.length) {
			ClientPlayNetworking.send(new PlaceAtlasMarkerPayload(types[index], this.markerX, this.markerZ, this.label.getValue()));
			this.closeCard();
		}

		return true;
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (this.label != null && event.key() == InputConstants.KEY_ESCAPE) {
			this.closeCard();
			return true;
		}

		if (this.label != null && event.key() == InputConstants.KEY_RETURN) {
			ClientPlayNetworking.send(new PlaceAtlasMarkerPayload(AtlasMarker.Type.POINT, this.markerX, this.markerZ, this.label.getValue()));
			this.closeCard();
			return true;
		}

		return this.label != null && this.label.keyPressed(event);
	}

	@Override
	public boolean charTyped(final CharacterEvent event) {
		return this.label != null && this.label.charTyped(event);
	}

	private void extractPlayer(final GuiGraphicsExtractor graphics, final double leftBlock, final double topBlock, final double scale) {
		Player player = Minecraft.getInstance().player;
		float x = (float)(this.getX() + (player.getX() - leftBlock) / scale);
		float y = (float)(this.getY() + (this.getRow(player.getX(), player.getZ(), player.getY()) - topBlock) / scale);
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

		return super.mouseReleased(event);
	}

	@Override
	protected void onDrag(final MouseButtonEvent event, final double dx, final double dy) {
		if (this.sliding) {
			this.slide(event.x());
			return;
		}

		if (this.label != null || this.removing != null) {
			return;
		}

		this.centerX -= dx * this.blocksPerPixel();
		this.centerRow -= dy * this.blocksPerPixel();
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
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

	private record RasterKey(
		String dimension, int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ, int originX, int originY, int subtile, int atlasVersion, int sheenVersion, int highlighted, int guiScale
	) {
	}
}
