package com.khrux.commonplace.client.atlas;

import com.khrux.commonplace.client.ClientHandbook;
import com.khrux.commonplace.client.ClientSheen;
import com.khrux.commonplace.client.gui.components.AtlasMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

public class InkTiles {
	public static final int SIZE = 256;
	public static final int MIN_LEVEL = -2;
	public static final int MAX_LEVEL = 3;
	private static final int MAX_TILES = 160;
	private static final long FORGET_NANOS = 2_000_000_000L;
	private static final int INK = 0x2A1A10;
	private static final int PAPER = 0xF1E2BE;
	private static final float DIMMED_INK = 0.6F;
	private static final int THREADS = Math.max(1, Math.min(6, Runtime.getRuntime().availableProcessors() / 2));
	private static final ExecutorService EXECUTOR = new ThreadPoolExecutor(THREADS, THREADS, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingDeque<>() {
		@Override
		public boolean offer(final Runnable task) {
			return this.offerFirst(task);
		}
	}, task -> {
		Thread thread = new Thread(task, "Commonplace Ink Map");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		return thread;
	});
	private static final int[] PALETTE = new int[64];
	private final ClientAtlas atlas;
	private final Map<InkTiles.Key, InkTiles.Tile> tiles = new HashMap<>();
	private final AtomicInteger version = new AtomicInteger();
	private int sheenVersion = -1;
	private int highlighted = -1;

	static {
		for (int id = 0; id < PALETTE.length; id++) {
			PALETTE[id] = MapColor.byId(id).col;
		}
	}

	public InkTiles(final ClientAtlas atlas) {
		this.atlas = atlas;
	}

	public static double getScale(final int level) {
		return Math.scalb(1.0, level);
	}

	public static int getLevel(final double pixelsPerBlock) {
		return Mth.clamp(Mth.ceil(Math.log(pixelsPerBlock) / Math.log(2.0) - 1.0E-4), MIN_LEVEL, MAX_LEVEL);
	}

	public int getVersion() {
		return this.version.get();
	}

	public InkTiles.@Nullable Pixels get(final int level, final int x, final int y) {
		this.checkSheen();
		InkTiles.Key key = new InkTiles.Key(level, x, y);
		InkTiles.Tile tile = this.tiles.get(key);
		if (tile == null) {
			this.evict();
			tile = new InkTiles.Tile();
			this.tiles.put(key, tile);
		}

		tile.used = System.nanoTime();
		if (tile.stale && !tile.queued) {
			tile.stale = false;
			tile.queued = true;
			this.schedule(key, tile);
		}

		return tile.pixels;
	}

	public void changed(final ChunkPos chunk) {
		for (Map.Entry<InkTiles.Key, InkTiles.Tile> entry : this.tiles.entrySet()) {
			InkTiles.Key key = entry.getKey();
			double scale = getScale(key.level());
			if (InkMap.reaches(key.x() * SIZE / scale, key.y() * SIZE / scale, scale, SIZE, SIZE, chunk.x(), chunk.z())) {
				entry.getValue().stale = true;
			}
		}
	}

	public void clear() {
		this.tiles.clear();
		this.version.incrementAndGet();
	}

	private void checkSheen() {
		ClientSheen sheen = ClientHandbook.get().sheen();
		if (sheen.getVersion() == this.sheenVersion && sheen.getHighlighted() == this.highlighted) {
			return;
		}

		this.sheenVersion = sheen.getVersion();
		this.highlighted = sheen.getHighlighted();
		for (InkTiles.Tile tile : this.tiles.values()) {
			tile.stale = true;
		}
	}

	private void evict() {
		while (this.tiles.size() >= MAX_TILES) {
			InkTiles.Key oldest = null;
			long oldestUsed = Long.MAX_VALUE;
			for (Map.Entry<InkTiles.Key, InkTiles.Tile> entry : this.tiles.entrySet()) {
				if (!entry.getValue().queued && entry.getValue().used < oldestUsed) {
					oldest = entry.getKey();
					oldestUsed = entry.getValue().used;
				}
			}

			if (oldest == null) {
				return;
			}

			this.tiles.remove(oldest);
		}
	}

	private void schedule(final InkTiles.Key key, final InkTiles.Tile tile) {
		double scale = getScale(key.level());
		double left = key.x() * SIZE / scale;
		double top = key.y() * SIZE / scale;
		Long2IntMap sheens = this.snapshotSheens(left, top, scale);
		EXECUTOR.execute(() -> {
			try {
				if (System.nanoTime() - tile.used > FORGET_NANOS) {
					tile.stale = true;
					return;
				}

				int[] plain = new int[SIZE * SIZE];
				int[] coloured = new int[SIZE * SIZE];
				InkMap.render(this.atlas::getColumn, (x, z) -> ink(sheens, x, z), PALETTE, left, top, scale, SIZE, SIZE, plain, coloured);
				tile.pixels = new InkTiles.Pixels(plain, coloured);
				this.version.incrementAndGet();
			} finally {
				tile.queued = false;
			}
		});
	}

	private Long2IntMap snapshotSheens(final double left, final double top, final double scale) {
		Long2IntMap sheens = new Long2IntOpenHashMap();
		sheens.defaultReturnValue(ClientSheen.NONE);
		String dimension = Minecraft.getInstance().level.dimension().identifier().toString();
		ClientSheen sheen = ClientHandbook.get().sheen();
		int minChunkX = Mth.floor((left - InkMap.SHADOW_REACH - 8) / 16.0);
		int maxChunkX = Mth.floor((left + SIZE / scale + 8) / 16.0);
		int minChunkZ = Mth.floor((InkMap.getZ(top, 63.0) - InkMap.MARGIN_NORTH - 8) / 16.0);
		int maxChunkZ = Mth.floor((InkMap.getZ(top + SIZE / scale, 63.0) + InkMap.MARGIN_SOUTH + 8) / 16.0);
		for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
			for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
				long pos = ChunkPos.pack(chunkX, chunkZ);
				int chunkSheen = sheen.getChunkSheen(dimension, pos);
				if (chunkSheen != ClientSheen.NONE) {
					sheens.put(pos, chunkSheen);
				}
			}
		}

		return sheens;
	}

	private static int ink(final Long2IntMap sheens, final int x, final int z) {
		double warpedX = x + (InkMap.smooth(x / 9.0, z / 9.0, 5) - 0.5) * 12.0;
		double warpedZ = z + (InkMap.smooth(x / 9.0, z / 9.0, 6) - 0.5) * 12.0;
		int sheen = sheens.get(ChunkPos.pack(Mth.floor(warpedX / 16.0), Mth.floor(warpedZ / 16.0)));
		if (sheen == ClientSheen.NONE) {
			return INK;
		} else if (sheen == ClientSheen.DIMMED) {
			return mix(INK, PAPER, DIMMED_INK);
		}

		return AtlasMap.getInkColor(sheen) & 0xFFFFFF;
	}

	private static int mix(final int from, final int to, final float t) {
		int r = Math.round(Mth.lerp(t, from >> 16 & 255, to >> 16 & 255));
		int g = Math.round(Mth.lerp(t, from >> 8 & 255, to >> 8 & 255));
		int b = Math.round(Mth.lerp(t, from & 255, to & 255));
		return r << 16 | g << 8 | b;
	}

	public record Pixels(int[] plain, int[] coloured) {
	}

	private record Key(int level, int x, int y) {
	}

	private static class Tile {
		volatile InkTiles.@Nullable Pixels pixels;
		volatile boolean queued;
		volatile long used;
		volatile boolean stale = true;
	}
}
