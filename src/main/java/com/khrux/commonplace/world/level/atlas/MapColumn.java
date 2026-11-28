package com.khrux.commonplace.world.level.atlas;

public class MapColumn {
	public static final int UNKNOWN = 0;
	public static final int MIN_Y = -64;
	public static final int NONE = 0;
	public static final int GRASS = 1;
	public static final int SAND = 2;
	public static final int SNOW = 3;
	public static final int STONE = 4;
	public static final int WATER = 5;
	public static final int ICE = 6;
	public static final int LAVA = 7;
	public static final int LEAVES = 8;
	public static final int CROPS = 9;
	public static final int PATH = 10;
	public static final int BUILT = 11;
	public static final int DIRT = 12;
	public static final int GRAVEL = 13;

	public static int pack(final int groundY, final int extra, final int material, final int groundColor, final int canopyColor) {
		return (canopyColor & 63) << 23 | (groundColor & 63) << 17 | (groundY - MIN_Y & 511) << 8 | Math.clamp(extra, 0, 15) << 4 | material;
	}

	public static int getTopY(final int column) {
		return (column >>> 8 & 511) + MIN_Y;
	}

	public static int getWaterDepth(final int column) {
		return column >>> 4 & 15;
	}

	public static int getCanopy(final int column) {
		return getMaterial(column) == WATER ? 0 : column >>> 4 & 15;
	}

	public static int getMaterial(final int column) {
		return column & 15;
	}

	public static int getGroundColor(final int column) {
		return column >>> 17 & 63;
	}

	public static int getCanopyColor(final int column) {
		return column >>> 23 & 63;
	}
}
