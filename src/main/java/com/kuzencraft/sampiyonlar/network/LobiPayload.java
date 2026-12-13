package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: takım seçme lobisinin durumu ({@code mac/Lobi}). Lobi açıkken yalnız değişince gönderilir
 * ({@link DegisinceGonder}); lobi kapanınca bir kez {@link #KAPALI} (istemcide ekran kapanır).
 * @param acik       lobi açık mı (false = ekranı kapat, durumu sil)
 * @param ekraniAc   ekranı şimdi aç (lobi açılışı, sonradan giriş, {@code /vadi lobi}); düzenli güncellemede false
 * @param yetkili    alıcı yönetici mi (bot ekle/çıkar/doldur, taşı, başlat, iptal tuşları; sunucu yine denetler)
 * @param satirlar   çevrimiçi oyuncular: ad, bölüm ({@link #MAVI}, {@link #KIRMIZI}, {@link #IZLEYICI}), bot mu, rol
 *                   ({@code mac/Roller} kimliği; takımsızda ya da rolsüzde boş)
 * @param gelenIstek alıcıya yer değiştirme isteği gönderenin adı (boş = yok); {@code gelenKalanSn} kalan süre
 * @param gidenIstek alıcının yer değiştirme isteği gönderdiği oyuncu (boş = yok); {@code gidenKalanSn} kalan süre
 * @param mesaj      son işlemin sonucu ({@code Ceviri.kod}; boş = yok), birkaç saniye durur; {@code mesajHata} kırmızı mı
 * @param harita     seçili harita kimliği (Ar-Ge 26 aşama 4d; yönetici {@code LobiIslemPayload.HARITA} ile değiştirir)
 * @param haritalar  bilinen haritalar (kimlikler)
 * @param mod        bir sonraki maçın modu ({@code mac/MacModu} kimliği; yönetici {@code LobiIslemPayload.MOD} ile değiştirir)
 */
public record LobiPayload(boolean acik, boolean ekraniAc, boolean yetkili, List<Satir> satirlar, String gelenIstek, int gelenKalanSn,
		String gidenIstek, int gidenKalanSn, String mesaj, boolean mesajHata, String harita, List<String> haritalar, String mod)
		implements CustomPacketPayload {
	public static final int MAVI = 0, KIRMIZI = 1, IZLEYICI = 2;
	/** Satır sınırı (çözerken; sunucuda oyuncu sayısı bundan azdır). */
	private static final int AZAMI_SATIR = 128;

	public record Satir(String ad, int bolum, boolean bot, String rol) {}

	public static final LobiPayload KAPALI = new LobiPayload(false, false, false, List.of(), "", 0, "", 0, "", false, "", List.of(), "klasik");
	public static final Type<LobiPayload> TYPE = new Type<>(Sampiyonlar.id("lobi"));
	public static final StreamCodec<ByteBuf, LobiPayload> CODEC = StreamCodec.of(LobiPayload::yaz, LobiPayload::oku);

	/** Aynı durum, ekranı açarak. */
	public LobiPayload acarak() {
		return new LobiPayload(acik, true, yetkili, satirlar, gelenIstek, gelenKalanSn, gidenIstek, gidenKalanSn, mesaj, mesajHata, harita, haritalar, mod);
	}

	private static void yaz(ByteBuf b, LobiPayload p) {
		ByteBufCodecs.BOOL.encode(b, p.acik);
		ByteBufCodecs.BOOL.encode(b, p.ekraniAc);
		ByteBufCodecs.BOOL.encode(b, p.yetkili);
		ByteBufCodecs.VAR_INT.encode(b, p.satirlar.size());
		for (Satir s : p.satirlar) {
			ByteBufCodecs.stringUtf8(64).encode(b, s.ad);
			ByteBufCodecs.VAR_INT.encode(b, s.bolum);
			ByteBufCodecs.BOOL.encode(b, s.bot);
			ByteBufCodecs.stringUtf8(16).encode(b, s.rol);
		}
		ByteBufCodecs.stringUtf8(64).encode(b, p.gelenIstek);
		ByteBufCodecs.VAR_INT.encode(b, p.gelenKalanSn);
		ByteBufCodecs.stringUtf8(64).encode(b, p.gidenIstek);
		ByteBufCodecs.VAR_INT.encode(b, p.gidenKalanSn);
		ByteBufCodecs.stringUtf8(512).encode(b, p.mesaj);
		ByteBufCodecs.BOOL.encode(b, p.mesajHata);
		ByteBufCodecs.stringUtf8(64).encode(b, p.harita);
		ByteBufCodecs.VAR_INT.encode(b, p.haritalar.size());
		for (String h : p.haritalar) ByteBufCodecs.stringUtf8(64).encode(b, h);
		ByteBufCodecs.stringUtf8(16).encode(b, p.mod);
	}

	private static LobiPayload oku(ByteBuf b) {
		boolean acik = ByteBufCodecs.BOOL.decode(b);
		boolean ac = ByteBufCodecs.BOOL.decode(b);
		boolean yetkili = ByteBufCodecs.BOOL.decode(b);
		int n = ByteBufCodecs.VAR_INT.decode(b);
		if (n < 0 || n > AZAMI_SATIR) throw new IllegalArgumentException("lobi satır sayısı: " + n);
		List<Satir> l = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			l.add(new Satir(ByteBufCodecs.stringUtf8(64).decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.BOOL.decode(b),
					ByteBufCodecs.stringUtf8(16).decode(b)));
		}
		String gelen = ByteBufCodecs.stringUtf8(64).decode(b);
		int gelenSn = ByteBufCodecs.VAR_INT.decode(b);
		String giden = ByteBufCodecs.stringUtf8(64).decode(b);
		int gidenSn = ByteBufCodecs.VAR_INT.decode(b);
		String mesaj = ByteBufCodecs.stringUtf8(512).decode(b);
		boolean hata = ByteBufCodecs.BOOL.decode(b);
		String harita = ByteBufCodecs.stringUtf8(64).decode(b);
		int hn = ByteBufCodecs.VAR_INT.decode(b);
		if (hn < 0 || hn > 32) throw new IllegalArgumentException("lobi harita sayısı: " + hn);
		List<String> haritalar = new ArrayList<>(hn);
		for (int i = 0; i < hn; i++) haritalar.add(ByteBufCodecs.stringUtf8(64).decode(b));
		return new LobiPayload(acik, ac, yetkili, l, gelen, gelenSn, giden, gidenSn, mesaj, hata, harita, haritalar, ByteBufCodecs.stringUtf8(16).decode(b));
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
