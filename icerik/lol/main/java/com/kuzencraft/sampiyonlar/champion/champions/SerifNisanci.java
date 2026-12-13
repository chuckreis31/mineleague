package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Şerif Nişancı (Caitlyn esinli): uzun tüfekli, kapan kuran, kaçarken ağ atan şehir şerifi.
 * <ul>
 *   <li>Pasif – Kafa Vuruşu: normal vuruşlar yük biriktirir (çalıda iki kat); 5 yükte (çalıda 4) sonraki vuruş SG'nin
 *       %60-80'i (+kritik şansıyla %0-80) ek fiziksel hasar verir (şampiyon olmayanlara %110). Kapana ya da ağa yakalanan
 *       hedefe 1,8 sn içinde 1300 menzilden yük harcamadan bir Kafa Vuruşu daha.</li>
 *   <li>1 – Barış Yapıcı: 0,625 sn nişan alıp delici mermi atar; ilk isabetten sonra genişler ve sonrakilere %60 vurur.</li>
 *   <li>2 – Kapan: nişan noktasına kapan kurar (1 sn'de kurulur); basan düşman şampiyonu 1,5 sn köklenir ve Kafa
 *       Vuruşu'na ek hasar alır. Yükler zamanla dolar (3-5).</li>
 *   <li>3 – 90 Kalibre Ağ: ileri ağ atar, kendisi 390 birim geri sıçrar; isabet: büyü hasarı, %50 yavaşlatma (1 sn).</li>
 *   <li>4 – Kozunu Oyna: nişangahtaki düşman şampiyona 1 sn kanal yapar (yerinden kımıldamaz), sonra kurşun atar; araya
 *       giren düşman şampiyon kurşunu yer. Kanal kesilirse bekleme 5 sn, bedel iade.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → serif_nisanci}).
 */
@KayitSirasi(20)
@StilAraligi(2000)
public class SerifNisanci extends Champion {
	// Görsel stiller (2000-2099; çizimleri istemcide client/efekt/stil/SerifNisanciEfektleri)
	// Şerif Nişancı (Caitlyn esinli; lacivert-mor üniforma, pirinç-altın)
	public static final int STIL_SN_MERMI = 2001;       // Barış Yapıcı: altın çekirdekli mor şok mermisi (mermi)
	public static final int STIL_SN_TUZAK = 2002;       // yerde kapan: pirinç dişli halka (yer)
	public static final int STIL_SN_YAKALANDI = 2003;   // kapana yakalanan: ayakta kapanmış dişler (varlık)
	public static final int STIL_SN_AG = 2004;          // 90 Kalibre Ağ: açılan ip ağ (mermi)
	public static final int STIL_SN_AG_HEDEF = 2005;    // ağa yakalanan: gövdeyi saran ip ağ (varlık)
	public static final int STIL_SN_NISAN = 2006;       // Kozunu Oyna: hedefin üstünde daralan kızıl nişangah (varlık)
	public static final int STIL_SN_KURSUN = 2007;      // Kozunu Oyna kurşunu: uzun beyaz-altın iz (mermi)
	public static final int STIL_SN_KAFA = 2008;        // Kafa Vuruşu: altın yıldız flaşı (patlama)
	public static final int STIL_SN_ATIS = 2009;        // namlu flaşı / ağ geri tepmesi dumanı (patlama)
	public static final int STIL_SN_LAZER = 2010;       // nişan lazeri: tüfekten hedefe ince kızıl çizgi (bağ)
	public static final int STIL_SN_ISARET = 2011;      // kapana/ağa yakalanan hedefte Kafadan Vuruş nişanı; yalnız Caitlyn görür (varlık)

	private static final int BARIS = 0, KAPAN = 1, AG = 2, KOZ = 3;

	public SerifNisanci() {
		super("serif_nisanci", "Caitlyn");
	}

	/** Kurulu kapan. */
	static final class Tuzak {
		final Vec3 konum;
		int kurulma, kalan, gorsel;

		Tuzak(Vec3 konum, int kurulma, int kalan, int gorsel) {
			this.konum = konum;
			this.kurulma = kurulma;
			this.kalan = kalan;
			this.gorsel = gorsel;
		}
	}

	/**
	 * Kapan/ağ ile kazanılan özel Kafa Vuruşu: bitiş zamanı, kapan ek hasarı var mı ve hedefin üstündeki nişan işaretinin
	 * kimliği ({@link #STIL_SN_ISARET}; yalnız Caitlyn'e gider, gönderilemediyse -1).
	 */
	record Ozel(long bitis, boolean kapan, int gorsel) {}

	/** Uçan Kozunu Oyna kurşunu. */
	static final class Kursun {
		Vec3 konum;
		final LivingEntity hedef;
		final double hasar;
		final int gorsel;
		int omur;

		Kursun(Vec3 konum, LivingEntity hedef, double hasar, int gorsel, int omur) {
			this.omur = omur;
			this.konum = konum;
			this.hedef = hedef;
			this.hasar = hasar;
			this.gorsel = gorsel;
		}
	}

	static final class Veri {
		int yuk;
		int sarj = -1, sarjSayac;
		final List<Tuzak> tuzaklar = new ArrayList<>();
		final Map<LivingEntity, Ozel> ozel = new HashMap<>();
		final Map<LivingEntity, Long> kapanBagisik = new HashMap<>();
		int qKalan;
		Vec3 qYon;
		Kursun kursun;
		LivingEntity rHedef;
		int rNisan, rLazer;
		boolean kafaHazirGorsel;
		int kafaGorsel;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Barış Yapıcı", "Kapan", "90 Kalibre Ağ", "Kozunu Oyna"};
	}

	@Override
	public String rol() {
		return "Nişancı · Kuşatmacı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Kafa Vuruşu",
				"Normal vuruşların yük biriktirir (çalıdayken iki kat). 5 yükte (çalıda 4) sonraki vuruş SG'nin %60-80'i "
						+ "(+kritik şansına göre %0-80) ek fiziksel hasar verir; şampiyon olmayanlara %110. Kapana ya da ağa yakalanan "
						+ "hedefe 1,8 sn içinde iki kat uzaktan (1300) yük harcamadan bir Tetik Disiplini daha atarsın."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"0,6 sn nişan alıp delici bir mermi atarsın: 50-230 (+%125-205 SG) fiziksel. İlk isabetten sonra mermi genişler ve "
						+ "sonrakilere %60 vurur. (10-6 sn)",
				"Nişan noktasına kapan kurarsın (1 sn'de kurulur, 30-50 sn durur). Basan düşman şampiyonu 1,5 sn köklenir; ona "
						+ "atacağın Tetik Disiplini 35-215 (+%30 bonus SG) fazla vurur. Yükler 26-10 sn'de bir dolar (en çok 3-5). (0,5 sn)",
				"İleri bir ağ atıp 390 birim geri sıçrarsın. İlk düşman: 80-280 (+%80 YG) büyü, %50 yavaşlatma (1 sn) ve iki kat "
						+ "menzilden bir Tetik Disiplini. (16-8 sn)",
				"Nişangahtaki düşman şampiyona 1 sn kanal yaparsın (yerinden kıpırdamazsın), sonra kurşun: 300-650 (+%100 bonus SG, "
						+ "+kritikle %30'a kadar) fiziksel. Araya giren düşman şampiyon kurşunu yer. Kesilirse bekleme 5 sn. (90 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case BARIS -> Nisan.cizgi(lolBlok(BARIS, "menzil"), lolBlok(BARIS, "genislik"));
			case KAPAN -> Nisan.alan(lolBlok(KAPAN, "menzil"), 0.7);
			case AG -> Nisan.cizgi(lolBlok(AG, "menzil"), lolBlok(AG, "genislik"));
			case KOZ -> Nisan.hedef(lolBlok(KOZ, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case BARIS -> 10 * 20;
			case KAPAN -> 10;
			case AG -> 16 * 20;
			case KOZ -> 90 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). E geri sıçrama (wiki Caitlyn: Grounded Disabled). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == AG;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case BARIS -> baris(oyuncu, durum, v);
			case KAPAN -> kapan(oyuncu, durum, v);
			case AG -> ag(oyuncu, durum, v);
			case KOZ -> koz(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Kafa Vuruşu ------------------------------------------------------------------------------------------

	private static double pasifOrani(PlayerState durum) {
		var p = durum.statlar.veri.pasif;
		int seviye = durum.statlar.seviye;
		var esikler = p.dizi("adOraniSeviyeleri");
		int kademe = 1;
		for (int i = 0; i < esikler.size(); i++) if (seviye >= esikler.get(i).getAsInt()) kademe = i + 1;
		return p.d("adOrani", kademe);
	}

	/** Yük eşiği (çalıdaysa 4). */
	private static int esik(ServerPlayer oyuncu, PlayerState durum) {
		var p = durum.statlar.veri.pasif;
		return (int) (com.kuzencraft.sampiyonlar.mac.Sis.caliMi(oyuncu) ? p.d("caliYiginGerekli") : p.d("yiginGerekli"));
	}

	private static boolean ozelVar(Veri v, LivingEntity hedef, long simdi) {
		Ozel o = v.ozel.get(hedef);
		return o != null && o.bitis() >= simdi;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null || hedef instanceof Yapi) return;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		var p = durum.statlar.veri.pasif;
		Ozel o = v.ozel.get(hedef);
		boolean ozel = o != null && o.bitis() >= simdi;
		boolean kafa = ozel;
		if (ozel) {
			v.ozel.remove(hedef);
			GorselEfekt.bitirYalniz(oyuncu, o.gorsel());
		} else {
			v.yuk += com.kuzencraft.sampiyonlar.mac.Sis.caliMi(oyuncu) ? 2 : 1;
			if (v.yuk > esik(oyuncu, durum)) {
				kafa = true;
				v.yuk = 0;
			}
		}
		if (!kafa) return;
		double oran = Katilim.sampiyonMu(hedef) ? pasifOrani(durum) : p.d("sampiyonDisiAdOrani");
		oran += p.d("kritikOrani") * durum.statlar.kritik();
		double ek = durum.ad() * oran;
		if (ozel && o.kapan()) ek += durum.d(KAPAN, "headshotHasar") + durum.bonusAd() * durum.d(KAPAN, "headshotBonusAdOrani");
		Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.FIZIKSEL);
		ServerLevel level = oyuncu.level();
		GorselEfekt.patlama(level, STIL_SN_KAFA, hedef.position().add(0, hedef.getBbHeight() * 0.8, 0), 1.3, 8);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4F, 1.8F);
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		if (durum.statlar == null || !ozelVar(v, hedef, oyuncu.level().getGameTime())) return 0;
		return Math.max(0, LolVeri.blok(durum.statlar.veri.pasif.d("tuzakAgMenzil")) - durum.statlar.menzilBlok());
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null || v.ozel.isEmpty()) return 0;
		return Math.max(0, LolVeri.blok(durum.statlar.veri.pasif.d("tuzakAgMenzil")) - durum.statlar.menzilBlok());
	}

	private void ozelVer(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef, boolean kapan) {
		if (durum.statlar == null) return;
		int sure = (int) Math.round(durum.statlar.veri.pasif.d("tuzakAgSure") * 20);
		long bitis = oyuncu.level().getGameTime() + sure;
		Ozel eski = v.ozel.get(hedef);
		if (eski != null) GorselEfekt.bitirYalniz(oyuncu, eski.gorsel());
		// LoL: yakalanan hedefin üstünde, uzaktan Kafadan Vuruş atılabileceğini gösteren nişan (süre = pencere)
		int gorsel = GorselEfekt.varlikYalniz(oyuncu, STIL_SN_ISARET, hedef, 1, sure);
		v.ozel.put(hedef, new Ozel(bitis, kapan || eski != null && eski.kapan() && eski.bitis() >= oyuncu.level().getGameTime(), gorsel));
	}

	// --- 1: Barış Yapıcı ---------------------------------------------------------------------------------------------

	private boolean baris(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.qKalan > 0) return false;
		v.qYon = oyuncu.getLookAngle();
		v.qKalan = Math.max(1, durum.tick(BARIS, "gecikme"));
		GorselEfekt.varlik(oyuncu.level(), STIL_SN_NISAN, oyuncu, 0.6, v.qKalan);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), SoundSource.PLAYERS, 1.0F, 0.9F);
		return true;
	}

	private void barisAt(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double menzil = durum.blok(BARIS, "menzil");
		double hasar = durum.d(BARIS, "hasar") + durum.ad() * durum.d(BARIS, "adOrani");
		double genis = durum.blok(BARIS, "genisGenislik");
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(v.qYon.scale(0.8));
		Mermi.firlat(new Mermi(oyuncu, bas, v.qYon, durum.blok(BARIS, "hiz") / 20, menzil)
				.maksIsabet(99)
				.genislik(durum.blok(BARIS, "genislik"))
				.gorsel(STIL_SN_MERMI, 0.6F)
				.isabet((e, m) -> {
					boolean ilk = m.isabetSayisi() == 1;
					Hasar.yetenek(oyuncu, e, ilk ? hasar : hasar * durum.d(BARIS, "ikinciCarpan"), Hasar.Tur.FIZIKSEL);
					if (ilk) m.genislik(genis);
					GorselEfekt.patlama(oyuncu.level(), STIL_SN_KAFA, e.position().add(0, e.getBbHeight() * 0.6, 0), 0.8, 6);
				}));
		GorselEfekt.patlama(oyuncu.level(), STIL_SN_ATIS, bas.add(v.qYon.scale(0.6)), 0.8, 5);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5F, 1.9F);
	}

	// --- 2: Kapan ------------------------------------------------------------------------------------------------------

	private static int maksSarj(PlayerState durum) {
		return (int) durum.d(KAPAN, "maksTuzak");
	}

	private boolean kapan(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.sarj < 0) v.sarj = maksSarj(durum);
		if (v.sarj <= 0) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.serif_nisanci.kapan_yok", String.format("%.1f", v.sarjSayac / 20.0)));
			return false;
		}
		Vec3 yer = Hedefleme.yereNisan(oyuncu, durum.blok(KAPAN, "menzil"));
		if (yer == null) return false;
		ServerLevel level = oyuncu.level();
		int kalan = durum.tick(KAPAN, "tuzakSure");
		int gorsel = GorselEfekt.yer(level, STIL_SN_TUZAK, yer, 0.7, kalan);
		v.tuzaklar.add(new Tuzak(yer, durum.tick(KAPAN, "kurulmaSure"), kalan, gorsel));
		while (v.tuzaklar.size() > maksSarj(durum)) {
			Tuzak eski = v.tuzaklar.removeFirst();
			GorselEfekt.bitir(level, eski.gorsel, eski.konum);
		}
		if (v.sarj == maksSarj(durum)) v.sarjSayac = durum.tick(KAPAN, "sarjYenileme");
		v.sarj--;
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 1.0F, 1.4F);
		return true;
	}

	private void kapanTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.sarj < 0) v.sarj = maksSarj(durum);
		if (v.sarj < maksSarj(durum) && --v.sarjSayac <= 0) {
			v.sarj++;
			v.sarjSayac = durum.tick(KAPAN, "sarjYenileme");
		}
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		v.kapanBagisik.values().removeIf(t -> t < simdi);
		for (Iterator<Tuzak> it = v.tuzaklar.iterator(); it.hasNext();) {
			Tuzak t = it.next();
			if (--t.kalan <= 0) {
				it.remove();
				continue;
			}
			if (t.kurulma > 0) {
				t.kurulma--;
				continue;
			}
			LivingEntity basan = null;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, t.konum, 0.6, 1.5)) {
				if (Katilim.sampiyonMu(e) && !v.kapanBagisik.containsKey(e)) {
					basan = e;
					break;
				}
			}
			if (basan == null) continue;
			it.remove();
			GorselEfekt.bitir(level, t.gorsel, t.konum);
			int kok = durum.tick(KAPAN, "kokSure");
			KitleKontrol.kokle(basan, kok);
			v.kapanBagisik.put(basan, simdi + durum.tick(KAPAN, "bagisiklikSure"));
			ozelVer(oyuncu, durum, v, basan, true);
			GorselEfekt.varlik(level, STIL_SN_YAKALANDI, basan, 1, kok);
			level.playSound(null, t.konum.x, t.konum.y, t.konum.z, SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 1.2F, 1.6F);
		}
	}

	// --- 3: 90 Kalibre Ağ ------------------------------------------------------------------------------------------------

	private boolean ag(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(bakis.scale(0.6));
		double hasar = durum.d(AG, "hasar") + durum.ap() * durum.d(AG, "apOrani");
		Mermi.firlat(new Mermi(oyuncu, bas, bakis, durum.blok(AG, "hiz") / 20, durum.blok(AG, "menzil"))
				.genislik(durum.blok(AG, "genislik"))
				.gorsel(STIL_SN_AG, 0.8F)
				.isabet((e, m) -> {
					Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
					int sure = durum.tick(AG, "yavasSure");
					KitleKontrol.yavaslat(e, sure, durum.d(AG, "yavas"));
					if (!(e instanceof Yapi)) ozelVer(oyuncu, durum, v, e, false);
					GorselEfekt.varlik(level, STIL_SN_AG_HEDEF, e, 1, Math.max(sure, 20));
				}));
		// Geri tepme: bakışın tersine, yatay
		Vec3 geri = new Vec3(-bakis.x, 0, -bakis.z);
		if (geri.lengthSqr() < 1.0E-4) geri = new Vec3(0, 0, 1);
		Vec3 hedef = oyuncu.position().add(geri.normalize().scale(durum.blok(AG, "geriTepme")));
		Hareket.atil(oyuncu, hedef, durum.d(AG, "mcGeriTepmeHizi"), durum.tick(AG, "mcGeriTepmeSure"), null, p -> {});
		GorselEfekt.patlama(level, STIL_SN_ATIS, bas, 1.2, 8);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.0F, 0.7F);
		return true;
	}

	// --- 4: Kozunu Oyna --------------------------------------------------------------------------------------------------

	private boolean koz(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double menzil = durum.blok(KOZ, "menzil");
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, menzil,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && Katilim.sampiyonMu(e) && !(e instanceof Yapi));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.serif_nisanci.koz_yok"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		int kanal = durum.tick(KOZ, "sarjSure");
		v.rHedef = hedef;
		v.rNisan = GorselEfekt.varlik(level, STIL_SN_NISAN, hedef, 1.4, kanal + 2);
		v.rLazer = GorselEfekt.bag(level, STIL_SN_LAZER, oyuncu, hedef, 0.05, kanal + 2);
		double bedel = durum.d(KOZ, "mana");
		Kanal.baslat(oyuncu, kanal, true,
				(p, gecen) -> hedef.isAlive() && hedef.level() == p.level() && hedef.distanceTo(p) <= menzil + 4,
				() -> kursunAt(oyuncu, durum, v, hedef),
				() -> {
					GorselEfekt.bitir(level, v.rNisan, hedef.position());
					GorselEfekt.bitir(level, v.rLazer, hedef.position());
					durum.sayaclar[KOZ] = durum.tick(KOZ, "iptalBekleme");
					durum.maksSayaclar[KOZ] = durum.sayaclar[KOZ];
					if (durum.statlar != null) durum.statlar.mana = Math.min(durum.statlar.maxMana(), durum.statlar.mana + bedel);
				});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SPYGLASS_USE, SoundSource.PLAYERS, 1.5F, 0.8F);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	private void kursunAt(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		ServerLevel level = oyuncu.level();
		double kritik = durum.statlar == null ? 0 : durum.statlar.kritik();
		double hasar = (durum.d(KOZ, "hasar") + durum.bonusAd() * durum.d(KOZ, "bonusAdOrani")) * (1 + durum.d(KOZ, "kritikOrani") * kritik);
		Vec3 bas = Hedefleme.namlu(oyuncu, 0.8);
		Vec3 son = hedef.getBoundingBox().getCenter();
		int g = GorselEfekt.mermi(level, STIL_SN_KURSUN, bas, son.subtract(bas), durum.blok(KOZ, "hiz") / 20,
				bas.distanceTo(son) + 8, 0.7, hedef);
		v.kursun = new Kursun(bas, hedef, hasar, g, durum.tick(KOZ, "mcKursunOmru"));
		GorselEfekt.patlama(level, STIL_SN_ATIS, bas, 1.6, 8);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 1.6F);
	}

	/** Kurşun hedefe doğru uçar; yolundaki ilk düşman şampiyon (hedef dahil) yer. */
	private void kursunTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Kursun k = v.kursun;
		ServerLevel level = oyuncu.level();
		if (!k.hedef.isAlive() || k.hedef.level() != level || --k.omur <= 0) {
			GorselEfekt.bitir(level, k.gorsel, k.konum);
			v.kursun = null;
			return;
		}
		double hiz = durum.blok(KOZ, "hiz") / 20;
		double genislik = durum.blok(KOZ, "genislik");
		for (double d = 0; d < hiz; d += 0.4) {
			Vec3 hedefNokta = k.hedef.getBoundingBox().getCenter();
			Vec3 fark = hedefNokta.subtract(k.konum);
			double adim = Math.min(0.4, fark.length());
			k.konum = k.konum.add(fark.normalize().scale(adim));
			LivingEntity vurulan = null;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, k.konum, genislik + 0.4, 1.5)) {
				if (Katilim.sampiyonMu(e) && e.getBoundingBox().inflate(genislik).contains(k.konum)) {
					vurulan = e;
					break;
				}
			}
			if (vurulan == null && k.hedef.getBoundingBox().inflate(0.3).contains(k.konum)) vurulan = k.hedef;
			if (Mermi.engellendi(level, k.konum.subtract(fark.normalize().scale(adim)), k.konum, oyuncu)) {
				GorselEfekt.bitir(level, k.gorsel, k.konum);
				v.kursun = null;
				return;
			}
			if (vurulan != null) {
				Hasar.yetenek(oyuncu, vurulan, k.hasar, Hasar.Tur.FIZIKSEL);
				GorselEfekt.bitir(level, k.gorsel, k.konum);
				GorselEfekt.patlama(level, STIL_SN_KAFA, vurulan.position().add(0, vurulan.getBbHeight() * 0.7, 0), 2.0, 10);
				level.playSound(null, vurulan.getX(), vurulan.getY(), vurulan.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8F, 1.4F);
				v.kursun = null;
				return;
			}
		}
	}

	// --- Tick / HUD -------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		if (v.qKalan > 0 && --v.qKalan == 0) barisAt(oyuncu, durum, v);
		kapanTick(oyuncu, durum, v);
		if (v.kursun != null) kursunTick(oyuncu, durum, v);
		long simdi = oyuncu.level().getGameTime();
		v.ozel.entrySet().removeIf(en -> en.getValue().bitis() < simdi || !en.getKey().isAlive());
		// Kafa Vuruşu hazır: tüfekte altın parıltı
		boolean hazir = v.yuk >= esik(oyuncu, durum);
		if (hazir != v.kafaHazirGorsel) {
			v.kafaHazirGorsel = hazir;
			if (hazir) v.kafaGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_SN_KAFA, oyuncu, 0.5, 6000);
			else GorselEfekt.bitir(oyuncu.level(), v.kafaGorsel, oyuncu.position());
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		Kanal.kes(oyuncu);
		for (Tuzak t : v.tuzaklar) GorselEfekt.bitir(oyuncu.level(), t.gorsel, t.konum);
		v.tuzaklar.clear();
		for (Ozel o : v.ozel.values()) GorselEfekt.bitirYalniz(oyuncu, o.gorsel());
		v.ozel.clear();
		if (v.kafaHazirGorsel) GorselEfekt.bitir(oyuncu.level(), v.kafaGorsel, oyuncu.position());
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.serif_nisanci", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.qKalan, Math.max(0, v.sarj) == 0 ? v.sarjSayac : 0, 0, v.kursun != null ? 1 : 0};
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	public static int yuk(PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk;
	}

	public static int kapanYuku(PlayerState durum) {
		Veri v = durum.veri();
		return v.sarj < 0 ? maksSarj(durum) : v.sarj;
	}

	public static int kapanSayisi(PlayerState durum) {
		Veri v = durum.veri();
		return v.tuzaklar.size();
	}

	public static boolean ozelKafaVurusu(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return ozelVar(durum.veri(), hedef, oyuncu.level().getGameTime());
	}

	/** Test: hedefin üstündeki Kafadan Vuruş nişanının kimliği (yoksa -1). */
	public static int isaretGorseli(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		Ozel o = v.ozel.get(hedef);
		return o != null && o.bitis() >= oyuncu.level().getGameTime() ? o.gorsel() : -1;
	}

	/** Test: kapanı oyuncunun isteğine bakmadan belirli bir noktaya kurar. */
	public static void kapanKur(ServerPlayer oyuncu, PlayerState durum, Vec3 yer, int kurulma) {
		Veri v = durum.veri();
		v.tuzaklar.add(new Tuzak(yer, kurulma, durum.tick(KAPAN, "tuzakSure"),
				GorselEfekt.yer(oyuncu.level(), STIL_SN_TUZAK, yer, 0.7, durum.tick(KAPAN, "tuzakSure"))));
	}
}
