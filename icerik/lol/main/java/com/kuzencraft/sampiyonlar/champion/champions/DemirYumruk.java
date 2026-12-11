package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Durdurulamaz;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Itme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Demir Yumruk (Vi, Parti 22): şehir muhafızlarının iri, buhar-enerjili çelik eldivenli dövüşçüsü; pembe kısa saç, deri ceket.
 * <ul>
 *   <li>Pasif – Patlama Kalkanı: belli aralıklarla sonraki yetenek isabetin (Q / E) azami canının %10'u kadar 3 sn kalkan
 *       verir; bekleme 16-12 sn (seviyeye göre), Ezici Darbeler her patladığında 4 sn kısalır.</li>
 *   <li>1 – Duvar Delen (Q): tuşu basılı tutarak yüklersin (1,25 sn'de dolar, en çok 4 sn; yüklerken %15 yavaş), bırakınca
 *       bakış yönüne atılırsın. Yolundakilere fiziksel hasar; minyon/canavarı çeker, ilk şampiyonda durup onu geri iter.
 *       Tutma süresi dolarsa boşa gider (%50 mana iadesi, tam bekleme); sersemletilirse kesilir (%50 iade, 3 sn).</li>
 *   <li>2 – Ezici Darbeler (W, pasif): vuruşların ve Q aynı hedefe yük koyar; 3. yük hedefin azami canının %4-8'ini
 *       fiziksel vurur, zırhını %20 azaltır ve sana 4 sn saldırı hızı verir.</li>
 *   <li>3 – Yılmaz Güç (E, 2 yük): sonraki vuruşun +50 menzilli olur, hedefin arkasındaki koniye de patlar.</li>
 *   <li>4 – Son Uyarı (R): nişangahtaki rakip şampiyona durdurulamaz biçimde atılırsın; yoldakileri yana savurup
 *       sersemletirsin, hedefi 1,3 sn havaya kaldırıp vurursun.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → demir_yumruk}); Minecraft uyarlamaları json'da {@code mc*}.
 */
@KayitSirasi(68)
@StilAraligi(22200)
public class DemirYumruk extends Champion {
	// Görsel stiller (22200-22299; çizimleri istemcide client/efekt/stil/DemirYumrukEfektleri)
	public static final int STIL_DY_Q_SARJ = 22201;      // Duvar Delen yüklenirken: eldivende pembe buhar, kıvılcım (varlık)
	public static final int STIL_DY_Q_IZ = 22202;        // Duvar Delen atılması: pembe hız izi (ışın)
	public static final int STIL_DY_DARBE = 22203;       // yumruk isabeti: pembe-camgöbeği şok halkası (patlama)
	public static final int STIL_DY_W_EZIK = 22204;      // Ezici Darbeler 3. yük: turuncu çatlak / ezik zırh (patlama)
	public static final int STIL_DY_E_HAZIR = 22205;     // Yılmaz Güç hazır: eldivende dönen enerji halkası (varlık)
	public static final int STIL_DY_E_KONI = 22206;      // Yılmaz Güç: hedefin arkasına yayılan enerji konisi (ışın)
	public static final int STIL_DY_KALKAN = 22207;      // Patlama Kalkanı: altıgen kalkan kabuğu (varlık)
	public static final int STIL_DY_R_HUCUM = 22208;     // Son Uyarı atılması: gövdede pembe hücum alevi (varlık)
	public static final int STIL_DY_R_ISARET = 22209;    // Son Uyarı hedefi: başında kilit halkası (varlık)
	public static final int STIL_DY_R_YUMRUK = 22210;    // Son Uyarı tutuşu: yukarı fışkıran enerji sütunu (patlama)

	private static final int DELEN = 0, EZICI = 1, YILMAZ = 2, UYARI = 3;
	/** 3B model özel klipleri ({@code ModelAnimasyon.OZEL + n}; istemcide DemirYumrukModeli). */
	public static final int ANIM_HAMLE = 0, ANIM_PATLATAN = 1, ANIM_YUKARI = 2;

	public DemirYumruk() {
		super("demir_yumruk", "Vi");
	}

	static final class Veri {
		// Patlama Kalkanı: hazır olacağı oyun zamanı
		long pasifHazir;
		long pasifToplam;
		// Duvar Delen
		boolean qSarj, qBirak;
		long qBas;
		int qGorsel = -1;
		// Ezici Darbeler: hedef kimliği → {yük, bitiş tick}
		final Map<Integer, long[]> yukler = new HashMap<>();
		long wHizBitis;
		// Yılmaz Güç
		int eYuk = -1, eSarj;
		boolean eGuclu;
		long eBitis;
		int eGorsel = -1;
		// Son Uyarı
		LivingEntity rHedef;
		int rIsaret = -1, rGorsel = -1;
		// HUD aktif süreleri (tick'te güncellenir: hudAktifSureler'de oyun zamanı yok)
		final int[] hud = new int[4];
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Duvar Delen", "Ezici Darbeler", "Yılmaz Güç", "Son Uyarı"};
	}

	@Override
	public String rol() {
		return "Dövüşçü · Ormancı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Patlama Kalkanı",
				"Belli aralıklarla sonraki yetenek isabetin azami canının %10'u kadar 3 sn kalkan verir. Bekleme 16-12 sn "
						+ "(seviyeye göre); Ezici Darbeler her patladığında 4 sn kısalır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Tuşu basılı tutarak yüklersin (1,25 sn'de dolar, en çok 4 sn; yüklerken %15 yavaşsın), bırakınca 4,5-13 blok "
						+ "atılırsın: yolundakilere 40-120 (+%60 bonus SG) ile 100-300 (+%150 bonus SG) arası fiziksel. Minyon ve "
						+ "canavarları sürüklersin; ilk şampiyonda durup onu geri itersin. Tutma süresi dolarsa boşa gider (%50 mana "
						+ "iadesi). (12-6 sn)",
				"Pasif: vuruşların ve Duvar Delen aynı hedefe yük koyar. 3. yük hedefin azami canının %4-8'i (+100 bonus SG "
						+ "başına %3,5) kadar fiziksel vurur (şampiyon olmayana en çok 300), zırhını 4 sn %20 azaltır ve sana 4 sn "
						+ "%30-50 saldırı hızı verir.",
				"2 yük. 6 sn içindeki sonraki vuruşun +50 menzilli olur ve hedefin arkasındaki koniye yayılır: 10-110 (+%110 SG) "
						+ "(+%100 YG) fiziksel. Saldırı sayacını sıfırlar. (yük dolumu 12-8 sn)",
				"Nişangahtaki rakip şampiyona durdurulamaz biçimde atılırsın: yolundaki düşmanlar aynı hasarı alır, yana savrulup "
						+ "0,75 sn sersemler. Hedefi 1,3 sn havaya kaldırıp 150-350 (+%90 bonus SG) fiziksel vurursun. (140-90 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case DELEN -> Nisan.cizgi(qMenzilGostergesi(aktifSureler), lolBlok(DELEN, "genislik"));
			case UYARI -> Nisan.hedef(lolBlok(UYARI, "menzil"));
			default -> Nisan.YOK;
		};
	}

	/** Q göstergesi yüklemeyle uzar: HUD aktif süresi tutmanın kalanıdır (yüklenmiyorsa en çok menzil gösterilir). */
	private double qMenzilGostergesi(int[] aktifSureler) {
		double enAz = lolBlok(DELEN, "menzilEnAz"), enCok = lolBlok(DELEN, "menzil");
		var l = lol();
		if (aktifSureler == null || aktifSureler.length == 0 || aktifSureler[DELEN] <= 0 || l == null) return enCok;
		var y = l.yetenek(DELEN);
		double gecen = y.d("tutmaSure", 1) * 20 - aktifSureler[DELEN];
		double t = gecen / Math.max(1, y.d("sarjSure", 1) * 20);
		return ara(enAz, enCok, t);
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case DELEN -> 12 * 20;
			case EZICI -> 0;
			case YILMAZ -> 12 * 20;
			case UYARI -> 140 * 20;
			default -> 0;
		};
	}

	/**
	 * Yılmaz Güç: yük kaldıysa kullanımlar arası sabit bekleme, kalmadıysa sıradaki yükün dolmasına kalan süre (Lanetli
	 * Mumya'nın Bandaj Atışı ile aynı yol; AbilityManager yetenek hızını sonradan uygular, dolum süresi zaten hızlı).
	 */
	@Override
	public int bekleme(int slot, PlayerState durum) {
		if (slot != YILMAZ || durum == null || durum.statlar == null) return super.bekleme(slot, durum);
		Veri v = durum.veri();
		yukHazirla(durum, v);
		if (v.eYuk > 0) return durum.tick(YILMAZ, "sabitBekleme");
		return (int) Math.round(v.eSarj * (100 + yetenekHizi(durum)) / 100.0);
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == DELEN && v.qSarj;
	}

	@Override
	public boolean tutulabilir(int slot) {
		return slot == DELEN;
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz (wiki Vi: Q ve R "Grounded: Disabled"). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == DELEN || slot == UYARI;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case DELEN -> delen(oyuncu, durum, v);
			case YILMAZ -> yilmaz(oyuncu, durum, v);
			case UYARI -> uyari(oyuncu, durum, v);
			default -> false;
		};
	}

	private static double ara(double a, double b, double t) {
		return a + (b - a) * Math.max(0, Math.min(1, t));
	}

	private static double yetenekHizi(PlayerState durum) {
		return durum.statlar == null ? 0 : durum.statlar.bonus("yetenekHizi");
	}

	/** Bedelin yarısını geri verir (Q boşa gitti / kesildi). */
	private static void manaIade(PlayerState durum, double oran) {
		Statlar st = durum.statlar;
		if (st == null) return;
		st.mana = Math.min(st.maxMana(), st.mana + StatMotoru.manaBedeli(durum, DELEN) * oran);
	}

	// --- Pasif: Patlama Kalkanı ---------------------------------------------------------------------------------------------

	private int pasifBeklemeTick(PlayerState durum) {
		var p = LolVeri.get(id()).pasif;
		int sv = durum.statlar == null ? 18 : durum.statlar.seviye;
		var b = p.dizi("bekleme");
		return (int) Math.round(LolVeri.seviyeArasi(b.get(0).getAsDouble(), b.get(1).getAsDouble(), sv) * 20);
	}

	/** Q / E isabeti: pasif hazırsa kalkan verir ve beklemeye girer. */
	private void kalkanDene(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		long simdi = oyuncu.level().getGameTime();
		if (simdi < v.pasifHazir) return;
		var p = LolVeri.get(id()).pasif;
		double azami = durum.statlar != null ? durum.statlar.maxCan() : Hasar.lolCan(oyuncu);
		int sure = (int) Math.round(p.d("sure") * 20);
		Destek.kalkan(oyuncu, (float) (azami * p.d("canYuzdesi")), sure, "dy_pasif");
		int toplam = pasifBeklemeTick(durum);
		v.pasifHazir = simdi + toplam;
		v.pasifToplam = toplam;
		GorselEfekt.varlik(oyuncu.level(), STIL_DY_KALKAN, oyuncu, 1, sure);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1.0F, 1.3F);
	}

	@Override
	public int[] pasifBeklemesi(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return PASIF_BEKLEMESIZ;
		return kalanBekleme(v.pasifHazir, oyuncu.level().getGameTime(), v.pasifToplam);
	}

	// --- 1: Duvar Delen ------------------------------------------------------------------------------------------------------

	private boolean delen(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.qSarj) { // tutmayan istemci / ikinci basış: bırakma gibi
			delenBirak(oyuncu, durum, v);
			return false;
		}
		v.qSarj = true;
		v.qBirak = false;
		v.qBas = oyuncu.level().getGameTime();
		int tutma = durum.tick(DELEN, "tutmaSure");
		v.qGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_DY_Q_SARJ, oyuncu, 1, tutma + 2);
		Kanal.baslat(oyuncu, tutma, false, null, () -> delenBosa(oyuncu, durum, v), () -> {
			if (!v.qBirak) delenKesildi(oyuncu, durum, v);
		});
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	@Override
	public void tusBirakildi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		if (slot != DELEN) return;
		Veri v = durum.veri();
		if (v.qSarj) delenBirak(oyuncu, durum, v);
	}

	private void sarjBitir(ServerPlayer oyuncu, Veri v) {
		v.qSarj = false;
		if (v.qGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.qGorsel, oyuncu.position());
		v.qGorsel = -1;
	}

	/** Tutma süresi doldu, bırakılmadı: boşa gider (%50 mana iadesi, tam bekleme). */
	private void delenBosa(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!v.qSarj) return;
		sarjBitir(oyuncu, v);
		ModelAnimasyon.dur(oyuncu, DELEN);
		manaIade(durum, durum.d(DELEN, "iadeOrani"));
		durum.sayaclar[DELEN] = durum.maksSayaclar[DELEN];
	}

	/** Sersemletme / susturma / ölüm yüklemeyi kesti: %50 mana iadesi, 3 sn bekleme. */
	private void delenKesildi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!v.qSarj) return;
		sarjBitir(oyuncu, v);
		ModelAnimasyon.dur(oyuncu, DELEN);
		manaIade(durum, durum.d(DELEN, "iadeOrani"));
		int b = durum.tick(DELEN, "kesilmeBekleme");
		durum.sayaclar[DELEN] = b;
		durum.maksSayaclar[DELEN] = b;
	}

	private void delenBirak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double sn = (level.getGameTime() - v.qBas) / 20.0;
		v.qBirak = true;
		sarjBitir(oyuncu, v);
		Kanal.kes(oyuncu);
		double t = sn / durum.d(DELEN, "sarjSure");
		double menzil = ara(durum.blok(DELEN, "menzilEnAz"), durum.blok(DELEN, "menzil"), t);
		double hasar = ara(durum.d(DELEN, "hasarEnAz") + durum.d(DELEN, "bonusAdEnAz") * durum.bonusAd(),
				durum.d(DELEN, "hasarEnCok") + durum.d(DELEN, "bonusAdEnCok") * durum.bonusAd(), t);
		double hiz = Math.max(durum.d(DELEN, "mcEnAzHiz"), LolVeri.blok(ara(durum.d(DELEN, "hizEnAz"), durum.d(DELEN, "hizEnCok"), t)) / 20);
		// Bekleme bırakınca başlar (LoL): yükleme boyunca işleyen sayaç tam değere döner
		durum.sayaclar[DELEN] = durum.maksSayaclar[DELEN];
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		Vec3 bas = oyuncu.position();
		Vec3 nokta = bas.add(yon.scale(menzil));
		int sure = (int) Math.ceil(menzil / hiz) + 4;
		double yaricap = durum.blok(DELEN, "genislik") / 2;
		Set<LivingEntity> vurulan = new HashSet<>();
		boolean[] durdu = {false};
		sonQ = new double[] {sn, hasar, menzil};
		int iz = GorselEfekt.isin(level, STIL_DY_Q_IZ, bas.add(0, 1, 0), nokta.add(0, 1, 0), 1.0, sure + 4);
		Hareket.atilDuvarAsar(oyuncu, nokta, hiz, sure, k -> GorselEfekt.bitir(level, iz, oyuncu.position()), konum -> {
			if (durdu[0]) return;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, konum, yaricap + 0.6, 2.5)) {
				if (e instanceof Yapi || !vurulan.add(e)) continue;
				Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
				kalkanDene(oyuncu, durum, v);
				ezici(oyuncu, durum, v, e);
				GorselEfekt.patlama(level, STIL_DY_DARBE, e.position().add(0, e.getBbHeight() * 0.5, 0), 1.6, 10);
				if (Katilim.sampiyonMu(e)) {
					// İlk şampiyon: Vi durur, hedef 0,75 sn geri itilir (LoL "knock back")
					durdu[0] = true;
					Hareket.durdur(oyuncu);
					GorselEfekt.bitir(level, iz, oyuncu.position());
					double itme = durum.blok(DELEN, "mcItme");
					int itmeTick = Math.max(1, durum.tick(DELEN, "itmeSure"));
					if (e.isAlive()) Itme.it(oyuncu, e, yon, itme, itme / itmeTick, 0, null, null);
					level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.0F, 1.2F);
					return;
				}
				// Minyon / canavar: Vi'nin önüne sürüklenir
				Hareket.cek(e, konum.add(yon.scale(1.5)), 0.6);
			}
		});
		if (!Hareket.atiliyorMu(oyuncu)) { // atılma başlamadı (köklendi): kesilmiş say
			GorselEfekt.bitir(level, iz, oyuncu.position());
			manaIade(durum, durum.d(DELEN, "iadeOrani"));
			int b = durum.tick(DELEN, "kesilmeBekleme");
			durum.sayaclar[DELEN] = b;
			durum.maksSayaclar[DELEN] = b;
			return;
		}
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_HAMLE, 0);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.4F, 0.6F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.8F, 0.7F);
	}

	/** Testler için: son Duvar Delen {saniye, hasar, menzil}. */
	public static double[] sonQ;

	// --- 2: Ezici Darbeler ---------------------------------------------------------------------------------------------------

	/** Hedefe bir yük koyar; 3. yük patlar. Derece 0 ise (öğrenilmedi) bir şey yapmaz. */
	private void ezici(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		if (durum.statlar != null && durum.statlar.derece[EZICI] == 0) return;
		if (hedef instanceof Yapi || !hedef.isAlive()) return;
		long simdi = oyuncu.level().getGameTime();
		long[] y = v.yukler.get(hedef.getId());
		if (y == null || y[1] < simdi) y = new long[] {0, 0};
		y[0]++;
		y[1] = simdi + durum.tick(EZICI, "yukSure");
		if (y[0] < (long) durum.d(EZICI, "yukSayisi")) {
			v.yukler.put(hedef.getId(), y);
			return;
		}
		v.yukler.remove(hedef.getId());
		double yuzde = durum.d(EZICI, "canYuzde") + durum.d(EZICI, "bonusAdCanOrani") * durum.bonusAd() / 100;
		double h = yuzde * Hasar.lolCan(hedef);
		if (!Katilim.sampiyonMu(hedef)) h = Math.min(h, durum.d(EZICI, "canavarSiniri"));
		Hasar.procHasar(oyuncu, hedef, h, Hasar.Tur.FIZIKSEL);
		int sure = durum.tick(EZICI, "sure");
		Statlar hs = Hasar.statlar(hedef);
		if (hs != null) hs.geciciEkle("zirhAzaltma", "dy_w", durum.d(EZICI, "zirhAzaltma"), sure, simdi);
		if (durum.statlar != null) durum.statlar.geciciEkle("saldiriHizi", "dy_w", durum.d(EZICI, "saldiriHizi"), sure, simdi);
		v.wHizBitis = simdi + sure;
		// Patlama Kalkanı beklemesi kısalır
		v.pasifHazir -= Math.round(LolVeri.get(id()).pasif.d("wAzalma") * 20);
		GorselEfekt.patlama(oyuncu.level(), STIL_DY_W_EZIK, hedef.position().add(0, hedef.getBbHeight() * 0.55, 0), 1.3, 10);
		oyuncu.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.7F, 1.5F);
		sonW = h;
	}

	/** Testler için: son Ezici Darbeler patlamasının ham hasarı. */
	public static double sonW;

	/** Testler için: hedefteki Ezici Darbeler yükü. */
	public static int yuk(PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		long[] y = v.yukler.get(hedef.getId());
		return y == null ? 0 : (int) y[0];
	}

	// --- 3: Yılmaz Güç -------------------------------------------------------------------------------------------------------

	private int enFazlaYuk() {
		var l = lol();
		return l == null ? 2 : (int) Math.max(1, l.yetenek(YILMAZ).d("yuk", 1));
	}

	private int sarjSuresi(PlayerState durum) {
		return (int) Math.round(super.bekleme(YILMAZ, durum) * 100.0 / (100 + yetenekHizi(durum)));
	}

	private void yukHazirla(PlayerState durum, Veri v) {
		if (v.eYuk < 0) v.eYuk = enFazlaYuk();
	}

	private boolean yilmaz(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		yukHazirla(durum, v);
		if (v.eYuk <= 0) return false;
		if (v.eYuk >= enFazlaYuk()) v.eSarj = sarjSuresi(durum);
		v.eYuk--;
		v.eGuclu = true;
		int sure = durum.tick(YILMAZ, "sure");
		v.eBitis = oyuncu.level().getGameTime() + sure;
		if (durum.statlar != null) durum.statlar.sonrakiSaldiri = 0; // saldırı sayacı sıfırlanır
		if (v.eGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.eGorsel, oyuncu.position());
		v.eGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_DY_E_HAZIR, oyuncu, 1, sure);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7F, 1.6F);
		return true;
	}

	private void eBitir(ServerPlayer oyuncu, Veri v) {
		v.eGuclu = false;
		if (v.eGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.eGorsel, oyuncu.position());
		v.eGorsel = -1;
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return azamiEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.eGuclu ? durum.blok(YILMAZ, "ekMenzil") : 0;
	}

	@Override
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return azamiEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		ezici(oyuncu, durum, v, hedef);
		if (!v.eGuclu) return;
		eBitir(oyuncu, v);
		ServerLevel level = oyuncu.level();
		double h = durum.d(YILMAZ, "hasar") + durum.d(YILMAZ, "adOrani") * durum.ad() + durum.d(YILMAZ, "apOrani") * durum.ap();
		// Birincil hedef + Vi'den hedef yönünde 600 birimlik koni (hedef dahil; ikinciller W yükü almaz)
		Vec3 o = oyuncu.position();
		Vec3 yon = new Vec3(hedef.getX() - o.x, 0, hedef.getZ() - o.z);
		yon = yon.lengthSqr() < 1e-4 ? Hedefleme.duzBakis(oyuncu) : yon.normalize();
		double uzunluk = durum.blok(YILMAZ, "koniUzunluk");
		double cosSinir = Math.cos(Math.toRadians(durum.d(YILMAZ, "mcKoniYarimAci")));
		if (!(hedef instanceof Yapi)) Hasar.yetenek(oyuncu, hedef, h, Hasar.Tur.FIZIKSEL);
		int ikincil = 0;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, o, uzunluk, 2.5)) {
			if (e == hedef || e instanceof Yapi) continue;
			Vec3 f = new Vec3(e.getX() - o.x, 0, e.getZ() - o.z);
			if (f.lengthSqr() < 1e-4 || f.normalize().dot(yon) < cosSinir) continue;
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
			ikincil++;
		}
		kalkanDene(oyuncu, durum, v);
		sonE = new double[] {h, ikincil};
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_PATLATAN, 0);
		Vec3 m = hedef.position().add(0, hedef.getBbHeight() * 0.5, 0);
		GorselEfekt.patlama(level, STIL_DY_DARBE, m, 1.8, 10);
		double kalan = Math.max(1.5, uzunluk - Math.sqrt(hedef.distanceToSqr(oyuncu)));
		GorselEfekt.isin(level, STIL_DY_E_KONI, m, m.add(yon.scale(kalan)), uzunluk * Math.sin(Math.acos(cosSinir)), 10);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.5F);
	}

	/** Testler için: son Yılmaz Güç {hasar, ikincil hedef sayısı}. */
	public static double[] sonE;

	/** Testler için: Yılmaz Güç yükü. */
	public static int eYuk(PlayerState durum) {
		Veri v = durum.veri();
		return v.eYuk < 0 ? 2 : v.eYuk;
	}

	// --- 4: Son Uyarı --------------------------------------------------------------------------------------------------------

	private boolean uyari(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double menzil = durum.blok(UYARI, "menzil");
		LivingEntity hedef = Hedefleme.nisanAlinanSampiyon(oyuncu, menzil);
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.demir_yumruk.hedef_yok"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		v.rHedef = hedef;
		int atis = durum.tick(UYARI, "atisSure");
		v.rIsaret = GorselEfekt.varlik(level, STIL_DY_R_ISARET, hedef, 1, atis + 60);
		Durdurulamaz.ver(oyuncu, atis + 2);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.6F, 1.6F);
		// LoL: 0,25 sn atış süresi; bu sürede hedef ölür / görünmez olursa bedelsiz iptal
		Zamanlayici.sonra(oyuncu, atis, () -> uyariAtil(oyuncu, durum, v, hedef));
		return true;
	}

	private void uyariIptal(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (v.rIsaret >= 0) GorselEfekt.bitir(level, v.rIsaret, oyuncu.position());
		if (v.rGorsel >= 0) GorselEfekt.bitir(level, v.rGorsel, oyuncu.position());
		v.rIsaret = v.rGorsel = -1;
		v.rHedef = null;
		Durdurulamaz.kaldir(oyuncu);
		ModelAnimasyon.dur(oyuncu, UYARI);
	}

	private void uyariAtil(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		ServerLevel level = oyuncu.level();
		if (!hedef.isAlive() || hedef.isRemoved() || !Hedefleme.secilebilir(oyuncu, hedef)) {
			// bedelsiz iptal: bekleme ve mana geri
			uyariIptal(oyuncu, durum, v);
			durum.sayaclar[UYARI] = 0;
			if (durum.statlar != null) durum.statlar.mana = Math.min(durum.statlar.maxMana(), durum.statlar.mana + StatMotoru.manaBedeli(durum, UYARI));
			return;
		}
		double hiz = Math.max(durum.d(UYARI, "mcEnAzHiz"), LolVeri.blok(durum.d(UYARI, "hiz")) / 20);
		double kopma = durum.blok(UYARI, "kopma");
		int maks = (int) Math.ceil(kopma / hiz) + 6;
		double hasar = durum.d(UYARI, "hasar") + durum.d(UYARI, "bonusAdOrani") * durum.bonusAd();
		double yakala = durum.blok(UYARI, "mcCarpismaYaricap");
		Set<LivingEntity> vurulan = new HashSet<>();
		vurulan.add(hedef);
		Durdurulamaz.ver(oyuncu, maks + durum.tick(UYARI, "tutusSure"));
		v.rGorsel = GorselEfekt.varlik(level, STIL_DY_R_HUCUM, oyuncu, 1, maks);
		boolean basladi = Hareket.atil(oyuncu, hedef, hiz, maks, k -> uyariTutus(oyuncu, durum, v, hedef, hasar), konum -> {
			if (hedef.distanceTo(oyuncu) > kopma) {
				Hareket.durdur(oyuncu);
				return;
			}
			Vec3 yon = hedef.position().subtract(konum);
			yon = new Vec3(yon.x, 0, yon.z);
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, konum, yakala + 0.6, 2.5)) {
				if (e instanceof Yapi || !vurulan.add(e)) continue;
				Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
				GorselEfekt.patlama(level, STIL_DY_DARBE, e.position().add(0, e.getBbHeight() * 0.5, 0), 1.4, 8);
				if (!e.isAlive()) continue;
				// Yana savrulur (Vi'nin yoluna dik, bulunduğu tarafa), sonra sersemler
				Vec3 f = e.position().subtract(konum);
				Vec3 yan = new Vec3(-yon.z, 0, yon.x);
				if (yan.lengthSqr() < 1e-4) yan = new Vec3(1, 0, 0);
				yan = yan.normalize();
				if (f.dot(yan) < 0) yan = yan.scale(-1);
				double mesafe = durum.blok(UYARI, "yanSavurma");
				int sTick = Math.max(1, durum.tick(UYARI, "yanSavurmaSure"));
				int sersem = durum.tick(UYARI, "yanSersem");
				Itme.it(oyuncu, e, yan, mesafe, mesafe / sTick, 0, null, k -> KitleKontrol.sersemlet(k, sersem));
			}
		});
		if (!basladi) {
			uyariIptal(oyuncu, durum, v);
			return;
		}
		Hareket.kesilince(oyuncu, sebep -> uyariIptal(oyuncu, durum, v));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.2F, 0.6F);
	}

	private void uyariTutus(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef, double hasar) {
		ServerLevel level = oyuncu.level();
		if (v.rGorsel >= 0) GorselEfekt.bitir(level, v.rGorsel, oyuncu.position());
		v.rGorsel = -1;
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_YUKARI, 0);
		int hava = durum.tick(UYARI, "havaSure");
		KitleKontrol.havayaKaldir(hedef, hava, 1.6);
		GorselEfekt.patlama(level, STIL_DY_R_YUMRUK, hedef.position().add(0, 0.2, 0), 2.2, 16);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.5F, 0.6F);
		Zamanlayici.sonra(oyuncu, durum.tick(UYARI, "hasarGecikme"), () -> {
			if (hedef.isAlive() && !hedef.isRemoved()) {
				Hasar.yetenek(oyuncu, hedef, hasar, Hasar.Tur.FIZIKSEL);
				GorselEfekt.patlama(level, STIL_DY_DARBE, hedef.position().add(0, hedef.getBbHeight() * 0.5, 0), 2.0, 10);
				level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.2F, 0.8F);
			}
			if (v.rIsaret >= 0) GorselEfekt.bitir(level, v.rIsaret, hedef.position());
			v.rIsaret = -1;
			v.rHedef = null;
		});
	}

	// --- Tick / HUD ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		if (v.qSarj) KitleKontrol.kendiYavaslat(oyuncu, 3, durum.d(DELEN, "kendiYavas"));
		if (v.eGuclu && simdi > v.eBitis) eBitir(oyuncu, v);
		// Yılmaz Güç yük dolumu
		yukHazirla(durum, v);
		int enFazla = enFazlaYuk();
		if (v.eYuk < enFazla && --v.eSarj <= 0) {
			v.eYuk++;
			if (v.eYuk < enFazla) v.eSarj = sarjSuresi(durum);
		}
		if (v.eYuk > 0 && durum.sayaclar[YILMAZ] > durum.tick(YILMAZ, "sabitBekleme")) durum.sayaclar[YILMAZ] = 0;
		if (simdi % 20 == 0) v.yukler.values().removeIf(y -> y[1] < simdi);
		v.hud[DELEN] = v.qSarj ? (int) Math.max(1, durum.tick(DELEN, "tutmaSure") - (simdi - v.qBas)) : 0;
		v.hud[EZICI] = (int) Math.max(0, v.wHizBitis - simdi);
		v.hud[YILMAZ] = v.eGuclu ? (int) Math.max(1, v.eBitis - simdi) : 0;
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		sarjBitir(oyuncu, v);
		eBitir(oyuncu, v);
		v.yukler.clear();
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		if (v.qSarj) {
			v.qBirak = true;
			Kanal.kes(oyuncu);
		}
		sarjBitir(oyuncu, v);
		eBitir(oyuncu, v);
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return Math.max(0, v.eYuk < 0 ? enFazlaYuk() : v.eYuk);
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.demir_yumruk", yuk, enFazlaYuk());
	}

	/** E yükü pasif ikonunda değil, etikette (pasif ikonunda Patlama Kalkanı'nın beklemesi). */
	@Override
	public int pasifYuku(int yuk) {
		return 0;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return v.hud.clone();
	}
}
