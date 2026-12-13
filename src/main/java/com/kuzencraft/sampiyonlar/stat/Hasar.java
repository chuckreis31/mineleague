package com.kuzencraft.sampiyonlar.stat;

import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.LolBirimi;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * LoL hasar hattı. Bütün yetenek ve otomatik saldırı hasarı buradan geçer.
 * <ul>
 *   <li>Fiziksel hasar zırhla, büyü hasarı büyü direnciyle azalır: × 100 / (100 + direnç). Gerçek hasar azalmaz.</li>
 *   <li>Şampiyon oyuncular ve yapılar LoL ölçeğindedir (yüzlerce can). Minecraft yaratıkları değildir: onlara giden hasar
 *       {@link #VANILLA_OLCEK}'e bölünür; onlardan (ve düşme/lav gibi vanilla kaynaklardan) şampiyonlara gelen hasar
 *       aynı sayıyla çarpılır (bkz. {@code LivingEntityHasarMixin}).</li>
 * </ul>
 */
public final class Hasar {
	public enum Tur { FIZIKSEL, BUYU, GERCEK }

	/** 1 Minecraft canı ≈ 30 LoL canı (20 canlı zombi ≈ 600 canlı şampiyon). */
	public static final double VANILLA_OLCEK = 30;

	private static int yetenekDerinlik;
	private static int otomatikDerinlik;
	/** Yetenek olmayan ek hasarlar (eşya pasifleri, yanmalar, ejderha ruhu): "yetenek isabeti" etkilerini tetiklemez. */
	private static int procDerinlik;
	private static LivingEntity sonKayipHedef;
	private static float sonKayip = -1;

	/** {@code OlumOzetiMixin}, {@code ALLOW_DEATH} canı doldurmadan hemen önce gerçek kaybı (can + kalkan) bildirir. */
	public static void gercekKayipBildir(LivingEntity hedef, float kayip) {
		if (sonKayipHedef == hedef && sonKayip < 0) sonKayip = Math.max(0, kayip);
	}

	private Hasar() {}

	/** Şu an bir yetenek hasarı uygulanıyor mu? (yapılar almaz, "vurdu" isabet etkileri tetiklenmez) */
	public static boolean yetenekAktif() {
		return yetenekDerinlik > 0;
	}

	/** Şu an bir otomatik saldırı hasarı uygulanıyor mu? */
	public static boolean otomatikAktif() {
		return otomatikDerinlik > 0;
	}

	/** Şu an bir ek (proc) hasar mı uygulanıyor? (Yankı, Azap, Mana Akışı gibi "yetenek isabeti" etkileri tetiklenmez) */
	public static boolean procAktif() {
		return procDerinlik > 0;
	}

	/** Yetenekten uygulanan isabet etkilerinin etkinliği (Alfa Saldırısı %75); {@link #isabetEtkinligiyle} ayarlar. */
	private static double isabetEtkinligi = 1;

	/**
	 * {@code r} içinde verilen ek (proc) hasarlar {@code etkinlik} ile çarpılır. LoL'de bazı yetenekler isabet etkilerini
	 * azaltılmış etkinlikle uygular (Kılıç Ustası Alfa Saldırısı %75, Hançer Dansçısı Ölüm Lotusu %25-35).
	 */
	public static void isabetEtkinligiyle(double etkinlik, Runnable r) {
		double once = isabetEtkinligi;
		isabetEtkinligi = once * etkinlik;
		try {
			r.run();
		} finally {
			isabetEtkinligi = once;
		}
	}

	/** Ek hasar: yetenek hasarı gibi işler ama yetenek isabeti sayılmaz (eşya pasifleri, yanmalar, ruhlar). */
	public static float procHasar(ServerPlayer kaynak, LivingEntity hedef, double miktar, Tur tur) {
		procDerinlik++;
		try {
			return ver(kaynak, hedef, miktar * isabetEtkinligi, tur, false);
		} finally {
			procDerinlik--;
		}
	}

	/** Bir işi proc olarak çalıştırır (içindeki hasarlar yetenek isabeti sayılmaz). */
	public static void proc(Runnable r) {
		procDerinlik++;
		try {
			r.run();
		} finally {
			procDerinlik--;
		}
	}

	/** Bizim hattımızdan mı geçiyor? (vanilla çarpanı uygulanmasın) */
	public static boolean bizim() {
		return yetenekDerinlik > 0 || otomatikDerinlik > 0;
	}

	private static final java.util.Set<String> GECERSIZ_LOG = java.util.concurrent.ConcurrentHashMap.newKeySet();
	/** Testler için: reddedilen sonlu olmayan miktar sayısı. */
	public static int gecersizSayisi;

	/**
	 * Sonlu olmayan miktar (NaN / sonsuz) mı? Öyleyse işlem yapılmamalı: {@code miktar <= 0} denetimi NaN'ı durdurmaz,
	 * vanilya NaN hasarı {@code Float.MAX_VALUE}'ya çevirir (tek vuruşta ölüm), NaN emilim/can da kalıcı bozulmadır. Kaynağı
	 * çoğunlukla eksik json anahtarından gelen 0/0. Çağıran yer başına bir kez (iziyle) loglanır.
	 * @param yer log için kısa ad (ör. "Hasar.ver")
	 */
	public static boolean gecersiz(double miktar, String yer) {
		if (Double.isFinite(miktar)) return false;
		gecersizSayisi++;
		Throwable iz = new IllegalStateException("sonlu olmayan miktar: " + miktar);
		String cagiran = "";
		for (StackTraceElement e : iz.getStackTrace()) {
			String sinif = e.getClassName();
			if (sinif.equals(Hasar.class.getName()) || sinif.endsWith(".champion.Destek") || sinif.endsWith(".champion.AbilityManager")) continue;
			cagiran = e.toString();
			break;
		}
		if (GECERSIZ_LOG.size() < 64 && GECERSIZ_LOG.add(yer + "|" + cagiran)) {
			com.kuzencraft.sampiyonlar.Sampiyonlar.LOGGER.error("{}: sonlu olmayan miktar ({}), işlem yapılmadı (çağıran: {}; aynı yer bir daha loglanmaz)",
					yer, miktar, cagiran, iz);
		}
		return true;
	}

	/** Şampiyon oyuncunun istatistikleri (değilse null). */
	public static Statlar statlar(LivingEntity e) {
		if (!(e instanceof ServerPlayer p)) return null;
		PlayerState s = AbilityManager.durum(p);
		return s == null ? null : s.statlar;
	}

	/** LoL ölçekli mi? (şampiyon oyuncu, yapı ya da minyon gibi LoL birimi; değilse Minecraft ölçeğinde) */
	public static boolean lolOlcekli(LivingEntity e) {
		return e instanceof Yapi || e instanceof LolBirimi || statlar(e) != null;
	}

	/** Hedefin LoL ölçeğinde en yüksek canı (vanilla yaratık ×{@link #VANILLA_OLCEK}). */
	public static double lolCan(LivingEntity e) {
		return lolCan(e, e.getMaxHealth());
	}

	/** Hedefin ölçeğindeki bir can miktarını ({@code mc}: şimdiki can, kayıp...) LoL ölçeğine çevirir. */
	public static double lolCan(LivingEntity e, double mc) {
		return lolOlcekli(e) ? mc : mc * VANILLA_OLCEK;
	}

	/** LoL değerini hedefin ölçeğine çevirir (şifa, kalkan için). */
	public static float olcekle(LivingEntity e, double lolMiktar) {
		return (float) (lolOlcekli(e) ? lolMiktar : lolMiktar / VANILLA_OLCEK);
	}

	/** LoL direnç formülü (negatif direnç hasarı artırır). */
	/** Baron'un Hiçlik Aşınması: oyuncu olmayan birimin kaybettiği zırh/büyü direnci (şampiyonlarınki statlarda). */
	private static double asinma(LivingEntity hedef) {
		return com.kuzencraft.sampiyonlar.mac.BaronKiti.asinmaDirenci(hedef);
	}

	public static double azalt(double miktar, double direnc) {
		return direnc >= 0 ? miktar * 100.0 / (100.0 + direnc) : miktar * (2.0 - 100.0 / (100.0 - direnc));
	}

	/** Azaltma ve ölçek sonrası hedefe gerçekten gidecek miktar (Minecraft canı cinsinden). */
	public static double sonMiktar(ServerPlayer kaynak, LivingEntity hedef, double miktar, Tur tur) {
		PlayerState ks = AbilityManager.durum(kaynak);
		if (ks != null) miktar *= Ayarlar.get().hasar(ks.sampiyon.id(), hedef instanceof Player);
		// Baron Eli: güçlü yakın/büyücü minyonlar şampiyonlardan %50-70 az hasar alır
		if (tur != Tur.GERCEK && hedef instanceof com.kuzencraft.sampiyonlar.mac.Minyon m) miktar *= com.kuzencraft.sampiyonlar.mac.BaronEliMinyon.sampiyonCarpani(m);
		// Kimya ruhu: canı %50'nin altındaki sahip %13 fazla vurur / %13 az alır
		if (tur != Tur.GERCEK) miktar *= com.kuzencraft.sampiyonlar.mac.EjderRuhu.kimyaCarpani(kaynak, hedef);
		// Bitkinlik: bu şampiyonun verdiği hasar azalır
		if (tur != Tur.GERCEK && ks != null && ks.statlar != null) miktar *= 1 - Math.min(0.9, ks.statlar.bonus("hasarCikisAzaltma"));
		// Eşya pasifleri: Izdırap (savaşta +%6'ya kadar), Kor Çiçeği (düşük canlıya büyü/gerçek ×1.2)
		miktar *= EsyaPasifleri.cikisCarpani(kaynak, hedef, tur);
		// Rünler: Seri Saldırı açıklığı, Öldürücü Darbe, Dev Avcısı, Son Direniş, İlk Darbe, Buzul bölgesi
		miktar *= Runler.cikisCarpani(kaynak, hedef, tur);
		// Orman yavrusu: epik olmayan canavarlara %10 fazla (gerçek hasar hariç)
		miktar *= com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.cikisCarpani(kaynak, hedef, tur);
		Statlar hs = statlar(hedef);
		if (tur != Tur.GERCEK && hs != null) miktar = tumSabitAzalt(miktar, hs);
		// Büyü delme: önce yüzde (Delici Asa), sonra sabit (Büyücü Çizmeleri); direnci sıfırın altına indirmez
		double delme = ks != null && ks.statlar != null ? ks.statlar.bonus("buyuDelme") : 0;
		double yuzde = ks != null && ks.statlar != null ? Math.min(1, ks.statlar.bonus("yuzdeBuyuDelme")) : 0;
		// Yüzde zırh delme (Kanlı Balta'nın Yakalama pasifi): zırhı yüzdeyle düşürür, sıfırın altına indirmez
		double zDelme = ks != null && ks.statlar != null ? Math.min(1, ks.statlar.bonus("yuzdeZirhDelme")) : 0;
		// Ölümcüllük (Tırtıklı Hançer, Gece Kılıcı): düz zırh delme, yüzde delmeden sonra (V14.1'den beri seviyeden bağımsız)
		double olum = ks != null && ks.statlar != null ? ks.statlar.bonus("olumculluk") : 0;
		if (hs != null) {
			if (tur == Tur.FIZIKSEL) miktar = sabitAzalt(azalt(miktar, delmeli(hs.zirh(), zDelme, olum)), hs);
			else if (tur == Tur.BUYU) miktar = azalt(miktar, delmeli(hs.buyuDirenci(), yuzde, delme));
			if (tur != Tur.GERCEK) miktar *= 1 - Math.min(0.9, hs.bonus("hasarAzaltma"));
		} else if (hedef instanceof LolBirimi b) {
			miktar = direncle(miktar, tur, delmeli(b.zirh() - asinma(hedef), zDelme, olum), delmeli(b.buyuDirenci() - asinma(hedef), yuzde, delme));
		} else if (hedef instanceof Yapi y) {
			miktar = direncle(miktar, tur, y.zirh(), y.buyuDirenci());
		} else {
			miktar /= VANILLA_OLCEK;
		}
		return miktar;
	}

	/**
	 * Hasar ver. @param otomatik true: otomatik saldırı (isabet etkileri tetiklenir, yapılara işler)
	 * @return hedefin gerçekten kaybettiği can (kalkan dahil, Minecraft canı cinsinden)
	 */
	public static float ver(ServerPlayer kaynak, LivingEntity hedef, double miktar, Tur tur, boolean otomatik) {
		if (gecersiz(miktar, "Hasar.ver")) return 0;
		if (miktar <= 0 || !hedef.isAlive() || EsyaPasifleri.durgunMu(hedef) || com.kuzencraft.sampiyonlar.champion.Dokunulmazlik.aktif(hedef)
				|| com.kuzencraft.sampiyonlar.champion.Olumsuzluk.aktif(hedef)) return 0; // Olumsuzluk: Parti 14 (Ak Melek R)
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.karisamaz(kaynak, hedef)) return 0; // maçta kadro dışı oyuncu ile maçın birimleri arasında hasar yok
		if (com.kuzencraft.sampiyonlar.champion.UzakBagisiklik.engeller(hedef, kaynak)) return 0; // Hilal Muhafız: dairenin dışından gelen şampiyon hasarı
		if (!otomatik && procDerinlik == 0 && EsyaPasifleriFiziksel.bozmaEngeller(hedef, kaynak)) return 0; // Gece Kılıcı'nın Bozma'sı: yetenek engellenir
		miktar = EsyaPasifleriTank.yonlendir(kaynak, hedef, miktar, tur); // Şövalye Andı: Layık dostun hasarının bir kısmı and sahibine
		Runler.ilkDarbeBasla(kaynak, hedef); // savaşa giriş vuruşu da güçlenir
		float son = (float) sonMiktar(kaynak, hedef, miktar, tur);
		son *= (float) Runler.ultiCarpani(kaynak, hedef, otomatik || procDerinlik > 0); // Doruk Büyüsü: ulti hasarı
		son *= (float) EsyaPasifleriFiziksel.cikisCarpani(kaynak, hedef, otomatik && procDerinlik == 0); // Devlerin Düşüşü, Büyütme
		son *= (float) EsyaPasifleriBuyucu.carpan(kaynak, hedef, miktar, tur, otomatik, procDerinlik > 0); // Savunmasız, Uzak Atış, Boşluk, Somut Mana; Ruh Emme, Ebedilik
		son *= (float) EsyaPasifleriDovuscu.cikisCarpani(kaynak, hedef, tur, otomatik, procDerinlik > 0); // Odak (Ejder Mızrağı), Bozgun (Derinlik Maskesi)
		son *= (float) AramDengesi.hasarCarpani(kaynak, hedef, tur, otomatik && procDerinlik == 0); // ARAM: şampiyon dengesi, aura (klasikte 1)
		// Baron Eli: güçlü yakın/büyücü minyon alan/süreli/ek hasardan %15 az alır
		if (tur != Tur.GERCEK && hedef instanceof com.kuzencraft.sampiyonlar.mac.Minyon m) son *= (float) com.kuzencraft.sampiyonlar.mac.BaronEliMinyon.alanCarpani(m, otomatik && procDerinlik == 0);
		Statlar hs0 = statlar(hedef);
		// Çelik Çizmeler: gelen normal vuruş hasarı azalır; Sağlam Kaya (Bekçi Zırhı) sabit azaltır
		if (tur != Tur.GERCEK && otomatik && hs0 != null) {
			son *= (float) (1 - Math.min(0.9, hs0.bonus("otomatikAzaltma")));
			son = (float) EsyaPasifleri.gelenVurus(hedef, son);
		}
		if (tur != Tur.GERCEK) son = (float) Runler.gelenHasar(hedef, kaynak, son); // Kemik Zırh (azaltma, kalkanlardan önce)
		// Yönlü kalkan (Koca Yürek'in Kırılmaz'ı): önden gelen hasar azalır, ilki yok olur
		if (tur != Tur.GERCEK) son = (float) com.kuzencraft.sampiyonlar.champion.YonluKalkan.uygula(hedef, kaynak, son);
		int ozetYuva = otomatik ? com.kuzencraft.sampiyonlar.network.OlumOzetiPayload.OTOMATIK
				: procDerinlik > 0 ? com.kuzencraft.sampiyonlar.network.OlumOzetiPayload.EK : com.kuzencraft.sampiyonlar.mac.OlumOzeti.YETENEK;
		if (gecersiz(son, "Hasar.ver (hat sonu)")) return 0; // çarpanlardan biri NaN ürettiyse
		son = EsyaPasifleriDestek.gelenHasarAzalt(kaynak, hedef, son); // Dağın Kutsaması, Hayalperest Mavi Baloncuk
		son = (float) com.kuzencraft.sampiyonlar.champion.KaymaKalkani.uygula(kaynak, hedef, son, tur); // Kayma kalkanı (Parti 22, Hiçlik Kayması)
		son = kalkanVeEsikUygula(kaynak, hedef, son, tur, ozetYuva);
		if (son <= 0) return 0;
		float once = hedef.getHealth() + hedef.getAbsorptionAmount();
		if (otomatik) otomatikDerinlik++;
		else yetenekDerinlik++;
		int ozetOnce = com.kuzencraft.sampiyonlar.mac.OlumOzeti.baslat(tur, ozetYuva); // ölüm özeti: tür ve yuva
		LivingEntity oncekiKayipHedef = sonKayipHedef;
		float oncekiKayip = sonKayip;
		sonKayipHedef = hedef;
		sonKayip = -1;
		float yakalanan;
		try {
			// LoL'de hasar bekleme süresi yok: art arda gelen hasarlar yutulmasın
			hedef.damageCooldownTime = 0;
			hedef.hurtServer(kaynak.level(), tur == Tur.FIZIKSEL && otomatik
					? kaynak.damageSources().playerAttack(kaynak)
					: kaynak.damageSources().indirectMagic(kaynak, kaynak), son);
		} finally {
			yakalanan = sonKayip;
			sonKayipHedef = oncekiKayipHedef;
			sonKayip = oncekiKayip;
			com.kuzencraft.sampiyonlar.mac.OlumOzeti.bitir(ozetOnce);
			if (otomatik) otomatikDerinlik--;
			else yetenekDerinlik--;
		}
		float kayip = yakalanan >= 0 ? yakalanan : Math.max(0, once - (hedef.getHealth() + hedef.getAbsorptionAmount()));
		SavasSayilari.hasar(kaynak, hedef, kayip, tur); // Ar-Ge 23 A4: uçan savaş sayısı (veren + alan)
		HasarYonu.hasar(kaynak, hedef, kayip); // Ar-Ge 27 C: hasar parlaması + yön (görünen kaynak)
		canCal(kaynak, hedef, kayip, otomatik);
		com.kuzencraft.sampiyonlar.mac.MacSonu.hasar(kaynak, hedef, kayip); // maç sonu: verilen / alınan hasar
		EsyaPasifleri.hasarVerildi(kaynak, hedef, kayip, tur, otomatik, procDerinlik > 0);
		if (hedef instanceof ServerPlayer hp) EsyaPasifleri.hasarAlindi(hp, kaynak, kayip, tur, otomatik);
		Runler.ilkDarbeHasari(kaynak, hedef, kayip);
		Runler.hasarVerildi(kaynak, hedef, kayip, tur, otomatik, procDerinlik > 0);
		if (hedef instanceof ServerPlayer hp) Runler.hasarAlindi(hp, kaynak, kayip, tur, otomatik);
		com.kuzencraft.sampiyonlar.mac.EjderRuhu.hasarVerdi(kaynak, hedef, kayip); // ejderha ruhu, Ejderha Yönü
		// Lanet: lanetli hedef büyü hasarının (direnç öncesi) bir yüzdesini ayrıca gerçek hasar olarak alır
		if (tur == Tur.BUYU && kayip > 0 && hedef.isAlive()) {
			double lanet = com.kuzencraft.sampiyonlar.champion.Lanet.oran(hedef);
			if (lanet > 0) procHasar(kaynak, hedef, miktar * lanet, Tur.GERCEK);
		}
		if (kayip > 0) com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.hasarVerdi(kaynak, hedef, procDerinlik > 0); // Kor Yavrusu
		if (hedef instanceof com.kuzencraft.sampiyonlar.mac.Minyon m && m.isAlive()) {
			com.kuzencraft.sampiyonlar.mac.DestekGorevi.minyonHasar(kaynak, m, otomatik && procDerinlik == 0); // Dünya Atlası infazı
		}
		return kayip;
	}

	/** Büyü kalkanı emilimi, ölüm özeti kalkan kaydı, Ölüm Dansı ertelemesi ve can eşiği pasiflerini uygular. */
	private static float kalkanVeEsikUygula(LivingEntity kaynak, LivingEntity hedef, float son, Tur tur, int ozetYuva) {
		if (son <= 0) return 0;
		if (tur == Tur.BUYU) {
			float kalkansiz = son;
			son = (float) EsyaPasifleri.buyuKalkaniEmer(hedef, son);
			son = (float) com.kuzencraft.sampiyonlar.champion.BuyuKalkani.emer(hedef, son);
			son = (float) EsyaPasifleriFiziksel.buyuHayatCizgisi(hedef, son);
			if (gecersiz(son, "Hasar (kalkan sonrası)")) return 0;
			com.kuzencraft.sampiyonlar.mac.OlumOzeti.emildi(hedef, kaynak, kalkansiz - Math.max(0, son), tur, ozetYuva);
		}
		if (son <= 0) return 0;
		son = (float) EsyaPasifleriFiziksel.aciyiErtele(hedef, son, tur);
		EsyaPasifleri.hayatCizgisi(hedef, son);
		EsyaPasifleriDestek.kalkanTetikle(kaynak, hedef, tur);
		com.kuzencraft.sampiyonlar.champion.CanEsigi.uygula(hedef, son);
		return son;
	}

	/**
	 * Sabit fiziksel hasar azaltma (Lanetli Mumya'nın Öfke Nöbeti pasifi): her fiziksel hasar örneği {@code fizikselSabitAzaltma}
	 * kadar azalır, en çok yarıya kadar.
	 */
	static double sabitAzalt(double miktar, Statlar hs) {
		double a = hs.bonus("fizikselSabitAzaltma");
		if (a <= 0 || miktar <= 0) return miktar;
		return miktar - Math.min(a, miktar * 0.5);
	}

	/**
	 * Her türe direnç öncesi sabit hasar azaltma (Güneş Muhafızı'nın Tutulma'sı: "her kaynaktan direnç öncesi 8-24 az
	 * hasar, en çok %50"): stat {@code tumSabitAzaltma}, üst sınır {@code tumSabitAzaltmaSinir} (örneğin yarısı).
	 */
	public static double tumSabitAzalt(double miktar, Statlar hs) {
		double a = hs.bonus("tumSabitAzaltma");
		if (a <= 0 || miktar <= 0) return miktar;
		double sinir = hs.bonus("tumSabitAzaltmaSinir");
		return miktar - Math.min(a, miktar * (sinir > 0 ? Math.min(1, sinir) : 1));
	}

	private static double delmeli(double direnc, double yuzde, double delme) {
		return direnc <= 0 ? direnc : Math.max(0, direnc * (1 - yuzde) - delme);
	}

	/** Can çalma (normal vuruş) ve her şeyden can çalma (Acemi Kılıcı): yapılardan çalınmaz. */
	private static void canCal(ServerPlayer kaynak, LivingEntity hedef, float kayip, boolean otomatik) {
		Statlar ks = statlar(kaynak);
		if (ks == null || kayip <= 0 || hedef instanceof Yapi) return;
		double oran = (ks.bonus("tumCanCalma") + (otomatik ? ks.bonus("canCalma") : 0)) * AramDengesi.canCalmaCarpani(kaynak, hedef); // ARAM: minyona −%40
		if (oran <= 0) return;
		double lol = lolOlcekli(hedef) ? kayip : kayip * VANILLA_OLCEK;
		double eksik = kaynak.getMaxHealth() - kaynak.getHealth();
		kaynak.heal((float) (lol * oran));
		com.kuzencraft.sampiyonlar.mac.MacSonu.iyilestirme(kaynak, kaynak, Math.min(lol * oran, eksik));
		// Kan Kalkanı (Kan İçen): canı aşan can çalma kalkana dönüşür
		if (lol * oran > eksik) EsyaPasifleri.asiriIyilesme(kaynak, lol * oran - eksik);
	}

	private static double direncle(double miktar, Tur tur, double zirh, double buyuDirenci) {
		if (tur == Tur.FIZIKSEL) return azalt(miktar, zirh);
		if (tur == Tur.BUYU) return azalt(miktar, buyuDirenci);
		return miktar;
	}

	/**
	 * Oyuncu olmayan bir LoL biriminin (minyon, kule) otomatik saldırısı. Hedef şampiyonsa zırhı, LoL birimiyse onun
	 * zırhı uygulanır; yapıya olduğu gibi gider; vanilla yaratığa ölçeğe bölünerek.
	 * @param gercek true: zırh uygulanmaz (kulenin minyonlara en yüksek can yüzdesi vuruşu)
	 * @return hedefin gerçekten kaybettiği can
	 */
	public static float birimden(net.minecraft.world.entity.Mob kaynak, LivingEntity hedef, double miktar, boolean gercek) {
		return birimden(kaynak, hedef, miktar, gercek ? Tur.GERCEK : Tur.FIZIKSEL);
	}

	/** {@link #birimden(net.minecraft.world.entity.Mob, LivingEntity, double, boolean)} hasar türüyle (orman kurbağası büyü vurur). */
	public static float birimden(net.minecraft.world.entity.Mob kaynak, LivingEntity hedef, double miktar, Tur tur) {
		if (gecersiz(miktar, "Hasar.birimden")) return 0;
		if (miktar <= 0 || !hedef.isAlive() || EsyaPasifleri.durgunMu(hedef) || com.kuzencraft.sampiyonlar.champion.Dokunulmazlik.aktif(hedef)
				|| com.kuzencraft.sampiyonlar.champion.Olumsuzluk.aktif(hedef)) return 0; // Olumsuzluk: Parti 14 (Ak Melek R)
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.karisamaz(kaynak, hedef)) return 0; // maçın birimleri kadro dışı oyuncuya vurmaz
		// Ruh Sığınağı (Denge Bekçisi): içindeki dostlara gelen normal vuruşlar boşa gider (kuleler hariç)
		if (!(kaynak instanceof Yapi) && com.kuzencraft.sampiyonlar.champion.VurusEngeli.engellendi(kaynak, hedef)) return 0;
		// Orman yavrusu: epik olmayan canavarlardan %50 hasar
		if (tur != Tur.GERCEK) miktar *= com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.girisCarpani(kaynak, hedef);
		miktar *= EsyaPasifleriBuyucu.gelenCarpan(hedef); // Savunmasız (Hükümdar Fermanı): her kaynaktan
		miktar *= EsyaPasifleriDestek.gelenCarpan(hedef); // Kan Şarkısı zayıflığı
		miktar = EsyaPasifleriTank.yonlendir(kaynak, hedef, miktar, tur); // Şövalye Andı
		miktar *= AramDengesi.alinanCarpani(hedef); // ARAM: alan şampiyonun dengesi (klasikte 1)
		// Baron Eli: güçlü yakın minyon minyonlardan %85 az hasar alır
		if (tur != Tur.GERCEK && hedef instanceof com.kuzencraft.sampiyonlar.mac.Minyon m) miktar *= com.kuzencraft.sampiyonlar.mac.BaronEliMinyon.minyonCarpani(m, kaynak);
		Statlar hs = statlar(hedef);
		if (tur != Tur.GERCEK && hs != null) miktar = tumSabitAzalt(miktar, hs);
		if (tur == Tur.GERCEK) {
			if (hs == null && !(hedef instanceof LolBirimi) && !(hedef instanceof Yapi)) miktar /= VANILLA_OLCEK;
		} else if (hs != null) {
			// Kılıç Ustası Meditasyonu: azaltmanın bir kısmı kulelere karşı işlemez ("hasarAzaltmaKuleKaybi")
			double azaltma = hs.bonus("hasarAzaltma") - (kaynak instanceof com.kuzencraft.sampiyonlar.mac.Kule ? hs.bonus("hasarAzaltmaKuleKaybi") : 0);
			miktar = (tur == Tur.BUYU ? azalt(miktar, hs.buyuDirenci()) : sabitAzalt(azalt(miktar, hs.zirh()), hs)) * (1 - Math.min(0.9, Math.max(0, azaltma)))
					* (1 - Math.min(0.9, hs.bonus("otomatikAzaltma"))) * com.kuzencraft.sampiyonlar.mac.EjderRuhu.kimyaCarpani(kaynak, hedef);
		} else if (hedef instanceof LolBirimi b) {
			miktar = direncle(miktar, tur, b.zirh() - asinma(hedef), b.buyuDirenci() - asinma(hedef));
		} else if (!(hedef instanceof Yapi)) {
			miktar /= VANILLA_OLCEK;
		}
		if (tur != Tur.GERCEK) miktar = com.kuzencraft.sampiyonlar.champion.YonluKalkan.uygula(hedef, kaynak, miktar); // kuleye işlemez
		miktar = com.kuzencraft.sampiyonlar.champion.KaymaKalkani.uygula(kaynak, hedef, miktar, tur); // Kayma kalkanı: minyon vuruşu harcamaz
		if (gecersiz(miktar, "Hasar.birimden (hat sonu)")) return 0; // çarpanlardan biri NaN ürettiyse
		if (miktar <= 0) return 0;
		if (hs != null) {
			// Birimlerin vuruşları normal vuruş sayılır (Sağlam Kaya); büyü/erteleme/eşik pasifleri ortak yardımcıdan
			if (tur == Tur.FIZIKSEL) miktar = EsyaPasifleri.gelenVurus(hedef, miktar);
			miktar = kalkanVeEsikUygula(kaynak, hedef, (float) miktar, tur, com.kuzencraft.sampiyonlar.network.OlumOzetiPayload.OTOMATIK);
			if (miktar <= 0) return 0;
		}
		float once = hedef.getHealth() + hedef.getAbsorptionAmount();
		otomatikDerinlik++;
		int ozetOnce = com.kuzencraft.sampiyonlar.mac.OlumOzeti.baslat(tur, com.kuzencraft.sampiyonlar.network.OlumOzetiPayload.OTOMATIK);
		LivingEntity oncekiKayipHedef = sonKayipHedef;
		float oncekiKayip = sonKayip;
		sonKayipHedef = hedef;
		sonKayip = -1;
		float yakalanan;
		try {
			hedef.damageCooldownTime = 0;
			hedef.hurtServer((net.minecraft.server.level.ServerLevel) kaynak.level(), kaynak.damageSources().mobAttack(kaynak), (float) miktar);
		} finally {
			yakalanan = sonKayip;
			sonKayipHedef = oncekiKayipHedef;
			sonKayip = oncekiKayip;
			com.kuzencraft.sampiyonlar.mac.OlumOzeti.bitir(ozetOnce);
			otomatikDerinlik--;
		}
		float kayip = yakalanan >= 0 ? yakalanan : Math.max(0, once - (hedef.getHealth() + hedef.getAbsorptionAmount()));
		SavasSayilari.hasar(kaynak, hedef, kayip, tur); // Ar-Ge 23 A4: uçan savaş sayısı (alan oyuncu)
		HasarYonu.hasar(kaynak, hedef, kayip); // Ar-Ge 27 C: hasar parlaması + yön (görünen kaynak)
		if (hedef instanceof ServerPlayer hp) EsyaPasifleri.hasarAlindi(hp, kaynak, kayip, tur, true);
		com.kuzencraft.sampiyonlar.mac.MacSonu.alinan(hedef, kayip); // maç sonu: alınan hasar
		if (hedef instanceof ServerPlayer hp) Runler.hasarAlindi(hp, kaynak, kayip, tur, true);
		return kayip;
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("Hasar.gecersizSayisi", () -> { gecersizSayisi = 0; sonKayipHedef = null; sonKayip = -1; }); } // sıfırlama defteri

	/**
	 * Kendine gelen süreli gerçek hasar (Ölüm Dansı'nın ertelediği hasar): bizim hattımızdan (Minecraft ölçeğiyle
	 * çarpılmaz), kaynağı yok; kalkanlar (emilim) emer.
	 */
	public static void kendiHasari(LivingEntity hedef, double miktar) {
		if (gecersiz(miktar, "Hasar.kendiHasari") || miktar <= 0 || !hedef.isAlive() || !(hedef.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
		yetenekDerinlik++;
		try {
			hedef.damageCooldownTime = 0;
			hedef.hurtServer(level, hedef.damageSources().magic(), (float) miktar);
		} finally {
			yetenekDerinlik--;
		}
	}

	/** Yetenek hasarı (kısayol). */
	public static float yetenek(ServerPlayer kaynak, LivingEntity hedef, double miktar, Tur tur) {
		return ver(kaynak, hedef, miktar, tur, false);
	}
}
