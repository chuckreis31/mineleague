package com.kuzencraft.sampiyonlar.champion.champions;

import com.google.gson.JsonArray;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.GorunmezlikAlani;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.IkiAsamali;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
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
 * Duman Ninja (Akali): enerji kullanan, dumanda görünmez olan kama suikastçısı. Sayılar {@code lol_degerleri.json → duman_ninja}.
 * <ul>
 *   <li>Pasif – Suikastçının Damgası: yetenek hasarı verdiği şampiyonun çevresinde (500) yalnız Akali'nin gördüğü halka
 *       kurulur (4 sn). İçindeyken merkezden uzaklaşırken hız; halkadan çıkınca 4 sn sonraki vuruş iki kat menzilli ve
 *       35-182 (+%60 bonus SG) (+%55 YG) ek büyü hasarlı, 2 sn rakip şampiyona bakarken hız.</li>
 *   <li>Q – Beş Nokta Saldırısı: önündeki koniye kunai yelpazesi, büyü hasarı; koninin ucundakiler %50 yavaşlar.</li>
 *   <li>W – Alacakaranlık Perdesi: önüne duman bombası; büyüyen duman alanında görünmezsin ({@link GorunmezlikAlani}),
 *       100 enerji, azami enerji +100, azalan hız. Saldırı/yetenek görünmezliği bozar ve kısa süre yeniden gizlenmeyi kilitler;
 *       kule gerçek görüşü açığa çıkarır; alandayken hasar alınca kısa süre açığa çıkarsın (Minecraft uyarlaması).</li>
 *   <li>E – Çevik Silah: shuriken atıp geriye takla; vurduğu düşman ya da duman alanı işaretlenir. Tekrar: işarete atıl.</li>
 *   <li>R – Kusursuz İnfaz: nişandaki şampiyonun içinden geçerek atıl (yoldakilere hasar); 2,5 sn sonra 10 sn'ye kadar
 *       tekrar: bakış yönüne atıl, yoldakilere eksik canlarına göre artan (en çok 3 kat) infaz hasarı.</li>
 * </ul>
 */
@KayitSirasi(72)
@StilAraligi(23200)
public class DumanNinja extends Champion {
	// Görsel stiller (23200-23299; çizimleri istemcide client/efekt/stil/DumanNinjaEfektleri). Gece moru, zehir yeşili, çelik.
	public static final int STIL_DN_Q_YELPAZE = 23201;   // Beş Nokta Saldırısı: koniye açılan beş kunai izi (ışın; genişlik = uçtaki yarı en)
	public static final int STIL_DN_DUMAN = 23202;       // Alacakaranlık Perdesi: büyüyen mor-yeşil duman bulutu (yer; yarıçap = en büyük)
	public static final int STIL_DN_HALKA = 23203;       // Suikastçının Damgası halkası (yer; yalnız Akali'ye)
	public static final int STIL_DN_KAMA = 23204;        // güçlenmiş kama: elde yeşil ışıltı, ayakta halka (varlık)
	public static final int STIL_DN_SURIKEN = 23205;     // Çevik Silah shurikeni (mermi)
	public static final int STIL_DN_ISARET = 23206;      // Çevik Silah işareti: hedefin üstünde dönen shuriken (varlık)
	public static final int STIL_DN_ATILIS = 23207;      // atılma izi: mor şerit + yeşil çekirdek (ışın)
	public static final int STIL_DN_DARBE = 23208;       // kama/kunai isabeti: yeşil kıvılcım (patlama)
	public static final int STIL_DN_INFAZ = 23209;       // Kusursuz İnfaz ikinci atılma isabeti: büyük çapraz kesik (patlama)
	public static final int STIL_DN_ISARET_YER = 23210;  // işaretlenen duman noktası (yer)

	private static final int BES = 0, PERDE = 1, CEVIK = 2, INFAZ = 3;
	/** 3B model özel klipleri ({@code ModelAnimasyon.OZEL + n}; istemcide DumanNinjaModeli). */
	public static final int ANIM_KAMA = 0, ANIM_E_ATILMA = 1, ANIM_R_IKINCI = 2;

	public DumanNinja() {
		super("duman_ninja", "Akali");
	}

	static final class Veri {
		// Pasif halka
		Vec3 halkaMerkez;
		long halkaBitis;
		boolean halkaIcinde;
		int halkaGorsel = -1;
		Vec3 sonKonum;
		/** Güçlenmiş kama ve çıkış hızının bittiği oyun tiki. */
		long kamaBitis, cikisHizBitis;
		int kamaGorsel = -1;
		// W azalan hız
		long wHizBas, wHizBitis;
		double wHiz;
		// E işareti: duman noktası (varlık işareti IkiAsamali'de)
		Vec3 eNokta;
		int eGorsel = -1;
		// R ilk atılmanın zamanı
		long rIlk;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Beş Nokta Saldırısı", "Alacakaranlık Perdesi", "Çevik Silah", "Kusursuz İnfaz"};
	}

	@Override
	public String rol() {
		return "Suikastçı · Enerji";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Suikastçının Damgası",
				"Yeteneğinle hasar verdiğin şampiyonun çevresinde yalnız senin gördüğün bir halka belirir (4 sn). Halkanın içinde merkezden "
						+ "uzaklaşırken %30-60 hız kazanırsın. Halkadan çıkınca 4 sn içindeki sonraki vuruşun iki kat menzilli olur ve "
						+ "35-182 (seviyeye göre) (+%60 bonus SG) (+%55 YG) ek büyü hasarı verir; 2 sn rakip şampiyona bakarken hız kazanırsın."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Önündeki koniye beş kunai savurursun: 45-145 (+%65 SG) (+%60 YG) büyü hasarı. Koninin ucundakiler 0,5 sn %50 yavaşlar. "
						+ "110-70 enerji. (1,5 sn)",
				"Önüne duman bombası atarsın: 5-7 sn süren, büyüyen bir duman alanı. İçindeyken görünmezsin; saldırı ve yetenekler "
						+ "seni kısa süre açığa çıkarır, kuleler görür. 100 enerji kazanırsın, azami enerjin +100 olur, 2 sn'de azalan "
						+ "%30-50 hız. (20-16 sn)",
				"Shuriken fırlatıp geriye takla atarsın: 21-105 (+%30 SG) (+%33 YG) büyü. Vurduğu düşman ya da duman alanı 3 sn "
						+ "işaretlenir. Tekrar bas: işarete atılıp 49-245 (+%70 SG) (+%77 YG) büyü hasarı verirsin. 30 enerji. (16-10 sn)",
				"Nişangahtaki rakip şampiyonun içinden geçerek atılırsın: yoldakilere 110-330 (+%50 bonus SG) (+%30 YG) büyü. "
						+ "2,5 sn sonra 10 sn içinde tekrar bas: bakış yönüne atılıp yoldakilere eksik canlarına göre 70-210'dan "
						+ "210-630'a (+%30-90 YG) büyü hasarı verirsin. (120-60 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case BES -> Nisan.cizgi(lolBlok(BES, "menzil"), 2 * lolBlok(BES, "menzil") * Math.tan(Math.toRadians(lol().yetenek(BES).d("yarimAci"))));
			case PERDE -> Nisan.alan(lolBlok(PERDE, "mesafe"), lolBlok(PERDE, "yaricap"));
			case CEVIK -> Nisan.cizgi(lolBlok(CEVIK, "menzil"), lolBlok(CEVIK, "genislik"));
			case INFAZ -> Nisan.hedef(lolBlok(INFAZ, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case BES -> 30;
			case PERDE -> 16 * 20;
			case CEVIK -> 10 * 20;
			case INFAZ -> 60 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		if (slot == CEVIK) return IkiAsamali.acik(oyuncu, CEVIK);
		if (slot == INFAZ) return rTekrarHazir(oyuncu, durum);
		return false;
	}

	private static boolean rTekrarHazir(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return IkiAsamali.acik(oyuncu, INFAZ) && oyuncu.level().getGameTime() - v.rIlk >= durum.tick(INFAZ, "tekrarBekleme");
	}

	/** LoL hareket yeteneği (köklü/yere bağlıyken kullanılmaz): E'nin ikinci basışı ve R. E'nin ilk basışında shuriken yine atılır. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == INFAZ || (slot == CEVIK && IkiAsamali.acik(oyuncu, CEVIK));
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (slot != PERDE) GorunmezlikAlani.engelle(oyuncu, kilitSuresi(durum)); // yetenek görünmezliği bozar
		if (slot == CEVIK && IkiAsamali.acik(oyuncu, CEVIK)) {
			ikinciAtilis(oyuncu, durum, v);
			return false; // ikinci aşama yeni bekleme/bedel başlatmaz
		}
		if (slot == INFAZ && IkiAsamali.acik(oyuncu, INFAZ)) {
			if (rTekrarHazir(oyuncu, durum)) infazIkinci(oyuncu, durum, v);
			return false;
		}
		return switch (slot) {
			case BES -> besNokta(oyuncu, durum);
			case PERDE -> perde(oyuncu, durum, v);
			case CEVIK -> cevik(oyuncu, durum, v);
			case INFAZ -> infaz(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Ortak ----------------------------------------------------------------------------------------------------------

	/** Gizlenme kilidi (saldırı/yetenekten sonra): seviyeye göre 1 – 0,625 sn. */
	private static int kilitSuresi(PlayerState durum) {
		var w = durum.statlar == null ? null : durum.statlar.veri.yetenek(PERDE);
		if (w == null) return 20;
		int i = dilim(w.dizi("kilitEsikleri"), durum.statlar.seviye);
		return (int) Math.round(w.dizi("kilit").get(i).getAsDouble() * 20);
	}

	/** Seviye eşikleri dizisinde (ör. [1, 6, 11, 16]) bu seviyenin dilimi (0'dan). */
	private static int dilim(JsonArray esikler, int seviye) {
		int d = 0;
		for (int i = 0; i < esikler.size(); i++) if (seviye >= esikler.get(i).getAsInt()) d = i;
		return d;
	}

	private static Vec3 duz(Vec3 v) {
		Vec3 d = new Vec3(v.x, 0, v.z);
		return d.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : d.normalize();
	}

	/** Yetenek hasarı: şampiyona verirse pasif halkası kurulur. */
	private void yetenekHasari(ServerPlayer oyuncu, PlayerState durum, LivingEntity h, double hasar) {
		AbilityManager.ekHasar(oyuncu, h, hasar, Hasar.Tur.BUYU);
		GorselEfekt.patlama(oyuncu.level(), STIL_DN_DARBE, h.position().add(0, h.getBbHeight() * 0.55, 0), 0.9, 6);
		if (Katilim.sampiyonMu(h)) halkaKur(oyuncu, durum, h);
	}

	// --- Pasif: Suikastçının Damgası ---------------------------------------------------------------------------------

	private void halkaKur(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		if (simdi < v.kamaBitis || durum.statlar == null) return; // kama güçlüyken yeni halka kurulmaz
		var p = durum.statlar.veri.pasif;
		if (v.halkaGorsel >= 0) GorselEfekt.bitirYalniz(oyuncu, v.halkaGorsel);
		int sure = (int) Math.round(p.d("halkaSure") * 20);
		v.halkaMerkez = hedef.position();
		v.halkaBitis = simdi + sure;
		v.halkaIcinde = false;
		v.halkaGorsel = GorselEfekt.yerYalniz(oyuncu, STIL_DN_HALKA, v.halkaMerkez, LolVeri.blok(p.d("halkaYaricap")), sure);
	}

	private static double pasifHiz(PlayerState durum) {
		var p = durum.statlar.veri.pasif;
		return p.dizi("hiz").get(dilim(p.dizi("hizEsikleri"), durum.statlar.seviye)).getAsDouble();
	}

	private void pasifTick(ServerPlayer oyuncu, PlayerState durum, Veri v, long simdi) {
		if (durum.statlar == null) return;
		var p = durum.statlar.veri.pasif;
		Vec3 konum = oyuncu.position();
		Vec3 once = v.sonKonum == null ? konum : v.sonKonum;
		v.sonKonum = konum;
		if (v.halkaMerkez != null && simdi < v.halkaBitis) {
			double r = LolVeri.blok(p.d("halkaYaricap"));
			double dx = konum.x - v.halkaMerkez.x, dz = konum.z - v.halkaMerkez.z;
			boolean icinde = dx * dx + dz * dz <= r * r;
			if (icinde) {
				v.halkaIcinde = true;
				// Merkezden uzaklaşırken hız
				double mx = konum.x - once.x, mz = konum.z - once.z;
				if (mx * dx + mz * dz > 1.0E-4) durum.statlar.geciciEkle("hareket", "dn_halka", pasifHiz(durum), 3, simdi);
			} else if (v.halkaIcinde) {
				// Halkadan çıktı: güçlenmiş kama + çıkış hızı
				halkaBitir(oyuncu, v);
				v.kamaBitis = simdi + Math.round(p.d("kamaSure") * 20);
				v.cikisHizBitis = simdi + Math.round(p.d("hizSure") * 20);
				if (v.kamaGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.kamaGorsel, konum);
				v.kamaGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_DN_KAMA, oyuncu, 1, (int) (v.kamaBitis - simdi));
				oyuncu.level().playSound(null, konum.x, konum.y, konum.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.9F, 1.5F);
			}
		} else if (v.halkaMerkez != null) {
			halkaBitir(oyuncu, v);
		}
		// Çıkış hızı: yakındaki rakip şampiyona bakarken
		if (simdi < v.cikisHizBitis) {
			double yakin = LolVeri.blok(p.d("mcYakinMesafe"));
			Vec3 bakis = duz(oyuncu.getLookAngle());
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, konum, yakin, 3)) {
				if (!Katilim.sampiyonMu(e)) continue;
				if (duz(e.position().subtract(konum)).dot(bakis) > 0.5) {
					durum.statlar.geciciEkle("hareket", "dn_halka", pasifHiz(durum), 3, simdi);
					break;
				}
			}
		}
		if (v.kamaBitis != 0 && simdi >= v.kamaBitis) kamaBitir(oyuncu, v);
	}

	private void halkaBitir(ServerPlayer oyuncu, Veri v) {
		if (v.halkaGorsel >= 0) GorselEfekt.bitirYalniz(oyuncu, v.halkaGorsel);
		v.halkaGorsel = -1;
		v.halkaMerkez = null;
		v.halkaIcinde = false;
	}

	private void kamaBitir(ServerPlayer oyuncu, Veri v) {
		v.kamaBitis = 0;
		if (v.kamaGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.kamaGorsel, oyuncu.position());
		v.kamaGorsel = -1;
	}

	private static boolean kamaGuclu(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return oyuncu.level().getGameTime() < v.kamaBitis;
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return azamiEkSaldiriMenzili(oyuncu, durum);
	}

	/** Güçlü kama: saldırı menzili iki katı (sabit ek, taban menzil kadar). */
	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return kamaGuclu(oyuncu, durum) && durum.statlar != null ? LolVeri.blok(durum.statlar.veri.sayi("menzil")) : 0;
	}

	@Override
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return azamiEkSaldiriMenzili(oyuncu, durum);
	}

	/** Saldırı başlarken: duman görünmezliği bozulur, yeniden gizlenme kilitlenir. */
	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		GorunmezlikAlani.engelle(oyuncu, kilitSuresi(durum));
		if (kamaGuclu(oyuncu, durum)) ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_KAMA, 0);
		return true;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (!kamaGuclu(oyuncu, durum) || durum.statlar == null) return;
		kamaBitir(oyuncu, v);
		var p = durum.statlar.veri.pasif;
		int sv = Math.max(1, Math.min(18, durum.statlar.seviye));
		double ek = p.dizi("hasar").get(sv - 1).getAsDouble() + durum.bonusAd() * p.d("bonusAdOrani") + durum.ap() * p.d("apOrani");
		sonPasif = ek;
		if (hedef.isAlive()) Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.BUYU);
		GorselEfekt.patlama(oyuncu.level(), STIL_DN_DARBE, hedef.position().add(0, hedef.getBbHeight() * 0.55, 0), 1.4, 8);
		oyuncu.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9F, 1.4F);
	}

	// --- Q: Beş Nokta Saldırısı --------------------------------------------------------------------------------------

	private boolean besNokta(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		double boy = durum.blok(BES, "menzil");
		double uc = durum.blok(BES, "uc");
		double cosYari = Math.cos(Math.toRadians(durum.d(BES, "yarimAci")));
		Vec3 bas = oyuncu.position();
		Vec3 yon = duz(oyuncu.getLookAngle());
		double hasar = durum.d(BES, "hasar") + durum.ad() * durum.d(BES, "adOrani") + durum.ap() * durum.d(BES, "apOrani");
		int sayi = 0;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, bas, boy + 1.5, 2.5)) {
			Vec3 fark = new Vec3(e.getX() - bas.x, 0, e.getZ() - bas.z);
			double mesafe = fark.length();
			double kenar = Math.max(0, mesafe - e.getBbWidth() / 2);
			if (kenar > boy) continue;
			if (mesafe > 0.6 && fark.normalize().dot(yon) < cosYari) {
				// Koni kenarına değen gövde: açı payı (yarım genişlik / mesafe)
				double pay = Math.atan2(e.getBbWidth() / 2, mesafe);
				if (Math.acos(Math.max(-1, Math.min(1, fark.normalize().dot(yon)))) > Math.acos(cosYari) + pay) continue;
			}
			yetenekHasari(oyuncu, durum, e, hasar);
			if (kenar >= boy - uc && e.isAlive()) KitleKontrol.yavaslat(e, durum.tick(BES, "yavasSure"), durum.d(BES, "yavas"));
			sayi++;
		}
		sonQSayisi = sayi;
		double yari = boy * Math.tan(Math.acos(cosYari));
		GorselEfekt.isin(level, STIL_DN_Q_YELPAZE, bas.add(0, 1.1, 0).add(yon.scale(0.6)), bas.add(0, 1.0, 0).add(yon.scale(boy)), yari, 7);
		level.playSound(null, bas.x, bas.y, bas.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.9F, 1.8F);
		return true;
	}

	// --- W: Alacakaranlık Perdesi ------------------------------------------------------------------------------------

	private boolean perde(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		Vec3 yon = duz(oyuncu.getLookAngle());
		Vec3 son = Hedefleme.isinSonu(oyuncu, oyuncu.position().add(0, 0.6, 0), yon, durum.blok(PERDE, "mesafe"));
		Vec3 merkez = Hedefleme.zemineOturt(level, new Vec3(son.x, oyuncu.getY(), son.z), 3);
		int sure = durum.tick(PERDE, "sure");
		double r0 = durum.blok(PERDE, "yaricap"), r1 = durum.blok(PERDE, "mcYaricapSon");
		GorunmezlikAlani.kur(oyuncu, merkez, r0, r1, durum.tick(PERDE, "buyume"), sure);
		GorselEfekt.yer(level, STIL_DN_DUMAN, merkez, r1, sure);
		if (durum.statlar != null) {
			// Azami enerji +100 (alan sürdükçe), 0,4 sn'de 100 enerji
			durum.statlar.geciciEkle("maksEnerji", "dn_w_enerji", durum.d(PERDE, "maksEnerji"), sure, simdi);
			int adim = Math.max(1, durum.tick(PERDE, "enerjiSure"));
			double pay = durum.d(PERDE, "enerji") / adim;
			for (int i = 1; i <= adim; i++) {
				Zamanlayici.sonra(oyuncu, i, () -> {
					if (durum.statlar != null) durum.statlar.mana = Math.min(durum.statlar.maxMana(), durum.statlar.mana + pay);
				});
			}
		}
		v.wHiz = durum.d(PERDE, "hiz");
		v.wHizBas = simdi;
		v.wHizBitis = simdi + durum.tick(PERDE, "hizSure");
		level.playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.PLAYERS, 1.0F, 0.6F);
		level.playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.6F, 0.5F);
		return true;
	}

	// --- E: Çevik Silah ----------------------------------------------------------------------------------------------

	private boolean cevik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		eIsaretBitir(oyuncu, v);
		IkiAsamali.kapat(oyuncu, CEVIK);
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 duzBakis = duz(bakis);
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.35, 0).add(duzBakis.scale(0.5));
		double hiz = durum.blok(CEVIK, "hiz") / 20;
		int isaretSure = durum.tick(CEVIK, "isaretSure");
		double hasar = durum.d(CEVIK, "hasar") + durum.ad() * durum.d(CEVIK, "adOrani") + durum.ap() * durum.d(CEVIK, "apOrani");
		Mermi.firlat(new Mermi(oyuncu, bas, duzBakis, hiz, durum.blok(CEVIK, "menzil"))
				.genislik(durum.blok(CEVIK, "genislik") / 2)
				.maksIsabet(1)
				.gorsel(STIL_DN_SURIKEN, 0.7F)
				.iz(p -> {
					// Duman alanından geçen shuriken o noktayı işaretler (henüz bir düşman işaretlenmediyse)
					if (v.eNokta == null && IkiAsamali.hedef(oyuncu, CEVIK) == null && GorunmezlikAlani.iceren(oyuncu, p) != null) {
						v.eNokta = p;
						IkiAsamali.ac(oyuncu, CEVIK, isaretSure, null);
						v.eGorsel = GorselEfekt.yer(level, STIL_DN_ISARET_YER, p, 0.9, isaretSure);
					}
				})
				.isabet((h, m) -> {
					yetenekHasari(oyuncu, durum, h, hasar);
					eIsaretBitir(oyuncu, v);
					IkiAsamali.ac(oyuncu, CEVIK, isaretSure, h);
					v.eGorsel = GorselEfekt.varlik(level, STIL_DN_ISARET, h, 1, isaretSure);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.8F, 1.5F);
				}));
		// 0,15 sn sonra geriye takla (köklüyken / yere bağlıyken yapılmaz, shuriken yine atılır)
		Zamanlayici.sonra(oyuncu, 3, () -> {
			Vec3 geri = oyuncu.position().subtract(duzBakis.scale(durum.blok(CEVIK, "geri")));
			Vec3 son = Hedefleme.isinSonu(oyuncu, oyuncu.position().add(0, 0.6, 0), duzBakis.scale(-1), durum.blok(CEVIK, "geri"));
			Vec3 varis = new Vec3(son.x, geri.y, son.z);
			double gh = durum.blok(CEVIK, "mcGeriHiz") / 20;
			Hareket.atil(oyuncu, varis, gh, (int) Math.ceil(durum.blok(CEVIK, "geri") / gh) + 4, null, null);
		});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.5F);
		return true;
	}

	private void eIsaretBitir(ServerPlayer oyuncu, Veri v) {
		if (v.eGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.eGorsel, oyuncu.position());
		v.eGorsel = -1;
		v.eNokta = null;
	}

	private void ikinciAtilis(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = IkiAsamali.hedef(oyuncu, CEVIK);
		Vec3 nokta = v.eNokta;
		if (hedef != null && !Hedefleme.secilebilir(oyuncu, hedef)) return; // hedef alınamaz: tekrar edilemez
		if (hedef == null && nokta == null) return;
		IkiAsamali.kapat(oyuncu, CEVIK);
		eIsaretBitir(oyuncu, v);
		ServerLevel level = oyuncu.level();
		double hiz = durum.blok(CEVIK, "atilmaHiz") / 20;
		double hasar = durum.d(CEVIK, "ikinciHasar") + durum.ad() * durum.d(CEVIK, "ikinciAdOrani") + durum.ap() * durum.d(CEVIK, "ikinciApOrani");
		Set<LivingEntity> vurulan = new HashSet<>();
		Vec3 bas = oyuncu.position();
		java.util.function.Consumer<Vec3> iz = p -> yoldakiler(oyuncu, p, 0.9, vurulan, h -> yetenekHasari(oyuncu, durum, h, hasar));
		java.util.function.Consumer<LivingEntity> varinca = k -> {
			if (hedef != null && hedef.isAlive() && vurulan.add(hedef)) yetenekHasari(oyuncu, durum, hedef, hasar);
			GorselEfekt.isin(level, STIL_DN_ATILIS, bas.add(0, 1, 0), oyuncu.position().add(0, 1, 0), 0.6, 8);
		};
		int maks = (int) Math.ceil((hedef != null ? hedef.position() : nokta).distanceTo(bas) / hiz) + 10;
		boolean basladi = hedef != null ? Hareket.atil(oyuncu, hedef, hiz, maks, varinca, iz) : Hareket.atil(oyuncu, nokta, hiz, maks, varinca, iz);
		if (basladi) {
			ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_E_ATILMA, 0);
			level.playSound(null, bas.x, bas.y, bas.z, SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.9F, 1.4F);
		}
	}

	/** Atılma yolundaki düşmanlar (bu konuma {@code genislik} + gövde yarısı yakın), her biri bir kez. */
	private static void yoldakiler(ServerPlayer oyuncu, Vec3 p, double genislik, Set<LivingEntity> vurulan, java.util.function.Consumer<LivingEntity> is) {
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, p, genislik + 1.5, 2.5)) {
			double dx = e.getX() - p.x, dz = e.getZ() - p.z;
			double r = genislik + e.getBbWidth() / 2;
			if (dx * dx + dz * dz <= r * r && vurulan.add(e)) is.accept(e);
		}
	}

	// --- R: Kusursuz İnfaz -------------------------------------------------------------------------------------------

	private boolean infaz(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisanAlinanSampiyon(oyuncu, durum.blok(INFAZ, "menzil"));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.dusman_sampiyon_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, INFAZ)));
			return false;
		}
		Vec3 bas = oyuncu.position();
		Vec3 yon = duz(hedef.position().subtract(bas));
		double mesafe = Math.hypot(hedef.getX() - bas.x, hedef.getZ() - bas.z);
		double boy = Math.min(durum.blok(INFAZ, "enCokAtilma"), Math.max(durum.blok(INFAZ, "atilma"), mesafe + durum.blok(INFAZ, "enAzDevam")));
		double hasar = durum.d(INFAZ, "hasar") + durum.bonusAd() * durum.d(INFAZ, "bonusAdOrani") + durum.ap() * durum.d(INFAZ, "apOrani");
		if (!atilVeKes(oyuncu, durum, bas, yon, boy, durum.blok(INFAZ, "hiz") / 20, h -> yetenekHasari(oyuncu, durum, h, hasar))) return false;
		v.rIlk = oyuncu.level().getGameTime();
		IkiAsamali.ac(oyuncu, INFAZ, durum.tick(INFAZ, "tekrarSure"), null);
		oyuncu.level().playSound(null, bas.x, bas.y, bas.z, SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.5F, 1.8F);
		return true;
	}

	private void infazIkinci(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 bas = oyuncu.position();
		Vec3 yon = duz(oyuncu.getLookAngle());
		double taban = durum.d(INFAZ, "ikinciHasar") + durum.ap() * durum.d(INFAZ, "ikinciApOrani");
		double esik = durum.d(INFAZ, "infazEsigi"), enCok = durum.d(INFAZ, "enCokArtis");
		boolean basladi = atilVeKes(oyuncu, durum, bas, yon, durum.blok(INFAZ, "ikinciAtilma"), durum.blok(INFAZ, "ikinciHiz") / 20, h -> {
			double eksik = 1 - h.getHealth() / Math.max(1, h.getMaxHealth());
			double hasar = taban * (1 + enCok * Math.min(1, eksik / (1 - esik)));
			sonR2 = hasar;
			yetenekHasari(oyuncu, durum, h, hasar);
			GorselEfekt.patlama(oyuncu.level(), STIL_DN_INFAZ, h.position().add(0, h.getBbHeight() * 0.55, 0), 2.0, 10);
		});
		if (!basladi) return;
		IkiAsamali.kapat(oyuncu, INFAZ);
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_R_IKINCI, 0);
		oyuncu.level().playSound(null, bas.x, bas.y, bas.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.6F);
	}

	/** Düz atılma; yoldaki düşmanlara (çarpışma yarıçapı {@code genislik}) bir kez {@code is}. */
	private boolean atilVeKes(ServerPlayer oyuncu, PlayerState durum, Vec3 bas, Vec3 yon, double boy, double hiz,
			java.util.function.Consumer<LivingEntity> is) {
		Vec3 son = Hedefleme.isinSonu(oyuncu, bas.add(0, 0.6, 0), yon, boy);
		Vec3 varis = new Vec3(son.x, bas.y, son.z);
		double genislik = durum.blok(INFAZ, "genislik");
		Set<LivingEntity> vurulan = new HashSet<>();
		ServerLevel level = oyuncu.level();
		boolean basladi = Hareket.atil(oyuncu, varis, hiz, (int) Math.ceil(boy / hiz) + 6,
				k -> GorselEfekt.isin(level, STIL_DN_ATILIS, bas.add(0, 1, 0), oyuncu.position().add(0, 1, 0), 0.8, 10),
				p -> yoldakiler(oyuncu, p, genislik, vurulan, is));
		if (basladi) yoldakiler(oyuncu, bas, genislik, vurulan, is);
		return basladi;
	}

	// --- Tick, hasar, temizlik ---------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		pasifTick(oyuncu, durum, v, simdi);
		// W: 2 sn'de azalan hız
		if (durum.statlar != null && simdi < v.wHizBitis) {
			double kalan = (v.wHizBitis - simdi) / (double) Math.max(1, v.wHizBitis - v.wHizBas);
			durum.statlar.geciciEkle("hareket", "dn_w", v.wHiz * kalan, 2, simdi);
		}
		if (v.eNokta != null && !IkiAsamali.acik(oyuncu, CEVIK)) eIsaretBitir(oyuncu, v);
	}

	/** Duman alanında hasar alan Akali kısa süre açığa çıkar (Minecraft uyarlaması, json mcHasarAciga). */
	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!(hedef instanceof ServerPlayer p) || hasar <= 0) return;
		PlayerState durum = AbilityManager.durumVarsa(p, this);
		if (durum == null) return;
		GorunmezlikAlani.hasarAldi(p, durum.tick(PERDE, "mcHasarAciga"));
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		GorunmezlikAlani.kaldir(oyuncu);
		IkiAsamali.temizle(oyuncu);
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		GorunmezlikAlani.kaldir(oyuncu);
	}

	// --- Testler için ------------------------------------------------------------------------------------------------

	/** Son güçlü kama ek hasarı, son R ikinci hasarı (LoL birimi), son Q'nun vurduğu birim sayısı. */
	public static double sonPasif, sonR2;
	public static int sonQSayisi;

	/** Güçlü kama hazır mı? */
	public static boolean kamaHazir(ServerPlayer oyuncu, PlayerState durum) {
		return kamaGuclu(oyuncu, durum);
	}

	/** Pasif halkası kurulu mu? */
	public static boolean halkaVar(PlayerState durum) {
		Veri v = durum.veri();
		return v.halkaMerkez != null;
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("DumanNinja.sonOlcum", () -> { sonPasif = 0; sonR2 = 0; sonQSayisi = 0; }); }
}
