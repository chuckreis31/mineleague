package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci ({@code stat/SonVurus}, değişince): son vuruş göstergesi (LoL "Last Hit Assist"). Bu oyuncunun düz
 * vuruşunun yakındaki her görülen rakip minyona vereceği hasar; istemci minyonun canıyla karşılaştırır. Liste tamdır:
 * listede olmayan minyonda gösterge yok. Sisteki / görünmeyen minyon listeye girmez.
 * @param infaz destek eşyasının minyon infaz eşiği (en yüksek canın oranı; 0 = yok)
 */
public record SonVurusPayload(float infaz, List<Satir> satirlar) implements CustomPacketPayload {
	/** @param kimlik minyonun varlık kimliği @param hasar düz vuruşun son hasarı (Minecraft canı, aşağı yuvarlanmış) */
	public record Satir(int kimlik, float hasar) {
		public static final StreamCodec<ByteBuf, Satir> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Satir::kimlik,
				ByteBufCodecs.FLOAT, Satir::hasar,
				Satir::new);
	}

	public static final Type<SonVurusPayload> TYPE = new Type<>(Sampiyonlar.id("son_vurus"));
	public static final StreamCodec<ByteBuf, SonVurusPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.FLOAT, SonVurusPayload::infaz,
			Satir.CODEC.apply(ByteBufCodecs.list(256)), SonVurusPayload::satirlar,
			SonVurusPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
