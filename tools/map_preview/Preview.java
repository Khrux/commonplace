import com.khrux.commonplace.client.atlas.InkMap;
import com.khrux.commonplace.world.level.atlas.MapColumn;
import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.BufferedInputStream;
import javax.imageio.ImageIO;

public class Preview {
	private static final int PAPER = 0xF1E2BE;
	private static final int INK = 0x3F2A1C;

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
		InkMap.Survey survey = (x, z) -> x < minX || z < minZ || x >= minX + width || z >= minZ + depth ? MapColumn.UNKNOWN : grid[x - minX + (z - minZ) * width];
		double left = centerX - pixelsWide / 2.0 / scale;
		double top = InkMap.getV(centerZ, 63) - pixelsHigh / 2.0 / scale;
		int[] out = new int[pixelsWide * pixelsHigh];
		long start = System.nanoTime();
		InkMap.render(survey, (x, z) -> INK, left, top, scale, pixelsWide, pixelsHigh, out);
		System.out.printf("%d x %d at %.2f px/block: %.0f ms%n", pixelsWide, pixelsHigh, scale, (System.nanoTime() - start) / 1e6);
		BufferedImage image = new BufferedImage(pixelsWide, pixelsHigh, BufferedImage.TYPE_INT_RGB);
		for (int i = 0; i < out.length; i++) {
			float a = (out[i] >>> 24) / 255.0F;
			int r = Math.round(((PAPER >> 16 & 255) * (1 - a) + (INK >> 16 & 255) * a));
			int g = Math.round(((PAPER >> 8 & 255) * (1 - a) + (INK >> 8 & 255) * a));
			int b = Math.round(((PAPER & 255) * (1 - a) + (INK & 255) * a));
			image.setRGB(i % pixelsWide, i / pixelsWide, r << 16 | g << 8 | b);
		}

		ImageIO.write(image, "png", new File(args[1]));
	}
}
