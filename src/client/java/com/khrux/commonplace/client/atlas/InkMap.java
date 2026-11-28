package com.khrux.commonplace.client.atlas;

import com.khrux.commonplace.world.level.atlas.MapColumn;

public class InkMap {
	private static final double PITCH = Math.toRadians(55.0);
	private static final double SIN = Math.sin(PITCH);
	private static final double COS = Math.cos(PITCH);
	private static final int SEA_LEVEL = 63;
	private static final int MARGIN_NORTH = 48;
	private static final int MARGIN_SOUTH = 160;
	private static final int SHADOW_REACH = 24;
	private static final double SUN_SOUTH = 0.3;
	private static final double SUN_RISE = 0.5;
	private static final double EDGE_DEPTH = 1.5;
	private static final double JITTER = 0.9;
	private static final int SHORE_REACH = 4;
	private static final float SATURATION = 0.1F;
	private static final float WASH = 0.35F;
	private static final int SEPIA_DARK = 0x3F2A1C;
	private static final int SEPIA_LIGHT = 0xF1E2BE;
	private static final byte TOP = 1;
	private static final byte SIDE = 2;
	private final InkMap.Survey survey;
	private final int[] palette;
	private final double left;
	private final double top;
	private final double scale;
	private final int width;
	private final int height;
	private final int minX;
	private final int minZ;
	private final int gridWidth;
	private final int gridDepth;
	private final int[] columns;
	private final byte[] shadows;
	private final byte[] shore;
	private final byte[] face;
	private final byte[] material;
	private final float[] depth;
	private final float[] sideHeight;
	private final float[] hitX;
	private final float[] hitZ;
	private final int[] columnX;
	private final int[] columnZ;

	private InkMap(final InkMap.Survey survey, final int[] palette, final double left, final double top, final double scale, final int width, final int height) {
		this.survey = survey;
		this.palette = palette;
		this.left = left;
		this.top = top;
		this.scale = scale;
		this.width = width;
		this.height = height;
		this.minX = (int)Math.floor(left) - SHADOW_REACH - 1;
		this.minZ = (int)Math.floor(top / SIN) - MARGIN_NORTH;
		this.gridWidth = (int)Math.ceil(left + width / scale) + 2 - this.minX;
		this.gridDepth = (int)Math.ceil((top + height / scale) / SIN) + MARGIN_SOUTH - this.minZ;
		this.columns = new int[this.gridWidth * this.gridDepth];
		this.shadows = new byte[this.columns.length];
		this.shore = new byte[this.columns.length];
		int pixels = width * height;
		this.face = new byte[pixels];
		this.material = new byte[pixels];
		this.depth = new float[pixels];
		this.sideHeight = new float[pixels];
		this.hitX = new float[pixels];
		this.hitZ = new float[pixels];
		this.columnX = new int[pixels];
		this.columnZ = new int[pixels];
	}

	public static void render(
		final InkMap.Survey survey, final InkMap.Ink ink, final int[] palette, final double left, final double top, final double scale, final int width, final int height, final int[] out
	) {
		InkMap map = new InkMap(survey, palette, left, top, scale, width, height);
		map.load();
		map.project();
		map.draw(ink, out);
		map.drawCrowns(ink, out);
	}

	public static double getV(final double z, final double y) {
		return z * SIN - (y - SEA_LEVEL) * COS;
	}

	private void load() {
		for (int z = 0; z < this.gridDepth; z++) {
			for (int x = 0; x < this.gridWidth; x++) {
				this.columns[x + z * this.gridWidth] = this.survey.getColumn(this.minX + x, this.minZ + z);
			}
		}

		for (int z = 0; z < this.gridDepth; z++) {
			for (int x = 0; x < this.gridWidth; x++) {
				this.shadows[x + z * this.gridWidth] = (byte)(this.isShadowed(x, z) ? 1 : 0);
				this.shore[x + z * this.gridWidth] = (byte)this.shoreDistance(x, z);
			}
		}
	}

	private int column(final int x, final int z) {
		if (x < 0 || z < 0 || x >= this.gridWidth || z >= this.gridDepth) {
			return MapColumn.UNKNOWN;
		}

		return this.columns[x + z * this.gridWidth];
	}

	private static double surface(final int column) {
		return MapColumn.getTopY(column) + 1.0;
	}

	private boolean isShadowed(final int x, final int z) {
		int column = this.column(x, z);
		if (column == MapColumn.UNKNOWN) {
			return false;
		}

		double base = surface(column);
		double step = Math.sqrt(1.0 + SUN_SOUTH * SUN_SOUTH) * SUN_RISE;
		for (int t = 1; t <= SHADOW_REACH; t++) {
			int other = this.column(x - t, (int)Math.floor(z + 0.5 + t * SUN_SOUTH));
			if (other != MapColumn.UNKNOWN && surface(other) + MapColumn.getCanopy(other) > base + t * step) {
				return true;
			}
		}

		return false;
	}

	private int shoreDistance(final int x, final int z) {
		int column = this.column(x, z);
		if (column == MapColumn.UNKNOWN || MapColumn.getMaterial(column) != MapColumn.WATER) {
			return 0;
		}

		for (int r = 1; r <= SHORE_REACH; r++) {
			for (int dz = -r; dz <= r; dz++) {
				for (int dx = -r; dx <= r; dx++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
						continue;
					}

					int other = this.column(x + dx, z + dz);
					if (other != MapColumn.UNKNOWN && MapColumn.getMaterial(other) != MapColumn.WATER) {
						return r;
					}
				}
			}
		}

		return SHORE_REACH + 1;
	}

	private double row(final double z, final double y) {
		return (getV(z, y) - this.top) * this.scale;
	}

	private void project() {
		for (int px = 0; px < this.width; px++) {
			int x = (int)Math.floor(this.left + (px + 0.5) / this.scale) - this.minX;
			for (int z = 0; z < this.gridDepth; z++) {
				int column = this.column(x, z);
				if (column == MapColumn.UNKNOWN) {
					continue;
				}

				double surface = surface(column);
				int south = this.column(x, z + 1);
				double southSurface = Math.min(surface, south == MapColumn.UNKNOWN ? this.lowestNeighbour(x, z) : surface(south));
				int worldZ = this.minZ + z;
				this.fill(px, x, z, column, TOP, this.row(worldZ, surface), this.row(worldZ + 1, surface), 0.0F);
				if (southSurface < surface) {
					this.fill(px, x, z, column, SIDE, this.row(worldZ + 1, surface), this.row(worldZ + 1, southSurface), (float)(surface - southSurface));
				}
			}
		}
	}

	private double lowestNeighbour(final int x, final int z) {
		double lowest = Double.MAX_VALUE;
		for (int[] offset : new int[][]{{-1, 0}, {1, 0}, {0, -1}}) {
			int column = this.column(x + offset[0], z + offset[1]);
			if (column != MapColumn.UNKNOWN) {
				lowest = Math.min(lowest, surface(column));
			}
		}

		return lowest;
	}

	private void fill(final int px, final int x, final int z, final int column, final byte kind, final double from, final double to, final float side) {
		int first = Math.max(0, (int)Math.ceil(from - 0.5));
		int last = Math.min(this.height - 1, (int)Math.ceil(to - 0.5) - 1);
		double surface = surface(column);
		int worldZ = this.minZ + z;
		for (int py = first; py <= last; py++) {
			int i = px + py * this.width;
			double v = this.top + (py + 0.5) / this.scale;
			double hz;
			double hy;
			if (kind == TOP) {
				hy = surface;
				hz = (v + (hy - SEA_LEVEL) * COS) / SIN;
			} else {
				hz = worldZ + 1;
				hy = SEA_LEVEL + (hz * SIN - v) / COS;
			}

			this.face[i] = kind;
			this.material[i] = (byte)MapColumn.getMaterial(column);
			this.depth[i] = (float)(-hy * SIN - hz * COS);
			this.sideHeight[i] = side;
			this.hitX[i] = (float)(this.left + (px + 0.5) / this.scale);
			this.hitZ[i] = (float)hz;
			this.columnX[i] = x;
			this.columnZ[i] = z;
		}
	}

	private void draw(final InkMap.Ink ink, final int[] out) {
		for (int py = 0; py < this.height; py++) {
			for (int px = 0; px < this.width; px++) {
				int i = px + py * this.width;
				if (this.face[i] == 0) {
					out[i] = 0;
					continue;
				}

				float amount = Math.min(1.0F, Math.max(this.outline(px, py), this.texture(px, py, i)));
				int column = this.columns[this.columnX[i] + this.columnZ[i] * this.gridWidth];
				int tint = this.palette[MapColumn.getGroundColor(column)];
				out[i] = this.compose(ink.getColor(this.minX + this.columnX[i], this.minZ + this.columnZ[i]), tint, amount);
			}
		}
	}

	private int compose(final int ink, final int tint, final float amount) {
		int line = lerp(ink, tint, SATURATION);
		float luminance = ((tint >> 16 & 255) * 0.299F + (tint >> 8 & 255) * 0.587F + (tint & 255) * 0.114F) / 255.0F;
		int wash = lerp(lerp(SEPIA_DARK, SEPIA_LIGHT, 0.35F + 0.65F * luminance), tint, SATURATION);
		float alpha = amount + WASH * (1.0F - amount);
		int color = lerp(wash, line, amount / alpha);
		return Math.round(alpha * 255.0F) << 24 | color;
	}

	private static int lerp(final int from, final int to, final float t) {
		int r = Math.round((from >> 16 & 255) + ((to >> 16 & 255) - (from >> 16 & 255)) * t);
		int g = Math.round((from >> 8 & 255) + ((to >> 8 & 255) - (from >> 8 & 255)) * t);
		int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
		return r << 16 | g << 8 | b;
	}

	private int jittered(final int px, final int py) {
		double jx = (smooth(px * 0.12, py * 0.12, 11) - 0.5) * 2.0 * JITTER;
		double jy = (smooth(px * 0.12, py * 0.12, 23) - 0.5) * 2.0 * JITTER;
		int x = Math.max(0, Math.min(this.width - 1, (int)Math.round(px + jx)));
		int y = Math.max(0, Math.min(this.height - 1, (int)Math.round(py + jy)));
		return x + y * this.width;
	}

	private float outline(final int px, final int py) {
		int i = this.jittered(px, py);
		int x = i % this.width;
		int y = i / this.width;
		float line = 0.0F;
		if (x + 1 < this.width) {
			line = Math.max(line, this.edge(i, i + 1));
		}

		if (y + 1 < this.height) {
			line = Math.max(line, this.edge(i, i + this.width));
		}

		return line;
	}

	private float edge(final int a, final int b) {
		if (this.face[a] == 0 || this.face[b] == 0) {
			return 0.0F;
		}

		if (Math.abs(this.depth[a] - this.depth[b]) > EDGE_DEPTH) {
			return 1.0F;
		}

		boolean sameColumn = this.columnX[a] == this.columnX[b] && this.columnZ[a] == this.columnZ[b];
		if (this.face[a] != this.face[b] && Math.max(this.sideHeight[a], this.sideHeight[b]) >= 2.0F && sameColumn) {
			return 0.9F;
		}

		int ma = this.material[a];
		int mb = this.material[b];
		if (ma != mb && (ma == MapColumn.WATER || mb == MapColumn.WATER || ma == MapColumn.LAVA || mb == MapColumn.LAVA)) {
			return 1.0F;
		}

		if (ma != mb && (ma == MapColumn.BUILT || mb == MapColumn.BUILT)) {
			return 0.85F;
		}

		if (ma != mb && (ma == MapColumn.PATH || mb == MapColumn.PATH)) {
			return hash(this.columnX[a] + this.columnZ[a] * 7, a / this.width, 5) < 0.6F ? 0.55F : 0.0F;
		}

		if (ma == MapColumn.WATER && mb == MapColumn.WATER) {
			int sa = this.shore[this.columnX[a] + this.columnZ[a] * this.gridWidth];
			int sb = this.shore[this.columnX[b] + this.columnZ[b] * this.gridWidth];
			if (sa != sb && Math.min(sa, sb) == 2) {
				return 0.6F;
			}
		}

		return 0.0F;
	}

	private float texture(final int px, final int py, final int i) {
		boolean shadow = this.shadows[this.columnX[i] + this.columnZ[i] * this.gridWidth] != 0;
		float hatch = 0.0F;
		if (shadow && ((px + py) % 4 == 0 || Math.floorMod(px - py, 4) == 0)) {
			hatch = 0.35F;
		}

		if (this.face[i] == SIDE) {
			if (this.sideHeight[i] < 2.0F) {
				return hatch;
			}

			boolean stroke = px % 4 == 0 && smooth(px * 0.5, py / 5.0, 3) > 0.35;
			return Math.max(hatch, stroke ? 0.5F : 0.05F);
		}

		return Math.max(hatch, Math.max(shadow ? 0.03F : 0.0F, this.surfaceTexture(px, py, i)));
	}

	private float surfaceTexture(final int px, final int py, final int i) {
		double wx = this.hitX[i];
		double wz = this.hitZ[i];
		return switch (this.material[i]) {
			case MapColumn.WATER -> {
				int spacing = MapColumn.getWaterDepth(this.columns[this.columnX[i] + this.columnZ[i] * this.gridWidth]) > 6 ? 4 : 5;
				boolean ripple = py % spacing == 0 && smooth(px / 9.0, py / (double)spacing, 7) > 0.6;
				yield ripple ? 0.6F : 0.05F;
			}
			case MapColumn.SAND -> hash(px, py, 1) < 0.1F ? 0.75F : 0.0F;
			case MapColumn.GRAVEL -> hash(px, py, 2) < 0.18F ? 0.7F : 0.0F;
			case MapColumn.DIRT -> hash(px, py, 3) < 0.05F ? 0.7F : 0.0F;
			case MapColumn.PATH -> hash(px, py, 4) < 0.08F ? 0.6F : 0.0F;
			case MapColumn.GRASS -> tuft(px, py) ? 0.65F : 0.0F;
			case MapColumn.STONE -> Math.abs(smooth(wx * 0.9, wz * 0.9, 5) - 0.5) < 0.35 / this.scale ? 0.7F : 0.0F;
			case MapColumn.LEAVES -> this.crown(wx, wz) ? 0.9F : 0.0F;
			case MapColumn.CROPS -> Math.abs(fract(wz * 2.0) - 0.5) < 0.5 / this.scale ? 0.6F : 0.0F;
			case MapColumn.BUILT -> (px + py) % 3 == 0 ? 0.35F : 0.0F;
			case MapColumn.LAVA -> (px + py) % 3 == 0 || Math.floorMod(px - py, 3) == 0 ? 0.9F : 0.3F;
			case MapColumn.ICE -> Math.floorMod(px - py, 9) == 0 && smooth(px / 5.0, py / 5.0, 9) > 0.6 ? 0.5F : 0.0F;
			default -> 0.0F;
		};
	}

	private void drawCrowns(final InkMap.Ink ink, final int[] out) {
		int cell = Math.max(3, (int)Math.ceil(7.0 / this.scale));
		double radius = Math.max(1.5 * this.scale, 3.2);
		int firstX = (int)Math.floor(this.left) - this.minX;
		int lastX = (int)Math.ceil(this.left + this.width / this.scale) - this.minX;
		for (int cz = Math.floorDiv(0, cell); cz * cell < this.gridDepth; cz++) {
			for (int cx = Math.floorDiv(firstX + this.minX, cell); cx * cell - this.minX <= lastX; cx++) {
				int bestX = 0;
				int bestZ = 0;
				int best = 0;
				for (int dz = 0; dz < cell; dz++) {
					for (int dx = 0; dx < cell; dx++) {
						int x = cx * cell + dx - this.minX;
						int z = cz * cell + dz;
						int column = this.column(x, z);
						int canopy = column == MapColumn.UNKNOWN ? 0 : MapColumn.getCanopy(column);
						if (canopy > best) {
							best = canopy;
							bestX = x;
							bestZ = z;
						}
					}
				}

				if (best > 0) {
					int column = this.column(bestX, bestZ);
					double ground = surface(column);
					double crownY = ground + Math.max(1.0, best - 1.5);
					double sx = (this.minX + bestX + 0.5 - this.left) * this.scale;
					double sy = this.row(this.minZ + bestZ + 0.5, crownY);
					double trunk = this.row(this.minZ + bestZ + 0.5, ground);
					int color = ink.getColor(this.minX + bestX, this.minZ + bestZ);
					int tint = this.palette[MapColumn.getCanopyColor(column)];
					this.drawCrown(out, color, tint, sx, sy, trunk, radius * (0.85 + 0.3 * hash(bestX, bestZ, 43)), this.minX + bestX, bestZ);
				}
			}
		}
	}

	private void drawCrown(final int[] out, final int color, final int tint, final double sx, final double sy, final double trunk, final double radius, final int seedX, final int seedZ) {
		double phase = hash(seedX, seedZ, 47) * Math.PI * 2.0;
		int x0 = (int)Math.floor(sx - radius * 1.3);
		int x1 = (int)Math.ceil(sx + radius * 1.3);
		int y0 = (int)Math.floor(sy - radius * 1.3);
		int y1 = (int)Math.ceil(Math.max(sy + radius * 1.3, trunk));
		for (int py = Math.max(0, y0); py <= Math.min(this.height - 1, y1); py++) {
			for (int px = Math.max(0, x0); px <= Math.min(this.width - 1, x1); px++) {
				double dx = px + 0.5 - sx;
				double dy = (py + 0.5 - sy) / 0.9;
				double distance = Math.sqrt(dx * dx + dy * dy);
				double angle = Math.atan2(dy, dx);
				double edge = radius * (1.0 + 0.1 * Math.sin(angle * 6.0 + phase) + 0.05 * Math.sin(angle * 11.0 + phase * 2.0));
				int i = px + py * this.width;
				if (distance <= edge) {
					float amount = 0.0F;
					if (distance > edge - 1.0) {
						amount = 1.0F;
					} else if (dx + dy * 0.6 > radius * 0.25 && (px + py) % 3 == 0) {
						amount = 0.6F;
					}

					out[i] = this.compose(color, tint, amount);
				} else if (Math.abs(dx) < 0.6 && py + 0.5 > sy && py + 0.5 < trunk && this.scale >= 3.0) {
					out[i] = this.compose(color, tint, 0.85F);
				}
			}
		}
	}

	private boolean crown(final double wx, final double wz) {
		double cell = 1.3;
		int cx = (int)Math.floor(wx / cell);
		int cz = (int)Math.floor(wz / cell);
		double width = 0.7 / this.scale;
		for (int dz = -1; dz <= 1; dz++) {
			for (int dx = -1; dx <= 1; dx++) {
				double fx = (cx + dx + 0.2 + 0.6 * hash(cx + dx, cz + dz, 13)) * cell;
				double fz = (cz + dz + 0.2 + 0.6 * hash(cx + dx, cz + dz, 17)) * cell;
				double distance = Math.sqrt((wx - fx) * (wx - fx) + (wz - fz) * (wz - fz));
				if (wz > fz && Math.abs(distance - 0.5) < width) {
					return true;
				}
			}
		}

		return false;
	}

	private static boolean tuft(final int px, final int py) {
		int cx = Math.floorDiv(px, 7);
		int cy = Math.floorDiv(py, 6);
		if (hash(cx, cy, 31) > 0.3F) {
			return false;
		}

		int x = cx * 7 + 1 + (int)(hash(cx, cy, 37) * 5.0F);
		int y = cy * 6 + 1 + (int)(hash(cx, cy, 41) * 4.0F);
		return py == y && px == x || py == y - 1 && Math.abs(px - x) == 1;
	}

	private static double fract(final double value) {
		return value - Math.floor(value);
	}

	private static float hash(final int x, final int y, final int salt) {
		int h = x * 374761393 + y * 668265263 + salt * 1442695041;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFFFF) / 16777216.0F;
	}

	private static double smooth(final double x, final double y, final int salt) {
		int ix = (int)Math.floor(x);
		int iy = (int)Math.floor(y);
		double fx = x - ix;
		double fy = y - iy;
		fx = fx * fx * (3.0 - 2.0 * fx);
		fy = fy * fy * (3.0 - 2.0 * fy);
		double a = hash(ix, iy, salt) + (hash(ix + 1, iy, salt) - hash(ix, iy, salt)) * fx;
		double b = hash(ix, iy + 1, salt) + (hash(ix + 1, iy + 1, salt) - hash(ix, iy + 1, salt)) * fx;
		return a + (b - a) * fy;
	}

	public interface Survey {
		int getColumn(int x, int z);
	}

	public interface Ink {
		int getColor(int x, int z);
	}
}
