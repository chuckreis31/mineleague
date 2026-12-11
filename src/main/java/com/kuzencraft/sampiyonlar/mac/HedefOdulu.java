package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Hedef ödülleri (B6; LoL Objective Bounties, lol/ekonomi.json → hedefOdulu):
 * 14:00 sonrası takım değeri (altın+eşya) + kule/ejder farkı eşiği aşılınca gerideki takım için aktif olur (60 sn
 * minimum aktivasyon, koşul bitince 5 sn sönme, +%60'a kadar artış). Kule, ejder, Baron veya Gözcü alındığında
 * ek ödül gerideki takımın oyuncularına eşit dağıtılır.
 */
public final class HedefOdulu {
	private HedefOdulu() {}

	private static String aktifTakim;
	private static double artisOrani;
	private static int minBitis;
	private static int sonmeBitis = -1;

	private static JsonObject v() {
		return LolVeri.ekonomi().getAsJsonObject("hedefOdulu");
	}

	public static void sifirla() {
		aktifTakim = null;
		artisOrani = 0;
		minBitis = 0;
		sonmeBitis = -1;
	}

	// --- Public okuma metotları (ETKİ) ------------------------------------------------------------------

	/** Hedef ödüllerinin şu an açık olduğu gerideki takım ("mavi"/"kirmizi") ya da null. */
	public static String aktifTakim() {
		return aktifTakim;
	}

	/** Belirtilen hedef türü için aktif ödül miktarı (aktif değilse 0). */
	public static int odul(String tur) {
		if (aktifTakim == null) return 0;
		JsonObject o = v();
		if (!o.has(tur)) return 0;
		return (int) Math.round(o.get(tur).getAsDouble() * (1 + artisOrani));
	}

	// --- Güncelleme & dağıtım ---------------------------------------------------------------------------

	public static void tick(MinecraftServer server, int oyunTick) {
		if (oyunTick % 20 != 0) return;
		guncelle(server, oyunTick);
	}

	/** Durumu değerlendirir (testler de doğrudan çağırabilir). */
	public static void guncelle(MinecraftServer server, int oyunTick) {
		JsonObject o = v();
		double bas = o.get("baslangicDk").getAsDouble() * 60 * 20;
		if (oyunTick < bas) {
			sifirla();
			return;
		}
		double mD = Dukkan.takimDegeri(server, Takimlar.MAVI);
		double kD = Dukkan.takimDegeri(server, Takimlar.KIRMIZI);
		double ort = (mD + kD) / 2.0;
		double altinOran = ort <= 0 ? 0 : (mD - kD) / ort;
		int kuleFark = canliKule(Takimlar.MAVI) - canliKule(Takimlar.KIRMIZI);
		int ejderFark = Epikler.takimEjderSayisi(Takimlar.MAVI) - Epikler.takimEjderSayisi(Takimlar.KIRMIZI);

		double altinEsik = o.get("altinEsik").getAsDouble();
		double kuleEsik = o.get("kuleEsik").getAsDouble();
		double ejderEsik = o.get("ejderEsik").getAsDouble();

		boolean esikAsildi = Math.abs(altinOran) >= altinEsik || Math.abs(kuleFark) >= kuleEsik || Math.abs(ejderFark) >= ejderEsik;
		double maviSkor = (altinOran / altinEsik) + (kuleFark / kuleEsik) + (ejderFark / ejderEsik);
		String geride = null;
		double buyukluk = 0;
		if (esikAsildi && Math.abs(maviSkor) > o.get("skorEsik").getAsDouble()) {
			geride = maviSkor > 0 ? Takimlar.KIRMIZI : Takimlar.MAVI;
			buyukluk = Math.abs(maviSkor);
		}

		int yenilemeTick = (int) Math.round(o.get("yenileme").getAsDouble() * 20);
		int sonmeTick = (int) Math.round(o.get("sonme").getAsDouble() * 20);
		double maksArtis = o.get("enFazlaArtis").getAsDouble();

		if (geride != null) {
			if (!geride.equals(aktifTakim)) {
				aktifTakim = geride;
				minBitis = oyunTick + yenilemeTick;
				sonmeBitis = -1;
				Takimlar.duyurGoreli(server, geride, dost -> Component.translatable(
						dost ? "sampiyonlar.dukkan.hedef_odul_acildi.dost" : "sampiyonlar.dukkan.hedef_odul_acildi.rakip")
						.withStyle(ChatFormatting.GOLD));
			} else {
				sonmeBitis = -1;
			}
			artisOrani = Math.min(maksArtis, Math.max(0, (buyukluk - 1.0) * o.get("artisEgimi").getAsDouble()));
		} else if (aktifTakim != null && oyunTick >= minBitis) {
			if (sonmeBitis < 0) sonmeBitis = oyunTick + sonmeTick;
			if (oyunTick >= sonmeBitis) sifirla();
		}
	}

	private static int canliKule(String takim) {
		int n = 0;
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y.isAlive() && takim.equals(y.takim()) && y.tur() != VadiYapisi.Tur.INHIBITOR) n++;
		}
		return n;
	}

	/** Hedef alındığında gerideki takıma ödülü eşit dağıtır. */
	public static void odulVer(MinecraftServer server, String alanTakim, String tur) {
		if (alanTakim == null || !alanTakim.equals(aktifTakim)) return;
		int toplam = odul(tur);
		if (toplam <= 0) return;
		List<ServerPlayer> alanlar = new ArrayList<>();
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (alanTakim.equals(Takimlar.takimi(p))) alanlar.add(p);
		}
		if (alanlar.isEmpty()) return;
		int pay = Math.max(1, (int) Math.round((double) toplam / alanlar.size()));
		for (ServerPlayer p : alanlar) {
			Dukkan.altinVer(p, pay);
			p.sendSystemMessage(Component.translatable("sampiyonlar.dukkan.hedef_odul_alindi", pay).withStyle(ChatFormatting.GOLD));
		}
	}

	/** Yapı türü → hedef ödülü türü anahtarı (kule değilse null). */
	public static String yapiTuru(VadiYapisi.Tur tur) {
		return switch (tur) {
			case DIS -> "disKule";
			case IC -> "icKule";
			case INHIB_KULE, NEXUS_KULE -> "inhibKule";
			default -> null;
		};
	}

	static { MacDurumu.kaydet("HedefOdulu", MacDurumu.DUNYA, null, b -> sifirla(), b -> sifirla()); } // sıfırlama defteri
}
