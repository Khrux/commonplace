package com.khrux.commonplace.network.protocol;

import com.khrux.commonplace.Commonplace;
import com.khrux.commonplace.world.level.atlas.AtlasMarker;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SaveAtlasMarkerPayload(UUID id, boolean overworld, int x, int z, String label, int color, boolean hidden) implements CustomPacketPayload {
	public static final StreamCodec<FriendlyByteBuf, SaveAtlasMarkerPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		SaveAtlasMarkerPayload::id,
		ByteBufCodecs.BOOL,
		SaveAtlasMarkerPayload::overworld,
		ByteBufCodecs.VAR_INT,
		SaveAtlasMarkerPayload::x,
		ByteBufCodecs.VAR_INT,
		SaveAtlasMarkerPayload::z,
		ByteBufCodecs.stringUtf8(AtlasMarker.MAX_LABEL_LENGTH),
		SaveAtlasMarkerPayload::label,
		ByteBufCodecs.INT,
		SaveAtlasMarkerPayload::color,
		ByteBufCodecs.BOOL,
		SaveAtlasMarkerPayload::hidden,
		SaveAtlasMarkerPayload::new
	);
	public static final CustomPacketPayload.Type<SaveAtlasMarkerPayload> TYPE = new CustomPacketPayload.Type<>(Commonplace.id("save_atlas_marker"));

	@Override
	public CustomPacketPayload.Type<SaveAtlasMarkerPayload> type() {
		return TYPE;
	}
}
