package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

/**
 * Çukur Gözcüsü (LoL Rift Herald, V26.01): 15:00'te Baron çukurunda, tek sefer; 19:45'te (savaştaysa 19:55) kaybolur.
 * Savaş başında ilk vurana atılır, %65.75 / %32.75 canda pençe savurur, sırtındaki göze arkadan vurulunca büyük gerçek
 * hasar alır. Öldürülünce çukur girişinde 20 sn Gözcü Gözü durur; öldüren takımdan biri üstünden geçip alır.
 * <p><b>Gözcü Gözü</b> (LoL Eye of the Herald): alınınca totem yuvasına geçer (" tuşu; gizli totem geçici olarak kalkar).
 * Tuşa basınca 1 sn döküm, sonra göz oyuncunun baktığı yönde 350 birim önde 5 sn ezilir ve orada {@link GozcuParali}
 * doğar. 240 sn içinde kullanılmazsa kendiliğinden kullanılır (sahibi ölüyse üssünde). Değerler {@code epik.gozcu.gozEsyasi}.
 */
public final class Gozcu {
	private static EpikCanavar gozcu;
	private static GozcuParali parali;
	private static int dogacak = -1;
	private static boolean bitti;
	private static Vec3 yer, yon = new Vec3(0, 0, 1);
	/** Göz: yerdeki konumu, bitişi, alabilecek takım; sahibi */
	private static Vec3 gozYeri;
	private static int gozBitis;
	private static String gozTakim;
	private static UUID gozSahibi;
	/** Gözcü Gözü eşyası (totem yuvasında): bitiş anı, uyarı verildi mi, döküm bitişi, yuvadan kalkan totem */
	public static final String GOZ = "gozcu_gozu";
	private static int esyaBitis, dokumBitis = -1;
	private static boolean uyarildi;
	private static String oncekiTotem;
	private static int oncekiSarj;
	/** Ezilen göz: yer, bitiş, takım, çağıran */
	private static Vec3 ezilmeYeri;
	private static int ezilmeBitis = -1;
	private static String ezilmeTakim;
	private static UUID ezilmeSahibi;
	private static int gozOlusma;

	/** Gözcünün savaş durumu */
	private static int hamleDurumu; // 0 bekliyor, 1 hazırlanıyor, 2 yapıldı
	private static UUID ilkVuran;
	private static int pence; // geçilen eşik sayısı
	private static int gozKapali;
	private static final Map<String, Integer> DURUM = new HashMap<>();

	private Gozcu() {}

	private static JsonObject veri() {
		return LolVeri.epik().getAsJsonObject("gozcu");
	}

	public static EpikCanavar gozcu() {
		return gozcu;
	}

	public static GozcuParali parali() {
		return parali;
	}

	public static int dogacak() {
		return dogacak;
	}

	public static Vec3 gozYeri() {
		return gozBitis > Mac.oyunSuresi() && Mac.oyunSuresi() >= gozOlusma ? gozYeri : null;
	}

	public static UUID gozSahibi() {
		return gozSahibi;
	}

	public static boolean gozAcik() {
		return gozcu != null && gozcu.isAlive() && Mac.oyunSuresi() >= gozKapali
				&& gozcu.getHealth() > gozcu.getMaxHealth() * veri().getAsJsonObject("goz").get("esik").getAsDouble();
	}

	static void kur(MinecraftServer server) {
		sifirla(server);
		VadiNoktalari n = VadiNoktalari.get(server);
		yer = n.gozcuCukuru() == null ? null : n.gozcuCukuru().konum();
		if (yer != null) {
			dogacak = (int) Math.round(veri().get("ilk").getAsDouble() * 20);
			yon = EjderBolgesi.yatay(EjderBolgesi.orta(n).subtract(yer));
		}
	}

	static void sifirla(MinecraftServer server) {
		if (gozcu != null) gozcu.discard();
		if (parali != null) parali.discard();
		gozcu = null;
		parali = null;
		dogacak = -1;
		bitti = false;
		gozYeri = null;
		gozBitis = 0;
		gozTakim = null;
		gozSahibi = null;
		esyaBitis = 0;
		dokumBitis = -1;
		uyarildi = false;
		oncekiTotem = null;
		oncekiSarj = 0;
		ezilmeYeri = null;
		ezilmeBitis = -1;
		ezilmeTakim = null;
		ezilmeSahibi = null;
		gozOlusma = 0;
		hamleDurumu = 0;
		ilkVuran = null;
		pence = 0;
		gozKapali = 0;
		DURUM.clear();
	}

	// --- Tick ------------------------------------------------------------------------------------------------

	static void tick(MinecraftServer server, int simdi) {
		JsonObject v = veri();
		if (dogacak >= 0 && simdi >= dogacak && yer != null) {
			dogacak = -1;
			dogur(server);
		}
		if (gozcu != null && !bitti && gozcu.isAlive()) {
			if (simdi >= v.get("savastaKaybolma").getAsDouble() * 20 || !gozcu.savasta() && simdi >= v.get("kaybolma").getAsDouble() * 20) {
				gozcu.discard();
				gozcu = null;
				bitti = true;
				duyur(server, Component.translatable("sampiyonlar.gozcu.cekildi").withStyle(ChatFormatting.DARK_PURPLE));
			}
		}
		gozTick(server, simdi);
		if (parali != null && !parali.isAlive()) parali = null;
	}

	private static void dogur(MinecraftServer server) {
		ServerLevel level = VadiNoktalari.seviye(server);
		EpikCanavar c = Sampiyonlar.EPIK_GOZCU.create(level, EntitySpawnReason.EVENT);
		if (c == null) return;
		c.snapTo(yer.x, yer.y, yer.z, (float) Math.toDegrees(Math.atan2(-yon.x, yon.z)), 0);
		c.yon = yon;
		c.kur("gozcu", yer, Math.max(veri().get("enAzSeviye").getAsInt(), Orman.ortalamaSeviye(server)));
		level.addFreshEntity(c);
		gozcu = c;
		hamleDurumu = 0;
		pence = 0;
		duyur(server, Component.translatable("sampiyonlar.gozcu.belirdi")
				.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
	}

	/** Testler için: hemen doğur. */
	public static void dogurTest(MinecraftServer server) {
		VadiNoktalari n = VadiNoktalari.get(server);
		yer = n.gozcuCukuru() == null ? null : n.gozcuCukuru().konum();
		if (yer != null) {
			yon = EjderBolgesi.yatay(EjderBolgesi.orta(n).subtract(yer));
			dogur(server);
		}
	}

	/** Gözcünün kendi tick'i: savaş başı hamlesi, pençe eşikleri, savaştan çıkınca sıfırlanma. */
	static void tick(EpikCanavar g, ServerLevel level) {
		int simdi = Mac.oyunSuresi();
		JsonObject v = veri();
		if (!g.savasta()) {
			hamleDurumu = 0;
			ilkVuran = null;
			return;
		}
		// Göz parıltısı
		if (gozAcik() && g.tickCount % 10 == 0) {
			Vec3 arka = g.position().subtract(bakis(g).scale(g.getBbWidth() * 0.55)).add(0, g.getBbHeight() * 0.75, 0);
			level.sendParticles(ParticleTypes.END_ROD, arka.x, arka.y, arka.z, 2, 0.05, 0.05, 0.05, 0);
		}
		// Savaş başında: hazırlanıp ilk vurana atılır
		if (hamleDurumu == 0 && ilkVuran != null) {
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(ilkVuran);
			if (p != null) {
				JsonObject h = v.getAsJsonObject("hamle");
				int hazirlik = (int) Math.round(h.get("hazirlik").getAsDouble() * 20);
				hamleDurumu = 1;
				g.mesgulBitis = simdi + hazirlik;
				Vec3 hedef = p.position();
				EpikIsler.sonra(hazirlik, () -> hamle(g, level, hedef));
			}
		}
		// Pençe: %65.75 ve %32.75 canda
		var esik = v.getAsJsonObject("pence").getAsJsonArray("esikler");
		if (pence < esik.size() && g.getHealth() <= g.getMaxHealth() * esik.get(pence).getAsDouble()) {
			pence++;
			JsonObject pc = v.getAsJsonObject("pence");
			int hazirlik = (int) Math.round(pc.get("hazirlik").getAsDouble() * 20);
			g.mesgulBitis = simdi + hazirlik;
			EpikIsler.sonra(hazirlik, () -> penceVur(g, level));
		}
	}

	private static Vec3 bakis(EpikCanavar g) {
		return EjderBolgesi.yatay(g.getViewVector(1.0F));
	}

	/** Atılış: hedef noktaya doğru en çok 700 birim; yoldaki şampiyonlara %200 SG, kenara itme. */
	static void hamle(EpikCanavar g, ServerLevel level, Vec3 hedef) {
		if (!g.isAlive()) return;
		hamleDurumu = 2;
		JsonObject h = veri().getAsJsonObject("hamle");
		Vec3 d = EjderBolgesi.yatay(hedef.subtract(g.position()));
		double mesafe = Math.min(LolVeri.blok(h.get("mesafe").getAsDouble()), Math.sqrt(sq(hedef.x - g.getX()) + sq(hedef.z - g.getZ())));
		Vec3 bas = g.position();
		double gen = LolVeri.blok(h.get("genislik").getAsDouble()) / 2;
		for (LivingEntity p : BaronKiti.birimler(level, bas.add(d.scale(mesafe / 2)), mesafe / 2 + gen)) {
			if (BaronKiti.cizgiUzaklik(p.position(), bas, d, mesafe) > gen + p.getBbWidth() / 2) continue;
			Hasar.birimden(g, p, g.sg() * h.get("sg").getAsDouble() * g.zayifCarpani(p), Hasar.Tur.FIZIKSEL);
			Vec3 yan = new Vec3(-d.z, 0, d.x);
			double taraf = Math.signum((p.getX() - bas.x) * yan.x + (p.getZ() - bas.z) * yan.z);
			Hareket.it(p, p.position().subtract(yan.scale(taraf == 0 ? 1 : taraf)), 0.5);
		}
		for (int i = 0; i <= 12; i++) {
			Vec3 n = bas.add(d.scale(mesafe * i / 12));
			level.sendParticles(ParticleTypes.CLOUD, n.x, n.y + 0.4, n.z, 3, 0.3, 0.2, 0.3, 0.02);
		}
		g.teleportTo(bas.x + d.x * mesafe, g.getY(), bas.z + d.z * mesafe);
		level.playSound(null, g.getX(), g.getY(), g.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.0F, 1.0F);
	}

	/** Pençe: öndeki koniye %125 SG. */
	static void penceVur(EpikCanavar g, ServerLevel level) {
		if (!g.isAlive()) return;
		JsonObject pc = veri().getAsJsonObject("pence");
		Vec3 yon = g.hedef() != null ? EjderBolgesi.yatay(g.hedef().position().subtract(g.position())) : bakis(g);
		double r = LolVeri.blok(pc.get("menzil").getAsDouble()), yari = Math.toRadians(pc.get("aci").getAsDouble()) / 2;
		for (int i = -6; i <= 6; i++) {
			double t = yari * i / 6;
			Vec3 dd = new Vec3(yon.x * Math.cos(t) - yon.z * Math.sin(t), 0, yon.x * Math.sin(t) + yon.z * Math.cos(t));
			Vec3 n = g.position().add(dd.scale(r));
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, n.x, n.y + 0.8, n.z, 1, 0, 0, 0, 0);
		}
		for (LivingEntity p : BaronKiti.birimler(level, g.position(), r + g.getBbWidth() / 2)) {
			Vec3 d = EjderBolgesi.yatay(p.position().subtract(g.position()));
			if (Math.acos(Math.max(-1, Math.min(1, d.dot(yon)))) > yari) continue;
			Hasar.birimden(g, p, g.sg() * pc.get("sg").getAsDouble() * g.zayifCarpani(p), Hasar.Tur.FIZIKSEL);
		}
	}

	/** Şampiyon Gözcüye vurdu: ilk vuran kaydı; normal vuruşsa göz. */
	static void vuruldu(EpikCanavar g, ServerPlayer p, boolean otomatik) {
		if (ilkVuran == null) ilkVuran = p.getUUID();
		if (!otomatik || !gozAcik()) return;
		Vec3 d = p.position().subtract(g.position());
		Vec3 b = bakis(g);
		if (d.x * b.x + d.z * b.z >= 0) return; // önden
		JsonObject goz = veri().getAsJsonObject("goz");
		gozKapali = Mac.oyunSuresi() + (int) Math.round(goz.get("kapali").getAsDouble() * 20);
		double ek = g.getMaxHealth() * goz.get("hasar").getAsDouble();
		g.ozel(() -> Hasar.procHasar(p, g, ek, Hasar.Tur.GERCEK));
		((ServerLevel) g.level()).sendParticles(ParticleTypes.CRIT, g.getX(), g.getY() + g.getBbHeight() * 0.8, g.getZ(), 20, 0.4, 0.3, 0.4, 0.3);
		g.level().playSound(null, g.getX(), g.getY(), g.getZ(), SoundEvents.ENDER_EYE_DEATH, SoundSource.HOSTILE, 1.0F, 0.6F);
	}

	/** Gözcü öldü: ödüller ve Gözcü Gözü. */
	static void oldu(EpikCanavar g, DamageSource kaynak) {
		gozcu = null;
		bitti = true;
		if (Mac.asama() != Mac.Asama.OYUN || !(kaynak.getEntity() instanceof ServerPlayer p) || !Mac.katilimciMi(p)) return;
		MinecraftServer server = ((ServerLevel) g.level()).getServer();
		JsonObject v = veri();
		String takim = Takimlar.takimi(p);
		Dukkan.altinVer(p, v.get("altin").getAsInt());
		Mac.canavarCs(p, v);
		double r = LolVeri.blok(LolVeri.epik().getAsJsonObject("larva").get("tpMenzil").getAsDouble());
		for (ServerPlayer d : Mac.yasayanDostlar(server, takim)) {
			if (d.distanceTo(g) > r && d != p) continue;
			PlayerState ps = AbilityManager.durum(d);
			if (ps != null && ps.statlar != null) StatMotoru.tpVer(d, ps.statlar, v.get("tp").getAsInt());
		}
		// Göz çukurun ortasında (kullanıcı, 15 Kasım 2026): eskiden çukur girişine (500 birim öne) düşüyordu, hazır haritada
		// orası çukurun duvarıydı
		gozYeri = yer == null ? g.position() : yer;
		JsonObject e = v.getAsJsonObject("gozEsyasi");
		gozOlusma = Mac.oyunSuresi() + (int) Math.round(e.get("olusma").getAsDouble() * 20);
		gozBitis = gozOlusma + (int) Math.round(e.get("sure").getAsDouble() * 20);
		gozTakim = takim;
		Takimlar.duyurGoreli(server, takim, dost -> Component.translatable(dost ? "sampiyonlar.gozcu.kesti.dost" : "sampiyonlar.gozcu.kesti.rakip")
				.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		HedefOdulu.odulVer(server, takim, "gozcu");
	}

	private static JsonObject esya() {
		return veri().getAsJsonObject("gozEsyasi");
	}

	private static int tick(String ad) {
		return (int) Math.round(esya().get(ad).getAsDouble() * 20);
	}

	private static void gozTick(MinecraftServer server, int simdi) {
		ServerLevel level = VadiNoktalari.seviye(server);
		JsonObject e = esya();
		// Yerdeki göz (öldükten 1.66 sn sonra oluşur, 20 sn durur)
		if (gozYeri != null && gozBitis > simdi && simdi >= gozOlusma && gozSahibi == null) {
			if (simdi % 4 == 0) {
				level.sendParticles(new DustParticleOptions(0xC080FF, 1.6F), gozYeri.x, gozYeri.y + 1, gozYeri.z, 4, 0.2, 0.2, 0.2, 0);
				level.sendParticles(ParticleTypes.END_ROD, gozYeri.x, gozYeri.y + 1, gozYeri.z, 1, 0.1, 0.1, 0.1, 0);
			}
			double r = LolVeri.blok(e.get("toplama").getAsDouble()) + 0.6;
			for (ServerPlayer p : Mac.katilimcilar(server)) {
				if (Mac.oluMu(p) || !gozTakim.equals(Takimlar.takimi(p)) || p.position().distanceTo(gozYeri) > r) continue;
				gozYeri = null;
				gozVer(p);
				p.sendSystemMessage(Component.translatable("sampiyonlar.gozcu.goz_aldin", (int) e.get("esyaSure").getAsDouble()).withStyle(ChatFormatting.LIGHT_PURPLE));
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_EYE_LAUNCH, SoundSource.PLAYERS, 1.0F, 1.0F);
				break;
			}
		}
		// Ezilen göz: 5 sn sonra paralı Gözcü doğar
		if (ezilmeYeri != null) {
			if (simdi % 3 == 0) {
				level.sendParticles(new DustParticleOptions(0xC080FF, 2.0F), ezilmeYeri.x, ezilmeYeri.y + 0.8, ezilmeYeri.z, 6, 0.35, 0.4, 0.35, 0);
				level.sendParticles(ParticleTypes.PORTAL, ezilmeYeri.x, ezilmeYeri.y + 0.5, ezilmeYeri.z, 8, 0.4, 0.4, 0.4, 0.3);
			}
			if (simdi >= ezilmeBitis) {
				Vec3 y = ezilmeYeri;
				ezilmeYeri = null;
				ezilmeBitis = -1;
				dogurParali(server, ezilmeTakim, ezilmeSahibi, y);
			}
		}
		// Eşyadaki göz
		if (gozSahibi == null) return;
		ServerPlayer p = server.getPlayerList().getPlayer(gozSahibi);
		if (p == null || !Mac.katilimciMi(p)) {
			// Oyundan çıktı: göz kaybolmaz, süre dolunca takımının üssünde kendiliğinden çağrılır
			if (simdi >= esyaBitis) kendiliginden(server, null);
			return;
		}
		if (simdi % 10 == 0 && !Mac.oluMu(p)) level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 2.3, p.getZ(), 1, 0, 0, 0, 0);
		// Döküm (1 sn): bitince baktığı yönde ezilir; ölürse ya da kontrol altına girerse iptal
		if (dokumBitis >= 0) {
			if (Mac.oluMu(p) || KitleKontrol.sersemMi(p) || KitleKontrol.bastirildiMi(p)) {
				dokumBitis = -1;
			} else if (simdi >= dokumBitis) {
				dokumBitis = -1;
				ez(p, onundeki(p));
				return;
			}
		}
		if (!uyarildi && simdi >= esyaBitis - tick("uyari")) {
			uyarildi = true;
			p.sendSystemMessage(Component.translatable("sampiyonlar.gozcu.kendiliginden", (int) e.get("uyari").getAsDouble()).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_EYE_DEATH, SoundSource.PLAYERS, 1.0F, 1.6F);
		}
		if (simdi >= esyaBitis) kendiliginden(server, p);
	}

	/** Süre doldu: göz kendiliğinden kullanılır (savaş beklemesi yok); sahibi ölü ya da yoksa takımının üssünde. */
	private static void kendiliginden(MinecraftServer server, ServerPlayer p) {
		String takim = p != null ? Takimlar.takimi(p) : gozTakim;
		Vec3 yer;
		if (p == null || Mac.oluMu(p)) {
			VadiNoktalari.Us us = takim == null ? null : VadiNoktalari.get(server).us(takim);
			yer = us == null ? (p == null ? null : p.position()) : us.konum();
		} else {
			yer = p.position();
		}
		if (p != null) totemiGeriVer(p);
		UUID sahip = gozSahibi;
		gozSahibi = null;
		dokumBitis = -1;
		if (yer != null && takim != null) dogurParali(server, takim, sahip, yer);
	}

	/** Baktığı yönde 350 birim öndeki zemin (bulunamazsa o noktanın kendisi). */
	private static Vec3 onundeki(ServerPlayer p) {
		double m = LolVeri.blok(esya().get("mesafe").getAsDouble());
		Vec3 y = Totemler.yerBul(p, m);
		if (y != null) return y;
		return p.position().add(EjderBolgesi.yatay(p.getLookAngle()).scale(m));
	}

	/**
	 * Totem tuşu, yuvada Gözcü Gözü varken: 1 sn döküm başlar. Minyon dışı birimlerle savaştaysa 3 sn bekletir (LoL
	 * Herald's Call). @return hata ya da null
	 */
	public static String gozKullan(ServerPlayer p) {
		if (gozSahibi == null || !p.getUUID().equals(gozSahibi) || Mac.oluMu(p) || dokumBitis >= 0 || Mac.asama() != Mac.Asama.OYUN) return null;
		int simdi = Mac.oyunSuresi(), bekle = tick("savasBekleme");
		int savas = Epikler.sonSavasMinyonsuz(p);
		if (simdi >= savas && simdi - savas < bekle) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.gozcu.savasta", (bekle - (simdi - savas) + 19) / 20);
		dokumBitis = simdi + tick("dokum");
		GeriCagir.iptal(p, "Parçalanan Göz");
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_EYE_LAUNCH, SoundSource.PLAYERS, 1.0F, 0.6F);
		return null;
	}

	/** Göz yuvadan çıkar ve {@code yer}de 5 sn ezilir; sonra paralı Gözcü doğar. */
	private static void ez(ServerPlayer p, Vec3 yer) {
		totemiGeriVer(p);
		gozSahibi = null;
		ezilmeYeri = yer;
		ezilmeTakim = Takimlar.takimi(p);
		ezilmeSahibi = p.getUUID();
		ezilmeBitis = Mac.oyunSuresi() + tick("ezilme");
		p.level().playSound(null, yer.x, yer.y, yer.z, SoundEvents.ENDER_EYE_DEATH, SoundSource.PLAYERS, 1.5F, 0.5F);
	}

	/** Gözü oyuncunun totem yuvasına koy (gizli totem ve şarjı saklanır). */
	private static void yuvayaKoy(ServerPlayer p) {
		Mac.Istatistik s = Mac.istatistik(p);
		if (s == null) return;
		if (!GOZ.equals(s.esyalar.get(Totemler.YUVA))) {
			oncekiTotem = s.esyalar.get(Totemler.YUVA);
			oncekiSarj = s.adetler[Totemler.YUVA];
		}
		s.esyalar.set(Totemler.YUVA, GOZ);
		s.adetler[Totemler.YUVA] = 1;
		Dukkan.gonder(p);
	}

	/** Göz kullanıldı: yuvaya önceki totem döner. */
	private static void totemiGeriVer(ServerPlayer p) {
		Mac.Istatistik s = Mac.istatistik(p);
		if (s != null && GOZ.equals(s.esyalar.get(Totemler.YUVA))) {
			s.esyalar.set(Totemler.YUVA, oncekiTotem == null || oncekiTotem.isEmpty() ? Totemler.GIZLI : oncekiTotem);
			s.adetler[Totemler.YUVA] = oncekiSarj;
			Dukkan.gonder(p);
		}
		oncekiTotem = null;
		oncekiSarj = 0;
	}

	/** Göz yuvadayken dükkânda tuş eşyası değişti: göz kullanılınca bu döner (şarjı en fazla {@code sarjMaks}). */
	static void oncekiDegistir(String id, int sarjMaks) {
		oncekiTotem = id;
		oncekiSarj = Math.min(oncekiSarj, sarjMaks);
	}

	/** Göz kullanılınca yuvaya dönecek tuş eşyası. */
	static String oncekiTusEsyasi() {
		return oncekiTotem == null || oncekiTotem.isEmpty() ? Totemler.GIZLI : oncekiTotem;
	}

	/** HUD için: gözün kalan saniyesi (sahibi değilse 0). */
	public static int kalanSn(ServerPlayer p) {
		if (gozSahibi == null || !p.getUUID().equals(gozSahibi)) return 0;
		return Math.max(0, (esyaBitis - Mac.oyunSuresi() + 19) / 20);
	}

	/** Testler için: gözün kalan süresini ayarla (tick). */
	public static void kalanTest(int tick) {
		esyaBitis = Mac.oyunSuresi() + tick;
	}

	/** Döküm sürüyor mu? (testler) */
	public static boolean dokumde() {
		return dokumBitis >= 0;
	}

	/** Ezilen gözün yeri (yoksa null). */
	public static Vec3 ezilmeYeri() {
		return ezilmeYeri;
	}

	/** Testler için: gözü hemen kullan (döküm ve 5 sn ezilme beklemeden), paralı Gözcü oyuncunun yerinde doğar. */
	public static GozcuParali cagir(ServerPlayer p) {
		if (p.getUUID().equals(gozSahibi)) {
			totemiGeriVer(p);
			gozSahibi = null;
		}
		return dogurParali(p.level().getServer(), Takimlar.takimi(p), p.getUUID(), p.position());
	}

	/** Paralı Gözcü'yü {@code yer}de doğur; yolu en yakın koridordan rakip nexusa sürer. */
	static GozcuParali dogurParali(MinecraftServer server, String takim, UUID sahip, Vec3 yer) {
		GozcuParali m = Larvalar.koridoraDogur(server, Sampiyonlar.PARALI_GOZCU, takim, yer);
		if (m == null) return null;
		m.cagiran = sahip;
		int toplam = 0, n = 0;
		for (ServerPlayer o : Mac.katilimcilar(server)) {
			var st = Hasar.statlar(o);
			if (st != null) {
				toplam += st.seviye;
				n++;
			}
		}
		m.paraliKur(n == 0 ? 1 : Math.round((float) toplam / n));
		parali = m;
		ServerLevel level = VadiNoktalari.seviye(server);
		level.sendParticles(ParticleTypes.PORTAL, m.getX(), m.getY() + 1, m.getZ(), 60, 0.6, 0.8, 0.6, 0.4);
		level.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.0F, 0.7F);
		Takimlar.duyurGoreli(server, takim, dost -> Component.translatable(dost ? "sampiyonlar.gozcu.cagirdi.dost" : "sampiyonlar.gozcu.cagirdi.rakip",
				Component.translatable("sampiyonlar.koridor." + m.koridor)).withStyle(ChatFormatting.LIGHT_PURPLE));
		return m;
	}

	static void paraliOldu(GozcuParali m) {
		if (parali == m) parali = null;
	}

	/** Gözü oyuncuya ver: totem yuvasına geçer, 240 sn süre başlar. (Testler de çağırır.) */
	public static void gozVer(ServerPlayer p) {
		gozSahibi = p.getUUID();
		gozTakim = Takimlar.takimi(p);
		esyaBitis = Mac.oyunSuresi() + tick("esyaSure");
		uyarildi = false;
		dokumBitis = -1;
		yuvayaKoy(p);
	}

	private static double sq(double x) {
		return x * x;
	}

	private static void duyur(MinecraftServer server, Component c) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(c);
	}
}
