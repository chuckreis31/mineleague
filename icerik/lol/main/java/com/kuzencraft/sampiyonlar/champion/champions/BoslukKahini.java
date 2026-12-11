package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alan;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KaymaKalkani;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Yoldas;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Hiçlik Kâhini (LoL Malzahar; Parti 22): Hiçlik'in sesini duyan, haşerelerini salan büyücü.
 * <ul>
 *   <li>Pasif – Hiçlik Geçişi: hazırken minyon olmayan kaynaklardan %90 az hasar ve kitle kontrole bağışıklık; ilk vuruştan /
 *       engellenen kitle kontrolden 0,25 sn sonra söner. Beklemesi (30-12 sn) minyon olmayan her hasarla baştan başlar.
 *       Ortak {@link KaymaKalkani}.</li>
 *   <li>1 – Hiçlik'in Çağrısı: nişan noktasında bakışa dik iki geçit; 0,4 sn sonra aralarındakiler büyü hasarı alır, susar.</li>
 *   <li>2 – Hiçlik Sürüsü: her yetenek atışı bir yük (en çok 2); 1 + yük kadar Hiçlik Haşeresi çağırır ({@link Yoldas},
 *       görünüş {@link Yoldas#TUR_HICLIK}); haşereler Lanetli Kehanet'li ve Ölümün Pençesi'ndeki hedefe önce saldırır.</li>
 *   <li>3 – Lanetli Kehanet: hedefli 4 sn sürekli büyü hasarı; hedef ölürse en yakın düşmana sıçrar, mana iade. Q/R yeniler.</li>
 *   <li>4 – Ölümün Pençesi: düşman şampiyonu 2,5 sn bastırır, kanal boyunca büyü hasarı; yerinde 5 sn negatif enerji alanı.</li>
 * </ul>
 * Sayılar {@code lol_degerleri.json → bosluk_kahini}.
 */
@KayitSirasi(69)
@StilAraligi(22300)
public class BoslukKahini extends Champion {
	// Görsel stiller (22300-22399; çizimleri istemcide client/efekt/stil/BoslukKahiniEfektleri)
	public static final int STIL_BK_GECIT = 22301;      // Hiçlik'in Çağrısı geçidi: dikey mor-eflatun yarık (sütun)
	public static final int STIL_BK_DALGA = 22302;      // geçitler arası Hiçlik dalgası (ışın: a↔b, genişlik)
	public static final int STIL_BK_CAGIRMA = 22303;    // Hiçlik Haşeresi doğuşu: yerde yarık + kara-mor fışkırma (patlama)
	public static final int STIL_BK_LANET = 22304;      // Lanetli Kehanet: hedefin başında dönen göz ve kara duman (varlık)
	public static final int STIL_BK_KAVRAMA = 22305;    // Ölümün Pençesi: Kâhin'den hedefe burgulu kara-mor ışın (bağ)
	public static final int STIL_BK_ALAN = 22306;       // negatif enerji alanı: yerde dönen kara-mor halkalar (yer)
	public static final int STIL_BK_GECIS = 22307;      // Hiçlik Geçişi hazır: gövdede yavaş dönen eflatun perde (varlık)
	public static final int STIL_BK_HASERE = 22308;     // Hiçlik Haşeresi parıltısı (varlık)

	private static final int CAGRI = 0, SURU = 1, KEHANET = 2, PENCE = 3;

	public BoslukKahini() {
		super("bosluk_kahini", "Malzahar");
	}

	static final class Lanet {
		long bitis;
		int gorsel;
		int sayac;

		Lanet(long bitis, int gorsel) {
			this.bitis = bitis;
			this.gorsel = gorsel;
		}
	}

	static final class Veri {
		int yuk;
		final List<Yoldas> haseler = new ArrayList<>();
		final Map<LivingEntity, Lanet> lanetler = new HashMap<>();
		LivingEntity rHedef;
		int rVurus, rGorsel;
		long rBitis;
		boolean gecisVar;
		long gecisHazir;
		int gecisGorsel;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Hiçlik'in Çağrısı", "Hiçlik Sürüsü", "Lanetli Kehanet", "Ölümün Pençesi"};
	}

	@Override
	public String rol() {
		return "Büyücü · Kontrolcü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Hiçlik Geçişi",
				"Hazırken minyon olmayan kaynaklardan %90 az hasar alırsın ve kitle kontrolden etkilenmezsin; ilk vuruştan ya da "
						+ "engellenen kitle kontrolden 0,25 sn sonra söner. 30-12 sn (seviyeye göre) minyon olmayan hasar almazsan yenilenir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Nişan noktasında bakışına dik iki geçit açarsın; 0,4 sn sonra aralarındaki düşmanlar 70-210 (+%55 YG) büyü hasarı "
						+ "alır ve 1-2 sn susar. (6 sn)",
				"Her yetenek atışın bir yük verir (en çok 2). 1 + yük kadar Hiçlik Haşeresi çağırırsın (0,5 sn arayla, 8-10 sn): "
						+ "vuruşları 5-64,5 + 12-20 (+%40 bonus SG) (+%20 YG) büyü; minyonlara 3 kat. Kehanetli ve pençedeki hedefe önce saldırırlar. (8 sn)",
				"Hedef düşmana 4 sn boyunca 80-220 (+%80 YG) büyü hasarı. Hedef ölürse en yakın düşmana sıçrar, azami mananın %2'si "
						+ "geri gelir; minyonları 10-30 canın altında infaz eder. Hiçlik'in Çağrısı ve Ölümün Pençesi süresini yeniler. (11-7 sn)",
				"Düşman şampiyonu 2,5 sn bastırıp kanal yaparsın: 125-275 (+%80 YG) büyü. Bulunduğu yerde 5 sn negatif enerji alanı: "
						+ "saniyede azami canın %2-4'ü (+100 YG başına %0,5) büyü. (140-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case CAGRI -> Nisan.duvar(lolBlok(CAGRI, "menzil"), lolBlok(CAGRI, "uzunluk"));
			case SURU -> Nisan.YOK;
			case KEHANET -> Nisan.hedef(lolBlok(KEHANET, "menzil"));
			case PENCE -> Nisan.hedef(lolBlok(PENCE, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case CAGRI -> 6 * 20;
			case SURU -> 8 * 20;
			case KEHANET -> 11 * 20;
			case PENCE -> 140 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		boolean oldu = switch (slot) {
			case CAGRI -> cagri(oyuncu, durum, v);
			case SURU -> suru(oyuncu, durum, v);
			case KEHANET -> kehanet(oyuncu, durum, v);
			case PENCE -> pence(oyuncu, durum, v);
			default -> false;
		};
		// Hiçlik Sürüsü pasifi: her yetenek atışı bir yük (W öğrenildiyse)
		if (oldu && slot != SURU && (durum.statlar == null || durum.derece(SURU) > 0)) {
			v.yuk = Math.min((int) durum.d(SURU, "yukSiniri"), v.yuk + 1);
		}
		return oldu;
	}

	// --- 1: Hiçlik'in Çağrısı -------------------------------------------------------------------------------------------

	private boolean cagri(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 m = Hedefleme.yereNisan(oyuncu, durum.blok(CAGRI, "menzil"));
		if (m == null) return false;
		Vec3 duz = Hedefleme.duzBakis(oyuncu);
		Vec3 dik = new Vec3(-duz.z, 0, duz.x);
		double yarim = durum.blok(CAGRI, "uzunluk") / 2;
		Vec3 a = m.add(dik.scale(yarim)), b = m.subtract(dik.scale(yarim));
		int gecikme = Math.max(1, durum.tick(CAGRI, "portalGecikme"));
		ServerLevel level = oyuncu.level();
		GorselEfekt.sutun(level, STIL_BK_GECIT, a, 0.6, 2.4, gecikme + 6);
		GorselEfekt.sutun(level, STIL_BK_GECIT, b, 0.6, 2.4, gecikme + 6);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.5F, 1.6F);
		Zamanlayici.sonra(oyuncu, gecikme, () -> cagriVur(oyuncu, durum, v, a, b));
		return true;
	}

	private void cagriVur(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 a, Vec3 b) {
		ServerLevel level = oyuncu.level();
		double genislik = durum.blok(CAGRI, "genislik");
		Vec3 bas = a.add(0, 0.9, 0), son = b.add(0, 0.9, 0);
		double hasar = durum.d(CAGRI, "hasar") + durum.ap() * durum.d(CAGRI, "apOrani");
		int sustur = durum.tick(CAGRI, "sustur");
		for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, bas, son.subtract(bas), bas.distanceTo(son), genislik / 2)) {
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			if (e.isAlive()) KitleKontrol.sustur(e, sustur);
			yenile(oyuncu, durum, v, e);
		}
		GorselEfekt.isin(level, STIL_BK_DALGA, bas, son, genislik, 10);
		level.playSound(null, (a.x + b.x) / 2, a.y, (a.z + b.z) / 2, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9F, 0.6F);
	}

	// --- 2: Hiçlik Sürüsü -----------------------------------------------------------------------------------------------

	private boolean suru(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		int n = 1 + v.yuk;
		v.yuk = 0;
		int aralik = Math.max(1, durum.tick(SURU, "cagirmaAraligi"));
		Vec3 duz = Hedefleme.duzBakis(oyuncu);
		Vec3 dik = new Vec3(-duz.z, 0, duz.x);
		Vec3 merkez = oyuncu.position().add(duz.scale(Math.max(1.2, durum.blok(SURU, "menzil"))));
		for (int i = 0; i < n; i++) {
			Vec3 yer = merkez.add(dik.scale((i - (n - 1) / 2.0) * 0.9));
			if (i == 0) hasereCagir(oyuncu, durum, v, yer);
			else Zamanlayici.sonra(oyuncu, i * aralik, () -> hasereCagir(oyuncu, durum, v, yer));
		}
		return true;
	}

	private void hasereCagir(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 yer0) {
		ServerLevel level = oyuncu.level();
		Vec3 yer = Hedefleme.zemineOturt(level, yer0, 2.0);
		int seviye = durum.statlar == null ? 1 : durum.statlar.seviye;
		var r = durum.statlar == null ? null : durum.statlar.veri.yetenek(SURU);
		double can = r == null ? 65 : LolVeri.seviyeArasi(r.d("can", 1), r.d("can", 2), seviye);
		double sh = r == null ? 0.665 : LolVeri.seviyeArasi(r.d("saldiriHizi", 1), r.d("saldiriHizi", 2), seviye);
		double zirh = r == null ? 16 : LolVeri.seviyeArasi(r.d("zirhSeviye", 1), r.d("zirhSeviye", 2), seviye);
		double bd = r == null ? 8 : LolVeri.seviyeArasi(r.d("buyuDirenciSeviye", 1), r.d("buyuDirenciSeviye", 2), seviye);
		double taban = r == null ? 5 : LolVeri.seviyeArasi(r.d("hasarSeviye", 1), r.d("hasarSeviye", 2), seviye);
		double hasar = taban + durum.d(SURU, "hasar") + durum.bonusAd() * durum.d(SURU, "bonusAdOrani") + durum.ap() * durum.d(SURU, "apOrani");
		int omur = durum.tick(SURU, "sure");
		Yoldas y = Yoldas.cagir(oyuncu, yer, Yoldas.TUR_HICLIK, can, zirh, bd, hasar, sh, durum.d(SURU, "saldiriMenzili"),
				durum.d(SURU, "hareketHizi"), omur);
		if (y == null) return;
		double minyon = durum.d(SURU, "minyonCarpani"), epik = durum.d(SURU, "epikCarpani");
		y.hedefCarpani(e -> e instanceof Minyon ? minyon : e instanceof EpikCanavar ? epik : 1);
		var olcek = y.getAttribute(Attributes.SCALE);
		if (olcek != null) olcek.setBaseValue(durum.d(SURU, "mcOlcek"));
		v.haseler.add(y);
		GorselEfekt.varlik(level, STIL_BK_HASERE, y, 1, omur);
		GorselEfekt.patlama(level, STIL_BK_CAGIRMA, yer.add(0, 0.2, 0), 1.0, 10);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.ENDERMITE_AMBIENT, SoundSource.PLAYERS, 1.0F, 0.7F);
	}

	private static List<Yoldas> yasayanHaseler(Veri v) {
		v.haseler.removeIf(y -> !y.isAlive() || y.isRemoved());
		return v.haseler;
	}

	// --- 3: Lanetli Kehanet ---------------------------------------------------------------------------------------------

	private boolean kehanet(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity h = Hedefleme.nisangahtaki(oyuncu, durum.blok(KEHANET, "menzil") + 1.2,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && !(e instanceof Yapi));
		if (h == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok_genel"));
			return false;
		}
		lanetle(oyuncu, durum, v, h);
		oyuncu.level().playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.5F, 1.6F);
		return true;
	}

	private void lanetle(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity h) {
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(KEHANET, "sure");
		Lanet eski = v.lanetler.remove(h);
		if (eski != null) GorselEfekt.bitir(level, eski.gorsel, h.position());
		v.lanetler.put(h, new Lanet(level.getGameTime() + sure, GorselEfekt.varlik(level, STIL_BK_LANET, h, 1, sure)));
	}

	/** Q / R hasarı Lanetli Kehanet'in süresini yeniler. */
	private void yenile(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity h) {
		if (h.isAlive() && v.lanetler.containsKey(h)) {
			int sayac = v.lanetler.get(h).sayac;
			lanetle(oyuncu, durum, v, h);
			v.lanetler.get(h).sayac = sayac;
		}
	}

	private void lanetTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.lanetler.isEmpty()) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		int aralik = Math.max(1, durum.tick(KEHANET, "aralik"));
		int vurus = Math.max(1, (int) Math.round(durum.d(KEHANET, "sure") / durum.d(KEHANET, "aralik")));
		double toplam = durum.d(KEHANET, "hasar") + durum.ap() * durum.d(KEHANET, "apOrani");
		int seviye = durum.statlar == null ? 1 : durum.statlar.seviye;
		var r = durum.statlar == null ? null : durum.statlar.veri.yetenek(KEHANET);
		double infaz = r == null ? 10 : LolVeri.seviyeArasi(r.d("infaz", 1), r.d("infaz", 2), seviye);
		for (var en : new ArrayList<>(v.lanetler.entrySet())) {
			LivingEntity h = en.getKey();
			Lanet l = en.getValue();
			if (!h.isAlive() || h.isRemoved()) {
				v.lanetler.remove(h);
				GorselEfekt.bitir(level, l.gorsel, h.position());
				continue;
			}
			if (++l.sayac % aralik == 0) {
				Hasar.procHasar(oyuncu, h, toplam / vurus, Hasar.Tur.BUYU);
				// Minyon infazı
				if (h instanceof Minyon && h.isAlive() && h.getHealth() < infaz) Hasar.procHasar(oyuncu, h, h.getHealth() + 1, Hasar.Tur.GERCEK);
			}
			// Süre son vuruştan sonra biter (16. vuruş tam süre dolunca)
			if (simdi >= l.bitis && v.lanetler.get(h) == l) {
				v.lanetler.remove(h);
				GorselEfekt.bitir(level, l.gorsel, h.position());
			}
		}
	}

	/** Kehanetli hedef ölünce en yakın düşmana sıçrar ve azami mananın %2'si geri gelir. */
	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (!(olen.level() instanceof ServerLevel level)) return;
		for (ServerPlayer p : level.players()) {
			PlayerState d = AbilityManager.durumVarsa(p, this);
			if (d == null || !(d.veri instanceof Veri v)) continue;
			Lanet l = v.lanetler.remove(olen);
			if (l == null) continue;
			GorselEfekt.bitir(level, l.gorsel, olen.position());
			if (d.statlar != null) d.statlar.mana = Math.min(d.statlar.maxMana(), d.statlar.mana + d.statlar.maxMana() * d.d(KEHANET, "manaIadesi"));
			double r = d.blok(KEHANET, "sicramaYaricap");
			KitleKontrol.alandakiDusmanlar(p, olen.position(), r, 3).stream()
					.filter(e -> e != olen && e.isAlive() && !(e instanceof Yapi) && !v.lanetler.containsKey(e))
					.min(Comparator.comparingDouble(e -> e.distanceToSqr(olen)))
					.ifPresent(e -> lanetle(p, d, v, e));
		}
	}

	// --- 4: Ölümün Pençesi ----------------------------------------------------------------------------------------------

	private boolean pence(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity h = Hedefleme.nisangahtaki(oyuncu, durum.blok(PENCE, "menzil") + 1.2,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && Katilim.sampiyonMu(e) && !(e instanceof Yapi));
		if (h == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok_genel"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(PENCE, "sure");
		KitleKontrol.bastir(h, sure);
		v.rHedef = h;
		v.rVurus = 0;
		v.rBitis = level.getGameTime() + sure;
		v.rGorsel = GorselEfekt.bag(level, STIL_BK_KAVRAMA, oyuncu, h, 0.5, sure);
		yenile(oyuncu, durum, v, h);
		// Negatif enerji alanı: hedefin atış anındaki yerinde, kanal kesilse de sürer
		double r = durum.blok(PENCE, "alanYaricap");
		int alanSure = durum.tick(PENCE, "alanSure");
		double oran = durum.d(PENCE, "alanCanOrani") + durum.ap() * durum.d(PENCE, "alanApOrani");
		double saniye = durum.d(PENCE, "alanAralik");
		double sinir = durum.d(PENCE, "alanBirimSiniri");
		Vec3 yer = h.position();
		Alan.koy(new Alan(oyuncu, yer, r, alanSure).aralik(Math.max(1, durum.tick(PENCE, "alanAralik"))).dusmanlara(e -> {
			if (e instanceof Yapi) return;
			double miktar = Hasar.lolCan(e) * oran * saniye;
			if (e instanceof Minyon || e instanceof OrmanCanavari || e instanceof EpikCanavar) miktar = Math.min(miktar, sinir);
			Hasar.procHasar(oyuncu, e, miktar, Hasar.Tur.BUYU);
		}));
		GorselEfekt.yer(level, STIL_BK_ALAN, yer, r, alanSure);
		int aralik = Math.max(1, sure / Math.max(1, (int) durum.d(PENCE, "vurus")));
		double bagMenzili = durum.blok(PENCE, "bagMenzili");
		Kanal.baslat(oyuncu, sure, true, (o, gecen) -> {
			if (!h.isAlive() || h.isRemoved() || h.level() != o.level() || o.distanceTo(h) > bagMenzili) return false;
			if ((gecen + 1) % aralik == 0) penceVur(o, durum, v, h);
			return true;
		}, () -> penceBitir(oyuncu, v), () -> penceBitir(oyuncu, v));
		ModelAnimasyon.yayinla(oyuncu, PENCE, sure);
		level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.6F, 1.4F);
		return true;
	}

	private void penceVur(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity h) {
		int vurus = Math.max(1, (int) durum.d(PENCE, "vurus"));
		if (v.rVurus >= vurus) return;
		double toplam = durum.d(PENCE, "hasar") + durum.ap() * durum.d(PENCE, "apOrani");
		Hasar.yetenek(oyuncu, h, toplam / vurus, Hasar.Tur.BUYU);
		v.rVurus++;
		yenile(oyuncu, durum, v, h);
	}

	private void penceBitir(ServerPlayer oyuncu, Veri v) {
		if (v.rHedef != null) {
			KitleKontrol.bastirmaKaldir(v.rHedef);
			if (v.rGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.rGorsel, v.rHedef.position());
		}
		v.rHedef = null;
		v.rGorsel = 0;
		ModelAnimasyon.dur(oyuncu, PENCE);
	}

	// --- Pasif: Hiçlik Geçişi -------------------------------------------------------------------------------------------

	private static int gecisBeklemesi(PlayerState durum) {
		if (durum.statlar == null) return 30 * 20;
		var p = durum.statlar.veri.pasif;
		var esikler = p.dizi("beklemeSeviyeleri");
		int kademe = 1;
		for (int i = 0; i < esikler.size(); i++) if (durum.statlar.seviye >= esikler.get(i).getAsInt()) kademe = i + 1;
		return (int) Math.round(p.d("bekleme", kademe) * 20);
	}

	private void gecisTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (v.gecisVar) {
			if (KaymaKalkani.harcandiMi(oyuncu) && v.gecisGorsel > 0) {
				GorselEfekt.bitir(level, v.gecisGorsel, oyuncu.position());
				v.gecisGorsel = 0;
			}
			if (!KaymaKalkani.aktif(oyuncu)) {
				v.gecisVar = false;
				v.gecisHazir = simdi + gecisBeklemesi(durum);
			}
		} else if (simdi >= v.gecisHazir && durum.statlar != null) {
			var p = durum.statlar.veri.pasif;
			KaymaKalkani.ver(oyuncu, p.d("azaltma"), (int) Math.round(p.d("sonme") * 20));
			v.gecisVar = true;
			v.gecisGorsel = GorselEfekt.varlik(level, STIL_BK_GECIS, oyuncu, 1, 72000);
		}
	}

	/** Beklemedeyken minyon olmayan kaynaktan alınan hasar beklemeyi baştan başlatır. */
	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!(hedef instanceof ServerPlayer p) || !(kaynak.getEntity() instanceof LivingEntity saldiran) || saldiran == p
				|| saldiran instanceof Minyon) return;
		PlayerState d = AbilityManager.durumVarsa(p, this);
		if (d == null || !(d.veri instanceof Veri v) || v.gecisVar) return;
		v.gecisHazir = Math.max(v.gecisHazir, p.level().getGameTime() + gecisBeklemesi(d));
	}

	// --- Tick / olaylar -------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		gecisTick(oyuncu, durum, v);
		lanetTick(oyuncu, durum, v);
		// Haşereler önce pençedeki, sonra kehanetli hedefe saldırır
		List<Yoldas> haseler = yasayanHaseler(v);
		if (!haseler.isEmpty()) {
			for (Yoldas y : haseler) {
				LivingEntity hedef = v.rHedef != null && v.rHedef.isAlive() ? v.rHedef
						: v.lanetler.keySet().stream().filter(LivingEntity::isAlive)
								.min(Comparator.comparingDouble(e -> e.distanceToSqr(y))).orElse(null);
				if (hedef != null) y.emret(hedef);
			}
		}
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		for (Yoldas y : yasayanHaseler(v)) y.sahipVurdu(hedef);
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		penceBitir(oyuncu, v);
		v.yuk = 0; // LoL: yükler ölünce gider
		// LoL: Hiçlik Geçişi dirilişte hazır
		KaymaKalkani.kaldir(oyuncu);
		if (v.gecisGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.gecisGorsel, oyuncu.position());
		v.gecisGorsel = 0;
		v.gecisVar = false;
		v.gecisHazir = 0;
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		KaymaKalkani.kaldir(oyuncu);
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		penceBitir(oyuncu, v);
		for (Yoldas y : yasayanHaseler(v)) y.bitir();
		v.haseler.clear();
		for (var en : v.lanetler.entrySet()) GorselEfekt.bitir(oyuncu.level(), en.getValue().gorsel, en.getKey().position());
		v.lanetler.clear();
		if (v.gecisGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.gecisGorsel, oyuncu.position());
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.bosluk_kahini", yuk);
	}

	@Override
	public int[] pasifBeklemesi(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v) || v.gecisVar) return PASIF_BEKLEMESIZ;
		return kalanBekleme(v.gecisHazir, oyuncu.level().getGameTime(), gecisBeklemesi(durum));
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		int r = v.rHedef != null && v.rHedef.level() instanceof ServerLevel l ? (int) Math.max(0, v.rBitis - l.getGameTime()) : 0;
		return new int[] {0, 0, 0, r};
	}

	// --- Testler için ---------------------------------------------------------------------------------------------------

	public static int yuk(PlayerState durum) {
		return ((Veri) durum.veri()).yuk;
	}

	public static List<Yoldas> haseler(PlayerState durum) {
		return yasayanHaseler(durum.veri());
	}

	public static boolean lanetli(PlayerState durum, LivingEntity e) {
		Veri v = durum.veri();
		return v.lanetler.containsKey(e);
	}

	public static LivingEntity pencedeki(PlayerState durum) {
		Veri v = durum.veri();
		return v.rHedef;
	}

	public static boolean gecisHazir(PlayerState durum) {
		Veri v = durum.veri();
		return v.gecisVar;
	}

	/** Testler: geçiş beklemesini sıfırla (bir sonraki tick'te hazır olur). */
	public static void gecisSifirla(PlayerState durum) {
		Veri v = durum.veri();
		v.gecisHazir = 0;
	}
}
