package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GeciciDuvar;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Sancak Prensi (Sancak Prensi esinli): altın zırhlı, mızraklı genç prens; savaşa sancağını dikerek girer.
 * <ul>
 *   <li>Pasif – Savaş Ritmi: normal vuruşun hedefin mevcut canının %8'i kadar ek fiziksel hasar verir (hedef başına
 *       6-3 sn'de bir).</li>
 *   <li>1 – Ejder Darbesi: önüne mızrak saplar, zırhı azaltır. Yolunda sancağın varsa ona atılır, yoldakiler havaya kalkar.</li>
 *   <li>2 – Altın Kalkan: çevredeki düşmanları yavaşlatır, vurulan şampiyon sayısına göre büyüyen kalkan.</li>
 *   <li>3 – Sancak: sancağını fırlatır (alan hasarı); 8 sn durur, yakınındaki dostlara saldırı hızı verir. Pasifi: saldırı hızı.</li>
 *   <li>4 – Kıyamet: düşman şampiyonun yanına sıçrar, çevresine geçilmez kaya halkası diker (3,5 sn; tekrar basınca yıkılır).</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → sancak_prensi}). Kaya halkası ortak {@link GeciciDuvar} ile gerçek bloktur.
 */
@KayitSirasi(27)
@StilAraligi(4700)
public class SancakPrensi extends Champion {
	// Görsel stiller (4700-4799; çizimleri istemcide client/efekt/stil/SancakPrensiEfektleri)
	public static final int STIL_SP_MIZRAK = 4701;      // Ejder Darbesi: ileri saplanan altın mızrak, ucunda ejder başı parıltısı (ışın)
	public static final int STIL_SP_BAYRAK = 4702;      // Sancak: yere dikili direk + dalgalanan mavi-altın bayrak, aura halkası (yer)
	public static final int STIL_SP_BAYRAK_UCUS = 4703; // Sancak fırlatılırken dönen direk (mermi)
	public static final int STIL_SP_KALKAN = 4704;      // Altın Kalkan: gövdede altın kubbe (varlık)
	public static final int STIL_SP_DARBE = 4705;       // Kıyamet inişi / Altın Kalkan çevresi: yerde altın şok halkası (patlama, boyut = yarıçap)
	public static final int STIL_SP_HALKA = 4706;       // Kıyamet arazisi: kaya halkasının dibinde altın kıvılcımlar (yer)
	public static final int STIL_SP_ISABET = 4707;      // altın vuruş kıvılcımı (patlama)

	private static final int DARBE = 0, KALKAN = 1, SANCAK = 2, KIYAMET = 3;
	private static final String KALKAN_ANAHTAR = "sp_w";

	/**
	 * 3B model görünüş bayrağı ({@link com.kuzencraft.sampiyonlar.champion.ModelBayraklari}): sancak dikili mi (istemcide
	 * SancakPrensiModeli sırt sancağını gizler). Sancak dikilince / süresi bitince {@link #tick} yazar (yalnız değişince).
	 */
	public static final int BAYRAK_SANCAK = 0;

	public SancakPrensi() {
		super("sancak_prensi", "Sancak Prensi");
	}

	/** Dikili sancak. */
	static final class Bayrak {
		final Vec3 konum;
		final long bitis;
		final int gorsel;

		Bayrak(Vec3 konum, long bitis, int gorsel) {
			this.konum = konum;
			this.bitis = bitis;
			this.gorsel = gorsel;
		}
	}

	static final class Veri {
		final Map<LivingEntity, Long> pasifBekleme = new HashMap<>();
		final Map<LivingEntity, Float> vurusOncesiCan = new HashMap<>();
		Bayrak bayrak;
		// Sancak uçuşu
		Vec3 bayrakInis;
		int bayrakKalan = -1;
		// Ejder Darbesi gecikmesi
		int qKalan = -1;
		Vec3 qYon;
		final Set<LivingEntity> atilmaVurulan = new HashSet<>();
		// Kıyamet
		GeciciDuvar.Duvar duvar;
		int halkaGorsel;
		long rTekrar;
		boolean sicriyor;
		int wGorsel;
		long wBitis;
		long sonTick;
	}

	private static long simdiTahmini(Veri v) {
		return v.sonTick;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Kargı Atılışı", "Yemin Kalkanı", "Toplanma Flaması", "Sur Çemberi"};
	}

	@Override
	public String rol() {
		return "Orman · Tank · Öncü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Taç Vergisi",
				"Normal vuruşun hedefin mevcut canının %8'i kadar ek fiziksel hasar verir (en az 20, şampiyon olmayana en çok 400; "
						+ "aynı hedefe 6-3 sn'de bir)."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Kısa bir hazırlıktan sonra önüne mızrağını saplarsın: 90-250 (+%145 bonus SG) fiziksel, vurulan şampiyonların zırhı "
						+ "3 sn %10-26 azalır. Mızrağın yolunda Sancağın varsa ona atılırsın; yoldaki düşmanlar 0,75 sn havaya kalkar. (10-6 sn)",
				"Çevrendeki düşmanlar 2 sn %15-35 yavaşlar. 4 sn 60-140 (+%70 bonus SG) kalkan; vurulan her şampiyon için azami canının "
						+ "%1,3'ü kadar daha. (9 sn)",
				"Sancağını nişangahtaki yere fırlatırsın: 80-240 (+%80 YG) büyü. Sancak 8 sn durur, çevreyi gösterir ve yakınındaki "
						+ "dostlara %20-30 saldırı hızı verir. Pasif: %20-30 saldırı hızı. (12-10 sn)",
				"Nişangahtaki düşman şampiyonun yanına sıçrarsın: çevredekiler 200-450 (+%180 bonus SG) fiziksel. İndiğin yerin "
						+ "çevresine 3,5 sn geçilmez kaya halkası dikilir; tekrar basınca yıkılır. (120-90 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case DARBE -> Nisan.cizgi(lolBlok(DARBE, "menzil"), lolBlok(DARBE, "genislik"));
			case KALKAN -> Nisan.cevre(lolBlok(KALKAN, "yaricap"));
			case SANCAK -> Nisan.alan(lolBlok(SANCAK, "menzil"), lolBlok(SANCAK, "yaricap"));
			case KIYAMET -> Nisan.hedef(lolBlok(KIYAMET, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case DARBE -> 10 * 20;
			case KALKAN -> 9 * 20;
			case SANCAK -> 12 * 20;
			case KIYAMET -> 120 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		if (slot != KIYAMET) return false;
		Veri v = durum.veri();
		return v.duvar != null && !v.duvar.bittiMi();
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). R sıçrama. Q değil: wiki Sancak Prensi "will still pull Sancak Prensi to Demacian Standard even if he is immobilized or grounded" (Grounded: Not Disabled). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == KIYAMET;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case DARBE -> darbe(oyuncu, durum, v);
			case KALKAN -> kalkan(oyuncu, durum, v);
			case SANCAK -> sancak(oyuncu, durum, v);
			case KIYAMET -> kiyamet(oyuncu, durum, v);
			default -> false;
		};
	}

	private static boolean sampiyon(LivingEntity e) {
		return e instanceof ServerPlayer || e instanceof com.kuzencraft.sampiyonlar.champion.Kukla;
	}

	// --- Pasif: Savaş Ritmi ----------------------------------------------------------------------------------------------

	@Override
	public double saldiriCarpani(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		// Pasif hasarı ana vuruştan önceki cana göre hesaplanır
		Veri v = durum.veri();
		v.vurusOncesiCan.put(hedef, hedef.getHealth());
		return 1;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null || hedef instanceof Yapi || !hedef.isAlive()) return;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		Long hazir = v.pasifBekleme.get(hedef);
		if (hazir != null && hazir > simdi) return;
		var p = durum.statlar.veri.pasif;
		var esikler = p.dizi("beklemeSeviyeleri");
		int kademe = 1;
		for (int i = 0; i < esikler.size(); i++) if (durum.statlar.seviye >= esikler.get(i).getAsInt()) kademe = i + 1;
		v.pasifBekleme.put(hedef, simdi + Math.round(p.d("hedefBekleme", kademe) * 20));
		Float once = v.vurusOncesiCan.remove(hedef);
		double ek = Math.max(p.d("enAz"), p.d("canOrani") * Hasar.lolCan(hedef, once != null ? once : hedef.getHealth()));
		if (!sampiyon(hedef)) ek = Math.min(ek, p.d("enCok"));
		Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.FIZIKSEL);
		GorselEfekt.patlama(oyuncu.level(), STIL_SP_ISABET, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 0.9, 6);
	}

	// --- 1: Ejder Darbesi ------------------------------------------------------------------------------------------------

	private boolean darbe(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.qKalan >= 0) return false;
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
		v.qYon = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
		v.qKalan = Math.max(0, durum.tick(DARBE, "gecikme"));
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 0.8F, 1.2F);
		return true;
	}

	private void darbeVur(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 yon = v.qYon;
		Vec3 bas = oyuncu.position().add(0, 1.0, 0);
		double menzil = durum.blok(DARBE, "menzil");
		double yaricap = durum.blok(DARBE, "genislik") / 2;
		double h = durum.d(DARBE, "hasar") + durum.bonusAd() * durum.d(DARBE, "bonusAdOrani");
		long simdi = level.getGameTime();
		for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, bas, yon, menzil, yaricap)) {
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
			Statlar hs = Hasar.statlar(e);
			if (hs != null) hs.geciciEkle("zirhAzaltma", "sp_q", durum.d(DARBE, "zirhAzaltma"), durum.tick(DARBE, "zirhSure"), simdi);
			GorselEfekt.patlama(level, STIL_SP_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.0, 6);
		}
		Vec3 son = Hedefleme.isinSonu(oyuncu, bas, yon, menzil);
		GorselEfekt.isin(level, STIL_SP_MIZRAK, bas.add(yon.scale(0.8)), son, 0.6, 8);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.2F, 0.8F);

		// Yolda sancak varsa ona atıl
		Bayrak b = v.bayrak;
		if (b == null || b.bitis <= simdi) return;
		Vec3 fark = new Vec3(b.konum.x - oyuncu.getX(), 0, b.konum.z - oyuncu.getZ());
		double ileri = fark.dot(yon);
		double yan = fark.subtract(yon.scale(ileri)).length();
		if (ileri < 0 || ileri > durum.blok(DARBE, "bayrakMenzil") || yan > yaricap + 0.8) return;
		int sure = Math.max(2, durum.tick(DARBE, "atilmaSure"));
		double hiz = Math.max(0.6, fark.length() / sure);
		v.atilmaVurulan.clear();
		double r = durum.blok(DARBE, "atilmaYaricap");
		int hava = durum.tick(DARBE, "havaSure");
		Hareket.atil(oyuncu, b.konum, hiz, sure + 12, son2 -> havayaKaldir(oyuncu, v, oyuncu.position(), r, hava),
				iz -> havayaKaldir(oyuncu, v, iz, r, hava));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.5F, 1.6F);
	}

	private static void havayaKaldir(ServerPlayer oyuncu, Veri v, Vec3 nokta, double r, int sure) {
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, nokta, r, 3)) {
			if (!v.atilmaVurulan.add(e)) continue;
			KitleKontrol.havayaKaldir(e, sure, 1.4);
			GorselEfekt.patlama(oyuncu.level(), STIL_SP_ISABET, e.position(), 1.2, 8);
		}
	}

	// --- 2: Altın Kalkan -------------------------------------------------------------------------------------------------

	private boolean kalkan(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(KALKAN, "yaricap");
		int sampiyonSayisi = 0;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
			KitleKontrol.yavaslat(e, durum.tick(KALKAN, "yavasSure"), durum.d(KALKAN, "yavas"));
			if (sampiyon(e)) sampiyonSayisi++;
		}
		double miktar = durum.d(KALKAN, "kalkan") + durum.bonusAd() * durum.d(KALKAN, "kalkanBonusAdOrani")
				+ sampiyonSayisi * durum.d(KALKAN, "sampiyonBasiCanOrani") * Hasar.lolCan(oyuncu);
		int sure = durum.tick(KALKAN, "sure");
		Destek.kalkan(oyuncu, (float) miktar, sure, KALKAN_ANAHTAR);
		if (v.wBitis > level.getGameTime()) GorselEfekt.bitir(level, v.wGorsel, oyuncu.position());
		v.wGorsel = GorselEfekt.varlik(level, STIL_SP_KALKAN, oyuncu, 1, sure);
		v.wBitis = level.getGameTime() + sure;
		GorselEfekt.patlama(level, STIL_SP_DARBE, oyuncu.position(), r, 10);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6F, 1.4F);
		return true;
	}

	// --- 3: Sancak -------------------------------------------------------------------------------------------------------

	private boolean sancak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.bayrakKalan >= 0) return false;
		ServerLevel level = oyuncu.level();
		Vec3 hedef = Hedefleme.yereNisan(oyuncu, durum.blok(SANCAK, "menzil"));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.sp_sancak_yer_yok"));
			return false;
		}
		v.bayrakInis = hedef;
		v.bayrakKalan = Math.max(1, durum.tick(SANCAK, "ucusSure"));
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0);
		Vec3 fark = hedef.add(0, 0.6, 0).subtract(bas);
		GorselEfekt.mermi(level, STIL_SP_BAYRAK_UCUS, bas, fark.normalize(), fark.length() / v.bayrakKalan, fark.length(), 1.0, null);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	private void sancakIndi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 p = v.bayrakInis;
		double h = durum.d(SANCAK, "hasar") + durum.ap() * durum.d(SANCAK, "apOrani");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, p, durum.blok(SANCAK, "yaricap"), 3)) {
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
		}
		if (v.bayrak != null) GorselEfekt.bitir(level, v.bayrak.gorsel, v.bayrak.konum);
		int sure = durum.tick(SANCAK, "sure");
		int gorsel = GorselEfekt.yer(level, STIL_SP_BAYRAK, p, Math.min(durum.blok(SANCAK, "auraYaricap"), 18), sure);
		v.bayrak = new Bayrak(p, level.getGameTime() + sure, gorsel);
		EkGorus.alan(Takimlar.takimi(oyuncu), p.add(0, 1.6, 0), durum.blok(SANCAK, "gorus"), Mac.oyunSuresi() + sure, false);
		GorselEfekt.patlama(level, STIL_SP_DARBE, p, durum.blok(SANCAK, "yaricap"), 8);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.8F, 1.3F);
	}

	// --- 4: Kıyamet ------------------------------------------------------------------------------------------------------

	private boolean kiyamet(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		// Tekrar basış: arazi yıkılır (0,75 sn sonra)
		if (v.duvar != null && !v.duvar.bittiMi()) {
			if (level.getGameTime() < v.rTekrar) return false;
			duvariYik(level, v);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1.5F, 0.6F);
			return false;
		}
		if (v.sicriyor) return false;
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, durum.blok(KIYAMET, "menzil") + 1.2,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && Katilim.sampiyonMu(e) && !(e instanceof Yapi));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok_genel"));
			return false;
		}
		int sure = Math.max(2, durum.tick(KIYAMET, "sicramaSure"));
		Vec3 varis = hedef.position();
		double hiz = Math.max(0.6, oyuncu.position().distanceTo(varis) / sure);
		v.sicriyor = true;
		Hareket.atil(oyuncu, varis, hiz, sure + 14, x -> indi(oyuncu, durum, v), null);
		Hareket.hizVer(oyuncu, oyuncu.getDeltaMovement().add(0, 0.5, 0));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.8F, 1.3F);
		return true;
	}

	private void indi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.sicriyor = false;
		if (!oyuncu.isAlive()) return;
		ServerLevel level = oyuncu.level();
		Vec3 m = oyuncu.position();
		double h = durum.d(KIYAMET, "hasar") + durum.bonusAd() * durum.d(KIYAMET, "bonusAdOrani");
		double r = durum.blok(KIYAMET, "yaricap");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 3)) {
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
		}
		// Halka: 255-445 birim arası → ortası
		double halka = (durum.blok(KIYAMET, "halkaIc") + durum.blok(KIYAMET, "halkaDis")) / 2;
		int sure = durum.tick(KIYAMET, "sure");
		duvariYik(level, v);
		v.duvar = GeciciDuvar.halka(level, m, halka, 3, Blocks.CALCITE.defaultBlockState(), sure);
		v.rTekrar = level.getGameTime() + durum.tick(KIYAMET, "tekrarGecikme");
		v.halkaGorsel = GorselEfekt.yer(level, STIL_SP_HALKA, m, halka, sure);
		GorselEfekt.patlama(level, STIL_SP_DARBE, m, r, 12);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0F, 0.7F);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 2.0F, 0.5F);
	}

	private static void duvariYik(ServerLevel level, Veri v) {
		if (v.duvar == null) return;
		if (!v.duvar.bittiMi()) GorselEfekt.bitir(level, v.halkaGorsel, Vec3.ZERO);
		GeciciDuvar.kir(v.duvar);
		v.duvar = null;
	}

	// --- Tick ------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		v.sonTick = simdi;
		v.pasifBekleme.values().removeIf(t -> t <= simdi);
		v.vurusOncesiCan.clear();
		if (v.qKalan >= 0 && v.qKalan-- == 0) darbeVur(oyuncu, durum, v);
		// Sıçrama engele takılıp zaman aşımına uğradıysa (varinca çağrılmaz) bulunduğu yere iner
		if (v.sicriyor && !Hareket.atiliyorMu(oyuncu)) indi(oyuncu, durum, v);
		if (v.bayrakKalan >= 0 && v.bayrakKalan-- == 0) sancakIndi(oyuncu, durum, v);
		if (v.bayrak != null && v.bayrak.bitis <= simdi) v.bayrak = null;
		sancakGorunumu(oyuncu, v.bayrak != null);
		if (v.duvar != null && v.duvar.bittiMi()) v.duvar = null;
		if (v.wBitis > simdi && Destek.kalkanKalan(oyuncu, KALKAN_ANAHTAR) <= 0) {
			v.wBitis = 0;
			GorselEfekt.bitir(level, v.wGorsel, oyuncu.position());
		}
		// Sancak pasifi ve aurası: saldırı hızı (aura ve pasif toplanır)
		if (simdi % 5 == 0 && durum.derece(SANCAK) > 0) {
			double sh = durum.d(SANCAK, "saldiriHizi");
			durum.statlar.geciciEkle("saldiriHizi", "sp_e_pasif", sh, 8, simdi);
			if (v.bayrak != null) {
				double r = durum.blok(SANCAK, "auraYaricap");
				List<LivingEntity> dostlar = new ArrayList<>(KitleKontrol.alandakiDostlar(oyuncu, v.bayrak.konum, r, 4));
				if (!dostlar.contains(oyuncu) && oyuncu.position().distanceTo(v.bayrak.konum) <= r) dostlar.add(oyuncu);
				for (LivingEntity e : dostlar) {
					Statlar st = Hasar.statlar(e);
					if (st != null) st.geciciEkle("saldiriHizi", "sp_e_aura", sh, 8, simdi);
				}
			}
		}
	}

	/** 3B model: sırt sancağının görünüşünü eşitler (yalnız değişince yazar; ağ trafiği yok). */
	private static void sancakGorunumu(ServerPlayer oyuncu, boolean dikili) {
		com.kuzencraft.sampiyonlar.champion.ModelBayraklari.ayarla(oyuncu, BAYRAK_SANCAK, dikili);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		sancakGorunumu(oyuncu, false);
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		ServerLevel level = oyuncu.level();
		if (v.bayrak != null) GorselEfekt.bitir(level, v.bayrak.gorsel, v.bayrak.konum);
		v.bayrak = null;
		v.bayrakKalan = -1;
		v.qKalan = -1;
		duvariYik(level, v);
		if (v.wBitis > level.getGameTime()) GorselEfekt.bitir(level, v.wGorsel, oyuncu.position());
		if (durum.statlar != null) {
			durum.statlar.geciciKaldir("sp_e_pasif");
			durum.statlar.geciciKaldir("sp_e_aura");
		}
	}

	/** Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). Dikili sancak ve kaya halkası kendi süresiyle kalır. */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		// Kıyamet sıçraması yarıda kaldı: varış çalışmaz (bayrak takılı kalsa dirilince üste inip halka dikerdi)
		v.sicriyor = false;
		// Bekleyen Ejder Darbesi ve uçan sancak
		v.qKalan = -1;
		v.bayrakKalan = -1;
		v.atilmaVurulan.clear();
		// Altın Kalkan görseli
		if (v.wBitis > oyuncu.level().getGameTime()) GorselEfekt.bitir(oyuncu.level(), v.wGorsel, oyuncu.position());
		v.wBitis = 0;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		int[] s = new int[4];
		// Sancak dikiliyken kalan süresi HUD'da
		if (v.bayrak != null && durum.statlar != null) s[SANCAK] = (int) Math.max(0, v.bayrak.bitis - simdiTahmini(v));
		return s;
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	public static Vec3 bayrak(PlayerState durum) {
		Veri v = durum.veri();
		return v.bayrak == null ? null : v.bayrak.konum;
	}

	public static int duvarBlokSayisi(PlayerState durum) {
		Veri v = durum.veri();
		return v.duvar == null ? 0 : v.duvar.blokSayisi();
	}

	public static boolean sicriyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.sicriyor;
	}
}
