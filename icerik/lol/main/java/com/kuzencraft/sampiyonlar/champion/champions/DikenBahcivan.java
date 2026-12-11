package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GeciciOznitelik;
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
import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Diken Bahçıvan (Zyra esinli): yere tohum saçan, yetenekleriyle tohumları saldıran bitkilere çeviren bahçıvan büyücü.
 * <ul>
 *   <li>Pasif – Diken Bahçesi: aralıklarla yakına tohum düşer (30 sn); üstüne basan rakip şampiyon ezer.</li>
 *   <li>1 – Diken Patlaması: nişan noktasında bakışa dik bir şerit dikenler; değdiği tohum Diken Tükürücü olur.</li>
 *   <li>2 – Filiz Atışı: şarjlı tohum (2); basan rakip açığa çıkar.</li>
 *   <li>3 – Sarmaşık Kökleri: delen sarmaşık köklendirir; değdiği tohum Kırbaç Sarmaşığı olur.</li>
 *   <li>4 – Boğan Çalılık: alana hasar, 2 sn sonra havaya kaldırma; alandaki bitkiler öfkelenir.</li>
 * </ul>
 * Bitkiler ortak {@link YerlesikBirim}'dir (vuruş canlı, 8 sn, en çok 8). Sayılar {@code lol_degerleri.json → diken_bahcivan}.
 */
@KayitSirasi(58)
@StilAraligi(19100)
public class DikenBahcivan extends Champion {
	public static final int STIL_DB_TOHUM = 19101;      // tohum: yerde küçük yeşil filiz (yer, r = 0,4)
	public static final int STIL_DB_DIKEN = 19102;      // Diken Patlaması: yerden fırlayan dikenler (ışın: a-b şerit)
	public static final int STIL_DB_UYARI = 19103;      // Diken Patlaması uyarısı: yerde yeşil şerit (ışın, ince)
	public static final int STIL_DB_SARMASIK = 19104;   // Sarmaşık Kökleri: yerde ilerleyen sarmaşık (mermi)
	public static final int STIL_DB_KOK = 19105;        // köklenen hedefe dolanan sarmaşık (varlık)
	public static final int STIL_DB_CALILIK = 19106;    // Boğan Çalılık: genişleyen dikenli çalılık (yer, r = yarıçap)
	public static final int STIL_DB_FIRLATMA = 19107;   // Boğan Çalılık havaya kaldırma: fışkıran sarmaşıklar (patlama)
	public static final int STIL_DB_TUKURUK = 19108;    // Diken Tükürücü atışı: küçük yeşil diken (mermi)
	public static final int STIL_DB_KIRBAC = 19109;     // Kırbaç Sarmaşığı vuruşu: kırbaç şaklaması (patlama, küçük)
	public static final int STIL_DB_OFKE = 19110;       // öfkeli bitki: çevrede kırmızı dikenler (varlık)
	public static final int STIL_DB_FILIZ = 19111;      // tohumdan bitki çıkışı: toprak + yaprak (patlama)

	public static final String TUKURUCU = "diken_bahcivan_tukuren", SARMASIK = "diken_bahcivan_sarmasik", GRUP = "diken_bahcivan_bitki";
	private static final int DIKEN = 0, FILIZ = 1, KOK = 2, CALILIK = 3;

	public DikenBahcivan() {
		super("diken_bahcivan", "Zyra");
	}

	@Override
	public com.kuzencraft.sampiyonlar.mac.BotKurali botKurali() {
		return new DikenBahcivanBotu();
	}

	static final class Tohum {
		final Vec3 p;
		final long dogum, bitis, basma;
		final boolean filiz;
		final int gorsel;

		Tohum(Vec3 p, long dogum, long bitis, long basma, boolean filiz, int gorsel) {
			this.p = p;
			this.dogum = dogum;
			this.bitis = bitis;
			this.basma = basma;
			this.filiz = filiz;
			this.gorsel = gorsel;
		}
	}

	/** Bitki birimi başı durum ({@link YerlesikBirim#veri}). */
	static final class Bitki {
		boolean ofkeli;
	}

	static final class Veri {
		final List<Tohum> tohumlar = new ArrayList<>();
		long sonrakiBahce = -1;
		int sarj = -1, sarjSayac;
		/** Hedef kimliği → {son bitki vuruşu tick'i, vuran bitki kimliği} (ikinci bitki %50). */
		final Map<Integer, long[]> sonVurus = new HashMap<>();
		Vec3 ofkeMerkez;
		double ofkeYaricap;
		long ofkeBitis;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Ölümcül Sarmaşık", "Aşırı Büyüme", "Kapan Kökler", "Boğardikenler"};
	}

	@Override
	public String rol() {
		return "Büyücü · Alan Kontrolü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Diken Bahçesi",
				"13,6-8,51 sn'de bir (seviyeye göre) yakınına 30 sn süren bir tohum düşer (en çok 8). Yeteneklerin değdiği tohum 8 sn "
						+ "savaşan bir bitki olur: 15-82 (+%20 YG) büyü vurur, aynı hedefe ikinci bitki yarı hasar verir. Bitkinin canı "
						+ "vuruşla ölçülür (yakın vuruş tek, uzak vuruş iki, yetenek üç vuruşta). 1 sn sonra üstüne basan rakip şampiyon tohumu ezer."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Nişan noktasında bakışına dik bir şeritte 0,625 sn sonra dikenler fırlar: 60-220 (+%65 YG) büyü. Değdiği tohum Diken "
						+ "Tükürücü olur (575 menzil). (7-5 sn)",
				"Nişan noktasına 60 sn süren bir tohum atarsın (2 şarj, 16-10 sn'de bir dolar). 1,5 sn sonra üstüne basan rakip tohumu "
						+ "ezer ve 2 sn açığa çıkar. (şarjlı)",
				"Önüne delip geçen sarmaşık salarsın: 60-200 (+%60 YG) büyü ve 1-2 sn kök. Değdiği tohum Kırbaç Sarmaşığı olur "
						+ "(400 menzil, vuruşu 2 sn %30 yavaşlatır). (11 sn)",
				"Nişan noktasında dikenli çalılık büyür: 200-400 (+%70 YG) büyü, 2 sn sonra içindekiler 1 sn havaya kalkar. Alandaki "
						+ "bitkiler öfkelenir: can +%50, süreleri tazelenir, her saldırıda iki atış (%75). (110-90 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case DIKEN -> Nisan.alan(lolBlok(DIKEN, "menzil"), lolBlok(DIKEN, "uzunluk") / 2);
			case FILIZ -> Nisan.alan(lolBlok(FILIZ, "menzil"), 0.6);
			case KOK -> Nisan.cizgi(lolBlok(KOK, "menzil"), lolBlok(KOK, "genislik"));
			case CALILIK -> Nisan.alan(lolBlok(CALILIK, "menzil"), lolBlok(CALILIK, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case DIKEN -> 7 * 20;
			case FILIZ -> 5;
			case KOK -> 11 * 20;
			case CALILIK -> 110 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case DIKEN -> diken(oyuncu, durum, v);
			case FILIZ -> filiz(oyuncu, durum, v);
			case KOK -> kok(oyuncu, durum, v);
			case CALILIK -> calilik(oyuncu, durum, v);
			default -> false;
		};
	}

	private static Vec3 nokta(ServerPlayer oyuncu, double menzil) {
		Vec3 p = Hedefleme.yereNisan(oyuncu, menzil);
		if (p != null) return p;
		Vec3 b = Hedefleme.duzBakis(oyuncu);
		return Hedefleme.zemineOturt(oyuncu.level(), oyuncu.position().add(b.scale(menzil)), 4);
	}

	// --- 1: Diken Patlaması ---------------------------------------------------------------------------------------------------

	private boolean diken(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 p = nokta(oyuncu, durum.blok(DIKEN, "menzil"));
		Vec3 b = Hedefleme.duzBakis(oyuncu);
		Vec3 dik = new Vec3(-b.z, 0, b.x);
		double yariUz = durum.blok(DIKEN, "uzunluk") / 2, yariGen = durum.blok(DIKEN, "genislik") / 2;
		int gecikme = Math.max(1, (int) Math.round(durum.d(DIKEN, "patlamaGecikme") * 20));
		Vec3 a = p.add(dik.scale(yariUz)), son = p.subtract(dik.scale(yariUz));
		GorselEfekt.isin(level, STIL_DB_UYARI, a.add(0, 0.05, 0), son.add(0, 0.05, 0), yariGen * 2, gecikme);
		double hasar = durum.d(DIKEN, "hasar") + durum.ap() * durum.d(DIKEN, "apOrani");
		Zamanlayici.sonra(oyuncu, gecikme, () -> {
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, p, yariUz + 1, 3)) {
				if (e instanceof Yapi || !seritte(e.position(), p, dik, b, yariUz + e.getBbWidth() / 2, yariGen + e.getBbWidth() / 2)) continue;
				Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			}
			for (Tohum t : new ArrayList<>(v.tohumlar)) {
				if (seritte(t.p, p, dik, b, yariUz + 0.3, yariGen + 0.3)) buyut(oyuncu, durum, v, t, true);
			}
			GorselEfekt.isin(level, STIL_DB_DIKEN, a, son, yariGen * 2, 12);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.SWEET_BERRY_BUSH_BREAK, SoundSource.PLAYERS, 1.2F, 0.8F);
		});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BIG_DRIPLEAF_TILT_DOWN, SoundSource.PLAYERS, 0.8F, 1.2F);
		return true;
	}

	/** {@code q} noktası, merkezi {@code m}, uzun ekseni {@code dik} olan dikdörtgende mi (yatay). */
	private static boolean seritte(Vec3 q, Vec3 m, Vec3 dik, Vec3 ileri, double yariUz, double yariGen) {
		double dx = q.x - m.x, dz = q.z - m.z;
		return Math.abs(dx * dik.x + dz * dik.z) <= yariUz && Math.abs(dx * ileri.x + dz * ileri.z) <= yariGen && Math.abs(q.y - m.y) < 3;
	}

	// --- 2: Filiz Atışı --------------------------------------------------------------------------------------------------------

	private static int maksSarj(PlayerState durum) {
		return (int) Math.round(durum.d(FILIZ, "sarj"));
	}

	private boolean filiz(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.sarj < 0) v.sarj = maksSarj(durum);
		if (v.sarj <= 0) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.diken_bahcivan.tohum_yok", String.format("%.1f", v.sarjSayac / 20.0)));
			return false;
		}
		Vec3 p = nokta(oyuncu, durum.blok(FILIZ, "menzil"));
		tohumKoy(oyuncu, durum, v, p, true);
		if (v.sarj == maksSarj(durum)) v.sarjSayac = durum.tick(FILIZ, "sarjYenileme");
		v.sarj--;
		oyuncu.level().playSound(null, p.x, p.y, p.z, SoundEvents.CROP_PLANTED, SoundSource.PLAYERS, 1.0F, 1.0F);
		return true;
	}

	private void tohumKoy(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 p, boolean filiz) {
		ServerLevel level = oyuncu.level();
		var pasif = durum.statlar.veri.pasif;
		int enCok = (int) pasif.d("enCokTohum");
		// Sınırda: önce bahçe tohumu, yoksa en eski tohum gider (Filiz Atışı'nın tohumları korunur)
		while (v.tohumlar.size() >= enCok) {
			Tohum sil = v.tohumlar.stream().filter(t -> !t.filiz).findFirst().orElse(filiz ? v.tohumlar.getFirst() : null);
			if (sil == null) return;
			tohumSil(level, v, sil);
		}
		long simdi = level.getGameTime();
		int omur = filiz ? durum.tick(FILIZ, "tohumOmur") : (int) Math.round(pasif.d("tohumOmur") * 20);
		long basma = simdi + (filiz ? durum.tick(FILIZ, "basmaGecikme") : Math.round(pasif.d("basmaGecikme") * 20));
		int g = GorselEfekt.yer(level, STIL_DB_TOHUM, p, 0.4, omur);
		v.tohumlar.add(new Tohum(p, simdi, simdi + omur, basma, filiz, g));
		String takim = Takimlar.takimi(oyuncu);
		if (takim != null) EkGorus.alan(takim, p, LolVeri.blok(250), Mac.oyunSuresi() + 20, false); // kısa görüş
	}

	private static void tohumSil(ServerLevel level, Veri v, Tohum t) {
		v.tohumlar.remove(t);
		GorselEfekt.bitir(level, t.gorsel, t.p);
	}

	// --- 3: Sarmaşık Kökleri ------------------------------------------------------------------------------------------------------

	private boolean kok(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 b = Hedefleme.duzBakis(oyuncu);
		Vec3 bas = oyuncu.position().add(0, 0.4, 0).add(b.scale(0.5));
		double hasar = durum.d(KOK, "hasar") + durum.ap() * durum.d(KOK, "apOrani");
		double yariGen = durum.blok(KOK, "genislik") / 2;
		int kok = durum.tick(KOK, "kok");
		Mermi.firlat(new Mermi(oyuncu, bas, b, durum.blok(KOK, "hiz") / 20, durum.blok(KOK, "menzil"))
				.genislik(yariGen * 2)
				.maksIsabet(100)
				.filtre(e -> !(e instanceof Yapi))
				.gorsel(STIL_DB_SARMASIK, 0.8F)
				.iz(p -> {
					for (Tohum t : new ArrayList<>(v.tohumlar)) {
						double dx = t.p.x - p.x, dz = t.p.z - p.z;
						if (dx * dx + dz * dz <= (yariGen + 0.5) * (yariGen + 0.5) && Math.abs(t.p.y - p.y) < 2.5) buyut(oyuncu, durum, v, t, false);
					}
				})
				.isabet((e, m) -> {
					Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
					if (e.isAlive()) {
						KitleKontrol.kokle(e, kok);
						GorselEfekt.varlik(level, STIL_DB_KOK, e, 1, kok);
					}
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.2F, 0.7F);
		return true;
	}

	// --- 4: Boğan Çalılık ----------------------------------------------------------------------------------------------------------

	private boolean calilik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 p = nokta(oyuncu, durum.blok(CALILIK, "menzil"));
		double r = durum.blok(CALILIK, "yaricap");
		int gecikme = Math.max(1, durum.tick(CALILIK, "gecikme"));
		int kaldirma = durum.tick(CALILIK, "kaldirmaGecikme");
		double hasar = durum.d(CALILIK, "hasar") + durum.ap() * durum.d(CALILIK, "apOrani");
		Zamanlayici.sonra(oyuncu, gecikme, () -> {
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, p, r, 3)) {
				if (!(e instanceof Yapi)) Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			}
			v.ofkeMerkez = p;
			v.ofkeYaricap = r;
			v.ofkeBitis = level.getGameTime() + kaldirma;
			for (YerlesikBirim b : YerlesikBirim.sahibin(oyuncu, GRUP)) if (b.distanceToSqr(p) <= r * r) ofkelendir(durum, b);
			GorselEfekt.yer(level, STIL_DB_CALILIK, p, r, kaldirma + 10);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.SWEET_BERRY_BUSH_PLACE, SoundSource.PLAYERS, 1.5F, 0.6F);
		});
		Zamanlayici.sonra(oyuncu, gecikme + kaldirma, () -> {
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, p, r, 3)) {
				if (!(e instanceof Yapi)) KitleKontrol.havayaKaldir(e, durum.tick(CALILIK, "kaldirma"), 1.0);
			}
			GorselEfekt.patlama(level, STIL_DB_FIRLATMA, p.add(0, 0.3, 0), r, 14);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.6F, 0.5F);
		});
		return true;
	}

	/** Öfke: can +%50 (şimdiki canın yarısı kadar iyileşir), süre tazelenir, %25 iri, iki atış. */
	private void ofkelendir(PlayerState durum, YerlesikBirim b) {
		if (!(b.veri instanceof Bitki bk) || bk.ofkeli) return;
		bk.ofkeli = true;
		b.canBuyut(1 + durum.d(CALILIK, "ofkeCan"), durum.d(CALILIK, "ofkeIyilesme"));
		b.omurYenile((int) Math.round(durum.statlar.veri.pasif.d("bitkiOmur") * 20));
		b.ofkeGoster(true);
		int sure = durum.tick(CALILIK, "ofkeSure");
		GeciciOznitelik.ekle(b, Attributes.SCALE, com.kuzencraft.sampiyonlar.Sampiyonlar.id("db_ofke"), 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, sure);
		GorselEfekt.varlik((ServerLevel) b.level(), STIL_DB_OFKE, b, 1, sure);
	}

	// --- Bitkiler -----------------------------------------------------------------------------------------------------------------------

	/** Tohum bitkiye döner. @param tukuren true: Diken Tükürücü, false: Kırbaç Sarmaşığı */
	private void buyut(ServerPlayer oyuncu, PlayerState durum, Veri v, Tohum t, boolean tukuren) {
		ServerLevel level = oyuncu.level();
		if (!v.tohumlar.contains(t)) return;
		tohumSil(level, v, t);
		var p = durum.statlar.veri.pasif;
		int seviye = durum.statlar.seviye;
		double hasar = LolVeri.seviyeArasi(p.d("bitkiHasar", 1), p.d("bitkiHasar", 2), seviye) + durum.ap() * p.d("bitkiApOrani");
		double canavarEk = LolVeri.seviyeArasi(p.d("canavarEk", 1), p.d("canavarEk", 2), seviye);
		var tanim = new YerlesikBirim.Tanim(tukuren ? TUKURUCU : SARMASIK)
				.grup(GRUP)
				.ad("sampiyonlar.birim.diken_bahcivan." + (tukuren ? "tukuren" : "sarmasik"))
				.ses(YerlesikBirim.Ses.BITKI)
				.sinir((int) p.d("enCokTohum"))
				.omur((int) Math.round(p.d("bitkiOmur") * 20))
				.vurusCani(p.d("bitkiCan"), YerlesikBirim.VurusPuani.oku(p.nesne(tukuren ? "tukurucuPuan" : "sarmasikPuan")))
				.hasar(hasar, Hasar.Tur.BUYU)
				.saldiriHizi(p.d("bitkiSaldiriHizi"))
				.menzil(p.d(tukuren ? "tukurucuMenzil" : "sarmasikMenzil"))
				.saldiri((b, h) -> bitkiVurusu(oyuncu, durum, v, b, h, tukuren, canavarEk));
		YerlesikBirim b = YerlesikBirim.kur(oyuncu, t.p, tanim);
		if (b == null) return;
		b.veri = new Bitki();
		GorselEfekt.patlama(level, STIL_DB_FILIZ, t.p.add(0, 0.3, 0), 0.8, 8);
		level.playSound(null, t.p.x, t.p.y, t.p.z, SoundEvents.BIG_DRIPLEAF_PLACE, SoundSource.PLAYERS, 1.0F, tukuren ? 1.3F : 0.8F);
		if (v.ofkeMerkez != null && level.getGameTime() <= v.ofkeBitis && b.distanceToSqr(v.ofkeMerkez) <= v.ofkeYaricap * v.ofkeYaricap) {
			ofkelendir(durum, b);
		}
	}

	private void bitkiVurusu(ServerPlayer oyuncu, PlayerState durum, Veri v, YerlesikBirim b, LivingEntity h, boolean tukuren, double canavarEk) {
		ServerLevel level = (ServerLevel) b.level();
		var p = durum.statlar.veri.pasif;
		boolean ofkeli = b.veri instanceof Bitki bk && bk.ofkeli;
		int atis = ofkeli ? (int) durum.d(CALILIK, "ofkeAtis") : 1;
		double carpan = ofkeli ? durum.d(CALILIK, "ofkeAtisOrani") : 1;
		long simdi = level.getGameTime();
		long[] son = v.sonVurus.get(h.getId());
		if (son != null && son[1] != b.getId() && simdi - son[0] <= Math.round(p.d("ikinciBitkiPencere") * 20)) carpan *= p.d("ikinciBitkiOrani");
		v.sonVurus.put(h.getId(), new long[] {simdi, b.getId()});
		double hasar = b.vurusHasari() * carpan;
		if (h instanceof OrmanCanavari && !(h instanceof EpikCanavar)) hasar += canavarEk * carpan;
		Vec3 cikis = b.position().add(0, b.getBbHeight() * 0.8, 0);
		for (int i = 0; i < atis; i++) {
			if (!h.isAlive()) break;
			Hasar.procHasar(oyuncu, h, hasar, Hasar.Tur.BUYU);
			if (!tukuren && h.isAlive()) {
				double tek = p.d("sarmasikYavas");
				double oran = Math.min(tek * p.d("sarmasikYavasKat"), Math.max(tek, KitleKontrol.yavaslamaOrani(h) + tek));
				KitleKontrol.yavaslat(h, (int) Math.round(p.d("sarmasikYavasSure") * 20), oran);
			}
		}
		if (tukuren) {
			Vec3 hedef = h.getBoundingBox().getCenter();
			GorselEfekt.mermi(level, STIL_DB_TUKURUK, cikis, hedef.subtract(cikis), 1.6, cikis.distanceTo(hedef), 0.3, h);
		} else {
			GorselEfekt.patlama(level, STIL_DB_KIRBAC, h.getBoundingBox().getCenter(), 0.6, 5);
		}
		if (v.sonVurus.size() > 64) v.sonVurus.entrySet().removeIf(e -> simdi - e.getValue()[0] > 100);
	}

	/** Diken Bahçıvan'ın vurduğu düşman bitkilerin öncelikli hedefi olur (LoL işareti). */
	@Override
	public void vurdu(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (hedef != oyuncu && KitleKontrol.dusmanMi(oyuncu, hedef)) YerlesikBirim.hepsiniIsaretle(oyuncu, GRUP, hedef, 60);
	}

	// --- Tick -----------------------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		var p = durum.statlar.veri.pasif;
		// Filiz şarjı
		if (v.sarj < 0) v.sarj = maksSarj(durum);
		if (durum.derece(FILIZ) > 0 && v.sarj < maksSarj(durum) && --v.sarjSayac <= 0) {
			v.sarj++;
			v.sarjSayac = durum.tick(FILIZ, "sarjYenileme");
		}
		// Diken Bahçesi: aralıklarla tohum
		int aralik = (int) Math.round(LolVeri.seviyeArasi(p.d("aralik", 1), p.d("aralik", 2), durum.statlar.seviye) * 20);
		if (v.sonrakiBahce < 0) v.sonrakiBahce = simdi + aralik;
		if (simdi >= v.sonrakiBahce && oyuncu.isAlive() && !oyuncu.isSpectator()) {
			v.sonrakiBahce = simdi + aralik;
			int adet = durum.statlar.seviye >= p.d("ikinciTohumSeviye") ? 2 : 1;
			for (int i = 0; i < adet; i++) {
				if (v.tohumlar.size() >= p.d("enCokTohum")) break;
				double a = level.getRandom().nextDouble() * Math.PI * 2;
				double m = p.d("dusmeYakin") + level.getRandom().nextDouble() * (p.d("dusmeUzak") - p.d("dusmeYakin"));
				Vec3 yer = Hedefleme.zemineOturt(level, oyuncu.position().add(Math.cos(a) * m, 1.5, Math.sin(a) * m), 4);
				tohumKoy(oyuncu, durum, v, yer, false);
			}
		}
		// Tohumların ömrü ve ezilmesi (5 tick'te bir)
		if (simdi % 5 == 0 && !v.tohumlar.isEmpty()) {
			String takim = Takimlar.takimi(oyuncu);
			Iterator<Tohum> it = v.tohumlar.iterator();
			while (it.hasNext()) {
				Tohum t = it.next();
				if (simdi >= t.bitis) {
					it.remove();
					GorselEfekt.bitir(level, t.gorsel, t.p);
					continue;
				}
				if (simdi < t.basma) continue;
				for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, t.p, 0.8, 1.5)) {
					if (!(e instanceof ServerPlayer)) continue;
					it.remove();
					GorselEfekt.bitir(level, t.gorsel, t.p);
					if (t.filiz && takim != null) EkGorus.aciga(takim, e, Mac.oyunSuresi() + durum.tick(FILIZ, "aciga"));
					level.playSound(null, t.p.x, t.p.y, t.p.z, SoundEvents.CROP_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
					break;
				}
			}
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		YerlesikBirim.sahibininHepsiniKaldir(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		for (Tohum t : new ArrayList<>(v.tohumlar)) tohumSil(oyuncu.level(), v, t);
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.sarj < 0 ? maksSarj(durum) : v.sarj;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.diken_bahcivan", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, v.sarj == 0 ? v.sarjSayac : 0, 0, 0};
	}

	// --- Testler için ---------------------------------------------------------------------------------------------------------------------

	public static int tohumSayisi(PlayerState durum) {
		Veri v = durum.veri();
		return v.tohumlar.size();
	}

	/** Teste tohum: oyuncunun yanına (bahçe tohumu, ezilme gecikmesi 0). */
	public static void testTohumu(ServerPlayer oyuncu, PlayerState durum, Vec3 p) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		v.tohumlar.add(new Tohum(p, simdi, simdi + 600, simdi + 600, false, GorselEfekt.yer(level, STIL_DB_TOHUM, p, 0.4, 600)));
	}

	public static void bahceyiErtele(PlayerState durum, long tick) {
		Veri v = durum.veri();
		v.sonrakiBahce = tick;
	}

	public static int sarj(PlayerState durum) {
		Veri v = durum.veri();
		return v.sarj < 0 ? maksSarj(durum) : v.sarj;
	}

	public static boolean ofkeli(YerlesikBirim b) {
		return b.veri instanceof Bitki bk && bk.ofkeli;
	}

	/** Pasif yuvasının beklemesi (Ar-Ge 23 A17): {kalan, toplam} tick. */
	@Override
	public int[] pasifBeklemesi(ServerPlayer oyuncu, PlayerState durum) {
		// Diken Bahçesi: sıradaki tohuma kalan (LoL'de pasif ikonu tohum aralığını saat gölgesiyle gösterir)
		if (durum.statlar == null || !(durum.veri instanceof Veri v) || v.sonrakiBahce < 0) return PASIF_BEKLEMESIZ;
		var p = durum.statlar.veri.pasif;
		long aralik = Math.round(LolVeri.seviyeArasi(p.d("aralik", 1), p.d("aralik", 2), durum.statlar.seviye) * 20);
		return kalanBekleme(v.sonrakiBahce, oyuncu.level().getGameTime(), aralik);
	}
}
