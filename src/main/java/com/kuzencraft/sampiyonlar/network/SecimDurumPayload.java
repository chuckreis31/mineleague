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
 */
public record SecimDurumPayload(int kalanSn, List<Satir> satirlar, boolean yasak, List<String> yasaklilar, List<Satir> rakipler,
		boolean sonlandirma, String takasGelen, String takasGiden, int takasKalan) implements CustomPacketPayload {
	/**
	 * @param sira   seçim numarası (1..10, iki takım birlikte; 0 = yok)
	 * @param sirada sırası şimdi mi (A12)
	 */
	public record Satir(String ad, String sampiyon, boolean kilitli, int sira, boolean sirada) {}

	public static final SecimDurumPayload BOS = new SecimDurumPayload(0, List.of(), false, List.of(), List.of(), false, "", "", 0);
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
		return new SecimDurumPayload(kalan, l, yasak, y, r, son, gelen, giden, ByteBufCodecs.VAR_INT.decode(b));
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
