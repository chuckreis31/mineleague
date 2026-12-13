package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * ARAM'a özel bot davranışları (Ar-Ge 26 §6; eşikler {@code botlar.json → aram}). Hepsi yalnız ARAM maçında
 * ({@link MacModu#aram}); klasik maçta hiçbiri çalışmaz.
 * <ul>
 *   <li>Sağlık paketi ({@link SaglikPaketleri}): canı düşük bot uygun hazır pakete yürür ({@link #paket}).</li>
 *   <li>Tuttur (Kar Topu, {@link AramBuyuleri}): yolu açık rakip şampiyona atış, işaretliye yalnız mantıklıysa atılma ({@link #karTopu}).</li>
 *   <li>Alışveriş: ARAM'da işe yaramayan eşya türleri alınmaz ({@link #alinmaz}); dükkân kuralı (yalnız ölünce açılır) {@link Dukkan}'da.</li>
 * </ul>
 */
final class BotAram {
	private final BotZeka z;
	private final Bot bot;
	/** Testler: son paket kararının gerekçesi ("git" ya da {@link #paketEngeli} kodu; ARAM dışında boş). */
	String paketGerekcesi = "";
	/** Testler: son Tuttur atılma kararının gerekçesi ("atil" ya da {@link #atilmaEngeli} kodu). */
	String karTopuGerekcesi = "";
	/** Testler: Tuttur atış ve atılma sayısı. */
	int karTopuAtis, karTopuAtilma;

	BotAram(BotZeka z) {
		this.z = z;
		this.bot = z.bot;
	}

	static double ayar(String a) {
		return Botlar.veri().getAsJsonObject("aram").get(a).getAsDouble();
	}

	// --- Sağlık paketi -------------------------------------------------------------------------------------------

	/** Davranış zinciri halkası: canım düşükse uygun hazır pakete yürü. @return pakete gidiyor */
	boolean paket(BotAlgi a) {
		if (!MacModu.aram()) return false;
		SaglikPaketleri.Paket en = null;
		String son = "hazir_degil"; // en yakın hazır paketin engeli (hazır paket yoksa hazir_degil)
		double enYakin = Double.MAX_VALUE, sonYakin = Double.MAX_VALUE;
		for (SaglikPaketleri.Paket pk : SaglikPaketleri.paketler()) {
			String engel = paketEngeli(pk.konum, pk.takim, pk.hazir(), a.oran, a.takim, a.yol);
			double d = BotAlgi.yatay(bot.position(), pk.konum);
			if (engel != null) {
				if (!engel.equals("hazir_degil") && d < sonYakin) {
					sonYakin = d;
					son = engel;
				}
				continue;
			}
			if (d < enYakin) {
				enYakin = d;
				en = pk;
			}
		}
		paketGerekcesi = en == null ? son : "git";
		if (en == null) return false;
		if (z.savas.takasHedefi != null) z.savas.takasBitir();
		z.durum = "saglik_paketi";
		z.hedefNokta = en.konum;
		z.durma = 0.3;
		return true;
	}

	/**
	 * Bu konumdaki pakete gidilir mi? @return null (gidilir) ya da gerekçe: "hazir_degil", "can" (canım eşiğin üstünde),
	 * "uzak", "kule" (rakip kulesinin menzilinde), "ileri" (rakip tarafının paketi koridorda benden çok önde; kendi tarafımın
	 * paketine ileri de gidilir), "yol" (yolda görünen rakip şampiyon)
	 * @param paketTakimi paketin yuvasının tarafı (null = rakip tarafı sayılır)
	 */
	String paketEngeli(Vec3 konum, String paketTakimi, boolean hazir, double oran, String takim, List<Vec3> yol) {
		if (!hazir) return "hazir_degil";
		if (oran >= ayar("mcPaketCan")) return "can";
		if (BotAlgi.yatay(bot.position(), konum) > ayar("mcPaketMesafe")) return "uzak";
		double kulePayi = ayar("mcPaketKulePayi");
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y instanceof Kule k && k.isAlive() && k.getTeam() != null && !takim.equals(k.getTeam().getName()) && k.sekilIcinde(konum.x, konum.z, kulePayi)) return "kule";
		}
		if (!takim.equals(paketTakimi) && yol != null && !yol.isEmpty()
				&& BotHareket.ilerleme(yol, konum) > BotHareket.ilerleme(yol, bot.position()) + ayar("mcPaketIleri")) return "ileri";
		double pay = ayar("mcPaketYolPayi");
		Vec3 b = bot.position();
		AABB alan = new AABB(b, konum).inflate(pay + 1, 6, pay + 1);
		for (LivingEntity e : bot.level().getEntitiesOfClass(LivingEntity.class, alan, e -> e != bot && e.isAlive())) {
			if (rakipSampiyon(e, takim) && dogruyaUzaklik(e.position(), b, konum) < pay) return "yol";
		}
		return null;
	}

	/** Görünen, canlı rakip şampiyon (oyuncu, bot ya da test kuklası) mu? */
	private boolean rakipSampiyon(LivingEntity e, String takim) {
		if (e instanceof ServerPlayer p) {
			return Mac.katilimciMi(p) && !p.isSpectator() && !Mac.oluMu(p) && !takim.equals(Takimlar.takimi(p)) && BotAlgi.gorunur(takim, p);
		}
		return e instanceof Kukla && KitleKontrol.dusmanMi(bot, e) && BotAlgi.gorunur(takim, e);
	}

	/** {@code p}'nin [a, b] doğru parçasına yatay uzaklığı. */
	static double dogruyaUzaklik(Vec3 p, Vec3 a, Vec3 b) {
		double dx = b.x - a.x, dz = b.z - a.z, l2 = dx * dx + dz * dz;
		double t = l2 < 1.0E-6 ? 0 : Math.max(0, Math.min(1, ((p.x - a.x) * dx + (p.z - a.z) * dz) / l2));
		double x = a.x + dx * t - p.x, zz = a.z + dz * t - p.z;
		return Math.sqrt(x * x + zz * zz);
	}

	// --- Tuttur (Kar Topu) ---------------------------------------------------------------------------------------

	/** Karar aralığında (kararı bozmaz): işaret sürüyorsa atılmayı tart, yoksa hazırsa yolu açık rakip şampiyona at. */
	void karTopu(BotAlgi a) {
		if (!MacModu.aram() || z.ayar("atilma") <= 0) return;
		int yuva = yuva();
		if (yuva < 0) return;
		if (AramBuyuleri.isaretli(bot)) {
			LivingEntity h = AramBuyuleri.isaretliHedef(bot);
			String engel = h == null ? "hedef_yok" : atilmaEngeli(h, a.oran, a.takim);
			karTopuGerekcesi = engel == null ? "atil" : engel;
			if (engel != null || KitleKontrol.sersemMi(bot) || KitleKontrol.havadaMi(bot)) return;
			SihirdarBuyuleri.kullan(bot, yuva);
			if (!AramBuyuleri.isaretli(bot)) {
				karTopuAtilma++;
				z.buyuSayisi++;
			}
			return;
		}
		if (!z.yetenek.buyuHazir("kar_topu")) return;
		ServerPlayer h = atisHedefi(a);
		if (h != null && z.yetenek.buyuKullan("kar_topu", null, h)) karTopuAtis++;
	}

	/** Tuttur'un takılı olduğu yuva (0/1) ya da -1. */
	private int yuva() {
		String[] b = SihirdarBuyuleri.secili(bot);
		return "kar_topu".equals(b[0]) ? 0 : "kar_topu".equals(b[1]) ? 1 : -1;
	}

	/** Menzildeki, kar topunun yolunda (önünde) rakip minyon olmayan en yakın görünen rakip şampiyon. */
	private ServerPlayer atisHedefi(BotAlgi a) {
		JsonObject b = SihirdarBuyuleri.buyu("kar_topu");
		if (b == null) return null;
		double menzil = LolVeri.blok(b.get("menzil").getAsDouble()) * ayar("mcKarTopuMenzilPayi");
		double genislik = LolVeri.blok(b.get("mermiGenislik").getAsDouble());
		Vec3 g = bot.position();
		ServerPlayer en = null;
		for (ServerPlayer p : a.rakipler) {
			double d = BotAlgi.yatay(g, p.position());
			if (d > menzil || en != null && d >= BotAlgi.yatay(g, en.position())) continue;
			boolean kapali = false;
			for (Minyon m : a.rakipMinyon) {
				if (BotAlgi.yatay(g, m.position()) < d && dogruyaUzaklik(m.position(), g, p.position()) < genislik / 2 + m.getBbWidth() / 2 + 0.3) {
					kapali = true;
					break;
				}
			}
			if (!kapali) en = p;
		}
		return en;
	}

	/**
	 * İşaretliye atılmak mantıklı mı? @return null (atıl) ya da gerekçe: "sampiyon_degil" (minyon/canavar işaretlendi),
	 * "can" (canım eşiğin altında), "kule" (hedef rakip kulesinin menzilinde), "sayi" (hedefin çevresinde sayıca az)
	 */
	String atilmaEngeli(LivingEntity h, double oran, String takim) {
		if (!(h instanceof ServerPlayer || h instanceof Kukla)) return "sampiyon_degil";
		if (oran < ayar("mcKarTopuAtilmaCan")) return "can";
		if (BotAlgi.rakipKulesinde(h, takim)) return "kule";
		double r = ayar("mcKarTopuSayiYaricap");
		int rakip = 0, dost = 1; // ben
		for (LivingEntity e : bot.level().getEntitiesOfClass(LivingEntity.class, h.getBoundingBox().inflate(r, 6, r), e -> e.isAlive())) {
			if (BotAlgi.yatay(e.position(), h.position()) > r) continue;
			if (e == h || rakipSampiyon(e, takim)) rakip++;
			else if (e != bot && e instanceof ServerPlayer p && Mac.katilimciMi(p) && !p.isSpectator() && !Mac.oluMu(p) && takim.equals(Takimlar.takimi(p))) dost++;
		}
		if (dost - rakip < ayar("mcKarTopuSayiFarki")) return "sayi";
		return null;
	}

	// --- Alışveriş -----------------------------------------------------------------------------------------------

	/** ARAM maçında bot bu eşyayı almaz mı ({@code aram.alinmazTurler}: orman yavrusu, totem)? Klasikte hep false. */
	static boolean alinmaz(String esya) {
		if (!MacModu.aram()) return false;
		JsonObject e = LolVeri.esya(esya);
		if (e == null || !e.has("tur")) return false;
		String tur = e.get("tur").getAsString();
		JsonArray l = Botlar.veri().getAsJsonObject("aram").getAsJsonArray("alinmazTurler");
		for (var t : l) if (t.getAsString().equals(tur)) return true;
		return false;
	}
}
