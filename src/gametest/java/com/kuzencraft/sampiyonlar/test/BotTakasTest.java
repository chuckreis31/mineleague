package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.BotZeka;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Koridor takası (kullanıcı gözlemi: "düz vuruşla bir bot rakibi rahatça kesebiliyorum"): her koridorda bir mavi bot
 * (orta zekâ) minyon keserken, elle sürülen kırmızı bir "oyuncu" ({@link BotZeka#elle}) ona yalnız düz vuruşla saldırır.
 * Eşleşmeler: üst yakın (Kanlı Balta) ← yakın; orta yakın (Taş Dev) ← uzaktan dürten (Tilki Büyücü); alt uzak (Buz Okçusu)
 * ← uzak. Her biri iki tur, 30 sn. Ölçülen: botun ölümü/süresi, iki tarafın birbirine verdiği hasar (azami canın %'si),
 * tepki süresi (ilk vuruştan karşılık ya da geri çekilmeye), vurulurken karşılıksız ve yerinde kaldığı süre, geri çekilme,
 * karar dağılımı. Rapor "[TAKAS]" satırları.
 */
@Katman(Katman.GECE)
public class BotTakasTest extends TestTabani {
	public BotTakasTest() {
		super("TAKAS");
	}

	private TestServerContext sv;

	private static void yaz(String s) {
		System.out.println("[TAKAS] " + s);
	}

	private static String f(double d) {
		return String.format(Locale.ROOT, "%.2f", d);
	}

	/** Mavi bot (zekâ) ve onu döven kırmızı (elle). */
	static final String[][] ESLESME = {
			// mavi, kırmızı (Botlar.bosRol sırası: orta, üst, alt)
			{"tas_dev", "tilki_buyucu"},
			{"kanli_balta", "golge_ustasi"},
			{"buz_okcusu", "serif_nisanci"}};

	static final class Cift {
		Bot bot, saldirgan;
		String ad;
		boolean aktif;
		int bas, ilkVurus = -1, tepki = -1, karsilik = -1, geri = -1, botOlum = -1, saldirganOlum = -1;
		double botaHasar, saldirganaHasar, basIlerleme, enGeri;
		int vuruluyor, karsiliksizYerinde, csBas, csSon;
		double sonIlerleme;
		Vec3 basNokta;
		int sonBotaVurus = -1000;
		final Map<String, Integer> durum = new TreeMap<>();
		/** Vurulurken karşılıksız ve yerinde kaldığı tickler, botun durumuna göre (hangi karar bekletiyor). */
		final Map<String, Integer> karsiliksizDurum = new TreeMap<>();
		final List<String> gerekce = new ArrayList<>();
	}

	static volatile List<Cift> ciftler = List.of();
	private static boolean kayitli;
	static int zaman;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		this.c = context;
		if (!kayitli) {
			kayitli = true;
			ServerTickEvents.END_SERVER_TICK.register(BotTakasTest::tick);
			ServerLivingEntityEvents.AFTER_DAMAGE.register((e, kaynak, ham, alinan, engel) -> hasar(e, kaynak.getEntity(), alinan));
			// Saldırgan yalnız botla düello eder: minyonlar ona vurmaz (yoksa yardım çağrısıyla erken ölür, ölçüm bozulur)
			ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, kaynak, miktar) -> {
				for (Cift k : ciftler) {
					if (k.aktif && e == k.saldirgan && (kaynak.getEntity() instanceof Minyon || kaynak.getDirectEntity() instanceof Minyon)) return false;
				}
				return true;
			});
		}
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			sv = dunya.getServer();
			sv.runCommand("vadi kur onay");
			int bekle = 0;
			while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 90) {
				c.waitTicks(10);
				bekle += 10;
			}
			sv.runOnServer(s -> {
				VadiNoktalari.unut();
				Minyonlar.dalgalarKapali = false;
				Dukkan.pasifAltinKapali = false;
			});
			sv.runCommand("gamerule advance_time false");
			sv.runCommand("time set noon");
			sv.runCommand("gamemode spectator @p");
			olc();
			sv.runOnServer(s -> {
				ciftler = List.of();
				Mac.iptal(s);
				Botlar.temizle(s);
			});
		}
		if (!hatalar.isEmpty()) throw new AssertionError("BotTakasTest: " + String.join("; ", hatalar));
	}

	private void olc() {
		String h = sv.computeOnServer(s -> {
			Mac.iptal(s);
			Botlar.temizle(s);
			StringBuilder sb = new StringBuilder();
			for (String[] e : ESLESME) {
				String a = Botlar.ekle(s, Takimlar.MAVI, e[0], BotZeka.Zorluk.ORTA);
				String b = Botlar.ekle(s, Takimlar.KIRMIZI, e[1], BotZeka.Zorluk.ORTA);
				if (a != null || b != null) sb.append(a).append('/').append(b).append(' ');
			}
			for (Bot b : Botlar.hepsi()) if (Takimlar.KIRMIZI.equals(Takimlar.takimi(b))) b.zeka().elle = true;
			return sb.isEmpty() ? Mac.baslat(s) : sb.toString();
		});
		kontrol("botlar eklendi, maç başladı", h, h == null);
		int t = 0;
		while (Mac.asama() != Mac.Asama.OYUN && t < 20 * 60) {
			c.waitTicks(20);
			t += 20;
		}
		kontrol("oyun başladı", Mac.asama(), Mac.asama() == Mac.Asama.OYUN);
		// İlk dalgalar buluşsun (ilk dalga 0:30; koridorların ortası ~1:00). Sprint kendi süresini tamamlar: eskiden
		// oyun süresi yoklanıp yarıda durduruluyordu; yoklamalar arasında sprint değişken sayıda tick koştuğu için ölçüm
		// her koşuda başka bir dalga anında başlıyordu (karşılıksız oranı %25-45 oynuyordu)
		sv.runCommand("tick sprint 1150");
		t = 0;
		while (sv.computeOnServer(s -> s.tickRateManager().isSprinting()) && t < 20 * 60) {
			c.waitTicks(5);
			t += 5;
		}
		// T7: "önce" (takas tepkisi kapalı) ölçümü yalnız bilgi içindi ve her koşuda süreyi ikiye katlıyordu: artık isteğe
		// bağlı (-Dsampiyonlar.botTakasOnce). Botların zarı tohumlu, kritik kapalı: aynı koşu aynı karar dizisini üretsin.
		boolean once = Boolean.getBoolean("sampiyonlar.botTakasOnce");
		sv.runOnServer(s -> com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.kritikZar = () -> 1.0);
		for (boolean kapali : once ? new boolean[] {true, false} : new boolean[] {false}) {
			sv.runOnServer(s -> BotZeka.takasKapali = kapali);
			sv.runOnServer(BotTakasTest::tohumla);
			yaz("=== " + (kapali ? "ÖNCE (takas tepkisi kapalı)" : "SONRA (BotTakas açık)") + " ===");
			List<Map<String, Object>> sonuclar = turlar();
			ozet(sonuclar, !kapali);
		}
		sv.runOnServer(s -> BotZeka.takasKapali = false);
	}

	/**
	 * Bot zekâsının zarını sabit tohumla başlatır (BotZeka'ya dokunmadan, yansımayla: alan adı değişirse yalnız uyarı
	 * yazar, ölçüm tohumsuz sürer).
	 */
	private static void tohumla(MinecraftServer s) {
		long tohum = 1717;
		for (Bot b : Botlar.hepsi()) {
			try {
				java.lang.reflect.Field f = null;
				for (Class<?> k = b.zeka().getClass(); k != null && f == null; k = k.getSuperclass()) {
					for (java.lang.reflect.Field x : k.getDeclaredFields()) {
						if (net.minecraft.util.RandomSource.class.isAssignableFrom(x.getType())) f = x;
					}
				}
				if (f == null) {
					yaz("uyarı: bot zarı bulunamadı (tohumsuz)");
					return;
				}
				f.setAccessible(true);
				((net.minecraft.util.RandomSource) f.get(b.zeka())).setSeed(tohum++);
			} catch (ReflectiveOperationException | RuntimeException e) {
				yaz("uyarı: bot zarı tohumlanamadı: " + e);
				return;
			}
		}
	}

	private List<Map<String, Object>> turlar() {
		List<Map<String, Object>> sonuclar = new ArrayList<>();
		for (int tur = 1; tur <= 2; tur++) {
			hazirla(tur);
			int s0 = 0;
			while (s0 < 20 * 32 && sv.computeOnServer(s -> {
				for (Cift k : ciftler) if (k.aktif) return true;
				return false;
			})) {
				c.waitTicks(10);
				s0 += 10;
				if (tur == 1 && s0 == 20 * 4) {
					// Orta koridor ekranı
					Vec3 p = sv.computeOnServer(s -> ciftler.get(0).bot.position());
					sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp " + gercekAd(sv) + " %.1f %.1f %.1f facing %.1f %.1f %.1f", p.x - 6, p.y + 8, p.z - 6, p.x, p.y, p.z));
					c.waitTicks(5);
					c.takeScreenshot("bot-takas-orta");
				}
			}
			sv.runOnServer(s -> {
				for (Cift k : ciftler) bitir(k);
			});
			for (Cift k : sv.computeOnServer(s -> ciftler)) {
				String satir = rapor(k, tur);
				yaz(satir);
				Map<String, Object> m = new TreeMap<>();
				m.put("ad", k.ad);
				m.put("olum", k.botOlum >= 0);
				m.put("hasar", k.saldirganaHasar);
				m.put("karsiliksiz", k.vuruluyor == 0 ? 0 : (double) k.karsiliksizYerinde / k.vuruluyor);
				m.put("tepki", k.tepki < 0 || k.ilkVurus < 0 ? -1 : k.tepki - k.ilkVurus);
				sonuclar.add(m);
			}
		}
		return sonuclar;
	}

	private void ozet(List<Map<String, Object>> sonuclar, boolean denetle) {
		for (int i = 0; i < ESLESME.length; i++) {
			int olum = 0, n = 0;
			double hasar = 0, karsiliksiz = 0;
			for (Map<String, Object> m : sonuclar) {
				if (!m.get("ad").equals(ESLESME[i][0])) continue;
				n++;
				if ((boolean) m.get("olum")) olum++;
				hasar += (double) m.get("hasar");
				karsiliksiz += (double) m.get("karsiliksiz");
			}
			String satir = String.format(Locale.ROOT, "ÖZET %s ← %s: ölüm %d/%d, saldırgana ort. hasar %%%.0f, vurulurken karşılıksız+yerinde ort. %%%.0f",
					ESLESME[i][0], ESLESME[i][1], olum, n, 100 * hasar / Math.max(1, n), 100 * karsiliksiz / Math.max(1, n));
			if (denetle) kontrol(satir + " (karşılıksız ≤ %35)", f(karsiliksiz / Math.max(1, n)), karsiliksiz / Math.max(1, n) <= 0.35);
			else yaz(satir);
		}
	}

	/** Bir tur: ölüleri dirilt, seviyeleri eşitle, canları doldur, saldırganı botun önüne (rakip dalga yönüne) koy. */
	private void hazirla(int tur) {
		sv.runOnServer(s -> {
			for (Bot b : Botlar.hepsi()) if (Mac.oluMu(b)) Mac.istatistik(b).oluSure = 1;
		});
		c.waitTicks(30);
		// Mavi botlar koridorda rakip minyonların yanına gelsin
		int t = 0;
		while (t < 20 * 40 && !sv.computeOnServer(s -> {
			for (Bot b : Botlar.hepsi()) {
				if (!Takimlar.MAVI.equals(Takimlar.takimi(b))) continue;
				if (Mac.oluMu(b) || rakipMinyon(b, 12) == null) return false;
			}
			return true;
		})) {
			c.waitTicks(20);
			t += 20;
		}
		yaz("tur " + tur + ": mavi botlar rakip dalgada (" + t / 20 + " sn bekleme)");
		sv.runOnServer(s -> {
			List<Cift> l = new ArrayList<>();
			List<Bot> mavi = new ArrayList<>(), kirmizi = new ArrayList<>();
			for (Bot b : Botlar.hepsi()) (Takimlar.MAVI.equals(Takimlar.takimi(b)) ? mavi : kirmizi).add(b);
			for (int i = 0; i < ESLESME.length; i++) {
				Cift k = new Cift();
				k.ad = ESLESME[i][0];
				for (Bot b : mavi) if (ESLESME[i][0].equals(AbilityManager.durum(b).sampiyon.id())) k.bot = b;
				for (Bot b : kirmizi) if (ESLESME[i][1].equals(AbilityManager.durum(b).sampiyon.id())) k.saldirgan = b;
				Statlar bs = AbilityManager.durum(k.bot).statlar, ss = AbilityManager.durum(k.saldirgan).statlar;
				while (ss.seviye < bs.seviye) StatMotoru.tpVer(k.saldirgan, ss, LolVeri.sonrakiTp(ss.seviye) - ss.tp);
				for (Bot b : new Bot[] {k.bot, k.saldirgan}) {
					b.setHealth(b.getMaxHealth());
					PlayerState ps = AbilityManager.durum(b);
					ps.statlar.mana = ps.statlar.maxMana();
				}
				// Saldırgan: botun rakip dalga tarafında, kendi menzilinin biraz dışında
				Minyon m = rakipMinyon(k.bot, 16);
				Vec3 yon = m == null ? new Vec3(1, 0, 1) : m.position().subtract(k.bot.position());
				yon = new Vec3(yon.x, 0, yon.z).normalize();
				double d = OtomatikSaldiri.temelMenzil(ss) + 2;
				Vec3 p = k.bot.position().add(yon.scale(d));
				ServerLevel lv = (ServerLevel) k.bot.level();
				k.saldirgan.teleportTo(lv, p.x, VadiNoktalari.guvenliY(lv, p.x, k.bot.getY() + 2, p.z), p.z, java.util.Set.of(), 0, 0, true);
				k.bas = zaman;
				k.basNokta = k.saldirgan.position();
				k.aktif = true;
				k.basIlerleme = k.sonIlerleme = k.enGeri = k.bot.zeka().koridorIlerlemesi();
				k.csBas = Mac.istatistik(k.bot).minyon;
				yaz(String.format(Locale.ROOT, "tur %d %s sv%d ← %s sv%d, mesafe %.1f", tur, k.ad, bs.seviye, ESLESME[i][1], ss.seviye, k.bot.distanceTo(k.saldirgan)));
				l.add(k);
			}
			ciftler = l;
		});
	}

	private static Minyon rakipMinyon(Bot b, double r) {
		String takim = Takimlar.takimi(b);
		Minyon en = null;
		for (Minyon m : b.level().getEntitiesOfClass(Minyon.class, b.getBoundingBox().inflate(r, 6, r), m -> m.isAlive() && !takim.equals(m.takim()))) {
			if (en == null || m.distanceTo(b) < en.distanceTo(b)) en = m;
		}
		return en;
	}

	private static void hasar(LivingEntity e, net.minecraft.world.entity.Entity kaynak, float miktar) {
		for (Cift k : ciftler) {
			if (!k.aktif) continue;
			if (e == k.bot && kaynak == k.saldirgan) {
				k.botaHasar += miktar / k.bot.getMaxHealth();
				if (k.ilkVurus < 0) k.ilkVurus = zaman;
				k.sonBotaVurus = zaman;
			} else if (e == k.saldirgan && kaynak == k.bot) {
				k.saldirganaHasar += miktar / k.saldirgan.getMaxHealth();
			}
		}
	}

	private static void tick(MinecraftServer s) {
		zaman++;
		for (Cift k : ciftler) {
			if (!k.aktif) continue;
			try {
				surdur(k);
			} catch (RuntimeException ex) {
				yaz("hata: " + ex);
				k.aktif = false;
			}
		}
	}

	/** Saldırganı sür (yalnız düz vuruş, menzile yürü) ve botu ölç. */
	private static void surdur(Cift k) {
		Bot b = k.bot, a = k.saldirgan;
		if (Mac.oluMu(b) || !b.isAlive()) {
			k.botOlum = zaman - k.bas;
			bitir(k);
			return;
		}
		if (Mac.oluMu(a) || !a.isAlive()) {
			k.saldirganOlum = zaman - k.bas;
			bitir(k);
			return;
		}
		if (zaman - k.bas >= 20 * 30) {
			bitir(k);
			return;
		}
		Statlar st = AbilityManager.durum(a).statlar;
		double menzil = OtomatikSaldiri.temelMenzil(st);
		double d = kenar(a, b);
		// Koridorda kalır, dalmaz: başladığı yerden en fazla 10 blok kovalar (botun kaçışı/geri çekilmesi işe yarar)
		Vec3 hedef = b.position();
		Vec3 fark = hedef.subtract(k.basNokta);
		if (fark.horizontalDistance() > 10) hedef = k.basNokta.add(new Vec3(fark.x, 0, fark.z).normalize().scale(10));
		if (d > menzil - 0.2) a.zeka().elleYuru(hedef, 0.3, b);
		else a.zeka().elleYuru(null, 1, b);
		Vec3 g = a.getEyePosition(), h = b.getBoundingBox().getCenter().subtract(g);
		a.setYRot((float) (Math.toDegrees(Math.atan2(-h.x, h.z))));
		a.setYHeadRot(a.getYRot());
		OtomatikSaldiri.dene(a, b);

		// Ölçüm
		BotZeka z = b.zeka();
		k.durum.merge(z.durum.isEmpty() ? "(bos)" : z.durum, 1, Integer::sum);
		double il = z.koridorIlerlemesi();
		k.enGeri = Math.min(k.enGeri, il);
		boolean hedefliyor = z.saldiriHedefi() == a || "takas".equals(z.durum) || "oldur".equals(z.durum) || "durt".equals(z.durum) || "iceri".equals(z.durum);
		boolean geriGidiyor = il < k.sonIlerleme - 0.03;
		if (k.ilkVurus >= 0) {
			if (k.karsilik < 0 && hedefliyor) k.karsilik = zaman;
			if (k.geri < 0 && k.basIlerleme - il > 3) k.geri = zaman;
			if (k.tepki < 0 && (hedefliyor || geriGidiyor && k.basIlerleme - il > 1)) k.tepki = zaman;
			if (zaman - k.sonBotaVurus < 20) {
				k.vuruluyor++;
				if (!hedefliyor && !geriGidiyor) {
					k.karsiliksizYerinde++;
					k.karsiliksizDurum.merge(z.durum.isEmpty() ? "(bos)" : z.durum, 1, Integer::sum);
				}
			}
		}
		k.sonIlerleme = il;
		if ((zaman - k.bas) % 40 == 0 && k.gerekce.size() < 8) k.gerekce.add(z.durum + ":" + z.takasGerekcesi());
	}

	private static void bitir(Cift k) {
		if (!k.aktif) return;
		k.aktif = false;
		k.csSon = Mac.istatistik(k.bot).minyon;
		k.saldirgan.zeka().elleYuru(null, 1, null);
	}

	private static double kenar(LivingEntity a, LivingEntity b) {
		Vec3 g = a.getEyePosition();
		AABB x = b.getBoundingBox();
		return g.distanceTo(new Vec3(Math.max(x.minX, Math.min(g.x, x.maxX)), Math.max(x.minY, Math.min(g.y, x.maxY)), Math.max(x.minZ, Math.min(g.z, x.maxZ))));
	}

	private static String rapor(Cift k, int tur) {
		return String.format(Locale.ROOT,
				"tur %d %s: bot öldü %s, saldırgan öldü %s | bota hasar %%%.0f, saldırgana hasar %%%.0f | tepki %s sn (karşılık %s, geri >3 blok %s) |"
						+ " vurulurken karşılıksız+yerinde %d/%d %s | en fazla geri %.1f blok | CS %d | durum %s",
				tur, k.ad, k.botOlum < 0 ? "hayır" : f(k.botOlum / 20.0) + " sn", k.saldirganOlum < 0 ? "hayır" : f(k.saldirganOlum / 20.0) + " sn",
				100 * k.botaHasar, 100 * k.saldirganaHasar, sure(k, k.tepki), sure(k, k.karsilik), sure(k, k.geri),
				k.karsiliksizYerinde, k.vuruluyor, k.karsiliksizDurum, k.basIlerleme - k.enGeri, k.csSon - k.csBas, k.durum) + " | gerekçe (2 sn arayla): " + k.gerekce;
	}

	private static String sure(Cift k, int t) {
		return t < 0 || k.ilkVurus < 0 ? "-" : f((t - k.ilkVurus) / 20.0);
	}
}
