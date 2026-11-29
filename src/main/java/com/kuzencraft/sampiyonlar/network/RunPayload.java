package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** İstemci → sunucu: rün sayfası seç ("ana,k1,k2,k3,i1,i2,p1,p2,p3"; boş = önerilen sayfaya dön). */
public record RunPayload(String sayfa) implements CustomPacketPayload {
	public static final Type<RunPayload> TYPE = new Type<>(Sampiyonlar.id("run"));
	public static final StreamCodec<ByteBuf, RunPayload> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, RunPayload::sayfa, RunPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
