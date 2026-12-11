package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Yoldas;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.HashSet;
import java.util.List;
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
 * Kor Kız (Annie esinli): oyuncak ayısını dev bir ateş ayısına çeviren küçük ateş büyücüsü.
 * <ul>
 *   <li>Pasif – Piromani: her 4 yetenekte bir, sonraki hasar yeteneği vurduklarını 1,25-1,75 sn sersemletir.</li>
 *   <li>1 – Parçala: hedefe ateş topu; öldürürse mana iade, bekleme yarıya iner.</li>
 *   <li>2 – Yak: önündeki koniye alev.</li>
 *   <li>3 – Erimiş Kalkan: dosta/kendine kalkan ve sönen hareket hızı; kalkanlıya normal vuruş yapan düşmanlar yanar.</li>
 *   <li>4 – Ayıcık Çağır: nişan noktasına ateş ayısını indirir (alan hasarı); ayı 45 sn savaşır, çevresini yakar.
 *       Ayı varken tekrar bas: nişangahtaki düşmana saldırt. Piromani sersemletince ayı öfkelenir.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → kor_kiz}). Ayı ortak {@link Yoldas} birimidir.
 */
@KayitSirasi(22)
@StilAraligi(2200)
public class KorKiz extends Champion {
	// Görsel stiller (2200-2299; çizimleri istemcide client/efekt/stil/KorKizEfektleri)
	// Kor Kız (Annie esinli; kor turuncusu, kıvılcım sarısı)
	public static final int STIL_KZ_ATES = 2201;        // Parçala: dönen ateş topu (mermi)
	public static final int STIL_KZ_KONI = 2202;        // Yak: koni hâlinde yayılan alev (ışın: a = ağız, b = koni sonu, genişlik = uç genişliği)
	public static final int STIL_KZ_KALKAN = 2203;      // Erimiş Kalkan: gövdede dönen alev halkaları (varlık)
	public static final int STIL_KZ_PATLAMA = 2204;     // alev patlaması (patlama)
	public static final int STIL_KZ_AURA = 2205;        // Ateş Ayısı yanma aurası: yerde kor halkası (varlık, boyut = yarıçap)
	public static final int STIL_KZ_HAZIR = 2206;       // Piromani hazır: çevrede dönen kıvılcımlar (varlık)
	public static final int STIL_KZ_INIS = 2207;        // Ateş Ayısı inişi: büyük alev sütunu + yer halkası (patlama)
	public static final int STIL_KZ_OFKE = 2208;        // Ateş Ayısı öfkesi: gövdeden fışkıran alevler (varlık)

	private static final int PARCALA = 0, YAK = 1, KALKAN = 2, AYI = 3;
	/** 3B model görünüş bayrağı ({@link com.kuzencraft.sampiyonlar.champion.ModelBayraklari}): ayı sahada (elindeki oyuncak ayı gizli). */
	public static final int BAYRAK_AYI = 0;

	public KorKiz() {
		super("kor_kiz", "Annie");
	}

	static final class Veri {
		int yuk;
		int hazirGorsel;
		boolean hazirGosterildi;
		Yoldas ayi;
		int ayiGorsel;
		LivingEntity eHedef;
		long eBitis;
		final Set<LivingEntity> eYansitilan = new HashSet<>();
		int rKalan;
		Vec3 rNokta;
		boolean rSersem;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Parçala", "Yak", "Erimiş Kalkan", "Ayıcık Çağır"};
	}

	@Override
	public String rol() {
		return "Büyücü · Patlayıcı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Piromani",
				"Her 4 yetenek kullanımında bir, sonraki hasar veren yeteneğin vurduklarını 1,25-1,75 sn sersemletir "
						+ "(çevrende dönen kıvılcımlar hazır olduğunu gösterir). Ateş Ayısı sersemletince öfkelenir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Nişangahtaki düşmana ateş topu: 80-260 (+%80 YG) büyü. Öldürürse mana iade edilir ve bekleme yarıya iner. (4 sn)",
				"Önündeki koniye alev püskürtürsün: 70-230 (+%80 YG) büyü. (7 sn)",
				"Dosta/kendine 60-200 (+%40 YG) kalkan (3 sn) ve sönen %20-50 hareket hızı. Kalkan sürerken ona normal vuruş "
						+ "yapan her düşman bir kez 25-65 (+%40 YG) büyü hasarı alır. (10 sn)",
				"Nişan noktasına ateş ayısını indirirsin: çevreye 150-400 (+%75 YG) büyü. Ayı 45 sn savaşır (1275-4000 can), "
						+ "çevresini yakar. Ayı varken tekrar bas: nişangahtaki düşmana saldırır. Pasif: %10-20 büyü delme. (130-100 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case PARCALA -> Nisan.hedef(lolBlok(PARCALA, "menzil"));
			case YAK -> Nisan.cizgi(lolBlok(YAK, "menzil"), 2 * lolBlok(YAK, "menzil") * Math.tan(Math.toRadians(49.52 / 2)));
			case KALKAN -> Nisan.dost(lolBlok(KALKAN, "menzil"));
			case AYI -> aktifSureler != null && aktifSureler[AYI] > 0 ? Nisan.hedef(14) : Nisan.alan(lolBlok(AYI, "menzil"), lolBlok(AYI, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case PARCALA -> 4 * 20;
			case YAK -> 7 * 20;
			case KALKAN -> 10 * 20;
			case AYI -> 130 * 20;
			default -> 0;
		};
	}

	private static boolean ayiVar(Veri v) {
		return v.ayi != null && v.ayi.isAlive() && !v.ayi.isRemoved();
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == AYI && ayiVar(durum.veri());
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (slot == AYI && ayiVar(v) && durum.sayaclar[AYI] > 0) {
			LivingEntity h = Hedefleme.nisanAlinan(oyuncu, 14);
			if (h != null) {
				v.ayi.emret(h);
				oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.kor_kiz.ayi_saldiriyor"));
			}
			return false;
		}
		boolean sersem = v.yuk >= gerekli(durum) && slot != KALKAN;
		boolean oldu = switch (slot) {
			case PARCALA -> parcala(oyuncu, durum, v, sersem);
			case YAK -> yak(oyuncu, durum, v, sersem);
			case KALKAN -> kalkan(oyuncu, durum, v);
			case AYI -> ayi(oyuncu, durum, v, sersem);
			default -> false;
		};
		if (oldu) {
			if (sersem) v.yuk = 0;
			else if (v.yuk < gerekli(durum)) v.yuk++;
		}
		return oldu;
	}

	// --- Pasif: Piromani ---------------------------------------------------------------------------------------------

	private static int gerekli(PlayerState durum) {
		return durum.statlar == null ? 4 : (int) durum.statlar.veri.pasif.d("yiginGerekli");
	}

	private static int sersemSure(PlayerState durum) {
		if (durum.statlar == null) return 30;
		var p = durum.statlar.veri.pasif;
		var esikler = p.dizi("sersemSeviyeleri");
		int kademe = 1;
		for (int i = 0; i < esikler.size(); i++) if (durum.statlar.seviye >= esikler.get(i).getAsInt()) kademe = i + 1;
		return (int) Math.round(p.d("sersemSure", kademe) * 20);
	}

	/** Hasar + (Piromani yüklüyse) sersemletme; ayıyı hedefe yöneltir. */
	private void vur(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity e, double hasar, boolean sersem) {
		Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
		if (sersem && e.isAlive()) {
			KitleKontrol.sersemlet(e, sersemSure(durum));
			// LoL: ayı yalnız Piromani bir ŞAMPİYONU sersemletince öfkelenir (minyon/canavar değil)
			if (ayiVar(v) && durum.statlar != null && com.kuzencraft.sampiyonlar.champion.Katilim.sampiyonMu(e)) ofke(durum, v, false);
		}
		if (ayiVar(v)) v.ayi.sahipVurdu(e);
	}

	private void ofke(PlayerState durum, Veri v, boolean intikam) {
		var r = durum.statlar.veri.yetenek(AYI);
		int sure = (int) Math.round((intikam ? r.d("intikamSure") : r.d("ofkeSure")) * 20);
		// Öfkeli vuruşların saldırı hızı vuruş vuruş söner (json dizisi derece değil vuruş sırası)
		var dizi = r.dizi("ofkeSaldiriHizi");
		double[] hizlar = new double[dizi.size()];
		for (int i = 0; i < hizlar.length; i++) hizlar[i] = dizi.get(i).getAsDouble();
		v.ayi.ofkelen(sure, r.d("ofkeHareket"), hizlar, (int) r.d("ofkeSaldiriSayisi"));
		GorselEfekt.varlik((ServerLevel) v.ayi.level(), STIL_KZ_OFKE, v.ayi, 1, sure);
	}

	// --- 1: Parçala ------------------------------------------------------------------------------------------------------

	private boolean parcala(ServerPlayer oyuncu, PlayerState durum, Veri v, boolean sersem) {
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, durum.blok(PARCALA, "menzil") + 1.2,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && !(e instanceof Yapi));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok_genel"));
			return false;
		}
		double hasar = durum.d(PARCALA, "hasar") + durum.ap() * durum.d(PARCALA, "apOrani");
		double bedel = durum.d(PARCALA, "mana");
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(oyuncu.getLookAngle().scale(0.6));
		ServerLevel level = oyuncu.level();
		Mermi.firlat(new Mermi(oyuncu, bas, hedef.getBoundingBox().getCenter().subtract(bas), durum.blok(PARCALA, "hiz") / 20,
				bas.distanceTo(hedef.position()) + 8)
				.takip(hedef)
				.gorsel(STIL_KZ_ATES, 0.7F)
				.isabet((e, m) -> {
					vur(oyuncu, durum, v, e, hasar, sersem);
					GorselEfekt.patlama(level, STIL_KZ_PATLAMA, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.2, 8);
					if (!e.isAlive()) {
						// Öldürdü: mana iadesi, bekleme yarıya
						durum.sayaclar[PARCALA] = (int) Math.round(durum.sayaclar[PARCALA] * (1 - durum.d(PARCALA, "oldurmeBeklemeIadesi")));
						if (durum.statlar != null) {
							durum.statlar.mana = Math.min(durum.statlar.maxMana(), durum.statlar.mana + bedel * durum.d(PARCALA, "oldurmeManaIadesi"));
						}
					}
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8F, 1.3F);
		return true;
	}

	// --- 2: Yak ----------------------------------------------------------------------------------------------------------

	private boolean yak(ServerPlayer oyuncu, PlayerState durum, Veri v, boolean sersem) {
		ServerLevel level = oyuncu.level();
		double menzil = durum.blok(YAK, "menzil");
		double yariAci = Math.toRadians(durum.d(YAK, "aci") / 2);
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
		duz = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
		double hasar = durum.d(YAK, "hasar") + durum.ap() * durum.d(YAK, "apOrani");
		for (LivingEntity e : konidekiler(oyuncu, duz, menzil, yariAci)) vur(oyuncu, durum, v, e, hasar, sersem);
		Vec3 agiz = oyuncu.position().add(0, 1.1, 0).add(duz.scale(0.4));
		GorselEfekt.isin(level, STIL_KZ_KONI, agiz, agiz.add(duz.scale(menzil)), 2 * menzil * Math.tan(yariAci), 12);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2F, 0.8F);
		return true;
	}

	/** Yatay konideki düşmanlar (açı kenardan: hedefin yarı genişliği tolerans). */
	public static List<LivingEntity> konidekiler(ServerPlayer oyuncu, Vec3 duz, double menzil, double yariAci) {
		return KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), menzil + 0.5, 3).stream().filter(e -> {
			Vec3 f = new Vec3(e.getX() - oyuncu.getX(), 0, e.getZ() - oyuncu.getZ());
			double m = f.length();
			if (m < 0.8) return true;
			double aci = Math.acos(Math.max(-1, Math.min(1, f.normalize().dot(duz))));
			return aci <= yariAci + Math.atan2(e.getBbWidth() / 2, m);
		}).toList();
	}

	// --- 3: Erimiş Kalkan ------------------------------------------------------------------------------------------------

	private boolean kalkan(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisanAlinanDost(oyuncu, durum.blok(KALKAN, "menzil") + 1);
		if (hedef == null) hedef = oyuncu;
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(KALKAN, "sure");
		double miktar = durum.d(KALKAN, "kalkan") + durum.ap() * durum.d(KALKAN, "kalkanApOrani");
		Destek.kalkan(hedef, (float) miktar, sure, "kz_e");
		v.eHedef = hedef;
		v.eBitis = level.getGameTime() + sure;
		v.eYansitilan.clear();
		// Sönen hareket hızı: seviyeye göre %20-50, 1,5 sn
		var st = Hasar.statlar(hedef);
		if (st != null && durum.statlar != null) {
			double hiz = LolVeri.seviyeArasi(durum.d(KALKAN, "hiz"), durum.statlar.veri.yetenek(KALKAN).d("hiz", 2), durum.statlar.seviye);
			int sonme = durum.tick(KALKAN, "hizSonme");
			for (int k = 0; k < 3; k++) {
				// 3 basamakta söner: tam, 2/3, 1/3
				st.geciciEkle("hareket", "kz_e_hiz" + k, hiz / 3, sonme * (3 - k) / 3, level.getGameTime());
			}
		}
		GorselEfekt.varlik(level, STIL_KZ_KALKAN, hedef, 1, sure);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 1.4F);
		return true;
	}

	/** Kalkanlıya normal vuruş yapan düşman yanar (her düşmana kalkan başına bir kez). */
	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!(kaynak.getEntity() instanceof LivingEntity saldiran) || saldiran == hedef) return;
		boolean normal = Hasar.otomatikAktif() && !Hasar.procAktif() || !Hasar.bizim() && !AbilityManager.ekHasarAktif();
		if (!normal || !(hedef.level() instanceof ServerLevel level)) return;
		for (ServerPlayer p : level.players()) {
			PlayerState d = AbilityManager.durumVarsa(p, this);
			if (d == null) continue;
			Veri v = d.veri();
			if (v.eHedef != hedef || level.getGameTime() > v.eBitis || !KitleKontrol.dusmanMi(p, saldiran)) continue;
			if (!v.eYansitilan.add(saldiran)) continue;
			double h = d.d(KALKAN, "yansitma") + d.ap() * d.d(KALKAN, "yansitmaApOrani");
			Hasar.procHasar(p, saldiran, h, Hasar.Tur.BUYU);
			GorselEfekt.patlama(level, STIL_KZ_PATLAMA, saldiran.position().add(0, saldiran.getBbHeight() * 0.6, 0), 0.8, 6);
		}
	}

	// --- 4: Ayıcık Çağır -----------------------------------------------------------------------------------------------

	private boolean ayi(ServerPlayer oyuncu, PlayerState durum, Veri v, boolean sersem) {
		Vec3 yer = Hedefleme.yereNisan(oyuncu, durum.blok(AYI, "menzil"));
		if (yer == null) return false;
		v.rNokta = yer;
		v.rSersem = sersem;
		v.rKalan = Math.max(1, durum.tick(AYI, "gecikme"));
		GorselEfekt.yer(oyuncu.level(), STIL_KZ_AURA, yer, durum.blok(AYI, "yaricap"), v.rKalan + 2);
		return true;
	}

	private void ayiIndir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 yer = v.rNokta;
		double r = durum.blok(AYI, "yaricap");
		double hasar = durum.d(AYI, "hasar") + durum.ap() * durum.d(AYI, "apOrani");
		if (ayiVar(v)) v.ayi.bitir();
		var veri = durum.statlar.veri.yetenek(AYI);
		int seviye = durum.statlar.seviye;
		double can = LolVeri.seviyeArasi(veri.d("tibbersCan", 1), veri.d("tibbersCan", 2), seviye) + durum.ap() * veri.d("tibbersCanApOrani")
				+ durum.statlar.bonusCan() * veri.d("tibbersCanBonusCanOrani");
		double zirh = LolVeri.seviyeArasi(veri.d("tibbersZirh", 1), veri.d("tibbersZirh", 2), seviye);
		double bd = LolVeri.seviyeArasi(veri.d("tibbersBuyuDirenci", 1), veri.d("tibbersBuyuDirenci", 2), seviye);
		double sg = durum.d(AYI, "tibbersHasar") + durum.ap() * durum.d(AYI, "tibbersHasarApOrani");
		int omur = durum.tick(AYI, "sure");
		v.ayi = Yoldas.cagir(oyuncu, yer, 0, can, zirh, bd, sg, durum.d(AYI, "tibbersSaldiriHizi"), durum.d(AYI, "tibbersMenzil"),
				durum.d(AYI, "tibbersHareketHizi"), omur);
		if (v.ayi != null) v.ayi.sahipOlunceKalir(); // LoL: Annie ölünce ayı kalır ve intikam için öfkelenir (oldu)
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, yer, r, 3)) {
			if (e == v.ayi) continue;
			vur(oyuncu, durum, v, e, hasar, v.rSersem);
		}
		if (v.ayi != null) {
			int aralik = Math.max(1, durum.tick(AYI, "auraAralik"));
			double auraR = durum.blok(AYI, "auraYaricap");
			v.ayi.aura((ayi, t) -> {
				if (t % aralik != 0) return;
				double ah = durum.d(AYI, "auraHasar") + durum.ap() * durum.d(AYI, "auraApOrani");
				for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, ayi.position(), auraR, 3)) {
					if (e != ayi) Hasar.procHasar(oyuncu, e, ah, Hasar.Tur.BUYU);
				}
			});
			v.ayiGorsel = GorselEfekt.varlik(level, STIL_KZ_AURA, v.ayi, auraR, omur);
			ofke(durum, v, false); // LoL: ayı her çağrılışta 3 sn öfkelenir (sersemletmeye bağlı değil)
		}
		GorselEfekt.patlama(level, STIL_KZ_INIS, yer.add(0, 0.5, 0), r, 16);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 0.7F);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.POLAR_BEAR_WARNING, SoundSource.PLAYERS, 1.5F, 0.6F);
	}

	// --- Tick / olaylar -----------------------------------------------------------------------------------------------------

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (ayiVar(v)) v.ayi.sahipVurdu(hedef);
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		if (v.rKalan > 0 && --v.rKalan == 0) ayiIndir(oyuncu, durum, v);
		if (v.ayi != null && !ayiVar(v)) {
			GorselEfekt.bitir(oyuncu.level(), v.ayiGorsel, v.ayi.position());
			v.ayi = null;
		}
		com.kuzencraft.sampiyonlar.champion.ModelBayraklari.ayarla(oyuncu, BAYRAK_AYI, ayiVar(v) || v.rKalan > 0);
		// Ayıcık Çağır pasifi: yüzde büyü delme
		if (durum.statlar.derece[AYI] > 0) durum.statlar.kaliciAyarla("yuzdeBuyuDelme", "kz_r", durum.d(AYI, "buyuDelme"));
		boolean hazir = v.yuk >= gerekli(durum);
		if (hazir != v.hazirGosterildi) {
			v.hazirGosterildi = hazir;
			if (hazir) v.hazirGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_KZ_HAZIR, oyuncu, 1, 72000);
			else GorselEfekt.bitir(oyuncu.level(), v.hazirGorsel, oyuncu.position());
		}
	}

	/** Kor Kız ölünce ayı intikam için öfkelenir ve yarı eksik canını doldurur. */
	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (!(olen instanceof ServerPlayer p)) return;
		PlayerState d = AbilityManager.durumVarsa(p, this);
		if (d == null || d.statlar == null) return;
		Veri v = d.veri();
		if (!ayiVar(v)) return;
		v.ayi.heal((float) ((v.ayi.getMaxHealth() - v.ayi.getHealth()) * d.d(AYI, "intikamIyilesme")));
		ofke(d, v, true);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		if (ayiVar(v)) v.ayi.bitir();
		if (v.hazirGosterildi) GorselEfekt.bitir(oyuncu.level(), v.hazirGorsel, oyuncu.position());
		if (durum.statlar != null) durum.statlar.kaliciAyarla("yuzdeBuyuDelme", "kz_r", 0);
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return yuk >= 4 ? com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.kor_kiz.hazir") : com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.kor_kiz", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, 0, ayiVar(v) ? v.ayi.omur() : 0};
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	public static int piromani(PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk;
	}

	public static void piromaniAyarla(PlayerState durum, int yuk) {
		Veri v = durum.veri();
		v.yuk = yuk;
	}

	public static Yoldas ayi(PlayerState durum) {
		Veri v = durum.veri();
		return ayiVar(v) ? v.ayi : null;
	}
}
