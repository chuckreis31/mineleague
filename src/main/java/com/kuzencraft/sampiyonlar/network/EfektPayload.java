package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci (oyuncunun kendisi + onu görenler): görsel efekt başlat.
 * tur: {@link #TAKLA} (dx/dz yuvarlanma yönü) veya {@link #GIZLILIK} (sure tick boyunca tamamen görünmez).
 */
public record EfektPayload(int tur, int entityId, float dx, float dz, int sure) implements CustomPacketPayload {
	public static final int TAKLA = 0;
	public static final int GIZLILIK = 1;
	/** Büyü atma: oyuncunun kendi istemcisinde birinci şahıs kol animasyonu (dx = yuva). */
	public static final int BUYU = 2;
	/** Görünmez birim gerçek görüşle açığa çıktı (yalnız açığa çıkaran takıma): sure tick boyunca çizilir. */
	public static final int ACIGA = 3;
	/**
	 * 3B model animasyonu ({@code champion/ModelAnimasyon} yollar; oyuncunun kendisi + onu görenler): dx = tetikleyici
	 * (0-3 yetenek yuvası, 4 düz vuruş, 5 geri çağırma, 8+ şampiyona özel), sure = klip süresi (tick; 0 = istemci veriden
	 * bulur, -1 = o tetikleyicinin klibini kes). Klibi istemcide şampiyonun model dosyası seçer.
	 */
	public static final int ANIMASYON = 4;

	public static final Type<EfektPayload> TYPE = new Type<>(Sampiyonlar.id("efekt"));
	public static final StreamCodec<ByteBuf, EfektPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, EfektPayload::tur,
			ByteBufCodecs.VAR_INT, EfektPayload::entityId,
			ByteBufCodecs.FLOAT, EfektPayload::dx,
			ByteBufCodecs.FLOAT, EfektPayload::dz,
			ByteBufCodecs.VAR_INT, EfektPayload::sure,
			EfektPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
