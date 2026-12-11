package com.kuzencraft.sampiyonlar.stat;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * LoL deneyim (TP) kuralları. Sihirdar Vadisi'nde zamanla kendiliğinden TP gelmez; TP yalnızca:
 * <ul>
 *   <li><b>minyon ölümü</b> — son vuruş gerekmez, yakındaki (1500 birim) dost şampiyonlar paylaşır,</li>
 *   <li><b>şampiyon öldürme/asist</b> — öldüren + asistçiler + yakındaki (1600 birim) dostlar,</li>
 *   <li><b>orman canavarı</b> (Faz 3E) — tamamı öldürene.</li>
 * </ul>
 * Sayılar {@code lol_degerleri.json → deneyim}.
 */
public final class Deneyim {
	private Deneyim() {}

	/**
	 * Bir minyonun ölümünde kişi başı TP. Tek başına %100; paylaşınca toplam ×1.3 eşit bölünür
	 * (2 kişi %65, 3 kişi %43.3, 4 kişi %32.5, 5 kişi %26).
	 * @param tur yakin | buyucu | kusatma | super
	 */
	public static double minyonPayi(String tur, int kisi) {
		if (kisi <= 0) return 0;
		double taban = LolVeri.deneyim("minyon." + tur);
		return kisi == 1 ? taban : taban * LolVeri.deneyim("minyonPaylasimCarpani") / kisi;
	}

	/**
	 * Şampiyon öldürmede bir alıcının TP'si. Tek alıcı: 42→990, paylaşımda toplam 27.97→891 eşit bölünür
	 * (kurbanın seviyesine göre; wiki ara değerleri vermediği için doğrusal). Seviye farkı: ilk tam seviyeden sonraki
	 * her fark için ±%20, en az %40.
	 */
	public static double sampiyonPayi(int kurbanSeviye, int alanSeviye, int kisi) {
		if (kisi <= 0) return 0;
		String ad = kisi == 1 ? "sampiyonTek" : "sampiyonPaylasim";
		double toplam = LolVeri.seviyeArasi(LolVeri.deneyimDizi(ad, 0), LolVeri.deneyimDizi(ad, 1), kurbanSeviye);
		int fark = kurbanSeviye - alanSeviye;
		int fazla = fark > 1 ? fark - 1 : fark < -1 ? fark + 1 : 0;
		double carpan = Math.max(LolVeri.deneyim("enAzCarpan"), 1 + LolVeri.deneyim("seviyeFarkiCarpani") * fazla);
		return toplam / kisi * carpan;
	}

	/**
	 * Minyon öldü: öldüren (menzil fark etmez) + menzildeki yaşayan dostlar paylaşır.
	 * @param olduren son vuruşu yapan şampiyon (yoksa null — minyon/kule öldürdüyse yine yakındakiler alır)
	 * @param dostlar ölen minyonun düşmanı olan takımın yaşayan şampiyonları
	 */
	public static void minyonOldu(Vec3 konum, String tur, ServerPlayer olduren, Collection<ServerPlayer> dostlar) {
		minyonOldu(konum, tur, 0, olduren, dostlar);
	}

	/**
	 * Minyon öldü (seviyesiyle): geride kalan şampiyon telafi TP'si alır ({@link #telafiCarpani}).
	 * @param minyonSeviye minyonun doğduğundaki seviyesi (takımının ortalama şampiyon seviyesi; 0 = bilinmiyor, telafi yok)
	 */
	public static void minyonOldu(Vec3 konum, String tur, int minyonSeviye, ServerPlayer olduren, Collection<ServerPlayer> dostlar) {
		List<ServerPlayer> alanlar = menzildekiler(konum, LolVeri.deneyim("minyonMenzil"), olduren, List.of(), dostlar);
		double pay = minyonPayi(tur, alanlar.size());
		for (ServerPlayer p : alanlar) {
			// Canavar Avcısı (orman yavrusu): 14:00'e kadar minyon TP'si %50 az olabilir
			double carpan = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.minyonTpCarpani(p);
			carpan *= 1 + telafiCarpani(minyonSeviye, ondalikSeviye(AbilityManager.durum(p).statlar));
			ver(p, pay * carpan);
		}
	}

	/**
	 * LoL "Comeback Bonus" (minyon): şampiyon minyondan 1 seviyeden fazla düşükse ek TP oranı. Fark 1-2 arası farkın %20'si,
	 * 2'den itibaren %40'ı, en fazla %240; minyon seviyesi 6'ya ulaşmadan yok.
	 * @param sampiyonSeviye ondalıklı seviye (seviye + TP ilerlemesi)
	 */
	public static double telafiCarpani(int minyonSeviye, double sampiyonSeviye) {
		if (minyonSeviye < LolVeri.deneyim("minyonTelafi.aktifMinyonSeviyesi")) return 0;
		double fark = minyonSeviye - sampiyonSeviye;
		if (fark <= LolVeri.deneyim("minyonTelafi.esik")) return 0;
		double oran = fark < LolVeri.deneyim("minyonTelafi.sicrama") ? LolVeri.deneyim("minyonTelafi.ilkCarpan")
				: LolVeri.deneyim("minyonTelafi.sonrakiCarpan");
		return Math.min(LolVeri.deneyim("minyonTelafi.enFazla"), oran * fark);
	}

	/** Seviye + bu seviyedeki TP ilerlemesi (18'de 18). */
	public static double ondalikSeviye(Statlar st) {
		if (st == null) return 1;
		int gerek = LolVeri.sonrakiTp(st.seviye, st.azamiSeviye);
		return st.seviye + (gerek <= 0 ? 0 : Math.min(1, st.tp / (double) gerek));
	}

	/**
	 * Şampiyon öldü: öldüren ve asistçiler (menzil fark etmez) + menzildeki yaşayan dostlar paylaşır.
	 * @param dostlar öldürenin takımındaki yaşayan şampiyonlar
	 */
	public static void sampiyonOldu(ServerPlayer kurban, ServerPlayer olduren, Collection<ServerPlayer> asistciler,
			Collection<ServerPlayer> dostlar) {
		if (olduren == null) return;
		PlayerState ks = AbilityManager.durum(kurban);
		int kSeviye = ks == null || ks.statlar == null ? 1 : ks.statlar.seviye;
		List<ServerPlayer> alanlar = menzildekiler(kurban.position(), LolVeri.deneyim("sampiyonMenzil"), olduren, asistciler, dostlar);
		for (ServerPlayer p : alanlar) {
			Statlar st = AbilityManager.durum(p).statlar;
			ver(p, sampiyonPayi(kSeviye, st.seviye, alanlar.size()));
		}
	}

	private static List<ServerPlayer> menzildekiler(Vec3 konum, double menzilBirim, ServerPlayer olduren,
			Collection<ServerPlayer> kesin, Collection<ServerPlayer> dostlar) {
		Set<ServerPlayer> s = new LinkedHashSet<>();
		if (olduren != null) s.add(olduren);
		s.addAll(kesin);
		double menzil = LolVeri.blok(menzilBirim);
		for (ServerPlayer d : dostlar) {
			double dx = d.getX() - konum.x, dz = d.getZ() - konum.z;
			if (dx * dx + dz * dz <= menzil * menzil) s.add(d);
		}
		s.removeIf(p -> {
			PlayerState ps = AbilityManager.durum(p);
			return ps == null || ps.statlar == null;
		});
		return new ArrayList<>(s);
	}

	private static void ver(ServerPlayer p, double pay) {
		StatMotoru.tpVer(p, AbilityManager.durum(p).statlar, (int) Math.round(pay));
	}
}
