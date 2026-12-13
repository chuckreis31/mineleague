package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.List;

/**
 * Dükkânın satın alma kurallarının saf (oyuncusuz) hâli: istemcideki dükkân ekranı bir eşyanın neden alınamadığını
 * sunucuya sormadan gösterebilsin. {@link Dukkan#satinAl} ile aynı sırayla denetler; altın ve fıskiye burada denetlenmez
 * (ekran onları ayrıca gösterir). Karar her zaman sunucunundur: bu sınıf yalnız ön bilgi verir (DukkanTest ikisini karşılaştırır).
 */
public final class DukkanKurali {
	private DukkanKurali() {}

	/**
	 * @param sahip    yuvalardaki eşyalar (yuva sayısı kadar; boş yuva ""). Bir fazlaysa son eleman görev yuvasıdır (Alt rol
	 *                 görevi tamamlandı: yalnız çizme alır; {@link Dukkan#yuvayaUyar})
	 * @param adetler  yuvaların adetleri (sahip ile aynı sırada; eksikse 1 sayılır)
	 * @param totem    totem yuvasındaki eşya (tuş eşyası değiştirme)
	 * @param carpmali oyuncunun sihirdar büyülerinde Çarpma var mı
	 * @return satın alınamama nedeni ({@link Ceviri#kod}) ya da null (kurallara uyuyor; altın ayrıca gerekir)
	 */
	public static String engel(String id, List<String> sahip, List<Integer> adetler, String totem, boolean carpmali) {
		return engel(id, sahip, adetler, totem, carpmali, false);
	}

	/**
	 * @param yavruTuketildi orman yavrusu son evrimde tüketildi mi (yuvada yok ama LoL'de "item group limitations persist":
	 *                       yeni yavru alınamaz, Çarpma'lı oyuncu yavrusuz sayılmaz)
	 */
	public static String engel(String id, List<String> sahip, List<Integer> adetler, String totem, boolean carpmali, boolean yavruTuketildi) {
		return engel(id, sahip, adetler, totem, carpmali, yavruTuketildi, SEVIYE_YOK);
	}

	/** Seviye bilinmiyorsa (seviye kuralı denetlenmez). */
	public static final int SEVIYE_YOK = Integer.MAX_VALUE;

	/** @param seviye şampiyon seviyesi (json "seviye": karışımlar 9. seviyeden alınır; LoL) */
	public static String engel(String id, List<String> sahip, List<Integer> adetler, String totem, boolean carpmali, boolean yavruTuketildi, int seviye) {
		return engel(id, sahip, adetler, totem, carpmali, yavruTuketildi, seviye, "");
	}

	/** @param rolTamam oyuncunun tamamladığı rol görevi ("orta" ise 3. kademe çizmeler açılır) */
	public static String engel(String id, List<String> sahip, List<Integer> adetler, String totem, boolean carpmali, boolean yavruTuketildi, int seviye, String rolTamam) {
		JsonObject e = LolVeri.esya(id);
		if (e == null) return Ceviri.kod("sampiyonlar.dukkan.bilinmeyen");
		String tur = e.has("tur") ? e.get("tur").getAsString() : "";
		if (e.has("seviye") && seviye < e.get("seviye").getAsInt()) return Ceviri.kod("sampiyonlar.dukkan.seviye_gerek", e.get("seviye").getAsInt());
		if ("donusum".equals(tur)) return Ceviri.kod("sampiyonlar.dukkan.donusum");
		if (Totemler.tusEsyasi(id)) {
			if (Dukkan.dukkandaYok(e)) return Ceviri.kod("sampiyonlar.dukkan.alinmaz"); // ARAM: tuş eşyaları json alinmaz
			return id.equals(totem) ? Ceviri.kod("sampiyonlar.mercek.zaten") : null;
		}
		boolean destekSon = e.has("destekSon") && e.get("destekSon").getAsBoolean() && sahip.contains("dunyanin_odulu");
		boolean rolAcik = e.has("rolGorevi") && e.get("rolGorevi").getAsString().equals(rolTamam);
		if ("totem".equals(tur) || Dukkan.dukkandaYok(e) && !destekSon && !rolAcik) return Ceviri.kod("sampiyonlar.dukkan.alinmaz"); // rün eşyaları dükkânda yok
		boolean yavruVar = yavruTuketildi;
		boolean destekVar = false;
		for (String s : sahip) {
			JsonObject se = s == null || s.isEmpty() ? null : LolVeri.esya(s);
			if (se != null && se.has("yavru")) yavruVar = true;
			if (DestekGorevi.destekEsyasiMi(s)) destekVar = true;
		}
		if ("orman".equals(tur)) {
			if (!carpmali) return Ceviri.kod("sampiyonlar.dukkan.yavru_carpma");
			if (yavruVar) return Ceviri.kod("sampiyonlar.dukkan.tek_yavru");
			if (destekVar) return Ceviri.kod("sampiyonlar.dukkan.sinir_grubu", Ceviri.ref("sampiyonlar.esya.dunya_atlasi"));
		} else if (DestekGorevi.destekEsyasiMi(id) && yavruVar) {
			return Ceviri.kod("sampiyonlar.dukkan.sinir_grubu", Ceviri.ref("sampiyonlar.esya.ruzgar_yavrusu"));
		} else if (carpmali && !yavruVar && !"tuketim".equals(tur)) {
			return Ceviri.kod("sampiyonlar.dukkan.once_yavru");
		}
		int yigin = e.has("yigin") ? e.get("yigin").getAsInt() : 1;
		if (Totemler.KONTROL.equals(id)) {
			int adet = 0;
			for (int i = 0; i < sahip.size(); i++) if (id.equals(sahip.get(i))) adet += adet(adetler, i);
			if (adet >= yigin) return Ceviri.kod("sampiyonlar.dukkan.kontrol_siniri", yigin);
		}
		if (yigin > 1) {
			for (int i = 0; i < sahip.size(); i++) if (id.equals(sahip.get(i)) && adet(adetler, i) < yigin) return null;
		}
		List<Integer> tuketilen = Dukkan.parcalar(id, sahip);
		String sinir = sinirEngeli(id, sahip, tuketilen);
		if (sinir != null) return sinir;
		if (cizme(id)) {
			for (int i = 0; i < sahip.size(); i++) if (cizme(sahip.get(i)) && !tuketilen.contains(i)) return Ceviri.kod("sampiyonlar.dukkan.tek_cizme");
		}
		for (int i = 0; i < sahip.size(); i++) if (Dukkan.yuvayaUyar(i, id) && (sahip.get(i).isEmpty() || tuketilen.contains(i))) return null;
		return Ceviri.kod("sampiyonlar.dukkan.yuva_dolu");
	}

	/**
	 * LoL eşya sınırı ("item limit"): json {@code sinirGrubu} (tek ad ya da ad dizisi: Starter, Glory, Lifeline, Spellblade,
	 * Manaflow...) ortak olan iki eşya birlikte taşınamaz; her efsanevi de kendinden yalnız bir tane ("Limited to 1"). Alınacak
	 * eşyanın tarifinde tüketilen parça sayılmaz (Kara Mühür → Ruh Hırsızı). {@link Dukkan#satinAl} de bunu çağırır.
	 * @param tuketilen tarifte tüketilecek yuvalar ({@link Dukkan#parcalar}) @return engel ({@link Ceviri#kod}) ya da null
	 */
	public static String sinirEngeli(String id, List<String> sahip, List<Integer> tuketilen) {
		JsonObject e = id == null || id.isEmpty() ? null : LolVeri.esya(id);
		if (e == null) return null;
		String tur = e.has("tur") ? e.get("tur").getAsString() : "";
		boolean efsanevi = "efsanevi".equals(tur) || "donusum".equals(tur);
		List<String> gruplar = sinirGruplari(id);
		for (int i = 0; i < sahip.size(); i++) {
			String s = sahip.get(i);
			if (s == null || s.isEmpty() || tuketilen.contains(i)) continue;
			if (efsanevi && id.equals(s)) return Ceviri.kod("sampiyonlar.dukkan.tek_efsanevi", Ceviri.ref("sampiyonlar.esya." + s));
			for (String g : sinirGruplari(s)) {
				if (gruplar.contains(g)) return Ceviri.kod("sampiyonlar.dukkan.sinir_grubu", Ceviri.ref("sampiyonlar.esya." + s));
			}
		}
		return null;
	}

	/** Eşyanın LoL sınır grupları (json {@code sinirGrubu}: dize ya da dizi); yoksa boş. */
	public static List<String> sinirGruplari(String id) {
		JsonObject e = id == null || id.isEmpty() ? null : LolVeri.esya(id);
		List<String> l = new ArrayList<>();
		if (e == null || !e.has("sinirGrubu")) return l;
		JsonElement g = e.get("sinirGrubu");
		if (g.isJsonArray()) for (JsonElement x : g.getAsJsonArray()) l.add(x.getAsString());
		else l.add(g.getAsString());
		return l;
	}

	private static int adet(List<Integer> adetler, int i) {
		return adetler != null && i < adetler.size() ? adetler.get(i) : 1;
	}

	private static boolean cizme(String id) {
		JsonObject e = id == null || id.isEmpty() ? null : LolVeri.esya(id);
		return e != null && "cizme".equals(e.get("tur").getAsString());
	}

	/**
	 * Tarif ağacında eldeki eşyalarla karşılanan düğümler ({@link Dukkan#parcalar} ile aynı eşleşme: tarif sırasıyla, her
	 * yuva bir kez; parça yoksa onun parçalarına inilir). Düğüm yolu = parça sıraları noktayla: "0", "1.2"... Aynı parçadan
	 * iki tane isteyen tarifte (Çelik Yürek: 2 Yakut) elde bir tane varsa yalnız ilki işaretlenir.
	 */
	public static java.util.Set<String> sahipDugumler(String id, List<String> sahip) {
		java.util.Set<String> l = new java.util.HashSet<>();
		dugumBul(id, "", sahip, new java.util.HashSet<>(), l);
		return l;
	}

	private static void dugumBul(String id, String yol, List<String> sahip, java.util.Set<Integer> dolu, java.util.Set<String> l) {
		List<String> p = parcalari(id);
		for (int k = 0; k < p.size(); k++) {
			String pid = p.get(k), y = yol.isEmpty() ? String.valueOf(k) : yol + "." + k;
			int bulunan = yuvaBul(pid, sahip, dolu);
			if (bulunan >= 0) {
				dolu.add(bulunan);
				l.add(y);
			} else {
				dugumBul(pid, y, sahip, dolu, l);
			}
		}
	}

	private static int yuvaBul(String pid, List<String> sahip, java.util.Set<Integer> dolu) {
		for (int i = 0; i < sahip.size(); i++) {
			String s = sahip.get(i);
			if (s != null && !s.isEmpty() && (pid.equals(s) || pid.equals(Dukkan.yerine(s))) && !dolu.contains(i)) return i;
		}
		return -1;
	}

	/**
	 * Hedef eşya (LoL'deki gibi tek tuşla "sıradaki parça"): parası yetiyorsa hedefin kendisi; yoksa tarif sırasıyla eldeki
	 * eşyalarla karşılanmayan ilk parçalardan parası yeten (parça yetmiyorsa onun parçalarına inilir). Kural engeli olan
	 * (yuva dolu, sınır grubu...) atlanır. @param alinir eşya kurallara uyuyor mu (altın hariç) @return eşya ya da null
	 */
	public static String siradakiParca(String hedef, List<String> sahip, int altin, java.util.function.Predicate<String> alinir) {
		if (hedef == null || hedef.isEmpty() || LolVeri.esya(hedef) == null) return null;
		if (Dukkan.fiyat(hedef, sahip) <= altin && alinir.test(hedef)) return hedef;
		return eksikParca(hedef, sahip, new java.util.HashSet<>(), altin, alinir);
	}

	private static String eksikParca(String id, List<String> sahip, java.util.Set<Integer> dolu, int altin, java.util.function.Predicate<String> alinir) {
		for (String pid : parcalari(id)) {
			int bulunan = yuvaBul(pid, sahip, dolu);
			if (bulunan >= 0) {
				dolu.add(bulunan);
				continue;
			}
			if (Dukkan.fiyat(pid, sahip) <= altin && alinir.test(pid)) return pid;
			String alt = eksikParca(pid, sahip, dolu, altin, alinir);
			if (alt != null) return alt;
		}
		return null;
	}

	/** Hedef olabilir mi? (dükkânda satılan, dönüşüm/totem/rün eşyası değil) */
	public static boolean hedefOlabilir(String id) {
		JsonObject e = id == null || id.isEmpty() ? null : LolVeri.esya(id);
		if (e == null || Dukkan.dukkandaYok(e) || Totemler.tusEsyasi(id)) return false;
		String tur = e.has("tur") ? e.get("tur").getAsString() : "";
		return !"donusum".equals(tur) && !"totem".equals(tur);
	}

	/** Eşyanın doğrudan parçaları (json "parcalar"). */
	public static List<String> parcalari(String id) {
		JsonObject e = LolVeri.esya(id);
		List<String> l = new ArrayList<>();
		if (e != null && e.has("parcalar")) for (JsonElement p : e.getAsJsonArray("parcalar")) l.add(p.getAsString());
		return l;
	}
}
