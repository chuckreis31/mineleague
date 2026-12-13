package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacModu;
import com.kuzencraft.sampiyonlar.mac.MacYapisi;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * ARAM dengesi (Ar-Ge 26 aşama 4c): Howling Abyss aurası ({@code lol/aram.json → aura}) ve şampiyon başı ARAM çarpanları
 * ({@code lol/aram/denge.json → sampiyonlar}, {@code araclar/aram_denge.py} üretir). Her kanca önce {@link MacModu#aram()}
 * sorar: klasik maçta (ve maç dışında) bütün çarpanlar 1, ekler 0 (bit bit aynı).
 * <ul>
 *   <li>Hasar ({@link Hasar#ver}, {@link Hasar#birimden}): verenin {@code verilenHasar}, alanın {@code alinanHasar} çarpanı; uzaktan
 *       şampiyon hasarı ({@code aura.uzakHasar}), yapı hasarı ({@code aura.yapiHasari}), yakın dövüşçünün kuşatma/süper minyona ve
 *       (BG'si fazlaysa) yapıya eki.</li>
 *   <li>İyileştirme / kalkan ({@link Runler#iyilestirmeCarpani}): verenin {@code iyilestirme}/{@code kalkan} çarpanı; başkasına
 *       iyileştirme aurada −%50 (kendine değil). Can çalma ({@link Hasar} {@code canCal}): minyona −%40, verenin iyileştirme çarpanı.</li>
 *   <li>İstatistik ({@link Statlar}): yetenek hızlandırma, sihirdar büyüsü hızı (+70), yakın dövüşçüye +15 BD, sebat, toplam saldırı
 *       hızı, enerji yenilenmesi, hareket hızı, azami mananın saniyede %0,1'i.</li>
 *   <li>Minyon altını ({@code Minyonlar.oldu}): 1250 birimdeki yaşayan rakip şampiyonlara (son vuruşu yapan hariç) 6 altın.</li>
 * </ul>
 */
public final class AramDengesi {
	private AramDengesi() {}

	/** Önbellek: denge bloğu şampiyon verisine bağlanır (veri yeniden yüklenince {@link LolVeri#aram()} nesnesi değişir). */
	private static JsonObject onbellekKaynak;
	private static final Map<LolVeri.Sampiyon, JsonObject> DENGE = new IdentityHashMap<>();

	private static JsonObject aura() {
		JsonObject a = LolVeri.aram();
		return a.has("aura") ? a.getAsJsonObject("aura") : new JsonObject();
	}

	private static double aura(String anahtar, double varsayilan) {
		JsonElement e = aura().get(anahtar);
		return e != null && e.isJsonPrimitive() ? e.getAsDouble() : varsayilan;
	}

	/** Şampiyonun ARAM çarpanları (yoksa boş nesne). */
	static synchronized JsonObject denge(LolVeri.Sampiyon v) {
		if (v == null) return new JsonObject();
		JsonObject a = LolVeri.aram();
		if (a != onbellekKaynak) {
			onbellekKaynak = a;
			DENGE.clear();
			JsonObject d = a.has("denge") ? a.getAsJsonObject("denge") : null;
			if (d != null && d.has("sampiyonlar")) {
				for (Map.Entry<String, JsonElement> en : d.getAsJsonObject("sampiyonlar").entrySet()) {
					LolVeri.Sampiyon s = LolVeri.get(en.getKey());
					if (s != null) DENGE.put(s, en.getValue().getAsJsonObject());
				}
			}
		}
		JsonObject j = DENGE.get(v);
		return j != null ? j : new JsonObject();
	}

	/** Şampiyonun bir ARAM çarpanı ({@code varsayilan} = değişiklik yok). Klasik maçta hep varsayılan. */
	public static double carpan(LolVeri.Sampiyon v, String anahtar, double varsayilan) {
		if (!MacModu.aram() || v == null) return varsayilan;
		JsonElement e = denge(v).get(anahtar);
		return e != null ? e.getAsDouble() : varsayilan;
	}

	private static LolVeri.Sampiyon veri(LivingEntity e) {
		Statlar st = e == null ? null : Hasar.statlar(e);
		return st == null ? null : st.veri;
	}

	// --- İstatistik ------------------------------------------------------------------------------

	/** {@link Statlar#bonus} eki: yetenek hızlandırma, sihirdar büyüsü hızı, yakın dövüşçünün büyü direnci. */
	static double ek(Statlar st, String stat) {
		if (!MacModu.aram()) return 0;
		return switch (stat) {
			case "yetenekHizi" -> carpan(st.veri, "yetenekHizlandirma", 0);
			case "sihirdarBuyuHizi" -> aura("sihirdarBuyuHizi", 0);
			case "buyuDirenci" -> st.yakin() ? aura("yakinBuyuDirenci", 0) : 0;
			default -> 0;
		};
	}

	/** Sebat (LoL tenacity) ARAM eki: {@code sebat} 1,2 = %20 sebat (A grubuna çarpımsal katılır). */
	static double sebat(Statlar st) {
		return Math.max(0, carpan(st.veri, "sebat", 1) - 1);
	}

	/** Toplam saldırı hızı çarpanı ({@code saldiriHizi}). */
	static double saldiriHizi(Statlar st) {
		return carpan(st.veri, "saldiriHizi", 1);
	}

	/** Hareket hızı çarpanı ({@code hareketHizi}). */
	static double hareketHizi(Statlar st) {
		return carpan(st.veri, "hareketHizi", 1);
	}

	/** Enerji yenilenmesi çarpanı ({@code enerjiYenilenme}). */
	static double enerjiYenilenme(Statlar st) {
		return carpan(st.veri, "enerjiYenilenme", 1);
	}

	/** Aura: 5 saniyelik mana yenilenmesine eklenen (saniyede azami mananın {@code aura.manaYenilemeOrani}'ı). */
	static double manaYenilemeEki(Statlar st) {
		if (!MacModu.aram() || st.veri.kaynak != LolVeri.Kaynak.MANA) return 0;
		return st.maxMana() * aura("manaYenilemeOrani", 0) * 5;
	}

	// --- Hasar -----------------------------------------------------------------------------------

	/**
	 * Şampiyonun verdiği hasara ARAM çarpanı ({@link Hasar#ver}, bütün çarpanlardan sonra, kalkanlardan önce).
	 * @param vurus otomatik saldırının kendisi (ek/proc hasarı değil)
	 */
	public static double hasarCarpani(ServerPlayer kaynak, LivingEntity hedef, Hasar.Tur tur, boolean vurus) {
		if (!MacModu.aram() || kaynak == null || hedef == kaynak) return 1;
		Statlar ks = Hasar.statlar(kaynak);
		double c = carpan(ks == null ? null : ks.veri, "verilenHasar", 1) * carpan(veri(hedef), "alinanHasar", 1);
		if (ks == null) return c;
		// Uzak hasar: 1000 birimden uzaktaki rakip şampiyondan gelen hasar (süreğen hasar ve ultiler hariç)
		if (hedef instanceof ServerPlayer hp && Hasar.statlar(hp) != null) c *= uzakCarpani(kaynak, hp);
		if (hedef instanceof MacYapisi) {
			double zaman = yapiEki();
			// Yakın dövüşçü, BG'si fazlaysa yapılara %20; zamana bağlı ek bunu aşınca onun yerine geçer
			double yakin = ks.yakin() && ks.ap() > ks.bonusAd() ? aura("yakinYapiCarpani", 1) - 1 : 0;
			c *= 1 + Math.max(zaman, yakin);
		} else if (vurus && ks.yakin() && hedef instanceof Minyon m && (m.tur() == Minyon.Tur.KUSATMA || m.tur() == Minyon.Tur.SUPER)) {
			c *= aura("yakinKusatmaSuperCarpani", 1);
		}
		return c;
	}

	/** Birimden (minyon, kule, canavar) gelen hasara: alan şampiyonun {@code alinanHasar} çarpanı. */
	public static double alinanCarpani(LivingEntity hedef) {
		if (!MacModu.aram() || !(hedef instanceof ServerPlayer)) return 1;
		return carpan(veri(hedef), "alinanHasar", 1);
	}

	/** Uzak hasar çarpanı: {@code aura.uzakHasar} {esik, son, adim (birim), ilk, enAz}: eşikten ötede adım adım ilk → enAz. */
	static double uzakCarpani(ServerPlayer kaynak, ServerPlayer hedef) {
		JsonObject u = aura().has("uzakHasar") ? aura().getAsJsonObject("uzakHasar") : null;
		if (u == null || !com.kuzencraft.sampiyonlar.champion.KitleKontrol.dusmanMi(kaynak, hedef)) return 1;
		int pencere = (int) Math.round(u.get("mcUltiPenceresi").getAsDouble() * 20);
		if (com.kuzencraft.sampiyonlar.mac.OlumOzeti.sonYetenek(kaynak, pencere) == 3) return 1; // ulti hasarı etkilenmez
		double dx = kaynak.getX() - hedef.getX(), dz = kaynak.getZ() - hedef.getZ();
		double birim = Math.sqrt(dx * dx + dz * dz) * LolVeri.birimBlok();
		return uzakOrani(u, birim);
	}

	/** Uzaklığa (LoL birimi) göre oran (test için ayrı). */
	public static double uzakOrani(JsonObject u, double birim) {
		double esik = u.get("esik").getAsDouble();
		if (birim <= esik) return 1;
		double adim = u.get("adim").getAsDouble(), son = u.get("son").getAsDouble();
		double ilk = u.get("ilk").getAsDouble(), enAz = u.get("enAz").getAsDouble();
		int adimlar = (int) Math.round((son - esik) / adim);
		int k = (int) Math.min(adimlar, Math.floor((birim - esik) / adim));
		return ilk + (enAz - ilk) * k / adimlar;
	}

	/** Zamana bağlı yapı hasarı eki (oran): {@code aura.yapiHasari} {baslangicDk, bitisDk, enFazla}; dakikada bir adım. */
	public static double yapiEki() {
		return yapiEki(Mac.oyunSuresi() / 20.0 / 60.0);
	}

	public static double yapiEki(double dakika) {
		JsonObject y = aura().has("yapiHasari") ? aura().getAsJsonObject("yapiHasari") : null;
		if (y == null) return 0;
		double bas = y.get("baslangicDk").getAsDouble(), bit = y.get("bitisDk").getAsDouble(), enFazla = y.get("enFazla").getAsDouble();
		if (dakika < bas) return 0;
		double dk = Math.min(bit, Math.floor(dakika));
		return enFazla * (dk - bas) / (bit - bas);
	}

	// --- İyileştirme ve kalkan ----------------------------------------------------------------------

	/**
	 * İyileştirme / kalkan çarpanı ({@link Runler#iyilestirmeCarpani}). @param verici iyileştiren şampiyon (yetenek bağlamı;
	 * null = bilinmiyor) @param kalkan kalkan mı
	 */
	public static double destekCarpani(ServerPlayer verici, LivingEntity hedef, boolean kalkan) {
		if (!MacModu.aram() || verici == null) return 1;
		Statlar st = Hasar.statlar(verici);
		LolVeri.Sampiyon v = st == null ? null : st.veri;
		if (kalkan) return carpan(v, "kalkan", 1);
		double c = carpan(v, "iyilestirme", 1);
		if (hedef != verici) c *= aura("gidenIyilestirme", 1); // aura: başkasına iyileştirme −%50, kendine değil
		return c;
	}

	/** Can çalma / her şeyden can çalma çarpanı: minyona {@code aura.minyonCanCalma}, verenin iyileştirme çarpanı. */
	public static double canCalmaCarpani(ServerPlayer kaynak, LivingEntity hedef) {
		if (!MacModu.aram()) return 1;
		double c = carpan(veri(kaynak), "iyilestirme", 1);
		if (hedef instanceof Minyon) c *= aura("minyonCanCalma", 1);
		return c;
	}

	// --- Minyon altını -------------------------------------------------------------------------------

	/**
	 * Minyon öldü: {@code aura.minyonAltini} yarıçapındaki yaşayan rakip şampiyonlar (son vuruşu yapan hariç) altın alır.
	 * @param dusmanTakim minyonun rakibi (ödülü alacak takım) @param olduren son vuruşu yapan (null olabilir)
	 */
	public static void minyonOldu(MinecraftServer server, Minyon m, String dusmanTakim, ServerPlayer olduren) {
		if (!MacModu.aram()) return;
		int altin = (int) Math.round(aura("minyonAltini", 0));
		double yaricap = LolVeri.blok(aura("minyonAltinYaricap", 0));
		if (altin <= 0 || yaricap <= 0) return;
		for (ServerPlayer p : Mac.yasayanDostlar(server, dusmanTakim)) {
			if (p == olduren || p.level() != m.level() || p.distanceToSqr(m) > yaricap * yaricap) continue;
			com.kuzencraft.sampiyonlar.mac.Dukkan.altinVer(p, altin, com.kuzencraft.sampiyonlar.mac.Dukkan.bas(m));
		}
	}
}
