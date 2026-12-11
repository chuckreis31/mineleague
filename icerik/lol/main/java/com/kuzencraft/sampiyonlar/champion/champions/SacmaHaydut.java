package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alan;
import com.kuzencraft.sampiyonlar.champion.Cephane;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Saçma Haydut (Graves esinli): çifte fişekli av tüfeğiyle ormanda dolaşan, yakından çok sert vuran kanun kaçağı. Parti 17.
 * <ul>
 *   <li>Pasif – Çifte Fişek: normal vuruş bir koni saçma atar (her hedefe ilk saçma tam, sonrakiler az; kritikte daha çok
 *       saçma); 2 fişekten sonra doldurmak gerekir ({@link Cephane}).</li>
 *   <li>1 – Barut İzi: yoldakilere vuran mermi; durduğu yerde (duvara çarparsa hemen) dik bir şerit hâlinde patlar.</li>
 *   <li>2 – İs Bulutu: hasar ve yavaşlatma; 4 sn duman, içindeki rakip yakını görür.</li>
 *   <li>3 – Yana Kayış: kısa atılma, bir fişek doldurur, zırh/büyü direnci yığını (Sertlik).</li>
 *   <li>4 – Son Fişek: ilk şampiyonda ya da menzil sonunda koni hâlinde patlayan mermi; Haydut geri teper.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → sacma_haydut}).
 */
@KayitSirasi(53)
@StilAraligi(17200)
public class SacmaHaydut extends Champion {
	// Görsel stiller (17200-17299; çizimleri istemcide client/efekt/stil/SacmaHaydutEfektleri)
	public static final int STIL_SH_SACMA = 17201;        // saçma tanesi: kısa sarı-turuncu iz (mermi)
	public static final int STIL_SH_FLAS = 17202;         // namlu flaşı ve duman (patlama)
	public static final int STIL_SH_BARUT = 17203;        // Barut İzi mermisi (mermi)
	public static final int STIL_SH_BARUT_YER = 17204;    // yerde bekleyen barut şeridi (ışın)
	public static final int STIL_SH_BARUT_PATLAMA = 17205; // şerit patlaması (ışın)
	public static final int STIL_SH_KUTU = 17206;         // İs Bulutu kutusu (mermi)
	public static final int STIL_SH_DUMAN = 17207;        // is bulutu (yer)
	public static final int STIL_SH_SERTLIK = 17208;      // Sertlik yığını: ayak çevresinde demir halka (varlık)
	public static final int STIL_SH_SON = 17209;          // Son Fişek mermisi (mermi)
	public static final int STIL_SH_KONI = 17210;         // Son Fişek koni ışınları (ışın)

	private static final int BARUT = 0, IS = 1, KAYIS = 2, SON = 3;
	/** 3B model özel klibi ({@code ModelAnimasyon.OZEL + n}; istemcide SacmaHaydutModeli): boşalan tüfeğin dolumu. */
	public static final int ANIM_DOLUM = 0;

	public SacmaHaydut() {
		super("sacma_haydut", "Graves");
	}

	static final class Veri {
		Cephane cephane;
		int yigin;
		long yiginBitis;
		int yiginGorsel;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Yolun Sonu", "Sis Perdesi", "Hızlı Tetik", "Parça Tesiri"};
	}

	@Override
	public String rol() {
		return "Orman · Uzak Dövüşçü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Yeni Kader",
				"Normal vuruşun 4 saçmalık bir koni atar: bir hedefe ilk saçma %70-100 SG, sonrakiler %23-33 SG verir (yapılara %25 az). "
						+ "Kritikte 6 saçma daha geniş koniye çıkar, her biri %50 fazla vurur. 2 fişekten sonra doldurursun (2 sn, saldırı hızıyla kısalır; "
						+ "bu sırada normal vuruş yok); tek fişekle 2 sn vurmazsan da dolar. Birden çok saçma yiyen minyon geri itilir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"0,25 sn sonra barut mermisi atarsın: yoldakilere 50-150 (+%55 bonus SG) fiziksel. Durduğu yerde 2 sn sonra (duvara çarparsa hemen) "
						+ "dik bir şerit hâlinde patlar: 80-260 (+%45-105 bonus SG) fiziksel. (13-6 sn)",
				"Nişan yerine is kutusu atarsın: 60-260 (+%60 YG) büyü, 0,5 sn %50 yavaşlatma; 4 sn duman kalır, içindeki rakipler yakını görür. (26-18 sn)",
				"Yürüdüğün (yoksa baktığın) yöne kısa atılırsın, bir fişek doldurursun, saldırı zamanlayıcın sıfırlanır. 4 sn Sertlik yığını: yığın başı "
						+ "7-19 zırh ve yarısı büyü direnci (en çok 8); önünde rakip şampiyon varsa 2 yığın. Her saçma isabeti beklemeyi 0,5 sn kısaltır. (16-12 sn)",
				"0,25 sn sonra patlayıcı fişek atarsın: yoldakilere 275-575 (+%150 bonus SG) fiziksel. İlk şampiyonda ya da menzil sonunda arkasına koni hâlinde "
						+ "patlar: 200-440 (+%120 bonus SG) fiziksel. Sen geri tepersin. (100-60 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case BARUT -> Nisan.cizgi(lolBlok(BARUT, "menzil"), lolBlok(BARUT, "genislik"));
			case IS -> Nisan.alan(lolBlok(IS, "menzil"), lolBlok(IS, "yaricap"));
			case KAYIS -> Nisan.yon(lolBlok(KAYIS, "menzil"));
			case SON -> Nisan.cizgi(lolBlok(SON, "menzil"), lolBlok(SON, "genislik"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case BARUT -> 10 * 20;
			case IS -> 22 * 20;
			case KAYIS -> 14 * 20;
			case SON -> 80 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == KAYIS;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		if (durum.statlar == null) return false;
		Veri v = durum.veri();
		return switch (slot) {
			case BARUT -> barut(oyuncu, durum);
			case IS -> isBulutu(oyuncu, durum);
			case KAYIS -> kayis(oyuncu, durum, v, yon);
			case SON -> sonFisek(oyuncu, durum);
			default -> false;
		};
	}

	// --- Pasif: Çifte Fişek --------------------------------------------------------------------------------------------------

	/** Dolum süreleri saldırı hızıyla kısalır (taban SH'de wiki süreleri; en az {@code enAzDolum}). */
	private static Cephane cephane(PlayerState durum, Veri v) {
		var p = durum.statlar.veri.pasif;
		double kat = durum.statlar.veri.sayi("saldiriHizi") / Math.max(0.1, durum.statlar.saldiriHizi());
		double enAz = p.d("enAzDolum");
		int bos = (int) Math.round(Math.max(enAz, p.d("bosDolum") * kat) * 20);
		int kismi = (int) Math.round(Math.max(enAz * p.d("kismiDolum") / p.d("bosDolum"), p.d("kismiDolum") * kat) * 20);
		int bekle = (int) Math.round(p.d("bekleme") * 20);
		if (v.cephane == null) v.cephane = new Cephane((int) Math.round(p.d("fisek")), bos, bekle, kismi);
		else v.cephane.sureler(bos, bekle, kismi);
		return v.cephane;
	}

	@Override
	public Cephane cephane(PlayerState durum) {
		if (durum.statlar == null) return null;
		return cephane(durum, durum.veri());
	}

	private static double seviyeOrani(PlayerState durum, String sv1, String sv18) {
		var p = durum.statlar.veri.pasif;
		return LolVeri.seviyeArasi(p.d(sv1), p.d(sv18), durum.statlar.seviye);
	}

	/** Yapıya motorun tek mermisi gider: dört saçmanın toplamı, %25 az. */
	@Override
	public double saldiriCarpani(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		if (!(hedef instanceof Yapi) || durum.statlar == null) return 1;
		var p = durum.statlar.veri.pasif;
		double toplam = seviyeOrani(durum, "ilkSv1", "ilkSv18") + (p.d("sacma") - 1) * seviyeOrani(durum, "ekSv1", "ekSv18");
		return toplam * (1 - p.d("yapiAzaltma"));
	}

	@Override
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		return STIL_SH_SACMA;
	}

	@Override
	public boolean ozelUzakSaldiri(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (hedef instanceof Yapi || durum.statlar == null) return false;
		var p = durum.statlar.veri.pasif;
		ServerLevel level = oyuncu.level();
		double isabetEki = durum.statlar.bonus("isabet");
		double sgHasari = Math.max(0, hasar - isabetEki); // kritik çarpanı dahil SG kısmı
		double ilk = seviyeOrani(durum, "ilkSv1", "ilkSv18"), ek = seviyeOrani(durum, "ekSv1", "ekSv18");
		int sayi = (int) Math.round(kritik ? p.d("kritikSacma") : p.d("sacma"));
		double koni = Math.toRadians(kritik ? p.d("kritikKoni") : p.d("koni"));
		Vec3 bas = Hedefleme.namlu(oyuncu, 0.7, 0.3, -0.25);
		Vec3 hedefNokta = hedef.getBoundingBox().getCenter();
		Vec3 orta = hedefNokta.subtract(bas).normalize();
		Map<LivingEntity, Integer> isabet = new HashMap<>();
		Veri v = durum.veri();
		for (int i = 0; i < sayi; i++) {
			double a = sayi == 1 ? 0 : -koni / 2 + koni * i / (sayi - 1);
			Vec3 y = yatayDondur(orta, a);
			Mermi.firlat(new Mermi(oyuncu, bas, y, LolVeri.blok(p.d("hiz")) / 20, LolVeri.blok(p.d("menzil")))
					.genislik(LolVeri.blok(p.d("genislik")) / 2 + 0.35)
					.filtre(e -> !(e instanceof Yapi))
					.gorsel(STIL_SH_SACMA, 0.25F)
					.isabet((e, m) -> {
						int n = isabet.merge(e, 1, Integer::sum);
						double h = sgHasari * (n == 1 ? ilk : ek) + (n == 1 ? isabetEki : 0);
						OtomatikSaldiri.saldiriIsabeti(oyuncu, e, h, Hasar.Tur.FIZIKSEL, kritik, n == 1);
						// Her saçma isabeti Yana Kayış'ı kısaltır
						durum.sayaclar[KAYIS] = Math.max(0, durum.sayaclar[KAYIS] - (int) Math.round(p.d("eAzalma") * 20));
						if (n == 2 && !(e instanceof ServerPlayer) && !(e instanceof Kukla)) Hareket.it(e, oyuncu.position(), p.d("itme"));
					}));
		}
		GorselEfekt.patlama(level, STIL_SH_FLAS, bas, kritik ? 1.1 : 0.8, 5);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.45F, kritik ? 1.2F : 1.5F);
		// 3B model: şarjör boşaldıysa atış klibinden sonra dolum klibi (kalan dolum süresince)
		if (v.cephane != null && v.cephane.kalan(level.getGameTime()) <= 0) {
			Zamanlayici.sonra(oyuncu, 12, () -> {
				int kalan = v.cephane == null ? 0 : v.cephane.dolumKalan(oyuncu.level().getGameTime());
				if (kalan > 4) ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_DOLUM, kalan);
			});
		}
		return true;
	}

	private static Vec3 yatayDondur(Vec3 yon, double aci) {
		double c = Math.cos(aci), s = Math.sin(aci);
		return new Vec3(yon.x * c - yon.z * s, yon.y, yon.x * s + yon.z * c).normalize();
	}

	// --- 1: Barut İzi --------------------------------------------------------------------------------------------------------

	private boolean barut(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 b = oyuncu.getLookAngle();
		Vec3 yon0 = new Vec3(b.x, 0, b.z);
		Vec3 yon = yon0.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : yon0.normalize();
		Zamanlayici.sonra(oyuncu, durum.tick(BARUT, "gecikme"), () -> {
			if (!oyuncu.isAlive() || KitleKontrol.sersemMi(oyuncu) || KitleKontrol.susturulduMu(oyuncu)) return;
			ServerLevel level = oyuncu.level();
			Vec3 bas = Hedefleme.namlu(oyuncu, 0.7, 0.35, -0.25);
			double menzil = durum.blok(BARUT, "menzil");
			double hasar = durum.d(BARUT, "hasar") + durum.bonusAd() * durum.d(BARUT, "bonusAdOrani");
			Mermi[] m = new Mermi[1];
			m[0] = new Mermi(oyuncu, bas, yon, durum.blok(BARUT, "hiz") / 20, menzil)
					.genislik(durum.blok(BARUT, "genislik") / 2 + 0.3)
					.maksIsabet(Integer.MAX_VALUE)
					.filtre(e -> !(e instanceof Yapi))
					.gorsel(STIL_SH_BARUT, 0.5F)
					.isabet((e, x) -> Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL))
					.bitince(son -> {
						boolean duvar = m[0].gidilen() < menzil - 0.5;
						int bekle = duvar ? Math.max(1, durum.tick(BARUT, "duvarSure")) : durum.tick(BARUT, "patlamaSure");
						barutPatlat(oyuncu, durum, son, yon, bekle);
					});
			Mermi.firlat(m[0]);
			GorselEfekt.patlama(level, STIL_SH_FLAS, bas, 0.9, 5);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0F, 0.8F);
		});
		return true;
	}

	private void barutPatlat(ServerPlayer oyuncu, PlayerState durum, Vec3 merkez, Vec3 yon, int bekle) {
		ServerLevel level = oyuncu.level();
		Vec3 yan = new Vec3(-yon.z, 0, yon.x);
		double boy = durum.blok(BARUT, "seritBoy") / 2, en = durum.blok(BARUT, "seritEn") / 2;
		Vec3 m = merkez.add(0, 0.15, 0);
		int bekleyen = GorselEfekt.isin(level, STIL_SH_BARUT_YER, m.subtract(yan.scale(boy)), m.add(yan.scale(boy)), (float) (en * 2), bekle + 2);
		Zamanlayici.sonra(oyuncu, bekle, () -> {
			GorselEfekt.bitir(level, bekleyen, m);
			double hasar = durum.d(BARUT, "patlamaHasar") + durum.bonusAd() * durum.d(BARUT, "patlamaBonusAdOrani");
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, merkez, boy + 1.5, 3)) {
				if (e instanceof Yapi) continue;
				Vec3 f = new Vec3(e.getX() - merkez.x, 0, e.getZ() - merkez.z);
				double pay = e.getBbWidth() / 2;
				if (Math.abs(f.dot(yan)) > boy + pay || Math.abs(f.dot(yon)) > en + pay) continue;
				Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
			}
			GorselEfekt.isin(level, STIL_SH_BARUT_PATLAMA, m.subtract(yan.scale(boy)), m.add(yan.scale(boy)), (float) (en * 2), 10);
			level.playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0F, 1.1F);
		});
	}

	// --- 2: İs Bulutu --------------------------------------------------------------------------------------------------------

	private boolean isBulutu(ServerPlayer oyuncu, PlayerState durum) {
		double menzil = durum.blok(IS, "menzil");
		Vec3 yer = Hedefleme.yereNisan(oyuncu, menzil);
		if (yer == null) return false;
		ServerLevel level = oyuncu.level();
		Vec3 el = Hedefleme.namlu(oyuncu, 0.5, 0.3, 0.3);
		double hiz = durum.blok(IS, "hiz") / 20;
		int ucus = durum.tick(IS, "gecikme") + (int) Math.ceil(el.distanceTo(yer) / hiz);
		Zamanlayici.sonra(oyuncu, durum.tick(IS, "gecikme"), () -> GorselEfekt.mermi(level, STIL_SH_KUTU, el, yer.subtract(el), hiz, el.distanceTo(yer), 0.5, null));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1.0F, 0.6F);
		double r = durum.blok(IS, "yaricap");
		int sure = durum.tick(IS, "sure");
		Zamanlayici.sonra(oyuncu, ucus, () -> {
			double hasar = durum.d(IS, "hasar") + durum.ap() * durum.d(IS, "apOrani");
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, yer, r, 3)) {
				if (e instanceof Yapi) continue;
				Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
				KitleKontrol.yavaslat(e, durum.tick(IS, "yavasSure"), durum.d(IS, "yavas"));
			}
			level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 0.5F);
			GorselEfekt.yer(level, STIL_SH_DUMAN, yer.add(0, 0.05, 0), r, sure);
			// Duman: içindeki rakip oyuncular yakını görür (körlük, her 5 tick'te tazelenir)
			Alan.koy(new Alan(oyuncu, yer, r, sure).aralik(5).dusmanlara(e -> {
				if (e instanceof ServerPlayer p) p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 12, 0, false, false, true));
			}));
		});
		return true;
	}

	// --- 3: Yana Kayış -------------------------------------------------------------------------------------------------------

	private boolean kayis(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 yon) {
		Vec3 d = yon;
		if (d.lengthSqr() < 1.0E-4) {
			Vec3 b = oyuncu.getLookAngle();
			d = new Vec3(b.x, 0, b.z);
		}
		d = d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
		ServerLevel level = oyuncu.level();
		double mesafe = durum.blok(KAYIS, "menzil"), hiz = durum.blok(KAYIS, "hiz") / 20;
		Vec3 hedef = oyuncu.position().add(d.scale(mesafe));
		int[] sayac = {0};
		if (!Hareket.atil(oyuncu, hedef, hiz, (int) Math.ceil(mesafe / hiz) + 4, null, p -> {
			if (sayac[0]++ % 2 == 0) GorselEfekt.patlama(level, STIL_SH_FLAS, p.add(0, 0.3, 0), 0.5, 4);
		})) return false;
		long simdi = level.getGameTime();
		cephane(durum, v).ekle(1, simdi);
		durum.statlar.sonrakiSaldiri = 0; // saldırı zamanlayıcısı sıfırlanır
		// Sertlik: öndeki 1300 birimde görünen rakip şampiyon varsa 2 yığın
		double r = durum.blok(KAYIS, "sampiyonMenzil");
		Vec3 dd = d;
		boolean onde = !oyuncu.level().getEntitiesOfClass(LivingEntity.class, oyuncu.getBoundingBox().inflate(r),
				e -> (e instanceof ServerPlayer || e instanceof Kukla) && KitleKontrol.dusmanMi(oyuncu, e) && Hedefleme.gorunur(oyuncu, e)
						&& e.distanceTo(oyuncu) <= r && new Vec3(e.getX() - oyuncu.getX(), 0, e.getZ() - oyuncu.getZ()).normalize().dot(dd) > 0.5)
				.isEmpty();
		yiginEkle(oyuncu, durum, v, onde ? 2 : 1);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
		return true;
	}

	private void yiginEkle(ServerPlayer oyuncu, PlayerState durum, Veri v, int n) {
		long simdi = oyuncu.level().getGameTime();
		if (simdi > v.yiginBitis) v.yigin = 0;
		v.yigin = (int) Math.min(durum.d(KAYIS, "enCok"), v.yigin + n);
		yiginTazele(oyuncu, durum, v);
	}

	private void yiginTazele(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		int sure = durum.tick(KAYIS, "yiginSure");
		v.yiginBitis = oyuncu.level().getGameTime() + sure;
		double z = v.yigin * durum.d(KAYIS, "zirh");
		durum.statlar.kaliciAyarla("zirh", "sh_sertlik", z);
		durum.statlar.kaliciAyarla("buyuDirenci", "sh_sertlik", z * durum.d(KAYIS, "buyuDirenciOrani"));
		if (v.yiginGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.yiginGorsel, oyuncu.position());
		v.yiginGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_SH_SERTLIK, oyuncu, Math.max(1, v.yigin), sure);
	}

	private void yiginBitir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.yigin = 0;
		v.yiginBitis = 0;
		if (durum.statlar != null) {
			durum.statlar.kaliciAyarla("zirh", "sh_sertlik", 0);
			durum.statlar.kaliciAyarla("buyuDirenci", "sh_sertlik", 0);
		}
		if (v.yiginGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.yiginGorsel, oyuncu.position());
		v.yiginGorsel = 0;
	}

	/** Haydut minyon olmayan birime hasar verince Sertlik süresi tazelenir. */
	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (hasar <= 0 || !(kaynak.getEntity() instanceof ServerPlayer p) || hedef instanceof com.kuzencraft.sampiyonlar.mac.Minyon) return;
		PlayerState d = AbilityManager.durumVarsa(p, this);
		if (d == null || d.statlar == null) return;
		Veri v = d.veri();
		if (v.yigin > 0 && p.level().getGameTime() <= v.yiginBitis) yiginTazele(p, d, v);
	}

	// --- 4: Son Fişek --------------------------------------------------------------------------------------------------------

	private boolean sonFisek(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 b = oyuncu.getLookAngle();
		Vec3 yon0 = new Vec3(b.x, 0, b.z);
		Vec3 yon = yon0.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : yon0.normalize();
		Zamanlayici.sonra(oyuncu, durum.tick(SON, "gecikme"), () -> {
			if (!oyuncu.isAlive() || KitleKontrol.sersemMi(oyuncu) || KitleKontrol.susturulduMu(oyuncu)) return;
			ServerLevel level = oyuncu.level();
			Vec3 bas = Hedefleme.namlu(oyuncu, 0.7, 0.35, -0.25);
			double hasar = durum.d(SON, "hasar") + durum.bonusAd() * durum.d(SON, "bonusAdOrani");
			Set<LivingEntity> ilkVurulan = new HashSet<>();
			boolean[] patladi = {false};
			Mermi.firlat(new Mermi(oyuncu, bas, yon, durum.blok(SON, "hiz") / 20, durum.blok(SON, "menzil"))
					.genislik(durum.blok(SON, "genislik") / 2 + 0.2)
					.maksIsabet(Integer.MAX_VALUE)
					.filtre(e -> !(e instanceof Yapi))
					.gorsel(STIL_SH_SON, 0.8F)
					.isabet((e, m) -> {
						Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
						ilkVurulan.add(e);
						if (e instanceof ServerPlayer || e instanceof Kukla) m.dur();
					})
					.bitince(son -> {
						if (patladi[0]) return;
						patladi[0] = true;
						koniPatlat(oyuncu, durum, son, yon, ilkVurulan);
					}));
			// Geri tepme: baktığı yönün tersine
			Hareket.it(oyuncu, oyuncu.position().add(yon), durum.blok(SON, "geriTepme") / 6.0) /* 1,0 ≈ 6 blok */;
			GorselEfekt.patlama(level, STIL_SH_FLAS, bas, 1.6, 7);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 0.7F);
		});
		return true;
	}

	/** 60° koni, patlama noktasının {@code koniGeri} gerisinden ileri; ilk hasarı yiyenler dışındakilere. */
	private void koniPatlat(ServerPlayer oyuncu, PlayerState durum, Vec3 nokta, Vec3 yon, Set<LivingEntity> haric) {
		ServerLevel level = oyuncu.level();
		Vec3 tepe = nokta.subtract(yon.scale(durum.blok(SON, "koniGeri")));
		double boy = durum.blok(SON, "koniBoy");
		double yarim = Math.toRadians(durum.d(SON, "koniAci") / 2);
		double hasar = durum.d(SON, "koniHasar") + durum.bonusAd() * durum.d(SON, "koniBonusAdOrani");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, tepe, boy + 1, 4)) {
			if (e instanceof Yapi || haric.contains(e)) continue;
			Vec3 f = new Vec3(e.getX() - tepe.x, 0, e.getZ() - tepe.z);
			double l = f.length();
			if (l > boy + e.getBbWidth() / 2) continue;
			if (l > 0.5 && f.normalize().dot(yon) < Math.cos(yarim)) continue;
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
		}
		Vec3 m = tepe.add(0, 0.6, 0);
		for (int i = -2; i <= 2; i++) {
			Vec3 y = yatayDondur(yon, yarim * i / 2.0);
			GorselEfekt.isin(level, STIL_SH_KONI, m, m.add(y.scale(boy)), 0.9F, 10);
		}
		GorselEfekt.patlama(level, STIL_SH_FLAS, nokta.add(0, 0.6, 0), 2.2, 10);
		level.playSound(null, nokta.x, nokta.y, nokta.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.4F, 0.8F);
	}

	// --- Tick / HUD ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		cephane(durum, v);
		if (v.yigin > 0 && oyuncu.level().getGameTime() > v.yiginBitis) yiginBitir(oyuncu, durum, v);
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		yiginBitir(oyuncu, durum, durum.veri());
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		Zamanlayici.temizle(oyuncu);
		yiginBitir(oyuncu, durum, v);
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.cephane == null ? 2 : v.cephane.kalan(oyuncu.level().getGameTime());
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.sacma_haydut", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, v.yigin > 0 ? 1 : 0, 0};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static int fisek(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.cephane == null ? -1 : v.cephane.kalan(oyuncu.level().getGameTime());
	}

	public static int yigin(PlayerState durum) {
		Veri v = durum.veri();
		return v.yigin;
	}
}
