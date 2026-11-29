package com.khrux.commonplace.client.atlas;

import com.khrux.commonplace.world.level.atlas.MapColumn;

public class InkMap {
	private static final double PITCH = Math.toRadians(55.0);
	private static final double SIN = Math.sin(PITCH);
	private static final double COS = Math.cos(PITCH);
	private static final int SEA_LEVEL = 63;
	public static final int MARGIN_NORTH = 48;
	public static final int MARGIN_SOUTH = 160;
	public static final int SHADOW_REACH = 24;
	private static final double SUN_NORTH = 0.7;
	private static final double SUN_RISE = 0.5;
	private static final int SAMPLES = 3;
	private static final double EDGE_DEPTH = 2.5;
	private static final double THICK_DEPTH = 4.0;
	private static final double JITTER = 1.1;
	private static final int SHORE_REACH = 12;
	public static final float COLOUR = 0.3F;
	private static final float WASH = 0.12F;
	private static final int SEPIA_DARK = 0x2A1A10;
	private static final int SEPIA_LIGHT = 0xF1E2BE;
	private static final double HATCH = Math.toRadians(-55.0);
	private static final double CROSS_HATCH = Math.toRadians(-15.0);
	private static final int SPRUCE = 34;
	private static final int JUNGLE = 10;
	private static final int TERRACOTTA_FIRST = 36;
	private static final int TERRACOTTA_LAST = 52;
	private static final byte TOP = 1;
	private static final byte SIDE = 2;
	private final InkMap.Survey survey;
	private float crownDepth;
	private final int[] palette;
	private final double left;
	private final double top;
	private final double scale;
	private final double outScale;
	private final int width;
	private final int height;
	private final int minX;
	private final int minZ;
	private final int gridWidth;
	private final int gridDepth;
	private final int[] columns;
	private final byte[] shadows;
	private final float[] shade;
	private final byte[] shore;
	private final boolean[] slope;
	private final boolean[] steep;
	private final float[] hill;
	private final float[] fall;
	private final int[] roofs;
	private final byte[] face;
	private final byte[] material;
	private final float[] depth;
	private final float[] sideHeight;
	private final float[] hitX;
	private final float[] hitZ;
	private final float[] hitY;
	private final int[] cell;

	private InkMap(final InkMap.Survey survey, final int[] palette, final double left, final double top, final double outScale, final int outWidth, final int outHeight) {
		this.survey = survey;
		this.palette = palette;
		this.left = left;
		this.top = top;
		this.outScale = outScale;
		this.scale = outScale * SAMPLES;
		this.width = outWidth * SAMPLES;
		this.height = outHeight * SAMPLES;
		this.minX = (int)Math.floor(left) - SHADOW_REACH - 1;
		this.minZ = (int)Math.floor(top / SIN) - MARGIN_NORTH;
		this.gridWidth = (int)Math.ceil(left + outWidth / outScale) + 2 - this.minX;
		this.gridDepth = (int)Math.ceil((top + outHeight / outScale) / SIN) + MARGIN_SOUTH - this.minZ;
		this.columns = new int[this.gridWidth * this.gridDepth];
		this.shadows = new byte[this.columns.length];
		this.shade = new float[this.columns.length];
		this.shore = new byte[this.columns.length];
		this.slope = new boolean[this.columns.length];
		this.steep = new boolean[this.columns.length];
		this.hill = new float[this.columns.length];
		this.fall = new float[this.columns.length];
		this.roofs = new int[this.columns.length * 4];
		int pixels = this.width * this.height;
		this.face = new byte[pixels];
		this.material = new byte[pixels];
		this.depth = new float[pixels];
		this.sideHeight = new float[pixels];
		this.hitX = new float[pixels];
		this.hitZ = new float[pixels];
		this.hitY = new float[pixels];
		this.cell = new int[pixels];
	}

	public static void render(
		final InkMap.Survey survey,
		final InkMap.Ink ink,
		final int[] palette,
		final double left,
		final double top,
		final double scale,
		final int width,
		final int height,
		final int[] plain,
		final int[] coloured
	) {
		InkMap map = new InkMap(survey, palette, left, top, scale, width, height);
		map.load();
		map.project();
		long[] canvas = new long[map.width * map.height];
		map.draw(ink, canvas);
		map.drawCrowns(ink, canvas);
		downsample(canvas, map.width, 0, plain, width, height);
		downsample(canvas, map.width, 32, coloured, width, height);
	}

	public static boolean reaches(final double left, final double top, final double scale, final int width, final int height, final int chunkX, final int chunkZ) {
		double minX = Math.floor(left) - SHADOW_REACH - 1;
		double maxX = Math.ceil(left + width / scale) + 2;
		double minZ = Math.floor(top / SIN) - MARGIN_NORTH;
		double maxZ = Math.ceil((top + height / scale) / SIN) + MARGIN_SOUTH;
		return chunkX * 16 + 15 >= minX && chunkX * 16 <= maxX && chunkZ * 16 + 15 >= minZ && chunkZ * 16 <= maxZ;
	}

	public static double getZ(final double v, final double y) {
		return (v + (y - SEA_LEVEL) * COS) / SIN;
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

		this.fillRoads();
		for (int z = 0; z < this.gridDepth; z++) {
			for (int x = 0; x < this.gridWidth; x++) {
				this.shadows[x + z * this.gridWidth] = (byte)(this.isShadowed(x, z) ? 1 : 0);
				this.shore[x + z * this.gridWidth] = (byte)this.shoreDistance(x, z);
			}
		}

		for (int z = 0; z < this.gridDepth; z++) {
			for (int x = 0; x < this.gridWidth; x++) {
				this.shade[x + z * this.gridWidth] = this.softShadow(x, z);
				this.slope[x + z * this.gridWidth] = this.isSlope(x, z);
				this.hill[x + z * this.gridWidth] = this.hillShade(x, z);
				this.fall[x + z * this.gridWidth] = this.fallAngle(x, z);
			}
		}

		boolean[] steep = new boolean[this.columns.length];
		for (int z = 0; z < this.gridDepth; z++) {
			for (int x = 0; x < this.gridWidth; x++) {
				int column = this.columns[x + z * this.gridWidth];
				steep[x + z * this.gridWidth] = MapColumn.getMaterial(column) != MapColumn.ICE && this.isSteep(x, z);
			}
		}

		for (int z = 0; z < this.gridDepth; z++) {
			for (int x = 0; x < this.gridWidth; x++) {
				if (MapColumn.getMaterial(this.columns[x + z * this.gridWidth]) == MapColumn.ICE) {
					continue;
				}

				for (int dz = -3; dz <= 3 && !this.steep[x + z * this.gridWidth]; dz++) {
					for (int dx = -3; dx <= 3; dx++) {
						int nx = x + dx;
						int nz = z + dz;
						if (nx >= 0 && nz >= 0 && nx < this.gridWidth && nz < this.gridDepth && steep[nx + nz * this.gridWidth]) {
							this.steep[x + z * this.gridWidth] = true;
							break;
						}
					}
				}
			}
		}

		this.findRoofs();
	}

	private void fillRoads() {
		boolean[] near = new boolean[this.columns.length];
		for (int z = 0; z < this.gridDepth; z++) {
			for (int x = 0; x < this.gridWidth; x++) {
				near[x + z * this.gridWidth] = this.countRoad(x, z) > 0;
			}
		}

		int[] filled = this.columns.clone();
		for (int z = 1; z < this.gridDepth - 1; z++) {
			for (int x = 1; x < this.gridWidth - 1; x++) {
				int i = x + z * this.gridWidth;
				int column = this.columns[i];
				int material = MapColumn.getMaterial(column);
				if (column == MapColumn.UNKNOWN) {
					continue;
				}

				if (material == MapColumn.PATH && this.countRoad(x, z) <= 3) {
					filled[i] = column & ~15 | MapColumn.GRASS;
					continue;
				}

				if (material != MapColumn.GRASS && material != MapColumn.DIRT) {
					continue;
				}

				boolean closed = true;
				for (int dz = -1; dz <= 1 && closed; dz++) {
					for (int dx = -1; dx <= 1; dx++) {
						if (!near[i + dx + dz * this.gridWidth]) {
							closed = false;
							break;
						}
					}
				}

				if (closed) {
					filled[i] = column & ~15 | MapColumn.PATH;
				}
			}
		}

		System.arraycopy(filled, 0, this.columns, 0, filled.length);
	}

	private int countRoad(final int x, final int z) {
		int count = 0;
		for (int dz = -1; dz <= 1; dz++) {
			for (int dx = -1; dx <= 1; dx++) {
				count += this.isRoad(x + dx, z + dz) ? 1 : 0;
			}
		}

		return count;
	}

	private boolean isRoad(final int x, final int z) {
		int column = this.column(x, z);
		return column != MapColumn.UNKNOWN && MapColumn.getMaterial(column) == MapColumn.PATH;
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
		double step = Math.sqrt(1.0 + SUN_NORTH * SUN_NORTH) * SUN_RISE;
		for (int t = 1; t <= SHADOW_REACH; t++) {
			int other = this.column(x - t, (int)Math.floor(z + 0.5 - t * SUN_NORTH));
			if (other != MapColumn.UNKNOWN && surface(other) + MapColumn.getCanopy(other) > base + t * step) {
				return true;
			}
		}

		return false;
	}

	private float softShadow(final int x, final int z) {
		float total = 0.0F;
		float weight = 0.0F;
		for (int dz = -1; dz <= 1; dz++) {
			for (int dx = -1; dx <= 1; dx++) {
				if (x + dx < 0 || z + dz < 0 || x + dx >= this.gridWidth || z + dz >= this.gridDepth) {
					continue;
				}

				float w = dx == 0 && dz == 0 ? 4.0F : dx == 0 || dz == 0 ? 2.0F : 1.0F;
				total += this.shadows[x + dx + (z + dz) * this.gridWidth] * w;
				weight += w;
			}
		}

		return weight == 0.0F ? 0.0F : total / weight;
	}

	private boolean isSteep(final int x, final int z) {
		int top = this.height(x, z);
		if (top == Integer.MIN_VALUE) {
			return false;
		}

		int rise = 0;
		for (int[] offset : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
			int other = this.height(x + offset[0], z + offset[1]);
			if (other != Integer.MIN_VALUE) {
				rise = Math.max(rise, Math.abs(other - top));
			}
		}

		if (rise < 3) {
			return false;
		}

		int low = top;
		int high = top;
		for (int dz = -8; dz <= 8; dz += 2) {
			for (int dx = -8; dx <= 8; dx += 2) {
				int other = this.height(x + dx, z + dz);
				if (other != Integer.MIN_VALUE) {
					low = Math.min(low, other);
					high = Math.max(high, other);
				}
			}
		}

		return high - low >= 24;
	}

	private float hillShade(final int x, final int z) {
		double west = this.smoothHeight(x - 2, z);
		double east = this.smoothHeight(x + 2, z);
		double north = this.smoothHeight(x, z - 2);
		double south = this.smoothHeight(x, z + 2);
		if (Double.isNaN(west) || Double.isNaN(east) || Double.isNaN(north) || Double.isNaN(south)) {
			return 0.0F;
		}

		double gx = (east - west) / 4.0;
		double gz = (south - north) / 4.0;
		double length = Math.sqrt(gx * gx + 1.0 + gz * gz);
		double sx = -1.0;
		double sz = 0.0;
		double sy = 1.4;
		double sun = Math.sqrt(sx * sx + sy * sy + sz * sz);
		double lit = (-gx * sx + sy - gz * sz) / (length * sun);
		double flat = sy / sun;
		return (float)Math.max(0.0, Math.min(1.0, (flat - lit) / flat * 1.4));
	}

	private float fallAngle(final int x, final int z) {
		double gx = (this.smoothHeight(x + 2, z) - this.smoothHeight(x - 2, z)) / 4.0;
		double gz = (this.smoothHeight(x, z + 2) - this.smoothHeight(x, z - 2)) / 4.0;
		double g = Math.sqrt(gx * gx + gz * gz);
		if (Double.isNaN(g) || g < 0.01) {
			return 0.0F;
		}

		double angle = Math.atan2(-gz / g * SIN + g * COS, -gx / g);
		double step = Math.PI / 12.0;
		return (float)(Math.round(angle / step) * step);
	}

	private double smoothHeight(final int x, final int z) {
		double total = 0.0;
		int count = 0;
		for (int dz = -1; dz <= 1; dz++) {
			for (int dx = -1; dx <= 1; dx++) {
				int top = this.height(x + dx, z + dz);
				if (top != Integer.MIN_VALUE) {
					total += top;
					count++;
				}
			}
		}

		return count == 0 ? Double.NaN : total / count;
	}

	private int height(final int x, final int z) {
		int column = this.column(x, z);
		return column == MapColumn.UNKNOWN ? Integer.MIN_VALUE : MapColumn.getTopY(column);
	}

	private boolean isSlope(final int x, final int z) {
		double north = 0.0;
		double south = 0.0;
		int count = 0;
		for (int dz = 1; dz <= 3; dz++) {
			for (int dx = -2; dx <= 2; dx++) {
				int n = this.column(x + dx, z - dz + 1);
				int s = this.column(x + dx, z + dz);
				if (n == MapColumn.UNKNOWN || s == MapColumn.UNKNOWN) {
					continue;
				}

				north += MapColumn.getTopY(n);
				south += MapColumn.getTopY(s);
				count++;
			}
		}

		return count > 0 && (north - south) / count >= 2.5;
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

	private void findRoofs() {
		int[] stack = new int[this.columns.length];
		boolean[] seen = new boolean[this.columns.length];
		for (int start = 0; start < this.columns.length; start++) {
			if (seen[start] || this.columns[start] == MapColumn.UNKNOWN || MapColumn.getMaterial(this.columns[start]) != MapColumn.BUILT) {
				continue;
			}

			int y = MapColumn.getTopY(this.columns[start]);
			int size = 0;
			int count = 0;
			stack[size++] = start;
			seen[start] = true;
			int x0 = Integer.MAX_VALUE;
			int z0 = Integer.MAX_VALUE;
			int x1 = Integer.MIN_VALUE;
			int z1 = Integer.MIN_VALUE;
			int[] members = new int[64];
			while (size > 0) {
				int i = stack[--size];
				if (count == members.length) {
					members = java.util.Arrays.copyOf(members, count * 2);
				}

				members[count++] = i;
				int x = i % this.gridWidth;
				int z = i / this.gridWidth;
				x0 = Math.min(x0, x);
				z0 = Math.min(z0, z);
				x1 = Math.max(x1, x);
				z1 = Math.max(z1, z);
				for (int[] offset : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
					int nx = x + offset[0];
					int nz = z + offset[1];
					if (nx < 0 || nz < 0 || nx >= this.gridWidth || nz >= this.gridDepth) {
						continue;
					}

					int n = nx + nz * this.gridWidth;
					int other = this.columns[n];
					if (!seen[n] && other != MapColumn.UNKNOWN && MapColumn.getMaterial(other) == MapColumn.BUILT && Math.abs(MapColumn.getTopY(other) - y) <= 1) {
						seen[n] = true;
						stack[size++] = n;
					}
				}
			}

			for (int m = 0; m < count; m++) {
				int i = members[m];
				this.roofs[i * 4] = x0;
				this.roofs[i * 4 + 1] = z0;
				this.roofs[i * 4 + 2] = x1;
				this.roofs[i * 4 + 3] = z1;
			}
		}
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
			this.hitY[i] = (float)hy;
			this.cell[i] = x + z * this.gridWidth;
		}
	}

	private void draw(final InkMap.Ink ink, final long[] canvas) {
		for (int sy = 0; sy < this.height; sy++) {
			for (int sx = 0; sx < this.width; sx++) {
				int i = sx + sy * this.width;
				if (this.face[i] == 0) {
					continue;
				}

				double x = (sx + 0.5) / SAMPLES;
				double y = (sy + 0.5) / SAMPLES;
				float amount = (float)Math.min(1.0, Math.max(this.outline(sx, sy), this.texture(x, y, i)) * grain(x, y));
				int c = this.cell[i];
				int column = this.columns[c];
				int tint = this.palette[MapColumn.getGroundColor(column)];
				float wash = WASH;
				if (this.material[i] == MapColumn.WATER) {
					tint = lerp(tint, SEPIA_LIGHT, 0.6F);
				} else if (this.material[i] == MapColumn.PATH && this.face[i] == TOP) {
					tint = SEPIA_LIGHT;
					wash = 0.0F;
				}

				canvas[i] = compose(ink.getColor(this.minX + c % this.gridWidth, this.minZ + c / this.gridWidth), tint, amount, wash);
			}
		}
	}

	private static double grain(final double x, final double y) {
		return 0.9 + 0.06 * smooth(x * 0.8, y * 0.8, 61) + 0.04 * hash((int)Math.floor(x * 2.0), (int)Math.floor(y * 2.0), 67);
	}

	private static long compose(final int ink, final int tint, final float amount, final float washAmount) {
		return (long)compose(ink, tint, amount, washAmount, COLOUR) << 32 | compose(ink, tint, amount, washAmount, 0.0F) & 0xFFFFFFFFL;
	}

	private static int compose(final int ink, final int tint, final float amount, final float washAmount, final float saturation) {
		float luminance = ((tint >> 16 & 255) * 0.299F + (tint >> 8 & 255) * 0.587F + (tint & 255) * 0.114F) / 255.0F;
		int wash = lerp(SEPIA_DARK, SEPIA_LIGHT, 0.35F + 0.65F * luminance);
		float fill = washAmount + saturation;
		float alpha = amount + fill * (1.0F - amount);
		if (alpha <= 0.0F) {
			return 0;
		}

		int color = lerp(lerp(wash, tint, saturation / fill), ink, amount / alpha);
		return Math.round(alpha * 255.0F) << 24 | color;
	}

	private static int lerp(final int from, final int to, final float t) {
		int r = Math.round((from >> 16 & 255) + ((to >> 16 & 255) - (from >> 16 & 255)) * t);
		int g = Math.round((from >> 8 & 255) + ((to >> 8 & 255) - (from >> 8 & 255)) * t);
		int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
		return r << 16 | g << 8 | b;
	}

	private int jittered(final int sx, final int sy) {
		double x = sx / (double)SAMPLES;
		double y = sy / (double)SAMPLES;
		double jx = (smooth(x * 0.09, y * 0.09, 11) - 0.5) * 2.0 * JITTER * SAMPLES;
		double jy = (smooth(x * 0.09, y * 0.09, 23) - 0.5) * 2.0 * JITTER * SAMPLES;
		int px = Math.max(0, Math.min(this.width - 1, (int)Math.round(sx + jx)));
		int py = Math.max(0, Math.min(this.height - 1, (int)Math.round(sy + jy)));
		return px + py * this.width;
	}

	private float outline(final int sx, final int sy) {
		int i = this.jittered(sx, sy);
		int x = i % this.width;
		int y = i / this.width;
		float line = 0.0F;
		for (int[] offset : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {2, 0}, {0, 2}, {-2, 0}, {0, -2}, {3, 0}, {0, 3}, {-3, 0}, {0, -3}}) {
			int nx = x + offset[0];
			int ny = y + offset[1];
			if (nx < 0 || ny < 0 || nx >= this.width || ny >= this.height) {
				continue;
			}

			boolean far = Math.abs(offset[0]) + Math.abs(offset[1]) > 1;
			float edge = this.edge(i, nx + ny * this.width);
			if (far && Math.abs(this.depth[i] - this.depth[nx + ny * this.width]) < THICK_DEPTH) {
				continue;
			}

			line = Math.max(line, edge);
		}

		return line;
	}

	private float edge(final int a, final int b) {
		if (this.face[a] == 0 || this.face[b] == 0) {
			return 0.0F;
		}

		int topA = MapColumn.getTopY(this.columns[this.cell[a]]);
		int topB = MapColumn.getTopY(this.columns[this.cell[b]]);
		boolean steep = this.steep[this.cell[a]] || this.steep[this.cell[b]];
		if (Math.abs(this.depth[a] - this.depth[b]) > EDGE_DEPTH) {
			return !steep || Math.abs(this.depth[a] - this.depth[b]) > 6.0 || this.material[a] != this.material[b] ? 1.0F : 0.0F;
		}

		boolean sameColumn = this.cell[a] == this.cell[b];
		if (this.face[a] != this.face[b] && sameColumn) {
			float side = Math.max(this.sideHeight[a], this.sideHeight[b]);
			if (this.steep[this.cell[a]]) {
				return side >= 4.0F ? 0.95F : 0.0F;
			}

			return side >= 2.0F ? 0.95F : this.slope[this.cell[a]] ? 0.8F : 0.0F;
		}

		if (this.face[a] != this.face[b] && !sameColumn) {
			int c = this.face[a] == SIDE ? this.cell[a] : this.cell[b];
			float side = Math.max(this.sideHeight[a], this.sideHeight[b]);
			boolean end = this.cell[a] % this.gridWidth != this.cell[b] % this.gridWidth;
			if (this.steep[c]) {
				return side >= 4.0F ? 0.8F : 0.0F;
			}

			if (side >= 2.0F || side >= 1.0F && end && this.slope[c]) {
				return 0.8F;
			}
		}

		int ma = this.material[a];
		int mb = this.material[b];
		if (ma != mb && (ma == MapColumn.WATER || mb == MapColumn.WATER || ma == MapColumn.LAVA || mb == MapColumn.LAVA)) {
			return 0.9F;
		}

		if (ma != mb && (ma == MapColumn.BUILT || mb == MapColumn.BUILT)) {
			return 0.85F;
		}

		if (ma != mb && (ma == MapColumn.PATH || mb == MapColumn.PATH) && this.face[a] == TOP && this.face[b] == TOP) {
			return 1.0F;
		}

		if (ma == MapColumn.WATER && mb == MapColumn.WATER) {
			int sa = this.shore[this.cell[a]];
			int sb = this.shore[this.cell[b]];
			if (sa != sb && Math.min(sa, sb) == 2) {
				return 0.45F;
			}
		}

		return 0.0F;
	}

	private double texture(final double x, final double y, final int i) {
		float shadow = this.material[i] == MapColumn.WATER || this.material[i] == MapColumn.BUILT ? 0.0F : this.material[i] == MapColumn.PATH ? 0.0F : Math.max(this.shade[this.cell[i]] * (this.steep[this.cell[i]] ? 0.5F : 1.0F), this.hill[this.cell[i]]);
		double hatch = 0.0;
		if (this.steep[this.cell[i]] && this.material[i] != MapColumn.WATER && this.material[i] != MapColumn.BUILT && this.material[i] != MapColumn.PATH) {
			float dark = Math.max(this.hill[this.cell[i]], this.shade[this.cell[i]] * 0.6F);
			if (this.material[i] == MapColumn.SNOW) {
				dark *= 0.5F;
			}

			int ground = MapColumn.getGroundColor(this.columns[this.cell[i]]);
			if (this.material[i] == MapColumn.STONE && ground >= TERRACOTTA_FIRST && ground <= TERRACOTTA_LAST) {
				double level = this.hitY[i] / 2.5 + (smooth(this.hitX[i] * 0.08, this.hitZ[i] * 0.08, 191) - 0.5) * 0.6;
				int band = (int)Math.floor(level);
				double edge = Math.min(fract(level), 1.0 - fract(level)) * 2.5 * this.outScale * COS;
				double line = this.face[i] == SIDE ? Math.min(1.0, Math.max(0.0, 1.2 - edge * 1.5)) * 0.85 : 0.0;
				double fill = hash(band, 0, 193) < 0.4 ? strokes(x, y, 0.0, 1.5, 197, 0.85) * 0.6 : 0.0;
				double shade = strokes(x, y, HATCH, 1.6, 199, dark) * 0.6;
				return Math.max(line, Math.max(fill, shade));
			}

			double hachure = strokes(x, y, this.fall[this.cell[i]], 1.8 - dark * 0.6, 31, 0.12 + 0.88 * dark) * (0.5 + 0.45 * dark);
			if (this.face[i] == SIDE && this.sideHeight[i] >= 4.0F) {
				hachure = Math.max(hachure, strokes(x, y, Math.PI / 2.0, 2.0, 3, 0.85) * 0.6);
			}

			return hachure;
		}

		if (shadow > 0.1F) {
			hatch = strokes(x, y, HATCH, 1.8, 1, Math.min(1.0, shadow * 1.4)) * 0.6;
			if (shadow > 0.5F) {
				hatch = Math.max(hatch, strokes(x, y, CROSS_HATCH, 2.4, 2, (shadow - 0.5) * 2.0) * 0.45);
			}
		}

		if (this.face[i] == SIDE) {
			if ((this.sideHeight[i] < 2.0F || this.steep[this.cell[i]] && this.sideHeight[i] < 4.0F) && this.material[i] != MapColumn.BUILT) {
				return hatch;
			}

			if (this.material[i] == MapColumn.ICE) {
				int c = this.cell[i];
				boolean shaded = this.height(c % this.gridWidth + 1, c / this.gridWidth) < this.height(c % this.gridWidth, c / this.gridWidth) - 1 && fract(this.hitX[i]) > 0.45;
				double streak = strokes(x, y, Math.PI / 2.0, shaded ? 1.6 : 3.2, 37, shaded ? 0.8 : 0.3) * (shaded ? 0.7 : 0.45);
				return streak;
			}

			if (this.material[i] == MapColumn.BUILT) {
				double plank = Math.abs(fract(this.hitX[i] * 2.0) - 0.5) > 0.5 - 0.35 / this.outScale ? 0.6 : 0.0;
				return Math.max(hatch, Math.max(plank, strokes(x, y, Math.PI / 2.0, 2.2, 3, 0.35) * 0.4));
			}

			return Math.max(hatch, strokes(x, y, Math.PI / 2.0, 2.0, 3, 0.85) * 0.6);
		}

		return Math.max(hatch, this.surfaceTexture(x, y, i));
	}

	private double surfaceTexture(final double x, final double y, final int i) {
		double wx = this.hitX[i];
		double wz = this.hitZ[i];
		return switch (this.material[i]) {
			case MapColumn.WATER -> {
				int distance = this.shore[this.cell[i]];
				double near = 1.0 - (distance - 1) / (double)SHORE_REACH;
				double patch = smooth(x * 0.03, y * 0.08, 157);
				double wy = y + Math.sin(x * 0.45 + smooth(x * 0.05, y * 0.2, 163) * 6.0) * 0.6;
				double rows = strokes(x * 0.45, wy, 0.0, 1.9, 7, 0.08 + 0.55 * near + 0.3 * patch);
				double dark = near > 0.5 ? strokes(x * 0.45, wy + 0.95, 0.0, 1.9, 19, (near - 0.5) * 2.0 + 0.15 * patch) : 0.0;
				yield Math.max(rows * 0.9, dark);
			}
			case MapColumn.SAND -> Math.max(dot(x, y, 0.05, 1), ripple(wx, wz, this.outScale));
			case MapColumn.GRAVEL -> Math.max(stipple(x, y, 0.2, 2), pebble(x, y, 0.25));
			case MapColumn.DIRT -> Math.max(dot(x, y, 0.05, 3), strokes(x, y, 0.3, 3.0, 13, 0.08) * 0.4);
			case MapColumn.PATH -> Math.max(stipple(x, y, 0.12, 4), pebble(x, y, 0.05));
			case MapColumn.GRASS -> this.tuft(x, y, i);
			case MapColumn.STONE -> Math.max(Math.abs(smooth(wx * 0.9, wz * 0.9, 5) - 0.5) < 0.3 / this.outScale ? 0.6 : 0.0, dot(x, y, 0.03, 8));
			case MapColumn.LEAVES -> this.curl(wx, wz) ? 0.8 : 0.0;
			case MapColumn.CROPS -> Math.abs(fract(wz * 2.0) - 0.5) > 0.5 - 0.4 / this.outScale ? 0.55 : 0.0;
			case MapColumn.BUILT -> this.roof(x, y, i);
			case MapColumn.LAVA -> Math.max(strokes(x, y, HATCH, 1.6, 9, 1.0), strokes(x, y, CROSS_HATCH, 1.8, 10, 1.0)) * 0.9;
			case MapColumn.ICE -> strokes(x, y, Math.toRadians(-20.0), 6.0, 11, 0.3) * 0.4;
			default -> 0.0;
		};
	}

	private double roof(final double x, final double y, final int i) {
		int c = this.cell[i];
		double x0 = this.minX + this.roofs[c * 4];
		double z0 = this.minZ + this.roofs[c * 4 + 1];
		double x1 = this.minX + this.roofs[c * 4 + 2] + 1;
		double z1 = this.minZ + this.roofs[c * 4 + 3] + 1;
		double wx = this.hitX[i];
		double wz = this.hitZ[i];
		double west = wx - x0;
		double east = x1 - wx;
		double north = wz - z0;
		double south = z1 - wz;
		double[] sides = {west, east, north, south};
		java.util.Arrays.sort(sides);
		double width = 0.45 / this.outScale;
		if (sides[1] - sides[0] < width * 1.5) {
			return 0.75;
		}

		double spacing = Math.max(0.5, 3.0 / this.outScale);
		if (fract(sides[0] / spacing) < width / spacing * 1.2) {
			return 0.4;
		}

		boolean lit = sides[0] == west || sides[0] == north;
		return lit ? 0.0 : strokes(x, y, HATCH, 2.0, 15, 0.7) * 0.5;
	}

	private void drawCrowns(final InkMap.Ink ink, final long[] canvas) {
		int size = Math.max(3, (int)Math.ceil(7.0 / this.outScale));
		double radius = Math.max(2.0 * this.outScale, 3.8) * SAMPLES;
		java.util.List<double[]> vines = new java.util.ArrayList<>();
		int firstX = (int)Math.floor(this.left);
		int lastX = (int)Math.ceil(this.left + this.width / this.scale);
		for (int cz = 0; cz * size < this.gridDepth; cz++) {
			for (int cx = Math.floorDiv(firstX, size); cx * size <= lastX; cx++) {
				int bestX = 0;
				int bestZ = 0;
				int best = 0;
				boolean conifer = false;
				for (int dz = 0; dz < size; dz++) {
					for (int dx = 0; dx < size; dx++) {
						int x = cx * size + dx - this.minX;
						int z = cz * size + dz;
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
					double sx = (this.minX + bestX + 0.5 - this.left) * this.scale;
					double sy = this.row(this.minZ + bestZ + 0.5, ground + Math.max(1.0, best - 1.5));
					double trunk = this.row(this.minZ + bestZ + 0.5, ground);
					int color = ink.getColor(this.minX + bestX, this.minZ + bestZ);
					int tint = this.palette[MapColumn.getCanopyColor(column)];
					boolean jungle = false;
					for (int dz = -8; dz <= 8; dz++) {
						for (int dx = -8; dx <= 8; dx++) {
							int other = this.column(bestX + dx, bestZ + dz);
							if (other != MapColumn.UNKNOWN && MapColumn.getCanopy(other) > 0) {
								conifer |= Math.abs(dx) <= 5 && Math.abs(dz) <= 5 && MapColumn.getCanopyColor(other) == SPRUCE;
								jungle |= MapColumn.getCanopyColor(other) == JUNGLE;
							}
						}
					}

					this.crownDepth = (float)(-(ground + Math.max(1.0, best - 1.5)) * SIN - (this.minZ + bestZ + 0.5) * COS);
					if (conifer) {
						double apex = this.row(this.minZ + bestZ + 0.5, ground + best + 0.5);
						double base = this.row(this.minZ + bestZ + 0.5, ground + Math.min(3.0, best * 0.25));
						this.drawConifer(canvas, color, tint, sx, apex, base, trunk, Math.max(radius * 0.7, (base - apex) * 0.28) * (0.85 + 0.25 * hash(bestX, bestZ, 43)), this.minX + bestX, bestZ);
						continue;
					}

					double crown = radius * (0.85 + 0.3 * hash(bestX, bestZ, 43)) * (jungle ? 1.3 : 1.0);
					this.drawCrown(canvas, color, tint, sx, sy, trunk, crown, this.minX + bestX, bestZ);
					if (jungle) {
						vines.add(new double[]{sx, sy, crown, trunk, this.minX + bestX, bestZ, color, tint, this.crownDepth});
					}
				}
			}
		}

		for (double[] vine : vines) {
			this.crownDepth = (float)vine[8];
			this.drawVines(canvas, (int)vine[6], (int)vine[7], vine[0], vine[1], vine[2], vine[3], (int)vine[4], (int)vine[5]);
		}
	}

	private void paint(final long[] canvas, final int i, final long color) {
		if (this.face[i] == 0 || this.depth[i] > this.crownDepth - 1.5F) {
			canvas[i] = color;
		}
	}

	private void drawConifer(final long[] canvas, final int color, final int tint, final double cx, final double apex, final double base, final double trunk, final double radius, final int seedX, final int seedZ) {
		int tiers = 3 + (int)((base - apex) / (radius * 1.1));
		tiers = Math.min(tiers, 7);
		double height = base - apex;
		double outline = 1.1 * SAMPLES;
		int x0 = (int)Math.floor(cx - radius * 1.2);
		int x1 = (int)Math.ceil(cx + radius * 1.2);
		for (int sy = Math.max(0, (int)Math.floor(apex)); sy <= Math.min(this.height - 1, (int)Math.ceil(trunk)); sy++) {
			for (int sx = Math.max(0, x0); sx <= Math.min(this.width - 1, x1); sx++) {
				double px = sx + 0.5;
				double py = sy + 0.5;
				double dx = px - cx;
				double x = px / SAMPLES;
				double y = py / SAMPLES;
				int i = sx + sy * this.width;
				if (py > base) {
					if (this.outScale >= 3.0 && py < trunk && Math.abs(dx) < 0.9 * SAMPLES) {
						this.paint(canvas, i, compose(color, tint, (float)(0.95 * grain(x, y)), WASH + 0.05F));
					}

					continue;
				}

				double t = (py - apex) / height * tiers;
				int k = Math.min(tiers - 1, (int)t);
				double u = t - k;
				double tierWidth = radius * (0.3 + 0.7 * (k + 1) / tiers);
				double serration = 0.12 * radius * Math.abs(Math.sin(px * 0.9 + k * 2.1 + seedX));
				double half = tierWidth * (0.3 + 0.7 * u) + serration * u;
				if (Math.abs(dx) > half) {
					continue;
				}

				double nextHalf = k + 1 < tiers ? radius * (0.3 + 0.7 * (k + 2) / tiers) * 0.3 : 0.0;
				double hem = (1.0 - u) * height / tiers;
				double amount;
				if (half - Math.abs(dx) < outline || hem < outline && Math.abs(dx) > nextHalf - outline) {
					amount = 1.0;
				} else {
					double side = dx / half;
					double shading = side > -0.1 ? strokes(x, y, HATCH, 1.3, 5, Math.min(1.0, (side + 0.1) * 1.4)) : 0.0;
					if (u > 0.7) {
						shading = Math.max(shading, strokes(x, y, CROSS_HATCH, 1.6, 6, (u - 0.7) * 3.0) * 0.9);
					}

					double needle = Math.abs(fract(px / (1.6 * SAMPLES) + k * 0.37) - 0.5) < 0.12 && u > 0.35 && hash((int)(px / (1.6 * SAMPLES)), k + seedZ, 61) < 0.5 ? 0.7 : 0.0;
					amount = Math.max(shading, needle);
				}

				this.paint(canvas, i, compose(color, tint, (float)Math.min(1.0, amount * grain(x, y)), WASH + 0.05F));
			}
		}
	}

	private void drawVines(final long[] canvas, final int color, final int tint, final double cx, final double cy, final double radius, final double trunk, final int seedX, final int seedZ) {
		int count = 3 + (int)(hash(seedX, seedZ, 241) * 4.0);
		for (int v = 0; v < count; v++) {
			double offset = (hash(seedX + v, seedZ, 251) - 0.5) * 1.6 * radius;
			double top = cy + Math.sqrt(Math.max(0.0, 1.0 - offset * offset / (radius * radius * 0.81))) * radius * 0.7;
			double length = radius * (0.6 + 1.0 * hash(seedX, seedZ + v, 257));
			double phase = hash(seedX + v, seedZ + v, 263) * 6.0;
			for (int sy = Math.max(0, (int)top); sy <= Math.min(this.height - 1, (int)(top + length)); sy++) {
				double t = (sy - top) / length;
				double vx = cx + offset + Math.sin(sy * 0.25 / SAMPLES + phase) * 0.8 * SAMPLES;
				for (int sx = Math.max(0, (int)(vx - SAMPLES)); sx <= Math.min(this.width - 1, (int)(vx + SAMPLES)); sx++) {
					double d = Math.abs(sx + 0.5 - vx) / SAMPLES;
					double amount = Math.min(1.0, (0.45 * (1.0 - t * 0.6) - d) * 3.0);
					if (amount > 0.0) {
						this.paint(canvas, sx + sy * this.width, compose(color, tint, (float)(amount * 0.9), WASH));
					}
				}
			}
		}
	}

	private void drawCrown(final long[] canvas, final int color, final int tint, final double cx, final double cy, final double trunk, final double radius, final int seedX, final int seedZ) {
		double phase = hash(seedX, seedZ, 47) * Math.PI * 2.0;
		int count = 6 + (int)(hash(seedX, seedZ, 53) * 4.0);
		double[] lobeX = new double[count + 1];
		double[] lobeY = new double[count + 1];
		double[] lobeR = new double[count + 1];
		for (int k = 0; k < count; k++) {
			double angle = phase + k * Math.PI * 2.0 / count + (hash(seedX + k, seedZ, 59) - 0.5) * 0.6;
			double reach = radius * (0.42 + 0.2 * hash(seedX, seedZ + k, 61));
			lobeX[k] = cx + Math.cos(angle) * reach;
			lobeY[k] = cy + Math.sin(angle) * reach * 0.8;
			lobeR[k] = radius * (0.38 + 0.16 * hash(seedX + k, seedZ + k, 67));
		}

		lobeX[count] = cx + (hash(seedX, seedZ, 71) - 0.5) * radius * 0.3;
		lobeY[count] = cy + radius * 0.1;
		lobeR[count] = radius * 0.5;
		double outline = 1.1 * SAMPLES;
		int trunkX = (int)Math.floor(cx);
		int x0 = (int)Math.floor(cx - radius * 1.2);
		int x1 = (int)Math.ceil(cx + radius * 1.2);
		int y0 = (int)Math.floor(cy - radius * 1.1);
		int y1 = (int)Math.ceil(Math.max(cy + radius * 1.1, trunk));
		for (int sy = Math.max(0, y0); sy <= Math.min(this.height - 1, y1); sy++) {
			for (int sx = Math.max(0, x0); sx <= Math.min(this.width - 1, x1); sx++) {
				double px = sx + 0.5;
				double py = sy + 0.5;
				double union = -Double.MAX_VALUE;
				int front = -1;
				int containing = 0;
				for (int k = 0; k <= count; k++) {
					double ox = px - lobeX[k];
					double oy = (py - lobeY[k]) / 0.9;
					double inside = lobeR[k] * (1.0 + 0.07 * Math.sin(Math.atan2(oy, ox) * 11.0 + k * 1.7)) - Math.hypot(ox, oy);
					union = Math.max(union, inside);
					if (inside > 0.0) {
						containing++;
						if (front < 0 || lobeY[k] > lobeY[front]) {
							front = k;
						}
					}
				}

				double x = px / SAMPLES;
				double y = py / SAMPLES;
				int i = sx + sy * this.width;
				if (front >= 0) {
					double amount;
					double frontInside = lobeR[front] - Math.hypot(px - lobeX[front], (py - lobeY[front]) / 0.9);
					if (union < outline) {
						amount = 1.0;
					} else if (containing > 1 && frontInside < outline * 0.8 && py < lobeY[front] + lobeR[front] * 0.3) {
						amount = 0.9;
					} else {
						double lobe = ((px - lobeX[front]) * 0.55 + (py - lobeY[front]) * 0.85) / lobeR[front];
						double whole = ((px - cx) * 0.4 + (py - cy) * 0.9) / radius;
						double lower = lobe * 0.6 + whole * 0.7;
						double shading = lower > 0.0 ? strokes(x, y, HATCH, 1.3, 5, Math.min(1.0, lower * 2.0)) : 0.0;
						if (lower > 0.45) {
							shading = Math.max(shading, strokes(x, y, CROSS_HATCH, 1.6, 6, Math.min(1.0, (lower - 0.45) * 2.5)) * 0.9);
						}

						amount = Math.max(shading, this.crownCurl((px - cx) / radius, (py - cy) / radius, seedX, seedZ) ? 0.8 : 0.0);
					}

					this.paint(canvas, i, compose(color, tint, (float)Math.min(1.0, amount * grain(x, y)), WASH + 0.05F));
				} else if (this.outScale >= 3.0 && py > cy && py < trunk && Math.abs(px - trunkX) < 0.9 * SAMPLES) {
					double edge = Math.abs(px - trunkX) > 0.45 * SAMPLES || px > trunkX ? 0.95 : 0.4;
					this.paint(canvas, i, compose(color, tint, (float)(edge * grain(x, y)), WASH + 0.05F));
				}
			}
		}
	}

	private boolean crownCurl(final double lx, final double ly, final int seedX, final int seedZ) {
		double size = 0.36;
		int cx = (int)Math.floor(lx / size);
		int cy = (int)Math.floor(ly / size);
		for (int dy = -1; dy <= 1; dy++) {
			for (int dx = -1; dx <= 1; dx++) {
				int salt = seedX * 7 + seedZ * 13;
				double fx = (cx + dx + 0.25 + 0.5 * hash(cx + dx + salt, cy + dy, 13)) * size;
				double fy = (cy + dy + 0.25 + 0.5 * hash(cx + dx + salt, cy + dy, 17)) * size;
				double distance = Math.sqrt((lx - fx) * (lx - fx) + (ly - fy) * (ly - fy));
				if (ly > fy && Math.abs(distance - 0.15) < 0.03 + 0.2 / (this.outScale * 4.0) && hash(cx + dx + salt, cy + dy, 19) < 0.9) {
					return true;
				}
			}
		}

		return false;
	}

	private boolean curl(final double wx, final double wz) {
		double size = 1.3;
		int cx = (int)Math.floor(wx / size);
		int cz = (int)Math.floor(wz / size);
		double width = 0.5 / this.outScale;
		for (int dz = -1; dz <= 1; dz++) {
			for (int dx = -1; dx <= 1; dx++) {
				double fx = (cx + dx + 0.2 + 0.6 * hash(cx + dx, cz + dz, 13)) * size;
				double fz = (cz + dz + 0.2 + 0.6 * hash(cx + dx, cz + dz, 17)) * size;
				double distance = Math.sqrt((wx - fx) * (wx - fx) + (wz - fz) * (wz - fz));
				if (wz > fz && Math.abs(distance - 0.5) < width) {
					return true;
				}
			}
		}

		return false;
	}

	private static double strokes(final double x, final double y, final double angle, final double spacing, final int seed, final double density) {
		double ca = Math.cos(angle);
		double sa = Math.sin(angle);
		double u = x * ca + y * sa;
		double v = -x * sa + y * ca;
		v += (smooth(u * 0.04, v * 0.04, seed) - 0.5) * spacing * 0.8;
		int k = (int)Math.floor(v / spacing);
		double offset = (hash(k, 0, seed) - 0.5) * spacing * 0.35;
		double distance = Math.abs(v - (k + 0.5) * spacing - offset);
		double coverage = Math.min(1.0, 1.6 - distance * 2.0);
		if (coverage <= 0.0) {
			return 0.0;
		}

		double length = spacing * 5.0 + hash(k, 1, seed) * spacing * 4.0;
		double t = (u + hash(k, 2, seed) * length) / length;
		int segment = (int)Math.floor(t);
		t -= segment;
		if (hash(k * 31 + segment, 3, seed) > density || t > 0.88) {
			return 0.0;
		}

		double taper = Math.min(1.0, Math.min(t / 0.2, (0.88 - t) / 0.2));
		return coverage * taper * (0.8 + 0.2 * hash(k * 31 + segment, 4, seed));
	}

	private static double ripple(final double wx, final double wz, final double scale) {
		double angle = 0.3;
		double u = wx * Math.cos(angle) + wz * Math.sin(angle);
		double v = -wx * Math.sin(angle) + wz * Math.cos(angle);
		v += Math.sin(u * 0.45 + smooth(u * 0.05, v * 0.05, 223) * 4.0) * 0.6;
		double spacing = 3.6;
		int k = (int)Math.floor(v / spacing);
		double distance = Math.abs(v - (k + 0.5) * spacing) * scale;
		if (distance > 1.3) {
			return 0.0;
		}

		double t = u / 4.5 + hash(k, 0, 227) * 10.0;
		int segment = (int)Math.floor(t);
		if (hash(k, segment, 229) > 0.15 + 0.4 * smooth(wx * 0.03, wz * 0.03, 233)) {
			return 0.0;
		}

		double taper = Math.min(1.0, Math.min(fract(t) / 0.25, (1.0 - fract(t)) / 0.25));
		return Math.min(1.0, (1.3 - distance) * 1.6) * taper * 0.8;
	}

	private static double stipple(final double x, final double y, final double chance, final int seed) {
		int cx = (int)Math.floor(x / 1.6);
		int cy = (int)Math.floor(y / 1.6);
		if (hash(cx, cy, seed + 200) > chance * (0.6 + 0.8 * smooth(x * 0.1, y * 0.1, seed + 210))) {
			return 0.0;
		}

		double mx = (cx + 0.25 + 0.5 * hash(cx, cy, seed + 220)) * 1.6;
		double my = (cy + 0.25 + 0.5 * hash(cx, cy, seed + 230)) * 1.6;
		return Math.min(1.0, (0.55 - Math.hypot(x - mx, y - my)) * 3.0) * 0.85;
	}

	private static double pebble(final double x, final double y, final double chance) {
		int cx = (int)Math.floor(x / 5.0);
		int cy = (int)Math.floor(y / 4.0);
		if (hash(cx, cy, 241) > chance) {
			return 0.0;
		}

		double mx = (cx + 0.3 + 0.4 * hash(cx, cy, 251)) * 5.0;
		double my = (cy + 0.3 + 0.4 * hash(cx, cy, 257)) * 4.0;
		double size = 0.8 + 0.7 * hash(cx, cy, 263);
		double distance = Math.hypot((x - mx) / 1.3, y - my);
		double ring = Math.min(1.0, (0.4 - Math.abs(distance - size)) * 3.0);
		double underside = distance < size && y > my + size * 0.2 ? 0.6 : 0.0;
		return Math.max(ring, underside);
	}

	private static double dot(final double x, final double y, final double chance, final int seed) {
		return hash((int)Math.floor(x), (int)Math.floor(y), seed + 100) < chance ? 0.7 : 0.0;
	}

	private static double wave(final double x, final double y) {
		int cx = (int)Math.floor(x / 7.0);
		int cy = (int)Math.floor(y / 3.0);
		if (hash(cx, cy, 109) > 0.35) {
			return 0.0;
		}

		double mx = (cx + 0.2 + 0.6 * hash(cx, cy, 113)) * 7.0;
		double my = (cy + 0.5) * 3.0;
		double dx = x - mx;
		if (Math.abs(dx) > 2.5) {
			return 0.0;
		}

		double crest = my - 0.8 * Math.cos(dx / 2.5 * Math.PI * 0.5) * Math.cos(dx / 2.5 * Math.PI * 0.5);
		return Math.min(1.0, 1.0 - Math.abs(y - crest) / 0.6);
	}

	private static double blade(final double x, final double y) {
		int cx = (int)Math.floor(x / 3.0);
		int cy = (int)Math.floor(y / 3.0);
		if (hash(cx, cy, 107) > 0.07) {
			return 0.0;
		}

		double mx = (cx + 0.5) * 3.0;
		double my = (cy + 0.8) * 3.0;
		return Math.abs(x - mx) < 0.55 && y < my && y > my - 1.6 ? 0.6 : 0.0;
	}

	private double tuft(final double x, final double y, final int i) {
		int terrace = MapColumn.getTopY(this.columns[this.cell[i]]);
		double best = 0.0;
		int cx = (int)Math.floor(x / 2.5);
		int cy = (int)Math.floor(y / 3.5);
		for (int dy = 0; dy <= 2; dy++) {
			for (int dx = -1; dx <= 1; dx++) {
				int gx = cx + dx;
				int gy = cy + dy;
				double bx = (gx + hash(gx, gy, 79)) * 2.5;
				double by = (gy + hash(gx, gy, 83)) * 3.5;
				int sx = (int)(bx * SAMPLES);
				int sy = (int)(by * SAMPLES);
				if (sx < 0 || sy < 0 || sx >= this.width || sy >= this.height) {
					continue;
				}

				int j = sx + sy * this.width;
				if (this.face[j] != TOP || this.material[j] != MapColumn.GRASS || MapColumn.getTopY(this.columns[this.cell[j]]) != terrace) {
					continue;
				}

				double lip = this.lipDistance(j);
				boolean fringe = lip > 0.8 && lip < 3.2 || this.besideRoad(j);
				double sward = fringe ? 1.0 : sward(bx, by);
				if (sward <= 0.0) {
					continue;
				}

				double below = fringe ? 0.0 : lip <= 3.2 ? 1.0 : sward(bx, by + 5.0);
				double chance = fringe && !this.isDrawnStep(this.cell[j]) && !this.besideRoad(j) ? 0.4 : below <= 0.0 ? 0.95 : sward * 0.3;
				if (hash(gx, gy, 73) > chance) {
					continue;
				}

				double tall = (below <= 0.0 ? 3.0 : 2.0) + 3.0 * hash(gx, gy, 89) * (0.6 + sward);
				double lean = (hash(gx, gy, 91) - 0.5) * 2.0;
				double midX = bx + lean * tall * 0.2;
				double midY = by - tall * 0.55;
				double tx = bx + lean * tall * 0.6;
				double ty = by - tall;
				double distance = Math.min(segmentDistance(x, y, bx, by, midX, midY), segmentDistance(x, y, midX, midY, tx, ty));
				double taper = 0.62 - 0.3 * Math.min(1.0, Math.max(0.0, (by - y) / tall));
				best = Math.max(best, Math.min(1.0, (taper - distance) * 2.5) * (below <= 0.0 ? 0.95 : 0.75));
			}
		}

		return Math.max(best, ground(x, y));
	}

	private boolean besideRoad(final int j) {
		int c = this.cell[j];
		int x = c % this.gridWidth;
		int z = c / this.gridWidth;
		return this.isRoad(x - 1, z) || this.isRoad(x + 1, z) || this.isRoad(x, z - 1) || this.isRoad(x, z + 1);
	}

	private boolean isDrawnStep(final int c) {
		int south = this.column(c % this.gridWidth, c / this.gridWidth + 1);
		return this.slope[c] || MapColumn.getTopY(this.columns[c]) - MapColumn.getTopY(south) >= 2;
	}

	private double lipDistance(final int j) {
		int c = this.cell[j];
		int x = c % this.gridWidth;
		int z = c / this.gridWidth;
		int south = this.column(x, z + 1);
		if (south == MapColumn.UNKNOWN || MapColumn.getTopY(south) >= MapColumn.getTopY(this.columns[c])) {
			return Double.MAX_VALUE;
		}

		return (this.minZ + z + 1 - this.hitZ[j]) * SIN * this.outScale;
	}

	private static double sward(final double x, final double y) {
		double angle = -0.35 + (smooth(x * 0.004, y * 0.004, 167) - 0.5) * 0.8;
		double u = x * Math.cos(angle) + y * Math.sin(angle);
		double v = -x * Math.sin(angle) + y * Math.cos(angle);
		double n = smooth(u * 0.018, v * 0.1, 171) * 0.75 + smooth(u * 0.07, v * 0.25, 173) * 0.25;
		double clump = smooth(x * 0.025, y * 0.035, 179);
		return Math.min(1.0, Math.min((n - 0.6) * 5.0, (clump - 0.42) * 4.0));
	}

	private static double ground(final double x, final double y) {
		int cx = (int)Math.floor(x / 3.0);
		int cy = (int)Math.floor(y / 3.0);
		if (hash(cx, cy, 131) > 0.02 + 0.04 * smooth(x * 0.05, y * 0.05, 137)) {
			return 0.0;
		}

		double mx = (cx + 0.5) * 3.0;
		double my = (cy + 0.5) * 3.0;
		double a = hash(cx, cy, 139) * Math.PI;
		double length = 0.6 + hash(cx, cy, 149) * 1.2;
		double distance = segmentDistance(x, y, mx - Math.cos(a) * length, my - Math.sin(a) * length, mx + Math.cos(a) * length, my + Math.sin(a) * length);
		return Math.min(1.0, (0.55 - distance) * 2.0) * 0.4;
	}

	private static double segmentDistance(final double x, final double y, final double ax, final double ay, final double bx, final double by) {
		double dx = bx - ax;
		double dy = by - ay;
		double t = Math.max(0.0, Math.min(1.0, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy)));
		double ex = ax + dx * t - x;
		double ey = ay + dy * t - y;
		return Math.sqrt(ex * ex + ey * ey);
	}

	private static void downsample(final long[] canvas, final int canvasWidth, final int shift, final int[] out, final int width, final int height) {
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				float alpha = 0.0F;
				float r = 0.0F;
				float g = 0.0F;
				float b = 0.0F;
				for (int sy = 0; sy < SAMPLES; sy++) {
					for (int sx = 0; sx < SAMPLES; sx++) {
						int c = (int)(canvas[x * SAMPLES + sx + (y * SAMPLES + sy) * canvasWidth] >>> shift);
						float a = (c >>> 24) / 255.0F;
						alpha += a;
						r += (c >> 16 & 255) * a;
						g += (c >> 8 & 255) * a;
						b += (c & 255) * a;
					}
				}

				if (alpha <= 0.0F) {
					out[x + y * width] = 0;
					continue;
				}

				int color = Math.round(r / alpha) << 16 | Math.round(g / alpha) << 8 | Math.round(b / alpha);
				out[x + y * width] = Math.round(alpha / (SAMPLES * SAMPLES) * 255.0F) << 24 | color;
			}
		}
	}

	private static double fract(final double value) {
		return value - Math.floor(value);
	}

	private static float hash(final int x, final int y, final int salt) {
		int h = x * 374761393 + y * 668265263 + salt * 1442695041;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFFFF) / 16777216.0F;
	}

	static double smooth(final double x, final double y, final int salt) {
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
