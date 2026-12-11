package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: Tab skor tablosu (LoL'deki gibi oyuncu bazında). Saniyede bir, maç sürerken.
 * Her alıcıya ayrı hazırlanır: düşmanların ulti durumu ve altını gizlidir; seviye, CS ve eşyaları takımın son gördüğü
 * hâliyledir ({@code mac/SonGorulen}; maç sonunda altın açık, değerler güncel).
 */
public record TabloPayload(List<Satir> satirlar) implements CustomPacketPayload {
	public static final TabloPayload BOS = new TabloPayload(List.of());
	public static final Type<TabloPayload> TYPE = new Type<>(Sampiyonlar.id("tablo"));
	public static final StreamCodec<ByteBuf, TabloPayload> CODEC = StreamCodec.of(TabloPayload::yaz, TabloPayload::oku);

	/**
	 * Eşya yuvası sayısı: 6 eşya + 1 görev yuvası ({@link #GOREV_YUVASI}) + 1 totem (son dizin; {@code mac/Totemler.YUVA}).
	 */
	public static final int ESYA_YUVASI = 8;
	/**
	 * Görev yuvasının dizini (Ar-Ge 23 A16; LoL "Role Quest slot"): Alt rol görevi tamamlanınca çizme buraya taşınır, eşya
	 * yuvalarından biri boşalır. Görev tamamlanmadıysa hep boştur ({@code mac/Dukkan.gorevYuvasi()} ile aynı dizin).
	 */
	public static final int GOREV_YUVASI = 6;

	/**
	 * @param takim   0 mavi, 1 kırmızı
	 * @param seviye  düşmanınki, {@code minyon} ve {@code esyalar} ile birlikte son görüldüğü hâliyle
	 * @param oluSn   yeniden doğmaya kalan saniye (0 = canlı)
	 * @param altin   toplam kazanılan altın; -1 = gizli (düşman)
	 * @param ultiSn  ulti bekleme süresi (sn); 0 = hazır, -1 = gizli (düşman)
	 * @param esyalar eşya kimlikleri (boş metin = boş yuva), {@link #ESYA_YUVASI} adet
	 * @param odul    kapatma altını (ödül; 50'ye yuvarlı, 0 = yok)
	 * @param buyu1   sihirdar büyüsü (G yuvası; "" = bilinmiyor), herkese açık, bekleme süresi gönderilmez
	 * @param buyu2   sihirdar büyüsü (H yuvası)
	 */
	public record Satir(String ad, int takim, String sampiyon, int seviye, int oldurme, int olum, int asist, int minyon,
			int altin, int oluSn, int ultiSn, List<String> esyalar, String rol, int odul, String buyu1, String buyu2) {}

	private static void yaz(ByteBuf b, TabloPayload p) {
		ByteBufCodecs.VAR_INT.encode(b, p.satirlar.size());
		for (Satir s : p.satirlar) {
			ByteBufCodecs.STRING_UTF8.encode(b, s.ad);
			ByteBufCodecs.STRING_UTF8.encode(b, s.sampiyon);
			for (int v : new int[] {s.takim, s.seviye, s.oldurme, s.olum, s.asist, s.minyon, s.altin + 1, s.oluSn, s.ultiSn + 1}) {
				ByteBufCodecs.VAR_INT.encode(b, v);
			}
			ByteBufCodecs.VAR_INT.encode(b, s.esyalar.size());
			for (String e : s.esyalar) ByteBufCodecs.STRING_UTF8.encode(b, e);
			ByteBufCodecs.STRING_UTF8.encode(b, s.rol);
			ByteBufCodecs.VAR_INT.encode(b, s.odul);
			ByteBufCodecs.STRING_UTF8.encode(b, s.buyu1);
			ByteBufCodecs.STRING_UTF8.encode(b, s.buyu2);
		}
	}

	private static TabloPayload oku(ByteBuf b) {
		int n = ByteBufCodecs.VAR_INT.decode(b);
		List<Satir> l = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			String ad = ByteBufCodecs.STRING_UTF8.decode(b);
			String sampiyon = ByteBufCodecs.STRING_UTF8.decode(b);
			int[] v = new int[9];
			for (int j = 0; j < v.length; j++) v[j] = ByteBufCodecs.VAR_INT.decode(b);
			int m = ByteBufCodecs.VAR_INT.decode(b);
			List<String> esyalar = new ArrayList<>(m);
			for (int j = 0; j < m; j++) esyalar.add(ByteBufCodecs.STRING_UTF8.decode(b));
			String rol = ByteBufCodecs.STRING_UTF8.decode(b);
			int odul = ByteBufCodecs.VAR_INT.decode(b);
			String buyu1 = ByteBufCodecs.STRING_UTF8.decode(b);
			String buyu2 = ByteBufCodecs.STRING_UTF8.decode(b);
			l.add(new Satir(ad, v[0], sampiyon, v[1], v[2], v[3], v[4], v[5], v[6] - 1, v[7], v[8] - 1, esyalar, rol, odul, buyu1, buyu2));
		}
		return new TabloPayload(l);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
