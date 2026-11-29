package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Botun dövüşü: rakip şampiyona karar ({@link #sampiyonKarari}: süren takas, öldürme, kısa takas, dürtme), takas durumu,
 * minyon seçimi (son vuruş tahmini), vurulacak yapı ve otomatik saldırı ({@link #saldir}).
 */
final class BotSavas {
	/** Seçilen minyon ve son vuruş mu (yoksa dalgayı itmek için vuruş). */
	record MinyonSecimi(Minyon minyon, boolean sonVurus) {}

	private final BotZeka z;
	private final Bot bot;

	// Takas (koridor evresi): rakibe kısa bir yetenek + saldırı, sonra geri çekilme
	ServerPlayer takasHedefi;
	boolean takasOldur;
	int takasBitis, takasBekleme, cekilBitis;
	private double takasBasCan;

	BotSavas(BotZeka z) {
		this.z = z;
		this.bot = z.bot;
	}

	private double ayar(String a) {
		return z.ayar(a);
	}

	/**
	 * Vurulacak rakip yapı (kule, inhibitör, nexus): yakında (12 blok) rakip minyon yokken, menzil + 6 içinde; kule ise dost
	 * minyon altındayken. Korunan yapı (sırası gelmemiş kule, açılmamış nexus) {@link OtomatikSaldiri#hedefOlabilir}'de elenir.
	 */
	LivingEntity yapiHedefi(List<Minyon> rakipMinyon, List<LivingEntity> rakipYapi, List<Minyon> dostMinyon, double menzil) {
		for (Minyon m : rakipMinyon) if (m.distanceTo(bot) < 12) return null;
		for (LivingEntity y : rakipYapi) {
			if (!OtomatikSaldiri.hedefOlabilir(bot, y) || z.kenarMesafe(y) > menzil + 6) continue;
			if (y instanceof Kule k && !BotAlgi.dostAltinda(k, dostMinyon)) continue;
			return y;
		}
		return null;
	}

	/**
	 * Kule kuşatması (Ar-Ge 4, 3.3): kule dost minyona vururken ya da altında dost minyon varken (bana değil) ve menzilimde (+4 blok; dalga itilirken +8)
	 * vurulabilirse o kule;
	 * yakında (8 blok) görünen rakip şampiyon varken yok (önce o).
	 */
	Kule kusatmaKulesi(BotAlgi a) {
		for (ServerPlayer p : a.rakipler) if (p.distanceTo(bot) < 8) return null;
		for (Kule k : a.rakipKule) {
			// Kule minyonu şampiyondan önce seçer: altında dost minyon varken (ve bana vurmuyorken) kuleye vurmak güvenli
			if (k.hedef() == bot || !(k.hedef() instanceof Minyon m && a.takim.equals(m.takim())) && !BotAlgi.dostAltinda(k, a.dostMinyon)) continue;
			if (!OtomatikSaldiri.hedefOlabilir(bot, k) || z.kenarMesafe(k) > a.menzil + (z.itmeSerbest ? 8 : 4)) continue;
			return k;
		}
		return null;
	}

	/**
	 * Rakip kulesi altına girmek (B4/B5) serbest mi: öldürme takasındaki rakip tek vuruşluk ({@code kuleDalisVurus}) ya da
	 * ormancı baskının saldırı evresinde, hedefin canı {@code baskin.kuleDalisCan} altında ve canım yetiyorsa.
	 */
	boolean kuleDalisi(Statlar st) {
		if (takasHedefi != null && takasOldur && tekVurus(takasHedefi, st)) return true;
		return z.orman.gankHedefi != null && z.orman.gankSaldiri && z.orman.baskinDalisi(z.orman.gankHedefi);
	}

	/** Rakip, menzilimdeki tek (ya da {@code kuleDalisVurus} kadar) düz vuruşluk canda mı (canım da yeterli)? */
	boolean tekVurus(LivingEntity p, Statlar st) {
		double kat = ayar("kuleDalisVurus");
		if (kat <= 0 || bot.getHealth() / Math.max(1, bot.getMaxHealth()) < ayar("kuleDalisCan")) return false;
		if (z.kenarMesafe(p) > z.menzil(st) + 1.5) return false;
		return p.getHealth() <= Hasar.sonMiktar(bot, p, st.ad(), Hasar.Tur.FIZIKSEL) * kat;
	}

	/**
	 * Rakip şampiyona ne yapılacağı (true = bu kararda iş bulundu). Süren takası sürdürür ya da bitirir; ölmek üzere olan
	 * rakibi (ormancı: baskında) kovalar; fırsat varsa kısa takas başlatır ya da uzaktan dürter.
	 */
	boolean sampiyonKarari(BotAlgi a) {
		PlayerState ps = a.ps;
		Statlar st = a.st;
		double oran = a.oran, menzil = a.menzil;
		List<ServerPlayer> rakipler = a.rakipler;
		List<Minyon> rakipMinyon = a.rakipMinyon, dostMinyon = a.dostMinyon;
		List<Kule> rakipKule = a.rakipKule;
		boolean sonVurus = a.sonVurus;
		BotYetenek yt = z.yetenek;
		boolean orman = "orman".equals(z.rol);
		if (takasHedefi != null) {
			// Saldırı menzilinde ölmek üzere başka bir rakip varsa ona geç (kaçan öldürmeler)
			ServerPlayer olumcul = null;
			for (ServerPlayer p : rakipler) {
				double po = p.getHealth() / Math.max(1, p.getMaxHealth());
				if (p != takasHedefi && po < ayar("oldurCan") && z.kenarMesafe(p) <= menzil + 0.3 && !z.kuleAltinda(p, rakipKule, dostMinyon)
						&& (olumcul == null || po < olumcul.getHealth() / olumcul.getMaxHealth())) olumcul = p;
			}
			ServerPlayer simdiki = takasHedefi;
			boolean simdikiOlur = simdiki.getHealth() / Math.max(1, simdiki.getMaxHealth()) < ayar("oldurCan") && z.kenarMesafe(simdiki) <= menzil + 0.3;
			if (olumcul != null && !simdikiOlur) takasBaslat(olumcul, true, oran);
			// Süren takasta tank/destek ultisi hazırsa açılışa çevir (K2)
			else if (!takasOldur && tankAcilisi(simdiki, ps, st, oran, simdiki.getHealth() / Math.max(1, simdiki.getMaxHealth()))) takasBaslat(simdiki, true, oran);
			ServerPlayer h = takasHedefi;
			boolean bitti = z.sayac >= takasBitis || !h.isAlive() || Mac.oluMu(h) || !rakipler.contains(h)
					|| z.kuleAltinda(h, rakipKule, dostMinyon) && !(takasOldur && tekVurus(h, st)) || oran < ayar("geriCekil") + 0.1;
			// Takasta beklenenden çok can gitti: vazgeç
			if (!takasOldur && oran < takasBasCan - 0.2) bitti = true;
			// Kovalama yok: menzilden çıkıp dalgamızın önüne kaçan rakibin peşine düşülmez
			if (!takasOldur && !orman && z.kenarMesafe(h) > menzil + 0.5 && z.hareket.dalganinOnunde(h) && !z.takas.iceride(z.sayac)) bitti = true;
			if (!bitti) {
				z.durum = takasOldur ? "oldur" : "takas";
				if (takasOldur) yt.buyuDene(h, st);
				yt.yetenekDene(h, ps, st);
				saldir(h, st);
				return true;
			}
			takasBitir();
		}
		if (oran < ayar("geriCekil") + 0.1) return false;
		// Menzildeki en iyi hedef (rakip kulesinin altındakine dalınmaz): düşük can + taşıyıcı + yakınlık − tank
		double savas = Math.max(menzil, yt.yetenekMenzili(ps, st)) + ayar("savasMenzili");
		ServerPlayer hedef = null;
		double enPuan = -Double.MAX_VALUE;
		for (ServerPlayer p : rakipler) {
			// Dost ormancının baskın hedefi daha uzaktan da seçilir (koridorcu baskına yürür, B5)
			boolean baskin = !orman && z.orman.ormanciBaskinda(p) && z.kenarMesafe(p) <= BotOrman.baskinAyar("koridorcuMenzil");
			if (z.kenarMesafe(p) > savas && !baskin) continue;
			if (z.kuleAltinda(p, rakipKule, dostMinyon) && !tekVurus(p, st) && !(baskin && z.orman.baskinDalisi(p))) continue;
			double puan = hedefPuani(p, savas) + (baskin ? 1 : 0);
			if (puan > enPuan) {
				enPuan = puan;
				hedef = p;
			}
		}
		if (hedef == null) return false;
		double hedefOran = hedef.getHealth() / Math.max(1, hedef.getMaxHealth());
		// Öldürme fırsatı: rakip ölmek üzere ve ben ondan iyiyim; ormancı baskında (dostu yanındayken) daha cesur
		boolean oldur = hedefOran < ayar("oldurCan") && oran > hedefOran + 0.15;
		if (orman && oran >= 0.45 && (z.sayac < z.orman.gankBitis || dostYakin(hedef)) && hedefOran < 0.75) oldur = true;
		// Koridorcu: dost ormancı bu rakibe baskında ve yanındaysa birlikte saldır
		if (!orman && oran >= 0.4 && z.orman.ormanciBaskinda(hedef)) oldur = true;
		// Tek vuruşluk rakip (kule altında da)
		if (tekVurus(hedef, st)) oldur = true;
		// Tank/destek açılışı (K2): ulti hazır, rakibin canı ultiTank altında ve benimkinden az değil → ultiyle gir
		if (!oldur && tankAcilisi(hedef, ps, st, oran, hedefOran)) oldur = true;
		if (oldur) {
			takasBaslat(hedef, true, oran);
			z.durum = "oldur";
			yt.buyuDene(hedef, st);
			yt.yetenekDene(hedef, ps, st);
			saldir(hedef, st);
			return true;
		}
		if (sonVurus || z.sayac < takasBekleme) return false;
		boolean firsat = takasFirsati(hedef, oran, hedefOran, rakipMinyon, dostMinyon);
		// Eşit canda da yerinden dürt (B4): canım takasCan üstünde, rakibinkinden en çok durtFark kadar az
		if (!firsat) {
			if (oran < ayar("takasCan") || oran - hedefOran < ayar("durtFark")) return false;
			if (yt.yetenekDene(hedef, ps, st)) {
				z.durum = "durt";
				takasBekleme = z.sayac + (int) (ayar("takasBekleme") * 10);
				return true;
			}
			return false;
		}
		if (z.kenarMesafe(hedef) <= menzil + 1.5) {
			// Saldırı menzilinde: kısa takas
			takasBaslat(hedef, false, oran);
			z.takasSayisi++;
			z.durum = "takas";
			yt.yetenekDene(hedef, ps, st);
			saldir(hedef, st);
			return true;
		}
		// Yalnız yetenek menzilinde: yerinden dürt (yürüyüp dalgayı bırakmaz)
		if (yt.yetenekDene(hedef, ps, st)) {
			z.durum = "durt";
			takasBekleme = z.sayac + (int) (ayar("takasBekleme") * 10);
			return true;
		}
		return false;
	}

	/**
	 * Hedef puanı (Ar-Ge 4, 1.6): eksik can oranı, taşıyıcıya (nişancı/büyücü) ek, tanka eksi, uzaklık eksi
	 * (ağırlıklar {@code botlar.json}: hedefTasiyici, hedefTank, hedefMesafe). Saldırı menzilinde ölmek üzere olan her zaman önde.
	 */
	private double hedefPuani(ServerPlayer p, double savas) {
		double po = p.getHealth() / Math.max(1, p.getMaxHealth());
		double puan = 1 - po;
		String tur = turu(p);
		if ("nisanci".equals(tur) || "buyucu".equals(tur)) puan += ayar("hedefTasiyici");
		else if ("tank".equals(tur)) puan -= ayar("hedefTank");
		puan -= ayar("hedefMesafe") * z.kenarMesafe(p) / Math.max(1, savas);
		if (po < ayar("oldurCan")) puan += 1;
		// Takımın ortak odağı (BotTakim): herkes aynı rakibe yüklensin
		if (p == BotTakim.get(Takimlar.takimi(bot)).odak) puan += BotTakim.ayar("odakBonus");
		return puan;
	}

	/** Şampiyonun bot türü (nisanci/buyucu/dovuscu/tank/destek; seçili değilse ""). */
	private static String turu(ServerPlayer p) {
		PlayerState ps = AbilityManager.durum(p);
		return ps == null || ps.sampiyon == null ? "" : Botlar.tur(ps.sampiyon);
	}

	/**
	 * Takas fırsatı (LoL koridor evresi): canım yeterli, yakınımda rakip minyon azken (minyonlar şampiyona vurana döner) ve
	 * rakip dezavantajlıysa: canı benimkinden belirgin az, dost minyonuma son vuruş yapıyor ya da yeteneklerinin çoğu beklemede.
	 */
	private boolean takasFirsati(ServerPlayer h, double oran, double hedefOran, List<Minyon> rakipMinyon, List<Minyon> dostMinyon) {
		if (oran < ayar("takasCan")) return false;
		int yakin = 0;
		for (Minyon m : rakipMinyon) if (m.distanceTo(bot) < 7) yakin++;
		if (yakin > z.ayarInt("takasMinyon")) return false;
		if (oran - hedefOran >= ayar("takasFark")) return true;
		for (Minyon m : dostMinyon) {
			if (m.getLastHurtByMob() == h && m.tickCount - m.getLastHurtByMobTimestamp() < 20) return true;
		}
		PlayerState hp = AbilityManager.durum(h);
		if (hp != null) {
			int beklemede = 0;
			for (int i = 0; i < 3; i++) if (hp.sayaclar[i] > 30) beklemede++;
			if (beklemede >= 2) return true;
		}
		return false;
	}

	void takasBaslat(ServerPlayer h, boolean oldur, double oran) {
		if (takasHedefi == h && takasOldur == oldur) return;
		takasHedefi = h;
		takasOldur = oldur;
		takasBasCan = oran;
		takasBitis = z.sayac + (oldur ? 20 * 6 : (int) (ayar("takasSure") * 20));
	}

	/** Takas bitti: bir süre yenisini başlatma, dalganın arkasına çekil. */
	void takasBitir() {
		boolean oldur = takasOldur;
		takasHedefi = null;
		takasOldur = false;
		takasBekleme = z.sayac + (int) (ayar("takasBekleme") * 20);
		if (!oldur) cekilBitis = z.sayac + (int) (ayar("cekilSure") * 20);
	}

	/**
	 * Tank/destek açılışı (K2, Taş Dev ultisi): ulti öğrenilmiş ve hazır, hedef ulti menzilinde, canı {@code ultiTank}
	 * altında ve benimkinden fazla değil, çevresinde (ultiYaricap + 4) benimle gelen dostlardan fazla rakip yok.
	 */
	private boolean tankAcilisi(ServerPlayer hedef, PlayerState ps, Statlar st, double oran, double hedefOran) {
		String tur = Botlar.tur(ps.sampiyon);
		if (!"tank".equals(tur) && !"destek".equals(tur)) return false;
		if (st.derece[3] == 0 || ps.sayaclar[3] > 0 || hedefOran >= ayar("ultiTank") || oran < hedefOran - 0.1) return false;
		if (st.veri.kaynak.bedelli() && st.mana < StatMotoru.manaBedeli(ps, 3)) return false;
		Nisan n = ps.sampiyon.nisan(3, ps.sampiyon.hudAktifSureler(ps));
		if (n.tur() == Nisan.Tur.DOST || n.menzil() > 0 && z.kenarMesafe(hedef) > n.menzil() + n.genislik() * 0.5) return false;
		String takim = Takimlar.takimi(bot);
		int rakip = 0, dost = 1;
		for (ServerPlayer p : bot.level().getEntitiesOfClass(ServerPlayer.class, hedef.getBoundingBox().inflate(ayar("ultiYaricap") + 4))) {
			if (p == bot || !Mac.katilimciMi(p) || Mac.oluMu(p) || p.isSpectator()) continue;
			if (takim.equals(Takimlar.takimi(p))) dost++;
			else if (BotAlgi.gorunur(takim, p)) rakip++;
		}
		return rakip <= dost;
	}

	/** Hedefin yakınında (10 blok) benden başka dost şampiyon var mı? */
	boolean dostYakin(LivingEntity hedef) {
		String takim = Takimlar.takimi(bot);
		for (ServerPlayer p : bot.level().getEntitiesOfClass(ServerPlayer.class, hedef.getBoundingBox().inflate(10))) {
			if (p != bot && Mac.katilimciMi(p) && !Mac.oluMu(p) && takim.equals(Takimlar.takimi(p))) return true;
		}
		return false;
	}

	// --- Minyonlar -----------------------------------------------------------------------------------------

	/**
	 * Orta: son vuruş (ölecekse vur, ölmek üzereyse bekle, yoksa it); kolay: menzildeki en zayıfa vur.
	 * {@code sonVurusTahmin} açıkken minyona vuruşum varana kadar (ve bir sonraki vuruşuma kadar) dost minyon ve kulelerden
	 * gelecek hasar tahmin edilir; vuruşum varmadan ölecek minyon bırakılır. İtme (son vuruş dışında vurma) yalnız rakip dalga
	 * dost dalgadan küçük değilken (dalgamız zaten itiyorsa vurmaz: minyonlar daha geç ve öngörülebilir ölür).
	 * @return seçilen minyon ve son vuruş mu; vurulacak minyon yoksa null
	 */
	MinyonSecimi minyonSec(List<Minyon> rakipMinyon, List<Minyon> dostMinyon, Statlar st, double menzil) {
		if (rakipMinyon.isEmpty()) return null;
		List<Minyon> l = new ArrayList<>(rakipMinyon);
		l.sort((a, b) -> Float.compare(a.getHealth(), b.getHealth()));
		// Grup kuşatmasında (BotTakim HEDEF) son vuruş beklenmez: dalga hızla itilir
		boolean sonVurus = ayar("sonVurus") > 0 && !z.hizliItme && !z.savunmada;
		boolean tahmin = sonVurus && ayar("sonVurusTahmin") > 0;
		List<Kule> dostKule = tahmin ? dostKuleler() : List.of();
		double aralik = Math.max(4, Math.round(20 / st.saldiriHizi()));
		double bekleme = Math.max(0, st.sonrakiSaldiri - bot.level().getGameTime());
		for (Minyon m : l) {
			double d = z.kenarMesafe(m);
			if (d > menzil + 5) continue;
			if (!sonVurus) return new MinyonSecimi(m, false);
			double vurus = Hasar.sonMiktar(bot, m, st.ad(), Hasar.Tur.FIZIKSEL);
			if (!tahmin) {
				if (m.getHealth() <= vurus * 1.05) return new MinyonSecimi(m, true);
				// Biraz sonra ölecek: vurma (dostu minyonlar indirsin), hazır bekle
				if (m.getHealth() <= vurus * 2.2) return null;
				continue;
			}
			// Vuruşumun varışı: saldırı beklemesi + yürüme (~0.25 blok/tick) + (uzaksa) mermi uçuşu
			double varis = bekleme + Math.max(0, d - menzil) * 4 + (menzil > 4 ? d / OtomatikSaldiri.MERMI_HIZI : 0);
			double h1 = m.getHealth() - gelenHasar(m, dostMinyon, dostKule, varis);
			if (h1 <= 0) continue; // vuruşum varmadan başkası kesecek
			if (h1 <= vurus * 1.05) return new MinyonSecimi(m, true);
			// Bir sonraki vuruşuma kadar son vuruş canına inecek: şimdi vurma (yoksa minyonlar keser), bekle
			double h2 = m.getHealth() - gelenHasar(m, dostMinyon, dostKule, varis + aralik);
			if (h2 <= vurus * ayar("sonVurusBekle")) return null;
		}
		if (tahmin) {
			int rakip = 0, dost = 0;
			for (Minyon m : rakipMinyon) if (m.distanceTo(bot) < 12) rakip++;
			for (Minyon m : dostMinyon) if (m.distanceTo(bot) < 12) dost++;
			if (dost > rakip && !z.itmeSerbest) return null;
		}
		// Ölmek üzere minyon yok: menzildeki en zayıfa vur (dalgayı it)
		for (Minyon m : l) {
			if (z.kenarMesafe(m) <= menzil + 0.3) return new MinyonSecimi(m, false);
		}
		return null;
	}

	/** Minyona {@code tick} içinde dost minyonlardan ve kulelerden gelmesi beklenen hasar (zırhtan sonra, ortalama). */
	private static double gelenHasar(Minyon m, List<Minyon> dostMinyon, List<Kule> dostKule, double tick) {
		double zirh = 100 / (100 + Math.max(0, m.zirh()));
		double g = 0;
		for (Minyon d : dostMinyon) {
			if (d.hedef() == m && d.isAlive()) g += d.saldiriHasari(m) * zirh * tick / d.saldiriAraligiTick();
		}
		if (!dostKule.isEmpty()) {
			double kuleAralik = 20 / com.kuzencraft.sampiyonlar.stat.LolVeri.yapilar().get("saldiriHizi").getAsDouble();
			for (Kule k : dostKule) if (k.hedef() == m) g += k.hasar(m, Mac.oyunSuresi() / 20.0) * tick / kuleAralik;
		}
		return g;
	}

	/** Yakındaki (30 blok) ayakta dost kuleler. */
	private List<Kule> dostKuleler() {
		String takim = Takimlar.takimi(bot);
		List<Kule> l = new ArrayList<>();
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y instanceof Kule k && k.isAlive() && k.getTeam() != null && takim.equals(k.getTeam().getName()) && k.distanceTo(bot) < 30) l.add(k);
		}
		return l;
	}

	/** Hedefe otomatik saldırı; menzil dışındaysa yaklaş. Uzak menzilli bot vururken durur, çok yakına gelene geri çekilir. */
	void saldir(LivingEntity hedef, Statlar st) {
		double menzil = z.menzil(st);
		double d = z.kenarMesafe(hedef);
		z.bakis = hedef;
		if (d <= menzil + 0.3) {
			z.saldiriHedefi = hedef;
			z.bak(hedef, false);
			OtomatikSaldiri.dene(bot, hedef);
			if (menzil > 4 && d < menzil * 0.45 && hedef instanceof ServerPlayer) {
				Vec3 geri = bot.position().subtract(hedef.position());
				geri = new Vec3(geri.x, 0, geri.z).normalize().scale(3);
				z.hedefNokta = bot.position().add(geri);
				z.durma = 0.5;
			} else {
				z.hedefNokta = null;
			}
		} else {
			z.hedefNokta = hedef.position();
			z.durma = Math.max(0.5, menzil * 0.8);
		}
	}
}
