package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: normal vuruşun durumu ({@code champion/VurusDurumu}, yalnız değişince). Cephane: {@code kapasite} 0 = şarjör
 * yok; {@code dolumKalan}/{@code dolumToplam} tick (dolum yoksa 0; istemci paketin geldiği andan geri sayar). {@code sonOzel}:
 * son mermi özel (Dört Kurşun'un 4. kurşunu). {@code solTikYuva}: sol tık bu yeteneği kullanır (-1 = düz vuruş).
 */
public record VurusDurumuPayload(int kapasite, int kalan, int dolumKalan, int dolumToplam, boolean sonOzel, int solTikYuva)
		implements CustomPacketPayload {
	public static final Type<VurusDurumuPayload> TYPE = new Type<>(Sampiyonlar.id("vurus_durumu"));
	public static final StreamCodec<ByteBuf, VurusDurumuPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, VurusDurumuPayload::kapasite,
			ByteBufCodecs.VAR_INT, VurusDurumuPayload::kalan,
			ByteBufCodecs.VAR_INT, VurusDurumuPayload::dolumKalan,
			ByteBufCodecs.VAR_INT, VurusDurumuPayload::dolumToplam,
			ByteBufCodecs.BOOL, VurusDurumuPayload::sonOzel,
			ByteBufCodecs.VAR_INT, VurusDurumuPayload::solTikYuva,
			VurusDurumuPayload::new);

	public static final VurusDurumuPayload BOS = new VurusDurumuPayload(0, 0, 0, 0, false, -1);

	public boolean bos() {
		return kapasite <= 0 && solTikYuva < 0;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
