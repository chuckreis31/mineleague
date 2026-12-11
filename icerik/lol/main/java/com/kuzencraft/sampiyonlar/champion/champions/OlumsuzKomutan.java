package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.AtilmaEngeli;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
import com.kuzencraft.sampiyonlar.champion.Durdurulamaz;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Itme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.OlumErteleme;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.HashSet;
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
 * Ölümsüz Komutan (Sion esinli): eski bir imparatorluğun kara büyüyle diriltilmiş dev generali; paslı zırh, çatlak miğfer,
 * omzunda kocaman bir balta.
 * <ul>
 *   <li>Pasif – Ölümde Şan: ölünce 1,5 sn durgunlaşır, sonra azami canla dirilir; can hızla erir. Bu sürede saldırı hızı
 *       sabittir, vuruşlar hedefin azami canının %10'unu ekler ve %100 can çalar; yetenekler yerine Ölüm Atılışı (hız).</li>
 *   <li>1 – Kıyım Darbesi: baltayı yükler (2 sn'ye kadar, yerinde), tekrar basınca indirir; uzun yük daha uzağa ve daha çok
 *       vurur, 1 sn'den uzun yük havaya kaldırıp sersemletir.</li>
 *   <li>2 – Ruh Ocağı: kalkan; 3 sn sonra tekrar basınca (ya da süre bitince kalkan duruyorsa) patlar. Pasif: öldürdükçe kalıcı
 *       can.</li>
 *   <li>3 – Gözdağı Kükremesi: kükreme dalgası; ilk düşmanı yavaşlatır, zırhını azaltır. Minyona/canavara çarparsa onu
 *       fırlatır, fırlayan yolundakilere çarpar.</li>
 *   <li>4 – Durdurulamaz Saldırı: 8 sn durdurulamaz hücum; fareyle yön verilir, hızlanır. Şampiyona/duvara çarpınca, süre
 *       bitince ya da tekrar basınca yere vurur.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → olumsuz_komutan}). Ölüm ertelemesi ortak {@link OlumErteleme},
 * durdurulamazlık ortak {@link Durdurulamaz}; hücum {@link AtilmaEngeli}'ne sorar ama durdurulamaz olduğu için Sarsılmaz
 * Duruş gibi kesiciler onu durdurmaz (wiki Sion: hücumda "Cc-immune"; wiki Dash: knockdown bağışık birimi durdurmaz).
 */
@KayitSirasi(40)
@StilAraligi(5400)
public class OlumsuzKomutan extends Champion {
	// Görsel stiller (5400-5499; çizimleri istemcide client/efekt/stil/OlumsuzKomutanEfektleri)
	// Ölümsüz Komutan (Parti 11)
	public static final int STIL_OK_Q_UYARI = 5401;        // Kıyım Darbesi yüklenirken: kırmızı uyarı şeridi (ışın)
	public static final int STIL_OK_Q_DARBE = 5402;        // Kıyım Darbesi: yarılan yer, toz (ışın)
	public static final int STIL_OK_ISABET = 5403;         // kemik/toz darbesi (patlama)
	public static final int STIL_OK_OCAK = 5404;           // Ruh Ocağı: gövdede yeşil ruh alevi (varlık)
	public static final int STIL_OK_OCAK_PATLAMA = 5405;   // Ruh Ocağı patlaması: yeşil halka (patlama)
	public static final int STIL_OK_KUKREME = 5406;        // Gözdağı Kükremesi: kırmızı ses dalgası (mermi)
	public static final int STIL_OK_HUCUM = 5407;          // Durdurulamaz Saldırı: önde kırmızı hız konisi (varlık)
	public static final int STIL_OK_YERE_VURUS = 5408;     // hücum sonu yere vuruş: çatlak + toz halkası (patlama)
	public static final int STIL_OK_ZOMBI = 5409;          // Ölümde Şan: gövdede yeşil-kırmızı ölü alevi (varlık)

	private static final int KIYIM = 0, OCAK = 1, KUKREME = 2, SALDIRI = 3;
	/** 3B model özel klipleri ({@code ModelAnimasyon.OZEL + n}; istemcide OlumsuzKomutanModeli): yüklü baltayı indirme, hücum
	 *  sonu yere çarpma, hücumda sıçrayış. */
	public static final int ANIM_INDIRME = 0, ANIM_YERE_CARPMA = 1, ANIM_SICRAYIS = 2;
	/** 3B model görünüş bayrağı ({@link com.kuzencraft.sampiyonlar.champion.ModelBayraklari}): pasif dirilişte miğferde,
	 *  omuzlarda ruh alevi, göğüste büyüyen ruh ışığı. */
	public static final int BAYRAK_DIRILIS = 0;
	private static OlumsuzKomutan ornek;

	public OlumsuzKomutan() {
		super("olumsuz_komutan", "Sion");
		ornek = this;
		OlumErteleme.ERTELEYICILER.add(OlumsuzKomutan::ertele);
	}

	static final class Veri {
		// Kıyım Darbesi
		boolean qYukleniyor, qBirak;
		long qBas;
		Vec3 qYon;
		int qGorsel = -1;
		// Ruh Ocağı
		boolean wAktif;
		long wBas;
		int wGorsel = -1;
		// Durdurulamaz Saldırı
		boolean rAktif;
		long rBas;
		Vec3 rYon;
		double rHiz;
		int rGorsel = -1;
		boolean rSicriyor;
		// Gözdağı Kükremesi
		int eKalan = -1;
		Vec3 eYon;
		// Ölümde Şan
		boolean zombi;
		long zombiBas;
		DamageSource olumKaynagi;
		long atilmaHazir, atilmaBas = -1;
		int zombiGorsel = -1;
		// Kalıcı can (Ruh Ocağı pasifi)
		double kaliciCan;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Kıyım Darbesi", "Ruh Ocağı", "Gözdağı Kükremesi", "Durdurulamaz Saldırı"};
	}

	@Override
	public String rol() {
		return "Tank · Öncü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Ölümde Şan",
				"Ölünce 1,5 sn sonra azami canla dirilirsin; canın giderek hızlanan biçimde erir. Bu sürede saldırı hızın 1,75, "
						+ "vuruşların hedefin azami canının %10'unu ekler ve %100 can çalar; yeteneklerin yerine Ölüm Atılışı (%67 hız)."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Baltanı 2 sn'ye kadar yüklersin (yerinde), tekrar basınca indirirsin: önündeki alan 9-15 blok; 30-90 (+%40-80 SG) ile "
						+ "90-350 (+%120-240 SG) arası fiziksel. 1 sn'den uzun yük 0,5-1 sn havaya kaldırır, 1,25-2,25 sn sersemletir. (10-6 sn)",
				"6 sn 60-120 (+%40 YG) (+azami canının %8-16'sı) kalkan. 3 sn sonra tekrar basınca ya da süre bitince kalkan "
						+ "duruyorsa patlar: çevrendekilere 40-140 (+%40 YG) (+azami canlarının %14'ü) büyü. Öldürdüğün her birim kalıcı "
						+ "can verir (+4 / +15). (15-11 sn)",
				"Kükreme dalgası: ilk düşmana 65-205 (+%55 YG) büyü, 2,5 sn %40-60 yavaşlatma ve 4 sn %25 zırh azaltma. Minyona ya "
						+ "da canavara çarparsa onu fırlatırsın; fırlayan yolundakilere aynısını yapar. (12-8 sn)",
				"8 sn durdurulamaz hücum: hızlanırsın, fareyle yön verirsin. Şampiyona ya da duvara çarpınca, süre bitince ya da "
						+ "tekrar basınca yere vurursun: 150-450 ile 450-1350 (+%40-120 bonus SG) fiziksel ve %40-50 yavaşlatma; "
						+ "yakındakiler sana çekilip 0,25-1,75 sn sersemler. Duvara çarparsan sen de sersemlersin. (140-60 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case KIYIM -> Nisan.cizgi(lolBlok(KIYIM, "menzil"), lolBlok(KIYIM, "genislik"));
			case OCAK -> Nisan.cevre(lolBlok(OCAK, "yaricap"));
			case KUKREME -> Nisan.cizgi(lolBlok(KUKREME, "menzil"), lolBlok(KUKREME, "genislik"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case KIYIM -> 10 * 20;
			case OCAK -> 15 * 20;
			case KUKREME -> 12 * 20;
			case SALDIRI -> 140 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		if (v.zombi) return true;
		return switch (slot) {
			case KIYIM -> v.qYukleniyor;
			case OCAK -> v.wAktif;
			case SALDIRI -> v.rAktif;
			default -> false;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). R hücum (wiki Sion: Grounded Disabled); ölüyken basış hız patlaması, atılma değil. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == SALDIRI && !((Veri) durum.veri()).zombi;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (v.zombi) {
			olumAtilisi(oyuncu, durum, v);
			return false;
		}
		return switch (slot) {
			case KIYIM -> kiyim(oyuncu, durum, v);
			case OCAK -> ocak(oyuncu, durum, v);
			case KUKREME -> kukreme(oyuncu, durum, v);
			case SALDIRI -> saldiri(oyuncu, durum, v);
			default -> false;
		};
	}

	private static boolean canavarMi(LivingEntity e) {
		return e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar;
	}

	private static boolean minyonMu(LivingEntity e) {
		return e instanceof com.kuzencraft.sampiyonlar.mac.Minyon;
	}

	private static double ara(double a, double b, double t) {
		return a + (b - a) * Math.max(0, Math.min(1, t));
	}

	// --- 1: Kıyım Darbesi ----------------------------------------------------------------------------------------------------

	private boolean kiyim(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (v.qYukleniyor) {
			v.qBirak = true;
			Kanal.kes(oyuncu);
			return false;
		}
		if (v.rAktif) return false;
		v.qYukleniyor = true;
		v.qBirak = false;
		v.qBas = level.getGameTime();
		v.qYon = Hedefleme.duzBakis(oyuncu);
		int yuk = durum.tick(KIYIM, "yukSure");
		Vec3 bas = oyuncu.position();
		v.qGorsel = GorselEfekt.isin(level, STIL_OK_Q_UYARI, bas, bas.add(v.qYon.scale(durum.blok(KIYIM, "menzil"))),
				durum.blok(KIYIM, "genislik"), yuk + 2);
		Kanal.baslat(oyuncu, yuk, true, null, () -> kiyimIndir(oyuncu, durum, v), () -> {
			if (v.qBirak) kiyimIndir(oyuncu, durum, v);
			else kiyimKesildi(oyuncu, durum, v);
		});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	private void kiyimKesildi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.qYukleniyor = false;
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.dur(oyuncu, KIYIM); // 3B model: yükleme klibi biter
		if (v.qGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.qGorsel, oyuncu.position());
		v.qGorsel = -1;
		int b = durum.tick(KIYIM, "kesilmeBekleme");
		durum.sayaclar[KIYIM] = b;
		durum.maksSayaclar[KIYIM] = b;
	}

	private void kiyimIndir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!v.qYukleniyor) return;
		v.qYukleniyor = false;
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_INDIRME, 0); // 3B model: baltayı indirir
		ServerLevel level = oyuncu.level();
		if (v.qGorsel >= 0) GorselEfekt.bitir(level, v.qGorsel, oyuncu.position());
		v.qGorsel = -1;
		double sn = (level.getGameTime() - v.qBas) / 20.0;
		double t = sn / durum.d(KIYIM, "yukSure");
		double menzil = ara(durum.blok(KIYIM, "menzilEnAz"), durum.blok(KIYIM, "menzil"), t);
		double h = ara(durum.d(KIYIM, "hasarEnAz") + durum.d(KIYIM, "adEnAz") * durum.ad(),
				durum.d(KIYIM, "hasarEnCok") + durum.d(KIYIM, "adEnCok") * durum.ad(), t);
		boolean sersem = sn >= durum.d(KIYIM, "sersemEsik") - 0.001;
		double kt = (sn - durum.d(KIYIM, "sersemEsik")) / Math.max(0.01, durum.d(KIYIM, "yukSure") - durum.d(KIYIM, "sersemEsik"));
		int hava = (int) Math.round(ara(durum.d(KIYIM, "havaEnAz"), durum.d(KIYIM, "havaEnCok"), kt) * 20);
		int ser = (int) Math.round(ara(durum.d(KIYIM, "sersemEnAz"), durum.d(KIYIM, "sersemEnCok"), kt) * 20);
		Vec3 bas = oyuncu.position();
		for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, bas.add(0, 0.9, 0), v.qYon, menzil, durum.blok(KIYIM, "genislik") / 2)) {
			if (e instanceof Yapi) continue;
			double c = minyonMu(e) ? durum.d(KIYIM, "minyonCarpani") : canavarMi(e) ? durum.d(KIYIM, "canavarCarpani") : 1;
			Hasar.yetenek(oyuncu, e, h * c, Hasar.Tur.FIZIKSEL);
			if (sersem) {
				KitleKontrol.havayaKaldir(e, hava, 0.8);
				KitleKontrol.sersemlet(e, ser);
			}
			GorselEfekt.patlama(level, STIL_OK_ISABET, e.position().add(0, 0.5, 0), 1.4, 10);
		}
		sonKiyim = new double[] {sn, h, sersem ? ser : 0, hava};
		GorselEfekt.isin(level, STIL_OK_Q_DARBE, bas, bas.add(v.qYon.scale(menzil)), durum.blok(KIYIM, "genislik"), 14);
		KitleKontrol.kendiYavaslat(oyuncu, 5, 0.5);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.5F, 0.5F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.2F);
	}

	// --- 2: Ruh Ocağı --------------------------------------------------------------------------------------------------------

	private boolean ocak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (v.wAktif) {
			if (simdi - v.wBas < durum.tick(OCAK, "tekrar")) return false;
			ocakPatlat(oyuncu, durum, v);
			return false;
		}
		double k = durum.d(OCAK, "kalkan") + durum.d(OCAK, "apOrani") * durum.ap() + durum.d(OCAK, "canOrani") * oyuncu.getMaxHealth();
		int sure = durum.tick(OCAK, "sure");
		Destek.kalkan(oyuncu, (float) k, sure, "ok_w");
		v.wAktif = true;
		v.wBas = simdi;
		v.wGorsel = GorselEfekt.varlik(level, STIL_OK_OCAK, oyuncu, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 2.0F, 0.6F);
		return true;
	}

	private void ocakPatlat(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		v.wAktif = false;
		if (v.wGorsel >= 0) GorselEfekt.bitir(level, v.wGorsel, oyuncu.position());
		v.wGorsel = -1;
		if (Destek.kalkanKalan(oyuncu, "ok_w") <= 0.01F) return;
		double taban = durum.d(OCAK, "hasar") + durum.d(OCAK, "patlamaApOrani") * durum.ap();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), durum.blok(OCAK, "yaricap"), 3)) {
			double yuzde = durum.d(OCAK, "hedefCanOrani") * Hasar.lolCan(e);
			double h = taban + yuzde;
			if (!Katilim.sampiyonMu(e)) h = Math.min(h, durum.d(OCAK, "canavarSiniri"));
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
		}
		GorselEfekt.patlama(level, STIL_OK_OCAK_PATLAMA, oyuncu.position().add(0, 1, 0), durum.blok(OCAK, "yaricap"), 14);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 0.7F);
	}

	private void kaliciCanEkle(ServerPlayer oyuncu, PlayerState durum, Veri v, double miktar) {
		if (durum.statlar == null || miktar <= 0) return;
		v.kaliciCan += miktar;
		durum.statlar.kaliciAyarla("can", "ok_w_kalici", v.kaliciCan);
		oyuncu.setHealth((float) Math.min(oyuncu.getMaxHealth(), oyuncu.getHealth() + miktar));
	}

	@Override
	public void oldu(net.minecraft.world.entity.LivingEntity olen, DamageSource kaynak) {
		if (!(kaynak.getEntity() instanceof ServerPlayer p) || Katilim.sampiyonMu(olen) || olen instanceof Yapi) return;
		PlayerState d = AbilityManager.durumVarsa(p, this);
		if (d == null || d.statlar == null || d.statlar.derece[OCAK] == 0) return;
		boolean buyuk = olen instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar;
		kaliciCanEkle(p, d, d.veri(), buyuk ? d.d(OCAK, "buyukCan") : d.d(OCAK, "kucukCan"));
	}

	@Override
	public void katilim(ServerPlayer oyuncu, PlayerState durum, LivingEntity olen, int tickOnce) {
		if (durum.statlar == null || durum.statlar.derece[OCAK] == 0 || !Katilim.sampiyonMu(olen)) return;
		kaliciCanEkle(oyuncu, durum, durum.veri(), durum.d(OCAK, "buyukCan"));
	}

	// --- 3: Gözdağı Kükremesi ------------------------------------------------------------------------------------------------

	private boolean kukreme(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.eKalan >= 0) return false;
		v.eYon = oyuncu.getLookAngle();
		v.eKalan = Math.max(0, durum.tick(KUKREME, "gecikme"));
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.5F, 0.8F);
		return true;
	}

	private void kukremeAt(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 yon = v.eYon;
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.4, 0).add(yon.scale(0.6));
		double h = durum.d(KUKREME, "hasar") + durum.d(KUKREME, "apOrani") * durum.ap();
		Mermi.firlat(new Mermi(oyuncu, bas, yon, durum.blok(KUKREME, "hiz") / 20, durum.blok(KUKREME, "menzil"))
				.genislik(durum.blok(KUKREME, "genislik") / 2)
				.maksIsabet(1)
				.gorsel(STIL_OK_KUKREME, 1.0F)
				.isabet((e, m) -> {
					kukremeEtki(oyuncu, durum, e, h);
					GorselEfekt.patlama(level, STIL_OK_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.2, 8);
					// Minyon / epik olmayan canavar: sersemler ve 1350'ye kadar fırlar; yolundakilere çarpar
					if (minyonMu(e) || e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari) {
						double gidilen = Math.hypot(e.getX() - oyuncu.getX(), e.getZ() - oyuncu.getZ());
						double kalan = Math.max(1.0, durum.blok(KUKREME, "itmeMenzil") - gidilen);
						KitleKontrol.sersemlet(e, durum.tick(KUKREME, "itmeSersem"));
						Itme.it(oyuncu, e, yon, kalan, durum.blok(KUKREME, "hiz") / 20, durum.blok(KUKREME, "carpismaYaricap"),
								(diger, konum) -> {
									kukremeEtki(oyuncu, durum, diger, h);
									GorselEfekt.patlama(level, STIL_OK_ISABET, diger.position().add(0, diger.getBbHeight() * 0.6, 0), 1.2, 8);
								}, null);
					}
				}));
	}

	private void kukremeEtki(ServerPlayer oyuncu, PlayerState durum, LivingEntity e, double h) {
		if (e instanceof Yapi) return;
		Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
		KitleKontrol.yavaslat(e, durum.tick(KUKREME, "yavasSure"), durum.d(KUKREME, "yavas"));
		Statlar hs = Hasar.statlar(e);
		if (hs != null) hs.geciciEkle("zirhAzaltma", "ok_e", durum.d(KUKREME, "zirhAzaltma"), durum.tick(KUKREME, "zirhSure"), oyuncu.level().getGameTime());
	}

	// --- 4: Durdurulamaz Saldırı ---------------------------------------------------------------------------------------------

	private boolean saldiri(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (v.rAktif) {
			if (!v.rSicriyor) sicra(oyuncu, durum, v);
			return false;
		}
		if (v.qYukleniyor) Kanal.kes(oyuncu);
		v.rAktif = true;
		v.rSicriyor = false;
		v.rBas = level.getGameTime();
		v.rYon = Hedefleme.duzBakis(oyuncu);
		v.rHiz = durum.statlar != null ? durum.statlar.hareketHizi() : 345;
		int sure = durum.tick(SALDIRI, "sure");
		Durdurulamaz.ver(oyuncu, sure + 10);
		v.rGorsel = GorselEfekt.varlik(level, STIL_OK_HUCUM, oyuncu, 1, sure + 10);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 2.0F, 0.5F);
		return true;
	}

	private void sicra(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.rSicriyor = true;
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_SICRAYIS, 0); // 3B model: baltayı kaldırıp sıçrar
		Vec3 varis = oyuncu.position().add(v.rYon.scale(durum.blok(SALDIRI, "sicrama")));
		int sure = Math.max(2, durum.tick(SALDIRI, "sicramaSure"));
		double hiz = durum.blok(SALDIRI, "sicrama") / sure;
		Hareket.atil(oyuncu, varis, hiz, sure + 6, x -> yereVur(oyuncu, durum, v, false), null);
	}

	private void hucumTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long gecen = level.getGameTime() - v.rBas;
		if (v.rSicriyor) {
			if (!Hareket.atiliyorMu(oyuncu)) yereVur(oyuncu, durum, v, false);
			return;
		}
		// Sarsılmaz Duruş gibi atılma kesiciler hücumu da durdurur (yere vuramadan)
		if (AtilmaEngeli.durdurulsunMu(oyuncu)) {
			hucumBitir(oyuncu, v);
			return;
		}
		if (gecen >= durum.tick(SALDIRI, "sure")) {
			yereVur(oyuncu, durum, v, false);
			return;
		}
		// Hızlanma: her 0,1 sn +40, 950'ye kadar
		v.rHiz = Math.min(durum.d(SALDIRI, "hizEnCok"), v.rHiz + durum.d(SALDIRI, "hizArtis") / 2);
		// Yön: bakışa doğru, saniyede en çok "donus" derece
		Vec3 hedefYon = Hedefleme.duzBakis(oyuncu);
		double aci = Math.atan2(v.rYon.z, v.rYon.x), hedefAci = Math.atan2(hedefYon.z, hedefYon.x);
		double fark = Math.IEEEremainder(hedefAci - aci, Math.PI * 2);
		double azami = Math.toRadians(durum.d(SALDIRI, "donus")) / 20;
		aci += Math.max(-azami, Math.min(azami, fark));
		v.rYon = new Vec3(Math.cos(aci), 0, Math.sin(aci));
		double adim = LolVeri.blok(v.rHiz) / 20;
		Hareket.hizVer(oyuncu, new Vec3(v.rYon.x * adim, Math.min(oyuncu.getDeltaMovement().y, 0) - 0.02, v.rYon.z * adim));
		oyuncu.resetFallDistance();
		// Düşman şampiyona çarptı mı?
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position().add(v.rYon.scale(0.6)), oyuncu.getBbWidth() / 2 + 0.7, 2)) {
			if (Katilim.sampiyonMu(e)) {
				yereVur(oyuncu, durum, v, false);
				return;
			}
		}
		// Duvar: gidiş yönünde göz hizasında ya da ayak hizasının bir üstünde katı blok
		if (gecen > 3) {
			Vec3 on = oyuncu.position().add(v.rYon.scale(oyuncu.getBbWidth() / 2 + 0.35));
			if (oyuncu.horizontalCollision || Hedefleme.kati(level, on.add(0, 1.2, 0)) || Hedefleme.kati(level, on.add(0, 0.6, 0)) && Hedefleme.kati(level, on.add(0, 1.6, 0))) {
				yereVur(oyuncu, durum, v, true);
			}
		}
	}

	private void yereVur(ServerPlayer oyuncu, PlayerState durum, Veri v, boolean duvar) {
		if (!v.rAktif) return;
		ServerLevel level = oyuncu.level();
		double sn = (level.getGameTime() - v.rBas) / 20.0;
		hucumBitir(oyuncu, v);
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_YERE_CARPMA, 0); // 3B model: baltayı yere çarpar
		double t = sn / durum.d(SALDIRI, "tamYuk");
		double h = ara(durum.d(SALDIRI, "hasarEnAz") + durum.d(SALDIRI, "bonusAdEnAz") * durum.bonusAd(),
				durum.d(SALDIRI, "hasarEnCok") + durum.d(SALDIRI, "bonusAdEnCok") * durum.bonusAd(), t);
		int ser = (int) Math.round(ara(durum.d(SALDIRI, "sersemEnAz"), durum.d(SALDIRI, "sersemEnCok"), t) * 20);
		double ic = durum.blok(SALDIRI, "icYaricap");
		Vec3 merkez = oyuncu.position();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, merkez, durum.blok(SALDIRI, "yaricap"), 3)) {
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
			KitleKontrol.yavaslat(e, durum.tick(SALDIRI, "yavasSure"), durum.d(SALDIRI, "yavas"));
			if (Math.hypot(e.getX() - merkez.x, e.getZ() - merkez.z) <= ic + e.getBbWidth() / 2) {
				KitleKontrol.sersemlet(e, ser);
				Vec3 fark = e.position().subtract(merkez);
				if (fark.horizontalDistance() > 1.2) {
					Hareket.surukle(e, merkez.add(new Vec3(fark.x, 0, fark.z).normalize().scale(1.0)), Math.max(0.3, fark.horizontalDistance() / 10), 10, null, null);
				}
			}
		}
		sonYereVurus = new double[] {sn, h, ser};
		if (duvar) KitleKontrol.sersemlet(oyuncu, durum.tick(SALDIRI, "duvarSersem"));
		GorselEfekt.patlama(level, STIL_OK_YERE_VURUS, merkez.add(0, 0.1, 0), durum.blok(SALDIRI, "yaricap"), 16);
		level.playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0F, 0.6F);
		level.playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.5F, 0.5F);
	}

	private void hucumBitir(ServerPlayer oyuncu, Veri v) {
		v.rAktif = false;
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.dur(oyuncu, SALDIRI); // 3B model: hücum klibi (sürüyorsa) biter
		v.rSicriyor = false;
		Durdurulamaz.kaldir(oyuncu);
		if (v.rGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.rGorsel, oyuncu.position());
		v.rGorsel = -1;
		Hareket.hizVer(oyuncu, new Vec3(0, Math.min(oyuncu.getDeltaMovement().y, 0), 0));
	}

	// --- Pasif: Ölümde Şan ---------------------------------------------------------------------------------------------------

	private static boolean ertele(LivingEntity e, DamageSource kaynak) {
		if (ornek == null || !(e instanceof ServerPlayer p) || p.isSpectator()) return false;
		PlayerState d = AbilityManager.durumVarsa(p, ornek);
		if (d == null || d.statlar == null) return false;
		Veri v = d.veri();
		if (v.zombi) {
			ornek.zombiBitir(p, d, v); // zombiyken ölüm: gerçek ölüm
			return false;
		}
		ornek.zombiBasla(p, d, v, kaynak);
		return true;
	}

	private void zombiBasla(ServerPlayer p, PlayerState d, Veri v, DamageSource kaynak) {
		ServerLevel level = p.level();
		var ps = d.statlar.veri.pasif;
		// Süren yetenekler biter
		if (Kanal.aktif(p)) {
			v.qBirak = false;
			Kanal.kes(p);
		}
		if (v.rAktif) hucumBitir(p, v);
		if (v.wAktif) {
			v.wAktif = false;
			if (v.wGorsel >= 0) GorselEfekt.bitir(level, v.wGorsel, p.position());
			v.wGorsel = -1;
		}
		v.eKalan = -1;
		v.zombi = true;
		com.kuzencraft.sampiyonlar.champion.ModelBayraklari.ayarla(p, BAYRAK_DIRILIS, true);
		v.zombiBas = level.getGameTime();
		v.olumKaynagi = kaynak;
		v.atilmaHazir = 0;
		v.atilmaBas = -1;
		int durgun = (int) Math.round(ps.d("durgunluk") * 20);
		p.setHealth(p.getMaxHealth());
		KitleKontrol.arindir(p);
		KitleKontrol.durgunlastir(p, durgun);
		Dokunulmazlik.ver(p, durgun);
		int azami = (int) Math.round(ps.d("enCokSure") * 20) + durgun;
		long simdi = level.getGameTime();
		d.statlar.geciciEkle("canCalma", "ok_zombi_cc", ps.d("canCalma"), azami, simdi);
		v.zombiGorsel = GorselEfekt.varlik(level, STIL_OK_ZOMBI, p, 1, azami);
		p.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.ok_olumde_san"));
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS, 1.5F, 0.6F);
	}

	private void zombiBitir(ServerPlayer p, PlayerState d, Veri v) {
		v.zombi = false;
		com.kuzencraft.sampiyonlar.champion.ModelBayraklari.ayarla(p, BAYRAK_DIRILIS, false);
		v.atilmaBas = -1;
		if (d.statlar != null) {
			d.statlar.geciciKaldir("ok_zombi_cc");
			d.statlar.geciciKaldir("ok_zombi_sh");
			d.statlar.geciciKaldir("ok_olum_atilma");
		}
		if (v.zombiGorsel >= 0) GorselEfekt.bitir(p.level(), v.zombiGorsel, p.position());
		v.zombiGorsel = -1;
	}

	private void zombiTick(ServerPlayer p, PlayerState d, Veri v) {
		ServerLevel level = p.level();
		var ps = d.statlar.veri.pasif;
		long simdi = level.getGameTime();
		int durgun = (int) Math.round(ps.d("durgunluk") * 20);
		long gecen = simdi - v.zombiBas;
		if (p.isSpectator() || !p.isAlive()) {
			zombiBitir(p, d, v);
			return;
		}
		// Saldırı hızı sabit 1,75: gereken bonus hesaplanır
		d.statlar.geciciKaldir("ok_zombi_sh");
		double oran = d.statlar.veri.sayi("saldiriHiziOrani");
		double simdiSh = d.statlar.saldiriHizi();
		d.statlar.geciciEkle("saldiriHizi", "ok_zombi_sh", (ps.d("saldiriHizi") - simdiSh) / Math.max(0.01, oran), 2, simdi);
		// Ölüm Atılışı: hız 2,376 sn'de azalır
		if (v.atilmaBas >= 0) {
			double a = (simdi - v.atilmaBas) / (ps.d("atilmaSure") * 20);
			if (a >= 1) {
				v.atilmaBas = -1;
				d.statlar.geciciKaldir("ok_olum_atilma");
			} else {
				d.statlar.geciciEkle("hareket", "ok_olum_atilma", ps.d("atilmaHiz") * (1 - a), 2, simdi);
			}
		}
		if (gecen < durgun) return;
		// Can erimesi: her 0,264 sn'de taban × (1 + 0,7 × adım)
		double aralik = ps.d("aralik") * 20;
		double adim = Math.floor((gecen - durgun) / aralik);
		var az = ps.dizi("azalma");
		double taban = LolVeri.seviyeArasi(az.get(0).getAsDouble(), az.get(1).getAsDouble(), d.statlar.seviye);
		double kayip = taban * (1 + ps.d("azalmaArtis") * adim) / aralik;
		float yeni = (float) (p.getHealth() - Hasar.olcekle(p, kayip));
		if (yeni <= 0.01F || gecen >= ps.d("enCokSure") * 20 + durgun) {
			DamageSource k = v.olumKaynagi != null ? v.olumKaynagi : p.damageSources().generic();
			zombiBitir(p, d, v);
			OlumErteleme.gercektenOldur(p, k);
			return;
		}
		p.setHealth(yeni);
	}

	private void olumAtilisi(ServerPlayer p, PlayerState d, Veri v) {
		if (d.statlar == null) return;
		long simdi = p.level().getGameTime();
		var ps = d.statlar.veri.pasif;
		if (simdi < v.atilmaHazir || simdi - v.zombiBas < ps.d("durgunluk") * 20) return;
		v.atilmaHazir = simdi + Math.round(ps.d("atilmaBekleme") * 20);
		v.atilmaBas = simdi;
		d.statlar.geciciEkle("hareket", "ok_olum_atilma", ps.d("atilmaHiz"), 2, simdi);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RAVAGER_STEP, SoundSource.PLAYERS, 1.5F, 0.6F);
	}

	@Override
	public double saldiriCarpani(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return v.zombi && hedef instanceof Yapi && durum.statlar != null ? durum.statlar.veri.pasif.d("yapiCarpani") : 1;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (!v.zombi || durum.statlar == null || hedef instanceof Yapi) return;
		var ps = durum.statlar.veri.pasif;
		double h = ps.d("canOrani") * Hasar.lolCan(hedef);
		if (!Katilim.sampiyonMu(hedef)) h = Math.min(h, ps.d("canavarSiniri"));
		Hasar.procHasar(oyuncu, hedef, h, Hasar.Tur.FIZIKSEL);
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		if (v.zombi) {
			zombiTick(oyuncu, durum, v);
			return;
		}
		if (v.qYukleniyor && !Kanal.aktif(oyuncu)) kiyimKesildi(oyuncu, durum, v);
		if (v.wAktif && level.getGameTime() - v.wBas >= durum.tick(OCAK, "sure")) ocakPatlat(oyuncu, durum, v);
		if (v.eKalan >= 0 && v.eKalan-- == 0) kukremeAt(oyuncu, durum, v);
		if (v.rAktif) hucumTick(oyuncu, durum, v);
		if (durum.statlar.derece[OCAK] > 0) durum.statlar.kaliciAyarla("can", "ok_w_kalici", v.kaliciCan);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		if (Kanal.aktif(oyuncu)) Kanal.kes(oyuncu);
		if (v.rAktif) hucumBitir(oyuncu, v);
		if (v.zombi) zombiBitir(oyuncu, durum, v);
		if (v.wGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.wGorsel, oyuncu.position());
		v.wAktif = false;
		v.eKalan = -1;
		if (durum.statlar != null) durum.statlar.kaliciAyarla("can", "ok_w_kalici", 0);
	}

	/**
	 * Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). Yalnız gerçek ölümde çağrılır: Ölümde Şan
	 * başlarken ({@link #zombiBasla}) süren yetenekler zaten biter; burası ertelenmeden gelen ölümler için emniyettir.
	 */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		if (v.zombi) zombiBitir(oyuncu, durum, v);
		if (v.rAktif) hucumBitir(oyuncu, v);
		v.qYukleniyor = false;
		v.qBirak = false;
		if (v.qGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.qGorsel, oyuncu.position());
		v.qGorsel = -1;
		v.wAktif = false;
		if (v.wGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.wGorsel, oyuncu.position());
		v.wGorsel = -1;
		v.eKalan = -1;
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return (int) Math.round(v.kaliciCan);
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return yuk > 0 ? "♥ +" + yuk : null;
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	private static double[] sonKiyim = new double[4];
	private static double[] sonYereVurus = new double[3];

	/** {yük sn, hasar, sersem tick, hava tick} */
	public static double[] sonKiyim() {
		return sonKiyim;
	}

	/** {yük sn, hasar, sersem tick} */
	public static double[] sonYereVurus() {
		return sonYereVurus;
	}

	public static boolean zombiMi(PlayerState durum) {
		Veri v = durum.veri();
		return v.zombi;
	}

	public static boolean hucumda(PlayerState durum) {
		Veri v = durum.veri();
		return v.rAktif;
	}

	public static double kaliciCan(PlayerState durum) {
		Veri v = durum.veri();
		return v.kaliciCan;
	}

	/** Pasif yuvasının beklemesi (Ar-Ge 23 A17): {kalan, toplam} tick. */
	@Override
	public int[] pasifBeklemesi(ServerPlayer oyuncu, PlayerState durum) {
		// Ölüm Atılışı: yalnız ölümden sonraki (zombi) hâlde
		if (!(durum.veri instanceof Veri v) || !v.zombi) return PASIF_BEKLEMESIZ;
		var ps = LolVeri.get(id()).pasif;
		return kalanBekleme(v.atilmaHazir, oyuncu.level().getGameTime(), Math.round(ps.d("atilmaBekleme") * 20));
	}
}
