package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Orman rolü: kendi yarısındaki kampları rota sırasıyla ({@link #ROTA}) keser, büyük canavara Çarpma; kamp yoksa doğacak
 * kampta bekler. Baskın (Ar-Ge 4, 2.2): ilk tam turdan sonra en iyi hedefi puanlar, yaklaşma (çalı/yan yol) → pusu →
 * saldırı. Koridorcular {@link #ormanciBaskinda} ile baskına katılır.
 */
final class BotOrman {
	private final BotZeka z;
	private final Bot bot;

	private int rotaIndeks;
	ServerPlayer gankHedefi;
	int gankBitis;
	// Baskın (Ar-Ge 4, 2.2): yaklaşma (çalı/yan yol) → pusu → saldırı; ilk tam turdan sonra
	private Vec3 gankYaklasma;
	boolean gankSaldiri;
	private int gankBaslangic, gankDegerlendir, gankAra, gankGorunmez, gankPusu;
	private Mac.Istatistik ormanMaci;
	private final java.util.Set<Orman.Kamp> kesilenler = new java.util.HashSet<>();
	private Orman.Kamp sonKamp;
	private boolean ilkTurBitti;

	BotOrman(BotZeka z) {
		this.z = z;
		this.bot = z.bot;
	}

	/** Ormancı rotası (LoL'deki kırmızıdan başlayan tam temizlik): Kızıl Dikenli → Kayalar → Yırtıcılar → Kurtlar → Mavi Bekçi → Kurbağa. */
	static final String[] ROTA = {"kizil_diken", "kayalar", "yirticilar", "kurtlar", "mavi_bekci", "kurbaga"};

	/**
	 * Orman rolü: kendi yarısındaki kampları rota sırasıyla keser (yanında saldırdığı kamp varsa önce onu bitirir), büyük
	 * canavarı Çarpma ile bitirir (Çarpma yükü doluysa boşa gitmesin diye erken de kullanır). Kesilecek kamp yoksa
	 * yakında doğacak kampın başında bekler; uzun süre kamp yoksa görünen bir rakibe baskın (gank) yapar, canı azsa geri çağırır.
	 */
	void orman(PlayerState ps, Statlar st, double oran, List<Kule> rakipKule, List<ServerPlayer> rakipler) {
		String takim = Takimlar.takimi(bot);
		Mac.Istatistik ist = Mac.istatistik(bot);
		if (ist != ormanMaci) {
			// Yeni maç: ilk tur ve baskın durumu sıfır
			ormanMaci = ist;
			kesilenler.clear();
			sonKamp = null;
			ilkTurBitti = false;
			gankHedefi = null;
			gankAra = 0;
		}
		List<Orman.Kamp> kendi = kendiKamplari(takim);
		// İlk tam tur: hedeflediğim kamp öldüyse kesildi say (LoL: tam temizlik ~3:15-3:30)
		if (sonKamp != null && canliUye(sonKamp, takim) == null) {
			kesilenler.add(sonKamp);
			sonKamp = null;
		}
		if (!ilkTurBitti && (kesilenler.containsAll(kendi) || Mac.oyunSuresi() > 20 * 60 * 4)) ilkTurBitti = true;
		// Süren baskın
		if (gankHedefi != null && gankSurdur(ps, st, oran)) return;

		Orman.Kamp kamp = null;
		// Yakında (saldırdığı) canlı kamp: önce o bitsin
		for (Orman.Kamp k : kendi) {
			if (canliUye(k, takim) != null && BotAlgi.yatay(k.merkez, bot.position()) < 10) kamp = k;
		}
		boolean basinda = kamp != null;
		if (kamp == null && ilkTurBitti) {
			// İlk turdan sonra (baskından dönüşte de) yoldaki / en yakın canlı kamp
			for (Orman.Kamp k : kendi) {
				if (canliUye(k, takim) != null && (kamp == null || BotAlgi.yatay(k.merkez, bot.position()) < BotAlgi.yatay(kamp.merkez, bot.position()))) kamp = k;
			}
		}
		if (kamp == null) {
			for (int i = 0; i < ROTA.length && kamp == null; i++) {
				String tur = ROTA[(rotaIndeks + i) % ROTA.length];
				for (Orman.Kamp k : kendi) {
					if (k.tur.equals(tur) && canliUye(k, takim) != null) {
						kamp = k;
						rotaIndeks = (rotaIndeks + i) % ROTA.length;
						break;
					}
				}
			}
		}
		if (!basinda) {
			// Kamplar arası: baskın fırsatı (ilk turdan sonra, saniyede bir değerlendirilir)
			if (ilkTurBitti && z.sayac >= gankAra && z.sayac >= gankDegerlendir) {
				gankDegerlendir = z.sayac + 20;
				if (gankBaslat(ps, st, oran, kamp != null) && gankSurdur(ps, st, oran)) return;
			}
			// Altın biriktiyse: kamp yokken / canım azken / uzak kampa yürümeden geri çağır
			boolean uygun = kamp == null || oran < 0.6 || BotAlgi.yatay(kamp.merkez, bot.position()) > 35;
			if (z.dukkan.geriDon(oran, st, rakipler, rakipKule, uygun)) return;
		}
		if (kamp != null) {
			sonKamp = kamp;
			z.durum = "orman";
			// Kampın görünen en az canlısı (küçükler hızlı düşsün, alınan hasar azalsın); Çarpma büyük canavara
			OrmanCanavari hedef = null;
			for (OrmanCanavari c : kamp.uyeler()) {
				if (c.isAlive() && BotAlgi.gorunur(takim, c) && (hedef == null || c.getHealth() < hedef.getHealth())) hedef = c;
			}
			if (hedef == null) {
				// Kamp sisin içinde (ormancı yerini ve zamanını bilir): kampa yürü, yaklaşınca görünür
				z.hedefNokta = kamp.merkez;
				z.durma = 2;
				return;
			}
			carpmaDene(kamp);
			if (z.kenarMesafe(hedef) <= z.menzil(st) + 2) z.yetenek.yetenekDene(hedef, ps, st);
			z.savas.saldir(hedef, st);
			return;
		}
		// Kesilecek kamp yok: can azsa üsse dön (yenilenip eşya alsın)
		if (oran < 0.6) {
			z.geriCekil = true;
			z.hareket.kac(z.hareket.enYakinKoridor(), oran, List.of(), List.of(), rakipKule, ps, st);
			return;
		}
		// En yakında doğacak kamp
		Orman.Kamp sonraki = null;
		for (Orman.Kamp k : kendi) {
			if (k.dogacak() < 0) continue;
			if (sonraki == null || k.dogacak() < sonraki.dogacak()) sonraki = k;
		}
		z.durum = "orman_bekle";
		if (sonraki == null) {
			z.dur();
			return;
		}
		z.hedefNokta = sonraki.merkez;
		z.durma = 3;
	}

	/** Kendi yarısındaki kamplar (kendi üssüne rakip üssünden yakın olanlar). */
	private List<Orman.Kamp> kendiKamplari(String takim) {
		VadiNoktalari n = VadiNoktalari.get(bot.level().getServer());
		Vec3 kendiUs = n.us(takim).konum(), karsi = n.us(Takimlar.MAVI.equals(takim) ? Takimlar.KIRMIZI : Takimlar.MAVI).konum();
		List<Orman.Kamp> l = new ArrayList<>();
		for (Orman.Kamp k : Orman.kamplar()) if (BotAlgi.yatay(k.merkez, kendiUs) <= BotAlgi.yatay(k.merkez, karsi)) l.add(k);
		return l;
	}

	/** Kampın canlı bir canavarı (sis sayılmaz: kendi ormanındaki kampların zamanını oyuncu da bilir; vurmak için görmek gerekir). */
	private static OrmanCanavari canliUye(Orman.Kamp k, String takim) {
		for (OrmanCanavari c : k.uyeler()) if (c.isAlive()) return c;
		return null;
	}

	/**
	 * Çarpma: menzildeki büyük canavarın canı Çarpma hasarına inince (LoL'deki "smite"). Yük doluyken (ikinci yük boşa
	 * dolmasın) canı yarının altındaki büyük canavara hemen.
	 */
	private void carpmaDene(Orman.Kamp kamp) {
		String[] b = SihirdarBuyuleri.secili(bot);
		int yuva = b[0].equals("carpma") ? 0 : b[1].equals("carpma") ? 1 : -1;
		if (yuva < 0) return;
		int yuk = SihirdarBuyuleri.carpmaYuku(bot);
		if (yuk <= 0 || SihirdarBuyuleri.kalanTick(bot, yuva) > 0) return;
		JsonObject c = SihirdarBuyuleri.buyu("carpma");
		double menzil = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(c.get("menzil").getAsDouble());
		boolean dolu = yuk >= c.get("enFazlaYuk").getAsInt();
		for (OrmanCanavari m : kamp.uyeler()) {
			if (!m.isAlive() || !buyukCanavar(m) || Math.max(0, m.distanceTo(bot) - m.getBbWidth() / 2) > menzil - 0.3) continue;
			double hasar = Hasar.sonMiktar(bot, m, OrmanYavrusu.carpmaHasari(bot), Hasar.Tur.GERCEK) * z.ayar("carpmaPayi");
			if (m.getHealth() > hasar && !(dolu && m.getHealth() < m.getMaxHealth() * 0.5)) continue;
			z.bak(m, false);
			SihirdarBuyuleri.kullan(bot, yuva);
			if (SihirdarBuyuleri.carpmaYuku(bot) < yuk) z.carpmaSayisi++;
			return;
		}
	}

	/** Epik canavara Çarpma (takım amacı, {@link BotTakim}): menzilde ve canı Çarpma hasarının {@code carpmaPayi} katına inince. */
	void carpmaEpik(EpikCanavar m) {
		String[] b = SihirdarBuyuleri.secili(bot);
		int yuva = b[0].equals("carpma") ? 0 : b[1].equals("carpma") ? 1 : -1;
		if (yuva < 0 || !m.isAlive() || SihirdarBuyuleri.carpmaYuku(bot) <= 0 || SihirdarBuyuleri.kalanTick(bot, yuva) > 0) return;
		double menzil = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(SihirdarBuyuleri.buyu("carpma").get("menzil").getAsDouble());
		if (Math.max(0, m.distanceTo(bot) - m.getBbWidth() / 2) > menzil - 0.3) return;
		double hasar = Hasar.sonMiktar(bot, m, OrmanYavrusu.carpmaHasari(bot), Hasar.Tur.GERCEK) * z.ayar("carpmaPayi");
		if (m.getHealth() > hasar) return;
		int yuk = SihirdarBuyuleri.carpmaYuku(bot);
		z.bak(m, false);
		SihirdarBuyuleri.kullan(bot, yuva);
		if (SihirdarBuyuleri.carpmaYuku(bot) < yuk) z.carpmaSayisi++;
	}

	private static boolean buyukCanavar(OrmanCanavari c) {
		for (var e : OrmanYavrusu.veri().getAsJsonArray("buyukler")) if (e.getAsString().equals(c.tur())) return true;
		return false;
	}

	// --- Baskın (Ar-Ge 4, 2.2) ------------------------------------------------------------------------------

	/** botlar.json "baskin" ayarı. */
	static double baskinAyar(String a) {
		return Botlar.veri().getAsJsonObject("baskin").get(a).getAsDouble();
	}

	private double baskinEsik() {
		return Botlar.veri().getAsJsonObject("baskin").getAsJsonObject("esik").get(z.zorluk.id).getAsDouble();
	}

	/** Baskında kule altına girmek serbest mi (hedefin canı az, benimki yeterli)? */
	boolean baskinDalisi(ServerPlayer h) {
		double hOran = h.getHealth() / Math.max(1, h.getMaxHealth());
		double oran = bot.getHealth() / Math.max(1, bot.getMaxHealth());
		return hOran < baskinAyar("kuleDalisCan") && oran > baskinAyar("vazgecCan") + 0.15;
	}

	/**
	 * En iyi baskın hedefini puanlar; eşiği geçerse baskını başlatır. Kampı canlıyken eşik {@code kampVar} kadar yüksek
	 * (kesilecek kampı bırakmak da bir bedel).
	 */
	private boolean gankBaslat(PlayerState ps, Statlar st, double oran, boolean kampVar) {
		z.sonBaskinPuani = -1000;
		if (oran < baskinAyar("can")) return false;
		String takim = Takimlar.takimi(bot);
		ServerPlayer en = null;
		double enPuan = -1000;
		for (ServerPlayer p : Mac.katilimcilar(bot.level().getServer())) {
			if (Mac.oluMu(p) || p.isSpectator() || !p.isAlive() || takim.equals(Takimlar.takimi(p))) continue;
			double puan = gankPuani(p, ps, st, takim);
			if (puan > enPuan) {
				enPuan = puan;
				en = p;
			}
		}
		z.sonBaskinPuani = enPuan;
		if (en != null) {
			z.baskinDegerlendirme++;
			z.baskinPuanToplam += enPuan;
			z.baskinEnIyi = Math.max(z.baskinEnIyi, enPuan);
		}
		if (en == null || enPuan < baskinEsik() + (kampVar ? baskinAyar("kampVar") : 0)) return false;
		gankHedefi = en;
		gankBaslangic = z.sayac;
		gankSaldiri = false;
		gankGorunmez = 0;
		gankPusu = 0;
		gankBitis = 0;
		gankYaklasma = caliBul(en);
		z.baskinSayisi++;
		return true;
	}

	/**
	 * Baskın puanı (yüksek = iyi). Koridordaki (çizgiye 16 bloktan yakın), görünen, kulesinin altında olmayan rakip:
	 * eksik canı, kendi kulesinden uzaklığı (dalga bizim tarafa itilmiş), yanında dost koridorcumuz (ve onun canı),
	 * çevredeki sayı farkı, rakip ormancının bilinen yeri, hazır ulti / Sıçrama, uzaklık. Ağırlıklar {@code botlar.json → baskin}.
	 */
	private double gankPuani(ServerPlayer h, PlayerState ps, Statlar st, String takim) {
		if (!BotAlgi.gorunur(takim, h) || Dukkan.dukkanda(h) || BotAlgi.rakipKulesinde(h, takim)) return -1000;
		double uzaklik = BotAlgi.yatay(h.position(), bot.position());
		if (uzaklik > baskinAyar("menzil")) return -1000;
		// Hangi koridorda (bizim nexustan yol)
		VadiNoktalari n = VadiNoktalari.get(bot.level().getServer());
		List<Vec3> yol = null;
		String koridor = null;
		double enD = Double.MAX_VALUE;
		for (String k : new String[] {"ust", "orta", "alt"}) {
			List<Vec3> l = new ArrayList<>(n.koridor(k));
			if (l.size() < 2) continue;
			if (Takimlar.KIRMIZI.equals(takim)) Collections.reverse(l);
			double d = BotAlgi.yatay(z.hareket.nokta(l, BotHareket.ilerleme(l, h.position())), h.position());
			if (d < enD) {
				enD = d;
				yol = l;
				koridor = k;
			}
		}
		if (yol == null || enD > 16) return -1000;
		double hOran = h.getHealth() / Math.max(1, h.getMaxHealth());
		double puan = baskinAyar("canAgirlik") * (1 - hOran);
		// Dalga konumu: rakip kendi kulesinin menzilinden ne kadar uzakta (koridor boyunca, bize doğru)
		double hi = BotHareket.ilerleme(yol, h.position());
		double kule = Double.MAX_VALUE;
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (!(y instanceof Kule k) || !k.isAlive() || k.getTeam() == null || takim.equals(k.getTeam().getName())) continue;
			if (k.koridor != null && !koridor.equals(k.koridor)) continue;
			double ki = BotHareket.ilerleme(yol, k.position());
			if (ki >= hi - 4) kule = Math.min(kule, ki - k.menzil());
		}
		double acik = kule == Double.MAX_VALUE ? 1 : Math.max(0, Math.min(1, (kule - hi) / 25));
		puan += baskinAyar("dalga") * acik;
		// Çevredeki şampiyonlar (hedefe 15 blok): dost koridorcu, sayı farkı, rakip ormancı
		int rakip = 0, dost = 1;
		ServerPlayer dostKoridorcu = null;
		ServerPlayer rakipOrmanci = null;
		for (ServerPlayer p : Mac.katilimcilar(bot.level().getServer())) {
			if (p == bot || Mac.oluMu(p) || p.isSpectator() || !p.isAlive()) continue;
			boolean bizden = takim.equals(Takimlar.takimi(p));
			if (!bizden && ormanciMi(p)) rakipOrmanci = p;
			double d = BotAlgi.yatay(p.position(), h.position());
			if (d > 15) continue;
			if (bizden) {
				dost++;
				if (dostKoridorcu == null || p.getHealth() / p.getMaxHealth() > dostKoridorcu.getHealth() / dostKoridorcu.getMaxHealth()) dostKoridorcu = p;
			} else if (BotAlgi.gorunur(takim, p)) rakip++;
		}
		if (dostKoridorcu != null) puan += baskinAyar("dost") * dostKoridorcu.getHealth() / Math.max(1, dostKoridorcu.getMaxHealth());
		else puan -= baskinAyar("dostYok");
		puan -= baskinAyar("kalabalik") * Math.max(0, rakip - dost);
		if (rakipOrmanci != null && rakipOrmanci != h) {
			if (!BotAlgi.gorunur(takim, rakipOrmanci)) puan -= baskinAyar("rakipOrmanci") * 0.3; // yeri bilinmiyor
			else if (BotAlgi.yatay(rakipOrmanci.position(), h.position()) < 30) puan -= baskinAyar("rakipOrmanci");
		}
		// Hazırlık: ulti ve Sıçrama
		if (st.derece[3] > 0 && ps.sayaclar[3] == 0) puan += baskinAyar("ulti");
		if (z.yetenek.buyuHazir("sicrama")) puan += baskinAyar("buyu");
		puan -= baskinAyar("mesafe") * uzaklik / 100;
		return puan;
	}

	/** Oyuncu ormancı mı (Çarpma taşıyor)? */
	private static boolean ormanciMi(ServerPlayer p) {
		String[] b = SihirdarBuyuleri.secili(p);
		return "carpma".equals(b[0]) || "carpma".equals(b[1]);
	}

	/**
	 * Süren baskın (true = bu kararda iş bulundu). Yaklaşma: hedefin yakınındaki (bizim taraftaki) çalıya, yoksa
	 * doğrudan; çalıda pusu: dost koridorcu hedefin yanına gelince, hedef yaklaşınca, canı azalınca ya da 4 sn sonra saldırı.
	 * Vazgeçme: hedef öldü/üste/sisin içinde kayboldu, kulesine girdi (kuleye dalınmaz), canım azaldı, süre doldu ya da
	 * yaklaşırken puan eşiğin {@code vazgecPay} altına indi.
	 */
	private boolean gankSurdur(PlayerState ps, Statlar st, double oran) {
		ServerPlayer h = gankHedefi;
		String takim = Takimlar.takimi(bot);
		int sayac = z.sayac;
		boolean bitir = !h.isAlive() || Mac.oluMu(h) || h.isSpectator() || Dukkan.dukkanda(h) || oran < baskinAyar("vazgecCan")
				|| sayac - gankBaslangic > 20 * baskinAyar("enUzun") || BotAlgi.rakipKulesinde(h, takim) && !(gankSaldiri && baskinDalisi(h));
		if (BotAlgi.gorunur(takim, h)) gankGorunmez = 0;
		else if ((gankGorunmez += z.ayarInt("karar")) > 60) bitir = true;
		if (!gankSaldiri && !bitir) {
			if (sayac - gankBaslangic > 20 * baskinAyar("yaklasma")) bitir = true;
			else if (sayac >= gankDegerlendir) {
				gankDegerlendir = sayac + 20;
				if (gankPuani(h, ps, st, takim) < baskinEsik() - baskinAyar("vazgecPay")) bitir = true;
			}
		}
		if (bitir) {
			gankBitir();
			return false;
		}
		double d = z.kenarMesafe(h);
		double hOran = h.getHealth() / Math.max(1, h.getMaxHealth());
		if (!gankSaldiri) {
			// Çalı hedeften uzaklaştıysa (hedef yer değiştirdi) doğrudan git
			if (gankYaklasma != null && BotAlgi.yatay(gankYaklasma, h.position()) > 16) gankYaklasma = null;
			boolean calida = gankYaklasma != null && BotAlgi.yatay(bot.position(), gankYaklasma) < 2;
			boolean saldir = d <= z.menzil(st) + 3
					|| calida && (z.savas.dostYakin(h) || hOran < 0.4 || (gankPusu > 0 && sayac - gankPusu > 80))
					|| gankYaklasma == null && d <= z.menzil(st) + 6;
			if (!saldir) {
				z.bakis = h;
				if (calida) {
					if (gankPusu == 0) gankPusu = sayac;
					z.durum = "gank_pusu";
					z.hedefNokta = null;
				} else {
					z.durum = "gank_yaklas";
					z.hedefNokta = gankYaklasma != null ? gankYaklasma : h.position();
					z.durma = gankYaklasma != null ? 1 : 2;
				}
				return true;
			}
			gankSaldiri = true;
		}
		z.durum = "gank";
		gankBitis = sayac + 20 * 4;
		z.savas.takasBaslat(h, true, oran);
		z.yetenek.buyuDene(h, st);
		z.yetenek.yetenekDene(h, ps, st);
		z.savas.saldir(h, st);
		return true;
	}

	void gankBitir() {
		gankHedefi = null;
		gankSaldiri = false;
		gankYaklasma = null;
		gankPusu = 0;
		gankAra = z.sayac + (int) (20 * baskinAyar("ara"));
	}

	/**
	 * Yaklaşma çalısı: hedefe 5-14 blok, bize hedeften daha yakın (arkasındaki değil) çalı bloğu; bota uzaklık + hedefe
	 * uzaklığın yarısı en küçük olan (yan yoldan, görünmeden yaklaşmak). Yoksa null.
	 */
	private Vec3 caliBul(ServerPlayer h) {
		ServerLevel level = bot.level();
		Vec3 hp = h.position();
		double hedefeBen = BotAlgi.yatay(hp, bot.position());
		Vec3 en = null;
		double enPuan = Double.MAX_VALUE;
		for (int dx = -14; dx <= 14; dx += 2) {
			for (int dz = -14; dz <= 14; dz += 2) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d < 5 || d > 14) continue;
				int x = (int) Math.floor(hp.x + dx), z = (int) Math.floor(hp.z + dz);
				int y = VadiNoktalari.yukseklik(level, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				if (!Cali.caliBlok(level.getBlockState(new BlockPos(x, y, z)))) continue;
				Vec3 c = new Vec3(x + 0.5, y, z + 0.5);
				double bana = BotAlgi.yatay(c, bot.position());
				if (bana > hedefeBen + 2) continue;
				double puan = bana + d * 0.5;
				if (puan < enPuan) {
					enPuan = puan;
					en = c;
				}
			}
		}
		return en;
	}

	/**
	 * Bu rakip, dost bir ormancı botun baskın hedefi mi ve ormancı hedefe {@code baskin.katilim} blok içinde mi (pusuda da:
	 * koridorcu yürüyüp girer, ormancı çalıdan katılır; B5)?
	 */
	boolean ormanciBaskinda(ServerPlayer h) {
		String takim = Takimlar.takimi(bot);
		for (Bot b : Botlar.hepsi()) {
			if (b == bot || !takim.equals(Takimlar.takimi(b))) continue;
			if (b.zeka().orman.gankHedefi == h && b.distanceTo(h) < baskinAyar("katilim")) return true;
		}
		return false;
	}
}
