package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.ModelBayraklari;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.YetenekEvrimi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Boşluk Avcısı (Kha'Zix esinli): yalnız avı sezen, evrilen orman suikastçısı. Parti 20; ortak {@link YetenekEvrimi}
 * ({@link YetenekEvrimi.Tur#SECIM}: ultinin her derecesi = 6/11/16. seviyede bir evrim puanı, 2 sn evrilme) ve
 * {@link Hedefleme#yalnizMi}.
 * <ul>
 *   <li>Pasif – Pusu İçgüdüsü: rakip görüşünden çıkınca (ya da ultiyle) sonraki şampiyon vuruşu ek büyü hasarı ve yavaşlatma.</li>
 *   <li>1 – Yarık Pençe: yakın hedefe fiziksel hasar; yalnız hedefe ×2,1. Evrim (Hilal Pençeler): vuruş ve pençe menzili artar,
 *       yalnıza vurunca beklemenin %45'i iade.</li>
 *   <li>2 – Diken Atışı: ilk birimde patlayan diken; patlamanın içindeysen iyileşirsin. Evrim (Diken Yelpazesi): konide üç diken,
 *       yavaşlatır (yalnıza daha çok), şampiyonu açığa çıkarır.</li>
 *   <li>3 – Av Sıçrayışı: noktaya sıçrar, inişte alan hasarı. Evrim (Zar Kanatlar): menzil 1000, şampiyon katılımında bekleme sıfırlanır.</li>
 *   <li>4 – Gölge Kılığı: kısa görünmezlik + hız, pasif hazır; pencerede bir kez daha basılır. Evrim (Bukalemun Kabuk): daha uzun
 *       görünmezlik, toplam üç basış.</li>
 * </ul>
 * Evrimler görünüşü de değiştirir ({@code ModelBayraklari}: {@link #BAYRAK_PENCE}, {@link #BAYRAK_DIKEN}, {@link #BAYRAK_KANAT},
 * {@link #BAYRAK_KABUK}). Sayılar {@code lol_degerleri.json → bosluk_avcisi}.
 */
@KayitSirasi(61)
@StilAraligi(20100)
public class BoslukAvcisi extends Champion implements YetenekEvrimi.Evrilen {
	// Görsel stiller (20100-20199; çizimleri istemcide client/efekt/stil/BoslukAvcisiEfektleri)
	public static final int STIL_BA_PENCE = 20101;     // Yarık Pençe izi (patlama)
	public static final int STIL_BA_DIKEN = 20102;     // diken (mermi)
	public static final int STIL_BA_PATLAMA = 20103;   // diken patlaması (patlama)
	public static final int STIL_BA_INIS = 20104;      // sıçrayış inişi (patlama)
	public static final int STIL_BA_KILIK = 20105;     // Gölge Kılığı'na giriş dumanı (patlama)
	public static final int STIL_BA_PUSU = 20106;      // pasif hazır: pençelerde mor kıvılcım (varlık)
	public static final int STIL_BA_EVRIM = 20107;     // evrilme kozası (varlık)

	/** Görünüş bayrakları (evrilen yuva = bit; model dosyası BoslukAvcisiModeli gösterir). */
	public static final int BAYRAK_PENCE = 0, BAYRAK_DIKEN = 1, BAYRAK_KANAT = 2, BAYRAK_KABUK = 3;

	private static final int PENCE = 0, DIKEN = 1, SICRAYIS = 2, KILIK = 3;

	public BoslukAvcisi() {
		super("bosluk_avcisi", "Kha'Zix");
	}

	static final class Veri {
		boolean pusu;
		int pusuGorsel;
		/** Gölge Kılığı: kalan basış, pencere sonu, sonraki basışın açıldığı an (oyun zamanı). */
		int rKalan, pencereKalan;
		long rPencere, rSonraki;
		int evrimGorsel = -1;
		long botEvrim;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Korkularından Beslen", "Hiçlik Dikenleri", "Çullan", "Hiçlik Saldırısı"};
	}

	@Override
	public String rol() {
		return "Orman · Suikastçı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Görünmez Tehdit", "Rakip seni göremez olunca (ya da Gölge Kılığı'yla) rakip şampiyona sonraki vuruşun "
				+ "22-141 (+%50 bonus SG) ek büyü hasarı verir ve 2 sn %25 yavaşlatır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Yakındaki hedefe pençe: 80-180 (+%105 bonus SG) fiziksel. Hedefin yakınında kendi dostu yoksa (yalnız) hasar ×2,1. "
						+ "Evrim: vuruş ve pençe menzili artar, yalnız hedefe beklemenin %45'i geri gelir. (4 sn)",
				"Diken fırlatırsın; ilk birimde patlar: 75-195 (+%100 bonus SG) fiziksel. Patlamanın içindeysen 55-135 (+%50 YG) iyileşirsin. "
						+ "Evrim: konide üç diken, %40 yavaşlatma (yalnıza %60), vurulan şampiyon 2,25 sn görünür. (9 sn)",
				"Bir noktaya sıçrarsın; inişte çevreye 65-205 (+%40 bonus SG) fiziksel. "
						+ "Evrim: menzil 1000 olur, şampiyon katılımında bekleme sıfırlanır. (20-12 sn)",
				"1,25 sn görünmez olur, %40 hızlanırsın; Pusu İçgüdüsü hazırlanır. 12 sn içinde bir kez daha kullanılır. "
						+ "6/11/16. seviyede (her derece) bir yeteneğini evrimleştirebilirsin (Y). "
						+ "Evrim: görünmezlik 2 sn, toplam üç kullanım. (100-70 sn)",
		};
	}

	// --- Evrim kuralı -------------------------------------------------------------------------------------------------------

	@Override
	public YetenekEvrimi.Tur evrimTuru() {
		return YetenekEvrimi.Tur.SECIM;
	}

	/** Ultinin her derecesi bir puan (LoL: 6/11/16; kum havuzunda 3 derece = 3 puan). */
	@Override
	public int evrimPuani(ServerPlayer p, PlayerState s) {
		return s.statlar == null ? 0 : s.statlar.derece[KILIK];
	}

	@Override
	public void evrildi(ServerPlayer p, PlayerState s, int slot) {
		ModelBayraklari.ayarla(p, slot, true);
		GorselEfekt.patlama(p.level(), STIL_BA_KILIK, p.position().add(0, 1, 0), 1.6, 12);
	}

	private static boolean ev(PlayerState durum, int slot) {
		return YetenekEvrimi.evrildi(durum, slot);
	}

	// --- Gösterge / bekleme -------------------------------------------------------------------------------------------------

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		boolean evQ = YetenekEvrimi.gostergeEvrildi(id(), PENCE), evE = YetenekEvrimi.gostergeEvrildi(id(), SICRAYIS);
		return switch (slot) {
			case PENCE -> Nisan.hedef(lolBlok(PENCE, "menzil") + (evQ ? lolBlok(PENCE, "evrimMenzil") : 0));
			case DIKEN -> Nisan.cizgi(lolBlok(DIKEN, "menzil"), lolBlok(DIKEN, "genislik"));
			case SICRAYIS -> Nisan.alan(lolBlok(SICRAYIS, evE ? "evrimMenzil" : "menzil"), lolBlok(SICRAYIS, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case PENCE -> 4 * 20;
			case DIKEN -> 9 * 20;
			case SICRAYIS -> 16 * 20;
			case KILIK -> 85 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == SICRAYIS;
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		if (slot != KILIK) return false;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		return v.rKalan > 0 && simdi < v.rPencere && simdi >= v.rSonraki;
	}

	@Override
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return ev(durum, PENCE) ? durum.blok(PENCE, "evrimMenzil") : 0;
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return surekliEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return surekliEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		if (durum.statlar == null) return false;
		Veri v = durum.veri();
		return switch (slot) {
			case PENCE -> pence(oyuncu, durum);
			case DIKEN -> diken(oyuncu, durum);
			case SICRAYIS -> sicrayis(oyuncu, durum);
			case KILIK -> kilik(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Ortak ---------------------------------------------------------------------------------------------------------------

	/** Yalnızlık yarıçapı (blok; LoL 425 birim). */
	public static double yalnizYaricap(PlayerState durum) {
		return durum.blok(PENCE, "yalnizYaricap");
	}

	private static double bonusAd(PlayerState durum) {
		return durum.statlar == null ? 0 : durum.statlar.bonusAd();
	}

	private static boolean vurulabilir(LivingEntity e) {
		return !(e instanceof Yapi);
	}

	// --- 1: Yarık Pençe -----------------------------------------------------------------------------------------------------

	private boolean pence(ServerPlayer oyuncu, PlayerState durum) {
		double menzil = durum.blok(PENCE, "menzil") + (ev(durum, PENCE) ? durum.blok(PENCE, "evrimMenzil") : 0);
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, menzil + 1);
		if (hedef == null || !vurulabilir(hedef)) return false;
		Zamanlayici.sonra(oyuncu, durum.tick(PENCE, "gecikme"), () -> {
			if (!oyuncu.isAlive() || !hedef.isAlive()) return;
			// LoL: yalnızlık atışın sonunda denetlenir
			boolean yalniz = Hedefleme.yalnizMi(hedef, yalnizYaricap(durum));
			double hasar = durum.d(PENCE, "hasar") + bonusAd(durum) * durum.d(PENCE, "bonusAdOrani");
			if (yalniz) hasar *= durum.d(PENCE, "yalnizCarpan");
			Hasar.yetenek(oyuncu, hedef, hasar, Hasar.Tur.FIZIKSEL);
			if (yalniz && ev(durum, PENCE)) {
				durum.sayaclar[PENCE] = (int) Math.round(durum.sayaclar[PENCE] * (1 - durum.d(PENCE, "evrimIade")));
			}
			ServerLevel level = oyuncu.level();
			GorselEfekt.patlama(level, STIL_BA_PENCE, hedef.getBoundingBox().getCenter(), yalniz ? 1.5 : 1.0, 8);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, yalniz ? 0.7F : 1.1F);
		});
		return true;
	}

	// --- 2: Diken Atışı -----------------------------------------------------------------------------------------------------

	private boolean diken(ServerPlayer oyuncu, PlayerState durum) {
		boolean evrim = ev(durum, DIKEN);
		Vec3 bakis = Hedefleme.duzBakis(oyuncu);
		Zamanlayici.sonra(oyuncu, durum.tick(DIKEN, "gecikme"), () -> {
			if (!oyuncu.isAlive()) return;
			ServerLevel level = oyuncu.level();
			Set<LivingEntity> vurulan = new HashSet<>();
			boolean[] iyilesti = {false};
			double aci = Math.toRadians(durum.d(DIKEN, "evrimAci"));
			for (int k = evrim ? -1 : 0; k <= (evrim ? 1 : 0); k++) {
				Vec3 y = bakis.yRot((float) (aci * k));
				Mermi.firlat(new Mermi(oyuncu, Hedefleme.namlu(oyuncu, 0.6, 0.3, 0.2), y, durum.blok(DIKEN, "hiz") / 20, durum.blok(DIKEN, "menzil"))
						.genislik(durum.blok(DIKEN, "genislik") / 2 + 0.2)
						.maksIsabet(1)
						.filtre(e -> vurulabilir(e) && !vurulan.contains(e))
						.gorsel(STIL_BA_DIKEN, 0.45F)
						.isabet((ilk, m) -> patla(oyuncu, durum, m.konum(), evrim, vurulan, iyilesti)));
			}
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.8F, 1.5F);
		});
		return true;
	}

	private void patla(ServerPlayer oyuncu, PlayerState durum, Vec3 nokta, boolean evrim, Set<LivingEntity> vurulan, boolean[] iyilesti) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(DIKEN, "yaricap");
		double hasar = durum.d(DIKEN, "hasar") + bonusAd(durum) * durum.d(DIKEN, "bonusAdOrani");
		String takim = Takimlar.takimi(oyuncu);
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, nokta, r, 3)) {
			if (!vurulabilir(e) || !vurulan.add(e)) continue; // her düşmana bir diken kümesi
			boolean yalniz = evrim && Hedefleme.yalnizMi(e, yalnizYaricap(durum));
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
			if (evrim && e.isAlive()) {
				KitleKontrol.yavaslat(e, durum.tick(DIKEN, "evrimYavasSure"), durum.d(DIKEN, yalniz ? "evrimYalnizYavas" : "evrimYavas"));
				if (takim != null && Katilim.sampiyonMu(e)) EkGorus.aciga(takim, e, Mac.oyunSuresi() + durum.tick(DIKEN, "evrimAciga"));
			}
		}
		// İyileşme: patlamanın içindeysen (atış başına bir kez)
		double dx = oyuncu.getX() - nokta.x, dz = oyuncu.getZ() - nokta.z;
		if (!iyilesti[0] && dx * dx + dz * dz <= r * r) {
			iyilesti[0] = true;
			Destek.iyilestir(oyuncu, (float) (durum.d(DIKEN, "iyilesme") + durum.ap() * durum.d(DIKEN, "apOrani")));
		}
		GorselEfekt.patlama(level, STIL_BA_PATLAMA, nokta, r, 9);
		level.playSound(null, nokta.x, nokta.y, nokta.z, SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.PLAYERS, 1.0F, 0.8F);
	}

	// --- 3: Av Sıçrayışı ----------------------------------------------------------------------------------------------------

	private boolean sicrayis(ServerPlayer oyuncu, PlayerState durum) {
		double menzil = durum.blok(SICRAYIS, ev(durum, SICRAYIS) ? "evrimMenzil" : "menzil");
		Vec3 nokta = Hedefleme.yereNisan(oyuncu, menzil);
		if (nokta == null) return false;
		ServerLevel level = oyuncu.level();
		double yatay = Math.hypot(nokta.x - oyuncu.getX(), nokta.z - oyuncu.getZ());
		Hareket.atilYay(oyuncu, nokta, durum.d(SICRAYIS, "mcHiz"), Math.max(1, yatay * 0.25), 6, kim -> {
			double r = durum.blok(SICRAYIS, "yaricap");
			double hasar = durum.d(SICRAYIS, "hasar") + bonusAd(durum) * durum.d(SICRAYIS, "bonusAdOrani");
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
				if (vurulabilir(e)) Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
			}
			GorselEfekt.patlama(level, STIL_BA_INIS, oyuncu.position().add(0, 0.2, 0), r, 10);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 0.9F, 1.2F);
		}, null);
		oyuncu.resetFallDistance();
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1.0F, 1.3F);
		return true;
	}

	// --- 4: Gölge Kılığı ----------------------------------------------------------------------------------------------------

	private boolean kilik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		long simdi = oyuncu.level().getGameTime();
		boolean evrim = ev(durum, KILIK);
		boolean tekrar = v.rKalan > 0 && simdi < v.rPencere;
		if (tekrar) {
			v.rKalan--;
		} else {
			v.rKalan = (int) durum.d(KILIK, evrim ? "evrimBasis" : "basis") - 1;
			v.rPencere = simdi + durum.tick(KILIK, "pencere");
		}
		v.rSonraki = simdi + durum.tick(KILIK, "tekrarGecikme");
		int sure = durum.tick(KILIK, evrim ? "evrimGorunmezlik" : "gorunmezlik");
		Gorunmezlik.ver(oyuncu, sure);
		durum.statlar.geciciEkle("hareket", "ba_r_hiz", durum.d(KILIK, "hiz"), sure, simdi);
		v.pusu = true;
		ServerLevel level = oyuncu.level();
		GorselEfekt.patlama(level, STIL_BA_KILIK, oyuncu.position().add(0, 1, 0), 1.3, 12);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.8F, 0.7F);
		// İlk basış: bedel ve bekleme (bekleme pencere boyunca dolu tutulur, son basışta / pencere bitince işlemeye başlar).
		// Tekrar basış bedelsiz: false = bekleme yeniden kurulmaz.
		return !tekrar;
	}

	// --- Pasif / kancalar ---------------------------------------------------------------------------------------------------

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (!v.pusu || !Katilim.sampiyonMu(hedef) || durum.statlar == null) return;
		v.pusu = false;
		LolVeri.Yetenek p = durum.statlar.veri.pasif;
		double ek = LolVeri.seviyeArasi(p.d("hasar1"), p.d("hasar18"), durum.statlar.seviye) + bonusAd(durum) * p.d("bonusAdOrani");
		Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.BUYU);
		if (hedef.isAlive()) KitleKontrol.yavaslat(hedef, (int) Math.round(p.d("yavasSure") * 20), p.d("yavas"));
		GorselEfekt.patlama(oyuncu.level(), STIL_BA_PENCE, hedef.getBoundingBox().getCenter(), 1.3, 8);
	}

	@Override
	public void katilim(ServerPlayer oyuncu, PlayerState durum, LivingEntity olen, int tickOnce) {
		if (ev(durum, SICRAYIS) && Katilim.sampiyonMu(olen)) durum.sayaclar[SICRAYIS] = 0;
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		// Pasif: rakip takım seni göremiyor (sis, çalı, görünmezlik)
		if (!v.pusu && simdi % 5 == 0) {
			String takim = Takimlar.takimi(oyuncu);
			if (Gorunmezlik.aktif(oyuncu)) v.pusu = true;
			else if (takim != null && Mac.mactaMi(oyuncu)) {
				String rakip = Takimlar.MAVI.equals(takim) ? Takimlar.KIRMIZI : Takimlar.MAVI;
				if (Sis.gizliMi(rakip, oyuncu)) v.pusu = true;
			}
		}
		if (v.pusu && v.pusuGorsel == 0) v.pusuGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_BA_PUSU, oyuncu, 1, 20 * 600);
		else if (!v.pusu && v.pusuGorsel != 0) {
			GorselEfekt.bitir(oyuncu.level(), v.pusuGorsel, oyuncu.position());
			v.pusuGorsel = 0;
		}
		// Gölge Kılığı penceresi: bekleme dolu tutulur; pencere bitince ya da basış kalmayınca işlemeye başlar
		if (v.rPencere > 0) {
			if (simdi >= v.rPencere || v.rKalan <= 0 && simdi >= v.rSonraki) {
				v.rPencere = 0;
				v.rKalan = 0;
			} else {
				durum.sayaclar[KILIK] = Math.max(durum.sayaclar[KILIK], durum.maksSayaclar[KILIK]);
			}
		}
		v.pencereKalan = v.rPencere > 0 && v.rKalan > 0 ? (int) (v.rPencere - simdi) : 0;
		// Evrim: görünüş bayrakları (yeniden bağlanınca da) ve evrilme kozası
		for (int i = 0; i < 4; i++) ModelBayraklari.ayarla(oyuncu, i, ev(durum, i));
		int bekleyen = YetenekEvrimi.bekleyen(durum);
		if (bekleyen >= 0 && v.evrimGorsel < 0) v.evrimGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_BA_EVRIM, oyuncu, 1, 50);
		else if (bekleyen < 0 && v.evrimGorsel >= 0) {
			GorselEfekt.bitir(oyuncu.level(), v.evrimGorsel, oyuncu.position());
			v.evrimGorsel = -1;
		}
	}

	private static void sifirla(ServerPlayer oyuncu, Veri v) {
		if (v.pusuGorsel != 0) GorselEfekt.bitir(oyuncu.level(), v.pusuGorsel, oyuncu.position());
		v.pusuGorsel = 0;
		v.rKalan = 0;
		v.rPencere = 0;
		v.pencereKalan = 0;
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		sifirla(oyuncu, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = com.kuzencraft.sampiyonlar.champion.AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		sifirla(oyuncu, v);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, 0, v.pencereKalan};
	}

	@Override
	public com.kuzencraft.sampiyonlar.mac.BotKurali botKurali() {
		return new BoslukAvcisiBotu();
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static boolean pusuHazir(PlayerState durum) {
		Veri v = durum.veri();
		return v.pusu;
	}

	public static int kilikKalan(PlayerState durum) {
		Veri v = durum.veri();
		return v.rPencere > 0 ? v.rKalan : 0;
	}

	public static void kilikSar(PlayerState durum, long simdi) {
		Veri v = durum.veri();
		v.rSonraki = simdi;
	}
}
