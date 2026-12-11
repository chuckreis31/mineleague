package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Bag;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Yutma;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Yeminli Mızrak (Kalista esinli): her vuruşundan sonra seken, mızraklarını saplayıp koparan intikam ruhu. Parti 18; yemin
 * bağı ortak {@link Bag}'ı kullanır (gevşek, süresiz).
 * <ul>
 *   <li>Pasif – Seken Adım: normal vuruştan (ve 1'den) sonra yürüyorsan o yöne kısa atılma.</li>
 *   <li>Yemin: 4 tuşu, yeminli dostun yokken nişandaki dost şampiyonla kalıcı bağ kurar.</li>
 *   <li>1 – Hayalet Mızrak: düz delen mızrak; öldürürse sonrakine geçer, yükleri aktarır.</li>
 *   <li>2 – Gözcü Hayalet: pasif ruh damgası (sen ve yeminli dostun aynı hedefe vurunca azami canla büyü); etkin: uzağa
 *       görüş veren gözcü (2 şarj).</li>
 *   <li>3 – Ruh Sökümü: normal vuruş ve mızrak yükleri saplanır; basınca yüklü bütün rakiplerden mızraklar sökülür (hasar,
 *       yavaşlatma); öldürürse bekleme sıfırlanır.</li>
 *   <li>4 – Yemin Çağrısı: yeminli dostu yanına çeker, tutar; sonra nişana fırlatır, çarptığı yerde rakipleri havaya kaldırır.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → yeminli_mizrak}).
 */
@KayitSirasi(57)
@StilAraligi(18300)
public class YeminliMizrak extends Champion {
	// Görsel stiller (18300-18399; çizimleri istemcide client/efekt/stil/YeminliMizrakEfektleri)
	public static final int STIL_YM_MIZRAK = 18301;    // Hayalet Mızrak ve normal vuruş mızrağı (mermi)
	public static final int STIL_YM_YUK = 18302;       // saplanmış mızraklar (varlık; boyut = yük sayısı)
	public static final int STIL_YM_SOKUM = 18303;     // mızrak sökümü (patlama)
	public static final int STIL_YM_YEMIN = 18304;     // yemin bağı (bağ)
	public static final int STIL_YM_GOZCU = 18305;     // giden gözcü (mermi)
	public static final int STIL_YM_DEVRIYE = 18306;   // devriye noktası (yer)
	public static final int STIL_YM_DAMGA = 18307;     // ruh damgası patlaması (patlama)
	public static final int STIL_YM_CAGRI = 18308;     // çekilen dost (mermi) / fırlayan dostun izi
	public static final int STIL_YM_CARPMA = 18309;    // çağrı çarpması (patlama)

	private static final int MIZRAK = 0, GOZCU = 1, SOKUM = 2, CAGRI = 3;

	public YeminliMizrak() {
		super("yeminli_mizrak", "Kalista");
	}

	private static final class Yuk {
		int sayi;
		long bitis;
		int gorsel;
	}

	static final class Veri {
		UUID yeminli;
		Bag yemin;
		final Map<LivingEntity, Yuk> yukler = new IdentityHashMap<>();
		/** Ruh damgası: hedef → benim / dostumun damga bitişi, hedefin bekleme bitişi. */
		final Map<LivingEntity, Long> benim = new IdentityHashMap<>(), dostum = new IdentityHashMap<>(), damgaBekleme = new IdentityHashMap<>();
		int sarj = -1, sarjSayac;
		/** Çağrı: 0 yok, 1 dost tutuluyor. */
		int rAsama;
		long rBas, rBitis;
		LivingEntity rDost;
		boolean sokumBot;
		long botKarar;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Delici", "Gözcü", "Ciğerini Sök", "Ecelin Çağrısı"};
	}

	@Override
	public String rol() {
		return "Nişancı · Atılgan";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Üstün Denge",
				"Normal vuruşundan ya da Hayalet Mızrak'tan sonra yürüyorsan o yöne kısa bir atılma yaparsın (yana en uzak, hedefe doğru en kısa). "
						+ "4 tuşu, yeminli dostun yokken nişandaki dost şampiyonla kalıcı bir yemin bağı kurar."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"0,25 sn sonra düz bir mızrak fırlatırsın: ilk düşmana 10-270 (+%105 SG) fiziksel ve bir Ruh Sökümü yükü. Hedefi öldürürse yoluna devam eder "
						+ "ve hedefin yüklerini sonraki düşmana aktarır. (9 sn)",
				"Pasif: yemin bağın gerginken sen ve yeminli dostun 4 sn içinde aynı düşmana vurursanız azami canının %10-18'i kadar büyü "
						+ "(şampiyon olmayana en çok 100-200; aynı hedefe 10 sn'de bir). Etkin: baktığın yöne bir gözcü yollarsın; vardığı yerde 12 sn görüş verir. "
						+ "2 şarj (90-50 sn).",
				"Normal vuruşların ve Hayalet Mızrak düşmana mızrak saplar (4 sn). Basınca çevrendeki bütün yüklü düşmanlardan mızraklar sökülür: ilk mızrak "
						+ "5-45 (+%70 SG) (+%65 YG), her ek mızrak 7-35 (+%20-50 SG) (+%50 YG) fiziksel ve 2 sn %10-42 yavaşlatma. Bir hedef ölürse bekleme sıfırlanır, "
						+ "10-30 mana geri gelir. Epik canavarlara yarısı. (10-8 sn)",
				"Yeminli dostunu yanına çekip 4 sn'ye kadar tutarsın (hasar almaz, kitle kontrolleri silinir). Tekrar basınca nişanına fırlar (dostun eğilirse "
						+ "kendi baktığı yöne); süre dolarsa senin baktığın yöne. Çarptığı ilk rakip şampiyonda durur ve çevresindekileri 1-2 sn havaya kaldırır. (160-120 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case MIZRAK -> Nisan.cizgi(lolBlok(MIZRAK, "menzil"), lolBlok(MIZRAK, "genislik"));
			case GOZCU -> Nisan.yon(lolBlok(GOZCU, "menzil"));
			case SOKUM -> Nisan.cevre(lolBlok(SOKUM, "yaricap"));
			case CAGRI -> aktifSureler != null && aktifSureler[CAGRI] > 0 ? Nisan.alan(lolBlok(CAGRI, "atilma"), lolBlok(CAGRI, "carpma"))
					: aktifSureler != null && aktifSureler[CAGRI] < 0 ? Nisan.dost(lolBlok(CAGRI, "menzil")) : Nisan.YOK;
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case MIZRAK -> 9 * 20;
			case GOZCU -> 20;
			case SOKUM -> 9 * 20;
			case CAGRI -> 140 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == CAGRI && v.rAsama == 1;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		if (durum.statlar == null) return false;
		Veri v = durum.veri();
		return switch (slot) {
			case MIZRAK -> mizrak(oyuncu, durum, v);
			case GOZCU -> gozcu(oyuncu, durum, v);
			case SOKUM -> sokum(oyuncu, durum, v);
			case CAGRI -> cagri(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Ortak --------------------------------------------------------------------------------------------------------------

	private static boolean sampiyonMu(LivingEntity e) {
		return e instanceof ServerPlayer || e instanceof Kukla;
	}

	/** Yeminli dost (oyuncu ya da dost kukla; bu dünyadaysa), yoksa null. */
	static LivingEntity yeminli(ServerPlayer oyuncu, Veri v) {
		if (v.yeminli == null) return null;
		ServerPlayer p = oyuncu.level().getServer().getPlayerList().getPlayer(v.yeminli);
		if (p != null) return p.level() == oyuncu.level() ? p : null;
		return oyuncu.level().getEntity(v.yeminli) instanceof LivingEntity e ? e : null;
	}

	/** Yemin bağı gergin mi (iki uç menzilde)? */
	private static boolean bagli(Veri v) {
		return v.yemin != null && v.yemin.gergin();
	}

	// --- Pasif: Seken Adım ---------------------------------------------------------------------------------------------------

	/** Oyuncunun yürüme yönü (yatay, birim; yürümüyorsa null). Botun yönü xxa/zza'dan. */
	private static Vec3 yuruyusYonu(ServerPlayer oyuncu) {
		Vec3 y;
		if (oyuncu instanceof com.kuzencraft.sampiyonlar.mac.Bot) {
			double a = Math.toRadians(oyuncu.getYRot());
			Vec3 ileri = new Vec3(-Math.sin(a), 0, Math.cos(a)), sol = new Vec3(Math.cos(a), 0, Math.sin(a));
			y = sol.scale(oyuncu.xxa).add(ileri.scale(oyuncu.zza));
		} else {
			y = oyuncu.getLastClientMoveIntent();
		}
		y = new Vec3(y.x, 0, y.z);
		return y.lengthSqr() < 0.01 ? null : y.normalize();
	}

	/** Pasif atılma; @param mizrakSonrasi Hayalet Mızrak'tan sonra (300 birim, yönden bağımsız). */
	private void sek(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, boolean mizrakSonrasi) {
		if (!oyuncu.isAlive() || KitleKontrol.hareketKilitli(oyuncu) || Hareket.atiliyorMu(oyuncu) || Yutma.yutulduMu(oyuncu)) return;
		Vec3 yon = yuruyusYonu(oyuncu);
		if (yon == null) return;
		var ps = durum.statlar.veri.pasif;
		double birim;
		if (mizrakSonrasi || hedef == null) {
			birim = ps.d("qAtilma");
		} else {
			Vec3 hf = hedef.position().subtract(oyuncu.position());
			Vec3 h = new Vec3(hf.x, 0, hf.z);
			double cos = h.lengthSqr() < 1.0E-4 ? 0 : Math.max(-1, Math.min(1, h.normalize().dot(yon)));
			double teta = Math.acos(cos);
			birim = (ps.d("atilma") + ps.d("atilmaYan") * Math.sin(teta)) * ps.d("katsayi");
			if (cos < 0) birim = Math.max(birim, ps.d("geriEnAz"));
		}
		double mesafe = LolVeri.blok(birim);
		double hiz = LolVeri.blok(ps.d("hiz")) / 20;
		Vec3 nokta = oyuncu.position().add(yon.scale(mesafe));
		Hareket.atil(oyuncu, nokta, hiz, (int) Math.ceil(mesafe / hiz) + 3, null, null);
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		if (Yutma.yutulduMu(oyuncu)) return false;
		int gecikme = (int) Math.round(durum.statlar.veri.pasif.d("gecikme") * 20);
		Zamanlayici.sonra(oyuncu, Math.max(1, gecikme), () -> sek(oyuncu, durum, hedef, false));
		return true;
	}

	@Override
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		return STIL_YM_MIZRAK;
	}

	@Override
	public double saldiriGorselBoyutu(ServerPlayer oyuncu, PlayerState durum) {
		return 0.35;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (hedef instanceof Yapi || !hedef.isAlive()) return;
		Veri v = durum.veri();
		yukEkle(oyuncu, durum, v, hedef, 1);
		damga(oyuncu, durum, v, hedef, true);
	}

	// --- Ruh Sökümü yükleri --------------------------------------------------------------------------------------------------

	private void yukEkle(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity e, int n) {
		if (n <= 0 || !e.isAlive() || e instanceof Yapi) return;
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(SOKUM, "yukSure");
		Yuk y = v.yukler.computeIfAbsent(e, k -> new Yuk());
		y.sayi = Math.min(254, y.sayi + n);
		y.bitis = level.getGameTime() + sure;
		if (y.gorsel > 0) GorselEfekt.bitir(level, y.gorsel, e.position());
		y.gorsel = GorselEfekt.varlik(level, STIL_YM_YUK, e, y.sayi, sure);
	}

	private void yukSil(ServerLevel level, Veri v, LivingEntity e) {
		Yuk y = v.yukler.remove(e);
		if (y != null && y.gorsel > 0) GorselEfekt.bitir(level, y.gorsel, e.position());
	}

	/** Söküm hasarı (LoL, azaltma öncesi). */
	private static double sokumHasari(PlayerState durum, int yuk, LivingEntity e) {
		if (yuk <= 0) return 0;
		double ilk = durum.d(SOKUM, "hasar") + durum.ad() * durum.d(SOKUM, "adOrani") + durum.ap() * durum.d(SOKUM, "apOrani");
		double ek = durum.d(SOKUM, "ekHasar") + durum.ad() * durum.d(SOKUM, "ekAdOrani") + durum.ap() * durum.d(SOKUM, "ekApOrani");
		double h = ilk + (yuk - 1) * ek;
		if (e instanceof EpikCanavar) h *= durum.d(SOKUM, "epikOrani");
		return h;
	}

	// --- 1: Hayalet Mızrak ---------------------------------------------------------------------------------------------------

	private boolean mizrak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (Yutma.yutulduMu(oyuncu)) return false;
		Vec3 yon = oyuncu.getLookAngle();
		Zamanlayici.sonra(oyuncu, durum.tick(MIZRAK, "gecikme"), () -> {
			if (!oyuncu.isAlive()) return;
			ServerLevel level = oyuncu.level();
			double hasar = durum.d(MIZRAK, "hasar") + durum.ad() * durum.d(MIZRAK, "adOrani");
			int[] aktar = {0};
			Vec3 bas = Hedefleme.namlu(oyuncu, 0.6, 0.3, 0.2);
			Mermi.firlat(new Mermi(oyuncu, bas, yon, durum.blok(MIZRAK, "hiz") / 20, durum.blok(MIZRAK, "menzil"))
					.genislik(durum.blok(MIZRAK, "genislik") / 2 + 0.3)
					.maksIsabet(Integer.MAX_VALUE)
					.gorsel(STIL_YM_MIZRAK, 0.6F)
					.isabet((e, m) -> {
						if (e instanceof Yapi) {
							m.dur();
							return;
						}
						Yuk eski = v.yukler.get(e);
						int onceki = eski == null ? 0 : eski.sayi;
						Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
						GorselEfekt.patlama(level, STIL_YM_SOKUM, e.getBoundingBox().getCenter(), 0.6, 5);
						if (e.isAlive()) {
							yukEkle(oyuncu, durum, v, e, 1 + aktar[0]);
							damga(oyuncu, durum, v, e, true);
							m.dur();
						} else {
							aktar[0] += onceki; // öldürdü: mızrak yoluna devam eder, yükler sonrakine geçer
							yukSil(level, v, e);
						}
					}));
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
			sek(oyuncu, durum, null, true);
		});
		return true;
	}

	// --- 2: Gözcü Hayalet ----------------------------------------------------------------------------------------------------

	private int maksSarj(PlayerState durum) {
		return (int) Math.round(durum.d(GOZCU, "sarj"));
	}

	private boolean gozcu(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.sarj < 0) v.sarj = maksSarj(durum);
		if (v.sarj <= 0) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yeminli_mizrak.gozcu_yok", String.format("%.1f", v.sarjSayac / 20.0)));
			return false;
		}
		if (v.sarj == maksSarj(durum)) v.sarjSayac = durum.tick(GOZCU, "sarjYenileme");
		v.sarj--;
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		Zamanlayici.sonra(oyuncu, durum.tick(GOZCU, "gecikme"), () -> {
			ServerLevel level = oyuncu.level();
			double menzil = durum.blok(GOZCU, "menzil");
			Vec3 bas = oyuncu.position().add(0, 1.2, 0);
			Vec3 son = Hedefleme.isinSonu(oyuncu, bas, yon, menzil);
			Vec3 yer = Hedefleme.zemineOturt(level, son, 4);
			GorselEfekt.mermi(level, STIL_YM_GOZCU, bas, yer.add(0, 1, 0).subtract(bas), 1.2, bas.distanceTo(yer.add(0, 1, 0)), 0.6, null);
			int sure = durum.tick(GOZCU, "devriye");
			double gorus = durum.blok(GOZCU, "gorus");
			String takim = Takimlar.takimi(oyuncu);
			if (takim != null) EkGorus.alan(takim, yer.add(0, 1.2, 0), gorus, Mac.oyunSuresi() + sure, false);
			GorselEfekt.yer(level, STIL_YM_DEVRIYE, yer, gorus, sure);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM, SoundSource.PLAYERS, 0.8F, 0.7F);
		});
		return true;
	}

	/** Ruh damgası: @param benden Yeminli Mızrak'ın kendi isabeti mi (değilse yeminli dostun). */
	private void damga(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity e, boolean benden) {
		if (!bagli(v) || durum.derece(GOZCU) <= 0 || durum.statlar.derece[GOZCU] <= 0 || !e.isAlive() || e instanceof Yapi) return;
		long simdi = oyuncu.level().getGameTime();
		Long bek = v.damgaBekleme.get(e);
		if (bek != null && bek > simdi) return;
		(benden ? v.benim : v.dostum).put(e, simdi + durum.tick(GOZCU, "isaretSure"));
		Long obur = (benden ? v.dostum : v.benim).get(e);
		if (obur == null || obur < simdi) return;
		v.benim.remove(e);
		v.dostum.remove(e);
		v.damgaBekleme.put(e, simdi + durum.tick(GOZCU, "isaretBekleme"));
		double h = durum.d(GOZCU, "isaretHasar") * Hasar.lolCan(e);
		if (!sampiyonMu(e)) h = Math.min(h, durum.d(GOZCU, "isaretSinir"));
		Hasar.procHasar(oyuncu, e, h, Hasar.Tur.BUYU);
		GorselEfekt.patlama(oyuncu.level(), STIL_YM_DAMGA, e.getBoundingBox().getCenter(), 1.0, 9);
		oyuncu.level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2F, 0.8F);
	}

	/** Yeminli dostun normal vuruşu: ruh damgası. */
	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!(kaynak.getEntity() instanceof ServerPlayer saldiran) || saldiran == hedef) return;
		boolean normal = Hasar.otomatikAktif() || !Hasar.bizim() && !AbilityManager.ekHasarAktif();
		if (!normal || Hasar.procAktif()) return;
		for (ServerPlayer p : saldiran.level().players()) {
			if (p == saldiran) continue;
			PlayerState d = AbilityManager.durumVarsa(p, this);
			if (d == null || d.statlar == null) continue;
			Veri v = d.veri();
			if (!saldiran.getUUID().equals(v.yeminli) || !KitleKontrol.dusmanMi(p, hedef)) continue;
			damga(p, d, v, hedef, false);
		}
	}

	// --- 3: Ruh Sökümü -------------------------------------------------------------------------------------------------------

	/** Menzildeki yüklü düşmanlar. */
	private List<LivingEntity> yukluler(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		List<LivingEntity> l = new ArrayList<>();
		long simdi = oyuncu.level().getGameTime();
		double r = durum.blok(SOKUM, "yaricap");
		for (var g : v.yukler.entrySet()) {
			LivingEntity e = g.getKey();
			if (g.getValue().bitis < simdi || !e.isAlive() || e.level() != oyuncu.level() || e.distanceToSqr(oyuncu) > r * r) continue;
			if (!KitleKontrol.dusmanMi(oyuncu, e)) continue;
			l.add(e);
		}
		return l;
	}

	/** Bot: söküm ancak bir hedefi öldürecekse ya da bir şampiyonda 5+ yük varken ya da yükler bitmek üzereyken. */
	private boolean botSokumUygun(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		long simdi = oyuncu.level().getGameTime();
		for (LivingEntity e : yukluler(oyuncu, durum, v)) {
			Yuk y = v.yukler.get(e);
			double h = Hasar.sonMiktar(oyuncu, e, sokumHasari(durum, y.sayi, e), Hasar.Tur.FIZIKSEL);
			if (Hasar.lolCan(e, e.getHealth() + e.getAbsorptionAmount()) <= h) return true;
			if (sampiyonMu(e) && (y.sayi >= 5 || y.bitis - simdi < 12 && y.sayi >= 2)) return true;
		}
		return false;
	}

	private boolean sokum(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (yukluler(oyuncu, durum, v).isEmpty()) return false;
		if (oyuncu instanceof com.kuzencraft.sampiyonlar.mac.Bot && !botSokumUygun(oyuncu, durum, v)) return false;
		Zamanlayici.sonra(oyuncu, durum.tick(SOKUM, "gecikme"), () -> {
			if (!oyuncu.isAlive()) return;
			ServerLevel level = oyuncu.level();
			boolean oldurdu = false;
			double yavas = durum.d(SOKUM, "yavas") + durum.ap() * durum.d(SOKUM, "yavasApOrani");
			for (LivingEntity e : yukluler(oyuncu, durum, v)) {
				Yuk y = v.yukler.get(e);
				double h = sokumHasari(durum, y.sayi, e);
				yukSil(level, v, e);
				Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
				GorselEfekt.patlama(level, STIL_YM_SOKUM, e.getBoundingBox().getCenter(), 0.9, 8);
				if (e.isAlive()) KitleKontrol.yavaslat(e, durum.tick(SOKUM, "yavasSure"), yavas);
				else oldurdu = true;
			}
			if (oldurdu) {
				durum.sayaclar[SOKUM] = 0;
				durum.statlar.mana = Math.min(durum.statlar.maxMana(), durum.statlar.mana + durum.d(SOKUM, "manaIade"));
			}
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.0F, 0.8F);
		});
		return true;
	}

	// --- Yemin ve 4: Yemin Çağrısı -------------------------------------------------------------------------------------------

	/** Yemin bağı kurar (dost şampiyon, kendisi değil). */
	private boolean yeminEt(ServerPlayer oyuncu, Veri v, LivingEntity dost) {
		if (dost == null || dost == oyuncu || !sampiyonMu(dost) || !KitleKontrol.dostMu(oyuncu, dost)) return false;
		v.yeminli = dost.getUUID();
		if (v.yemin != null) v.yemin.kes();
		v.yemin = null;
		yeminiGer(oyuncu, AbilityManager.durumVarsa(oyuncu, this), v);
		oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yeminli_mizrak.yemin", dost.getDisplayName()));
		if (dost instanceof ServerPlayer dp) dp.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yeminli_mizrak.yeminli", oyuncu.getDisplayName()));
		oyuncu.level().playSound(null, dost.getX(), dost.getY(), dost.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	/** Bağ kopmuşsa (biri öldü, dünya değişti) ikisi de uygunken yeniden kurar. */
	private void yeminiGer(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum == null || durum.statlar == null || v.yemin != null && v.yemin.aktif()) return;
		LivingEntity dost = yeminli(oyuncu, v);
		if (dost == null || !dost.isAlive() || dost.isSpectator() || !oyuncu.isAlive() || oyuncu.isSpectator()) return;
		if (dost instanceof ServerPlayer dp && Mac.oluMu(dp) || Mac.oluMu(oyuncu)) return;
		v.yemin = Bag.kur(oyuncu, dost, LolVeri.blok(durum.statlar.veri.pasif.d("bag")), 0, STIL_YM_YEMIN, 0.08).gevsek();
	}

	private boolean cagri(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		LivingEntity dost = yeminli(oyuncu, v);
		if (v.yeminli == null) {
			yeminEt(oyuncu, v, Hedefleme.nisanAlinanDost(oyuncu, durum.blok(CAGRI, "menzil") + 1));
			return false; // yemin bedelsiz
		}
		if (v.rAsama == 1) {
			if (level.getGameTime() < v.rBas + durum.tick(CAGRI, "cekme")) return false;
			Vec3 nokta = Hedefleme.yereNisan(oyuncu, durum.blok(CAGRI, "atilma"));
			firlat(oyuncu, durum, v, nokta);
			return false;
		}
		if (dost == null || !dost.isAlive() || dost instanceof ServerPlayer dp && Mac.oluMu(dp) || dost.distanceTo(oyuncu) > durum.blok(CAGRI, "menzil")) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yeminli_mizrak.uzak"));
			return false;
		}
		if (Yutma.yutulduMu(dost) || Yutma.icindeki(oyuncu) != null) return false;
		Vec3 eski = dost.getBoundingBox().getCenter();
		KitleKontrol.arindir(dost);
		Hareket.durdur(dost);
		Yutma.yut(oyuncu, dost, durum.tick(CAGRI, "tutma") + 2, false);
		v.rAsama = 1;
		v.rDost = dost;
		v.rBas = level.getGameTime();
		v.rBitis = v.rBas + durum.tick(CAGRI, "tutma");
		Vec3 ben = oyuncu.getBoundingBox().getCenter();
		GorselEfekt.mermi(level, STIL_YM_CAGRI, eski, ben.subtract(eski), Math.max(0.6, eski.distanceTo(ben) / Math.max(1, durum.tick(CAGRI, "cekme"))),
				eski.distanceTo(ben), 0.8, null);
		if (dost instanceof ServerPlayer dp) dp.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yeminli_mizrak.tutuldu"));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 0.8F, 1.6F);
		return true;
	}

	/** Tutulan dostu {@code nokta}ya fırlatır; ilk rakip şampiyonda durur, çevreyi havaya kaldırır. */
	private void firlat(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 nokta) {
		LivingEntity dost = v.rDost;
		v.rAsama = 0;
		v.rDost = null;
		if (dost == null || !dost.isAlive()) return;
		ServerLevel level = oyuncu.level();
		Yutma.cikar(dost, oyuncu.position());
		Vec3 fark = nokta.subtract(dost.position());
		Vec3 duz = new Vec3(fark.x, 0, fark.z);
		double enCok = durum.blok(CAGRI, "atilma");
		if (duz.lengthSqr() < 1.0E-4) duz = Hedefleme.duzBakis(oyuncu);
		if (duz.length() > enCok) duz = duz.normalize().scale(enCok);
		Vec3 hedef = dost.position().add(duz);
		double hiz = durum.blok(CAGRI, "atilmaHiz") / 20;
		boolean[] carpti = {false};
		Hareket.atil(dost, hedef, hiz, (int) Math.ceil(duz.length() / hiz) + 4, son -> {
			if (!carpti[0]) carp(oyuncu, durum, dost);
			carpti[0] = true;
		}, konum -> {
			if (carpti[0]) return;
			GorselEfekt.patlama(level, STIL_YM_CAGRI, konum.add(0, 1, 0), 0.5, 4);
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, konum, 1.3, 2.5)) {
				if (!sampiyonMu(e)) continue;
				carpti[0] = true;
				Hareket.durdur(dost);
				carp(oyuncu, durum, dost);
				return;
			}
		});
		level.playSound(null, dost.getX(), dost.getY(), dost.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.6F, 1.4F);
	}

	private void carp(ServerPlayer oyuncu, PlayerState durum, LivingEntity dost) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(CAGRI, "carpma");
		int hava = durum.tick(CAGRI, "hava");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, dost.position(), r, 3)) {
			if (e instanceof Yapi) continue;
			KitleKontrol.havayaKaldir(e, hava, 1.2);
			Vec3 f = new Vec3(e.getX() - dost.getX(), 0, e.getZ() - dost.getZ());
			Vec3 y = f.lengthSqr() < 1.0E-4 ? Hedefleme.duzBakis(dost) : f.normalize();
			Hareket.zorlaHiz(e, new Vec3(y.x * 0.25, e.getDeltaMovement().y, y.z * 0.25));
		}
		GorselEfekt.patlama(level, STIL_YM_CARPMA, dost.position().add(0, 0.3, 0), r, 12);
		level.playSound(null, dost.getX(), dost.getY(), dost.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6F, 0.6F);
	}

	// --- Tick / HUD ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		// Gözcü şarjı
		if (v.sarj < 0) v.sarj = maksSarj(durum);
		if (v.sarj < maksSarj(durum) && --v.sarjSayac <= 0) {
			v.sarj++;
			v.sarjSayac = durum.tick(GOZCU, "sarjYenileme");
		}
		// Süresi biten yükler ve damgalar
		if (!v.yukler.isEmpty()) {
			for (var g : new ArrayList<>(v.yukler.entrySet())) {
				if (g.getValue().bitis < simdi || !g.getKey().isAlive()) yukSil(level, v, g.getKey());
			}
		}
		if (simdi % 40 == 0) {
			v.benim.values().removeIf(t -> t < simdi);
			v.dostum.values().removeIf(t -> t < simdi);
			v.damgaBekleme.values().removeIf(t -> t < simdi);
		}
		// Yemin bağı: kopmuşsa (ölüm, dünya) yeniden ger; bot en yakın dost şampiyonla yemin eder
		if (v.yeminli == null && oyuncu instanceof com.kuzencraft.sampiyonlar.mac.Bot && simdi % 20 == 0) {
			ServerPlayer en = null;
			for (ServerPlayer p : level.players()) {
				if (p == oyuncu || !p.isAlive() || p.isSpectator() || !KitleKontrol.dostMu(oyuncu, p)) continue;
				if (p.distanceTo(oyuncu) > 30) continue;
				if (en == null || p.distanceToSqr(oyuncu) < en.distanceToSqr(oyuncu)) en = p;
			}
			if (en != null) yeminEt(oyuncu, v, en);
		}
		if (v.yeminli != null && simdi % 10 == 0) yeminiGer(oyuncu, durum, v);
		// Çağrı: tutma süresi biter ya da dost eğilirse fırlar
		if (v.rAsama == 1) {
			LivingEntity dost = v.rDost;
			if (dost == null || !dost.isAlive() || !Yutma.yutulduMu(dost)) {
				v.rAsama = 0;
				v.rDost = null;
			} else if (simdi >= v.rBas + durum.tick(CAGRI, "cekme")) {
				boolean bot = oyuncu instanceof com.kuzencraft.sampiyonlar.mac.Bot;
				if (dost instanceof ServerPlayer dp && !(dp instanceof com.kuzencraft.sampiyonlar.mac.Bot) && dp.getLastClientInput().shift()) {
					firlat(oyuncu, durum, v, dost.position().add(Hedefleme.duzBakis(dost).scale(durum.blok(CAGRI, "atilma"))));
				} else if (simdi >= v.rBitis) {
					firlat(oyuncu, durum, v, oyuncu.position().add(Hedefleme.duzBakis(oyuncu).scale(durum.blok(CAGRI, "atilma"))));
				} else if (bot) {
					LivingEntity hedef = enYakinRakip(oyuncu, durum.blok(CAGRI, "atilma"));
					if (hedef != null) firlat(oyuncu, durum, v, hedef.position());
				}
			}
		}
		// Bot: yeminli dost tehlikedeyse ya da yanında rakip varken çağrı
		if (oyuncu instanceof com.kuzencraft.sampiyonlar.mac.Bot && v.rAsama == 0 && simdi >= v.botKarar && durum.statlar.derece[CAGRI] > 0
				&& durum.sayaclar[CAGRI] <= 0) {
			v.botKarar = simdi + 20;
			LivingEntity dost = yeminli(oyuncu, v);
			if (dost != null && dost.isAlive() && dost.distanceTo(oyuncu) <= durum.blok(CAGRI, "menzil") * 0.9
					&& (dost.getHealth() < dost.getMaxHealth() * 0.25 || enYakinRakip(oyuncu, durum.blok(CAGRI, "atilma") * 0.7) != null
							&& dost.getHealth() > dost.getMaxHealth() * 0.5)) {
				AbilityManager.useAbility(oyuncu, new YetenekKullanPayload(CAGRI, 0, 0));
			}
		}
	}

	private static LivingEntity enYakinRakip(ServerPlayer oyuncu, double r) {
		LivingEntity en = null;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 6)) {
			if (!sampiyonMu(e)) continue;
			if (en == null || e.distanceToSqr(oyuncu) < en.distanceToSqr(oyuncu)) en = e;
		}
		return en;
	}

	private void sifirla(ServerPlayer oyuncu, Veri v) {
		ServerLevel level = oyuncu.level();
		for (LivingEntity e : new ArrayList<>(v.yukler.keySet())) yukSil(level, v, e);
		v.benim.clear();
		v.dostum.clear();
		if (v.rAsama == 1 && v.rDost != null && Yutma.yutulduMu(v.rDost)) Yutma.cikar(v.rDost, oyuncu.position());
		v.rAsama = 0;
		v.rDost = null;
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		sifirla(oyuncu, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		Zamanlayici.temizle(oyuncu);
		sifirla(oyuncu, v);
		if (v.yemin != null) v.yemin.kes();
		v.yemin = null;
		v.yeminli = null;
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.sarj < 0 ? maksSarj(durum) : v.sarj;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.yeminli_mizrak", yuk);
	}

	/** 4. yuva: 1 = dost tutuluyor (fırlatma göstergesi), −1 = yeminli dost yok (yemin göstergesi). */
	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, Math.max(0, v.sarj) == 0 ? v.sarjSayac : 0, 0, v.rAsama == 1 ? 1 : v.yeminli == null ? -1 : 0};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static int yuk(PlayerState durum, LivingEntity e) {
		Veri v = durum.veri();
		Yuk y = v.yukler.get(e);
		return y == null ? 0 : y.sayi;
	}

	public static UUID yeminli(PlayerState durum) {
		Veri v = durum.veri();
		return v.yeminli;
	}

	public static Bag yeminBagi(PlayerState durum) {
		Veri v = durum.veri();
		return v.yemin;
	}

	public static int cagriAsamasi(PlayerState durum) {
		Veri v = durum.veri();
		return v.rAsama;
	}

	/** Testte yeminli dostun {@code e}'ye normal vuruşunu sayar (ruh damgası; kukla dost vuramadığı için). */
	public void testDostVurdu(ServerPlayer oyuncu, LivingEntity e) {
		PlayerState d = AbilityManager.durumVarsa(oyuncu, this);
		if (d != null) damga(oyuncu, d, d.veri(), e, false);
	}

	/** Testte yemini doğrudan kurar. */
	public boolean yeminKur(ServerPlayer oyuncu, LivingEntity dost) {
		PlayerState d = AbilityManager.durumVarsa(oyuncu, this);
		return d != null && yeminEt(oyuncu, d.veri(), dost);
	}
}
