package com.kuzencraft.sampiyonlar.client.efekt;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.client.GorunumAyari;
import com.kuzencraft.sampiyonlar.client.VurusHissi;
import com.kuzencraft.sampiyonlar.network.SavasSayisiPayload;
import com.kuzencraft.sampiyonlar.network.VurusPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Uçan savaş sayıları (Ar-Ge 23 A4), istemci: sunucudan ({@code stat/SavasSayilari}) gelen olaylar {@link EfektMotoru}'na
 * yazı efekti olur. Renkler: fiziksel turuncu, büyü mor, gerçek beyaz, iyileşme yeşil ("+"); kritik büyük ve "!" işaretli
 * (vuruş hissinin {@code KRITIK} sonucundan: yalnız vurana gelir). Alınan hasar "-" önekli, biraz küçük.
 * <p>
 * Ar-Ge 27 (sorun 7; sayılar {@code gorunum.json → savasSayilari → mc*}): aynı hedef + aynı tür (+ kritik / alınan) kısa
 * pencerede ({@code mcBirlesmeTick}) gelen vuruşlar tek sayıda toplanır, sayı büyüyerek güncellenir; ekranda aynı anda en
 * çok {@code mcEnCok} yazı (dolunca en küçük / en eski yazının yeri yeni sayıya geçer); boy ekranda sabit (uzaklıktan
 * bağımsız), miktarla küçük-büyük, kritik belirgin; yana kayma hedef başına sırayla (0, +1, -1, +2, -2), rastgele değil.
 * Aç/kapa: {@code GorunumAyari.savasYazilari}.
 */
public final class SavasYazilari {
	public static final int FIZIKSEL = 0xFF9A3C, BUYU = 0xB884FF, GERCEK = 0xFFFFFF, IYILESME = 0x5CE65C, KRITIK = 0xFF5A1E;
	private static final JsonObject AYAR = com.kuzencraft.sampiyonlar.stat.BirimGorunumu.ayar().getAsJsonObject("savasSayilari");
	private static final int OMUR = AYAR.get("omurTick").getAsInt();
	private static final int BIRLESME = AYAR.get("mcBirlesmeTick").getAsInt(), EN_COK = AYAR.get("mcEnCok").getAsInt();
	private static final float BOY = AYAR.get("mcBoy").getAsFloat(), EN_KUCUK = AYAR.get("mcEnKucukOlcek").getAsFloat(),
			EN_BUYUK = AYAR.get("mcEnBuyukOlcek").getAsFloat(), ORTA = AYAR.get("mcOrtaMiktar").getAsFloat(),
			KRITIK_OLCEK = AYAR.get("mcKritikOlcek").getAsFloat(), ALDIM_OLCEK = AYAR.get("mcAldimOlcek").getAsFloat(),
			YAN_ADIM = AYAR.get("mcYanAdim").getAsFloat(), YUKSELME = AYAR.get("mcYukselme").getAsFloat();
	/** Yana kayma sırası (yazı boyu × {@code mcYanAdim} katı). */
	private static final int[] YAN = {0, 1, -1, 2, -2};

	private static int sonVurus = -1;
	/** Testler için: gelen olaylar ("metin@renk", birleştirmeden önce; sunucunun gönderdiği tek tek sayılar). */
	public static final List<String> SON = new ArrayList<>();
	/** Canlı (ekrandaki) yazılar; en çok {@code mcEnCok}. */
	private static final List<Yazi> CANLI = new ArrayList<>();
	/** Hedef başına sıradaki yana kayma yuvası. */
	private static final Map<Integer, Integer> YUVA = new HashMap<>();

	private SavasYazilari() {}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(SavasSayisiPayload.TYPE, (p, ctx) -> geldi(p));
	}

	public static boolean acik() {
		return GorunumAyari.get().savasYazilari;
	}

	/** Aç/kapa ve hatırla ({@code GorunumAyari}). */
	public static void degistir() {
		GorunumAyari.get().savasYazilari = !acik();
		GorunumAyari.kaydet();
	}

	/** Testler: ayarı diske yazmadan değiştir. */
	public static void ayarla(boolean a) {
		GorunumAyari.get().savasYazilari = a;
	}

	/** Testler: ekrandaki (canlı) yazıların metinleri ("metin@renk"). */
	public static List<String> canli() {
		List<String> l = new ArrayList<>();
		for (Yazi y : CANLI) if (y.canli()) l.add(y.metin + "@" + Integer.toHexString(y.rgb));
		return l;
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
		CANLI.removeIf(y -> !y.canli());
		for (SavasSayisiPayload.Olay o : p.olaylar()) {
			Entity e = mc.level.getEntity(o.hedef());
			Vec3 yer = e != null ? e.position().add(0, e.getBbHeight() * 0.6, 0) : new Vec3(o.x(), o.y(), o.z());
			boolean kritik = !o.aldim() && o.tur() == SavasSayisiPayload.FIZIKSEL && o.hedef() == kritikHedef;
			int renk = switch (o.tur()) {
				case SavasSayisiPayload.BUYU -> BUYU;
				case SavasSayisiPayload.GERCEK -> GERCEK;
				case SavasSayisiPayload.IYILESME -> IYILESME;
				default -> kritik ? KRITIK : FIZIKSEL;
			};
			SON.add(metin(o.tur(), o.aldim(), kritik, o.miktar()) + "@" + Integer.toHexString(renk));
			ekle(o.hedef(), o.tur(), o.aldim(), kritik, o.miktar(), yer, renk);
		}
	}

	private static String metin(int tur, boolean aldim, boolean kritik, int miktar) {
		String m = tur == SavasSayisiPayload.IYILESME ? "+" + miktar : aldim ? "-" + miktar : String.valueOf(miktar);
		return kritik ? m + "!" : m;
	}

	/**
	 * Bir sayı: aynı anahtarlı canlı yazı pencere içindeyse ona eklenir; değilse yeni yazı (yer yoksa en zayıf yazının yeri).
	 * Paket alıcısı ve testler çağırır.
	 */
	public static void ekle(int hedef, int tur, boolean aldim, boolean kritik, int miktar, Vec3 yer, int renk) {
		CANLI.removeIf(y -> !y.canli());
		for (Yazi y : CANLI) {
			if (y.hedef == hedef && y.tur == tur && y.aldim == aldim && y.kritik == kritik && y.yas - y.guncel <= BIRLESME) {
				y.miktar += miktar;
				y.metin = metin(tur, aldim, kritik, y.miktar);
				y.guncel = y.yas;
				y.p = yer;
				y.olcek = olcek(y.miktar, kritik, aldim);
				// Büyüyerek güncellenir: kısa vuruş hissi yeniden, ömür yenilenir (yükselme sürer)
				y.vurgu = y.yas;
				y.omur = Math.max(y.omur, y.yas + OMUR * 2 / 3);
				birlesen++;
				return;
			}
		}
		Yazi y;
		if (CANLI.size() >= EN_COK) {
			// En zayıf: küçük ve yaşlı (kritik korunur)
			y = CANLI.get(0);
			double enAz = Double.MAX_VALUE;
			for (Yazi a : CANLI) {
				double puan = a.miktar * (a.kritik ? 3 : 1) * (1.15 - a.yas / (double) Math.max(1, a.omur));
				if (puan < enAz) {
					enAz = puan;
					y = a;
				}
			}
			y.yas = 0;
			y.omur = OMUR;
			dusen++;
		} else {
			y = new Yazi();
			CANLI.add(y);
			EfektMotoru.ekle(y);
		}
		int yuva = YUVA.merge(hedef, 1, Integer::sum) - 1;
		if (YUVA.size() > 256) YUVA.clear();
		y.hedef = hedef;
		y.tur = tur;
		y.aldim = aldim;
		y.kritik = kritik;
		y.miktar = miktar;
		y.metin = metin(tur, aldim, kritik, miktar);
		y.rgb = renk;
		y.p = yer;
		y.olcek = olcek(miktar, kritik, aldim);
		y.yan = YAN[yuva % YAN.length];
		y.guncel = 0;
		y.vurgu = 0;
	}

	/** Testler: birleşen ve yer açmak için düşen yazı sayısı (birikir). */
	public static int birlesen, dusen;

	/** Miktara göre boy: {@code mcOrtaMiktar} = 1, logaritmik, [mcEnKucukOlcek, mcEnBuyukOlcek]; kritik ve alınan çarpanlı. */
	static float olcek(int miktar, boolean kritik, boolean aldim) {
		double l = Math.log(Math.max(1, miktar) / ORTA) / Math.log(2);
		float o = (float) Math.max(EN_KUCUK, Math.min(EN_BUYUK, 1 + 0.16 * l));
		if (kritik) o *= KRITIK_OLCEK;
		if (aldim) o *= ALDIM_OLCEK;
		return o;
	}

	/** Testler: canlı yazıları ve hedef yuvalarını sil. */
	public static void temizle() {
		for (Yazi y : CANLI) y.omur = Math.min(y.omur, y.yas);
		CANLI.clear();
		YUVA.clear();
	}

	/** Yükselip kayan, sonra sönen sayı; boyu ekranda sabit ({@link GostergeYerlesimi#yaziK}). */
	static final class Yazi extends EfektMotoru.Efekt {
		Vec3 p = Vec3.ZERO;
		String metin = "";
		int rgb, hedef, tur, miktar, yan, guncel, vurgu;
		boolean aldim, kritik;
		float olcek = 1;

		Yazi() {
			super(0, OMUR);
		}

		@Override
		void ciz(Ciz c) {
			float o = oran(c);
			float sonme = o < 0.6F ? 1 : 1 - (o - 0.6F) / 0.4F;
			int alfa = Math.round(255 * sonme);
			if (alfa < 10) return;
			GostergeYerlesimi.kare(c);
			double z = GostergeYerlesimi.derinlik(c, p);
			if (z < 0.3) return;
			// İlk anda (ve her birleşmede) büyük çıkar, sonra normal boya iner
			float vurus = Math.max(0, 1 - (t(c) - vurgu) / 5F);
			float k = GostergeYerlesimi.yaziK(z, BOY * olcek * (1 + 0.3F * vurus));
			// Ekranda: yuvasına göre yana, ömrü boyunca yukarı (harf boyu katı)
			double harf = 8 * k;
			Vec3 yer = p.add(GostergeYerlesimi.sag.scale(yan * YAN_ADIM * harf * 2.2))
					.add(GostergeYerlesimi.yukari.scale(YUKSELME * harf * Math.sqrt(t(c) / (double) OMUR)));
			GostergeYerlesimi.yazi(c, yer, Component.literal(metin).getVisualOrderText(), alfa << 24 | rgb, k, 0, true);
		}
	}
}
