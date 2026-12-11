package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.client.VurusHissi;
import com.kuzencraft.sampiyonlar.network.SavasSayisiPayload;
import com.kuzencraft.sampiyonlar.network.VurusPayload;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Uçan savaş sayıları (Ar-Ge 23 A4), istemci: sunucudan ({@code stat/SavasSayilari}) gelen olaylar {@link EfektMotoru}'na
 * altın yazısı düzeninde yazı efekti olur. Renkler: fiziksel turuncu, büyü mor, gerçek beyaz, iyileşme yeşil ("+"); kritik
 * büyük ve "!" işaretli (vuruş hissinin {@code KRITIK} sonucundan: yalnız vurana gelir). Alınan hasar "-" önekli, biraz küçük.
 * İstemci ayarı: {@code config/sampiyonlar_savas_sayilari.txt} ("0" = kapalı), {@link #degistir}.
 */
public final class SavasYazilari {
	public static final int FIZIKSEL = 0xFF9A3C, BUYU = 0xB884FF, GERCEK = 0xFFFFFF, IYILESME = 0x5CE65C, KRITIK = 0xFF5A1E;
	private static final int OMUR = com.kuzencraft.sampiyonlar.stat.BirimGorunumu.ayar().getAsJsonObject("savasSayilari").get("omurTick").getAsInt();

	private static Boolean acik;
	private static int sonVurus = -1;
	/** Testler için: son eklenen yazılar ("metin@renk"). */
	public static final List<String> SON = new ArrayList<>();

	private SavasYazilari() {}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(SavasSayisiPayload.TYPE, (p, ctx) -> geldi(p));
	}

	public static boolean acik() {
		if (acik == null) {
			acik = true;
			try {
				Path d = dosya();
				if (Files.exists(d)) acik = !"0".equals(Files.readString(d, StandardCharsets.UTF_8).trim());
			} catch (IOException ignored) {
				// okunamazsa varsayılan: açık
			}
		}
		return acik;
	}

	/** Aç/kapa ve hatırla (tuş/ayar ekranı bağlanınca buradan). */
	public static void degistir() {
		acik = !acik();
		try {
			Files.writeString(dosya(), acik ? "1" : "0", StandardCharsets.UTF_8);
		} catch (IOException e) {
			Sampiyonlar.LOGGER.warn("sampiyonlar_savas_sayilari.txt yazılamadı", e);
		}
	}

	/** Testler: ayarı dosyaya yazmadan değiştir. */
	public static void ayarla(boolean a) {
		acik = a;
	}

	private static Path dosya() {
		return FabricLoader.getInstance().getConfigDir().resolve("sampiyonlar_savas_sayilari.txt");
	}

	static void geldi(SavasSayisiPayload p) {
		if (!acik()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		// Kritik: bu paketten önce gelen vuruş hissi KRITIK ve aynı hedef (sunucu vuruş hissini hasardan hemen sonra, sayıları
		// tick sonunda yollar)
		boolean yeniVurus = VurusHissi.sayac != sonVurus;
		sonVurus = VurusHissi.sayac;
		int kritikHedef = yeniVurus && VurusHissi.sonSonuc == VurusPayload.KRITIK ? VurusHissi.sonHedef : -1;
		if (SON.size() > 64) SON.clear();
		int sira = 0;
		for (SavasSayisiPayload.Olay o : p.olaylar()) {
			Entity e = mc.level.getEntity(o.hedef());
			Vec3 yer = e != null ? e.position().add(0, e.getBbHeight() * 0.85, 0) : new Vec3(o.x(), o.y(), o.z());
			boolean kritik = !o.aldim() && o.tur() == SavasSayisiPayload.FIZIKSEL && o.hedef() == kritikHedef;
			int renk = switch (o.tur()) {
				case SavasSayisiPayload.BUYU -> BUYU;
				case SavasSayisiPayload.GERCEK -> GERCEK;
				case SavasSayisiPayload.IYILESME -> IYILESME;
				default -> kritik ? KRITIK : FIZIKSEL;
			};
			String metin = o.tur() == SavasSayisiPayload.IYILESME ? "+" + o.miktar() : o.aldim() ? "-" + o.miktar() : String.valueOf(o.miktar());
			if (kritik) metin = metin + "!";
			float olcek = kritik ? 1.45F : o.aldim() ? 0.8F : 1F;
			// Aynı tick'teki sayılar üst üste binmesin: sırayla yana kaydır
			double yan = (sira++ % 3 - 1) * 0.35 + (java.util.concurrent.ThreadLocalRandom.current().nextDouble() - 0.5) * 0.3;
			EfektMotoru.ekle(new Yazi(yer, metin, renk, olcek, yan));
			SON.add(metin + "@" + Integer.toHexString(renk));
		}
	}

	/** Yükselip kayan, sonra sönen sayı (altın yazısının düzeni). */
	static final class Yazi extends EfektMotoru.Efekt {
		final Vec3 p;
		final String metin;
		final int rgb;
		final float olcek;
		final double yan;

		Yazi(Vec3 p, String metin, int rgb, float olcek, double yan) {
			super(0, OMUR);
			this.p = p;
			this.metin = metin;
			this.rgb = rgb;
			this.olcek = olcek;
			this.yan = yan;
		}

		@Override
		void ciz(Ciz c) {
			float o = oran(c);
			float sonme = o < 0.55F ? 1 : 1 - (o - 0.55F) / 0.45F;
			int alfa = Math.round(255 * sonme);
			if (alfa < 10) return;
			// İlk anda büyük çıkar (vuruş hissi), sonra normal boya iner; yana kayar, yükselir
			float buyu = olcek * (0.85F + 0.45F * Math.max(0, 1 - o * 6));
			Vec3 bakis = p.subtract(c.kamera);
			Vec3 sag = new Vec3(-bakis.z, 0, bakis.x);
			sag = sag.lengthSqr() < 1.0E-6 ? Vec3.ZERO : sag.normalize();
			c.yazi(p.add(sag.scale(yan * (0.4 + o))).add(0, 0.8 * Math.sqrt(o), 0), metin, alfa << 24 | rgb, buyu);
		}
	}
}
