package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.UzakIsinlanma;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Kart Falcısı (Twisted Fate esinli): kartlarla savaşan, haritanın öbür ucuna geçebilen gezgin falcı. Parti 17.
 * <ul>
 *   <li>Pasif – Şans Parası: rakip şampiyonu öldürünce 1-6 ek altın (kritik şansıyla bir zar daha).</li>
 *   <li>1 – Yelpaze Kartlar: yelpaze biçiminde üç delen kart.</li>
 *   <li>2 – Üç Renk: kartlar döner, tekrar basınca seçilir; sonraki vuruş mavi (mana), kırmızı (alan + yavaşlatma) ya da
 *       altın (sersemletme) kart olur.</li>
 *   <li>3 – Hızlı El (pasif yuva): saldırı hızı; her 4. vuruş ek büyü hasarı.</li>
 *   <li>4 – Yol Falı: bütün rakip şampiyonlar açığa çıkar; süre içinde tekrar basınca seçilen yere kanallı ışınlanma
 *       ({@link UzakIsinlanma}).</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → kart_falcisi}).
 */
@KayitSirasi(54)
@StilAraligi(17300)
public class KartFalcisi extends Champion {
	// Görsel stiller (17300-17399; çizimleri istemcide client/efekt/stil/KartFalcisiEfektleri)
	public static final int STIL_KF_KART = 17301;      // Yelpaze Kartlar: dönen mor-altın kart (mermi)
	public static final int STIL_KF_MAVI = 17302;      // mavi kart: başın üstünde (varlık) ve vuruş mermisi (mermi)
	public static final int STIL_KF_KIRMIZI = 17303;   // kırmızı kart
	public static final int STIL_KF_ALTIN = 17304;     // altın kart
	public static final int STIL_KF_PATLAMA = 17305;   // kart isabeti / kırmızı kart patlaması (patlama)
	public static final int STIL_KF_KAPI = 17306;      // Yol Falı varış yeri: dönen kart halkası (yer)
	public static final int STIL_KF_KANAL = 17307;     // Yol Falı kanalı: oyuncunun çevresinde dönen kartlar (varlık)
	public static final int STIL_KF_GOZ = 17308;       // Yol Falı açığa çıkarma: rakibin başında göz (varlık)
	public static final int STIL_KF_DESTE = 17309;     // Hızlı El güçlü vuruşu (mermi)

	private static final int YELPAZE = 0, RENK = 1, EL = 2, YOL = 3;
	/** 3B model özel klipleri ({@code ModelAnimasyon.OZEL + n}; istemcide KartFalcisiModeli): kart seçimi, ışınlanma kanalı. */
	public static final int ANIM_KART_SEC = 0, ANIM_ISINLANMA = 1;
	/** Kart türleri: {@link #RENK} döngüsünün sırası. */
	public static final int MAVI = 0, KIRMIZI = 1, ALTIN = 2;
	private static final int[] KART_STIL = {STIL_KF_MAVI, STIL_KF_KIRMIZI, STIL_KF_ALTIN};
	private static final String[] KART_AD = {"mavi", "kirmizi", "altin"};

	public KartFalcisi() {
		super("kart_falcisi", "Twisted Fate");
	}

	static final class Veri {
		/** 0: yok, 1: kartlar dönüyor, 2: kart seçildi (sonraki vuruşa). */
		int wDurum;
		long wBas, kartBitis;
		int kart = -1, sonGosterilen = -1, kartGorsel;
		/** Atılmış, değmemiş kart vuruşu (-1 yok) ve Hızlı El güçlü vuruşu. */
		int ucanKart = -1;
		boolean ucanDeste;
		int yuk;
		boolean rAcik;
		long rBas, rBitis;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public com.kuzencraft.sampiyonlar.mac.BotKurali botKurali() {
		return new KartFalcisiBotu();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Koz: Ölüm", "Bir Kart Seç", "Şans Destesi", "Kader"};
	}

	@Override
	public String rol() {
		return "Büyücü · Gezgin";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Hileli Zar", "Rakip bir şampiyonu öldürünce zar atarsın: 1-6 ek altın. Kritik şansın kadar olasılıkla bir zar daha."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"0,25 sn sonra yelpaze biçiminde üç kart atarsın; kartlar düşmanların içinden geçer: her birine 60-240 (+%50 bonus SG) (+%85 YG) büyü. (6-5 sn)",
				"Kartlar dönmeye başlar (mavi, kırmızı, altın; 0,5 sn'de bir). Tekrar basınca o kartı seçersin (6 sn'de seçmezsen o anki kart seçilir) "
						+ "ve saldırı zamanlayıcın sıfırlanır. Sonraki normal vuruşun büyü hasarı verir: Mavi 40-120 (+%100 SG) (+%100 YG) ve 70-150 mana; "
						+ "Kırmızı 30-90 (+%100 SG) (+%70 YG) hedefin çevresine ve 2,5 sn %30-50 yavaşlatma; Altın 15-45 (+%100 SG) (+%50 YG) ve 1-2 sn sersemletme. "
						+ "Bekleme kart seçilince başlar. (6 sn)",
				"Pasif: +%15-55 saldırı hızı. Her 3 vuruştan sonraki vuruşun +65-165 (+%20 bonus SG) (+%40 YG) ek büyü verir (yapılara yarısı).",
				"Bütün rakip şampiyonlar 6-10 sn açığa çıkar. Bu süre içinde tekrar basınca 1,5 sn kanal yapıp 5500 birim içindeki bir yere ışınlanırsın "
						+ "(maçta yeri haritadan seçersin; sersemletme, susturma ve kök kanalı keser). (170-110 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case YELPAZE -> Nisan.cizgi(lolBlok(YELPAZE, "menzil"), lolBlok(YELPAZE, "genislik"));
			case YOL -> aktifSureler != null && aktifSureler[YOL] > 0 ? Nisan.alan(lolBlok(YOL, "menzil"), 1.2) : Nisan.YOK;
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case YELPAZE -> 5 * 20;
			case RENK -> 6 * 20;
			case EL -> 0;
			case YOL -> 140 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		if (slot == RENK) return v.wDurum == 1;
		if (slot == YOL) return v.rAcik && simdi <= v.rBitis && simdi - v.rBas >= durum.tick(YOL, "tekrarGecikme");
		return false;
	}

	/** Işınlanma basışı LoL hareket yeteneği (köklü / yere bağlıyken olmaz); açığa çıkarma değil. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == YOL && v.rAcik;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		if (durum.statlar == null) return false;
		Veri v = durum.veri();
		return switch (slot) {
			case YELPAZE -> yelpaze(oyuncu, durum);
			case RENK -> ucRenk(oyuncu, durum, v);
			case YOL -> yolFali(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Şans Parası --------------------------------------------------------------------------------------------------

	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (!(olen instanceof ServerPlayer) || !(kaynak.getEntity() instanceof ServerPlayer p) || p == olen || p.isAlliedTo(olen)) return;
		PlayerState d = AbilityManager.durumVarsa(p, this);
		if (d == null || d.statlar == null) return;
		var ps = d.statlar.veri.pasif;
		var r = p.getRandom();
		int enAz = (int) ps.d("enAz"), enCok = (int) ps.d("enCok");
		int altin = enAz + r.nextInt(enCok - enAz + 1);
		if (r.nextDouble() < d.statlar.kritik()) altin += enAz + r.nextInt(enCok - enAz + 1);
		com.kuzencraft.sampiyonlar.mac.Dukkan.altinVer(p, altin, olen.position().add(0, olen.getBbHeight(), 0));
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.6F);
	}

	// --- 1: Yelpaze Kartlar --------------------------------------------------------------------------------------------------

	private boolean yelpaze(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 b = oyuncu.getLookAngle();
		Vec3 duz = new Vec3(b.x, 0, b.z);
		Vec3 yon = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
		Zamanlayici.sonra(oyuncu, durum.tick(YELPAZE, "gecikme"), () -> {
			if (!oyuncu.isAlive() || KitleKontrol.sersemMi(oyuncu) || KitleKontrol.susturulduMu(oyuncu)) return;
			ServerLevel level = oyuncu.level();
			int sayi = (int) Math.round(durum.d(YELPAZE, "kart"));
			double aci = Math.toRadians(durum.d(YELPAZE, "aci"));
			double hasar = durum.d(YELPAZE, "hasar") + durum.bonusAd() * durum.d(YELPAZE, "bonusAdOrani") + durum.ap() * durum.d(YELPAZE, "apOrani");
			Vec3 bas = Hedefleme.namlu(oyuncu, 0.6, 0.4, 0.2);
			for (int i = 0; i < sayi; i++) {
				double a = sayi == 1 ? 0 : -aci / 2 + aci * i / (sayi - 1);
				Mermi.firlat(new Mermi(oyuncu, bas, dondur(yon, a), durum.blok(YELPAZE, "hiz") / 20, durum.blok(YELPAZE, "menzil"))
						.genislik(durum.blok(YELPAZE, "genislik") / 2 + 0.3)
						.maksIsabet(Integer.MAX_VALUE)
						.gorsel(STIL_KF_KART, 0.55F)
						.isabet((e, m) -> {
							Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
							GorselEfekt.patlama(level, STIL_KF_PATLAMA, e.getBoundingBox().getCenter(), 0.6, 5);
						}));
			}
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.2F, 1.5F);
		});
		return true;
	}

	private static Vec3 dondur(Vec3 yon, double aci) {
		double c = Math.cos(aci), s = Math.sin(aci);
		return new Vec3(yon.x * c - yon.z * s, 0, yon.x * s + yon.z * c);
	}

	// --- 2: Üç Renk ----------------------------------------------------------------------------------------------------------

	/** Dönen kartlarda şu an hangisi (mavi ile başlar). */
	private static int donenKart(PlayerState durum, Veri v, long simdi) {
		int dongu = Math.max(1, durum.tick(RENK, "dongu"));
		return (int) (((simdi - v.wBas) / dongu) % 3);
	}

	private boolean ucRenk(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (v.wDurum == 1) {
			kartSec(oyuncu, durum, v, donenKart(durum, v, simdi));
			return false; // tekrar basış: bekleme seçimle yeniden başladı (kartSec)
		}
		v.wDurum = 1;
		v.wBas = simdi;
		v.kart = -1;
		v.sonGosterilen = -1;
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
		return true;
	}

	private void kartSec(ServerPlayer oyuncu, PlayerState durum, Veri v, int kart) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		v.wDurum = 2;
		v.kart = kart;
		v.kartBitis = simdi + durum.tick(RENK, "kartSure");
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_KART_SEC, 0); // 3B model: kartı kaldırıp gösterir
		durum.sayaclar[RENK] = bekleme(RENK, durum); // LoL: bekleme kart seçilince başlar
		durum.maksSayaclar[RENK] = durum.sayaclar[RENK];
		durum.statlar.sonrakiSaldiri = 0;
		kartGorseli(oyuncu, v, KART_STIL[kart], durum.tick(RENK, "kartSure"));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F,
				kart == ALTIN ? 1.6F : kart == KIRMIZI ? 0.9F : 1.25F);
	}

	private void kartGorseli(ServerPlayer oyuncu, Veri v, int stil, int sure) {
		if (v.kartGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.kartGorsel, oyuncu.position());
		v.kartGorsel = stil == 0 ? 0 : GorselEfekt.varlik(oyuncu.level(), stil, oyuncu, 1, sure);
	}

	private void kartBitir(ServerPlayer oyuncu, Veri v) {
		v.wDurum = 0;
		v.kart = -1;
		kartGorseli(oyuncu, v, 0, 0);
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		if (Kanal.aktif(oyuncu)) return false;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		v.ucanKart = -1;
		if (v.wDurum == 2 && simdi <= v.kartBitis) {
			v.ucanKart = v.kart;
			kartBitir(oyuncu, v);
		}
		// Hızlı El: 3 yükteyken bu vuruş güçlü
		v.ucanDeste = durum.derece(EL) > 0 && v.yuk >= (int) Math.round(durum.d(EL, "yuk"));
		return true;
	}

	/** Kart vuruşu: vuruşun SG hasarı yerine kartın büyü hasarı (isabette). */
	@Override
	public double saldiriCarpani(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return v.ucanKart >= 0 ? 0 : 1;
	}

	@Override
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.ucanKart >= 0) return KART_STIL[v.ucanKart];
		return v.ucanDeste ? STIL_KF_DESTE : STIL_KF_KART;
	}

	@Override
	public double saldiriGorselBoyutu(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.ucanKart >= 0 || v.ucanDeste ? 0.6 : 0.35;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		int kart = v.ucanKart;
		v.ucanKart = -1;
		if (kart >= 0) {
			String k = KART_AD[kart];
			double h = durum.d(RENK, k + "Hasar") + durum.ad() * durum.d(RENK, k + "AdOrani") + durum.ap() * durum.d(RENK, k + "ApOrani");
			switch (kart) {
				case MAVI -> {
					Hasar.ver(oyuncu, hedef, h, Hasar.Tur.BUYU, true);
					durum.statlar.mana = Math.min(durum.statlar.maxMana(), durum.statlar.mana + durum.d(RENK, "maviMana"));
				}
				case KIRMIZI -> {
					double r = durum.blok(RENK, "kirmiziYaricap");
					Hasar.ver(oyuncu, hedef, h, Hasar.Tur.BUYU, true);
					if (!(hedef instanceof Yapi)) KitleKontrol.yavaslat(hedef, durum.tick(RENK, "kirmiziYavasSure"), durum.d(RENK, "kirmiziYavas"));
					for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, hedef.position(), r, 3)) {
						if (e == hedef || e instanceof Yapi) continue;
						Hasar.ver(oyuncu, e, h, Hasar.Tur.BUYU, false);
						KitleKontrol.yavaslat(e, durum.tick(RENK, "kirmiziYavasSure"), durum.d(RENK, "kirmiziYavas"));
					}
					GorselEfekt.patlama(level, STIL_KF_PATLAMA, hedef.getBoundingBox().getCenter(), r, 10);
				}
				case ALTIN -> {
					Hasar.ver(oyuncu, hedef, h, Hasar.Tur.BUYU, true);
					if (!(hedef instanceof Yapi)) KitleKontrol.sersemlet(hedef, durum.tick(RENK, "altinSersem"));
				}
				default -> {}
			}
			GorselEfekt.patlama(level, KART_STIL[kart], hedef.getBoundingBox().getCenter(), 0.9, 8);
		}
		// Hızlı El: yük ya da güçlü vuruş
		if (durum.derece(EL) > 0) {
			if (v.ucanDeste) {
				v.ucanDeste = false;
				v.yuk = 0;
				double ek = durum.d(EL, "hasar") + durum.bonusAd() * durum.d(EL, "bonusAdOrani") + durum.ap() * durum.d(EL, "apOrani");
				if (hedef instanceof Yapi) ek *= durum.d(EL, "yapiOrani");
				Hasar.ver(oyuncu, hedef, ek, Hasar.Tur.BUYU, true);
				GorselEfekt.patlama(level, STIL_KF_PATLAMA, hedef.getBoundingBox().getCenter(), 0.7, 6);
			} else {
				v.yuk = Math.min((int) Math.round(durum.d(EL, "yuk")), v.yuk + 1);
			}
		}
	}

	// --- 4: Yol Falı ---------------------------------------------------------------------------------------------------------

	private boolean yolFali(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (v.rAcik) {
			// Tekrar basış: ışınlanma yeri (maçta harita açılır, seçim yeniden basar)
			if (Kanal.aktif(oyuncu)) return false;
			Vec3 nokta = UzakIsinlanma.nokta(oyuncu, YOL, durum.blok(YOL, "menzil"));
			if (nokta == null) return false;
			v.rAcik = false;
			ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_ISINLANMA, durum.tick(YOL, "kanal")); // 3B model: kanal boyunca dönüş
			UzakIsinlanma.baslat(oyuncu, nokta, durum.tick(YOL, "kanal"), STIL_KF_KAPI, STIL_KF_KANAL,
					() -> GorselEfekt.patlama(level, STIL_KF_PATLAMA, oyuncu.position().add(0, 1, 0), 1.6, 10),
					() -> ModelAnimasyon.dur(oyuncu, ModelAnimasyon.OZEL + ANIM_ISINLANMA));
			return false;
		}
		int sure = durum.tick(YOL, "sure");
		v.rAcik = true;
		v.rBas = simdi;
		v.rBitis = simdi + sure;
		for (LivingEntity e : UzakIsinlanma.rakipleriAc(oyuncu, sure)) GorselEfekt.varlik(level, STIL_KF_GOZ, e, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, SoundSource.PLAYERS, 1.0F, 1.2F);
		return true;
	}

	// --- Tick / HUD ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		// Hızlı El: saldırı hızı (derece başı)
		double sh = durum.derece(EL) > 0 ? durum.d(EL, "saldiriHizi") : 0;
		if (Math.abs(durum.statlar.kalici("saldiriHizi", "kf_el") - sh) > 1.0E-6) durum.statlar.kaliciAyarla("saldiriHizi", "kf_el", sh);
		if (v.wDurum == 1) {
			int k = donenKart(durum, v, simdi);
			if (k != v.sonGosterilen) {
				v.sonGosterilen = k;
				kartGorseli(oyuncu, v, KART_STIL[k], durum.tick(RENK, "dongu") + 2);
			}
			// 6 sn'de seçilmezse o anki kart seçilir (bot duruma göre kendi basar: mac/BotOzel.kartTick)
			if (simdi - v.wBas >= durum.tick(RENK, "secimSure")) {
				kartSec(oyuncu, durum, v, k);
			}
		} else if (v.wDurum == 2 && simdi > v.kartBitis) {
			kartBitir(oyuncu, v);
		}
		if (v.rAcik && simdi > v.rBitis) v.rAcik = false;
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		kartBitir(oyuncu, v);
		v.rAcik = false;
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		Kanal.kes(oyuncu);
		Zamanlayici.temizle(oyuncu);
		kartBitir(oyuncu, v);
		v.rAcik = false;
		if (durum.statlar != null) durum.statlar.kaliciAyarla("saldiriHizi", "kf_el", 0);
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return durum.derece(EL) > 0 ? v.yuk : 0;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return yuk <= 0 ? null : com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.kart_falcisi", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		int r = 0;
		if (v.rAcik && durum.statlar != null) r = 1; // açık pencere (kalan süre istemcide sayılmaz)
		return new int[] {0, v.wDurum > 0 ? 1 : 0, 0, r};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static int wDurum(PlayerState durum) {
		Veri v = durum.veri();
		return v.wDurum;
	}

	/** Dönen kartlarda şu an görünen kart (kartlar dönmüyorsa -1). Botlar istediği kart gelince basar. */
	public static int donenKartSimdi(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.wDurum == 1 ? donenKart(durum, v, oyuncu.level().getGameTime()) : -1;
	}

	public static int seciliKart(PlayerState durum) {
		Veri v = durum.veri();
		return v.kart;
	}

	/** Testte kart döngüsünü belirli bir karta sarar (dönme başlangıcını geri alır). */
	public static void donguyeSar(ServerPlayer oyuncu, PlayerState durum, int kart) {
		Veri v = durum.veri();
		v.wBas = oyuncu.level().getGameTime() - (long) kart * Math.max(1, durum.tick(RENK, "dongu"));
	}

	public static int yuk(PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk;
	}

	public static boolean yolAcik(PlayerState durum) {
		Veri v = durum.veri();
		return v.rAcik;
	}

	public static List<Integer> kartlar() {
		return List.of(MAVI, KIRMIZI, ALTIN);
	}
}
