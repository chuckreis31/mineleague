package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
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
 * Buz Okçusu (Buz Okçusu esinli): buzdan oklarla düşmanı yavaşlatan, şahiniyle haritayı gözetleyen kuzey okçusu.
 * <ul>
 *   <li>Pasif – Buz Atışı: normal vuruşlar ve yetenekler 2 sn %20-30 yavaşlatır (kritikte iki kat, 1 sn'de normale iner).
 *       Kritik ek hasar vermez; bunun yerine her vuruş kritik şansı kadar (%0-100 SG) ek fiziksel hasar verir.</li>
 *   <li>1 – Korucu Odağı: vuruşlar Odak toplar (en çok 4). 4 Odakla: 6 sn %20-60 saldırı hızı, her vuruş 5 oklu
 *       sağanak (%110-130 SG; ilk sağanak bir ok fazla).</li>
 *   <li>2 – Ok Yağmuru: önündeki koniye 7-11 ok; her düşmana bir ok vurur, şampiyonlar kritik Buz'la yavaşlar.</li>
 *   <li>3 – Şahin Atışı (2 yük): nişan noktasına uçan şahin yol boyunca ve vardığı yerde 5 sn görüş verir.</li>
 *   <li>4 – Büyülü Kristal Ok: haritayı geçen ok, ilk düşman şampiyonda patlar; uçtuğu mesafeyle 1-3,5 sn sersemletir,
 *       çevresine aynı hasarı ve Buz'u verir.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → buz_okcusu}). Ok Yağmuru ve Kristal Ok rüzgar duvarına takılır.
 */
@KayitSirasi(24)
@StilAraligi(3400)
public class BuzOkcusu extends Champion {
	// Görsel stiller (3400-3499; çizimleri istemcide client/efekt/stil/BuzOkcusuEfektleri)
	// Buz Okçusu (Parti 8)
	public static final int STIL_BO_OK = 3401;          // buz oku (normal vuruş, Ok Yağmuru): beyaz-mavi uzun ok (mermi)
	public static final int STIL_BO_SAHIN = 3402;       // Şahin Atışı: kanat çırpan mavi ışık şahini (mermi)
	public static final int STIL_BO_GOZ = 3403;         // şahinin açtığı görüş: yerde dönen soluk mavi göz halkası (yer)
	public static final int STIL_BO_KRISTAL = 3404;     // Büyülü Kristal Ok: dev buz kristali, arkasında buz izi (mermi)
	public static final int STIL_BO_PATLAMA = 3405;     // buz patlaması: kristal kırıkları (patlama)
	public static final int STIL_BO_BUZ = 3406;         // Buz yavaşlatması: ayakta buz kristalleri (varlık)
	public static final int STIL_BO_ODAK = 3407;        // Korucu Odağı: gövdede dönen mavi rüzgar halkaları (varlık)
	public static final int STIL_BO_DONMUS = 3408;      // Kristal Ok sersemletmesi: hedefi saran buz kabuğu (varlık)

	private static final int ODAK = 0, YAGMUR = 1, SAHIN = 2, KRISTAL = 3;

	public BuzOkcusu() {
		super("buz_okcusu", "Buz Okçusu");
	}

	/** Uçan şahin (görüş kaynağı). */
	static final class Sahin {
		Vec3 konum;
		final Vec3 hedef;
		final double hiz;
		double sonGorus = -1;

		Sahin(Vec3 konum, Vec3 hedef, double hiz) {
			this.konum = konum;
			this.hedef = hedef;
			this.hiz = hiz;
		}
	}

	static final class Veri {
		int odak, odakKalan, odakAzalma;
		int qKalan, qGorsel;
		boolean ilkSaganak;
		int eYuk = -1, eSarj;
		final List<Sahin> sahinler = new ArrayList<>();
		LivingEntity sonSersem;
		double sonSersemSure;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Ok Seli", "Buz Yelpazesi", "Gök Gözcüsü", "Buzul Kuyrukluyıldızı"};
	}

	@Override
	public String rol() {
		return "Nişancı · Destek Okçu";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Dondurucu Ayaz",
				"Normal vuruşların ve yeteneklerin 2 sn %20-30 yavaşlatır; kritik vuruşta yavaşlatma iki katına çıkar ve 1 sn'de "
						+ "normale iner. Kritik vuruşların ek hasar vermez; onun yerine her vuruş kritik şansın kadar (%0-100 SG) ek fiziksel hasar verir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Normal vuruşların Odak toplar (en çok 4, 4 sn sonra saniyede bir azalır). 4 Odakla bas: 6 sn %20-60 saldırı hızı ve "
						+ "her vuruşun 5 oklu sağanak olur: %110-130 SG (ilk sağanak %132-156). (bekleme yok, 4 Odak)",
				"Önündeki koniye 7-11 buz oku atarsın: 60-200 (+%100 bonus SG) fiziksel. Her düşmana bir ok vurur; şampiyonlar "
						+ "kritik Buz'la yavaşlar. (18-4 sn)",
				"Nişan noktasına bir şahin gönderirsin (120 bloğa kadar, duvarların üstünden). Yol boyunca ve vardığı yerde 5 sn "
						+ "geniş görüş açar. 2 yük, yük 90-50 sn'de dolar. (5 sn)",
				"Haritayı geçen bir kristal ok atarsın; ilk düşman şampiyonda patlar: 200-600 (+%120 YG) büyü, uçuş mesafesine "
						+ "göre 1-3,5 sn sersemletme. Çevresindeki düşmanlar aynı hasarı alır ve Buz'la yavaşlar. (100-60 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case YAGMUR -> {
				double m = lolBlok(YAGMUR, "menzil");
				var l = lol();
				double aci = l == null ? 46.25 : l.yetenek(YAGMUR).d("aci", 5);
				yield Nisan.cizgi(m, 2 * m * Math.tan(Math.toRadians(aci / 2)));
			}
			case SAHIN -> Nisan.alan(lolBlok(SAHIN, "menzil"), lolBlok(SAHIN, "gorus"));
			case KRISTAL -> Nisan.cizgi(40, lolBlok(KRISTAL, "genislik")).haritada(lolBlok(KRISTAL, "mcMenzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case ODAK -> 1;
			case YAGMUR -> 18 * 20;
			case SAHIN -> 5 * 20;
			case KRISTAL -> 100 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case ODAK -> odak(oyuncu, durum, v);
			case YAGMUR -> yagmur(oyuncu, durum, v);
			case SAHIN -> sahin(oyuncu, durum, v);
			case KRISTAL -> kristal(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Buz Atışı ----------------------------------------------------------------------------------------------

	private static double buzOrani(PlayerState durum) {
		if (durum.statlar == null) return 0.2;
		var p = durum.statlar.veri.pasif;
		return LolVeri.seviyeArasi(p.d("yavas", 1), p.d("yavas", 2), durum.statlar.seviye);
	}

	/** Buz: süreli yavaşlatma; kritikte iki kat başlayıp {@code kritikSonme} sn'de normale iner. */
	static void buzla(ServerPlayer oyuncu, PlayerState durum, LivingEntity e, boolean kritik) {
		if (!e.isAlive() || e instanceof Yapi || durum.statlar == null) return;
		var p = durum.statlar.veri.pasif;
		int sure = (int) Math.round(p.d("sure") * 20);
		double o = buzOrani(durum);
		KitleKontrol.yavaslat(e, sure, o);
		if (kritik) {
			double c = p.d("kritikCarpani");
			// c×o'dan o'ya T sn'de inen doğru, sıfıra T·c/(c−1) sn'de iner; yavaşlatmaların güçlüsü geçer
			int azalan = (int) Math.round(p.d("kritikSonme") * 20 * c / Math.max(0.01, c - 1));
			KitleKontrol.yavaslatAzalan(e, azalan, o * c);
		}
		GorselEfekt.varlik(oyuncu.level(), STIL_BO_BUZ, e, 1, sure);
	}

	@Override
	public double saldiriCarpani(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		if (durum.statlar == null) return 1;
		Veri v = durum.veri();
		double c = 1;
		if (!(hedef instanceof Yapi)) {
			// Kritik ek hasar vermez; kritik şansı kadar (+Sonsuzluk'un kritik hasarı) ek hasar
			if (EsyaPasifleri.sonKritik) c /= Math.max(1, EsyaPasifleri.sonKritikCarpani);
			c *= 1 + durum.statlar.kritik() * (durum.statlar.veri.pasif.d("kritikOrani") + durum.statlar.bonus("kritikHasari"));
		}
		if (v.qKalan > 0) {
			c *= v.ilkSaganak ? durum.d(ODAK, "ilkAdOrani") : durum.d(ODAK, "adOrani");
			v.ilkSaganak = false;
		}
		return c;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		buzla(oyuncu, durum, hedef, kritik);
		if (v.qKalan > 0) {
			GorselEfekt.patlama(oyuncu.level(), STIL_BO_PATLAMA, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 0.7, 5);
		} else if (durum.statlar != null) {
			v.odak = Math.min((int) durum.d(ODAK, "yigin"), v.odak + 1);
			v.odakKalan = durum.tick(ODAK, "yiginSure");
		}
	}

	@Override
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		return STIL_BO_OK;
	}

	@Override
	public double saldiriGorselBoyutu(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.qKalan > 0 ? 0.6 : 0.4;
	}

	// --- 1: Korucu Odağı -----------------------------------------------------------------------------------------------

	private boolean odak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.qKalan > 0 || durum.statlar == null) return false;
		int gerekli = (int) durum.d(ODAK, "yigin");
		if (v.odak < gerekli) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.buz_okcusu.odak_eksik", v.odak, gerekli));
			return false;
		}
		ServerLevel level = oyuncu.level();
		v.odak = 0;
		v.qKalan = durum.tick(ODAK, "sure");
		v.ilkSaganak = true;
		durum.statlar.geciciEkle("saldiriHizi", "bo_q", durum.d(ODAK, "saldiriHizi"), v.qKalan, level.getGameTime());
		v.qGorsel = GorselEfekt.varlik(level, STIL_BO_ODAK, oyuncu, 1, v.qKalan);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 1.0F, 1.4F);
		return true;
	}

	// --- 2: Ok Yağmuru -------------------------------------------------------------------------------------------------

	private boolean yagmur(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		int n = Math.max(1, (int) durum.d(YAGMUR, "ok"));
		double aci = Math.toRadians(durum.d(YAGMUR, "aci"));
		double hasar = durum.d(YAGMUR, "hasar") + durum.bonusAd() * durum.d(YAGMUR, "bonusAdOrani");
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(bakis.scale(0.6));
		Set<LivingEntity> vurulan = new HashSet<>();
		for (int i = 0; i < n; i++) {
			double a = n == 1 ? 0 : -aci / 2 + aci * i / (n - 1);
			Vec3 y = bakis.yRot((float) a);
			Mermi.firlat(new Mermi(oyuncu, bas, y, durum.blok(YAGMUR, "hiz") / 20, durum.blok(YAGMUR, "menzil"))
					.genislik(durum.blok(YAGMUR, "genislik"))
					.maksIsabet(1)
					.gorsel(STIL_BO_OK, 0.45F)
					.isabet((e, m) -> {
						if (!vurulan.add(e)) return; // ikinci ok hasar vermez
						Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
						buzla(oyuncu, durum, e, Katilim.sampiyonMu(e));
						GorselEfekt.patlama(level, STIL_BO_PATLAMA, e.position().add(0, e.getBbHeight() * 0.6, 0), 0.8, 6);
					}));
		}
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.0F, 1.3F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.4F, 1.8F);
		return true;
	}

	// --- 3: Şahin Atışı ------------------------------------------------------------------------------------------------

	private int maksYuk(PlayerState durum) {
		return durum.statlar == null ? 2 : Math.max(1, (int) durum.d(SAHIN, "yuk"));
	}

	private static double yetenekHizi(PlayerState durum) {
		return durum.statlar == null ? 0 : durum.statlar.bonus("yetenekHizi");
	}

	/** Bir yükün dolma süresi (yetenek hızıyla). */
	private static int sarjSuresi(PlayerState durum) {
		return (int) Math.round(durum.tick(SAHIN, "yukYenileme") * 100.0 / (100 + yetenekHizi(durum)));
	}

	/** Yük varsa yükler arası 5 sn, yoksa sıradaki yükün dolmasına kalan süre (AbilityManager yetenek hızını sonra uygular). */
	@Override
	public int bekleme(int slot, PlayerState durum) {
		if (slot != SAHIN || durum == null || durum.statlar == null) return super.bekleme(slot, durum);
		Veri v = durum.veri();
		if (v.eYuk > 0) return super.bekleme(slot, durum);
		return (int) Math.round(v.eSarj * (100 + yetenekHizi(durum)) / 100.0);
	}

	private boolean sahin(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.eYuk < 0) v.eYuk = maksYuk(durum);
		if (v.eYuk <= 0) return false;
		double menzil = durum.blok(SAHIN, "menzil");
		boolean haritadan = com.kuzencraft.sampiyonlar.champion.HaritaHedefi.noktaSecildi(oyuncu);
		Vec3 hedef = haritadan ? com.kuzencraft.sampiyonlar.champion.HaritaHedefi.nokta(oyuncu, menzil) : Hedefleme.yereNisan(oyuncu, menzil);
		if (hedef == null) {
			if (haritadan) return false;
			Vec3 b = oyuncu.getLookAngle();
			Vec3 duz = new Vec3(b.x, 0, b.z);
			if (duz.lengthSqr() < 1.0E-4) return false;
			hedef = oyuncu.position().add(duz.normalize().scale(menzil));
		}
		if (v.eYuk >= maksYuk(durum)) v.eSarj = sarjSuresi(durum);
		v.eYuk--;
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.getEyePosition().add(0, 0.3, 0);
		Vec3 son = hedef.add(0, 2.5, 0);
		double hiz = durum.blok(SAHIN, "hiz") / 20;
		v.sahinler.add(new Sahin(bas, son, hiz));
		GorselEfekt.mermi(level, STIL_BO_SAHIN, bas, son.subtract(bas), hiz, bas.distanceTo(son), 1.0, null);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PARROT_FLY, SoundSource.PLAYERS, 1.2F, 0.8F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.8F, 1.6F);
		return true;
	}

	private void sahinTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.eYuk < 0) v.eYuk = maksYuk(durum);
		if (v.eYuk < maksYuk(durum) && --v.eSarj <= 0) {
			v.eYuk++;
			if (v.eYuk < maksYuk(durum)) v.eSarj = sarjSuresi(durum);
		}
		if (v.sahinler.isEmpty()) return;
		ServerLevel level = oyuncu.level();
		String takim = Takimlar.takimi(oyuncu);
		int simdi = Mac.oyunSuresi();
		double gorus = durum.blok(SAHIN, "gorus");
		double aralik = durum.blok(SAHIN, "yolAralik");
		for (Iterator<Sahin> it = v.sahinler.iterator(); it.hasNext();) {
			Sahin s = it.next();
			Vec3 fark = s.hedef.subtract(s.konum);
			double m = fark.length();
			s.konum = m <= s.hiz ? s.hedef : s.konum.add(fark.scale(s.hiz / m));
			double gidilen = s.sonGorus < 0 ? aralik : s.sonGorus + s.hiz;
			if (gidilen >= aralik) {
				// Yol görüşü: her 100 birimde 0,5 sn
				EkGorus.alan(takim, s.konum, gorus, simdi + durum.tick(SAHIN, "yolGorusSure"), false);
				gidilen = 0;
			}
			s.sonGorus = gidilen;
			if (m <= s.hiz) {
				int sure = durum.tick(SAHIN, "gorusSure");
				Vec3 yer = s.hedef.add(0, -2.5, 0);
				EkGorus.alan(takim, yer.add(0, 1.6, 0), gorus, simdi + sure, false);
				GorselEfekt.yer(level, STIL_BO_GOZ, yer, Math.min(gorus, 8), sure);
				level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.PARROT_AMBIENT, SoundSource.PLAYERS, 1.0F, 0.7F);
				it.remove();
			}
		}
	}

	// --- 4: Büyülü Kristal Ok ------------------------------------------------------------------------------------------

	@Override
	public com.kuzencraft.sampiyonlar.champion.HaritaHedefi.Tur haritaHedefi(int slot) {
		return slot == SAHIN ? com.kuzencraft.sampiyonlar.champion.HaritaHedefi.Tur.NOKTA : com.kuzencraft.sampiyonlar.champion.HaritaHedefi.Tur.YOK;
	}

	private boolean kristal(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = Hedefleme.duzBakis(oyuncu); // harita boyu: yatay gider (minimap önizlemesindeki yol)
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(bakis.scale(0.8));
		double hasar = durum.d(KRISTAL, "hasar") + durum.ap() * durum.d(KRISTAL, "apOrani");
		double yaricap = durum.blok(KRISTAL, "yaricap");
		double gorus = durum.blok(KRISTAL, "gorus");
		String takim = Takimlar.takimi(oyuncu);
		double[] sonGorus = {-99};
		Mermi.firlat(new Mermi(oyuncu, bas, bakis, durum.blok(KRISTAL, "hiz") / 20,
				Mermi.haritaMenzili(level, bas, bakis, durum.blok(KRISTAL, "mcMenzil")))
				.genislik(durum.blok(KRISTAL, "genislik") / 2)
				.filtre(Katilim::sampiyonMu)
				.duvardanGecer()
				.dikeyPay(durum.d(KRISTAL, "mcDikeyPay"))
				.hizlan(durum.blok(KRISTAL, "hizlanmaMesafe"), durum.blok(KRISTAL, "sonHiz") / 20)
				.gorsel(STIL_BO_KRISTAL, 1.1F)
				.iz(p -> {
					// Okun çevresinde görüş (2 blokta bir yenilenir)
					if (p.distanceTo(bas) - sonGorus[0] >= 2) {
						sonGorus[0] = p.distanceTo(bas);
						EkGorus.alan(takim, p, gorus, Mac.oyunSuresi() + 8, false);
					}
				})
				.isabet((e, m) -> {
					double birim = m.gidilen() / LolVeri.blok(1);
					double oran = Math.min(1, birim / durum.d(KRISTAL, "sersemMesafe"));
					double sn = durum.d(KRISTAL, "sersemEnAz") + (durum.d(KRISTAL, "sersemEnCok") - durum.d(KRISTAL, "sersemEnAz")) * oran;
					int sersem = (int) Math.round(sn * 20);
					List<LivingEntity> cevre = new ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, e.position(), yaricap, 3));
					if (!cevre.contains(e)) cevre.add(e);
					for (LivingEntity x : cevre) {
						if (x instanceof Yapi) continue;
						Hasar.yetenek(oyuncu, x, hasar, Hasar.Tur.BUYU);
						buzla(oyuncu, durum, x, false);
					}
					KitleKontrol.sersemlet(e, sersem);
					v.sonSersem = e;
					v.sonSersemSure = sn;
					GorselEfekt.varlik(level, STIL_BO_DONMUS, e, 1, sersem);
					GorselEfekt.patlama(level, STIL_BO_PATLAMA, e.position().add(0, e.getBbHeight() * 0.5, 0), yaricap, 14);
					EkGorus.alan(takim, e.position().add(0, 1.6, 0), gorus, Mac.oyunSuresi() + 20, false);
					level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.5F, 0.6F);
					level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.2F, 0.8F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2.0F, 0.6F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	// --- Tick / HUD -------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		if (v.qKalan > 0) v.qKalan--;
		// Odak: 4 sn sonra saniyede bir azalır
		if (v.odakKalan > 0) {
			v.odakKalan--;
			v.odakAzalma = durum.tick(ODAK, "yiginAzalma");
		} else if (v.odak > 0 && --v.odakAzalma <= 0) {
			v.odak--;
			v.odakAzalma = durum.tick(ODAK, "yiginAzalma");
		}
		sahinTick(oyuncu, durum, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		if (v.qKalan > 0) GorselEfekt.bitir(oyuncu.level(), v.qGorsel, oyuncu.position());
		v.sahinler.clear();
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.odak;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return yuk >= 4 ? com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.buz_okcusu_hazir")
				: com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.buz_okcusu", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.qKalan, 0, v.eYuk == 0 ? v.eSarj : 0, 0};
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	public static int odak(PlayerState durum) {
		Veri v = durum.veri();
		return v.odak;
	}

	public static int sahinYuku(PlayerState durum) {
		Veri v = durum.veri();
		return v.eYuk;
	}

	public static int sahinSayisi(PlayerState durum) {
		Veri v = durum.veri();
		return v.sahinler.size();
	}

	/** Son Kristal Ok sersemletmesinin süresi (sn; hiç yoksa 0). */
	public static double sonSersemSure(PlayerState durum) {
		Veri v = durum.veri();
		return v.sonSersemSure;
	}
}
