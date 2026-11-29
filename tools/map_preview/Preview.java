import com.khrux.commonplace.client.atlas.InkMap;
import com.khrux.commonplace.world.level.atlas.MapColumn;
import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.BufferedInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

public class Preview {
	private static final int PAPER = 0xF1E2BE;
	private static final int INK = 0x2A1A10;

	private static int paper(final int x, final int y, final int width, final int height) {
		double mottle = noise(x / 90.0, y / 90.0, 1) * 0.6 + noise(x / 25.0, y / 25.0, 2) * 0.3 + noise(x / 4.0, y / 4.0, 3) * 0.1;
		double edge = Math.min(Math.min(x, width - 1 - x), Math.min(y, height - 1 - y)) / 60.0;
		double darken = 0.1 * mottle + 0.18 * Math.max(0.0, 1.0 - edge) * Math.max(0.0, 1.0 - edge);
		for (int[] stain : new int[][]{{(int)(width * 0.07), (int)(height * 0.35), 28}, {(int)(width * 0.95), (int)(height * 0.86), 40}, {(int)(width * 0.6), (int)(height * 0.12), 22}}) {
			double d = Math.hypot(x - stain[0], y - stain[1]) / stain[2];
			if (d < 1.0) {
				darken += 0.05 + (d > 0.85 ? 0.06 : 0.0);
			}
		}

		int r = (int)Math.round(236 * (1.0 - darken));
		int g = (int)Math.round(203 * (1.0 - darken * 1.1));
		int b = (int)Math.round(155 * (1.0 - darken * 1.3));
		return r << 16 | g << 8 | b;
	}

	private static double noise(final double x, final double y, final int salt) {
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

	private static double hash(final int x, final int y, final int salt) {
		int h = x * 374761393 + y * 668265263 + salt * 1442695041;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFFFF) / 16777216.0;
	}

	private static int sheen(final int x, final int z) {
		double wx = x + (noise(x / 9.0, z / 9.0, 5) - 0.5) * 12.0;
		double wz = z + (noise(x / 9.0, z / 9.0, 6) - 0.5) * 12.0;
		int cx = (int)Math.floor(wx / 16.0);
		int cz = (int)Math.floor(wz / 16.0);
		int color;
		if (cx >= -29 && cx <= -26 && cz >= -18 && cz <= -14) {
			color = 0x169C9C;
		} else if (cx >= -25 && cx <= -21 && cz >= -18 && cz <= -13) {
			color = 0x8932B8;
		} else if (cx >= -32 && cx <= -30 && cz >= -19 && cz <= -15) {
			color = 0x8E8A84;
		} else {
			return INK;
		}

		return (int)((color >> 16 & 255) * 0.8) << 16 | (int)((color >> 8 & 255) * 0.8) << 8 | (int)((color & 255) * 0.8);
	}

	public static void main(final String[] args) throws Exception {
		DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(args[0])));
		int minX = in.readInt();
		int minZ = in.readInt();
		int width = in.readInt();
		int depth = in.readInt();
		int[] grid = new int[width * depth];
		for (int i = 0; i < grid.length; i++) {
			grid[i] = in.readInt();
		}

		double scale = Double.parseDouble(args[2]);
		int centerX = Integer.parseInt(args[3]);
		int centerZ = Integer.parseInt(args[4]);
		int pixelsWide = Integer.parseInt(args[5]);
		int pixelsHigh = Integer.parseInt(args[6]);
		int[] palette = new int[64];
		for (String line : Files.readAllLines(Path.of(System.getProperty("colors")))) {
			String[] parts = line.split(" ");
			palette[Integer.parseInt(parts[0])] = Integer.parseInt(parts[1], 16);
		}

		int reveal = args.length > 7 ? Integer.parseInt(args[7]) : Integer.MAX_VALUE;
		InkMap.Survey survey = (x, z) -> {
			if (x < minX || z < minZ || x >= minX + width || z >= minZ + depth) {
				return MapColumn.UNKNOWN;
			}

			long dx = x - centerX;
			long dz = z - centerZ;
			return dx * dx + dz * dz > (long)reveal * reveal ? MapColumn.UNKNOWN : grid[x - minX + (z - minZ) * width];
		};
		double left = centerX - pixelsWide / 2.0 / scale;
		double top = InkMap.getV(centerZ, 63) - pixelsHigh / 2.0 / scale;
		int[] plain = new int[pixelsWide * pixelsHigh];
		int[] coloured = new int[pixelsWide * pixelsHigh];
		long start = System.nanoTime();
		java.util.List<String> flags = java.util.Arrays.asList(args).subList(Math.min(8, args.length), args.length);
		InkMap.render(survey, flags.contains("sheen") ? Preview::sheen : (x, z) -> INK, palette, left, top, scale, pixelsWide, pixelsHigh, plain, coloured);
		int[] out = flags.contains("colour") ? coloured : plain;
		System.out.printf("%d x %d at %.2f px/block: %.0f ms%n", pixelsWide, pixelsHigh, scale, (System.nanoTime() - start) / 1e6);
		BufferedImage image = new BufferedImage(pixelsWide, pixelsHigh, BufferedImage.TYPE_INT_RGB);
		for (int i = 0; i < out.length; i++) {
			int x = i % pixelsWide;
			int y = i / pixelsWide;
			int paper = paper(x, y, pixelsWide, pixelsHigh);
			float a = (out[i] >>> 24) / 255.0F;
			int r = Math.round((paper >> 16 & 255) * (1 - a) + (out[i] >> 16 & 255) * a);
			int g = Math.round((paper >> 8 & 255) * (1 - a) + (out[i] >> 8 & 255) * a);
			int b = Math.round((paper & 255) * (1 - a) + (out[i] & 255) * a);
			image.setRGB(x, y, r << 16 | g << 8 | b);
		}

		ImageIO.write(image, "png", new File(args[1]));
	}
}
