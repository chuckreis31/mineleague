package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Lanet;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Lanetli Mumya (Lanetli Mumya esinli): bandajla yakalayıp herkesi sersemleten, lanetiyle büyü hasarını artıran tank.
 * <ul>
 *   <li>Z – Bandaj Atışı (2 yük): ilk vurduğu düşmanı sersemletir, sen ona çekilirsin.</li>
 *   <li>X – Umutsuzluk: aç/kapa; yarım saniyede bir çevrene en yüksek canın yüzdesi kadar büyü hasarı (saniyede 8 mana).</li>
 *   <li>C – Öfke Nöbeti: pasifte aldığın fiziksel hasar azalır; etkinleştirince çevrene büyü hasarı. Normal vuruş yedikçe bekleme kısalır.</li>
 *   <li>V – Hüzünlü Mumyanın Laneti: çevredeki herkesi sersemletir ve lanetler.</li>
 *   <li>Pasif – Lanetli Dokunuş: normal vuruşların lanetler; lanetli düşman büyü hasarının %10'unu ayrıca gerçek hasar olarak alır.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → lanetli_mumya}). Bandaj rüzgar duvarına takılır.
 */
@KayitSirasi(15)
@StilAraligi(1500)
public class LanetliMumya extends Champion {
	// Görsel stiller (1500-1599; çizimleri istemcide client/efekt/stil/LanetliMumyaEfektleri)
	// Lanetli Mumya (Lanetli Mumya esinli; sargı beji ve zehir yeşili)
	public static final int STIL_LM_BANDAJ = 1501;      // uçan bandaj yumağı + sargı izi (mermi)
	public static final int STIL_LM_UMUTSUZLUK = 1502;  // Umutsuzluk: yerde yeşil zehir halkası, yükselen damlalar (varlık)
	public static final int STIL_LM_OFKE = 1503;        // Öfke Nöbeti: kahverengi-yeşil şok halkası (patlama)
	public static final int STIL_LM_LANET = 1504;       // Hüzünlü Mumyanın Laneti: büyük yeşil patlama + çatlak (patlama)
	public static final int STIL_LM_SARGI = 1505;       // sersemletilen hedefe sarılan bandaj halkaları (varlık)

	private static final int BANDAJ = 0, UMUTSUZLUK = 1, OFKE = 2, LANET = 3;

	public LanetliMumya() {
		super("lanetli_mumya", "Lanetli Mumya");
	}

	static final class Veri {
		int yuk;
		int sarjKalan;       // bir sonraki yükün dolmasına (yetenek hızıyla) kalan tick
		boolean umutsuzluk;
		int umutsuzlukGorsel;
		int umutsuzlukSayac;
	}

	@Override
	public Object yeniVeri() {
		Veri v = new Veri();
		v.yuk = enFazlaYuk();
		return v;
	}

	/** Bandaj Atışı'nın en fazla yükü (json "yuk"). */
	private int enFazlaYuk() {
		var l = lol();
		return l == null ? 1 : (int) Math.max(1, l.yetenek(BANDAJ).d("yuk"));
	}

	/** Pasif lanet süresi (tick); LoL verisi yoksa 0. */
	private static int lanetSure(PlayerState durum) {
		return durum.statlar == null ? 0 : (int) Math.round(durum.statlar.veri.pasif.d("sure") * 20);
	}

	/** Pasif lanet oranı (büyü hasarının gerçek hasar olarak eklenen payı). */
	private static double lanetOran(PlayerState durum) {
		return durum.statlar == null ? 0 : durum.statlar.veri.pasif.d("oran");
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Keten Kement", "Gözyaşı Halesi", "Ağlama Krizi", "Yalnızlık Feryadı"};
	}

	@Override
	public String rol() {
		return "Tank · Öncü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Sargılı Lanet",
				"Normal vuruşların 3 sn lanetler. Lanetli düşman, kimden gelirse gelsin büyü hasarının %10'unu ayrıca gerçek hasar olarak alır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"2 yük. Bandaj ilk düşmana: 70-170 (+%85 YG) büyü, 1 sn sersemletme; ona çekilirsin. Atışlar arası 3 sn. (yük: 16-12 sn)",
				"Aç/kapa: her 0,5 sn çevrene 5 + en yüksek canın %0,5-1'i (+100 YG başına %0,25) büyü. Saniyede 8 mana. (1 sn)",
				"Pasif: aldığın fiziksel hasar 5-13 (+%3 bonus zırh ve büyü direnci) azalır (en çok yarısı). Etkin: çevrene 65-185 (+%50 YG) büyü. "
						+ "Normal vuruş yedikçe bekleme 0,75 sn kısalır. (9-5 sn)",
				"Çevredeki herkese 200-400 (+%80 YG) büyü, 1,5 sn sersemletme ve lanet. (150-100 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case BANDAJ -> Nisan.cizgi(lolBlok(BANDAJ, "menzil"), lolBlok(BANDAJ, "genislik"));
			case LANET -> Nisan.cevre(lolBlok(LANET, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case BANDAJ -> 3 * 20;
			case UMUTSUZLUK -> 20;
			case OFKE -> 7 * 20;
			case LANET -> 125 * 20;
			default -> 0;
		};
	}

	/** Yetenek hızı (eşyalardan). */
	private static double yetenekHizi(PlayerState durum) {
		return durum.statlar == null ? 0 : durum.statlar.bonus("yetenekHizi");
	}

	/**
	 * Bandaj Atışı: yük kaldıysa atışlar arası sabit bekleme, kalmadıysa sıradaki yükün dolmasına kalan süre. AbilityManager
	 * yetenek hızını sonradan uygular; yükün dolma süresi zaten yetenek hızlı olduğundan burada geri çarpılır.
	 */
	@Override
	public int bekleme(int slot, PlayerState durum) {
		if (slot != BANDAJ || durum == null || durum.statlar == null) return super.bekleme(slot, durum);
		Veri v = durum.veri();
		if (v.yuk > 0) return durum.tick(BANDAJ, "sabitBekleme");
		return (int) Math.round(v.sarjKalan * (100 + yetenekHizi(durum)) / 100.0);
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == UMUTSUZLUK && v.umutsuzluk;
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). Q isabette atılma (wiki Lanetli Mumya: "Can no longer be cast while rooted", Grounded Disabled). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == BANDAJ;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case BANDAJ -> bandaj(oyuncu, durum, v);
			case UMUTSUZLUK -> umutsuzluk(oyuncu, durum, v);
			case OFKE -> ofke(oyuncu, durum);
			case LANET -> lanet(oyuncu, durum);
			default -> false;
		};
	}

	// --- Z: Bandaj Atışı ---------------------------------------------------------------------------------------

	private int sarjSuresi(PlayerState durum) {
		return (int) Math.round(super.bekleme(BANDAJ, durum) * 100.0 / (100 + yetenekHizi(durum)));
	}

	private boolean bandaj(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.yuk <= 0) return false;
		if (v.yuk >= enFazlaYuk()) v.sarjKalan = sarjSuresi(durum);
		v.yuk--;
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0);
		double hiz = LolVeri.blok(durum.d(BANDAJ, "hiz")) / 20;
		Mermi.firlat(new Mermi(oyuncu, bas, oyuncu.getLookAngle(), hiz, durum.blok(BANDAJ, "menzil"))
				.genislik(durum.blok(BANDAJ, "genislik") / 2)
				.maksIsabet(1)
				.gorsel(STIL_LM_BANDAJ, 0.8F)
				.isabet((h, m) -> {
					AbilityManager.ekHasar(oyuncu, h, durum.d(BANDAJ, "hasar") + durum.ap() * durum.d(BANDAJ, "apOrani"), Hasar.Tur.BUYU);
					int sersem = durum.tick(BANDAJ, "sersem");
					KitleKontrol.sersemlet(h, sersem);
					GorselEfekt.varlik(level, STIL_LM_SARGI, h, 0.8, sersem);
					// Mumya bandajla hedefe çekilir
					double atilma = LolVeri.blok(durum.d(BANDAJ, "atilmaHizi")) / 20;
					Hareket.atil(oyuncu, h, atilma, 30, null, p -> level.sendParticles( // 30 tick: atılma güvenlik sınırı (MC)
							new net.minecraft.core.particles.DustParticleOptions(0xE8DCC0, 1.0F), p.x, p.y + 1, p.z, 2, 0.1, 0.2, 0.1, 0));
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1.2F, 0.6F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1.0F, 0.7F);
		return true;
	}

	// --- X: Umutsuzluk -----------------------------------------------------------------------------------------

	private boolean umutsuzluk(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.umutsuzluk) {
			umutsuzlukKapat(oyuncu, v);
			return false; // kapatmak beklemeye dokunmaz
		}
		if (durum.statlar != null && durum.statlar.mana < durum.d(UMUTSUZLUK, "manaSaniye") * durum.d(UMUTSUZLUK, "aralik")) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.lanetli_mumya.umutsuzluk_mana"));
			return false;
		}
		v.umutsuzluk = true;
		v.umutsuzlukSayac = 0;
		v.umutsuzlukGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_LM_UMUTSUZLUK, oyuncu, durum.blok(UMUTSUZLUK, "yaricap"), 20 * 60 * 30);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	private void umutsuzlukKapat(ServerPlayer oyuncu, Veri v) {
		v.umutsuzluk = false;
		if (v.umutsuzlukGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.umutsuzlukGorsel, oyuncu.position());
		v.umutsuzlukGorsel = 0;
	}

	private void umutsuzlukTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		int aralik = Math.max(1, durum.tick(UMUTSUZLUK, "aralik"));
		if (++v.umutsuzlukSayac % aralik != 0) return;
		// Mana: saniyede 8 (her aralıkta payı); bitince kapanır
		if (durum.statlar != null) {
			double bedel = durum.d(UMUTSUZLUK, "manaSaniye") * aralik / 20.0;
			if (durum.statlar.mana < bedel) {
				umutsuzlukKapat(oyuncu, v);
				return;
			}
			durum.statlar.mana -= bedel;
		}
		double yuzde = durum.d(UMUTSUZLUK, "canYuzde") + durum.ap() / 100.0 * durum.d(UMUTSUZLUK, "yuzApBasina");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), durum.blok(UMUTSUZLUK, "yaricap"), 2.5)) {
			double maxCan = Hasar.lolOlcekli(e) ? e.getMaxHealth() : e.getMaxHealth() * Hasar.VANILLA_OLCEK;
			AbilityManager.ekHasar(oyuncu, e, durum.d(UMUTSUZLUK, "hasar") + maxCan * yuzde, Hasar.Tur.BUYU);
		}
	}

	// --- C: Öfke Nöbeti ----------------------------------------------------------------------------------------

	private boolean ofke(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(OFKE, "yaricap");
		double hasar = durum.d(OFKE, "hasar") + durum.ap() * durum.d(OFKE, "apOrani");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 2.5)) {
			AbilityManager.ekHasar(oyuncu, e, hasar, Hasar.Tur.BUYU);
		}
		GorselEfekt.patlama(level, STIL_LM_OFKE, oyuncu.position().add(0, 0.6, 0), r, 10);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_STUNNED, SoundSource.PLAYERS, 0.9F, 1.3F);
		return true;
	}

	/** Pasif azaltma: sabit + %3 bonus zırh + %3 bonus büyü direnci (öğrenilmişse). */
	private static void ofkeAzaltma(PlayerState durum) {
		var st = durum.statlar;
		if (st == null) return;
		double a = st.derece[OFKE] == 0 ? 0
				: durum.d(OFKE, "azaltma") + st.bonusZirh() * durum.d(OFKE, "bonusZirhOrani") + st.bonus("buyuDirenci") * durum.d(OFKE, "bonusBdOrani");
		if (Math.abs(st.bonus("fizikselSabitAzaltma") - a) > 1e-6) st.kaliciAyarla("fizikselSabitAzaltma", "lm_ofke", a);
	}

	// --- V: Hüzünlü Mumyanın Laneti ------------------------------------------------------------------------------

	private boolean lanet(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(LANET, "yaricap");
		double hasar = durum.d(LANET, "hasar") + durum.ap() * durum.d(LANET, "apOrani");
		int sersem = durum.tick(LANET, "sersem");
		int lanetSure = lanetSure(durum);
		double lanetOran = lanetOran(durum);
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
			Lanet.lanetle(e, lanetSure, lanetOran); // önce lanet: ultinin büyü hasarı da ek gerçek hasar verir
			AbilityManager.ekHasar(oyuncu, e, hasar, Hasar.Tur.BUYU);
			KitleKontrol.sersemlet(e, sersem);
			GorselEfekt.varlik(level, STIL_LM_SARGI, e, 0.9, sersem);
		}
		GorselEfekt.patlama(level, STIL_LM_LANET, oyuncu.position().add(0, 0.5, 0), r, 16);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.9F, 0.7F);
		return true;
	}

	// --- Pasif ---------------------------------------------------------------------------------------------------

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (hedef.isAlive()) Lanet.lanetle(hedef, lanetSure(durum), lanetOran(durum));
	}

	/** Öfke Nöbeti: Mumya normal vuruş yedikçe beklemesi kısalır. */
	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!(hedef instanceof ServerPlayer p) || !Hasar.otomatikAktif()) return;
		PlayerState durum = AbilityManager.durumVarsa(p, this);
		if (durum == null || durum.statlar == null || durum.statlar.derece[OFKE] == 0) return;
		durum.sayaclar[OFKE] = Math.max(0, durum.sayaclar[OFKE] - durum.tick(OFKE, "vurulmaAzalma"));
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		int enFazla = enFazlaYuk();
		if (v.yuk < enFazla && --v.sarjKalan <= 0) {
			v.yuk++;
			if (v.yuk < enFazla) v.sarjKalan = sarjSuresi(durum);
		}
		// Yük kalmışken sayaç yükün dolmasını beklemesin
		if (v.yuk > 0 && durum.sayaclar[BANDAJ] > durum.tick(BANDAJ, "sabitBekleme")) durum.sayaclar[BANDAJ] = 0;
		if (v.umutsuzluk) umutsuzlukTick(oyuncu, durum, v);
		ofkeAzaltma(durum);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null) return;
		if (durum.statlar != null) durum.statlar.kaliciAyarla("fizikselSabitAzaltma", "lm_ofke", 0);
		if (durum.veri() instanceof Veri v) umutsuzlukKapat(oyuncu, v);
	}

	/** Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		umutsuzlukKapat(oyuncu, v); // aç/kapa: ölünce kapanır
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.lanetli_mumya", yuk, enFazlaYuk());
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, v.umutsuzluk ? 1 : 0, 0, 0};
	}

	/** Testler için: Bandaj yükü. */
	public static int yuk(PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk;
	}

	/** Testler için: Umutsuzluk açık mı. */
	public static boolean umutsuzlukAcik(PlayerState durum) {
		Veri v = durum.veri();
		return v.umutsuzluk;
	}
}
