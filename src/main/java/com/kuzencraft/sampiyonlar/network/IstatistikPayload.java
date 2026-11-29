package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci ({@code stat/IstatistikBilgisi}, değişince): alt paneldeki istatistik kutusu (Ar-Ge 17 A1, LoL).
 * Değerler LoL sırasıyla {@link #SAYI} tane: saldırı gücü, yetenek gücü, zırh, büyü direnci, saldırı hızı (×100),
 * yetenek hızı, kritik şansı (%), hareket hızı; bilinmeyen {@link #BILINMIYOR}.
 * @param kendi oyuncunun kendi değerleri
 * @param hedef incelenen birimin varlık kimliği (nişangahtaki / son bakılan; yoksa -1). Rakip yalnız görülürken gelir (sis).
 * @param hedefDegerleri incelenen birimin değerleri (hedef yoksa boş)
 */
public record IstatistikPayload(List<Integer> kendi, int hedef, List<Integer> hedefDegerleri) implements CustomPacketPayload {
	public static final int SAYI = 8;
	/** Bu birimde olmayan değer (minyonda yetenek gücü gibi). */
	public static final int BILINMIYOR = Integer.MIN_VALUE;
	/** Sıra: SG, YG, zırh, BD, SH, YH, kritik, HH. */
	public static final int SG = 0, YG = 1, ZIRH = 2, BD = 3, SH = 4, YH = 5, KRITIK = 6, HH = 7;

	public static final IstatistikPayload BOS = new IstatistikPayload(List.of(), -1, List.of());
	public static final Type<IstatistikPayload> TYPE = new Type<>(Sampiyonlar.id("istatistik"));
	public static final StreamCodec<ByteBuf, IstatistikPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(SAYI)), IstatistikPayload::kendi,
			ByteBufCodecs.VAR_INT, IstatistikPayload::hedef,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(SAYI)), IstatistikPayload::hedefDegerleri,
			IstatistikPayload::new);

	/** Kendi değerleri geldi mi? */
	public boolean aktif() {
		return kendi.size() == SAYI;
	}

	/** İncelenen birimin değerleri var mı? */
	public boolean hedefVar() {
		return hedef >= 0 && hedefDegerleri.size() == SAYI;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
