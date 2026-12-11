package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Itme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Rüzgar Perisi (Janna esinli): rüzgârla dostlarını koruyan, rakibi savuran büyülü destek. Parti 18 (parçasız).
 * <ul>
 *   <li>Pasif – Kanat Esintisi: ona bakan yakındaki dostlara hareket hızı; normal vuruşları bonus hareket hızıyla ek büyü.</li>
 *   <li>1 – Dönen Hortum: ilk basış hortumu kurar (3 sn dolar), ikinci basış bakılan yöne yollar; dolum menzili, hızı,
 *       hasarı ve havaya kaldırmayı büyütür.</li>
 *   <li>2 – Esinti Oku: pasif hareket hızı; etkin hedefe yavaşlatan rüzgâr oku.</li>
 *   <li>3 – Hava Kalkanı: dosta (ya da kendine) kalkan ve kalkan sürerken saldırı gücü. Yetenekleri rakip şampiyonu
 *       yavaşlatınca / havaya kaldırınca beklemesi kısalır.</li>
 *   <li>4 – Şifa Kasırgası: çevredeki rakipleri iter, 3 sn kanal boyunca çevredeki dostları iyileştirir.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → ruzgar_perisi}).
 */
@KayitSirasi(55)
@StilAraligi(18100)
public class RuzgarPerisi extends Champion {
	// Görsel stiller (18100-18199; çizimleri istemcide client/efekt/stil/RuzgarPerisiEfektleri)
	public static final int STIL_RP_DOLUM = 18101;     // dolan hortum (yer: yarıçap = dolum oranı işareti)
	public static final int STIL_RP_HORTUM = 18102;    // giden hortum (mermi; boyut = dolum)
	public static final int STIL_RP_ESINTI = 18103;    // Esinti Oku (mermi)
	public static final int STIL_RP_ISABET = 18104;    // rüzgâr çarpması (patlama)
	public static final int STIL_RP_KALKAN = 18105;    // Hava Kalkanı (varlık)
	public static final int STIL_RP_KASIRGA = 18106;   // Şifa Kasırgası (varlık: çevresinde dönen rüzgâr)
	public static final int STIL_RP_SIFA = 18107;      // kasırganın iyileştirdiği dost (patlama)

	private static final int HORTUM = 0, ESINTI = 1, KALKAN = 2, KASIRGA = 3;

	public RuzgarPerisi() {
		super("ruzgar_perisi", "Janna");
	}

	static final class Veri {
		boolean qDoluyor;
		long qBas;
		Vec3 qNokta;
		int qGorsel;
		long botBirak;
		LivingEntity eHedef;
		int eKalan;
		int rGorsel;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Uğultulu Kasırga", "Meltem", "Fırtınanın Gözü", "Muson"};
	}

	@Override
	public String rol() {
		return "Destek · Büyülü Destek";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Pupa Yeli",
				"Sana bakan yakındaki dost şampiyonlar %6 hareket hızı kazanır. Normal vuruşların bonus hareket hızının %30'u kadar ek büyü hasarı verir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Önünde bir hortum kurarsın; 3 sn boyunca dolar. Tekrar basınca (ya da dolunca) baktığın yöne gider: içinden geçtiği düşmanlara "
						+ "55-195 (+%50 YG) büyü (dolduğu her saniye +10-30 (+%10 YG)) ve 0,5-1,25 sn havaya kaldırma. Dolum menzili ve hızı da artırır. (14 sn)",
				"Pasif: +%6-10 (+%2/100 YG) hareket hızı. Etkin: hedefe rüzgâr oku: 55-175 (+%50 YG) (+bonus hareket hızının %30'u) büyü ve "
						+ "2 sn %20-36 (+%6/100 YG) yavaşlatma. (8-6 sn)",
				"Dosta ya da kendine 4 sn 80-240 (+%55 YG) kalkan; kalkan sürerken +10-30 (+%10 YG) saldırı gücü. Yeteneklerin bir rakip şampiyonu "
						+ "yavaşlatınca ya da havaya kaldırınca bu beklemenin %20'si iner. (16-12 sn)",
				"Çevrendeki düşmanları uzağa itersin (yakındakiler daha uzağa), sonra 3 sn kanal yaparsın: 0,25 sn'de bir çevrendeki dostlara (sen dahil) "
						+ "25-50 (+%12,5 YG) can. Sersemletme ve susturma kanalı keser. (130-100 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case HORTUM -> Nisan.cizgi(lolBlok(HORTUM, aktifSureler != null && aktifSureler[HORTUM] > 0 ? "menzilEnCok" : "menzil"),
					lolBlok(HORTUM, "genislik"));
			case ESINTI -> Nisan.hedef(lolBlok(ESINTI, "menzil"));
			case KALKAN -> Nisan.dost(lolBlok(KALKAN, "menzil"));
			case KASIRGA -> Nisan.cevre(lolBlok(KASIRGA, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case HORTUM -> 14 * 20;
			case ESINTI -> 7 * 20;
			case KALKAN -> 14 * 20;
			case KASIRGA -> 115 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == HORTUM && v.qDoluyor;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		if (durum.statlar == null) return false;
		Veri v = durum.veri();
		if (Kanal.aktif(oyuncu)) return false;
		return switch (slot) {
			case HORTUM -> hortum(oyuncu, durum, v);
			case ESINTI -> esinti(oyuncu, durum);
			case KALKAN -> kalkan(oyuncu, durum, v);
			case KASIRGA -> kasirga(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Ortak --------------------------------------------------------------------------------------------------------------

	/** Bonus hareket hızı (LoL birimi): toplam − taban. */
	static double bonusHareket(PlayerState durum) {
		Statlar st = durum.statlar;
		return st == null ? 0 : Math.max(0, st.hareketHizi() - st.veri.sayi("hareketHizi"));
	}

	private static boolean sampiyonMu(LivingEntity e) {
		return e instanceof ServerPlayer || e instanceof Kukla;
	}

	/** Yeteneğin rakip şampiyonu yavaşlatması / havaya kaldırması: Hava Kalkanı beklemesinin %20'si (yetenek başına bir kez). */
	private void kalkanIadesi(PlayerState durum, LivingEntity e, boolean[] verildi) {
		if (verildi[0] || !sampiyonMu(e) || durum.derece(KALKAN) <= 0 || durum.sayaclar[KALKAN] <= 0) return;
		verildi[0] = true;
		int iade = (int) Math.round(bekleme(KALKAN, durum) * durum.d(KALKAN, "iade"));
		durum.sayaclar[KALKAN] = Math.max(0, durum.sayaclar[KALKAN] - iade);
	}

	// --- Pasif: Kanat Esintisi -----------------------------------------------------------------------------------------------

	private void pasifTick(ServerPlayer oyuncu, PlayerState durum) {
		if (oyuncu.tickCount % 10 != 0) return;
		var ps = durum.statlar.veri.pasif;
		double r = LolVeri.blok(ps.d("menzil"));
		double esik = Math.cos(Math.toRadians(ps.d("bakisAci")));
		long simdi = oyuncu.level().getGameTime();
		for (LivingEntity e : KitleKontrol.alandakiDostlar(oyuncu, oyuncu.position(), r, 6)) {
			if (e == oyuncu || !sampiyonMu(e)) continue;
			Statlar st = Hasar.statlar(e);
			if (st == null) continue;
			Vec3 bana = oyuncu.position().subtract(e.position());
			Vec3 bakis = e.getLookAngle();
			Vec3 b = new Vec3(bakis.x, 0, bakis.z), y = new Vec3(bana.x, 0, bana.z);
			if (b.lengthSqr() < 1.0E-4 || y.lengthSqr() < 1.0E-4) continue;
			if (b.normalize().dot(y.normalize()) < esik) continue;
			st.geciciEkle("hareket", "rp_pasif", ps.d("hiz"), 12, simdi);
		}
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null) return;
		double ek = bonusHareket(durum) * durum.statlar.veri.pasif.d("hizOrani");
		if (ek > 0) Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.BUYU);
	}

	// --- 1: Dönen Hortum -----------------------------------------------------------------------------------------------------

	private boolean hortum(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (v.qDoluyor) {
			hortumYolla(oyuncu, durum, v);
			return false; // ikinci basış: bekleme ilk basışta başladı
		}
		Vec3 duz = Hedefleme.duzBakis(oyuncu);
		v.qDoluyor = true;
		v.qBas = level.getGameTime();
		v.qNokta = oyuncu.position().add(duz.scale(1.2)).add(0, 0.1, 0);
		v.botBirak = v.qBas + 15 + oyuncu.getRandom().nextInt(25);
		int dolum = durum.tick(HORTUM, "dolum");
		v.qGorsel = GorselEfekt.yer(level, STIL_RP_DOLUM, v.qNokta, durum.blok(HORTUM, "genislik") / 2, dolum + 2);
		level.playSound(null, v.qNokta.x, v.qNokta.y, v.qNokta.z, SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.5F, 1.6F);
		return true;
	}

	/** Dolum oranı (0..1). */
	private static double dolumOrani(PlayerState durum, Veri v, long simdi) {
		int dolum = Math.max(1, durum.tick(HORTUM, "dolum"));
		return Math.min(1, (simdi - v.qBas) / (double) dolum);
	}

	private void hortumYolla(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		double k = dolumOrani(durum, v, simdi);
		double saniye = k * durum.d(HORTUM, "dolum");
		v.qDoluyor = false;
		if (v.qGorsel > 0) GorselEfekt.bitir(level, v.qGorsel, v.qNokta);
		v.qGorsel = 0;
		double menzil = durum.blok(HORTUM, "menzil") + (durum.blok(HORTUM, "menzilEnCok") - durum.blok(HORTUM, "menzil")) * k;
		double hiz = (durum.blok(HORTUM, "hiz") + (durum.blok(HORTUM, "hizEnCok") - durum.blok(HORTUM, "hiz")) * k) / 20;
		double hasar = durum.d(HORTUM, "hasar") + durum.ap() * durum.d(HORTUM, "apOrani")
				+ saniye * (durum.d(HORTUM, "saniyeHasar") + durum.ap() * durum.d(HORTUM, "saniyeApOrani"));
		int hava = (int) Math.round((durum.d(HORTUM, "hava") + (durum.d(HORTUM, "havaEnCok") - durum.d(HORTUM, "hava")) * k) * 20);
		boolean[] iade = {false};
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		Vec3 bas = v.qNokta.add(0, 0.9, 0);
		Mermi.firlat(new Mermi(oyuncu, bas, yon, hiz, menzil)
				.genislik(durum.blok(HORTUM, "genislik") / 2 + 0.3)
				.maksIsabet(Integer.MAX_VALUE)
				.gorsel(STIL_RP_HORTUM, (float) (0.8 + 0.6 * k))
				.isabet((e, m) -> {
					if (e instanceof Yapi) return;
					Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
					if (e.isAlive()) {
						KitleKontrol.havayaKaldir(e, hava, 1.0 + 0.4 * k);
						kalkanIadesi(durum, e, iade);
					}
					GorselEfekt.patlama(level, STIL_RP_ISABET, e.getBoundingBox().getCenter(), 1.0, 7);
				}));
		level.playSound(null, bas.x, bas.y, bas.z, SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.8F + 0.4F * (float) k);
	}

	// --- 2: Esinti Oku -------------------------------------------------------------------------------------------------------

	private boolean esinti(ServerPlayer oyuncu, PlayerState durum) {
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, durum.blok(ESINTI, "menzil") + 1);
		if (hedef == null) return false;
		ServerLevel level = oyuncu.level();
		Zamanlayici.sonra(oyuncu, durum.tick(ESINTI, "gecikme"), () -> {
			if (!oyuncu.isAlive() || !hedef.isAlive()) return;
			double hasar = durum.d(ESINTI, "hasar") + durum.ap() * durum.d(ESINTI, "apOrani") + bonusHareket(durum) * durum.d(ESINTI, "hareketOrani");
			double yavas = Math.min(0.99, durum.d(ESINTI, "yavas") + durum.ap() * durum.d(ESINTI, "yavasApOrani"));
			boolean[] iade = {false};
			Vec3 bas = Hedefleme.namlu(oyuncu, 0.6, 0.3, 0.2);
			Mermi.firlat(new Mermi(oyuncu, bas, hedef.getBoundingBox().getCenter().subtract(bas), durum.blok(ESINTI, "hiz") / 20,
					durum.blok(ESINTI, "menzil") + 6)
					.takip(hedef)
					.filtre(e -> e == hedef)
					.maksIsabet(1)
					.gorsel(STIL_RP_ESINTI, 0.5F)
					.isabet((e, m) -> {
						Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
						if (e.isAlive() && !(e instanceof Yapi)) {
							KitleKontrol.yavaslat(e, durum.tick(ESINTI, "yavasSure"), yavas);
							kalkanIadesi(durum, e, iade);
						}
						GorselEfekt.patlama(level, STIL_RP_ISABET, m.konum(), 0.7, 6);
					}));
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST, SoundSource.PLAYERS, 0.7F, 1.5F);
		});
		return true;
	}

	// --- 3: Hava Kalkanı -----------------------------------------------------------------------------------------------------

	private boolean kalkan(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisanAlinanDost(oyuncu, durum.blok(KALKAN, "menzil") + 1);
		if (hedef == null) hedef = oyuncu;
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(KALKAN, "sure");
		double miktar = durum.d(KALKAN, "kalkan") + durum.ap() * durum.d(KALKAN, "apOrani");
		kalkanBitir(v);
		Destek.kalkan(hedef, (float) miktar, sure, "rp_e");
		Statlar st = Hasar.statlar(hedef);
		if (st != null) st.geciciEkle("ad", "rp_e_sg", durum.d(KALKAN, "sg") + durum.ap() * durum.d(KALKAN, "sgApOrani"), sure, level.getGameTime());
		v.eHedef = hedef;
		v.eKalan = sure;
		GorselEfekt.varlik(level, STIL_RP_KALKAN, hedef, 1, sure);
		if (hedef != oyuncu) {
			Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0);
			Vec3 son = hedef.getBoundingBox().getCenter();
			GorselEfekt.mermi(level, STIL_RP_ESINTI, bas, son.subtract(bas), 1.8, bas.distanceTo(son), 0.4, hedef);
		}
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.BREEZE_IDLE_GROUND, SoundSource.PLAYERS, 1.0F, 1.4F);
		return true;
	}

	/** Kalkan kırılınca saldırı gücü de gider (LoL: kalkan sürdükçe). */
	private void kalkanTick(Veri v) {
		if (v.eHedef == null) return;
		if (--v.eKalan <= 0 || !v.eHedef.isAlive() || Destek.kalkanKalan(v.eHedef, "rp_e") <= 0) kalkanBitir(v);
	}

	private void kalkanBitir(Veri v) {
		if (v.eHedef != null) {
			Statlar st = Hasar.statlar(v.eHedef);
			if (st != null) st.geciciKaldir("rp_e_sg");
		}
		v.eHedef = null;
		v.eKalan = 0;
	}

	// --- 4: Şifa Kasırgası ---------------------------------------------------------------------------------------------------

	private boolean kasirga(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(KASIRGA, "yaricap");
		double itme = durum.blok(KASIRGA, "itme");
		int itmeSure = Math.max(1, durum.tick(KASIRGA, "itmeSure"));
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 4)) {
			if (e instanceof Yapi) continue;
			Vec3 fark = e.position().subtract(oyuncu.position());
			double d = Math.sqrt(fark.x * fark.x + fark.z * fark.z);
			// Yakın olan daha uzağa (kenardakiler yarısı kadar; oran TAHMİN, LoL "yakınlığa göre")
			double mesafe = itme * (1 - 0.5 * Math.min(1, d / r));
			Itme.it(oyuncu, e, fark, mesafe, mesafe / itmeSure, 0, null, null);
		}
		int kanal = durum.tick(KASIRGA, "kanal");
		int aralik = Math.max(1, durum.tick(KASIRGA, "aralik"));
		v.rGorsel = GorselEfekt.varlik(level, STIL_RP_KASIRGA, oyuncu, r, kanal + 2);
		Kanal.baslat(oyuncu, kanal, true, (p, gecen) -> {
			if (gecen % aralik == 0) {
				double can = durum.d(KASIRGA, "iyilesme") + durum.ap() * durum.d(KASIRGA, "apOrani");
				for (LivingEntity d : KitleKontrol.alandakiDostlar(oyuncu, oyuncu.position(), r, 4)) {
					Destek.iyilestir(d, (float) can, false);
					if (gecen % (aralik * 4) == 0) GorselEfekt.patlama(level, STIL_RP_SIFA, d.position().add(0, 1, 0), 0.8, 8);
				}
			}
			return true;
		}, () -> kasirgaBitti(oyuncu, v), () -> kasirgaBitti(oyuncu, v));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST, SoundSource.PLAYERS, 1.5F, 0.6F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.8F, 0.8F);
		return true;
	}

	private void kasirgaBitti(ServerPlayer oyuncu, Veri v) {
		if (v.rGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.rGorsel, oyuncu.position());
		v.rGorsel = 0;
	}

	// --- Tick / HUD ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		pasifTick(oyuncu, durum);
		// Esinti Oku pasifi: hareket hızı (derece başı + YG)
		double hh = durum.derece(ESINTI) > 0 && durum.statlar.derece[ESINTI] > 0
				? durum.d(ESINTI, "pasifHiz") + durum.ap() * durum.d(ESINTI, "pasifHizApOrani") : 0;
		if (Math.abs(durum.statlar.kalici("hareket", "rp_w") - hh) > 1.0E-6) durum.statlar.kaliciAyarla("hareket", "rp_w", hh);
		kalkanTick(v);
		if (v.qDoluyor) {
			long simdi = oyuncu.level().getGameTime();
			// 3 sn dolunca kendiliğinden gider; bot rastgele bir anda bırakır
			if (simdi - v.qBas >= durum.tick(HORTUM, "dolum") || oyuncu instanceof com.kuzencraft.sampiyonlar.mac.Bot && simdi >= v.botBirak) {
				hortumYolla(oyuncu, durum, v);
			}
		}
	}

	private void sifirla(ServerPlayer oyuncu, Veri v) {
		if (v.qGorsel > 0 && v.qNokta != null) GorselEfekt.bitir(oyuncu.level(), v.qGorsel, v.qNokta);
		v.qGorsel = 0;
		v.qDoluyor = false;
		kalkanBitir(v);
		kasirgaBitti(oyuncu, v);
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
		Kanal.kes(oyuncu);
		Zamanlayici.temizle(oyuncu);
		sifirla(oyuncu, v);
		if (durum.statlar != null) durum.statlar.kaliciAyarla("hareket", "rp_w", 0);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.qDoluyor ? 1 : 0, 0, v.eKalan, 0};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static boolean hortumDoluyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.qDoluyor;
	}

	/** Testte dolumu belirli bir saniyeye sarar. */
	public static void dolumaSar(ServerPlayer oyuncu, PlayerState durum, double saniye) {
		Veri v = durum.veri();
		v.qBas = oyuncu.level().getGameTime() - Math.round(saniye * 20);
	}
}
