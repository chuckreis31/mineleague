package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Tilki Büyücü: çevik bir suikastçı büyücü. Küresi gidip döner, büyüsüyle düşmanı kendine yürütür, ultisiyle üç kez atılır.
 * <ul>
 *   <li>Pasif – Ruh Avı: yeteneklerin her 9 isabetinde 2 kalp iyileşirsin.</li>
 *   <li>1 – Aldatma Küresi: ileri giden ve geri dönen küre; gidişte ve dönüşte ayrı hasar verir.</li>
 *   <li>2 – Tilki Ateşi: 3 tilki ateşi yakındaki düşmanlara kendiliğinden uçar; kısa süre hızlanırsın.</li>
 *   <li>3 – Büyüleme: öpücük fırlatır; vurduğu düşman hasar alır ve 1,5 sn sana doğru yürür.</li>
 *   <li>4 – Ruh Hücumu: hareket yönüne atılırsın; 10 sn içinde 2 kez daha atılabilirsin. Her atılma yakındaki 3 düşmana ruh oku atar.</li>
 * </ul>
 */
@KayitSirasi(9)
@StilAraligi(900)
public class TilkiBuyucu extends Champion {
	// Görsel stiller (900-999; çizimleri istemcide client/efekt/stil/TilkiBuyucuEfektleri)
	// Tilki Büyücü (pembe-mavi tilki ateşi)
	public static final int STIL_TB_KURE = 901;         // pembe-mavi dönen küre (gidiş-dönüş)
	public static final int STIL_TB_ATES = 902;         // küçük mavi tilki ateşi (takip eden)
	public static final int STIL_TB_ATESLER = 903;      // etrafında dönen 3 ateş (varlık)
	public static final int STIL_TB_OPUCUK = 904;       // pembe kalp mermisi
	public static final int STIL_TB_BUYU = 905;         // büyülenen hedefin üstünde pembe kalpler (varlık)
	public static final int STIL_TB_HUCUM = 906;        // atılma izi: mavi-pembe tüy parıltısı (patlama)
	public static final int STIL_TB_RUH = 907;          // ulti ruh oku (takip eden)
	public static final int STIL_TB_ISABET = 908;       // pembe isabet

	private static final int KURE = 0, ATES = 1, BUYU = 2, HUCUM = 3;

	// Sayılar LoL verisinden (data/sampiyonlar/lol_degerleri.json)

	/** Ruh Avı için gereken isabet sayısı (json pasif "esik"). */
	private static int avEsik() {
		return (int) com.kuzencraft.sampiyonlar.stat.LolVeri.get("tilki_buyucu").pasif.d("esik");
	}

	public TilkiBuyucu() {
		super("tilki_buyucu", "Tilki Büyücü");
	}

	static final class Veri {
		int av;
		int hucumSure;
		int hucumHak;
		int hucumKilit;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Gezgin İnci", "Tilki Işıkları", "Büyüleyici Öpücük", "Tilki Sıçrayışları"};
	}

	@Override
	public String rol() {
		return "Büyücü · Suikastçı";
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Gidip dönen küre: gidişte 35-135 (+%50 YG) büyü, dönüşte aynı kadar gerçek hasar. (7 sn)",
				"3 tilki ateşi yakındaki düşmanlara uçar: 40-120 (+%40 YG); aynı hedefe sonrakiler %40. %40 hızlanırsın. (9-5 sn)",
				"Öpücük: 80-240 (+%85 YG) büyü hasarı; hedef 1,2-1,8 sn büyülenip sana yürür. (12 sn)",
				"Atılırsın; 15 sn içinde 2 kez daha. Her atılma yakındaki 3 düşmana 75-175 (+%35 YG). (140-100 sn)",
		};
	}

	@Override
	public String[] pasif() {
		return new String[] {"Ay Işığında Onarım", "Yeteneklerinin her 9 isabetinde 35-95 (seviyeye göre) +%20 YG iyileşirsin."};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case KURE -> Nisan.cizgi(lolBlok(0, "menzil"), lolBlok(0, "genislik"));
			case ATES -> Nisan.cevre(lolBlok(1, "menzil"));
			case BUYU -> Nisan.cizgi(lolBlok(2, "menzil"), lolBlok(2, "genislik"));
			case HUCUM -> Nisan.yon(lolBlok(3, "menzil")).duvarAsan();
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case KURE -> 7 * 20;
			case ATES -> 9 * 20;
			case BUYU -> 12 * 20;
			case HUCUM -> 60 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == HUCUM && v.hucumSure > 0 && v.hucumHak > 0;
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). R atılma. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == HUCUM;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case KURE -> aldatmaKuresi(oyuncu, durum, v);
			case ATES -> tilkiAtesi(oyuncu, durum, v);
			case BUYU -> buyuleme(oyuncu, durum, v);
			case HUCUM -> ruhHucumu(oyuncu, durum, v, yon);
			default -> false;
		};
	}

	private static double hasar(PlayerState durum, int slot) {
		return durum.d(slot, "hasar") + durum.ap() * durum.d(slot, "apOrani");
	}

	/** Yetenek isabeti: hasar + Ruh Avı sayacı. */
	private void vur(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity h, double hasar,
			com.kuzencraft.sampiyonlar.stat.Hasar.Tur tur) {
		AbilityManager.ekHasar(oyuncu, h, hasar, tur);
		GorselEfekt.patlama(oyuncu.level(), STIL_TB_ISABET, h.position().add(0, h.getBbHeight() * 0.55, 0), 0.6, 6);
		if (++v.av >= avEsik()) {
			v.av = 0;
			int sv = durum.statlar == null ? 18 : durum.statlar.seviye;
			var p = com.kuzencraft.sampiyonlar.stat.LolVeri.get(id()).pasif;
			Destek.iyilestir(oyuncu, (float) (com.kuzencraft.sampiyonlar.stat.LolVeri.seviyeArasi(p.d("minyonIyilesmeSv1"), p.d("minyonIyilesmeSv18"), sv)
					+ p.d("minyonApOrani") * durum.ap()));
		}
	}

	// --- 1: Aldatma Küresi ---------------------------------------------------------------------

	private boolean aldatmaKuresi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(oyuncu.getLookAngle().scale(0.6));
		double hasar = hasar(durum, KURE);
		// LoL: dönüşte 60'tan 2600'e hızlanır; burada dönüş de aynı hızda
		Mermi.firlat(new Mermi(oyuncu, bas, oyuncu.getLookAngle(), durum.blok(KURE, "hiz") / 20, durum.blok(KURE, "menzil"))
				.geriDonen()
				.maksIsabet(Integer.MAX_VALUE)
				.genislik(durum.blok(KURE, "genislik") / 2)
				.gorsel(STIL_TB_KURE, 0.7F)
				.isabet((h, m) -> {
					// LoL: gidişte büyü, dönüşte gerçek hasar
					vur(oyuncu, durum, v, h, hasar, m.donuyor() ? com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK : com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1.2F,
							m.donuyor() ? 1.8F : 1.2F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 1.5F);
		return true;
	}

	// --- 2: Tilki Ateşi -----------------------------------------------------------------------

	private boolean tilkiAtesi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (durum.statlar != null) {
			durum.statlar.geciciEkle("hareket", "tilki_atesi", durum.d(ATES, "hiz"), durum.tick(ATES, "hizSure"), level.getGameTime());
		}
		GorselEfekt.varlik(level, STIL_TB_ATESLER, oyuncu, 1.2, 10);
		double menzil = durum.blok(ATES, "menzil");
		int adet = (int) durum.d(ATES, "adet");
		double atesHizi = durum.blok(ATES, "atesHiz") / 20;
		double ilk = hasar(durum, ATES), sonraki = ilk * durum.d(ATES, "sonrakiOran");
		java.util.Set<LivingEntity> vurulan = new java.util.HashSet<>();
		List<LivingEntity> hedefler = KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), menzil, 4);
		hedefler.sort(Comparator.comparingDouble(h -> h.distanceToSqr(oyuncu)));
		if (!hedefler.isEmpty()) {
			for (int i = 0; i < adet; i++) {
				LivingEntity h = hedefler.get(i % hedefler.size());
				double a = i * Math.PI * 2 / adet;
				Vec3 bas = oyuncu.position().add(Math.cos(a) * 1.0, 1.2, Math.sin(a) * 1.0);
				// +6 blok: takip payı (teknik)
				Mermi.firlat(new Mermi(oyuncu, bas, h.getBoundingBox().getCenter().subtract(bas), atesHizi, menzil + 6)
						.takip(h)
						.gorsel(STIL_TB_ATES, 0.5F)
						.isabet((x, m) -> vur(oyuncu, durum, v, x, vurulan.add(x) ? ilk : sonraki, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU)));
			}
		}
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.7F, 1.6F);
		return true;
	}

	// --- 3: Büyüleme ---------------------------------------------------------------------------

	private boolean buyuleme(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(oyuncu.getLookAngle().scale(0.6));
		double hasar = hasar(durum, BUYU);
		int sure = durum.tick(BUYU, "buyu");
		Mermi.firlat(new Mermi(oyuncu, bas, oyuncu.getLookAngle(), durum.blok(BUYU, "hiz") / 20, durum.blok(BUYU, "menzil"))
				.maksIsabet(1)
				.genislik(durum.blok(BUYU, "genislik") / 2)
				.gorsel(STIL_TB_OPUCUK, 0.6F)
				.isabet((h, m) -> {
					vur(oyuncu, durum, v, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
					KitleKontrol.buyule(h, oyuncu, sure);
					GorselEfekt.varlik(level, STIL_TB_BUYU, h, Math.max(0.8, h.getBbWidth()), sure);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.ALLAY_ITEM_GIVEN, SoundSource.PLAYERS, 1.5F, 1.2F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ALLAY_THROW, SoundSource.PLAYERS, 1.2F, 1.3F);
		return true;
	}

	// --- 4: Ruh Hücumu -------------------------------------------------------------------------

	private boolean ruhHucumu(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 yon) {
		boolean ilk = v.hucumSure <= 0;
		if (!ilk && (v.hucumHak <= 0 || v.hucumKilit > 0)) return false;
		if (ilk) {
			v.hucumSure = durum.tick(HUCUM, "pencere");
			v.hucumHak = (int) durum.d(HUCUM, "atilmaSayisi") - 1;
		} else {
			v.hucumHak--;
		}
		v.hucumKilit = durum.tick(HUCUM, "ara");
		ServerLevel level = oyuncu.level();
		Vec3 y = yon.lengthSqr() > 1.0E-4 ? yon : new Vec3(oyuncu.getLookAngle().x, 0, oyuncu.getLookAngle().z);
		y = y.normalize();
		Vec3 hedef = oyuncu.position().add(y.scale(durum.blok(HUCUM, "menzil")));
		GorselEfekt.patlama(level, STIL_TB_HUCUM, oyuncu.position().add(0, 1, 0), 1.2, 10);
		// LoL: atılma hızı 1200 + hareket hızının %100'ü (birim/sn)
		double hareketHizi = durum.statlar == null ? 0 : durum.statlar.hareketHizi();
		double hiz = Math.max(0.2, com.kuzencraft.sampiyonlar.stat.LolVeri.blok(durum.d(HUCUM, "hiz") + durum.d(HUCUM, "hizHareketOrani") * hareketHizi) / 20);
		int atilmaTick = (int) Math.ceil(oyuncu.position().distanceTo(hedef) / hiz) + 5; // +5: Hareket.atil hedefe yaklaşırken yavaşlar
		Hareket.atilDuvarAsar(oyuncu, hedef, hiz, atilmaTick, varan -> ruhOklari(oyuncu, durum, v),
				p -> {
					if (oyuncu.tickCount % 2 == 0) GorselEfekt.patlama(level, STIL_TB_HUCUM, p.add(0, 1, 0), 0.8, 8);
				});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FOX_TELEPORT, SoundSource.PLAYERS, 1.5F, 1.2F);
		return ilk;
	}

	private void ruhOklari(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double menzil = durum.blok(HUCUM, "okMenzil");
		double hasar = hasar(durum, HUCUM);
		List<LivingEntity> hedefler = KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), menzil, 4);
		hedefler.sort(Comparator.comparingDouble(h -> h.distanceToSqr(oyuncu)));
		double okHizi = durum.blok(HUCUM, "okHiz") / 20;
		for (int i = 0; i < Math.min((int) durum.d(HUCUM, "hedefSayisi"), hedefler.size()); i++) {
			LivingEntity h = hedefler.get(i);
			Vec3 bas = oyuncu.position().add(0, 1.3, 0);
			// +6 blok: takip payı (teknik)
			Mermi.firlat(new Mermi(oyuncu, bas, h.getBoundingBox().getCenter().subtract(bas), okHizi, menzil + 6)
					.takip(h)
					.gorsel(STIL_TB_RUH, 0.5F)
					.isabet((x, m) -> vur(oyuncu, durum, v, x, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU)));
		}
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.hucumSure > 0 && --v.hucumSure == 0) v.hucumHak = 0;
		if (v.hucumKilit > 0) v.hucumKilit--;
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		return ((Veri) durum.veri()).av;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.tilki_buyucu", yuk, avEsik());
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, 0, v.hucumSure > 0 && v.hucumHak > 0 ? v.hucumSure : 0};
	}
}
