package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Evrensel hedefli yetenek / eşyanın haritadan hedef seçimi ({@code champion/HaritaHedefi}; iki yönlü). Sunucu → istemci:
 * haritayı aç ({@code menzil}, {@code yaricap} blok; menzil 0 = sınırsız). İstemci → sunucu: seçilen hedef ({@code varlik} ya
 * da {@code x, z}); sunucu menzili ve hedefi kendisi yeniden hesaplar, gelen menzile bakmaz.
 */
public record HaritaHedefPayload(int kaynak, int yuva, boolean nokta, int varlik, float x, float z, float menzil, float yaricap)
		implements CustomPacketPayload {
	public static final int YETENEK = 0, ESYA = 1;
	public static final Type<HaritaHedefPayload> TYPE = new Type<>(Sampiyonlar.id("harita_hedef"));
	public static final StreamCodec<ByteBuf, HaritaHedefPayload> CODEC = StreamCodec.of(HaritaHedefPayload::yaz, HaritaHedefPayload::oku);

	private static void yaz(ByteBuf b, HaritaHedefPayload p) {
		VarInt.write(b, p.kaynak);
		VarInt.write(b, p.yuva);
		b.writeBoolean(p.nokta);
		VarInt.write(b, p.varlik);
		b.writeFloat(p.x);
		b.writeFloat(p.z);
		b.writeFloat(p.menzil);
		b.writeFloat(p.yaricap);
	}

	private static HaritaHedefPayload oku(ByteBuf b) {
		return new HaritaHedefPayload(VarInt.read(b), VarInt.read(b), b.readBoolean(), VarInt.read(b), b.readFloat(), b.readFloat(),
				b.readFloat(), b.readFloat());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
