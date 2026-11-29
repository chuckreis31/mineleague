package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanama;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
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
 * Alev Lordu (Alev Lordu esinli): bedeni alevden, her büyüsü düşmanı tutuşturan intikamcı ateş ruhu.
 * <ul>
 *   <li>Pasif – Alev: yetenekler hedefi tutuşturur (yığın başı 4 sn'de en yüksek canın %2'si; en çok 3 yığın). 3. yığında
 *       şampiyonun çevresinde bir halka belirir, 2 sn sonra patlar (%6-12 en yüksek can + 100 YG başına %2) ve
 *       çevresindekileri tutuşturur. Alevli düşmanı öldürünce mana kazanır.</li>
 *   <li>1 – Kavurma: düz ateş topu; alevli hedefi 1,75 sn sersemletir.</li>
 *   <li>2 – Alev Sütunu: nişan noktasında kısa gecikmeyle yerden alev fışkırır; alevlilere %25 fazla.</li>
 *   <li>3 – Yangın: hedefe ve çevresine (alevliyse iki kat geniş) patlama.</li>
 *   <li>4 – Alevler Fırtınası: düşmandan düşmana 5 kez seken ateş küresi; alevlileri yavaşlatır.</li>
 * </ul>
 * Yanma ortak {@link Kanama} yığınıdır. Kavurma ve Alevler Fırtınası rüzgar duvarına takılır.
 */
@KayitSirasi(25)
@StilAraligi(3500)
public class AlevLordu extends Champion {
	// Görsel stiller (3500-3599; çizimleri istemcide client/efekt/stil/AlevLorduEfektleri)
	// Alev Lordu (Parti 8)
	public static final int STIL_AL_KAVURMA = 3501;     // Kavurma: kuyruklu ateş topu (mermi)
	public static final int STIL_AL_UYARI = 3502;       // Alev Sütunu uyarısı: yerde kızaran rün halkası (yer)
	public static final int STIL_AL_SUTUN = 3503;       // Alev Sütunu: yerden fışkıran ateş sütunu (patlama, boyut = yarıçap)
	public static final int STIL_AL_YANMA = 3504;       // Alev yanması: gövdede alev dilleri (varlık, boyut = yığın)
	public static final int STIL_AL_PATLAMA = 3505;     // alev çarpması (patlama)
	public static final int STIL_AL_HALKA = 3506;       // 3 yığın: daralan alev halkası, sonunda patlar (varlık, boyut = yarıçap)
	public static final int STIL_AL_SEKME = 3507;       // Alevler Fırtınası: sekmeli dönen ateş küresi (mermi)
	public static final int STIL_AL_ISIN = 3508;        // Yangın: elden hedefe kısa alev ışını (ışın)

	private static final int KAVURMA = 0, SUTUN = 1, YANGIN = 2, FIRTINA = 3;
	public static final String YANMA = "alev";

	public AlevLordu() {
		super("alev_lordu", "Alev Lordu");
	}

	/** Gecikmeli alev sütunu. */
	static final class Sutun {
		final Vec3 yer;
		int kalan;

		Sutun(Vec3 yer, int kalan) {
			this.yer = yer;
			this.kalan = kalan;
		}
	}

	/** Sıradaki sekme: {@code kalan} tick sonra {@code onceki}'nden yeni hedefe atılır. */
	static final class Sekme {
		final LivingEntity onceki;
		final int kalanIsabet;
		final boolean sampiyonOnce;
		int kalan;

		Sekme(LivingEntity onceki, int kalan, int kalanIsabet, boolean sampiyonOnce) {
			this.onceki = onceki;
			this.kalan = kalan;
			this.kalanIsabet = kalanIsabet;
			this.sampiyonOnce = sampiyonOnce;
		}
	}

	static final class Veri {
		final List<Sutun> sutunlar = new ArrayList<>();
		final List<Sekme> sekmeler = new ArrayList<>();
		/** 3 yığına ulaşmış, patlamayı bekleyen hedefler → kalan tick. */
		final Map<LivingEntity, Integer> patlamalar = new HashMap<>();
		/** Patlayan hedef bu zamana kadar yeniden tutuşmaz. */
		final Map<LivingEntity, Long> bagisik = new HashMap<>();
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Kor Atışı", "Magma Fışkırması", "Kül Çiçeği", "Sıçrayan Cehennem"};
	}

	@Override
	public String rol() {
		return "Büyücü · Yakıcı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Tutuşma İzi",
				"Yeteneklerin hedefi tutuşturur: yığın başına 4 sn'de en yüksek canın %2'si büyü hasarı (en çok 3 yığın). 3 yığına "
						+ "ulaşan şampiyonun çevresinde halka belirir ve 2 sn sonra patlar: en yüksek canın %6-12'si (+100 YG başına %2) "
						+ "büyü, çevredekiler tutuşur. Alevli bir düşmanı öldürünce 20-40 mana kazanırsın."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Önüne ateş topu atarsın: ilk düşmana 70-190 (+%65 YG) büyü. Hedef alevliyse 1,75 sn sersemler. (8-6 sn)",
				"Nişan noktasında kısa gecikmeyle alev sütunu fışkırır: 75-255 (+%70 YG) büyü; alevli düşmanlara %25 fazla. (10-8 sn)",
				"Nişangahtaki düşmanı patlatırsın: o ve çevresindekiler 55-155 (+%60 YG) büyü alır. Hedef alevliyse patlama iki "
						+ "kat geniş yayılır. (13-9 sn)",
				"Nişangahtaki düşmana seken ateş küresi: 5 isabete kadar, her biri 100-250 (+%30 YG) büyü (tek hedefe en çok 3). "
						+ "Alevli düşmanlar kısa süre %30-60 yavaşlar; alevliden sonra şampiyonlara seker. (100-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case KAVURMA -> Nisan.cizgi(lolBlok(KAVURMA, "menzil"), lolBlok(KAVURMA, "genislik"));
			case SUTUN -> Nisan.alan(lolBlok(SUTUN, "menzil"), lolBlok(SUTUN, "yaricap"));
			case YANGIN -> Nisan.hedef(lolBlok(YANGIN, "menzil"));
			case FIRTINA -> Nisan.hedef(lolBlok(FIRTINA, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case KAVURMA -> 8 * 20;
			case SUTUN -> 10 * 20;
			case YANGIN -> 13 * 20;
			case FIRTINA -> 100 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case KAVURMA -> kavurma(oyuncu, durum, v);
			case SUTUN -> sutun(oyuncu, durum, v);
			case YANGIN -> yangin(oyuncu, durum, v);
			case FIRTINA -> firtina(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Alev -----------------------------------------------------------------------------------------------------

	public static boolean alevliMi(ServerPlayer oyuncu, LivingEntity e) {
		return Kanama.yigin(e, oyuncu, YANMA) > 0;
	}

	private static boolean patlayabilir(LivingEntity e) {
		return Katilim.sampiyonMu(e) || e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar
				|| e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
	}

	/** Bir yığın Alev ekler (patlamadan sonraki 4 sn hariç); 3. yığında patlama geri sayımı başlar. */
	void tutustur(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity e) {
		if (durum.statlar == null || !e.isAlive() || e instanceof Yapi) return;
		Long b = v.bagisik.get(e);
		if (b != null && b > oyuncu.level().getGameTime()) return;
		var p = durum.statlar.veri.pasif;
		int sure = (int) Math.round(p.d("sure") * 20);
		int aralik = Math.max(1, (int) Math.round(p.d("aralik") * 20));
		int maks = (int) p.d("maksYigin");
		double tik = p.d("yanmaOrani") * Hasar.lolCan(e) * aralik / Math.max(1, sure);
		int yigin = Kanama.uygula(oyuncu, e, YANMA, 1, maks, sure, aralik, tik, Hasar.Tur.BUYU, STIL_AL_YANMA);
		if (yigin >= maks && patlayabilir(e) && !v.patlamalar.containsKey(e)) {
			int gecikme = (int) Math.round(p.d("patlamaGecikme") * 20);
			v.patlamalar.put(e, gecikme);
			GorselEfekt.varlik(oyuncu.level(), STIL_AL_HALKA, e, LolVeri.blok(p.d("patlamaYaricap")), gecikme);
		}
	}

	private void patla(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity e) {
		var p = durum.statlar.veri.pasif;
		ServerLevel level = oyuncu.level();
		double oran = LolVeri.seviyeArasi(p.d("patlamaOrani", 1), p.d("patlamaOrani", 2), durum.statlar.seviye)
				+ durum.ap() * p.d("patlamaApOrani");
		double r = LolVeri.blok(p.d("patlamaYaricap"));
		Kanama.temizle(e, oyuncu, YANMA);
		v.bagisik.put(e, level.getGameTime() + Math.round(p.d("patlamaBagisiklik") * 20));
		List<LivingEntity> hedefler = new ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, e.position(), r, 3));
		if (!hedefler.contains(e)) hedefler.add(e);
		for (LivingEntity x : hedefler) {
			if (x instanceof Yapi) continue;
			Hasar.procHasar(oyuncu, x, oran * Hasar.lolCan(x), Hasar.Tur.BUYU);
			tutustur(oyuncu, durum, v, x);
		}
		GorselEfekt.patlama(level, STIL_AL_SUTUN, e.position(), r, 14);
		level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
	}

	/** Yetenek isabeti: hasar, ardından Alev yığını. @return hedef vuruştan önce alevli miydi */
	private boolean vur(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity e, double hasar, double alevliCarpan) {
		boolean alevli = alevliMi(oyuncu, e);
		Hasar.yetenek(oyuncu, e, alevli ? hasar * alevliCarpan : hasar, Hasar.Tur.BUYU);
		tutustur(oyuncu, durum, v, e);
		return alevli;
	}

	/** Alevli düşmanı ya da yetenekle bir düşmanı öldürünce mana. */
	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (!(kaynak.getEntity() instanceof ServerPlayer p)) return;
		PlayerState d = AbilityManager.durumVarsa(p, this);
		if (d == null || d.statlar == null || olen == p) return;
		if (!alevliMi(p, olen) && !Hasar.yetenekAktif()) return;
		var ps = d.statlar.veri.pasif;
		double mana = LolVeri.seviyeArasi(ps.d("manaIadesi", 1), ps.d("manaIadesi", 2), d.statlar.seviye);
		d.statlar.mana = Math.min(d.statlar.maxMana(), d.statlar.mana + mana);
	}

	// --- 1: Kavurma --------------------------------------------------------------------------------------------------------

	private boolean kavurma(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(bakis.scale(0.6));
		double hasar = durum.d(KAVURMA, "hasar") + durum.ap() * durum.d(KAVURMA, "apOrani");
		Mermi.firlat(new Mermi(oyuncu, bas, bakis, durum.blok(KAVURMA, "hiz") / 20, durum.blok(KAVURMA, "menzil"))
				.genislik(durum.blok(KAVURMA, "genislik") / 2 + 0.2)
				.maksIsabet(1)
				.gorsel(STIL_AL_KAVURMA, 0.7F)
				.isabet((e, m) -> {
					boolean alevli = vur(oyuncu, durum, v, e, hasar, 1);
					if (alevli) KitleKontrol.sersemlet(e, durum.tick(KAVURMA, "sersem"));
					GorselEfekt.patlama(level, STIL_AL_PATLAMA, e.position().add(0, e.getBbHeight() * 0.6, 0), alevli ? 1.6 : 1.1, 8);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.9F);
		return true;
	}

	// --- 2: Alev Sütunu ------------------------------------------------------------------------------------------------

	private boolean sutun(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 yer = Hedefleme.yereNisan(oyuncu, durum.blok(SUTUN, "menzil"));
		if (yer == null) return false;
		int gecikme = Math.max(1, durum.tick(SUTUN, "gecikme"));
		v.sutunlar.add(new Sutun(yer, gecikme));
		GorselEfekt.yer(oyuncu.level(), STIL_AL_UYARI, yer, durum.blok(SUTUN, "yaricap"), gecikme + 2);
		oyuncu.level().playSound(null, yer.x, yer.y, yer.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 0.6F);
		return true;
	}

	private void sutunPatla(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 yer) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(SUTUN, "yaricap");
		double hasar = durum.d(SUTUN, "hasar") + durum.ap() * durum.d(SUTUN, "apOrani");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, yer, r, 3)) {
			vur(oyuncu, durum, v, e, hasar, 1 + durum.d(SUTUN, "alevBonus"));
		}
		GorselEfekt.patlama(level, STIL_AL_SUTUN, yer, r, 16);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.4F, 0.5F);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
	}

	// --- 3: Yangın -----------------------------------------------------------------------------------------------------

	private boolean yangin(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, durum.blok(YANGIN, "menzil") + 1.2,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && !(e instanceof Yapi));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok_genel"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		boolean alevli = alevliMi(oyuncu, hedef);
		double r = durum.blok(YANGIN, alevli ? "alevYayilma" : "yayilma");
		double hasar = durum.d(YANGIN, "hasar") + durum.ap() * durum.d(YANGIN, "apOrani");
		List<LivingEntity> hedefler = new ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, hedef.position(), r, 3));
		hedefler.remove(hedef);
		vur(oyuncu, durum, v, hedef, hasar, 1);
		for (LivingEntity e : hedefler) {
			if (!(e instanceof Yapi)) vur(oyuncu, durum, v, e, hasar, 1);
		}
		Vec3 el = oyuncu.getEyePosition().add(0, -0.4, 0).add(oyuncu.getLookAngle().scale(1.8));
		Vec3 orta = hedef.position().add(0, hedef.getBbHeight() * 0.5, 0);
		GorselEfekt.isin(level, STIL_AL_ISIN, el, orta, 0.5, 6);
		GorselEfekt.patlama(level, STIL_AL_PATLAMA, orta, r, 10);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2F, 0.5F);
		return true;
	}

	// --- 4: Alevler Fırtınası ------------------------------------------------------------------------------------------

	private boolean firtina(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, durum.blok(FIRTINA, "menzil") + 1.2,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && !(e instanceof Yapi));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok_genel"));
			return false;
		}
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(oyuncu.getLookAngle().scale(0.6));
		kure(oyuncu, durum, v, bas, hedef, durum.blok(FIRTINA, "hiz") / 20, 1 + (int) durum.d(FIRTINA, "sekme"));
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	/** Hedefi takip eden ateş küresi; isabette sıradaki sekmeyi kurar. */
	private void kure(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 bas, LivingEntity hedef, double hiz, int kalanIsabet) {
		ServerLevel level = oyuncu.level();
		double hasar = durum.d(FIRTINA, "hasar") + durum.ap() * durum.d(FIRTINA, "apOrani");
		Mermi.firlat(new Mermi(oyuncu, bas, hedef.getBoundingBox().getCenter().subtract(bas), hiz, bas.distanceTo(hedef.position()) + 12)
				.takip(hedef)
				.duvardanGecer()
				.gorsel(STIL_AL_SEKME, 0.8F)
				.isabet((e, m) -> {
					boolean alevli = vur(oyuncu, durum, v, e, hasar, 1);
					if (alevli) KitleKontrol.yavaslat(e, Math.max(1, durum.tick(FIRTINA, "yavasSure")), durum.d(FIRTINA, "yavas"));
					GorselEfekt.patlama(level, STIL_AL_PATLAMA, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.2, 7);
					level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.9F, 1.3F);
					if (kalanIsabet > 1) v.sekmeler.add(new Sekme(e, Math.max(1, durum.tick(FIRTINA, "sekmeGecikme")), kalanIsabet - 1, alevli));
				}));
	}

	private void sek(ServerPlayer oyuncu, PlayerState durum, Veri v, Sekme s) {
		LivingEntity o = s.onceki;
		if (o.level() != oyuncu.level()) return;
		List<LivingEntity> adaylar = new ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, o.position(), durum.blok(FIRTINA, "sekmeMenzil"), 3));
		adaylar.removeIf(e -> e == o || e instanceof Yapi);
		if (adaylar.isEmpty()) return;
		adaylar.sort((a, b) -> {
			if (s.sampiyonOnce) {
				int k = Boolean.compare(Katilim.sampiyonMu(b), Katilim.sampiyonMu(a));
				if (k != 0) return k;
			}
			return Double.compare(a.distanceToSqr(o), b.distanceToSqr(o));
		});
		Vec3 bas = o.getBoundingBox().getCenter();
		kure(oyuncu, durum, v, bas, adaylar.getFirst(), durum.blok(FIRTINA, "sonHiz") / 20, s.kalanIsabet);
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		for (Iterator<Sutun> it = v.sutunlar.iterator(); it.hasNext();) {
			Sutun s = it.next();
			if (--s.kalan <= 0) {
				it.remove();
				sutunPatla(oyuncu, durum, v, s.yer);
			}
		}
		List<Sekme> hazir = new ArrayList<>();
		for (Iterator<Sekme> it = v.sekmeler.iterator(); it.hasNext();) {
			Sekme s = it.next();
			if (--s.kalan <= 0) {
				it.remove();
				hazir.add(s);
			}
		}
		for (Sekme s : hazir) sek(oyuncu, durum, v, s);
		long simdi = oyuncu.level().getGameTime();
		v.bagisik.values().removeIf(t -> t < simdi);
		List<LivingEntity> patlayan = new ArrayList<>();
		for (Iterator<Map.Entry<LivingEntity, Integer>> it = v.patlamalar.entrySet().iterator(); it.hasNext();) {
			var en = it.next();
			if (!en.getKey().isAlive()) {
				it.remove();
				continue;
			}
			int k = en.getValue() - 1;
			if (k <= 0) {
				it.remove();
				patlayan.add(en.getKey());
			} else {
				en.setValue(k);
			}
		}
		for (LivingEntity e : patlayan) patla(oyuncu, durum, v, e);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		v.sutunlar.clear();
		v.sekmeler.clear();
		v.patlamalar.clear();
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	public static int alevYigini(ServerPlayer oyuncu, LivingEntity e) {
		return Kanama.yigin(e, oyuncu, YANMA);
	}

	public static boolean patlamaBekliyor(PlayerState durum, LivingEntity e) {
		Veri v = durum.veri();
		return v.patlamalar.containsKey(e);
	}
}
