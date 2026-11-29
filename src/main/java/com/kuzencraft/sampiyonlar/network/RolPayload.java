package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** İstemci → sunucu: rol seç (ust, orman, orta, alt, destek; boş = rolsüz). */
public record RolPayload(String rol) implements CustomPacketPayload {
	public static final Type<RolPayload> TYPE = new Type<>(Sampiyonlar.id("rol"));
	public static final StreamCodec<ByteBuf, RolPayload> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, RolPayload::rol, RolPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
