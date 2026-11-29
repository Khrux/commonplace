package com.khrux.commonplace.client.atlas;

import com.khrux.commonplace.network.protocol.AtlasColumnsPayload;
import com.khrux.commonplace.network.protocol.AtlasMarkersPayload;
import com.khrux.commonplace.network.protocol.AtlasTilesPayload;
import com.khrux.commonplace.world.level.atlas.AtlasMarker;
import com.khrux.commonplace.world.level.atlas.MapColumn;
import com.khrux.commonplace.world.level.atlas.WorldAtlas;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ChunkPos;
import org.jspecify.annotations.Nullable;

public class ClientAtlas {
	private final Long2IntMap tiles = new Long2IntOpenHashMap();
	private final List<String> palette = new ArrayList<>();
	private final Long2ObjectMap<String> structures = new Long2ObjectOpenHashMap<>();
	private final Map<Long, int[]> columns = new ConcurrentHashMap<>();
	private final InkTiles inkTiles = new InkTiles(this);
	private List<AtlasMarker> markers = List.of();
	private List<AtlasMarker> overworldMarkers = List.of();
	private int version;

	public ClientAtlas() {
		this.tiles.defaultReturnValue(WorldAtlas.NO_TILE);
	}

	public void receive(final AtlasTilesPayload payload) {
		if (payload.reset()) {
			this.tiles.clear();
			this.structures.clear();
		}

		for (int i = 0; i < payload.structurePositions().length; i++) {
			this.structures.put(payload.structurePositions()[i], payload.structureMarkers().get(i));
		}

		this.palette.clear();
		this.palette.addAll(payload.palette());
		for (int i = 0; i < payload.positions().length; i++) {
			this.tiles.put(payload.positions()[i], payload.tiles()[i]);
		}

		this.version++;
	}

	public void receiveColumns(final AtlasColumnsPayload payload) {
		if (payload.reset()) {
			this.columns.clear();
			this.inkTiles.clear();
		}

		for (int i = 0; i < payload.positions().length; i++) {
			this.columns.put(payload.positions()[i], Arrays.copyOfRange(payload.columns(), i * WorldAtlas.COLUMNS, (i + 1) * WorldAtlas.COLUMNS));
			this.inkTiles.changed(ChunkPos.unpack(payload.positions()[i]));
		}
	}

	public int getColumn(final int x, final int z) {
		int[] chunk = this.columns.get(ChunkPos.pack(x >> 4, z >> 4));
		return chunk == null ? MapColumn.UNKNOWN : chunk[(x & 15) + (z & 15) * 16];
	}

	public InkTiles inkTiles() {
		return this.inkTiles;
	}

	public int getVersion() {
		return this.version;
	}

	public void receiveMarkers(final AtlasMarkersPayload payload) {
		this.markers = payload.markers();
		this.overworldMarkers = payload.overworldMarkers();
	}

	public Long2ObjectMap<String> getStructures() {
		return this.structures;
	}

	public List<AtlasMarker> getMarkers(final boolean overworld) {
		return overworld ? this.overworldMarkers : this.markers;
	}

	public @Nullable AtlasTileTexture getTexture(final int chunkX, final int chunkZ) {
		int tile = this.tiles.get(ChunkPos.pack(chunkX, chunkZ));
		if (tile == WorldAtlas.NO_TILE) {
			return null;
		}

		int provider = WorldAtlas.getProvider(tile);
		if (provider >= this.palette.size()) {
			return null;
		}

		return AtlasTextures.get(Minecraft.getInstance().getResourceManager())
			.getTexture(this.palette.get(provider), WorldAtlas.getElevation(tile), chunkX, chunkZ);
	}
}
