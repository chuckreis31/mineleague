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
 * @param ek genişletilmiş panelin ({@code C}; Ar-Ge 23 A8) değerleri, {@link #EK_SAYI} tane, sıra {@link #EK_ADLARI}; yüzdeler
 *     ×10 (%12.5 → 125), yenilenmeler 5 sn'lik ×10, menzil ve düz değerler olduğu gibi
 */
public record IstatistikPayload(List<Integer> kendi, int hedef, List<Integer> hedefDegerleri, List<Integer> ek) implements CustomPacketPayload {
	public static final int SAYI = 8;
	/** Bu birimde olmayan değer (minyonda yetenek gücü gibi). */
	public static final int BILINMIYOR = Integer.MIN_VALUE;
	/** Sıra: SG, YG, zırh, BD, SH, YH, kritik, HH. */
	public static final int SG = 0, YG = 1, ZIRH = 2, BD = 3, SH = 4, YH = 5, KRITIK = 6, HH = 7;

	/**
	 * Genişletilmiş paneldeki statlar (yalnız motorda gerçekten olanlar): ad = {@code sampiyonlar.stat.<ad>} çevirisi;
	 * biçim: {@code %} yüzde (×10), {@code #} düz, {@code ~} 5 sn'lik yenilenme (×10).
	 */
	public static final String[] EK_ADLARI = {"olumculluk", "yuzdeZirhDelme", "buyuDelme", "yuzdeBuyuDelme", "canCalma", "tumCanCalma",
			"sebat", "menzil", "iyilestirmeGucu", "canYenilemeDuz", "manaYenilemeYuzde", "kritikHasari"};
	public static final String EK_BICIM = "#%#%%%%#%~~%";
	public static final int EK_SAYI = EK_ADLARI.length;

	public static final IstatistikPayload BOS = new IstatistikPayload(List.of(), -1, List.of(), List.of());
	public static final Type<IstatistikPayload> TYPE = new Type<>(Sampiyonlar.id("istatistik"));
	public static final StreamCodec<ByteBuf, IstatistikPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(SAYI)), IstatistikPayload::kendi,
			ByteBufCodecs.VAR_INT, IstatistikPayload::hedef,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(SAYI)), IstatistikPayload::hedefDegerleri,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(EK_SAYI)), IstatistikPayload::ek,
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
