package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.YerlesikBirim;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Dişli Profesör (Heimerdinger esinli): cebinden taret çıkaran, roket ve şimşek bombası atan minik mucit.
 * <ul>
 *   <li>Pasif – Dişli Yakınlığı: dost kulenin ya da kendi taretinin yakınında hareket hızı.</li>
 *   <li>1 – Taret Kur: kitle (en çok 3, dolar) ateş eden taret kurar; en çok 3 taret, 4.'sü en eskiyi söker.</li>
 *   <li>2 – Mikro Roketler: yelpaze hâlinde 5 roket; aynı hedefe sonrakiler az vurur; şampiyona isabet taret ışınını doldurur.</li>
 *   <li>3 – Fırtına Bombası: noktaya bomba; çevreyi yavaşlatır, ortadakini sersemletir; şampiyona isabet ışınları doldurur.</li>
 *   <li>4 – Büyük Güncelleme: sonraki yetenek güçlenir (üstün taret, roket sağanağı, seken bomba), mana harcamaz.</li>
 * </ul>
 * Taretler ortak {@link YerlesikBirim}'dir. Sayılar {@code lol_degerleri.json → disli_profesor}.
 */
@KayitSirasi(59)
@StilAraligi(19200)
public class DisliProfesor extends Champion {
	public static final int STIL_DP_ATIS = 19201;      // taret atışı: küçük mavi enerji topu (mermi)
	public static final int STIL_DP_ISIN = 19202;      // taret ışını: kalın mavi-beyaz ışın (ışın)
	public static final int STIL_DP_ROKET = 19203;     // mikro roket: dumanlı küçük roket (mermi)
	public static final int STIL_DP_ROKET_PATLAMA = 19204; // roket patlaması (patlama, küçük)
	public static final int STIL_DP_BOMBA = 19205;     // fırtına bombası: dönen bakır küre, kıvılcımlı (mermi)
	public static final int STIL_DP_FIRTINA = 19206;   // bomba patlaması: şimşekli mavi halka (patlama)
	public static final int STIL_DP_GUCLU = 19207;     // Büyük Güncelleme açık: başın çevresinde dönen dişliler (varlık)
	public static final int STIL_DP_KURULUM = 19208;   // taret kurulumu: yerde dişli halka (patlama)
	public static final int STIL_DP_USTUN_ATIS = 19209; // üstün taret atışı: iri turuncu enerji (mermi)
	public static final int STIL_DP_USTUN_ISIN = 19210; // üstün taret ışını (ışın)

	public static final String TARET = "disli_profesor_taret", USTUN = "disli_profesor_ustun";
	private static final int KUR = 0, ROKET = 1, BOMBA = 2, GUNCELLE = 3;
	private static final int[] ACI_SIRA = {0, -2, 2, -1, 1};

	public DisliProfesor() {
		super("disli_profesor", "Heimerdinger");
	}

	@Override
	public com.kuzencraft.sampiyonlar.mac.BotKurali botKurali() {
		return new DisliProfesorBotu();
	}

	/** Taret başı durum ({@link YerlesikBirim#veri}). */
	static final class Taret {
		final boolean ustun;
		double yuk;
		long isinAni = -1;
		LivingEntity isinHedefi;

		Taret(boolean ustun) {
			this.ustun = ustun;
		}
	}

	static final class Veri {
		int kit = -1, kitSayac;
		boolean guclu;
		int gucluGorsel;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"H-28G Evrim Tareti", "Hextech Mikro Roketler", "CH-2 Elektron Bombası", "GELİŞTİR!!!"};
	}

	@Override
	public String rol() {
		return "Büyücü · Alan Kontrolü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Hextech Takviyesi", "Dost bir kulenin ya da kendi taretinin 300 birim yakınında %20 hareket hızı kazanırsın."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Taret kiti harcayarak (en çok 3; 20 sn'de bir dolar) nişan noktasına taret kurarsın (en çok 3 taret, 4.'sü en eskisini "
						+ "söker). Taret 7-23 (+%35 YG) büyü vurur, saniyede %1,1 dolan ışını 40-120 (+%55 YG) büyü verir; senden uzun süre "
						+ "uzak kalırsa uyur. Vurduğun düşmanı önce vurur. (1 sn)",
				"Nişan yönüne yelpaze hâlinde 5 roket atarsın: ilk roket 50-150 (+%55 YG), aynı hedefe sonrakiler 10-30 (+%12 YG) büyü "
						+ "(minyona 30-90). Şampiyona her roket yakındaki taretlerin ışınını %20 doldurur. (11-7 sn)",
				"Nişan noktasına şimşek bombası atarsın: 60-220 (+%60 YG) büyü, 2 sn %35 yavaşlatma, ortadakilere 1,5 sn sersemletme. "
						+ "Şampiyona isabet yakındaki taretlerin ışınını doldurur. (11 sn)",
				"Sonraki yeteneğin güçlenir ve mana harcamaz: Üstün Taret (8 sn, şampiyon öncelikli, yavaşlatan ağır atış), Roket Sağanağı "
						+ "(4 dalga × 5 roket), Seken Bomba (3 kez patlar). Tekrar basarsan vazgeçersin. (100-70 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		boolean guclu = aktifSureler != null && aktifSureler[GUNCELLE] > 0;
		return switch (slot) {
			case KUR -> Nisan.alan(guclu ? lolBlok(KUR, "gucluMenzil") : lolBlok(KUR, "menzil"), 0.5);
			case ROKET -> Nisan.cizgi(lolBlok(ROKET, "menzil"), lolBlok(ROKET, "genislik"));
			case BOMBA -> Nisan.alan(lolBlok(BOMBA, "menzil"), guclu ? lolBlok(BOMBA, "gucluYaricap") : lolBlok(BOMBA, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case KUR -> 20;
			case ROKET -> 11 * 20;
			case BOMBA -> 11 * 20;
			case GUNCELLE -> 100 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (slot == GUNCELLE) return guncelle(oyuncu, durum, v);
		boolean guclu = v.guclu;
		boolean oldu = switch (slot) {
			case KUR -> guclu ? ustunTaret(oyuncu, durum) : taret(oyuncu, durum, v);
			case ROKET -> roket(oyuncu, durum, guclu);
			case BOMBA -> bomba(oyuncu, durum, guclu);
			default -> false;
		};
		if (oldu && guclu) {
			// Güçlü yetenek mana harcamaz (bedel kullan()'dan sonra düşülür: önce geri ekle); Büyük Güncelleme'nin beklemesi başlar
			if (durum.statlar != null) durum.statlar.mana += StatMotoru.manaBedeli(durum, slot);
			gucluKapat(oyuncu, v);
			int b = bekleme(GUNCELLE, durum);
			durum.sayaclar[GUNCELLE] = b;
			durum.maksSayaclar[GUNCELLE] = b;
		}
		return oldu;
	}

	private static Vec3 nokta(ServerPlayer oyuncu, double menzil) {
		Vec3 p = Hedefleme.yereNisan(oyuncu, menzil);
		if (p != null) return p;
		return Hedefleme.zemineOturt(oyuncu.level(), oyuncu.position().add(Hedefleme.duzBakis(oyuncu).scale(menzil)), 4);
	}

	// --- 4: Büyük Güncelleme (aç / kapat) -------------------------------------------------------------------------------------

	private boolean guncelle(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double bedel = durum.statlar == null ? 0 : StatMotoru.manaBedeli(durum, GUNCELLE);
		if (durum.statlar != null) durum.statlar.mana = Math.max(0, durum.statlar.mana - bedel); // açarken de kapatırken de
		if (v.guclu) {
			gucluKapat(oyuncu, v);
			int b = durum.tick(GUNCELLE, "kapatmaBekleme");
			durum.sayaclar[GUNCELLE] = b;
			durum.maksSayaclar[GUNCELLE] = b;
		} else {
			v.guclu = true;
			v.gucluGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_DP_GUCLU, oyuncu, 1, 20 * 600);
			oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7F, 1.8F);
		}
		return false; // bekleme yukarıda elle (güçlü yetenek kullanılınca ya da vazgeçince)
	}

	private static void gucluKapat(ServerPlayer oyuncu, Veri v) {
		if (!v.guclu) return;
		v.guclu = false;
		GorselEfekt.bitir(oyuncu.level(), v.gucluGorsel, oyuncu.position());
	}

	// --- 1: Taret Kur ------------------------------------------------------------------------------------------------------------

	private static int maksKit(PlayerState durum) {
		return (int) Math.round(durum.d(KUR, "kit"));
	}

	private boolean taret(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.kit < 0) v.kit = maksKit(durum);
		if (v.kit <= 0) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.disli_profesor.kit_yok", String.format("%.1f", v.kitSayac / 20.0)));
			return false;
		}
		Vec3 p = nokta(oyuncu, durum.blok(KUR, "menzil"));
		var q = durum.statlar.veri.yetenek(KUR);
		int seviye = durum.statlar.seviye;
		double ap = durum.ap();
		double can = LolVeri.seviyeArasi(q.d("can", 1), q.d("can", 2), seviye) + ap * LolVeri.seviyeArasi(q.d("canApOrani", 1), q.d("canApOrani", 2), seviye);
		var tanim = new YerlesikBirim.Tanim(TARET)
				.ad("sampiyonlar.birim.disli_profesor.taret")
				.ses(YerlesikBirim.Ses.MEKANIK)
				.can(can)
				.direnc(LolVeri.seviyeArasi(q.d("zirh", 1), q.d("zirh", 2), seviye), LolVeri.seviyeArasi(q.d("buyuDirenci", 1), q.d("buyuDirenci", 2), seviye))
				.hasar(durum.d(KUR, "hasar") + ap * durum.d(KUR, "apOrani"), Hasar.Tur.BUYU)
				.saldiriHizi(durum.d(KUR, "saldiriHizi"))
				.menzil(durum.d(KUR, "taretMenzil"))
				.gorus(durum.d(KUR, "gorus"), durum.d(KUR, "uykuGorus"))
				.omur(Integer.MAX_VALUE / 2)
				.sinir((int) durum.d(KUR, "enCokTaret"))
				.uyku(durum.d(KUR, "uykuMesafe"), durum.tick(KUR, "uykuSure"))
				.gelenCarpan(durum.d(KUR, "yakinVurusCarpani"), durum.d(KUR, "kuleCarpani"))
				.saldiri((b, h) -> atis(oyuncu, b, h, STIL_DP_ATIS))
				.tick((b, yas) -> isinTick(oyuncu, durum, b, false));
		YerlesikBirim b = YerlesikBirim.kur(oyuncu, p, tanim);
		if (b == null) return false;
		b.veri = new Taret(false);
		if (v.kit == maksKit(durum)) v.kitSayac = durum.tick(KUR, "kitYenileme");
		v.kit--;
		kurulumGorseli(oyuncu.level(), p);
		return true;
	}

	private boolean ustunTaret(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 p = nokta(oyuncu, durum.blok(KUR, "gucluMenzil"));
		var q = durum.statlar.veri.yetenek(KUR);
		int seviye = durum.statlar.seviye;
		int r = Math.max(1, durum.derece(GUNCELLE));
		double ap = durum.ap();
		var tanim = new YerlesikBirim.Tanim(USTUN)
				.ad("sampiyonlar.birim.disli_profesor.ustun")
				.ses(YerlesikBirim.Ses.MEKANIK)
				.can(LolVeri.seviyeArasi(q.d("gucluCan", 1), q.d("gucluCan", 2), seviye) + ap * q.d("gucluCanApOrani"))
				.direnc(LolVeri.seviyeArasi(q.d("gucluZirh", 1), q.d("gucluZirh", 2), seviye),
						LolVeri.seviyeArasi(q.d("gucluBuyuDirenci", 1), q.d("gucluBuyuDirenci", 2), seviye))
				.hasar(q.d("gucluHasar", r) + ap * q.d("gucluApOrani"), Hasar.Tur.BUYU)
				.saldiriHizi(q.d("gucluSaldiriHizi"))
				.menzil(q.d("gucluTaretMenzil"))
				.gorus(q.d("gucluGorus"))
				.omur((int) Math.round(q.d("gucluSure") * 20))
				.sampiyonOnce()
				.gelenCarpan(durum.d(KUR, "yakinVurusCarpani"), durum.d(KUR, "kuleCarpani"))
				.saldiri((b, h) -> ustunAtis(oyuncu, durum, b, h))
				.tick((b, yas) -> isinTick(oyuncu, durum, b, true));
		YerlesikBirim b = YerlesikBirim.kur(oyuncu, p, tanim);
		if (b == null) return false;
		b.veri = new Taret(true);
		kurulumGorseli(oyuncu.level(), p);
		return true;
	}

	private static void kurulumGorseli(ServerLevel level, Vec3 p) {
		GorselEfekt.patlama(level, STIL_DP_KURULUM, p.add(0, 0.1, 0), 1.0, 12);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.5F, 1.6F);
	}

	private static void atis(ServerPlayer oyuncu, YerlesikBirim b, LivingEntity h, int stil) {
		Hasar.procHasar(oyuncu, h, b.vurusHasari(), Hasar.Tur.BUYU);
		Vec3 cikis = b.position().add(0, b.getBbHeight() * 0.85, 0);
		Vec3 hedef = h.getBoundingBox().getCenter();
		GorselEfekt.mermi((ServerLevel) b.level(), stil, cikis, hedef.subtract(cikis), 2.2, cikis.distanceTo(hedef), 0.25, h);
	}

	private void ustunAtis(ServerPlayer oyuncu, PlayerState durum, YerlesikBirim b, LivingEntity h) {
		var q = durum.statlar.veri.yetenek(KUR);
		double r = LolVeri.blok(q.d("gucluYaricap"));
		int yavas = (int) Math.round(q.d("gucluYavasSure") * 20);
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, h.position(), r, 2)) {
			if (e instanceof Yapi) continue;
			Hasar.procHasar(oyuncu, e, b.vurusHasari(), Hasar.Tur.BUYU);
			if (e.isAlive()) KitleKontrol.yavaslat(e, yavas, q.d("gucluYavas"));
		}
		if (b.veri instanceof Taret t) t.yuk = Math.min(1, t.yuk + q.d("gucluIsinVurusDolum"));
		Vec3 cikis = b.position().add(0, b.getBbHeight() * 0.85, 0);
		Vec3 hedef = h.getBoundingBox().getCenter();
		GorselEfekt.mermi((ServerLevel) b.level(), STIL_DP_USTUN_ATIS, cikis, hedef.subtract(cikis), 1.8, cikis.distanceTo(hedef), 0.45, h);
	}

	/** Işın yükü: saniyede dolar; doluyken menzilde (şampiyon öncelikli) hedef varsa kısa hazırlıktan sonra ateş eder. */
	private void isinTick(ServerPlayer oyuncu, PlayerState durum, YerlesikBirim b, boolean ustun) {
		if (!(b.veri instanceof Taret t) || durum.statlar == null) return;
		var q = durum.statlar.veri.yetenek(KUR);
		if (b.uykuda()) {
			t.yuk = 0;
			t.isinAni = -1;
			b.gosterge(0);
			return;
		}
		t.yuk = Math.min(1, t.yuk + q.d(ustun ? "gucluIsinDolum" : "isinDolum") / 20);
		b.gosterge((int) Math.round(t.yuk * 100));
		ServerLevel level = (ServerLevel) b.level();
		long simdi = level.getGameTime();
		double menzil = LolVeri.blok(q.d("isinMenzil"));
		if (t.isinAni < 0 && t.yuk >= 1 && b.yas() % 5 == 0) {
			LivingEntity h = isinHedefi(oyuncu, b, menzil);
			if (h != null) {
				t.isinHedefi = h;
				t.isinAni = simdi + Math.max(1, Math.round(q.d("isinGecikme") * 20));
			}
		}
		if (t.isinAni >= 0 && simdi >= t.isinAni) {
			t.isinAni = -1;
			LivingEntity h = t.isinHedefi;
			t.isinHedefi = null;
			if (h == null || !h.isAlive()) return;
			t.yuk = 0;
			b.gosterge(0);
			Vec3 bas = b.position().add(0, b.getBbHeight() * 0.85, 0);
			Vec3 yon = h.getBoundingBox().getCenter().subtract(bas).normalize();
			double yari = LolVeri.blok(q.d("isinGenislik")) / 2;
			double hasar = ustun ? q.d("gucluIsinHasar", Math.max(1, durum.derece(GUNCELLE))) + durum.ap() * q.d("gucluIsinApOrani")
					: durum.d(KUR, "isinHasar") + durum.ap() * durum.d(KUR, "isinApOrani");
			for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, bas, yon, menzil, yari)) {
				if (!(e instanceof Yapi) && e != b) Hasar.procHasar(oyuncu, e, hasar, Hasar.Tur.BUYU);
			}
			GorselEfekt.isin(level, ustun ? STIL_DP_USTUN_ISIN : STIL_DP_ISIN, bas, Hedefleme.isinSonu(oyuncu, bas, yon, menzil), yari * 2, 10);
			level.playSound(null, bas.x, bas.y, bas.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8F, 2.0F);
		}
	}

	private static LivingEntity isinHedefi(ServerPlayer oyuncu, YerlesikBirim b, double menzil) {
		LivingEntity en = null, enSampiyon = null;
		double enM = menzil * menzil, enSM = menzil * menzil;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, b.position(), menzil, 3)) {
			if (e instanceof Yapi || !Hedefleme.gorunur(oyuncu, e)) continue;
			double m = e.distanceToSqr(b);
			if (m < enM) {
				enM = m;
				en = e;
			}
			if (e instanceof ServerPlayer && m < enSM) {
				enSM = m;
				enSampiyon = e;
			}
		}
		return enSampiyon != null ? enSampiyon : en;
	}

	/** Yakındaki taretlerin ışın yükünü artırır (roket / bomba şampiyona değince). */
	private static void taretYukle(ServerPlayer oyuncu, Vec3 p, double yaricap, double miktar) {
		for (YerlesikBirim b : YerlesikBirim.sahibin(oyuncu, null)) {
			if (b.veri instanceof Taret t && b.distanceToSqr(p) <= yaricap * yaricap) {
				t.yuk = Math.min(1, t.yuk + miktar);
				b.gosterge((int) Math.round(t.yuk * 100));
			}
		}
	}

	// --- 2: Mikro Roketler ------------------------------------------------------------------------------------------------------

	private boolean roket(ServerPlayer oyuncu, PlayerState durum, boolean guclu) {
		int dalga = guclu ? (int) durum.d(ROKET, "gucluDalga") : 1;
		int ara = Math.max(1, (int) Math.round(durum.d(ROKET, "gucluDalgaArasi") * 20));
		Map<Integer, Integer> sayi = new HashMap<>();
		for (int d = 0; d < dalga; d++) {
			if (d == 0) dalgaAt(oyuncu, durum, guclu, sayi);
			else Zamanlayici.sonra(oyuncu, d * ara, () -> dalgaAt(oyuncu, durum, guclu, sayi));
		}
		return true;
	}

	private void dalgaAt(ServerPlayer oyuncu, PlayerState durum, boolean guclu, Map<Integer, Integer> sayi) {
		ServerLevel level = oyuncu.level();
		int roket = (int) durum.d(ROKET, "roket");
		double aci = Math.toRadians(durum.d(ROKET, "aci"));
		Vec3 bakis = Hedefleme.duzBakis(oyuncu);
		Vec3 bas = Hedefleme.namlu(oyuncu, 0.6);
		int r = Math.max(1, durum.derece(GUNCELLE));
		double ap = durum.ap();
		double yaricap = LolVeri.blok(durum.d(ROKET, "taretYaricap"));
		for (int i = 0; i < roket; i++) {
			double a = (roket > 1 ? ACI_SIRA[i % ACI_SIRA.length] / 2.0 : 0) * aci / 2;
			Vec3 yon = new Vec3(bakis.x * Math.cos(a) - bakis.z * Math.sin(a), oyuncu.getLookAngle().y * 0.5, bakis.x * Math.sin(a) + bakis.z * Math.cos(a)).normalize();
			Mermi.firlat(new Mermi(oyuncu, bas, yon, durum.blok(ROKET, "hiz") / 20, durum.blok(ROKET, "menzil"))
					.genislik(durum.blok(ROKET, "genislik"))
					.filtre(e -> !(e instanceof Yapi))
					.gorsel(STIL_DP_ROKET, 0.4F)
					.isabet((e, m) -> {
						int n = sayi.merge(e.getId(), 1, Integer::sum);
						double h;
						if (e instanceof Minyon) h = guclu ? durum.statlar.veri.yetenek(ROKET).d("gucluIlkHasar", r) + ap * durum.d(ROKET, "gucluIlkApOrani")
								: n == 1 ? durum.d(ROKET, "ilkHasar") + ap * durum.d(ROKET, "ilkApOrani") : durum.d(ROKET, "minyonHasar") + ap * durum.d(ROKET, "minyonApOrani");
						else if (!guclu) h = n == 1 ? durum.d(ROKET, "ilkHasar") + ap * durum.d(ROKET, "ilkApOrani") : durum.d(ROKET, "sonrakiHasar") + ap * durum.d(ROKET, "sonrakiApOrani");
						else {
							var w = durum.statlar.veri.yetenek(ROKET);
							h = n == 1 ? w.d("gucluIlkHasar", r) + ap * w.d("gucluIlkApOrani")
									: n <= 5 ? w.d("gucluIkinciHasar", r) + ap * w.d("gucluIkinciApOrani") : w.d("gucluSonrakiHasar", r) + ap * w.d("gucluSonrakiApOrani");
						}
						Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
						if (e instanceof ServerPlayer) taretYukle(oyuncu, e.position(), yaricap, durum.d(ROKET, "taretYuk"));
						GorselEfekt.patlama(level, STIL_DP_ROKET_PATLAMA, m.konum(), 0.5, 5);
					}));
		}
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0F, 1.3F);
	}

	// --- 3: Fırtına Bombası ------------------------------------------------------------------------------------------------------

	private boolean bomba(ServerPlayer oyuncu, PlayerState durum, boolean guclu) {
		ServerLevel level = oyuncu.level();
		Vec3 hedef = nokta(oyuncu, durum.blok(BOMBA, "menzil"));
		Vec3 bas = Hedefleme.namlu(oyuncu, 0.6);
		Vec3 fark = hedef.add(0, 0.2, 0).subtract(bas);
		Set<LivingEntity> vurulan = new HashSet<>();
		Vec3 ileri = Hedefleme.duzBakis(oyuncu);
		Mermi.firlat(new Mermi(oyuncu, bas, fark, durum.blok(BOMBA, "hiz") / 20, fark.length())
				.filtre(e -> false)
				.gorsel(STIL_DP_BOMBA, 0.5F)
				.bitince(p -> {
					patla(oyuncu, durum, hedef, guclu, vurulan);
					if (!guclu) return;
					int sekme = (int) durum.d(BOMBA, "gucluSekme");
					double aralik = durum.blok(BOMBA, "gucluSekmeAralik");
					for (int k = 1; k < sekme; k++) {
						Vec3 q = Hedefleme.zemineOturt(level, hedef.add(ileri.scale(aralik * k)).add(0, 1.5, 0), 4);
						int kk = k;
						Zamanlayici.sonra(oyuncu, 6 * kk, () -> patla(oyuncu, durum, q, true, vurulan));
					}
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	private void patla(ServerPlayer oyuncu, PlayerState durum, Vec3 p, boolean guclu, Set<LivingEntity> vurulan) {
		ServerLevel level = oyuncu.level();
		int r5 = Math.max(1, durum.derece(GUNCELLE));
		var e3 = durum.statlar.veri.yetenek(BOMBA);
		double r = guclu ? durum.blok(BOMBA, "gucluYaricap") : durum.blok(BOMBA, "yaricap");
		double ic = guclu ? durum.blok(BOMBA, "gucluIcYaricap") : durum.blok(BOMBA, "icYaricap");
		double hasar = guclu ? e3.d("gucluHasar", r5) + durum.ap() * e3.d("gucluApOrani") : durum.d(BOMBA, "hasar") + durum.ap() * durum.d(BOMBA, "apOrani");
		boolean sampiyon = false;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, p, r, 2.5)) {
			if (e instanceof Yapi) continue;
			// Güçlü bombada rakip şampiyon bir kez hasar alır (yavaşlatma / sersemletme her patlamada)
			if (!(guclu && e instanceof ServerPlayer && !vurulan.add(e))) Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			if (!e.isAlive()) continue;
			KitleKontrol.yavaslat(e, durum.tick(BOMBA, "yavasSure"), durum.d(BOMBA, "yavas"));
			double dx = e.getX() - p.x, dz = e.getZ() - p.z;
			double icR = ic + e.getBbWidth() / 2;
			if (dx * dx + dz * dz <= icR * icR) KitleKontrol.sersemlet(e, durum.tick(BOMBA, "sersem"));
			if (e instanceof ServerPlayer) sampiyon = true;
		}
		if (sampiyon) taretYukle(oyuncu, p, LolVeri.blok(durum.d(BOMBA, "taretYaricap")), durum.d(BOMBA, "taretYuk"));
		String takim = Takimlar.takimi(oyuncu);
		if (takim != null) EkGorus.alan(takim, p, r, Mac.oyunSuresi() + durum.tick(BOMBA, "gorusSure"), false);
		GorselEfekt.patlama(level, STIL_DP_FIRTINA, p.add(0, 0.3, 0), r, 12);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.8F, 1.4F);
	}

	// --- Pasif ve tick ---------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		if (v.kit < 0) v.kit = maksKit(durum);
		if (durum.derece(KUR) > 0 && v.kit < maksKit(durum) && --v.kitSayac <= 0) {
			v.kit++;
			v.kitSayac = durum.tick(KUR, "kitYenileme");
		}
		if (oyuncu.tickCount % 5 == 0) {
			var p = durum.statlar.veri.pasif;
			double r = LolVeri.blok(p.d("yaricap"));
			durum.statlar.kaliciAyarla("hareket", "dp_pasif", yakinda(oyuncu, r) ? p.d("hareket") : 0);
		}
	}

	private static boolean yakinda(ServerPlayer oyuncu, double r) {
		for (YerlesikBirim b : YerlesikBirim.sahibin(oyuncu, null)) if (b.distanceToSqr(oyuncu) <= r * r) return true;
		String takim = Takimlar.takimi(oyuncu);
		if (takim == null) return false;
		double rk = r + 1.5; // kulenin gövdesi
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y instanceof Kule && y.isAlive() && takim.equals(y.takim()) && y.distanceToSqr(oyuncu) <= rk * rk) return true;
		}
		return false;
	}

	/** Dişli Profesör'ün vurduğu düşman taretlerin öncelikli hedefi olur (3 sn). */
	@Override
	public void vurdu(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (hedef != oyuncu && !(hedef instanceof YerlesikBirim) && KitleKontrol.dusmanMi(oyuncu, hedef)) {
			YerlesikBirim.hepsiniIsaretle(oyuncu, null, hedef, durum.tick(KUR, "isaretSure"));
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		YerlesikBirim.sahibininHepsiniKaldir(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		gucluKapat(oyuncu, v);
		if (durum.statlar != null) durum.statlar.kaliciAyarla("hareket", "dp_pasif", 0);
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.kit < 0 ? maksKit(durum) : v.kit;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.disli_profesor", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.kit == 0 ? v.kitSayac : 0, 0, 0, v.guclu ? 1 : 0};
	}

	// --- Testler için ------------------------------------------------------------------------------------------------------------------

	public static int kit(PlayerState durum) {
		Veri v = durum.veri();
		return v.kit < 0 ? maksKit(durum) : v.kit;
	}

	public static boolean guclu(PlayerState durum) {
		Veri v = durum.veri();
		return v.guclu;
	}

	public static double isinYuku(YerlesikBirim b) {
		return b.veri instanceof Taret t ? t.yuk : -1;
	}

	public static void isinYukuAyarla(YerlesikBirim b, double yuk) {
		if (b.veri instanceof Taret t) t.yuk = yuk;
	}

	public static List<YerlesikBirim> taretler(ServerPlayer oyuncu) {
		return YerlesikBirim.sahibin(oyuncu, TARET);
	}
}
