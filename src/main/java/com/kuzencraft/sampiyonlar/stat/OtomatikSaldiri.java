package com.kuzencraft.sampiyonlar.stat;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.network.OtomatikSaldiriPayload;
import com.kuzencraft.sampiyonlar.network.VurusPayload;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

/**
 * LoL otomatik saldırısı. Şampiyon seçiliyken sol tık:
 * <ul>
 *   <li>Yakın dövüşçüler (menzil ≤ 250): hedefe anında vurur.</li>
 *   <li>Uzak menzilliler: nişangahtaki düşmana mermi; mermi varınca hasar.</li>
 * </ul>
 * Hasar = saldırı gücü (fiziksel). Saldırı hızı bekleme süresini belirler. Vanilla vuruş iptal edilir.
 * Yapılara (nexus) da işler; isabet etkileri ({@code Champion.vurdu}) tetiklenir.
 */
public final class OtomatikSaldiri {
	/** Mermi hızı (blok/tick): LoL'de ~2000 birim/sn. */
	public static final double MERMI_HIZI = 1.8;

	private record Ucan(ServerPlayer kaynak, LivingEntity hedef, long varis, double hasar, boolean kritik, Hasar.Tur tur, Vec3 bas, long cikis) {}

	private static final List<Ucan> UCANLAR = new ArrayList<>();
	/** Sunucunun menzil payı (blok): hedef kutusuna göz uzaklığı ≤ menzil + pay. İstemci de aynı payla arar. */
	public static final double MENZIL_PAYI = 0.8;
	/** Boşa giden tık (menzil dışı / korunuyor) bildirimleri arasında en az bu kadar tick. */
	private static final long BOS_ARALIK = 10;
	private static final java.util.Map<java.util.UUID, Long> SON_BOS = new java.util.HashMap<>();

	private OtomatikSaldiri() {}

	/** Hedefe bağlı olmayan saldırı menzili (blok; eşya bonusları dahil, yakın dövüşçüler en az 2.6). */
	public static double temelMenzil(Statlar st) {
		return Math.max(st.menzilBlok(), st.yakin() ? 2.6 : 0);
	}

	/**
	 * İstemcideki menzil halkasının yarıçapı (blok, oyuncunun merkezinden): {@link #dene} hedefin kutusuna
	 * {@code temelMenzil + ekSaldiriMenzili + MENZIL_PAYI} uzaktan vurur; halka bu sınırı gösterir (kenarı halkaya
	 * değen hedef vurulur, LoL'deki menzil + birim yarıçapı gibi). Şampiyonun her hedefe geçerli ek menzili
	 * ({@link com.kuzencraft.sampiyonlar.champion.Champion#surekliEkSaldiriMenzili}) dahil; tuzaklı hedef gibi
	 * hedefe özel ek menzil dahil değil.
	 */
	public static double halkaMenzili(ServerPlayer p, PlayerState s) {
		if (s == null || s.statlar == null || s.sampiyon == null) return 0;
		return temelMenzil(s.statlar) + s.sampiyon.surekliEkSaldiriMenzili(p, s) + MENZIL_PAYI;
	}

	public static void init() {
		com.kuzencraft.sampiyonlar.network.PaketSiniri.al(OtomatikSaldiriPayload.TYPE, (payload, p) -> {
			Entity e = payload.hedefId() >= 0 ? p.level().getEntity(payload.hedefId()) : null;
			dene(p, e instanceof LivingEntity le ? le : null, payload.yalnizSampiyon());
		});
		// Vanilla vuruş: şampiyon seçiliyse iptal edip otomatik saldırıya çevir
		AttackEntityCallback.EVENT.register((oyuncu, level, el, hedef, isabet) -> {
			// Maç kuruluyken kadro dışı oyuncu maçın birimine vanilya vuruşu da yapamaz (alt sınıfların hurtServer'ından önce)
			if (oyuncu instanceof ServerPlayer sp && com.kuzencraft.sampiyonlar.mac.Izleyiciler.karisamaz(sp, hedef)) return InteractionResult.FAIL;
			if (!(oyuncu instanceof ServerPlayer p) || AbilityManager.durum(p) == null) {
				return level.isClientSide() && SampiyonVarMi.istemcide() && hedef instanceof LivingEntity
						? InteractionResult.FAIL : InteractionResult.PASS;
			}
			if (hedef instanceof LivingEntity le) {
				dene(p, le);
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
	}

	/** İstemcide şampiyon seçili mi? (istemci kodu ayarlar; sunucuda hep false) */
	public static final class SampiyonVarMi {
		public static volatile java.util.function.BooleanSupplier kaynak = () -> false;

		static boolean istemcide() {
			return kaynak.getAsBoolean();
		}
	}

	/** Otomatik saldırı hedefi olabilir mi? (düşman ya da düşman yapısı) */
	public static boolean hedefOlabilir(ServerPlayer p, LivingEntity e) {
		return hedefOlabilir(p, e, false);
	}

	/** Otomatik saldırı hedefi olabilir mi? {@code yalnizSampiyon} açıkken yalnızca şampiyonlar (oyuncu, bot, kukla). */
	public static boolean hedefOlabilir(ServerPlayer p, LivingEntity e, boolean yalnizSampiyon) {
		if (e == null || !e.isAlive() || e == p || com.kuzencraft.sampiyonlar.mac.Izleyiciler.karisamaz(p, e)) return false;
		// Kalıntı (hortlak): yalnız sahibi hedef alır; "yalnız şampiyon" kipinde de (ölen şampiyonun kalıntısı)
		if (e instanceof com.kuzencraft.sampiyonlar.champion.Kalinti k) return k.sahibi(p);
		if (yalnizSampiyon && !com.kuzencraft.sampiyonlar.champion.Katilim.sampiyonMu(e)) return false;
		// Totem: görünmez (gizli) ya da sisteki totem hedef alınamaz
		if (e instanceof com.kuzencraft.sampiyonlar.mac.Totem t && !com.kuzencraft.sampiyonlar.mac.Totemler.hedeflenebilir(p, t)) return false;
		if (e instanceof com.kuzencraft.sampiyonlar.champion.GizliTuzak gt && !gt.hedeflenebilir(p)) return false; // görünmez tuzak (mantar)
		if (e instanceof Yapi y) return e.getTeam() != null && !p.isAlliedTo(e) && !y.korunuyor();
		if (EsyaPasifleri.durgunMu(e)) return false; // Kum Saati: hedef alınamaz
		// Sis / çalı / görünmezlik: takımın görmediği birim hedef alınamaz. Kimlikle saldırı isteyen (değiştirilmiş) istemci
		// gizli hedefi vuramaz; dene() buradan önce geri bildirim yollamadığı için cevap da dönmez (varlığı ele vermez).
		if (!com.kuzencraft.sampiyonlar.champion.Hedefleme.gorunur(p, e)) return false;
		// Görünmez birim (maç dışında sis yokken de; kule gerçek görüşü açar): Gorunmezlik.gizliMi
		if (com.kuzencraft.sampiyonlar.champion.Gorunmezlik.gizliMi(p, e)) return false;
		return KitleKontrol.dusmanMi(p, e);
	}

	/**
	 * Saldırmayı dener. @param hedef null ise nişangahtaki hedef aranır
	 * <p>Şampiyon kancaları ({@code saldiriyaIzin}, {@code saldiriIsabet}...) burada çalışır: hata saldırıyı düşürür,
	 * oyuncunun yetenek durumunu sıfırlar, paket işleyicisine / vanilya vuruş olayına taşmaz.
	 */
	public static void dene(ServerPlayer p, LivingEntity hedef) {
		dene(p, hedef, false);
	}

	public static void dene(ServerPlayer p, LivingEntity hedef, boolean yalnizSampiyon) {
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.izleyiciMi(p)) return; // maçın izleyicisi (hakem dahil) saldıramaz
		com.kuzencraft.sampiyonlar.champion.Baglam.calistir(p, "normal vuruş", () -> deneIc(p, hedef, yalnizSampiyon));
	}

	private static void deneIc(ServerPlayer p, LivingEntity hedef, boolean yalnizSampiyon) {
		PlayerState s = AbilityManager.durum(p);
		if (s == null || s.statlar == null || !p.isAlive() || p.isSpectator()) return;
		if (KitleKontrol.sersemMi(p) || KitleKontrol.havadaMi(p) || KitleKontrol.buyuluMu(p) || KitleKontrol.korkuMu(p)
				|| com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.isinlaniyor(p)
				|| KitleKontrol.silahsizMi(p)) return;
		Statlar st = s.statlar;
		long simdi = p.level().getGameTime();
		double menzil = temelMenzil(st);
		if (hedef == null) {
			if (simdi < st.sonrakiSaldiri) return;
			hedef = nisandaki(p, menzil + s.sampiyon.azamiEkSaldiriMenzili(p, s) + 1.5, yalnizSampiyon);
		}
		if (hedef == null) return;
		if (hedef instanceof com.kuzencraft.sampiyonlar.champion.Kalinti k) { // kalıntı: vuruş hasar vermez, sahibinin geri çağrısı çalışır
			if (!hedefOlabilir(p, hedef, false)) return;
			if (p.getEyePosition().distanceTo(enYakin(hedef, p.getEyePosition())) > menzil + MENZIL_PAYI) {
				geriBildirim(p, hedef, VurusPayload.MENZIL_DISI);
				return;
			}
			k.vuruldu(p);
			return;
		}
		if (yalnizSampiyon && !com.kuzencraft.sampiyonlar.champion.Katilim.sampiyonMu(hedef)) return;
		// Vuruş hissi: korunan rakip yapıya ya da menzil dışındaki hedefe tık boşa gitmesin, vurana söylensin
		if (hedef instanceof Yapi y && hedef.isAlive() && hedef.getTeam() != null && !p.isAlliedTo(hedef) && y.korunuyor()) {
			geriBildirim(p, hedef, VurusPayload.KORUNUYOR);
			return;
		}
		if (!hedefOlabilir(p, hedef, yalnizSampiyon)) return;
		// LoL menzili kenardan kenara: hedefin yarı genişliği + küçük pay; şampiyona özel hedef menzili (tuzaklı hedef)
		double mesafe = p.getEyePosition().distanceTo(enYakin(hedef, p.getEyePosition()));
		if (mesafe > menzil + s.sampiyon.ekSaldiriMenzili(p, s, hedef) + MENZIL_PAYI) {
			geriBildirim(p, hedef, VurusPayload.MENZIL_DISI);
			return;
		}
		if (simdi < st.sonrakiSaldiri) return;
		com.kuzencraft.sampiyonlar.champion.Cephane cephane = s.sampiyon.cephane(s); // Parti 17: şarjör boş / doluyor
		if (cephane != null && !cephane.atabilir(simdi)) return;
		if (!s.sampiyon.saldiriyaIzin(p, s, hedef)) return;
		if (cephane != null) cephane.harca(simdi);

		st.sonrakiSaldiri = simdi + Math.max(4, Math.round(20 / st.saldiriHizi()));
		com.kuzencraft.sampiyonlar.mac.GeriCagir.iptal(p, "saldırı");
		p.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		// 3B model: düz vuruş klibi saldırı aralığına sığar (saldırı hızı arttıkça hızlanır)
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(p, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.DUZ_VURUS,
				(int) (st.sonrakiSaldiri - simdi));
		com.kuzencraft.sampiyonlar.mac.Sis.saldirdi(p); // çalıdan/sisten saldıran 2 sn görünür
		// Körlük (Zehirli İzci'nin Kör Eden Dart'ı): vuruş ıskalar; hasar ve isabet etkisi yok, zamanlayıcı yine işler
		if (!(hedef instanceof Yapi) && com.kuzencraft.sampiyonlar.champion.Korluk.korMu(p)) {
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.8F, 1.0F);
			return;
		}
		// Kritik (eşyalardan şans; SG kısmı ×2 (V26.01), Yıldız Kılıcı +%30) ve Işık Kalkanı Vuruşu; yapılara kritik yok
		double carpan = hedef instanceof Yapi ? 1 : EsyaPasifleri.saldiriCarpani(p, st, hedef);
		boolean kritik = carpan > 1.0001;
		// Eşyalardan isabet hasarı (Kavisli Yay); yapılara işlemez. Şampiyon çarpanı (roket ×1.1) SG kısmına
		double hasar = st.ad() * carpan * s.sampiyon.saldiriCarpani(p, s, hedef) + (hedef instanceof Yapi ? 0 : st.bonus("isabet"));
		// Yapılara: %100 SG + %60 YG; bonus SG %60 YG'den azsa büyü hasarı (LoL uyarlanır hasar)
		Hasar.Tur tur = Hasar.Tur.FIZIKSEL;
		if (hedef instanceof Yapi) {
			double apKismi = st.ap() * LolVeri.yapilar().get("yapiApOrani").getAsDouble();
			hasar += apKismi;
			if (st.bonusAd() < apKismi) tur = Hasar.Tur.BUYU;
		}
		// LoL 26.01: yakın dövüş şampiyonları kulelere %20 fazla vurur
		boolean yakin = !s.sampiyon.uzakSaldiri(p, s, hedef); // Parti 14: Ak Melek 6. seviyede uzak saldırıya geçer
		if (yakin && hedef instanceof Yapi y && y.kuleMi()) {
			hasar *= 1 + LolVeri.yapilar().get("yakinSampiyonEk").getAsDouble();
		}
		ServerLevel level = p.level();
		if (yakin) {
			if (com.kuzencraft.sampiyonlar.champion.VurusEngeli.engellendi(p, hedef)) return; // Ruh Sığınağı: vuruş boşa
			vurusOncesiCan = hedef.getHealth();
			Hasar.ver(p, hedef, hasar, tur, true);
			com.kuzencraft.sampiyonlar.mac.Orman.isabet(p, hedef);
			EsyaPasifleri.isabetEtkileri(p, hedef, true);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 0.8F, 1.0F);
			geriBildirim(p, hedef, kritik ? VurusPayload.KRITIK : VurusPayload.ISABET);
			s.sampiyon.saldiriIsabet(p, s, hedef, hasar, kritik);
			oduncIsabet(p, hedef, hasar, kritik);
		} else if (s.sampiyon.ozelUzakSaldiri(p, s, hedef, hasar, kritik)) {
			// Şampiyon kendi mermilerini attı (Saçma Haydut); hasar ve isabet etkileri onda (saldiriIsabeti)
		} else {
			Vec3 bas = p.getEyePosition().add(0, -0.3, 0).add(p.getLookAngle().scale(0.5));
			Vec3 son = hedef.getBoundingBox().getCenter();
			double uzaklik = bas.distanceTo(son);
			GorselEfekt.mermi(level, s.sampiyon.saldiriGorseli(p, s), bas, son.subtract(bas), MERMI_HIZI, uzaklik + 2,
					s.sampiyon.saldiriGorselBoyutu(p, s), hedef);
			UCANLAR.add(new Ucan(p, hedef, simdi + Math.max(1, (long) Math.ceil(uzaklik / MERMI_HIZI)), hasar, kritik, tur, bas, simdi));
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.5F, 1.6F);
		}
	}

	/**
	 * Bir yeteneğin isabet etkilerini azaltılmış etkinlikle uygular (Kılıç Ustası Alfa Saldırısı %75): eşya isabet hasarları
	 * (Kavisli Yay dahil), kırmızı güçlendirme ve {@code ekEtkiler} (şampiyonun kendi isabet etkileri, ör. Wuju Tarzı)
	 * içindeki ek hasarlar {@code etkinlik} ile çarpılır. Normal vuruş sayılmaz: Büyü Kılıcı harcanmaz, saldırıya bağlı
	 * yükler (Öfke) ve {@link com.kuzencraft.sampiyonlar.champion.Champion#saldiriIsabet} tetiklenmez.
	 */
	public static void yetenekIsabeti(ServerPlayer p, LivingEntity hedef, double etkinlik, Runnable ekEtkiler) {
		if (!hedef.isAlive() || hedef instanceof Yapi) return;
		PlayerState s = AbilityManager.durum(p);
		Hasar.isabetEtkinligiyle(etkinlik, () -> {
			if (s != null && s.statlar != null && s.statlar.bonus("isabet") > 0) {
				Hasar.procHasar(p, hedef, s.statlar.bonus("isabet"), Hasar.Tur.FIZIKSEL);
			}
			if (hedef.isAlive()) com.kuzencraft.sampiyonlar.mac.Orman.isabet(p, hedef);
			if (hedef.isAlive()) EsyaPasifleri.isabetEtkileri(p, hedef, false, false);
			if (hedef.isAlive() && ekEtkiler != null) ekEtkiler.run();
		});
	}

	/**
	 * Ek normal vuruş (Kılıç Ustası'nın Çifte Vuruş'u): {@code adCarpani} × SG, kritik vurabilir, isabet etkilerini uygular.
	 * Saldırı zamanlayıcısını değiştirmez ve {@link com.kuzencraft.sampiyonlar.champion.Champion#saldiriIsabet}'i tekrar çağırmaz.
	 * @return kritik oldu mu
	 */
	public static boolean ekVurus(ServerPlayer p, LivingEntity hedef, double adCarpani) {
		PlayerState s = AbilityManager.durum(p);
		if (s == null || s.statlar == null || !hedefOlabilir(p, hedef)) return false;
		double carpan = hedef instanceof Yapi ? 1 : EsyaPasifleri.saldiriCarpani(p, s.statlar, hedef);
		double hasar = s.statlar.ad() * adCarpani * carpan + (hedef instanceof Yapi ? 0 : s.statlar.bonus("isabet"));
		Hasar.ver(p, hedef, hasar, Hasar.Tur.FIZIKSEL, true);
		com.kuzencraft.sampiyonlar.mac.Orman.isabet(p, hedef);
		EsyaPasifleri.isabetEtkileri(p, hedef, true);
		return carpan > 1.0001;
	}

	/**
	 * Vuruş hissi: sonucu yalnız vuran oyuncuya bildirir (istemcide nişangah işareti, kıvılcım, çarpma sesi; bkz.
	 * {@code client/VurusHissi}). Basılı tutunca istemci 3 tick'te bir istek yollar: boşa giden tık bildirimleri seyreltilir.
	 */
	private static void geriBildirim(ServerPlayer p, LivingEntity hedef, int sonuc) {
		if (!ServerPlayNetworking.canSend(p, VurusPayload.TYPE)) return;
		if (sonuc == VurusPayload.MENZIL_DISI || sonuc == VurusPayload.KORUNUYOR) {
			long simdi = p.level().getGameTime();
			Long son = SON_BOS.get(p.getUUID());
			if (son != null && simdi - son < BOS_ARALIK && simdi >= son) return;
			SON_BOS.put(p.getUUID(), simdi);
		}
		ServerPlayNetworking.send(p, new VurusPayload(hedef.getId(), sonuc));
	}

	private static Vec3 enYakin(LivingEntity e, Vec3 p) {
		var k = e.getBoundingBox();
		return new Vec3(Math.max(k.minX, Math.min(p.x, k.maxX)), Math.max(k.minY, Math.min(p.y, k.maxY)),
				Math.max(k.minZ, Math.min(p.z, k.maxZ)));
	}

	/** Nişangah doğrultusundaki en yakın uygun hedef (yapılar dahil). */
	private static LivingEntity nisandaki(ServerPlayer p, double menzil, boolean yalnizSampiyon) {
		Vec3 goz = p.getEyePosition(), bakis = p.getLookAngle();
		LivingEntity en = null;
		double enIyi = Double.MAX_VALUE;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(menzil), x -> hedefOlabilir(p, x, yalnizSampiyon))) {
			Vec3 m = e.getBoundingBox().getCenter();
			Vec3 fark = m.subtract(goz);
			double ileri = fark.dot(bakis);
			if (ileri <= 0 || ileri > menzil + e.getBbWidth()) continue;
			double sapma = fark.subtract(bakis.scale(ileri)).length();
			if (sapma > Math.max(0.9, e.getBbWidth() * 0.8)) continue;
			if (ileri < enIyi) {
				enIyi = ileri;
				en = e;
			}
		}
		return en;
	}

	private static void tick() {
		Iterator<Ucan> it = UCANLAR.iterator();
		List<Ucan> vuran = new ArrayList<>();
		while (it.hasNext()) {
			Ucan u = it.next();
			if (u.kaynak.isRemoved() || !u.hedef.isAlive()) {
				it.remove();
				continue;
			}
			// Rüzgar duvarı gibi engeller menzilli normal vuruşu yok eder
			long simdi = u.kaynak.level().getGameTime();
			double sure = Math.max(1, u.varis - u.cikis);
			Vec3 hedefNokta = u.hedef.getBoundingBox().getCenter();
			Vec3 onceki = u.bas.lerp(hedefNokta, Math.min(1, Math.max(0, (simdi - 1 - u.cikis) / sure)));
			Vec3 yeni = u.bas.lerp(hedefNokta, Math.min(1, Math.max(0, (simdi - u.cikis) / sure)));
			if (com.kuzencraft.sampiyonlar.champion.Mermi.engellendi(u.kaynak.level(), onceki, yeni, u.kaynak)) {
				it.remove();
				continue;
			}
			if (simdi >= u.varis) {
				vuran.add(u);
				it.remove();
			}
		}
		// Korumasız END_SERVER_TICK: bir vuruşun isabet kodundaki (şampiyon kancası, eşya/rün etkisi) hata ötekileri ve
		// sunucuyu durdurmasın; vuranın yetenek durumu sıfırlanır (Baglam)
		for (Ucan u : vuran) com.kuzencraft.sampiyonlar.champion.Baglam.calistir(u.kaynak, "normal vuruş isabeti", () -> isabet(u));
	}

	/**
	 * Şampiyonun kendi attığı normal vuruş mermisi ({@link com.kuzencraft.sampiyonlar.champion.Champion#ozelUzakSaldiri}) hedefe
	 * değdi. @param etkiler true: vuruşun asıl isabeti (orman, eşya isabet etkileri, vuruş hissi ve şampiyonun
	 * {@code saldiriIsabet}'i bir kez); false: aynı vuruşun ek parçası (yalnız hasar; ör. aynı hedefe değen sonraki saçmalar)
	 */
	public static void saldiriIsabeti(ServerPlayer p, LivingEntity hedef, double hasar, Hasar.Tur tur, boolean kritik, boolean etkiler) {
		if (!hedef.isAlive() || com.kuzencraft.sampiyonlar.champion.VurusEngeli.engellendi(p, hedef)) return;
		if (etkiler) vurusOncesiCan = hedef.getHealth();
		Hasar.ver(p, hedef, hasar, tur, true);
		if (!etkiler) return;
		com.kuzencraft.sampiyonlar.mac.Orman.isabet(p, hedef);
		EsyaPasifleri.isabetEtkileri(p, hedef, true);
		geriBildirim(p, hedef, kritik ? VurusPayload.KRITIK : VurusPayload.ISABET);
		PlayerState s = AbilityManager.durum(p);
		if (s != null) s.sampiyon.saldiriIsabet(p, s, hedef, hasar, kritik);
		oduncIsabet(p, hedef, hasar, kritik);
	}

	/**
	 * Son normal vuruşun hasarı işlenmeden hemen önce hedefin canı (Minecraft canı). "Hedefin mevcut canının yüzdesi"
	 * türünden isabet etkileri {@code saldiriIsabet} kancasında bunu okur: LoL'de bu etkiler vuruşun kendi hasarı
	 * düşülmeden önceki canla hesaplanır (Viego'nun kılıç pasifi). Yalnız kanca sırasında anlamlıdır.
	 */
	public static float vurusOncesiCan;

	/** Ödünç kit ({@code champion/KitOdunc}) sürerken normal vuruş isabeti asıl şampiyona da bildirilir (Viego'nun kılıç pasifi). */
	private static void oduncIsabet(ServerPlayer p, LivingEntity hedef, double hasar, boolean kritik) {
		com.kuzencraft.sampiyonlar.champion.KitOdunc.asilaDa(p, a -> a.sampiyon.saldiriIsabet(p, a, hedef, hasar, kritik));
	}

	private static void isabet(Ucan u) {
		if (com.kuzencraft.sampiyonlar.champion.VurusEngeli.engellendi(u.kaynak, u.hedef)) return; // Ruh Sığınağı
		vurusOncesiCan = u.hedef.getHealth();
		Hasar.ver(u.kaynak, u.hedef, u.hasar, u.tur, true);
		com.kuzencraft.sampiyonlar.mac.Orman.isabet(u.kaynak, u.hedef);
		EsyaPasifleri.isabetEtkileri(u.kaynak, u.hedef, true);
		geriBildirim(u.kaynak, u.hedef, u.kritik ? VurusPayload.KRITIK : VurusPayload.ISABET);
		PlayerState s = AbilityManager.durum(u.kaynak);
		if (s != null) s.sampiyon.saldiriIsabet(u.kaynak, s, u.hedef, u.hasar, u.kritik);
		oduncIsabet(u.kaynak, u.hedef, u.hasar, u.kritik);
	}

	/** Maç başı/sonu temizliği ({@link com.kuzencraft.sampiyonlar.champion.MacTemizligi}): uçan normal vuruşlar isabet etmez. */
	public static void hepsiniTemizle() {
		UCANLAR.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("OtomatikSaldiri", b -> hepsiniTemizle(), b -> hepsiniTemizle(), b -> { hepsiniTemizle(); SON_BOS.clear(); }); } // sıfırlama defteri
}
