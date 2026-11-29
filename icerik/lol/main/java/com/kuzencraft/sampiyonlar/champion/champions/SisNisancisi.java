package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kamuflaj;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Sis Nişancısı (Sis Nişancısı esinli): kara sisin içinden dönmüş, kendi boyundan büyük eski bir kalıntı topu taşıyan bir kurtarıcı.
 * <ul>
 *   <li>Pasif – Kurtuluş: düşman şampiyona isabet işaret koyar, sonraki isabet işareti tüketir: mevcut canın %1-10'u ek hasar
 *       ve bir Sis yükü. Ölen birimlerden Sis hayaletleri çıkar; topladıkça kalıcı SG, her 20'de menzil ve kritik kazanır.
 *       Vuruşları ek hasar verir ve hedefin hızının bir kısmını çalar.</li>
 *   <li>1 – Delen Karanlık: bakış yönüne anlık, delip geçen kara ışın: düşmanlara hasar + yavaşlatma, dostlara şifa.</li>
 *   <li>2 – Son Kucak: kara sis fırlatır; ilk düşmana yapışır, 1 sn sonra onu ve çevresini kökler.</li>
 *   <li>3 – Kara Sis Laneti: 1 sn sonra çevresini sisle sarar: kendisi ve sise giren dostlar kamufle olur ve hızlanır.</li>
 *   <li>4 – Şafak Gölgesi: 1 sn sonra haritayı geçen ışın: düşman şampiyonlara hasar ve görüş, dostlara kalkan.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → sis_nisancisi}). Son Kucak ve Şafak Gölgesi rüzgar duvarına takılır.
 */
@KayitSirasi(50)
@StilAraligi(16300)
public class SisNisancisi extends Champion {
	// Görsel stiller (16300-16399; çizimleri istemcide client/efekt/stil/SisNisancisiEfektleri)
	public static final int STIL_SN_Q = 16301;          // Delen Karanlık: kara-yeşil ışın (ışın)
	public static final int STIL_SN_W = 16302;          // Son Kucak: kara sis küresi (mermi)
	public static final int STIL_SN_YAPIS = 16303;      // Son Kucak yapıştı: hedefi saran sis dalları (varlık)
	public static final int STIL_SN_SIS = 16304;        // Kara Sis Laneti: çevrede koyu sis bulutu (varlık, boyut = yarıçap)
	public static final int STIL_SN_R = 16305;          // Şafak Gölgesi: dev altın-beyaz ışın (ışın)
	public static final int STIL_SN_RUH = 16306;        // Sis hayaleti: süzülen soluk yeşil ruh (yer)
	public static final int STIL_SN_ISARET = 16307;     // Kurtuluş işareti: hedefin üstünde kara sis halkası (varlık)
	public static final int STIL_SN_ISABET = 16308;     // yeşil-beyaz kıvılcım (patlama)
	public static final int STIL_SN_KALKAN = 16309;     // Şafak Gölgesi kalkanı: gövdede altın ışık (varlık)

	private static final int Q = 0, W = 1, E = 2, R = 3;
	/** Hayalet çıkma zarı (testler 0 yapar: hep çıkar). */
	public static DoubleSupplier zar = Math::random;

	public SisNisancisi() {
		super("sis_nisancisi", "Sis Nişancısı");
	}

	record Ruh(Vec3 konum, long bitis, int gorsel) {}

	static final class Veri {
		int sis;
		final Map<LivingEntity, Long> isaret = new HashMap<>();
		final Map<LivingEntity, Long> bagisik = new HashMap<>();
		final Map<LivingEntity, Integer> isaretGorsel = new HashMap<>();
		final List<Ruh> ruhlar = new ArrayList<>();
		int qKalan = -1;
		Vec3 qYon;
		LivingEntity wHedef;
		Vec3 wSonKonum;
		long wPatlama;
		int eHazirlik = -1, eKalan, eGorsel;
		int rKalan = -1;
		Vec3 rBas, rYon;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Alacakaranlık Işını", "Yapışkan Pus", "Pus Peçesi", "Diyar Aşan Işın"};
	}

	@Override
	public String rol() {
		return "Destek · Nişancı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Sis Hasadı",
				"Düşman şampiyona isabetin 4 sn işaret koyar; sonraki isabet işareti tüketir: mevcut canının %1-10'u ek fiziksel ve "
						+ "1 Sis. Ölen düşmanlardan Sis hayaletleri çıkar (şampiyon hep, minyon bazen); üstünden geçince toplarsın. "
						+ "Sis başına +0,75 SG, her 20 Sis'te +20 menzil ve +%10 kritik. Vuruşların +%20 SG ek fiziksel verir ve "
						+ "hedefin hızının %10-20'sini 0,5 sn çalar."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"0,4 sn sonra baktığın yöne delip geçen kara ışın: düşmanlara 30-130 (+%60 bonus SG) fiziksel ve 1-2 sn %15 "
						+ "yavaşlatma; sana ve değdiği dostlara 40-120 (+%40 bonus SG) (+%35 YG) şifa. Her vuruşun beklemeyi 1 sn "
						+ "kısaltır. (15 sn)",
				"Kara sis fırlatırsın: ilk düşmana 70-230 (+%90 bonus SG) fiziksel; 1 sn sonra o ve yanındakiler 1,25-2,25 sn "
						+ "köklenir. (11 sn)",
				"1 sn sonra seni sis sarar: 6-8 sn kamufle olursun (yakındaki rakip açığa çıkarır), sise giren dost şampiyonlar da; "
						+ "kamufle olanlar %20 hızlanır. Saldırınca kısa süre açıkta kalırsın. (26-20 sn)",
				"1 sn sonra haritayı geçen ışın: düşman şampiyonlara 250-550 (+%115 bonus SG) (+%70 YG) fiziksel ve 3 sn görüş; "
						+ "sana ve geniş şeritteki dost şampiyonlara 3 sn 120-200 (+%50 YG) (+Sis başına 1,5) kalkan. (140-100 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case Q -> Nisan.cizgi(lolBlok(Q, "menzil"), lolBlok(Q, "genislik"));
			case W -> Nisan.cizgi(lolBlok(W, "menzil"), lolBlok(W, "genislik"));
			case E -> Nisan.cevre(lolBlok(E, "yaricap"));
			case R -> Nisan.cizgi(60, lolBlok(R, "genislik")).haritada(lolBlok(R, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case Q -> 15 * 20;
			case W -> 11 * 20;
			case E -> 26 * 20;
			case R -> 140 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case Q -> {
				if (v.qKalan >= 0) yield false;
				v.qYon = oyuncu.getLookAngle();
				v.qKalan = Math.max(0, durum.tick(Q, "gecikme"));
				oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 1.0F, 1.4F);
				yield true;
			}
			case W -> sonKucak(oyuncu, durum, v);
			case E -> {
				if (v.eHazirlik >= 0) yield false;
				v.eHazirlik = Math.max(0, durum.tick(E, "hazirlik"));
				oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.5F, 0.6F);
				yield true;
			}
			case R -> {
				if (v.rKalan >= 0) yield false;
				// LoL: hazırlık başındaki konumdan atılır
				v.rBas = oyuncu.position().add(0, 1.0, 0);
				Vec3 b = oyuncu.getLookAngle();
				Vec3 d = new Vec3(b.x, 0, b.z);
				v.rYon = d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
				v.rKalan = Math.max(0, durum.tick(R, "hazirlik"));
				oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 2.0F, 0.6F);
				yield true;
			}
			default -> false;
		};
	}

	// --- Pasif: Kurtuluş -----------------------------------------------------------------------------------------------------

	/** Pasif yalnız düşman şampiyonlara (oyuncu ya da kukla) işler. */
	private static boolean sampiyon(LivingEntity e) {
		return e instanceof ServerPlayer || e instanceof Kukla;
	}

	/** İsabet: işaret yoksa koyar, varsa tüketir (ek hasar + 1 Sis). */
	private void isaretle(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity e) {
		if (durum.statlar == null || !sampiyon(e) || !e.isAlive()) return;
		var p = durum.statlar.veri.pasif;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		Long is = v.isaret.get(e);
		if (is != null && is > simdi) {
			v.isaret.remove(e);
			Integer g = v.isaretGorsel.remove(e);
			if (g != null) GorselEfekt.bitir(level, g, e.position());
			v.bagisik.put(e, simdi + Math.round(p.d("isaretBagisiklik") * 20));
			double yuzde = LolVeri.seviyeArasi(p.d("canYuzde", 1), p.d("canYuzde", 2), durum.statlar.seviye);
			double can = Hasar.lolOlcekli(e) ? e.getHealth() : e.getHealth() * Hasar.VANILLA_OLCEK;
			Hasar.procHasar(oyuncu, e, can * yuzde, Hasar.Tur.FIZIKSEL);
			sisEkle(oyuncu, durum, v, 1);
			GorselEfekt.patlama(level, STIL_SN_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.4, 10);
			return;
		}
		Long b = v.bagisik.get(e);
		if (b != null && b > simdi) return;
		int sure = (int) Math.round(p.d("isaretSure") * 20);
		v.isaret.put(e, simdi + sure);
		Integer eski = v.isaretGorsel.put(e, GorselEfekt.varlik(level, STIL_SN_ISARET, e, 1, sure));
		if (eski != null) GorselEfekt.bitir(level, eski, e.position());
	}

	private void sisEkle(ServerPlayer oyuncu, PlayerState durum, Veri v, int n) {
		v.sis += n;
		sisStatlari(durum, v);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.8F, 1.6F);
	}

	/** Sis: yük başına SG; her 20 yükte menzil ve kritik; %100 üstü kritik can çalmaya döner. */
	private static void sisStatlari(PlayerState durum, Veri v) {
		Statlar st = durum.statlar;
		if (st == null) return;
		var p = st.veri.pasif;
		int adim = v.sis / (int) p.d("menzilAdim");
		st.kaliciAyarla("ad", "sn_sis", v.sis * p.d("sisSg"));
		st.kaliciAyarla("menzil", "sn_sis", adim * p.d("menzilEk"));
		st.kaliciAyarla("kritik", "sn_sis", adim * p.d("kritikEk"));
		st.kaliciAyarla("canCalma", "sn_sis", 0);
		double fazla = Math.max(0, st.bonus("kritik") - 1);
		st.kaliciAyarla("canCalma", "sn_sis", fazla * p.d("fazlaKritikCanCalma"));
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		Kamuflaj.boz(oyuncu, 35);
		if (durum.statlar == null || hedef instanceof Yapi) return;
		var p = durum.statlar.veri.pasif;
		// Kalıntı Topu: +%20 SG ek fiziksel, hedefin hızının %10-20'si 0,5 sn
		Hasar.procHasar(oyuncu, hedef, durum.ad() * p.d("vurusOran"), Hasar.Tur.FIZIKSEL);
		Statlar hs = Hasar.statlar(hedef);
		if (hs != null) {
			int k = kademe(durum);
			durum.statlar.geciciEkle("hareketDuz", "sn_calma", hs.hareketHizi() * p.d("hizCalma", k),
					(int) Math.round(p.d("hizSure") * 20), oyuncu.level().getGameTime());
		}
		isaretle(oyuncu, durum, v, hedef);
		// LoL: her vuruş Delen Karanlık'ın kalan beklemesini 1 sn kısaltır
		durum.sayaclar[Q] = Math.max(0, durum.sayaclar[Q] - durum.tick(Q, "vurusIade"));
	}

	private static int kademe(PlayerState durum) {
		var esikler = durum.statlar.veri.pasif.dizi("seviyeler");
		int k = 1;
		for (int i = 0; i < esikler.size(); i++) if (durum.statlar.seviye >= esikler.get(i).getAsInt()) k = i + 1;
		return k;
	}

	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		// Kamufle birim (Sis Nişancısı ya da sisteki dostu) hasar verince açığa çıkar (LoL: 1,75 sn sonra yeniden kamufle)
		if (kaynak.getEntity() != null) Kamuflaj.hasarVerdi(kaynak.getEntity(), 35);
	}

	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (!(olen.level() instanceof ServerLevel level) || olen instanceof Yapi) return;
		for (ServerPlayer p : level.players()) {
			PlayerState s = AbilityManager.durumVarsa(p, this);
			if (s == null || s.statlar == null || olen == p || p.isSpectator() || p.isAlliedTo(olen)) continue; // maçta ölü = izleyici
			var pasif = s.statlar.veri.pasif;
			if (p.distanceTo(olen) > LolVeri.blok(pasif.d("ruhMenzil"))) continue;
			int adet;
			if (sampiyon(olen) || olen instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari) {
				adet = 1;
			} else if (olen instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar) {
				adet = 2;
			} else if (olen instanceof com.kuzencraft.sampiyonlar.mac.Minyon m) {
				boolean buyuk = m.tur() == com.kuzencraft.sampiyonlar.mac.Minyon.Tur.KUSATMA || m.tur() == com.kuzencraft.sampiyonlar.mac.Minyon.Tur.SUPER;
				boolean kendi = kaynak.getEntity() == p;
				if (buyuk && !kendi) adet = 1;
				else adet = zar.getAsDouble() < pasif.d(kendi ? "kendiSans" : "sans") ? 1 : 0;
			} else {
				adet = 0;
			}
			Veri v = s.veri();
			int sure = (int) Math.round(pasif.d("ruhSure") * 20);
			for (int i = 0; i < adet; i++) {
				Vec3 k = olen.position().add(i * 0.8, 0, 0);
				v.ruhlar.add(new Ruh(k, level.getGameTime() + sure, GorselEfekt.yer(level, STIL_SN_RUH, k, 0.6, sure)));
			}
		}
	}

	private void ruhTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.ruhlar.isEmpty() || durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		double r = LolVeri.blok(durum.statlar.veri.pasif.d("toplamaMenzil")) + oyuncu.getBbWidth() / 2;
		for (Iterator<Ruh> it = v.ruhlar.iterator(); it.hasNext();) {
			Ruh ruh = it.next();
			if (ruh.bitis() <= simdi) {
				it.remove();
				continue;
			}
			double dx = ruh.konum().x - oyuncu.getX(), dz = ruh.konum().z - oyuncu.getZ();
			if (dx * dx + dz * dz <= r * r && Math.abs(ruh.konum().y - oyuncu.getY()) < 3) {
				it.remove();
				ruhTopla(oyuncu, durum, v, ruh);
			}
		}
	}

	private void ruhTopla(ServerPlayer oyuncu, PlayerState durum, Veri v, Ruh ruh) {
		GorselEfekt.bitir(oyuncu.level(), ruh.gorsel(), ruh.konum());
		GorselEfekt.patlama(oyuncu.level(), STIL_SN_ISABET, ruh.konum().add(0, 1, 0), 0.9, 8);
		sisEkle(oyuncu, durum, v, 1);
	}

	/** Bir çizgiye değen hayaletleri toplar (Delen Karanlık, Şafak Gölgesi). */
	private void cizgidekiRuhlar(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 bas, Vec3 yon, double uzunluk, double yaricap) {
		for (Iterator<Ruh> it = v.ruhlar.iterator(); it.hasNext();) {
			Ruh ruh = it.next();
			if (cizgiyeUzaklik(ruh.konum().add(0, 1, 0), bas, yon, uzunluk) <= yaricap + 0.5) {
				it.remove();
				ruhTopla(oyuncu, durum, v, ruh);
			}
		}
	}

	/** Noktanın yatay düzlemde [bas, bas + yon·uzunluk] doğru parçasına uzaklığı (yon birim vektör). */
	private static double cizgiyeUzaklik(Vec3 n, Vec3 bas, Vec3 yon, double uzunluk) {
		Vec3 d = new Vec3(yon.x, 0, yon.z);
		double l = d.length();
		if (l < 1.0E-6) return n.distanceTo(bas);
		d = d.scale(1 / l);
		double ux = n.x - bas.x, uz = n.z - bas.z;
		double t = Math.max(0, Math.min(uzunluk, ux * d.x + uz * d.z));
		double px = bas.x + d.x * t - n.x, pz = bas.z + d.z * t - n.z;
		return Math.sqrt(px * px + pz * pz);
	}

	/** Çizgideki dost şampiyonlar (kendin hariç). */
	private static List<LivingEntity> cizgidekiDostlar(ServerPlayer oyuncu, Vec3 bas, Vec3 yon, double uzunluk, double yaricap) {
		Vec3 orta = bas.add(new Vec3(yon.x, 0, yon.z).normalize().scale(uzunluk / 2));
		List<LivingEntity> sonuc = new ArrayList<>();
		for (LivingEntity d : KitleKontrol.alandakiDostlar(oyuncu, orta, uzunluk / 2 + yaricap + 1, 6)) {
			if (d == oyuncu || !sampiyon(d)) continue;
			if (cizgiyeUzaklik(d.position(), bas, yon, uzunluk) <= yaricap + d.getBbWidth() / 2) sonuc.add(d);
		}
		return sonuc;
	}

	// --- 1: Delen Karanlık ---------------------------------------------------------------------------------------------------

	private void delenKaranlik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 yon = v.qYon.normalize();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.45, 0);
		double uzunluk = durum.blok(Q, "menzil"), yaricap = durum.blok(Q, "genislik") / 2;
		double hasar = durum.d(Q, "hasar") + durum.bonusAd() * durum.d(Q, "bonusAdOrani");
		double yavas = durum.d(Q, "yavas") + durum.bonusAd() / 100 * durum.d(Q, "yavasBonusAd") + durum.ap() / 100 * durum.d(Q, "yavasAp");
		int yavasSure = durum.tick(Q, "yavasSure");
		for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, bas, yon, uzunluk, yaricap)) {
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
			if (!e.isAlive()) continue;
			KitleKontrol.yavaslat(e, yavasSure, Math.min(0.99, yavas));
			isaretle(oyuncu, durum, v, e);
			GorselEfekt.patlama(level, STIL_SN_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.2, 8);
		}
		float sifa = (float) (durum.d(Q, "iyilestirme") + durum.bonusAd() * durum.d(Q, "iyiBonusAd") + durum.ap() * durum.d(Q, "iyiAp"));
		Destek.iyilestir(oyuncu, sifa);
		for (LivingEntity d : cizgidekiDostlar(oyuncu, oyuncu.position(), yon, uzunluk, yaricap)) Destek.iyilestir(d, sifa);
		cizgidekiRuhlar(oyuncu, durum, v, oyuncu.position(), yon, uzunluk, yaricap);
		GorselEfekt.isin(level, STIL_SN_Q, bas.add(yon.scale(1.8)), bas.add(yon.scale(uzunluk)), yaricap * 2, 8);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.6F, 1.6F);
	}

	// --- 2: Son Kucak --------------------------------------------------------------------------------------------------------

	private boolean sonKucak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.45, 0).add(bakis.scale(0.6));
		double hasar = durum.d(W, "hasar") + durum.bonusAd() * durum.d(W, "bonusAdOrani");
		int yapisma = durum.tick(W, "yapisma");
		Mermi.firlat(new Mermi(oyuncu, bas, bakis, durum.blok(W, "hiz") / 20, durum.blok(W, "menzil"))
				.maksIsabet(1)
				.genislik(durum.blok(W, "genislik") / 2)
				.gorsel(STIL_SN_W, 0.7F)
				.isabet((h, m) -> {
					Hasar.yetenek(oyuncu, h, hasar, Hasar.Tur.FIZIKSEL);
					isaretle(oyuncu, durum, v, h);
					v.wHedef = h;
					v.wSonKonum = h.position();
					v.wPatlama = level.getGameTime() + yapisma;
					GorselEfekt.varlik(level, STIL_SN_YAPIS, h, 1, yapisma + 4);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.SCULK_CLICKING, SoundSource.PLAYERS, 1.5F, 0.7F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2F, 0.8F);
		return true;
	}

	private void sonKucakTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.wPatlama <= 0) return;
		if (v.wHedef != null && v.wHedef.isAlive()) v.wSonKonum = v.wHedef.position();
		if (oyuncu.level().getGameTime() < v.wPatlama) return;
		v.wPatlama = 0;
		v.wHedef = null;
		int kok = durum.tick(W, "kok");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, v.wSonKonum, durum.blok(W, "yaricap"), 3)) {
			KitleKontrol.kokle(e, kok);
			GorselEfekt.varlik(oyuncu.level(), STIL_SN_YAPIS, e, 2, kok);
		}
		oyuncu.level().playSound(null, v.wSonKonum.x, v.wSonKonum.y, v.wSonKonum.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 0.8F, 1.4F);
	}

	// --- 3: Kara Sis Laneti --------------------------------------------------------------------------------------------------

	private void sisBaslat(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		v.eKalan = durum.tick(E, "sure");
		v.eGorsel = GorselEfekt.varlik(level, STIL_SN_SIS, oyuncu, durum.blok(E, "yaricap"), v.eKalan);
		Kamuflaj.ver(oyuncu, v.eKalan, durum.blok(E, "acigaMenzil"));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.6F, 1.6F);
	}

	private void sisTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.eKalan <= 0) return;
		v.eKalan--;
		ServerLevel level = oyuncu.level();
		double aciga = durum.blok(E, "acigaMenzil");
		double hiz = durum.d(E, "hareket") + durum.ap() / 100 * durum.d(E, "hareketAp");
		// Sise giren dost şampiyonlar da kalan süre kamufle olur; kamufle olanlar hızlanır
		for (LivingEntity d : KitleKontrol.alandakiDostlar(oyuncu, oyuncu.position(), durum.blok(E, "yaricap"), 3)) {
			if (d != oyuncu && sampiyon(d) && !Kamuflaj.aktif(d) && v.eKalan > 0) Kamuflaj.ver(d, v.eKalan, aciga);
		}
		for (LivingEntity d : KitleKontrol.alandakiDostlar(oyuncu, oyuncu.position(), 40, 8)) {
			if (!Kamuflaj.aktif(d)) continue;
			Statlar st = Hasar.statlar(d);
			if (st != null) st.geciciEkle("hareket", "sn_e", hiz, 3, level.getGameTime());
		}
	}

	// --- 4: Şafak Gölgesi ----------------------------------------------------------------------------------------------------

	private void safakGolgesi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double menzil = Mermi.haritaMenzili(level, v.rBas, v.rYon, durum.blok(R, "menzil"));
		double yaricap = durum.blok(R, "genislik") / 2;
		double hasar = durum.d(R, "hasar") + durum.bonusAd() * durum.d(R, "bonusAdOrani") + durum.ap() * durum.d(R, "apOrani");
		int gorus = durum.tick(R, "gorus");
		String takim = Takimlar.takimi(oyuncu);
		Mermi.firlat(new Mermi(oyuncu, v.rBas, v.rYon, durum.blok(R, "hiz") / 20, menzil)
				.maksIsabet(Integer.MAX_VALUE)
				.duvardanGecer() // LoL: küresel ışın araziden geçer (ilk kayada sönüyordu)
				.dikeyPay(durum.d(R, "mcDikeyPay"))
				.genislik(yaricap)
				.filtre(SisNisancisi::sampiyon)
				.isabet((h, m) -> {
					Hasar.yetenek(oyuncu, h, hasar, Hasar.Tur.FIZIKSEL);
					isaretle(oyuncu, durum, v, h);
					com.kuzencraft.sampiyonlar.mac.EkGorus.aciga(takim, h, com.kuzencraft.sampiyonlar.mac.Mac.oyunSuresi() + gorus);
					GorselEfekt.patlama(level, STIL_SN_ISABET, h.position().add(0, h.getBbHeight() * 0.6, 0), 2.0, 12);
				}));
		// Kalkan: kendine ve geniş şeritteki dost şampiyonlara
		float kalkan = (float) (durum.d(R, "kalkan") + durum.ap() * durum.d(R, "kalkanAp") + v.sis * durum.d(R, "kalkanSis"));
		int sure = durum.tick(R, "kalkanSure");
		Destek.kalkan(oyuncu, kalkan, sure, "sn_r");
		GorselEfekt.varlik(level, STIL_SN_KALKAN, oyuncu, 1, sure);
		for (LivingEntity d : cizgidekiDostlar(oyuncu, v.rBas, v.rYon, menzil, durum.blok(R, "dostGenislik") / 2)) {
			Destek.kalkan(d, kalkan, sure, "sn_r");
			GorselEfekt.varlik(level, STIL_SN_KALKAN, d, 1, sure);
		}
		cizgidekiRuhlar(oyuncu, durum, v, v.rBas, v.rYon, menzil, yaricap);
		GorselEfekt.isin(level, STIL_SN_R, v.rBas.add(v.rYon.scale(3.0)), v.rBas.add(v.rYon.scale(Math.min(menzil, 90))), yaricap * 2, 16);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0F, 0.5F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.6F, 1.8F);
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		long simdi = oyuncu.level().getGameTime();
		if (v.qKalan >= 0 && v.qKalan-- == 0) delenKaranlik(oyuncu, durum, v);
		if (v.eHazirlik >= 0 && v.eHazirlik-- == 0) sisBaslat(oyuncu, durum, v);
		if (v.rKalan >= 0 && v.rKalan-- == 0) safakGolgesi(oyuncu, durum, v);
		sonKucakTick(oyuncu, durum, v);
		sisTick(oyuncu, durum, v);
		ruhTick(oyuncu, durum, v);
		v.isaret.entrySet().removeIf(g -> g.getValue() <= simdi || !g.getKey().isAlive());
		v.isaretGorsel.keySet().removeIf(e -> !v.isaret.containsKey(e));
		v.bagisik.values().removeIf(t -> t <= simdi);
		if (oyuncu.tickCount % 20 == 0) sisStatlari(durum, v); // eşya kritiği değişince can çalma güncellenir
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		ServerLevel level = oyuncu.level();
		if (durum.statlar != null) {
			for (String s : new String[] {"ad", "menzil", "kritik", "canCalma"}) durum.statlar.kaliciAyarla(s, "sn_sis", 0);
			durum.statlar.geciciKaldir("sn_e");
			durum.statlar.geciciKaldir("sn_calma");
		}
		for (Ruh r : v.ruhlar) GorselEfekt.bitir(level, r.gorsel(), r.konum());
		v.ruhlar.clear();
		for (var g : v.isaretGorsel.entrySet()) GorselEfekt.bitir(level, g.getValue(), g.getKey().position());
		v.isaretGorsel.clear();
		v.isaret.clear();
		if (v.eKalan > 0) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		v.eKalan = 0;
		v.eHazirlik = v.qKalan = v.rKalan = -1;
		v.wPatlama = 0;
		Kamuflaj.kaldir(oyuncu);
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		return ((Veri) durum.veri()).sis;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return Ceviri.istemcide("sampiyonlar.yuk.sis_nisancisi", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, v.eKalan, 0};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static int sis(PlayerState durum) {
		return durum.veri instanceof Veri v ? v.sis : -1;
	}

	public static void sisAyarla(PlayerState durum, int sis) {
		if (durum.veri instanceof Veri v) {
			v.sis = sis;
			sisStatlari(durum, v);
		}
	}

	public static int ruhSayisi(PlayerState durum) {
		return durum.veri instanceof Veri v ? v.ruhlar.size() : -1;
	}

	public static boolean isaretli(PlayerState durum, LivingEntity e, long simdi) {
		if (!(durum.veri instanceof Veri v)) return false;
		Long b = v.isaret.get(e);
		return b != null && b > simdi;
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("SisNisancisi.zar", () -> zar = Math::random); } // sıfırlama defteri
}
