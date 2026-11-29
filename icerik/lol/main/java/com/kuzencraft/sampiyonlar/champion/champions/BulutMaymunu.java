package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Golgeler;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.mac.OrmanYavrusu;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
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
 * Bulut Maymunu (Bulut Maymunu esinli): bulut üstünde gezen, taş derili, asalı hilebaz savaşçı.
 * <ul>
 *   <li>Pasif – Taş Deri: bonus zırh ve can yenilenmesi; şampiyona/canavara hasar verdikçe yığın (en çok 5), her yığın etkiyi
 *       bir kat daha artırır.</li>
 *   <li>1 – Ezici Darbe: sonraki vuruş daha uzaktan, ek fiziksel hasar, zırh azaltma; normal vuruşlar beklemesini kısaltır.</li>
 *   <li>2 – Savaşçı Hilekâr: kısa atılma + 1 sn görünmezlik; arkada 4 sn kendi kendine vuran kopya ({@link Golgeler}) kalır.</li>
 *   <li>3 – Bulut Darbesi: düşmana atılır, yanındaki 2 düşmana daha vurur; saldırı hızı kazanır.</li>
 *   <li>4 – Kasırga: 2 sn döner, çevresindekileri azami canlarına göre hırpalayıp havaya kaldırır; ikinci kez basılabilir.
 *       Kopya varsa o da döner.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → bulut_maymunu}).
 */
@KayitSirasi(36)
@StilAraligi(5900)
public class BulutMaymunu extends Champion {
	// Görsel stiller (5900-5999; çizimleri istemcide client/efekt/stil/BulutMaymunuEfektleri)
	public static final int STIL_BM_DARBE = 5901;       // Ezici Darbe: altın-taş kırığı + asa parıltısı (patlama)
	public static final int STIL_BM_KOPYA = 5902;       // Savaşçı Hilekâr kopyası: altın-kahve silüet, bulut taban (yer)
	public static final int STIL_BM_BULUT = 5903;       // Bulut Darbesi atılma izi: beyaz bulut şeridi (ışın)
	public static final int STIL_BM_KASIRGA = 5904;     // Kasırga: gövdede dönen asa halkaları (varlık; boyut = yarıçap)
	public static final int STIL_BM_DUMAN = 5905;       // görünmezliğe giriş: altın-gri bulut flaşı (patlama)
	public static final int STIL_BM_KASIRGA_YER = 5906; // kopyanın Kasırga'sı: yerde dönen asa halkası (yer; r = yarıçap)

	private static final int DARBE = 0, HILEKAR = 1, BULUT = 2, KASIRGA = 3;
	private static final String KOPYA = "bm_w";

	public BulutMaymunu() {
		super("bulut_maymunu", "Bulut Maymunu");
	}

	static final class Veri {
		long sonTick;
		// Pasif
		int yigin;
		long yiginBitis, sonDusus;
		// Ezici Darbe
		long qBitis;
		// Savaşçı Hilekâr
		LivingEntity sonHedef;
		long kopyaSonraki;
		double kopyaOran;
		// Bulut Darbesi
		boolean atiliyor;
		// Kasırga
		long rBitis, rSonraki, rTekrarBas, rPencereBitis;
		boolean rIkinciHak, kopyaDonuyor;
		int rGorsel, kopyaGorsel;
		Vec3 kopyaKonum;
		final Set<LivingEntity> rVurulan = new HashSet<>();
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Uzayan Asa", "Hayalet İkiz", "Bulut Sıçrayışı", "Asa Fırtınası"};
	}

	@Override
	public String rol() {
		return "Orman · Dövüşçü · Dalıcı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Sertleşmiş Kürk",
				"4,5-10 bonus zırh ve 5 sn'de azami canının %0,35'i kadar yenilenme. Şampiyona ya da canavara hasar verince 5 sn yığın "
						+ "kazanırsın (en çok 5); her yığın bu etkiyi bir kat daha artırır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Sonraki vuruşun 135-175 birim daha uzağa erişir: +20-120 (+%50 bonus SG) fiziksel, hedefin zırhı 3 sn %10-30 azalır. "
						+ "Senin ya da kopyanın her vuruşu beklemeyi 0,5 sn kısaltır. (8-6 sn)",
				"Kısa bir atılma yapıp 1 sn görünmez olursun (saldırınca bozulur). Yerinde 4 sn kalan kopyan, normal hasarının "
						+ "%40-60'ı ile yakındaki düşmanlara vurur ve Asa Fırtınası'nı da kullanır. (22-18 sn)",
				"Nişangahtaki düşmana bulutla atılırsın: o ve yanındaki en çok 2 düşman 80-240 (+%100 YG) büyü hasarı alır. "
						+ "Varınca 5 sn %40-60 saldırı hızı. (10-7 sn)",
				"2 sn dönersin: çevredekiler 0,25 sn'de bir azami canlarının %1-2'si (+%34 SG) fiziksel hasar alır ve bir kez havaya "
						+ "kalkar; %20 hızlanırsın. 8 sn içinde bir kez daha basabilirsin. (130-90 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case HILEKAR -> Nisan.yon(lolBlok(HILEKAR, "menzil")).duvarAsan();
			case BULUT -> Nisan.hedef(lolBlok(BULUT, "menzil"));
			case KASIRGA -> Nisan.cevre(lolBlok(KASIRGA, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case DARBE -> 8 * 20;
			case HILEKAR -> 22 * 20;
			case BULUT -> 10 * 20;
			case KASIRGA -> 130 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		if (slot != KASIRGA) return false;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		return v.rIkinciHak && simdi >= v.rTekrarBas && simdi <= v.rPencereBitis;
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). W ve E atılma. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == HILEKAR || slot == BULUT;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		// Temel yetenek kullanmak dönmeyi keser (LoL)
		if (slot != KASIRGA && donuyor(oyuncu, v)) donmeyiBitir(oyuncu.level(), v);
		return switch (slot) {
			case DARBE -> darbe(oyuncu, durum, v);
			case HILEKAR -> hilekar(oyuncu, durum, v, yon);
			case BULUT -> bulut(oyuncu, durum, v);
			case KASIRGA -> kasirga(oyuncu, durum, v);
			default -> false;
		};
	}

	private static boolean canavar(LivingEntity e) {
		return OrmanYavrusu.canavarMi(e);
	}

	// --- Pasif: Taş Deri ------------------------------------------------------------------------------------------------

	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (hasar <= 0 || !(kaynak.getEntity() instanceof ServerPlayer p) || hedef == p) return;
		PlayerState durum = AbilityManager.durumVarsa(p, this);
		if (durum == null || durum.statlar == null) return;
		if (!(hedef instanceof ServerPlayer || hedef instanceof com.kuzencraft.sampiyonlar.champion.Kukla || canavar(hedef))) return;
		Veri v = durum.veri();
		var ps = durum.statlar.veri.pasif;
		long simdi = p.level().getGameTime();
		v.yigin = Math.min((int) ps.d("yiginEnCok"), v.yigin + 1);
		v.yiginBitis = simdi + Math.round(ps.d("yiginSure") * 20);
		v.sonDusus = v.yiginBitis;
		pasifUygula(p, durum, v);
	}

	private void pasifUygula(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Statlar st = durum.statlar;
		var ps = st.veri.pasif;
		long simdi = oyuncu.level().getGameTime();
		double kat = 1 + v.yigin;
		double zirh = LolVeri.seviyeArasi(ps.dizi("zirh").get(0).getAsDouble(), ps.dizi("zirh").get(1).getAsDouble(), st.seviye) * kat;
		st.geciciEkle("zirh", "bm_pasif_zirh", zirh, 30, simdi);
		st.geciciEkle("canYenilemeDuz", "bm_pasif_can", ps.d("canYenileme") * st.maxCan() * kat, 30, simdi);
	}

	// --- 1: Ezici Darbe -------------------------------------------------------------------------------------------------

	private boolean darbe(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.qBitis = oyuncu.level().getGameTime() + durum.tick(DARBE, "sure");
		if (durum.statlar != null) durum.statlar.sonrakiSaldiri = 0; // saldırı zamanlayıcısı sıfırlanır
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1.0F, 0.7F);
		return true;
	}

	private static boolean qHazir(ServerPlayer oyuncu, Veri v) {
		return v.qBitis > oyuncu.level().getGameTime();
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return qHazir(oyuncu, durum.veri()) ? durum.blok(DARBE, "ekMenzil") : 0;
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return ekSaldiriMenzili(oyuncu, durum, null);
	}

	@Override
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return ekSaldiriMenzili(oyuncu, durum, null);
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Gorunmezlik.boz(oyuncu); // saldırmak görünmezliği bozar
		return true;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (!(hedef instanceof Yapi)) v.sonHedef = hedef;
		qKisalt(durum);
		if (!qHazir(oyuncu, v)) return;
		v.qBitis = 0;
		ServerLevel level = oyuncu.level();
		if (!(hedef instanceof Yapi) && hedef.isAlive()) {
			Hasar.procHasar(oyuncu, hedef, durum.d(DARBE, "hasar") + durum.bonusAd() * durum.d(DARBE, "bonusAdOrani"), Hasar.Tur.FIZIKSEL);
			Statlar hs = Hasar.statlar(hedef);
			if (hs != null) hs.geciciEkle("zirhAzaltma", "bm_q", durum.d(DARBE, "zirhAzaltma"), durum.tick(DARBE, "zirhSure"), level.getGameTime());
		}
		GorselEfekt.patlama(level, STIL_BM_DARBE, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 1.2, 8);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6F, 1.5F);
	}

	/** Bulut Maymunu ya da kopyası vurdu: Ezici Darbe beklemesi kısalır. */
	private static void qKisalt(PlayerState durum) {
		int azalt = durum.tick(DARBE, "beklemeAzaltma");
		durum.sayaclar[DARBE] = Math.max(0, durum.sayaclar[DARBE] - azalt);
	}

	// --- 2: Savaşçı Hilekâr ---------------------------------------------------------------------------------------------

	private boolean hilekar(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 yon) {
		ServerLevel level = oyuncu.level();
		Vec3 y = yon;
		if (y == null || y.lengthSqr() < 1.0E-4) {
			Vec3 b = oyuncu.getLookAngle();
			y = new Vec3(b.x, 0, b.z);
		}
		y = y.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : y.normalize();
		Vec3 bas = oyuncu.position();
		int sure = durum.tick(HILEKAR, "kopyaSure");
		Golgeler.olustur(oyuncu, KOPYA, bas, bas, 0.1, sure, STIL_BM_KOPYA, 0);
		v.kopyaOran = durum.d(HILEKAR, "kopyaHasar");
		v.kopyaSonraki = level.getGameTime() + durum.tick(HILEKAR, "mcIlkSaldiri");
		double menzil = durum.blok(HILEKAR, "menzil");
		double hiz = durum.blok(HILEKAR, "hiz") / 20;
		Hareket.atilDuvarAsar(oyuncu, bas.add(y.scale(menzil)), hiz, (int) Math.ceil(menzil / hiz) + 4, null, null);
		Gorunmezlik.ver(oyuncu, durum.tick(HILEKAR, "gorunmezlik"));
		GorselEfekt.patlama(level, STIL_BM_DUMAN, bas.add(0, 1, 0), 1.6, 10);
		level.playSound(null, bas.x, bas.y, bas.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0F, 1.2F);
		return true;
	}

	/** Kopyanın normal vuruşu: Bulut Maymunu'nun son vurduğu düşman öncelikli, 275 birim içinde. */
	private void kopyaSaldirisi(ServerPlayer oyuncu, PlayerState durum, Veri v, Golgeler.Golge g) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (simdi < v.kopyaSonraki || durum.statlar == null) return;
		double r = durum.blok(HILEKAR, "kopyaMenzil") + 0.6;
		Vec3 m = g.konum();
		LivingEntity hedef = null;
		if (v.sonHedef != null && v.sonHedef.isAlive() && KitleKontrol.dusmanMi(oyuncu, v.sonHedef) && yatay(v.sonHedef.position(), m) <= r + v.sonHedef.getBbWidth() / 2) {
			hedef = v.sonHedef;
		} else {
			double en = Double.MAX_VALUE;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 3)) {
				double d = yatay(e.position(), m);
				if (d < en) {
					en = d;
					hedef = e;
				}
			}
		}
		if (hedef == null) return;
		v.kopyaSonraki = simdi + Math.max(4, Math.round(20 / durum.statlar.saldiriHizi()));
		Hasar.yetenek(oyuncu, hedef, durum.statlar.ad() * v.kopyaOran, Hasar.Tur.FIZIKSEL);
		qKisalt(durum);
		GorselEfekt.isin(level, STIL_BM_BULUT, m.add(0, 1.1, 0), hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 0.25, 4);
		GorselEfekt.patlama(level, STIL_BM_DARBE, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 0.6, 5);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.6F, 1.3F);
	}

	private static double yatay(Vec3 a, Vec3 b) {
		double dx = a.x - b.x, dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	// --- 3: Bulut Darbesi -----------------------------------------------------------------------------------------------

	private boolean bulut(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.atiliyor) return false;
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, durum.blok(BULUT, "menzil") + 1.2,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && !(e instanceof Yapi));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok_genel"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.position();
		double hiz = durum.blok(BULUT, "hiz") / 20;
		v.atiliyor = true;
		Hareket.atil(oyuncu, hedef, hiz, (int) Math.ceil(bas.distanceTo(hedef.position()) / hiz) + 8, x -> bulutVardi(oyuncu, durum, v, hedef), null);
		GorselEfekt.isin(level, STIL_BM_BULUT, bas.add(0, 0.3, 0), hedef.position().add(0, 0.3, 0), 1.0, 10);
		level.playSound(null, bas.x, bas.y, bas.z, SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.0F, 1.0F);
		return true;
	}

	private void bulutVardi(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		v.atiliyor = false;
		if (!oyuncu.isAlive()) return;
		ServerLevel level = oyuncu.level();
		double h = durum.d(BULUT, "hasar") + durum.ap() * durum.d(BULUT, "apOrani");
		List<LivingEntity> vurulan = new ArrayList<>();
		if (hedef.isAlive()) vurulan.add(hedef);
		Vec3 m = hedef.position();
		List<LivingEntity> yakin = new ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, m, durum.blok(BULUT, "yaricap") + 0.5, 3));
		yakin.removeIf(e -> e == hedef || e instanceof Yapi);
		yakin.sort((a, b) -> Double.compare(a.distanceToSqr(m), b.distanceToSqr(m)));
		for (int i = 0; i < Math.min((int) durum.d(BULUT, "ekHedef"), yakin.size()); i++) vurulan.add(yakin.get(i));
		for (LivingEntity e : vurulan) {
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
			GorselEfekt.patlama(level, STIL_BM_DARBE, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.0, 7);
		}
		if (hedef.isAlive()) v.sonHedef = hedef;
		if (durum.statlar != null) durum.statlar.geciciEkle("saldiriHizi", "bm_e", durum.d(BULUT, "saldiriHizi"), durum.tick(BULUT, "sure"), level.getGameTime());
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 1.8F);
	}

	// --- 4: Kasırga -----------------------------------------------------------------------------------------------------

	private boolean kasirga(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (v.rIkinciHak && simdi <= v.rPencereBitis) {
			if (simdi < v.rTekrarBas) return false;
			v.rIkinciHak = false;
			donmeyeBasla(oyuncu, durum, v);
			return false; // bekleme ilk kullanımda başladı
		}
		donmeyeBasla(oyuncu, durum, v);
		v.rIkinciHak = true;
		v.rTekrarBas = simdi + durum.tick(KASIRGA, "tekrarGecikme");
		v.rPencereBitis = simdi + durum.tick(KASIRGA, "sure") + durum.tick(KASIRGA, "tekrarPencere");
		return true;
	}

	private void donmeyeBasla(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		donmeyiBitir(level, v);
		long simdi = level.getGameTime();
		int sure = durum.tick(KASIRGA, "sure");
		double r = durum.blok(KASIRGA, "yaricap");
		v.rBitis = simdi + sure + 1;
		v.rSonraki = simdi + durum.tick(KASIRGA, "aralik");
		v.rVurulan.clear();
		v.rGorsel = GorselEfekt.varlik(level, STIL_BM_KASIRGA, oyuncu, r, sure);
		if (durum.statlar != null) durum.statlar.geciciEkle("hareket", "bm_r", durum.d(KASIRGA, "hareket"), sure, simdi);
		Golgeler.Golge g = Golgeler.bul(oyuncu, KOPYA);
		v.kopyaDonuyor = g != null;
		if (g != null) {
			v.kopyaKonum = g.konum();
			v.kopyaGorsel = GorselEfekt.yer(level, STIL_BM_KASIRGA_YER, g.konum(), r, Math.min(sure, g.kalan()));
		}
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.0F, 0.9F);
	}

	private static boolean donuyor(ServerPlayer oyuncu, Veri v) {
		return v.rBitis > oyuncu.level().getGameTime();
	}

	private static void donmeyiBitir(ServerLevel level, Veri v) {
		if (v.rBitis > level.getGameTime()) {
			GorselEfekt.bitir(level, v.rGorsel, Vec3.ZERO);
			if (v.kopyaDonuyor) GorselEfekt.bitir(level, v.kopyaGorsel, v.kopyaKonum == null ? Vec3.ZERO : v.kopyaKonum);
		}
		v.rBitis = 0;
		v.kopyaDonuyor = false;
	}

	/** Bir Kasırga vuruşu (0,25 sn'de bir): {@code m} çevresindekilere, {@code oran} kopyanın hasar oranı. */
	private void kasirgaVurusu(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 m, double oran) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(KASIRGA, "yaricap");
		double canavarSinir = durum.d(KASIRGA, "canavarSinir") * durum.d(KASIRGA, "aralik");
		// Dikeyde geniş: kendi kaldırdığı (havadaki) hedefler de vurulmaya devam eder (LoL'de havadaki birim dairede kalır)
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 6)) {
			double h = durum.d(KASIRGA, "canOrani") * Hasar.lolCan(e) + durum.ad() * durum.d(KASIRGA, "adOrani");
			if (canavar(e)) h = Math.min(h, canavarSinir);
			Hasar.yetenek(oyuncu, e, h * oran, Hasar.Tur.FIZIKSEL);
			if (v.rVurulan.add(e)) {
				KitleKontrol.havayaKaldir(e, durum.tick(KASIRGA, "hava"), 1.2);
				GorselEfekt.patlama(level, STIL_BM_DARBE, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.0, 6);
			}
		}
	}

	// --- Tick -----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		v.sonTick = simdi;
		// Pasif: süre dolunca yığınlar saniyede bir düşer
		if (v.yigin > 0 && simdi >= v.yiginBitis && simdi >= v.sonDusus) {
			v.yigin--;
			v.sonDusus = simdi + Math.round(durum.statlar.veri.pasif.d("sonmeAralik") * 20);
		}
		if (simdi % 10 == 0) pasifUygula(oyuncu, durum, v);
		if (v.atiliyor && !Hareket.atiliyorMu(oyuncu)) v.atiliyor = false;
		Golgeler.Golge g = Golgeler.bul(oyuncu, KOPYA);
		if (g != null && !donuyor(oyuncu, v)) kopyaSaldirisi(oyuncu, durum, v, g);
		if (donuyor(oyuncu, v) && simdi >= v.rSonraki) {
			v.rSonraki = simdi + Math.max(1, durum.tick(KASIRGA, "aralik"));
			kasirgaVurusu(oyuncu, durum, v, oyuncu.position(), 1);
			if (v.kopyaDonuyor && g != null) kasirgaVurusu(oyuncu, durum, v, g.konum(), v.kopyaOran);
			else if (v.kopyaDonuyor) {
				GorselEfekt.bitir(level, v.kopyaGorsel, v.kopyaKonum == null ? Vec3.ZERO : v.kopyaKonum);
				v.kopyaDonuyor = false;
			}
		}
		if (v.rIkinciHak && simdi > v.rPencereBitis) v.rIkinciHak = false;
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		donmeyiBitir(oyuncu.level(), v);
		Golgeler.Golge g = Golgeler.bul(oyuncu, KOPYA);
		if (g != null) Golgeler.kaldir(g);
		if (durum.statlar != null) {
			for (String k : new String[] {"bm_pasif_zirh", "bm_pasif_can", "bm_e", "bm_r"}) durum.statlar.geciciKaldir(k);
		}
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.yigin;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		int[] s = new int[4];
		s[DARBE] = (int) Math.max(0, v.qBitis - v.sonTick);
		s[KASIRGA] = (int) Math.max(0, v.rBitis - v.sonTick);
		return s;
	}

	// --- Testler için ---------------------------------------------------------------------------------------------------

	public static int yigin(PlayerState durum) {
		Veri v = durum.veri();
		return v.yigin;
	}

	public static boolean donuyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.rBitis > v.sonTick;
	}
}
