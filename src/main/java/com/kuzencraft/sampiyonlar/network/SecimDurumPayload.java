package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: maçtaki şampiyon seçimi (yarım saniyede bir ve her değişiklikte). Sadece kendi takımın görünür.
 * @param kalanSn seçimin bitmesine kalan süre
 * @param satirlar takım arkadaşların (kendin dahil): ad, ön seçim ya da kilitli şampiyon (boş = henüz yok), kilitledi mi;
 *                 yasaklama aşamasında bunun yerine ön yasak / kilitli yasak
 * @param yasak    yasaklama aşamasında mı
 * @param yasaklilar iki takımın uygulanmış yasakları (seçimde kapalı şampiyonlar)
 */
public record SecimDurumPayload(int kalanSn, List<Satir> satirlar, boolean yasak, List<String> yasaklilar) implements CustomPacketPayload {
	public record Satir(String ad, String sampiyon, boolean kilitli) {}

	public static final SecimDurumPayload BOS = new SecimDurumPayload(0, List.of(), false, List.of());
	public static final Type<SecimDurumPayload> TYPE = new Type<>(Sampiyonlar.id("secim_durum"));
	public static final StreamCodec<ByteBuf, SecimDurumPayload> CODEC = StreamCodec.of(SecimDurumPayload::yaz, SecimDurumPayload::oku);

	private static void yaz(ByteBuf b, SecimDurumPayload p) {
		ByteBufCodecs.VAR_INT.encode(b, p.kalanSn);
		ByteBufCodecs.VAR_INT.encode(b, p.satirlar.size());
		for (Satir s : p.satirlar) {
			ByteBufCodecs.stringUtf8(64).encode(b, s.ad);
			ByteBufCodecs.stringUtf8(64).encode(b, s.sampiyon);
			ByteBufCodecs.BOOL.encode(b, s.kilitli);
		}
		ByteBufCodecs.BOOL.encode(b, p.yasak);
		ByteBufCodecs.VAR_INT.encode(b, p.yasaklilar.size());
		for (String y : p.yasaklilar) ByteBufCodecs.stringUtf8(64).encode(b, y);
	}

	private static SecimDurumPayload oku(ByteBuf b) {
		int kalan = ByteBufCodecs.VAR_INT.decode(b);
		int n = Math.min(10, ByteBufCodecs.VAR_INT.decode(b));
		List<Satir> l = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			l.add(new Satir(ByteBufCodecs.stringUtf8(64).decode(b), ByteBufCodecs.stringUtf8(64).decode(b), ByteBufCodecs.BOOL.decode(b)));
		}
		boolean yasak = ByteBufCodecs.BOOL.decode(b);
		int m = Math.min(20, ByteBufCodecs.VAR_INT.decode(b));
		List<String> y = new ArrayList<>();
		for (int i = 0; i < m; i++) y.add(ByteBufCodecs.stringUtf8(64).decode(b));
		return new SecimDurumPayload(kalan, l, yasak, y);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
