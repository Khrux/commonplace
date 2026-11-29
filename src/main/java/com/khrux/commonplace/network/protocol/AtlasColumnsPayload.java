package com.khrux.commonplace.network.protocol;

import com.khrux.commonplace.Commonplace;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record AtlasColumnsPayload(boolean reset, long[] positions, int[] columns) implements CustomPacketPayload {
	public static final int MAX_BATCH = 256;
	public static final StreamCodec<FriendlyByteBuf, AtlasColumnsPayload> STREAM_CODEC = StreamCodec.of(
		(buffer, payload) -> {
			buffer.writeBoolean(payload.reset);
			buffer.writeLongArray(payload.positions);
			buffer.writeVarIntArray(payload.columns);
		},
		buffer -> new AtlasColumnsPayload(buffer.readBoolean(), buffer.readLongArray(), buffer.readVarIntArray())
	);
	public static final CustomPacketPayload.Type<AtlasColumnsPayload> TYPE = new CustomPacketPayload.Type<>(Commonplace.id("atlas_columns"));

	@Override
	public CustomPacketPayload.Type<AtlasColumnsPayload> type() {
		return TYPE;
	}
}
