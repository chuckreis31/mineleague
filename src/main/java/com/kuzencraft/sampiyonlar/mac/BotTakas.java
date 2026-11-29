package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Botun koridor takası tepkisi (LoL koridor evresi). {@link BotZeka} her kararda (kule ve kaçış kararlarından sonra) sorar:
 * <ul>
 *   <li><b>Öldür:</b> rakibin canı birkaç düz vuruşuma ({@code oldurVurus}) yetiyorsa ve yakınsa minyonu bırakıp ona gider.</li>
 *   <li><b>Bana vuran rakip</b> ({@code karsilikSure} sn içinde): takas puanı ({@link #puan}: can farkı, seviye farkı, ona
 *       saldıracak dost minyonlar − bana saldıracak rakip minyonlar, hazır yetenek farkı, kendi kulem) {@code karsilikEsik}
 *       üstündeyse karşılık verir; menzilimde değilse {@code iceriMesafe} blok kadar içeri girer (yakın dövüşçüyü uzaktan
 *       dürtene; hazır yeteneğimin menzili de sayılır). Aleyhimeyse ya da yetişemiyorsam onun menzilinden çıkacak kadar koridorda geri çekilir ({@code geriSure} sn).</li>
 *   <li><b>Cezalandır:</b> rakip menzilimde, dost minyonuma vuruyor (son vuruş için öne çıktı) ve canım {@code cezaCan}
 *       üstündeyse kısa takas.</li>
 * </ul>
 * Eşikler {@code botlar.json} → zorluk; puan ağırlıkları {@code takasAgirlik}.
 */
final class BotTakas {
	enum Tur { YOK, OLDUR, KARSILIK, ICERI, CEZA, GERI }

	record Tepki(Tur tur, ServerPlayer hedef, double geriMesafe) {
		static final Tepki YOK = new Tepki(Tur.YOK, null, 0);
	}

	/** Bota son vuran rakip şampiyon ve oyun zamanı. */
	private record Vurus(ServerPlayer kim, long zaman) {}

	private static final Map<Bot, Vurus> SON_VURAN = new WeakHashMap<>();

	static void init() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, kaynak, ham, alinan, engel) -> {
			if (e instanceof Bot b && kaynak.getEntity() instanceof ServerPlayer p && p != b && alinan > 0
					&& !Takimlar.takimi(b).equals(Takimlar.takimi(p))) {
				SON_VURAN.put(b, new Vurus(p, b.level().getGameTime()));
			}
		});
	}

	private final BotZeka zeka;
	private final Bot bot;
	private int geriBitis = -1, iceriBitis = -1, cezaBekleme = -1;
	private ServerPlayer geriTehdit;
	/** Testler: karşılık / içeri girme / geri çekilme / cezalandırma sayısı. */
	int karsilikSayisi, iceriSayisi, geriSayisi, cezaSayisi;
	/** Testler: son "bana vuran" kararının gerekçesi (puan ayrıntısı ya da görünmez/kule/yetişemez). */
	String sonGerekce = "";

	BotTakas(BotZeka zeka) {
		this.zeka = zeka;
		this.bot = zeka.bot;
	}

	private double ayar(String a, double varsayilan) {
		JsonObject o = zeka.zorluk.ayar();
		return o.has(a) ? o.get(a).getAsDouble() : varsayilan;
	}

	private static double agirlik(String a, double varsayilan) {
		JsonObject o = Botlar.veri().getAsJsonObject("takasAgirlik");
		return o != null && o.has(a) ? o.get(a).getAsDouble() : varsayilan;
	}

	/** İçeri girme sürüyor mu (takas menzil dışındaki rakibin peşinden yürüyerek sürer; "dalganın önünde" diye bırakılmaz)? */
	boolean iceride(int sayac) {
		return sayac < iceriBitis;
	}

	Tepki karar(int sayac, boolean takasYeniBitti, Statlar st, double oran, double menzil, double yetenekMenzili, List<ServerPlayer> rakipler, List<Minyon> rakipMinyon,
			List<Minyon> dostMinyon, List<Kule> rakipKule) {
		boolean orman = "orman".equals(zeka.rol);
		String takim = Takimlar.takimi(bot);
		List<Kule> dostKule = dostKuleler(takim);

		// 1) Öldürme menzili: birkaç düz vuruşum yeter (kulesinin altına dalınmaz)
		double vurus = 0;
		ServerPlayer oldur = null;
		for (ServerPlayer p : rakipler) {
			if (kenar(bot, p) > menzil + ayar("savasMenzili", 2) || rakipKulesinde(p, rakipKule, dostMinyon)) continue;
			double v = Hasar.sonMiktar(bot, p, st.ad(), Hasar.Tur.FIZIKSEL);
			if (p.getHealth() <= v * ayar("oldurVurus", 0) && oran >= 0.25 && (oldur == null || p.getHealth() < oldur.getHealth())) {
				oldur = p;
				vurus = v;
			}
		}
		if (oldur != null && vurus > 0) return new Tepki(Tur.OLDUR, oldur, 0);

		// 2) Bana vuran rakip şampiyon
		Vurus v = SON_VURAN.get(bot);
		long simdi = bot.level().getGameTime();
		if (v != null && simdi - v.zaman <= ayar("karsilikSure", 2) * 20 && v.kim.isAlive() && !Mac.oluMu(v.kim)) {
			ServerPlayer h = v.kim;
			double rMenzil = rakipMenzili(h);
			double geri = rMenzil + 2.5;
			boolean gorunur = rakipler.contains(h);
			boolean benKulesinde = rakipKulesinde(bot, rakipKule, dostMinyon);
			sonGerekce = !gorunur ? "gorunmez" : benKulesinde ? "ben_kulede" : "o_kulede";
			if (gorunur && !benKulesinde && !rakipKulesinde(h, rakipKule, dostMinyon)) {
				double puan = puan(h, oran, rakipMinyon, dostMinyon, dostKule);
				sonGerekce = puanAyrinti;
				// Takas yeni bittiyse (LoL: vur-çekil) ancak açık üstünlükle sürdürülür; yoksa iki bot karşılıklı karşılıkla kilitlenir
				double esik = takasYeniBitti ? ayar("devamEsik", 0.2) : ayar("karsilikEsik", 0);
				if (puan >= esik) {
					double d = kenar(bot, h);
					if (d <= menzil + 0.5) {
						karsilikSayisi++;
						return new Tepki(Tur.KARSILIK, h, 0);
					}
					if (d <= Math.max(menzil, yetenekMenzili) + ayar("iceriMesafe", 0)) {
						iceriSayisi++;
						iceriBitis = sayac + 30;
						return new Tepki(Tur.ICERI, h, 0);
					}
					sonGerekce = String.format(java.util.Locale.ROOT, "yetisemez d=%.1f menzil=%.1f yetenek=%.1f", d, menzil, yetenekMenzili);
				}
			}
			if (orman) return Tepki.YOK; // ormancı koridorda değil: kaçışı BotZeka'nın can eşiği yönetir
			if (sayac >= geriBitis) geriSayisi++;
			geriBitis = sayac + (int) (ayar("geriSure", 2) * 20);
			geriTehdit = h;
			return new Tepki(Tur.GERI, h, geri);
		}
		// Geri çekilme sürüyor: tehdit hâlâ yakınsa menzilinin dışında kal
		if (sayac < geriBitis && geriTehdit != null && geriTehdit.isAlive() && !Mac.oluMu(geriTehdit)
				&& kenar(bot, geriTehdit) < rakipMenzili(geriTehdit) + 4) {
			return new Tepki(Tur.GERI, geriTehdit, rakipMenzili(geriTehdit) + 2.5);
		}

		// 3) Son vuruş için öne çıkan (dost minyonuma vuran) rakibi cezalandır
		if (orman || sayac < cezaBekleme || oran < ayar("cezaCan", 2)) return Tepki.YOK;
		int yakin = 0;
		for (Minyon m : rakipMinyon) if (m.distanceTo(bot) < 5) yakin++;
		if (yakin > ayar("takasMinyon", 2)) return Tepki.YOK;
		for (ServerPlayer p : rakipler) {
			if (kenar(bot, p) > menzil + 0.3 || rakipKulesinde(p, rakipKule, dostMinyon)) continue;
			for (Minyon m : dostMinyon) {
				if (m.getLastHurtByMob() == p && m.tickCount - m.getLastHurtByMobTimestamp() < 20) {
					cezaSayisi++;
					cezaBekleme = sayac + (int) (ayar("takasBekleme", 6) * 10);
					return new Tepki(Tur.CEZA, p, 0);
				}
			}
		}
		return Tepki.YOK;
	}

	/**
	 * Takas puanı (pozitif = lehime): can oranı farkı + seviye farkı + (ona saldıracak dost minyonlarım − bana saldıracak
	 * rakip minyonlar) + hazır yetenek farkı + kendi kulemin altındaysa kule.
	 */
	private String puanAyrinti = "";

	double puan(ServerPlayer h, double oran, List<Minyon> rakipMinyon, List<Minyon> dostMinyon, List<Kule> dostKule) {
		double hOran = h.getHealth() / Math.max(1, h.getMaxHealth());
		double p = (oran - hOran) * agirlik("can", 1);
		PlayerState ben = AbilityManager.durum(bot), o = AbilityManager.durum(h);
		if (ben != null && o != null && ben.statlar != null && o.statlar != null) {
			p += (ben.statlar.seviye - o.statlar.seviye) * agirlik("seviye", 0.08);
			p += (hazir(ben) - hazir(o)) * agirlik("yetenek", 0.06);
		}
		// Bana vuran rakip şampiyona dost minyonlar saldırır (yardım çağrısı); ona vurursam onun minyonları bana döner
		int dost = 0, rakip = 0;
		for (Minyon m : dostMinyon) if (m.distanceTo(h) < 7) dost++;
		for (Minyon m : rakipMinyon) if (m.distanceTo(bot) < 7) rakip++;
		p += Math.max(-6, Math.min(6, dost - rakip)) * agirlik("minyon", 0.04);
		for (Kule k : dostKule) if (k.sekilIcinde(h.getX(), h.getZ(), 1)) p += agirlik("kule", 0.4);
		puanAyrinti = String.format(java.util.Locale.ROOT, "puan=%.2f can=%.2f/%.2f minyon=%d-%d", p, oran, hOran, dost, rakip);
		return p;
	}

	/** Öğrenilmiş, beklemede olmayan, bedeli yeten Q/W/E sayısı. */
	private static int hazir(PlayerState ps) {
		Statlar st = ps.statlar;
		int n = 0;
		for (int i = 0; i < 3; i++) {
			if (st.derece[i] == 0 || ps.sayaclar[i] > 0) continue;
			if (st.veri.kaynak.bedelli() && st.mana < StatMotoru.manaBedeli(ps, i)) continue;
			n++;
		}
		return n;
	}

	private static double rakipMenzili(ServerPlayer p) {
		PlayerState ps = AbilityManager.durum(p);
		if (ps == null || ps.statlar == null) return 3;
		return Math.max(OtomatikSaldiri.temelMenzil(ps.statlar), ps.statlar.veri.yakin() ? 2.6 : 0);
	}

	/** Rakip kulesinin menzilinde ve altında onu oyalayacak minyonu yok (dalınmaz / orada takas edilmez). */
	private static boolean rakipKulesinde(LivingEntity e, List<Kule> rakipKule, List<Minyon> eninDostlari) {
		for (Kule k : rakipKule) {
			if (!k.sekilIcinde(e.getX(), e.getZ(), 1)) continue;
			boolean dost = false;
			for (Minyon m : eninDostlari) if (m.isAlive() && k.sekilIcinde(m.getX(), m.getZ(), 0.5)) dost = true;
			if (!dost) return true;
		}
		return false;
	}

	private List<Kule> dostKuleler(String takim) {
		List<Kule> l = new java.util.ArrayList<>();
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y instanceof Kule k && k.isAlive() && k.getTeam() != null && takim.equals(k.getTeam().getName()) && k.distanceTo(bot) < 30) l.add(k);
		}
		return l;
	}

	/** Gözden hedefin kutusuna en kısa mesafe ({@link OtomatikSaldiri} menzil ölçüsü). */
	private static double kenar(LivingEntity a, LivingEntity b) {
		Vec3 g = a.getEyePosition();
		AABB x = b.getBoundingBox();
		return g.distanceTo(new Vec3(Math.max(x.minX, Math.min(g.x, x.maxX)), Math.max(x.minY, Math.min(g.y, x.maxY)), Math.max(x.minZ, Math.min(g.z, x.maxZ))));
	}

	static { MacDurumu.sunucuDurunca("BotTakas", SON_VURAN::clear); } // sıfırlama defteri
}
