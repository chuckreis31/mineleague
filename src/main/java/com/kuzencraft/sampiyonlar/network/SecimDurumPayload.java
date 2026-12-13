package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: maçtaki şampiyon seçimi (yarım saniyede bir ve her değişiklikte; {@code Mac.secimDurumu}).
 * @param kalanSn seçimin (sıralı seçimde şimdiki turun, son hazırlıkta onun) bitmesine kalan süre
 * @param satirlar takım arkadaşların (kendin dahil), seçim sırasıyla: ad, ön seçim ya da kilitli şampiyon (boş = henüz yok),
 *                 kilitledi mi; yasaklama aşamasında bunun yerine ön yasak / kilitli yasak
 * @param yasak    yasaklama aşamasında mı
 * @param yasaklilar iki takımın uygulanmış yasakları (seçimde kapalı şampiyonlar)
 * @param rakipler rakip takım (A13): şampiyon yalnız kilitlediyse ya da sırası gelmişken üzerinde durduğu (LoL); yoksa boş
 * @param sonlandirma seçim turları bitti, son hazırlık (LoL Finalization: takas)
 * @param takasGelen bu oyuncuya takas isteyen takım arkadaşı (A14; "" = yok)
 * @param takasGiden bu oyuncunun takas istediği takım arkadaşı ("" = yok)
 * @param takasKalan gelen (yoksa giden) isteğin kalan saniyesi
 * @param aram     ARAM seçimi (Ar-Ge 26 aşama 4d, {@code mac/AramSecimi}): yasak/sıra yok, rakip görünmez; {@code sonlandirma} = son hazırlık
 * @param kartlar  ARAM: bu oyuncuya gelen kartlar (şampiyon kimlikleri)
 * @param kulube   ARAM: takımın kulübesi (şampiyon + bu oyuncu için durumu)
 * @param aramBekleme ARAM: bu oyuncunun bir sonraki geçişine kalan saniye (0 = serbest)
 */
public record SecimDurumPayload(int kalanSn, List<Satir> satirlar, boolean yasak, List<String> yasaklilar, List<Satir> rakipler,
		boolean sonlandirma, String takasGelen, String takasGiden, int takasKalan, boolean aram, List<String> kartlar, List<Kart> kulube,
		int aramBekleme) implements CustomPacketPayload {
	/**
	 * @param sira   seçim numarası (1..10, iki takım birlikte; 0 = yok)
	 * @param sirada sırası şimdi mi (A12)
	 */
	public record Satir(String ad, String sampiyon, boolean kilitli, int sira, boolean sirada) {}

	/** ARAM kulübesindeki şampiyon: {@link #SERBEST} alınabilir, {@link #KILITLI} takım arkadaşının kartı (son hazırlıkta açılır), {@link #BEKLIYOR} yeni bırakıldı. */
	public record Kart(String sampiyon, int durum) {
		public static final int SERBEST = 0, KILITLI = 1, BEKLIYOR = 2;
	}

	public static final SecimDurumPayload BOS = new SecimDurumPayload(0, List.of(), false, List.of(), List.of(), false, "", "", 0, false, List.of(), List.of(), 0);
	public static final Type<SecimDurumPayload> TYPE = new Type<>(Sampiyonlar.id("secim_durum"));
	public static final StreamCodec<ByteBuf, SecimDurumPayload> CODEC = StreamCodec.of(SecimDurumPayload::yaz, SecimDurumPayload::oku);

	private static void yaz(ByteBuf b, SecimDurumPayload p) {
		ByteBufCodecs.VAR_INT.encode(b, p.kalanSn);
		satirYaz(b, p.satirlar);
		ByteBufCodecs.BOOL.encode(b, p.yasak);
		ByteBufCodecs.VAR_INT.encode(b, p.yasaklilar.size());
		for (String y : p.yasaklilar) ByteBufCodecs.stringUtf8(64).encode(b, y);
		satirYaz(b, p.rakipler);
		ByteBufCodecs.BOOL.encode(b, p.sonlandirma);
		ByteBufCodecs.stringUtf8(64).encode(b, p.takasGelen);
		ByteBufCodecs.stringUtf8(64).encode(b, p.takasGiden);
		ByteBufCodecs.VAR_INT.encode(b, p.takasKalan);
		ByteBufCodecs.BOOL.encode(b, p.aram);
		ByteBufCodecs.VAR_INT.encode(b, p.kartlar.size());
		for (String k : p.kartlar) ByteBufCodecs.stringUtf8(64).encode(b, k);
		ByteBufCodecs.VAR_INT.encode(b, p.kulube.size());
		for (Kart k : p.kulube) {
			ByteBufCodecs.stringUtf8(64).encode(b, k.sampiyon);
			ByteBufCodecs.VAR_INT.encode(b, k.durum);
		}
		ByteBufCodecs.VAR_INT.encode(b, p.aramBekleme);
	}

	private static SecimDurumPayload oku(ByteBuf b) {
		int kalan = ByteBufCodecs.VAR_INT.decode(b);
		List<Satir> l = satirOku(b);
		boolean yasak = ByteBufCodecs.BOOL.decode(b);
		int m = Math.min(20, ByteBufCodecs.VAR_INT.decode(b));
		List<String> y = new ArrayList<>();
		for (int i = 0; i < m; i++) y.add(ByteBufCodecs.stringUtf8(64).decode(b));
		List<Satir> r = satirOku(b);
		boolean son = ByteBufCodecs.BOOL.decode(b);
		String gelen = ByteBufCodecs.stringUtf8(64).decode(b), giden = ByteBufCodecs.stringUtf8(64).decode(b);
		int takasKalan = ByteBufCodecs.VAR_INT.decode(b);
		boolean aram = ByteBufCodecs.BOOL.decode(b);
		int kn = Math.min(8, ByteBufCodecs.VAR_INT.decode(b));
		List<String> kartlar = new ArrayList<>();
		for (int i = 0; i < kn; i++) kartlar.add(ByteBufCodecs.stringUtf8(64).decode(b));
		int un = Math.min(32, ByteBufCodecs.VAR_INT.decode(b));
		List<Kart> kulube = new ArrayList<>();
		for (int i = 0; i < un; i++) kulube.add(new Kart(ByteBufCodecs.stringUtf8(64).decode(b), ByteBufCodecs.VAR_INT.decode(b)));
		return new SecimDurumPayload(kalan, l, yasak, y, r, son, gelen, giden, takasKalan, aram, kartlar, kulube, ByteBufCodecs.VAR_INT.decode(b));
	}

	private static void satirYaz(ByteBuf b, List<Satir> l) {
		ByteBufCodecs.VAR_INT.encode(b, l.size());
		for (Satir s : l) {
			ByteBufCodecs.stringUtf8(64).encode(b, s.ad);
			ByteBufCodecs.stringUtf8(64).encode(b, s.sampiyon);
			ByteBufCodecs.BOOL.encode(b, s.kilitli);
			ByteBufCodecs.VAR_INT.encode(b, s.sira);
			ByteBufCodecs.BOOL.encode(b, s.sirada);
		}
	}

	private static List<Satir> satirOku(ByteBuf b) {
		int n = Math.min(10, ByteBufCodecs.VAR_INT.decode(b));
		List<Satir> l = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			l.add(new Satir(ByteBufCodecs.stringUtf8(64).decode(b), ByteBufCodecs.stringUtf8(64).decode(b), ByteBufCodecs.BOOL.decode(b),
					ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.BOOL.decode(b)));
		}
		return l;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
