package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** İstemci → sunucu: bu yuvayı evrimleştir (evrim seçim ekranı; sunucu {@code YetenekEvrimi.sec} ile denetler). */
public record EvrimSecPayload(int slot) implements CustomPacketPayload {
	public static final Type<EvrimSecPayload> TYPE = new Type<>(Sampiyonlar.id("evrim_sec"));
	public static final StreamCodec<ByteBuf, EvrimSecPayload> CODEC = ByteBufCodecs.VAR_INT.map(EvrimSecPayload::new, EvrimSecPayload::slot);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
