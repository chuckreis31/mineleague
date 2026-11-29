package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Yutma;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Nehir Oburu (Nehir Oburu esinli): nehir yatağında yaşayan, yosun bıyıklı, şapkalı dev bir yayın balığı-kurbağa; pazarlığı
 * sever, karnı hiç doymaz.
 * <ul>
 *   <li>Pasif – Edinilmiş Tat: vuruşları ve Dil Kamçısı ek büyü hasarı verir ve düşman şampiyonlara yük koyar (en çok 3).</li>
 *   <li>1 – Dil Kamçısı: dilini fırlatır: hasar, yavaşlatma; şampiyona değerse iyileşir; 3 yüklü hedefi sersemletir.</li>
 *   <li>2 – Derinlere Dalış: kısa kanaldan sonra uzak bir noktaya dalar: hasar ve havaya kaldırma; şampiyona değerse
 *       bekleme ve mana iadesi.</li>
 *   <li>3 – Kalın Deri: aldığı hasarın bir kısmı gri can olur; bir süre hasar almazsa gri can iyileşmeye döner. Basınca
 *       gri can kalkana döner.</li>
 *   <li>4 – Yutma: dostu korumak için ya da 3 yüklü düşmanı yutar (yutulan hedef alınamaz, görünmez); dost kalkan alır,
 *       düşman tükürülürken hasar alır.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → nehir_oburu}). Dil Kamçısı rüzgar duvarına takılır; yutma ortak
 * {@link Yutma} ile.
 */
@KayitSirasi(51)
@StilAraligi(16400)
public class NehirOburu extends Champion {
	// Görsel stiller (16400-16499; çizimleri istemcide client/efekt/stil/NehirOburuEfektleri)
	public static final int STIL_NO_DIL = 16401;        // Dil Kamçısı: pembe dil ucu, arkasında sümük izi (mermi)
	public static final int STIL_NO_DALIS = 16402;      // Derinlere Dalış: iniş yerinde dalgalanan su halkası (yer)
	public static final int STIL_NO_SICRAMA = 16403;    // Derinlere Dalış inişi: su sıçraması (patlama, boyut = yarıçap)
	public static final int STIL_NO_YIGIN = 16404;      // Edinilmiş Tat: hedefin üstünde yük kadar damla (varlık, boyut = yük)
	public static final int STIL_NO_YUTMA = 16405;      // Yutma: Obur'un karnında dönen kabarcıklar (varlık)
	public static final int STIL_NO_KALKAN = 16406;     // Kalın Deri kalkanı: gri-yeşil pullu kabuk (varlık)
	public static final int STIL_NO_ISABET = 16407;     // yeşil salya sıçraması (patlama)

	private static final int DIL = 0, DALIS = 1, DERI = 2, YUTMA = 3;
	/** 3B model özel klipleri ({@code ModelAnimasyon.OZEL + n}; istemcide NehirOburuModeli): tükürme, dalıştan çıkış. */
	private static final int ANIM_TUKURME = 0, ANIM_CIKIS = 1;

	public NehirOburu() {
		super("nehir_oburu", "Nehir Oburu");
	}

	static final class Yigin {
		int sayi;
		long bitis;
		int gorsel;
	}

	static final class Veri {
		final Map<LivingEntity, Yigin> yiginlar = new HashMap<>();
		double gri;
		long sonHasar;
		int iyilesmeSayac;
		Vec3 dalisNokta;
		int dalisGorsel;
		LivingEntity yutulan;
		boolean yutulanDusman;
		long yutmaBaslangic, yutmaBitis;
		int yutmaGorsel, yutmaKalan;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Çamur Dil Şaklağı", "Dere Yatağı Dalışı", "Kalın Yağ Tabakası", "Bir Lokmada Yut"};
	}

	@Override
	public String rol() {
		return "Destek · Tank";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Baharatlama",
				"Vuruşların ve Çamur Dil Şaklağı 5-60 (+bonus canının %4'ü) ek büyü verir ve düşman şampiyonlara 1 yük koyar (en çok 3, "
						+ "5 sn). 3 yüklü hedefi Çamur Dil Şaklağı sersemletir, Bir Lokmada Yut onu yutabilir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Dilini fırlatırsın: ilk düşman 75-255 (+%100 YG) büyü (+Baharatlama) alır ve 2 sn %50 yavaşlar. Şampiyona "
						+ "değerse 10-50 (+eksik canının %5-7'si) iyileşirsin; 3 yüklüyse 1,5 sn sersemler. (7-5 sn)",
				"1,35 sn kıpırdamadan dalarsın, sonra nişan aldığın yere çıkarsın: çevredekiler 100-240 (+%150 YG) büyü alır ve 1 sn "
						+ "havaya kalkar. Şampiyona değerse beklemenin %40-50'si ve mananın %40'ı geri gelir. (21-17 sn)",
				"Aldığın hasarın %15-47'si gri can olur (yakında 2 rakip şampiyon varken %42-50). 4 sn hasar almazsan gri can "
						+ "iyileşmeye döner (%60-100). Basınca gri can 2,5 sn kalkana döner. (3 sn)",
				"Nişangahtaki dostu ya da 3 yüklü düşmanı 3 sn'ye kadar yutarsın (hedef alınamaz, görünmez). Dost: 650-950 (+%100 YG) "
						+ "sönen kalkan, sen 3 sn %60 hızlanırsın. Düşman: %40 yavaşlarsın; 1 sn sonra tekrar basınca ya da süre "
						+ "bitince tükürürsün: 100-400 (+azami canının %15'i) büyü. (120-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		if (slot == YUTMA && aktifSureler != null && aktifSureler[YUTMA] > 0) return Nisan.YOK; // tükür
		return switch (slot) {
			case DIL -> Nisan.cizgi(lolBlok(DIL, "menzil"), lolBlok(DIL, "genislik"));
			case DALIS -> Nisan.alan(lolBlok(DALIS, "menzil"), lolBlok(DALIS, "yaricap"));
			case YUTMA -> Nisan.hedef(lolBlok(YUTMA, "menzil") + 1);
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case DIL -> 7 * 20;
			case DALIS -> 21 * 20;
			case DERI -> 3 * 20;
			case YUTMA -> 120 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == YUTMA && v.yutulan != null;
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). W dalış. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == DALIS;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case DIL -> dilKamcisi(oyuncu, durum, v);
			case DALIS -> dalis(oyuncu, durum, v);
			case DERI -> kalinDeri(oyuncu, durum, v);
			case YUTMA -> yutma(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Edinilmiş Tat ------------------------------------------------------------------------------------------------

	private static boolean sampiyon(LivingEntity e) {
		return e instanceof ServerPlayer || e instanceof Kukla;
	}

	private static double pasifHasar(PlayerState durum) {
		var p = durum.statlar.veri.pasif;
		double bonusCan = durum.statlar.bonusCan();
		return LolVeri.seviyeArasi(p.d("hasar", 1), p.d("hasar", 2), durum.statlar.seviye) + bonusCan * p.d("bonusCanOrani")
				+ durum.ap() * p.d("apBonusCan") * bonusCan / 100;
	}

	private static int yigin(Veri v, LivingEntity e) {
		Yigin y = v.yiginlar.get(e);
		return y == null ? 0 : y.sayi;
	}

	private void yiginEkle(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity e) {
		if (!sampiyon(e) || !e.isAlive()) return;
		var p = durum.statlar.veri.pasif;
		ServerLevel level = oyuncu.level();
		Yigin y = v.yiginlar.computeIfAbsent(e, x -> new Yigin());
		y.sayi = Math.min((int) p.d("yiginEnCok"), y.sayi + 1);
		int sure = (int) Math.round(p.d("sure") * 20);
		y.bitis = level.getGameTime() + sure;
		GorselEfekt.bitir(level, y.gorsel, e.position());
		y.gorsel = GorselEfekt.varlik(level, STIL_NO_YIGIN, e, y.sayi, sure + 30);
	}

	private void yiginTuket(ServerLevel level, Veri v, LivingEntity e) {
		Yigin y = v.yiginlar.remove(e);
		if (y != null) GorselEfekt.bitir(level, y.gorsel, e.position());
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null || hedef instanceof Yapi) return;
		Veri v = durum.veri();
		Hasar.procHasar(oyuncu, hedef, pasifHasar(durum), Hasar.Tur.BUYU);
		yiginEkle(oyuncu, durum, v, hedef);
	}

	private void yiginTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.yiginlar.isEmpty()) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		int dusme = (int) Math.round(durum.statlar.veri.pasif.d("dusme") * 20);
		for (Iterator<Map.Entry<LivingEntity, Yigin>> it = v.yiginlar.entrySet().iterator(); it.hasNext();) {
			var g = it.next();
			Yigin y = g.getValue();
			if (!g.getKey().isAlive()) {
				GorselEfekt.bitir(level, y.gorsel, g.getKey().position());
				it.remove();
				continue;
			}
			// LoL: süre bitince yükler 0,67 sn'de bir teker teker düşer
			if (y.bitis <= simdi) {
				y.sayi--;
				y.bitis = simdi + dusme;
				GorselEfekt.bitir(level, y.gorsel, g.getKey().position());
				if (y.sayi <= 0) it.remove();
				else y.gorsel = GorselEfekt.varlik(level, STIL_NO_YIGIN, g.getKey(), y.sayi, dusme + 2);
			}
		}
	}

	// --- 1: Dil Kamçısı ------------------------------------------------------------------------------------------------------

	private boolean dilKamcisi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar == null) return false;
		ServerLevel level = oyuncu.level();
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.5, 0).add(bakis.scale(0.6));
		double hasar = durum.d(DIL, "hasar") + durum.ap() * durum.d(DIL, "apOrani");
		Mermi.firlat(new Mermi(oyuncu, bas, bakis, durum.blok(DIL, "hiz") / 20, durum.blok(DIL, "menzil"))
				.maksIsabet(1)
				.genislik(durum.blok(DIL, "genislik") / 2)
				.gorsel(STIL_NO_DIL, 0.6F)
				.isabet((h, m) -> {
					boolean sersem = sampiyon(h) && yigin(v, h) >= (int) durum.statlar.veri.pasif.d("yiginEnCok");
					Hasar.yetenek(oyuncu, h, hasar, Hasar.Tur.BUYU);
					Hasar.procHasar(oyuncu, h, pasifHasar(durum), Hasar.Tur.BUYU); // LoL: ayrı bir hasar örneği
					GorselEfekt.patlama(level, STIL_NO_ISABET, h.position().add(0, h.getBbHeight() * 0.6, 0), 1.2, 8);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.SLIME_ATTACK, SoundSource.PLAYERS, 1.5F, 0.6F);
					if (sampiyon(h)) {
						float eksik = oyuncu.getMaxHealth() - oyuncu.getHealth();
						Destek.iyilestir(oyuncu, (float) (durum.d(DIL, "iyilestirme") + eksik * durum.d(DIL, "eksikCan")));
					}
					if (!h.isAlive()) return;
					KitleKontrol.yavaslat(h, durum.tick(DIL, "yavasSure"), durum.d(DIL, "yavas"));
					if (sersem) {
						yiginTuket(level, v, h);
						KitleKontrol.sersemlet(h, durum.tick(DIL, "sersem"));
					} else {
						yiginEkle(oyuncu, durum, v, h);
					}
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FROG_TONGUE, SoundSource.PLAYERS, 2.0F, 0.6F);
		return true;
	}

	// --- 2: Derinlere Dalış --------------------------------------------------------------------------------------------------

	private boolean dalis(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 nokta = Hedefleme.yereNisan(oyuncu, durum.blok(DALIS, "menzil"));
		if (nokta == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yere_nisan", Ceviri.yetenekAdi(this, DALIS)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		int kanal = durum.tick(DALIS, "kanal");
		v.dalisNokta = nokta;
		v.dalisGorsel = GorselEfekt.yer(level, STIL_NO_DALIS, nokta, durum.blok(DALIS, "yaricap"), kanal + 2);
		Kanal.baslat(oyuncu, kanal, true, null, () -> dalisInis(oyuncu, durum, v),
				() -> {
					GorselEfekt.bitir(level, v.dalisGorsel, nokta);
					ModelAnimasyon.dur(oyuncu, DALIS); // 3B model: kesilen dalış yerin altında kalmasın
				});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.5F, 0.6F);
		return true;
	}

	private void dalisInis(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 n = v.dalisNokta;
		if (n == null || !oyuncu.isAlive()) return;
		v.dalisNokta = null;
		ServerLevel level = oyuncu.level();
		Hareket.isinlanNoktaya(oyuncu, n); // yere bağlıysa yerinde kalır
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_CIKIS, 0); // 3B model: yerden fışkırma klibi
		double r = durum.blok(DALIS, "yaricap");
		double hasar = durum.d(DALIS, "hasar") + durum.ap() * durum.d(DALIS, "apOrani");
		int hava = durum.tick(DALIS, "hava");
		boolean sampiyonaDegdi = false;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, n, r, 3)) {
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			if (e.isAlive()) KitleKontrol.havayaKaldir(e, hava, 1.4);
			if (sampiyon(e)) sampiyonaDegdi = true;
		}
		if (sampiyonaDegdi) {
			durum.sayaclar[DALIS] = Math.max(0, durum.sayaclar[DALIS] - (int) Math.round(durum.maksSayaclar[DALIS] * durum.d(DALIS, "iade")));
			if (durum.statlar != null) {
				durum.statlar.mana = Math.min(durum.statlar.maxMana(), durum.statlar.mana + durum.d(DALIS, "mana") * durum.d(DALIS, "manaIade"));
			}
		}
		GorselEfekt.patlama(level, STIL_NO_SICRAMA, n, r, 14);
		level.playSound(null, n.x, n.y, n.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 2.0F, 0.6F);
		level.playSound(null, n.x, n.y, n.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
	}

	// --- 3: Kalın Deri -------------------------------------------------------------------------------------------------------

	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!(hedef instanceof ServerPlayer p) || hasar <= 0) return;
		PlayerState durum = AbilityManager.durumVarsa(p, this);
		if (durum == null || durum.statlar == null || durum.statlar.derece[DERI] <= 0) return;
		Veri v = durum.veri();
		v.sonHasar = p.level().getGameTime();
		double oran = yakinRakip(p, durum) >= 2 ? durum.d(DERI, "yakinDepo") : durum.d(DERI, "depo");
		v.gri = Math.min(p.getMaxHealth() * durum.d(DERI, "sinir"), v.gri + hasar * oran);
	}

	/** Gri can artışı için yakındaki görünen rakip şampiyon sayısı (LoL: ölüler de sayılır; burada yaşayanlar). */
	private static int yakinRakip(ServerPlayer p, PlayerState durum) {
		double r = durum.blok(DERI, "yakinMenzil");
		int n = 0;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, p.position(), r, 20)) if (sampiyon(e)) n++;
		return n;
	}

	private boolean kalinDeri(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.gri <= 0.5) return false;
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(DERI, "kalkanSure");
		Destek.kalkan(oyuncu, (float) v.gri, sure, "no_e");
		v.gri = 0;
		GorselEfekt.varlik(level, STIL_NO_KALKAN, oyuncu, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARMOR_EQUIP_TURTLE.value(), SoundSource.PLAYERS, 1.5F, 0.6F);
		return true;
	}

	private void griTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.gri <= 0) return;
		long simdi = oyuncu.level().getGameTime();
		// E beklemedeyken ya da son hasardan 4 sn geçmeden iyileşmeye dönmez
		if (durum.sayaclar[DERI] > 0 || simdi - v.sonHasar < durum.tick(DERI, "hasarsiz")) {
			v.iyilesmeSayac = 0;
			return;
		}
		int aralik = Math.max(1, (int) Math.round(durum.d(DERI, "iyilesmeAralik") * 20));
		if (v.iyilesmeSayac++ % aralik != 0) return;
		var j = durum.statlar.veri.yetenek(DERI).dizi("donusum");
		double donusum = LolVeri.seviyeArasi(j.get(0).getAsDouble(), j.get(1).getAsDouble(), durum.statlar.seviye);
		double parca = Math.min(v.gri, oyuncu.getMaxHealth() * durum.d(DERI, "iyilesmeOrani"));
		v.gri -= parca;
		Destek.iyilestir(oyuncu, (float) (parca * donusum));
	}

	// --- 4: Yutma ------------------------------------------------------------------------------------------------------------

	private boolean yutma(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (v.yutulan != null) {
			// Tekrar basış: 1 sn geçtiyse tükür (bekleme zaten başladı)
			if (simdi - v.yutmaBaslangic >= durum.tick(YUTMA, "tukurmeEnAz")) tukur(oyuncu, durum, v);
			return false;
		}
		if (Yutma.yutulduMu(oyuncu)) return false;
		int enCok = (int) durum.statlar.veri.pasif.d("yiginEnCok");
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, durum.blok(YUTMA, "menzil") + 1.0, e -> e != oyuncu && sampiyon(e)
				&& !Yutma.yutulduMu(e) && (KitleKontrol.dostMu(oyuncu, e) || KitleKontrol.dusmanMi(oyuncu, e) && yigin(v, e) >= enCok));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.hedef_yok", Ceviri.yetenekAdi(this, YUTMA)));
			return false;
		}
		int sure = durum.tick(YUTMA, "sure");
		boolean dusman = !KitleKontrol.dostMu(oyuncu, hedef);
		if (dusman) {
			yiginTuket(level, v, hedef);
			KitleKontrol.yavaslat(oyuncu, sure, durum.d(YUTMA, "yavas"));
		} else if (durum.statlar != null) {
			durum.statlar.geciciEkle("hareket", "no_r", durum.d(YUTMA, "hareket"), sure, simdi);
		}
		Yutma.yut(oyuncu, hedef, sure + 2, dusman);
		v.yutulan = hedef;
		v.yutulanDusman = dusman;
		v.yutmaBaslangic = simdi;
		v.yutmaBitis = simdi + sure;
		v.yutmaGorsel = GorselEfekt.varlik(level, STIL_NO_YUTMA, oyuncu, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 2.0F, 0.5F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1.5F, 0.5F);
		return true;
	}

	private void tukur(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity e = v.yutulan;
		v.yutulan = null;
		ServerLevel level = oyuncu.level();
		GorselEfekt.bitir(level, v.yutmaGorsel, oyuncu.position());
		if (e == null) return;
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_TUKURME, 0); // 3B model: göbek söner, ağızdan fırlatır
		// Baktığın yöne tükür (duvarın içine değil)
		Vec3 b = oyuncu.getLookAngle();
		Vec3 duz = new Vec3(b.x, 0, b.z);
		duz = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
		Vec3 nokta = oyuncu.position();
		for (double d = durum.blok(YUTMA, "tukurme"); d > 0; d -= 0.5) {
			Vec3 aday = oyuncu.position().add(duz.scale(d));
			if (level.noCollision(e, e.getBoundingBox().move(aday.subtract(e.position())))) {
				nokta = aday;
				break;
			}
		}
		Yutma.cikar(e, nokta);
		if (v.yutulanDusman) {
			double canOrani = durum.d(YUTMA, "canOrani") + durum.ap() / 100 * durum.d(YUTMA, "canOraniAp");
			Hasar.yetenek(oyuncu, e, durum.d(YUTMA, "hasar") + canOrani * Hasar.lolCan(e), Hasar.Tur.BUYU);
			KitleKontrol.yavaslamaKaldir(oyuncu);
		} else {
			// Dost kalkanı: çıkınca 0,25 sn'de 50 (saniyede 200) söner
			double kalkan = durum.d(YUTMA, "kalkan") + durum.ap() * durum.d(YUTMA, "kalkanAp");
			int sonme = Math.max(1, (int) Math.round(kalkan / durum.d(YUTMA, "sonme") * 20));
			Destek.sonenKalkan(e, (float) kalkan, sonme, "no_r");
		}
		GorselEfekt.patlama(level, STIL_NO_ISABET, nokta.add(0, 1, 0), 1.8, 10);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 2.0F, 0.5F);
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		yiginTick(oyuncu, durum, v);
		griTick(oyuncu, durum, v);
		if (v.yutulan != null) {
			v.yutmaKalan = (int) Math.max(1, v.yutmaBitis - oyuncu.level().getGameTime());
			if (!v.yutulan.isAlive() || !Yutma.yutulduMu(v.yutulan)) {
				v.yutulan = null;
				GorselEfekt.bitir(oyuncu.level(), v.yutmaGorsel, oyuncu.position());
			} else if (oyuncu.level().getGameTime() >= v.yutmaBitis) {
				tukur(oyuncu, durum, v);
			}
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		ServerLevel level = oyuncu.level();
		if (v.yutulan != null) {
			Yutma.cikar(v.yutulan, oyuncu.position());
			v.yutulan = null;
		}
		GorselEfekt.bitir(level, v.yutmaGorsel, oyuncu.position());
		for (var g : v.yiginlar.entrySet()) GorselEfekt.bitir(level, g.getValue().gorsel, g.getKey().position());
		v.yiginlar.clear();
		v.gri = 0;
		if (durum.statlar != null) durum.statlar.geciciKaldir("no_r");
	}

	/** Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		// Yutulan olduğu yere bırakılır: hasar, kalkan, fırlatma yok (maçta ölen izleyicidir, Yutma.tick "yutan öldü" demez)
		if (v.yutulan != null) {
			Yutma.cikar(v.yutulan, oyuncu.position());
			v.yutulan = null;
		}
		GorselEfekt.bitir(oyuncu.level(), v.yutmaGorsel, oyuncu.position());
		v.yutmaKalan = 0;
		v.dalisNokta = null; // dalış kanalı kesildi (görselini kesilince kapattı)
		v.gri = 0; // gri can ölümle gider
		v.iyilesmeSayac = 0;
		if (durum.statlar != null) durum.statlar.geciciKaldir("no_r");
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		return (int) Math.round(((Veri) durum.veri()).gri);
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return yuk <= 0 ? null : Ceviri.istemcide("sampiyonlar.yuk.nehir_oburu", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, 0, v.yutulan == null ? 0 : v.yutmaKalan};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static int yigin(PlayerState durum, LivingEntity e) {
		return durum.veri instanceof Veri v ? yigin(v, e) : -1;
	}

	public static void yiginAyarla(PlayerState durum, LivingEntity e, int sayi) {
		if (!(durum.veri instanceof Veri v)) return;
		Yigin y = v.yiginlar.computeIfAbsent(e, x -> new Yigin());
		y.sayi = sayi;
		y.bitis = e.level().getGameTime() + 100;
	}

	public static double gri(PlayerState durum) {
		return durum.veri instanceof Veri v ? v.gri : -1;
	}

	public static LivingEntity yutulan(PlayerState durum) {
		return durum.veri instanceof Veri v ? v.yutulan : null;
	}
}
