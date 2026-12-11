package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alay;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.VurusEngeli;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Denge Bekçisi (Shen esinli): dağ manastırından, dengeyi gözeten sessiz bir savaşçı; yanında süzülen hayalet bir ruh kılıcı.
 * <ul>
 *   <li>Pasif – Ki Bariyeri: yetenek kullanınca kalkan kazanır (11 sn'de bir); yetenekleri şampiyona isabet ettikçe bekleme
 *       kısalır.</li>
 *   <li>1 – Alacakaranlık Saldırısı: ruh kılıcı nerede olursa olsun sana geri döner; geçtiği şampiyonları yavaşlatır.
 *       Sonraki 3 vuruşun menzili uzar, hedefin azami canının bir yüzdesi kadar ek büyü verir (kılıç şampiyona çarptıysa
 *       daha fazla ve +%50 saldırı hızı).</li>
 *   <li>2 – Ruh Sığınağı: kılıcın etrafında alan; hazırlanınca içindeki dostlara gelen normal vuruşlar boşa gider.</li>
 *   <li>3 – Gölge Atılışı: baktığın yöne atılır, değdiğin şampiyon ve canavarlara hasar verip alay ettirirsin.</li>
 *   <li>4 – Birlik Halinde: haritanın her yerindeki dost şampiyona eksik canına göre büyüyen kalkan verir, 3 sn kanaldan
 *       sonra yanına ışınlanırsın.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → denge_bekcisi}); kaynak enerji. Alay ortak {@link Alay}, vuruş
 * engeli ortak {@link VurusEngeli}, kanal {@link Kanal}.
 */
@KayitSirasi(39)
@StilAraligi(5300)
public class DengeBekcisi extends Champion {
	// Görsel stiller (5300-5399; çizimleri istemcide client/efekt/stil/DengeBekcisiEfektleri)
	// Denge Bekçisi (Parti 11)
	public static final int STIL_DB_KILIC = 5301;          // Ruh kılıcı yerde: süzülen hayalet kılıç (yer)
	public static final int STIL_DB_KILIC_UCUS = 5302;     // Alacakaranlık Saldırısı: geri uçan kılıç (mermi)
	public static final int STIL_DB_SIGINAK_UYARI = 5303;  // Ruh Sığınağı hazırlanırken: ince mavi halka (yer)
	public static final int STIL_DB_SIGINAK = 5304;        // Ruh Sığınağı: mavi-mor kubbe (yer)
	public static final int STIL_DB_ATILIS = 5305;         // Gölge Atılışı: gövdede mor gölge izi (varlık)
	public static final int STIL_DB_ISABET = 5306;         // mavi ruh kıvılcımı (patlama)
	public static final int STIL_DB_KI = 5307;             // Ki Bariyeri: gövdede ince mavi halka (varlık)
	public static final int STIL_DB_GUCLU = 5308;          // güçlü vuruşlar: elde mavi parıltı (varlık)
	public static final int STIL_DB_R_KALKAN = 5309;       // Birlik Halinde kalkanı: dostta mavi kalkan küresi (varlık)
	public static final int STIL_DB_R_KANAL = 5310;        // Birlik Halinde kanalı: Bekçi'de yükselen mavi ışık (varlık)
	public static final int STIL_DB_R_BAG = 5311;          // Bekçi ile dost arası ruh bağı (bağ)
	public static final int STIL_DB_R_VARIS = 5312;        // ışınlanma parlaması (patlama)

	private static final int SALDIRI = 0, SIGINAK = 1, ATILIS = 2, BIRLIK = 3;
	/** Duran kılıç görselinin süresi (tick); yer değişince yenilenir. */
	private static final int KILIC_GORSEL = 20 * 60 * 30;

	public DengeBekcisi() {
		super("denge_bekcisi", "Shen");
	}

	/** Etkin Ruh Sığınakları (bütün Denge Bekçileri; vuruş engeli için). */
	record Siginak(ServerPlayer sahip, ServerLevel level, Vec3 merkez, double yaricap, long bitis) {}

	private static final List<Siginak> SIGINAKLAR = new ArrayList<>();

	static {
		VurusEngeli.ENGELLER.add((saldiran, hedef) -> {
			if (SIGINAKLAR.isEmpty()) return false;
			for (Siginak s : SIGINAKLAR) {
				if (s.level != hedef.level() || s.bitis <= s.level.getGameTime() || !s.sahip.isAlive()) continue;
				if (!KitleKontrol.dostMu(s.sahip, hedef) || saldiran == null || saldiran == s.sahip) continue;
				if (saldiran instanceof LivingEntity le && !KitleKontrol.dusmanMi(s.sahip, le)) continue;
				double dx = hedef.getX() - s.merkez.x, dz = hedef.getZ() - s.merkez.z;
				if (dx * dx + dz * dz <= s.yaricap * s.yaricap) {
					GorselEfekt.patlama(s.level, STIL_DB_ISABET, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 0.8, 6);
					return true;
				}
			}
			return false;
		});
	}

	static final class Veri {
		Vec3 kilic;
		int kilicGorsel = -1;
		// Alacakaranlık Saldırısı
		Vec3 ucus;
		double ucusHiz;
		final Set<LivingEntity> qVurulan = new HashSet<>();
		int qVurus;
		long qBitis;
		boolean guclu;
		// Ruh Sığınağı
		Vec3 wMerkez;
		long wHazirlik;
		long wBitis;
		int wGorsel = -1;
		Siginak siginak;
		// Gölge Atılışı
		boolean atiliyor;
		boolean enerjiAlindi;
		final Set<LivingEntity> eVurulan = new HashSet<>();
		// Pasif
		long pasifHazir;
		// Birlik Halinde
		LivingEntity rDost;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Alacakaranlık Saldırısı", "Ruh Sığınağı", "Gölge Atılışı", "Birlik Halinde"};
	}

	@Override
	public String rol() {
		return "Tank · Koruyucu";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Ki Bariyeri",
				"Yetenek kullanınca 2,5 sn 47-129 (+bonus canının %13'ü) kalkan kazanırsın (11 sn'de bir). Yeteneklerin bir şampiyona "
						+ "isabet edince bekleme 4-8 sn kısalır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Ruh kılıcın nerede olursa olsun sana geri uçar; geçtiği şampiyonlar 2 sn %25-45 yavaşlar. 8 sn içindeki 3 vuruşun +75 "
						+ "menzil ve 10-40 (+hedefin azami canının %2-4'ü) ek büyü verir; kılıç şampiyona çarptıysa %5-7 ve +%50 saldırı "
						+ "hızı. (8-5 sn)",
				"Kılıcın etrafında alan açılır: 2 sn sonra (ya da sen veya bir dost girince) 1,75 sn içindeki dostlara gelen normal "
						+ "vuruşlar boşa gider (kuleler hariç). (16-10 sn)",
				"Baktığın yöne 4-11 blok atılırsın: değdiğin düşmanlar 60-160 (+bonus canının %11'i) fiziksel alır; şampiyon ve "
						+ "canavarlar 1,5 sn sana alay eder (sana yürüyüp yalnız sana vurur). İsabette enerji kazanırsın. (18-10 sn)",
				"Seçtiğin dost şampiyona (portresinden; hızlı atışta nişanındakine), haritanın her yerinde 5 sn 120-320 kalkan; eksik canına "
						+ "göre %60'a kadar büyür. 3 sn kanaldan sonra yanına ışınlanırsın (kanal kesilse de kalkan kalır). (200-160 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case SIGINAK -> Nisan.YOK;
			case ATILIS -> Nisan.cizgi(lolBlok(ATILIS, "menzil"), lolBlok(ATILIS, "genislik"));
			case BIRLIK -> Nisan.dost(200);
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case SALDIRI -> 8 * 20;
			case SIGINAK -> 16 * 20;
			case ATILIS -> 18 * 20;
			case BIRLIK -> 200 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). E atılma; R ışınlanma kanalı (wiki Shen: Grounded Disabled). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == ATILIS || slot == BIRLIK;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		boolean ok = switch (slot) {
			case SALDIRI -> saldiri(oyuncu, durum, v);
			case SIGINAK -> siginak(oyuncu, durum, v);
			case ATILIS -> atilis(oyuncu, durum, v);
			case BIRLIK -> birlik(oyuncu, durum, v);
			default -> false;
		};
		if (ok) kiBariyeri(oyuncu, durum, v);
		return ok;
	}

	private static boolean canavarMi(LivingEntity e) {
		return e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar;
	}

	private static double seviyeDegeri(PlayerState durum, LolVeri.Yetenek y, String anahtar) {
		var a = y.dizi(anahtar);
		return LolVeri.seviyeArasi(a.get(0).getAsDouble(), a.get(1).getAsDouble(), durum.statlar.seviye);
	}

	/** Eşik dizisine göre kademe değeri (enerji iadesi 30/40/50). */
	private static double kademeli(PlayerState durum, int slot, String deger, String esikler) {
		var y = durum.statlar.veri.yetenek(slot);
		var d = y.dizi(deger);
		var e = y.dizi(esikler);
		int k = 0;
		for (int i = 0; i < e.size(); i++) if (durum.statlar.seviye >= e.get(i).getAsInt()) k = i;
		return d.get(Math.min(k, d.size() - 1)).getAsDouble();
	}

	private static void enerjiVer(PlayerState durum) {
		if (durum.statlar == null) return;
		double e = kademeli(durum, SALDIRI, "enerjiIade", "enerjiSeviyeleri");
		durum.statlar.mana = Math.min(durum.statlar.maxMana(), durum.statlar.mana + e);
	}

	// --- Pasif: Ki Bariyeri --------------------------------------------------------------------------------------------------

	private void kiBariyeri(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar == null) return;
		long simdi = oyuncu.level().getGameTime();
		if (simdi < v.pasifHazir) return;
		var p = durum.statlar.veri.pasif;
		double k = LolVeri.seviyeArasi(p.dizi("kalkan").get(0).getAsDouble(), p.dizi("kalkan").get(1).getAsDouble(), durum.statlar.seviye)
				+ p.d("bonusCanOrani") * durum.statlar.bonusCan();
		Destek.kalkan(oyuncu, (float) k, (int) Math.round(p.d("sure") * 20), "db_ki");
		v.pasifHazir = simdi + Math.round(p.d("bekleme") * 20);
		GorselEfekt.varlik(oyuncu.level(), STIL_DB_KI, oyuncu, 1, (int) Math.round(p.d("sure") * 20));
	}

	/** Yetenek bir şampiyona isabet etti: Ki Bariyeri beklemesi kısalır. */
	private static void sampiyonaIsabet(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity e) {
		if (durum.statlar == null || !Katilim.sampiyonMu(e) || e instanceof Yapi) return;
		var p = durum.statlar.veri.pasif;
		double a = LolVeri.seviyeArasi(p.dizi("azaltma").get(0).getAsDouble(), p.dizi("azaltma").get(1).getAsDouble(), durum.statlar.seviye);
		v.pasifHazir -= Math.round(a * 20);
	}

	// --- Ruh kılıcı ----------------------------------------------------------------------------------------------------------

	/** Kılıcın şu anki yeri (yoksa oyuncunun yanına konur). */
	private void kilicHazirla(ServerPlayer oyuncu, Veri v) {
		if (v.kilic == null) kilicKoy(oyuncu, v, yaninda(oyuncu));
	}

	/** Bekçi'nin sağ yanı (kılıç gövdenin içinde durmasın; birinci şahısta ekranı kapatmasın). */
	private static Vec3 yaninda(ServerPlayer oyuncu) {
		Vec3 b = Hedefleme.duzBakis(oyuncu);
		Vec3 sag = new Vec3(-b.z, 0, b.x);
		Vec3 p = oyuncu.position().add(sag.scale(1.3)).add(b.scale(-0.4));
		return Hedefleme.icinde(oyuncu.level(), p.add(0, 0.5, 0)) ? oyuncu.position() : p;
	}

	private void kilicKoy(ServerPlayer oyuncu, Veri v, Vec3 yer) {
		ServerLevel level = oyuncu.level();
		if (v.kilicGorsel >= 0) GorselEfekt.bitir(level, v.kilicGorsel, v.kilic != null ? v.kilic : yer);
		v.kilic = yer;
		v.kilicGorsel = GorselEfekt.yer(level, STIL_DB_KILIC, yer, 1.0, KILIC_GORSEL);
	}

	// --- 1: Alacakaranlık Saldırısı ------------------------------------------------------------------------------------------

	private boolean saldiri(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.ucus != null || durum.statlar == null) return false;
		kilicHazirla(oyuncu, v);
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		v.qVurus = (int) durum.d(SALDIRI, "vurus");
		v.qBitis = simdi + durum.tick(SALDIRI, "sure");
		v.guclu = false;
		durum.statlar.geciciKaldir("db_q_sh");
		v.qVurulan.clear();
		v.ucus = v.kilic.add(0, 1.0, 0);
		v.ucusHiz = durum.d(SALDIRI, "hizEnAz");
		if (v.kilicGorsel >= 0) GorselEfekt.bitir(level, v.kilicGorsel, v.kilic);
		v.kilicGorsel = -1;
		Vec3 hedef = oyuncu.position().add(0, 1.0, 0);
		double uz = v.ucus.distanceTo(hedef);
		v.kilicGorsel = GorselEfekt.mermi(level, STIL_DB_KILIC_UCUS, v.ucus, hedef.subtract(v.ucus),
				LolVeri.blok(durum.d(SALDIRI, "hizEnCok")) / 20, uz + 4, 1.0, oyuncu);
		GorselEfekt.varlik(level, STIL_DB_GUCLU, oyuncu, 1, durum.tick(SALDIRI, "sure"));
		level.playSound(null, v.ucus.x, v.ucus.y, v.ucus.z, SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.5F, 0.9F);
		return true;
	}

	private void ucusTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 hedef = oyuncu.position().add(0, 1.0, 0);
		Vec3 fark = hedef.subtract(v.ucus);
		double mesafe = fark.length();
		double enCok = durum.d(SALDIRI, "hizEnCok"), enAz = durum.d(SALDIRI, "hizEnAz");
		v.ucusHiz = Math.min(enCok, v.ucusHiz + (enCok - enAz) / Math.max(1, durum.d(SALDIRI, "hizlanma") * 20));
		double adim = LolVeri.blok(v.ucusHiz) / 20;
		Vec3 yon = mesafe < 1.0E-4 ? Vec3.ZERO : fark.scale(1 / mesafe);
		double git = Math.min(adim, mesafe);
		if (git > 0.01) {
			for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, v.ucus, yon, git, durum.blok(SALDIRI, "genislik") / 2)) {
				if (e instanceof Yapi || !Katilim.sampiyonMu(e) || !v.qVurulan.add(e)) continue;
				v.guclu = true;
				KitleKontrol.yavaslat(e, durum.tick(SALDIRI, "yavasSure"), durum.d(SALDIRI, "yavas"));
				sampiyonaIsabet(oyuncu, durum, v, e);
				GorselEfekt.patlama(level, STIL_DB_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.2, 8);
				level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, 1.2F);
			}
		}
		v.ucus = v.ucus.add(yon.scale(git));
		if (mesafe - git < 1.0) {
			v.ucus = null;
			if (v.kilicGorsel >= 0) GorselEfekt.bitir(level, v.kilicGorsel, oyuncu.position());
			v.kilicGorsel = -1;
			kilicKoy(oyuncu, v, yaninda(oyuncu));
			if (v.guclu && durum.statlar != null) {
				durum.statlar.geciciEkle("saldiriHizi", "db_q_sh", durum.d(SALDIRI, "gucluSaldiriHizi"),
						(int) Math.max(1, v.qBitis - level.getGameTime()), level.getGameTime());
			}
		}
	}

	private boolean qAktif(Veri v, long simdi) {
		return v.qVurus > 0 && simdi < v.qBitis;
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return qAktif(v, oyuncu.level().getGameTime()) ? durum.blok(SALDIRI, "ekMenzil") : 0;
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return ekSaldiriMenzili(oyuncu, durum, null);
	}

	@Override
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return ekSaldiriMenzili(oyuncu, durum, null);
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		if (durum.statlar == null || !qAktif(v, simdi)) return;
		v.qVurus--;
		var y = durum.statlar.veri.yetenek(SALDIRI);
		double h = seviyeDegeri(durum, y, "seviyeHasar");
		if (!(hedef instanceof Yapi)) {
			double oran = v.guclu
					? durum.d(SALDIRI, "gucluCanOrani") + durum.d(SALDIRI, "gucluApCanOrani") * durum.ap() / 100
					: durum.d(SALDIRI, "canOrani") + durum.d(SALDIRI, "apCanOrani") * durum.ap() / 100;
			double yuzde = oran * Hasar.lolCan(hedef);
			// Canavarlara: üst sınır
			if (canavarMi(hedef)) yuzde = Math.min(yuzde, durum.d(SALDIRI, "canavarSiniri"));
			h += yuzde;
		}
		Hasar.procHasar(oyuncu, hedef, h, Hasar.Tur.BUYU);
		if (!(hedef instanceof Yapi)) enerjiVer(durum);
		GorselEfekt.patlama(oyuncu.level(), STIL_DB_ISABET, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 1.0, 6);
		if (v.qVurus <= 0) {
			v.qBitis = 0;
			durum.statlar.geciciKaldir("db_q_sh");
		}
	}

	// --- 2: Ruh Sığınağı -----------------------------------------------------------------------------------------------------

	private boolean siginak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		kilicHazirla(oyuncu, v);
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		siginakBitir(level, v);
		v.wMerkez = v.ucus != null ? new Vec3(v.ucus.x, oyuncu.getY(), v.ucus.z) : v.kilic;
		v.wHazirlik = simdi + durum.tick(SIGINAK, "hazirlik");
		v.wBitis = 0;
		v.wGorsel = GorselEfekt.yer(level, STIL_DB_SIGINAK_UYARI, v.wMerkez, durum.blok(SIGINAK, "yaricap"), durum.tick(SIGINAK, "hazirlik"));
		level.playSound(null, v.wMerkez.x, v.wMerkez.y, v.wMerkez.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.6F);
		return true;
	}

	private void siginakHazirla(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		int sure = durum.tick(SIGINAK, "sure");
		if (v.wGorsel >= 0) GorselEfekt.bitir(level, v.wGorsel, v.wMerkez);
		v.wBitis = simdi + sure;
		v.wHazirlik = 0;
		v.siginak = new Siginak(oyuncu, level, v.wMerkez, durum.blok(SIGINAK, "yaricap"), v.wBitis);
		SIGINAKLAR.add(v.siginak);
		v.wGorsel = GorselEfekt.yer(level, STIL_DB_SIGINAK, v.wMerkez, durum.blok(SIGINAK, "yaricap"), sure);
		level.playSound(null, v.wMerkez.x, v.wMerkez.y, v.wMerkez.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5F, 1.2F);
	}

	private static void siginakBitir(ServerLevel level, Veri v) {
		if (v.siginak != null) SIGINAKLAR.remove(v.siginak);
		v.siginak = null;
		if (v.wGorsel >= 0 && v.wMerkez != null) GorselEfekt.bitir(level, v.wGorsel, v.wMerkez);
		v.wGorsel = -1;
		v.wHazirlik = 0;
		v.wBitis = 0;
	}

	// --- 3: Gölge Atılışı ----------------------------------------------------------------------------------------------------

	private boolean atilis(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.atiliyor) return false;
		ServerLevel level = oyuncu.level();
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		double enAz = durum.blok(ATILIS, "menzilEnAz"), enCok = durum.blok(ATILIS, "menzil");
		Vec3 nisan = Hedefleme.yereNisan(oyuncu, enCok);
		double mesafe = nisan == null ? enCok : Math.max(enAz, Math.min(enCok, Math.hypot(nisan.x - oyuncu.getX(), nisan.z - oyuncu.getZ())));
		Vec3 varis = oyuncu.position().add(yon.scale(mesafe));
		double hh = durum.statlar != null ? durum.statlar.hareketHizi() : 340;
		double hiz = LolVeri.blok(durum.d(ATILIS, "hiz") + hh) / 20;
		int sure = (int) Math.ceil(mesafe / hiz) + 6;
		double r = durum.blok(ATILIS, "genislik") / 2;
		double h = durum.d(ATILIS, "hasar") + durum.d(ATILIS, "bonusCanOrani") * (durum.statlar != null ? durum.statlar.bonusCan() : 0);
		int alay = durum.tick(ATILIS, "alaySure");
		v.atiliyor = true;
		v.enerjiAlindi = false;
		v.eVurulan.clear();
		int gorsel = GorselEfekt.varlik(level, STIL_DB_ATILIS, oyuncu, 1, sure);
		Hareket.atil(oyuncu, varis, hiz, sure, x -> {
			v.atiliyor = false;
			GorselEfekt.bitir(level, gorsel, oyuncu.position());
		}, konum -> {
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, konum, r + 0.4, 2.5)) {
				if (!v.eVurulan.add(e)) continue;
				Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
				if (Katilim.sampiyonMu(e) || canavarMi(e)) Alay.alayEt(e, oyuncu, alay);
				sampiyonaIsabet(oyuncu, durum, v, e);
				if (!v.enerjiAlindi) {
					v.enerjiAlindi = true;
					enerjiVer(durum);
				}
				GorselEfekt.patlama(level, STIL_DB_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.3, 8);
				level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.7F);
			}
		});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.2F, 1.0F);
		return true;
	}

	// --- 4: Birlik Halinde ---------------------------------------------------------------------------------------------------

	private boolean birlik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (Kanal.aktif(oyuncu) || durum.statlar == null) return false;
		// Hedefi oyun seçmez: maçta seçilen dost (portre / hızlı atış nişanı), maç dışında / botta nişangahtaki
		LivingEntity dost = com.kuzencraft.sampiyonlar.champion.HaritaHedefi.dost(oyuncu);
		if (dost == null) dost = Hedefleme.nisanAlinanDost(oyuncu, 200);
		if (dost == oyuncu) dost = null;
		if (dost == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dost_yok"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		double eksik = 1 - dost.getHealth() / Math.max(1, dost.getMaxHealth());
		double oran = Math.min(1, eksik / durum.d(BIRLIK, "eksikCanEnCok"));
		double bc = durum.statlar.bonusCan(), ap = durum.ap();
		double enAzK = durum.d(BIRLIK, "kalkanEnAz") + durum.d(BIRLIK, "apEnAz") * ap + durum.d(BIRLIK, "bonusCanEnAz") * bc;
		double enCokK = durum.d(BIRLIK, "kalkanEnCok") + durum.d(BIRLIK, "apEnCok") * ap + durum.d(BIRLIK, "bonusCanEnCok") * bc;
		int sure = durum.tick(BIRLIK, "kalkanSure");
		Destek.kalkan(dost, (float) (enAzK + (enCokK - enAzK) * oran), sure, "db_r");
		GorselEfekt.varlik(level, STIL_DB_R_KALKAN, dost, 1, sure);
		sonKalkan = enAzK + (enCokK - enAzK) * oran;
		v.rDost = dost;
		final LivingEntity d = dost;
		int kanal = durum.tick(BIRLIK, "kanal");
		int kanalGorsel = GorselEfekt.varlik(level, STIL_DB_R_KANAL, oyuncu, 1, kanal);
		int bagGorsel = d.level() == level ? GorselEfekt.bag(level, STIL_DB_R_BAG, oyuncu, d, 0.25, kanal) : -1;
		Kanal.baslat(oyuncu, kanal, true, (o, gecen) -> d.isAlive() && !d.isSpectator(), () -> {
			v.rDost = null;
			isinlan(oyuncu, durum, v, d);
		}, () -> {
			v.rDost = null;
			GorselEfekt.bitir(level, kanalGorsel, oyuncu.position());
			if (bagGorsel >= 0) GorselEfekt.bitir(level, bagGorsel, oyuncu.position());
		});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.5F, 0.7F);
		d.level().playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.5F, 1.2F);
		return true;
	}

	private void isinlan(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity dost) {
		if (!(dost.level() instanceof ServerLevel hedefLevel)) return;
		// En yakın düşman şampiyonun tarafına in (yoksa dostla aranızdaki yönün tersine)
		LivingEntity dusman = null;
		double enYakin = Double.MAX_VALUE;
		if (dost.level() == oyuncu.level()) {
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, dost.position(), durum.blok(BIRLIK, "aramaMenzil"), 6)) {
				if (!Katilim.sampiyonMu(e)) continue;
				double dd = e.distanceToSqr(dost);
				if (dd < enYakin) {
					enYakin = dd;
					dusman = e;
				}
			}
		}
		Vec3 yon = dusman != null ? dusman.position().subtract(dost.position()) : dost.position().subtract(oyuncu.position());
		yon = new Vec3(yon.x, 0, yon.z);
		yon = yon.lengthSqr() < 1.0E-4 ? Hedefleme.duzBakis(oyuncu) : yon.normalize();
		Vec3 varis = dost.position().add(yon.scale(durum.blok(BIRLIK, "varisMesafe") + dost.getBbWidth() / 2));
		Vec3 zemin = Hedefleme.zemin(hedefLevel, varis, 3, 6);
		if (zemin == null || !hedefLevel.noCollision(oyuncu, oyuncu.getBoundingBox().move(zemin.subtract(oyuncu.position())))) zemin = dost.position();
		ServerLevel eski = oyuncu.level();
		GorselEfekt.patlama(eski, STIL_DB_R_VARIS, oyuncu.position().add(0, 1, 0), 2.0, 12);
		Hareket.isinlanNoktaya(oyuncu, hedefLevel, zemin); // yere bağlıysa yerinde kalır
		kilicKoy(oyuncu, v, yaninda(oyuncu));
		GorselEfekt.patlama(hedefLevel, STIL_DB_R_VARIS, zemin.add(0, 1, 0), 2.5, 14);
		hedefLevel.playSound(null, zemin.x, zemin.y, zemin.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.5F, 0.8F);
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public com.kuzencraft.sampiyonlar.champion.HaritaHedefi.Tur haritaHedefi(int slot) {
		return slot == BIRLIK ? com.kuzencraft.sampiyonlar.champion.HaritaHedefi.Tur.DOST : com.kuzencraft.sampiyonlar.champion.HaritaHedefi.Tur.YOK;
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (v.kilic == null && oyuncu.isAlive() && !oyuncu.isSpectator()) kilicKoy(oyuncu, v, yaninda(oyuncu));
		if (v.ucus != null) ucusTick(oyuncu, durum, v);
		if (v.qBitis > 0 && simdi >= v.qBitis) {
			v.qBitis = 0;
			v.qVurus = 0;
			if (durum.statlar != null) durum.statlar.geciciKaldir("db_q_sh");
		}
		if (v.wHazirlik > 0 && v.wMerkez != null) {
			boolean giren = false;
			double r = durum.blok(SIGINAK, "yaricap");
			for (LivingEntity e : KitleKontrol.alandakiDostlar(oyuncu, v.wMerkez, r, 3)) {
				if (e == oyuncu || Katilim.sampiyonMu(e)) {
					giren = true;
					break;
				}
			}
			if (giren || simdi >= v.wHazirlik) siginakHazirla(oyuncu, durum, v);
		} else if (v.wBitis > 0 && simdi >= v.wBitis) {
			siginakBitir(level, v);
		}
		if (v.atiliyor && !Hareket.atiliyorMu(oyuncu)) v.atiliyor = false;
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		ServerLevel level = oyuncu.level();
		siginakBitir(level, v);
		if (v.kilicGorsel >= 0) GorselEfekt.bitir(level, v.kilicGorsel, v.kilic != null ? v.kilic : oyuncu.position());
		v.kilicGorsel = -1;
		v.kilic = null;
		v.ucus = null;
		if (durum.statlar != null) durum.statlar.geciciKaldir("db_q_sh");
	}

	@Override
	public void macTemizligi(List<ServerPlayer> oyuncular) {
		SIGINAKLAR.clear();
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return qAktif(v, oyuncu.level().getGameTime()) ? v.qVurus : 0;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		int[] s = new int[4];
		return s;
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	private static double sonKalkan;

	public static double sonRKalkani() {
		return sonKalkan;
	}

	public static Vec3 kilic(PlayerState durum) {
		Veri v = durum.veri();
		return v.ucus != null ? v.ucus : v.kilic;
	}

	public static boolean kilicUcuyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.ucus != null;
	}

	public static int qVurus(PlayerState durum) {
		Veri v = durum.veri();
		return v.qVurus;
	}

	public static boolean qGuclu(PlayerState durum) {
		Veri v = durum.veri();
		return v.guclu;
	}

	public static boolean siginakHazir(PlayerState durum, long simdi) {
		Veri v = durum.veri();
		return v.siginak != null && v.wBitis > simdi;
	}

	public static long pasifHazir(PlayerState durum) {
		Veri v = durum.veri();
		return v.pasifHazir;
	}

	/** Pasif yuvasının beklemesi (Ar-Ge 23 A17): {kalan, toplam} tick. */
	@Override
	public int[] pasifBeklemesi(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null || !(durum.veri instanceof Veri v)) return PASIF_BEKLEMESIZ;
		return kalanBekleme(v.pasifHazir, oyuncu.level().getGameTime(), Math.round(durum.statlar.veri.pasif.d("bekleme") * 20));
	}
}
