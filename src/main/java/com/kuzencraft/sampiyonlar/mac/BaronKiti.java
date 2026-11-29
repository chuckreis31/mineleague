package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Baron'un kiti (LoL wiki Baron Nashor, V26.01). Hiçlik Aşınması (yük başı 0.5 zırh/büyü direnci), Baron'un Bakışı
 * (son vurduğundan %50 az hasar), üç normal vuruş biçimi (arkadakine çukurdan diken, öndekine tükürük, yakındakine
 * ezme) + her vuruşta aşındırıcı patlama; her 6. vuruşta yetenek: Asit Havuzu → biçim yeteneği → Asit Atışı → Dokunaç
 * (arkada daha çok birim varsa arka diken kümesi). Biçim maç boyu: Avcı (şimşek), Bölgeci (çekme), Her Gören (yarık).
 * Değerler {@code epik.baron.kit}. Vuruşlar, aşınma, asit (yavaşlatma), asit atışı, dokunaç ve arka diken birimlere de
 * (minyon, paralı Gözcü, kıymık, kukla) işler; asit havuzu hasarı ve biçim yetenekleri (wiki: "champions") yalnız
 * şampiyonlara. Minyonun aşınması {@link #asinmaDirenci} ile {@code Hasar}'da direncinden düşülür.
 */
public final class BaronKiti {
	public static final String[] BICIMLER = {"avci", "bolgeci", "herGoren"};
	private static final String[] DONGU = {"asitHavuzu", "bicim", "asitAtisi", "dokunac"};
	private static final DustParticleOptions ASIT = new DustParticleOptions(0x9AE034, 2.0F);
	private static final DustParticleOptions MOR = new DustParticleOptions(0xA040FF, 1.8F);

	/** Bu maçtaki biçim (ilk Baron doğunca rastgele seçilir, sonra hep o). */
	private static String bicim;
	private static int vurusSayaci, donguIndeks = -1;
	/** Aşınma: oyuncu → {yük, bitiş tick'i} */
	private static final Map<UUID, int[]> ASINMA = new HashMap<>();
	private static UUID bakisHedefi;
	private static int bakisBitis;
	/** Asit havuzları: merkez, bitiş */
	private record Havuz(Vec3 merkez, double yaricap, int bitis) {}

	private static final List<Havuz> HAVUZLAR = new ArrayList<>();
	/** Test ve HUD için: son kullanılan yetenek. */
	public static String sonYetenek = "";

	private BaronKiti() {}

	private static JsonObject kit() {
		return LolVeri.epik().getAsJsonObject("baron").getAsJsonObject("kit");
	}

	public static String bicim() {
		return bicim;
	}

	/** Testler için: biçimi ve yetenek sırasını seç. */
	public static void bicimSec(String b, int siradakiIndeks) {
		bicim = b;
		donguIndeks = siradakiIndeks;
		vurusSayaci = 0;
	}

	static void sifirla(net.minecraft.server.MinecraftServer server) {
		if (server != null) for (ServerPlayer p : server.getPlayerList().getPlayers()) asinmaYaz(p, 0);
		ASINMA.clear();
		HAVUZLAR.clear();
		bicim = null;
		vurusSayaci = 0;
		donguIndeks = -1;
		bakisHedefi = null;
		sonYetenek = "";
	}

	/** Baron doğdu: biçim ilk seferde seçilir; Bölgeci/Her Gören çukurun çevresini değiştirir. */
	static void dogdu(EpikCanavar b, ServerLevel level) {
		if (bicim == null) bicim = BICIMLER[level.getRandom().nextInt(BICIMLER.length)];
		vurusSayaci = 0;
		if (donguIndeks < 0) donguIndeks = level.getRandom().nextInt(DONGU.length);
		EjderBolgesi.baronCukuru(level, b.ev, b.yon, bicim);
		varlikDogus(b, level);
	}

	/** Baron öldü: aşınma ve bakış biter (LoL: ceset 4.5 sn sonra kalkınca; burada hemen). */
	static void oldu(ServerLevel level) {
		EjderBolgesi.baronCukuruGeriAl(); // çukurun biçimi (duvar / tünel / mor zemin) Baron'la birlikte gider
		for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) asinmaYaz(p, 0);
		ASINMA.clear();
		HAVUZLAR.clear();
		bakisHedefi = null;
	}

	// --- Aşınma ve bakış ---------------------------------------------------------------------------------

	public static int asinma(LivingEntity e) {
		int[] a = ASINMA.get(e.getUUID());
		return a == null || a[1] <= Mac.oyunSuresi() ? 0 : a[0];
	}

	/** Bir isabet: süreyi yeniler, {@code yuk} kadar yük ekler (şampiyon ve birimler; wiki: "units hit"). */
	static void asindir(LivingEntity e, int yuk) {
		JsonObject a = kit().getAsJsonObject("asinma");
		int simdi = Mac.oyunSuresi();
		int[] v = ASINMA.computeIfAbsent(e.getUUID(), u -> new int[2]);
		if (v[1] <= simdi) v[0] = 0;
		v[0] = Math.min(a.get("enFazla").getAsInt(), v[0] + yuk);
		v[1] = simdi + (int) Math.round(a.get("sure").getAsDouble() * 20);
		if (e instanceof ServerPlayer p) asinmaYaz(p, v[0]);
	}

	/**
	 * Oyuncu olmayan LoL biriminin (minyon, kukla) aşınmadan kaybettiği zırh/büyü direnci ({@code Hasar} direncinden
	 * düşer; şampiyonlarınki statlarına yazılır).
	 */
	public static double asinmaDirenci(LivingEntity e) {
		if (ASINMA.isEmpty() || e instanceof ServerPlayer) return 0;
		return asinma(e) * kit().getAsJsonObject("asinma").get("direnc").getAsDouble();
	}

	private static void asinmaYaz(ServerPlayer p, int yuk) {
		Statlar st = Hasar.statlar(p);
		if (st == null) return;
		double d = -yuk * kit().getAsJsonObject("asinma").get("direnc").getAsDouble();
		st.kaliciAyarla("zirh", "baronAsinma", d);
		st.kaliciAyarla("buyuDirenci", "baronAsinma", d);
	}

	static double bakisCarpani(EpikCanavar b, Entity kaynak) {
		if (kaynak == null || bakisHedefi == null || Mac.oyunSuresi() >= bakisBitis || !kaynak.getUUID().equals(bakisHedefi)) return 1;
		return 1 - kit().getAsJsonObject("bakis").get("azaltma").getAsDouble();
	}

	public static boolean bakisAltinda(Entity e) {
		return bakisHedefi != null && Mac.oyunSuresi() < bakisBitis && e.getUUID().equals(bakisHedefi);
	}

	// --- Tick ------------------------------------------------------------------------------------------------

	static void tick(EpikCanavar b, ServerLevel level) {
		int simdi = Mac.oyunSuresi();
		varlikTick(b, level);
		// Süresi biten aşınmalar
		for (var it = ASINMA.entrySet().iterator(); it.hasNext();) {
			var en = it.next();
			if (en.getValue()[1] > simdi) continue;
			it.remove();
			if (level.getEntity(en.getKey()) instanceof ServerPlayer p) asinmaYaz(p, 0);
		}
		// Asit havuzları: içindekileri yavaşlatır
		HAVUZLAR.removeIf(h -> h.bitis() <= simdi);
		if (b.tickCount % 5 == 0) {
			double yavas = kit().getAsJsonObject("asitHavuzu").get("yavaslatma").getAsDouble();
			for (Havuz h : HAVUZLAR) {
				for (int i = 0; i < 6; i++) {
					double a = level.getRandom().nextDouble() * Math.PI * 2, r = Math.sqrt(level.getRandom().nextDouble()) * h.yaricap();
					level.sendParticles(ASIT, h.merkez().x + Math.cos(a) * r, h.merkez().y + 0.15, h.merkez().z + Math.sin(a) * r, 1, 0, 0, 0, 0);
				}
				for (LivingEntity p : birimler(level, h.merkez(), h.yaricap())) KitleKontrol.yavaslat(p, 10, yavas);
			}
		}
	}

	// --- Normal vuruş ------------------------------------------------------------------------------------------

	/** Hedef Baron'un arkasında mı? (yüzünün döndüğü yöne göre) */
	static boolean arkada(EpikCanavar b, Entity e) {
		Vec3 d = e.position().subtract(b.position());
		return d.x * b.yon.x + d.z * b.yon.z < 0;
	}

	/** Testler için: Baron'a hemen bir normal vuruş yaptır (her 6'sından sonra yetenek). */
	public static void vurusTest(EpikCanavar b, LivingEntity p) {
		saldir(b, (ServerLevel) b.level(), p);
	}

	static void saldir(EpikCanavar b, ServerLevel level, LivingEntity p) {
		JsonObject k = kit();
		// Her 6. vuruştan sonra yetenek
		if (vurusSayaci >= k.get("yetenekAraligi").getAsInt()) {
			vurusSayaci = 0;
			yetenek(b, level, p);
			return;
		}
		vurusSayaci++;
		double sg = b.sg();
		Vec3 agiz = b.position().add(b.yon.scale(1.5)).add(0, b.getBbHeight() * 0.7, 0);
		if (arkada(b, p)) {
			// Çukurdan çıkan diken: hedefin altından fırlar
			Vec3 t = p.position();
			for (int i = 0; i < 10; i++) level.sendParticles(MOR, t.x, t.y + i * 0.3, t.z, 2, 0.15, 0.05, 0.15, 0);
			level.sendParticles(ParticleTypes.CRIT, t.x, t.y + 1, t.z, 10, 0.3, 0.6, 0.3, 0.1);
			Hasar.birimden(b, p, sg * k.getAsJsonObject("diken").get("sg").getAsDouble(), Hasar.Tur.FIZIKSEL);
			asindir(p, 0);
			sonYetenek = "diken";
		} else if (Math.max(0, p.distanceTo(b) - b.getBbWidth() / 2) <= LolVeri.blok(k.getAsJsonObject("ezme").get("menzil").getAsDouble())) {
			// Ezme: ana hedefe %100, çevresine %50
			JsonObject ez = k.getAsJsonObject("ezme");
			b.swingForAttack(net.minecraft.world.InteractionHand.MAIN_HAND);
			level.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.3, p.getZ(), 1, 0, 0, 0, 0);
			Hasar.birimden(b, p, sg * ez.get("sg").getAsDouble(), Hasar.Tur.FIZIKSEL);
			asindir(p, 0);
			for (LivingEntity o : birimler(level, p.position(), LolVeri.blok(ez.get("cevreYaricap").getAsDouble()))) {
				if (o == p) continue;
				Hasar.birimden(b, o, sg * ez.get("cevre").getAsDouble(), Hasar.Tur.FIZIKSEL);
				asindir(o, 0);
			}
			sonYetenek = "ezme";
		} else {
			// Tükürük: %100 SG + 2 aşınma
			JsonObject tk = k.getAsJsonObject("tukuruk");
			Vec3 son = p.position().add(0, 1, 0);
			for (int i = 0; i <= 14; i++) {
				Vec3 n = agiz.lerp(son, i / 14.0);
				level.sendParticles(MOR, n.x, n.y, n.z, 2, 0.05, 0.05, 0.05, 0);
			}
			Hasar.birimden(b, p, sg * tk.get("sg").getAsDouble(), Hasar.Tur.FIZIKSEL);
			asindir(p, tk.get("yuk").getAsInt());
			sonYetenek = "tukuruk";
		}
		bakisHedefi = p.getUUID();
		bakisBitis = Mac.oyunSuresi() + (int) Math.round(k.getAsJsonObject("bakis").get("sure").getAsDouble() * 20);
		// Aşındırıcı patlama: en az aşınmalı en yakın birime (minyon da) %35 SG büyü + 1 yük
		LivingEntity en = null;
		for (LivingEntity o : birimler(level, b.position(), b.menzilBlok() + b.getBbWidth() / 2)) {
			if (en == null || asinma(o) < asinma(en) || asinma(o) == asinma(en) && o.distanceTo(b) < en.distanceTo(b)) en = o;
		}
		if (en != null) {
			JsonObject as = k.getAsJsonObject("asindirma");
			Gorsel(level, agiz, en.position().add(0, 1, 0), ASIT);
			Hasar.birimden(b, en, sg * as.get("sg").getAsDouble(), Hasar.Tur.BUYU);
			asindir(en, as.get("yuk").getAsInt());
		}
		level.playSound(null, b.getX(), b.getY(), b.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 0.7F, 1.0F);
	}

	// --- Yetenekler --------------------------------------------------------------------------------------------

	private static void yetenek(EpikCanavar b, ServerLevel level, LivingEntity hedef) {
		JsonObject k = kit();
		// Arkadaki birimler öndekilerden çoksa arka diken kümesi (döngü ilerlemez)
		int on = 0, arka = 0;
		for (LivingEntity p : birimler(level, b.position(), LolVeri.blok(k.getAsJsonObject("arkaDiken").get("yaricap").getAsDouble()) + 4)) {
			if (arkada(b, p)) arka++;
			else on++;
		}
		if (arka > on) {
			arkaDiken(b, level);
			return;
		}
		String y = DONGU[Math.floorMod(donguIndeks, DONGU.length)];
		donguIndeks = (donguIndeks + 1) % DONGU.length;
		switch (y) {
			case "asitHavuzu" -> asitHavuzu(b, level, hedef);
			case "asitAtisi" -> asitAtisi(b, level, hedef);
			case "dokunac" -> dokunac(b, level, hedef);
			default -> {
				switch (bicim == null ? "avci" : bicim) {
					case "bolgeci" -> bolgeci(b, level, hedef);
					case "herGoren" -> herGoren(b, level);
					default -> avci(b, level);
				}
			}
		}
	}

	/** Yatay yön (hedefe doğru; yoksa Baron'un yüzü). */
	private static Vec3 yonu(EpikCanavar b, Entity hedef) {
		Vec3 d = hedef == null ? b.yon : hedef.position().subtract(b.position());
		d = new Vec3(d.x, 0, d.z);
		return d.lengthSqr() < 1.0E-4 ? b.yon : d.normalize();
	}

	private static int tick(double sn) {
		return (int) Math.round(sn * 20);
	}

	static void asitHavuzu(EpikCanavar b, ServerLevel level, LivingEntity hedef) {
		JsonObject a = kit().getAsJsonObject("asitHavuzu");
		sonYetenek = "asitHavuzu";
		int hazirlik = tick(a.get("hazirlik").getAsDouble());
		b.mesgulBitis = Mac.oyunSuresi() + hazirlik + tick(a.get("inis").getAsDouble());
		b.saldiriyiErtele(hazirlik + tick(a.get("inis").getAsDouble()));
		Vec3 yon = yonu(b, hedef);
		double uzak = LolVeri.blok(a.get("uzaklik").getAsDouble()), r = LolVeri.blok(a.get("yaricap").getAsDouble());
		int adet = a.get("adet").getAsInt();
		double aci = Math.toRadians(a.get("aci").getAsDouble());
		List<Vec3> merkezler = new ArrayList<>();
		for (int i = 0; i < adet; i++) {
			double t = adet == 1 ? 0 : -aci / 2 + aci * i / (adet - 1);
			Vec3 d = new Vec3(yon.x * Math.cos(t) - yon.z * Math.sin(t), 0, yon.x * Math.sin(t) + yon.z * Math.cos(t));
			Vec3 m = b.position().add(d.scale(uzak + b.getBbWidth() / 2));
			merkezler.add(new Vec3(m.x, zemin(level, m, b.getY()), m.z));
		}
		uyari(level, merkezler, r);
		level.playSound(null, b.getX(), b.getY(), b.getZ(), SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 1.0F, 0.6F);
		int inis = tick(a.get("inis").getAsDouble());
		for (int i = 0; i < merkezler.size(); i++) {
			Vec3 m = merkezler.get(i);
			EpikIsler.sonra(hazirlik + inis * i / Math.max(1, adet - 1), () -> {
				if (!b.isAlive()) return;
				level.sendParticles(ParticleTypes.SPLASH, m.x, m.y + 0.2, m.z, 30, r / 2, 0.1, r / 2, 0.1);
				for (ServerPlayer p : oyuncular(level, m, r)) {
					Hasar.birimden(b, p, b.sg() * a.get("sg").getAsDouble(), Hasar.Tur.BUYU);
					asindir(p, 0);
				}
				HAVUZLAR.add(new Havuz(m, r, Mac.oyunSuresi() + tick(a.get("sure").getAsDouble())));
			});
		}
	}

	static void asitAtisi(EpikCanavar b, ServerLevel level, LivingEntity hedef) {
		JsonObject a = kit().getAsJsonObject("asitAtisi");
		sonYetenek = "asitAtisi";
		int hazirlik = tick(a.get("hazirlik").getAsDouble()), sure = tick(a.get("sure").getAsDouble());
		b.mesgulBitis = Mac.oyunSuresi() + hazirlik + sure;
		b.saldiriyiErtele(hazirlik + sure);
		Vec3 yon = yonu(b, hedef);
		double boy = LolVeri.blok(a.get("uzunluk").getAsDouble()), gen = LolVeri.blok(a.get("genislik").getAsDouble()) / 2;
		Vec3 bas = b.position().add(yon.scale(b.getBbWidth() / 2));
		for (int i = 0; i <= 20; i++) {
			Vec3 n = bas.add(yon.scale(boy * i / 20));
			level.sendParticles(MOR, n.x, n.y + 0.2, n.z, 1, gen / 2, 0, gen / 2, 0);
		}
		Set<UUID> vurulan = new HashSet<>();
		for (int t = 0; t < sure; t += 2) {
			int tt = t;
			EpikIsler.sonra(hazirlik + t, () -> {
				if (!b.isAlive()) return;
				double ileri = boy * Math.min(1, (tt + 2) / (double) sure);
				Vec3 uc = bas.add(yon.scale(ileri));
				level.sendParticles(ASIT, uc.x, uc.y + 0.5, uc.z, 6, 0.3, 0.2, 0.3, 0);
				for (LivingEntity p : birimler(level, bas.add(yon.scale(ileri / 2)), ileri / 2 + gen)) {
					if (vurulan.contains(p.getUUID()) || cizgiUzaklik(p.position(), bas, yon, ileri) > gen + p.getBbWidth() / 2) continue;
					vurulan.add(p.getUUID());
					Hasar.birimden(b, p, b.sg() * a.get("sg").getAsDouble(), Hasar.Tur.BUYU);
					asindir(p, 0);
				}
			});
		}
	}

	static void dokunac(EpikCanavar b, ServerLevel level, LivingEntity hedef) {
		JsonObject a = kit().getAsJsonObject("dokunac");
		sonYetenek = "dokunac";
		Vec3 m = hedef.position();
		double r = LolVeri.blok(a.get("yaricap").getAsDouble());
		int gecikme = tick(a.get("gecikme").getAsDouble());
		uyari(level, List.of(m), r);
		for (int t = 0; t < gecikme; t += 5) {
			EpikIsler.sonra(t, () -> level.sendParticles(ParticleTypes.SQUID_INK, m.x, m.y + 0.1, m.z, 6, r / 2, 0, r / 2, 0.02));
		}
		EpikIsler.sonra(gecikme, () -> {
			if (!b.isAlive()) return;
			for (int i = 0; i < 12; i++) level.sendParticles(MOR, m.x, m.y + i * 0.35, m.z, 3, 0.25, 0.05, 0.25, 0);
			level.playSound(null, m.x, m.y, m.z, SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 1.0F, 0.7F);
			for (LivingEntity p : birimler(level, m, r)) {
				Hasar.birimden(b, p, b.sg() * a.get("sg").getAsDouble(), Hasar.Tur.BUYU);
				asindir(p, 0);
				KitleKontrol.havayaKaldir(p, tick(a.get("havada").getAsDouble()), 1.5);
			}
		});
	}

	static void arkaDiken(EpikCanavar b, ServerLevel level) {
		JsonObject a = kit().getAsJsonObject("arkaDiken");
		sonYetenek = "arkaDiken";
		double r = LolVeri.blok(a.get("yaricap").getAsDouble());
		for (int i = 0; i < 24; i++) {
			double t = level.getRandom().nextDouble() * Math.PI - Math.PI / 2;
			Vec3 geri = b.yon.scale(-1);
			Vec3 d = new Vec3(geri.x * Math.cos(t) - geri.z * Math.sin(t), 0, geri.x * Math.sin(t) + geri.z * Math.cos(t));
			Vec3 n = b.position().add(d.scale(level.getRandom().nextDouble() * r));
			for (int y = 0; y < 4; y++) level.sendParticles(MOR, n.x, n.y + y * 0.4, n.z, 1, 0.05, 0, 0.05, 0);
		}
		for (LivingEntity p : birimler(level, b.position(), r + b.getBbWidth() / 2)) {
			if (!arkada(b, p)) continue;
			Hasar.birimden(b, p, b.sg() * a.get("sg").getAsDouble(), Hasar.Tur.FIZIKSEL);
			asindir(p, 0);
			KitleKontrol.sersemlet(p, tick(a.get("sersemlik").getAsDouble()));
		}
	}

	/** Avcı: bütün şampiyonların üstüne sırayla şimşek (anlık canın %20'si, her sonraki yarı). */
	static void avci(EpikCanavar b, ServerLevel level) {
		JsonObject a = kit().getAsJsonObject("bicimler").getAsJsonObject("avci");
		sonYetenek = "avci";
		List<ServerPlayer> l = oyuncular(level, b.position(), LolVeri.blok(a.get("menzil").getAsDouble()));
		l.sort(Comparator.comparingDouble(p -> p.distanceTo(b)));
		for (int i = 0; i < l.size(); i++) {
			ServerPlayer p = l.get(i);
			Vec3 m = p.position();
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.x, m.y + 3, m.z, 20, 0.2, 1.5, 0.2, 0.05);
			double carpan = Math.pow(1 - a.get("azalma").getAsDouble(), i);
			EpikIsler.sonra(tick(a.get("ilk").getAsDouble() + a.get("ara").getAsDouble() * i), () -> {
				if (!b.isAlive() || !p.isAlive()) return;
				for (int y = 0; y < 16; y++) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.x, m.y + y * 0.4, m.z, 2, 0.1, 0.1, 0.1, 0);
				level.playSound(null, m.x, m.y, m.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 0.8F, 1.2F);
				if (p.position().distanceTo(new Vec3(m.x, p.getY(), m.z)) > 1.5) return; // kaçtı
				Hasar.birimden(b, p, p.getHealth() * a.get("anlikCan").getAsDouble() * carpan, Hasar.Tur.BUYU);
				asindir(p, 0);
			});
		}
	}

	/** Bölgeci: en yakına eğilir, 1 sn sonra konidekileri kendine çeker. */
	static void bolgeci(EpikCanavar b, ServerLevel level, LivingEntity hedef) {
		JsonObject a = kit().getAsJsonObject("bicimler").getAsJsonObject("bolgeci");
		sonYetenek = "bolgeci";
		int bekle = tick(a.get("egilme").getAsDouble() + a.get("bekleme").getAsDouble());
		b.mesgulBitis = Mac.oyunSuresi() + bekle;
		b.saldiriyiErtele(bekle);
		Vec3 yon = yonu(b, hedef);
		double menzil = LolVeri.blok(a.get("menzil").getAsDouble()), yari = Math.toRadians(a.get("aci").getAsDouble()) / 2;
		for (int i = 0; i <= 10; i++) {
			for (double t : new double[] {-yari, yari}) {
				Vec3 d = new Vec3(yon.x * Math.cos(t) - yon.z * Math.sin(t), 0, yon.x * Math.sin(t) + yon.z * Math.cos(t));
				Vec3 n = b.position().add(d.scale(menzil * i / 10));
				level.sendParticles(MOR, n.x, n.y + 0.2, n.z, 1, 0, 0, 0, 0);
			}
		}
		EpikIsler.sonra(bekle, () -> {
			if (!b.isAlive()) return;
			for (ServerPlayer p : oyuncular(level, b.position(), menzil)) {
				Vec3 d = p.position().subtract(b.position());
				d = new Vec3(d.x, 0, d.z);
				if (d.lengthSqr() > 1.0E-4 && Math.acos(Math.max(-1, Math.min(1, d.normalize().dot(yon)))) > yari) continue;
				Hareket.cek(p, b.position(), LolVeri.blok(a.get("cekme").getAsDouble()) / 6.0);
				Hasar.birimden(b, p, b.sg() * a.get("sg").getAsDouble(), Hasar.Tur.BUYU);
				asindir(p, 0);
			}
			level.playSound(null, b.getX(), b.getY(), b.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 0.6F, 1.4F);
		});
	}

	/** Her Gören: en uzak iki şampiyona doğru 3 sn süren yarık (süre boyunca 1000 büyü). */
	static void herGoren(EpikCanavar b, ServerLevel level) {
		JsonObject a = kit().getAsJsonObject("bicimler").getAsJsonObject("herGoren");
		sonYetenek = "herGoren";
		List<ServerPlayer> l = oyuncular(level, b.position(), LolVeri.blok(a.get("menzil").getAsDouble()));
		l.sort(Comparator.comparingDouble(p -> -p.distanceTo(b)));
		double boy = LolVeri.blok(a.get("uzunluk").getAsDouble()), gen = LolVeri.blok(a.get("genislik").getAsDouble()) / 2;
		int sure = tick(a.get("sure").getAsDouble());
		int adim = 10, vurus = Math.max(1, sure / adim);
		double vurusHasari = a.get("hasar").getAsDouble() / vurus;
		for (int i = 0; i < Math.min(a.get("adet").getAsInt(), l.size()); i++) {
			Vec3 yon = yonu(b, l.get(i));
			Vec3 bas = b.position().add(yon.scale(b.getBbWidth() / 2));
			for (int t = 0; t < sure; t += adim) {
				EpikIsler.sonra(t, () -> {
					if (!b.isAlive()) return;
					for (int k = 0; k <= 16; k++) {
						Vec3 n = bas.add(yon.scale(boy * k / 16));
						level.sendParticles(ParticleTypes.PORTAL, n.x, n.y + 0.4, n.z, 3, gen / 2, 0.2, gen / 2, 0.2);
					}
					for (ServerPlayer p : oyuncular(level, bas.add(yon.scale(boy / 2)), boy / 2 + gen)) {
						if (cizgiUzaklik(p.position(), bas, yon, boy) > gen + p.getBbWidth() / 2) continue;
						Hasar.birimden(b, p, vurusHasari, Hasar.Tur.BUYU);
						asindir(p, 0);
					}
				});
			}
		}
	}

	// --- Varlık -------------------------------------------------------------------------------------------------

	/** Baron'un Varlığı (wiki Presence of the Baron): doğunca gövdesinin içindeki bütün birimleri iter, havaya kaldırır. */
	static void varlikDogus(EpikCanavar b, ServerLevel level) {
		JsonObject v = kit().getAsJsonObject("varlik");
		double r = b.getBbWidth() / 2 + LolVeri.blok(v.get("dogusEk").getAsDouble());
		for (LivingEntity p : birimler(level, b.position(), r)) {
			Hareket.it(p, b.position(), v.get("dogusItme").getAsDouble());
			KitleKontrol.havayaKaldir(p, tick(v.get("dogusHavada").getAsDouble()), 1.0);
		}
	}

	/** Baron'un Varlığı: gövdesinin içine giren şampiyonu önüne iter (her tick). */
	static void varlikTick(EpikCanavar b, ServerLevel level) {
		double r = b.getBbWidth() / 2;
		Vec3 arka = b.position().subtract(b.yon.scale(r + 1));
		for (ServerPlayer p : oyuncular(level, b.position(), r - 0.3)) Hareket.it(p, arka, 0.5);
	}

	// --- Yardımcılar -------------------------------------------------------------------------------------------

	/** Yarıçaptaki şampiyonlar ve takımlı LoL birimleri ({@link EpikCanavar#gecerliBirim}). */
	static List<LivingEntity> birimler(ServerLevel level, Vec3 m, double r) {
		List<LivingEntity> l = new ArrayList<>(oyuncular(level, m, r));
		var kutu = new net.minecraft.world.phys.AABB(m, m).inflate(r + 2, 6, r + 2);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, kutu, e -> !(e instanceof ServerPlayer) && EpikCanavar.gecerliBirim(e))) {
			double dx = e.getX() - m.x, dz = e.getZ() - m.z;
			if (Math.sqrt(dx * dx + dz * dz) <= r + e.getBbWidth() / 2 && Math.abs(e.getY() - m.y) < 6) l.add(e);
		}
		return l;
	}

	static List<ServerPlayer> oyuncular(ServerLevel level, Vec3 m, double r) {
		List<ServerPlayer> l = new ArrayList<>();
		for (ServerPlayer p : level.getPlayers(p -> EpikCanavar.gecerliOyuncu(p))) {
			double dx = p.getX() - m.x, dz = p.getZ() - m.z;
			if (Math.sqrt(dx * dx + dz * dz) <= r + p.getBbWidth() / 2 && Math.abs(p.getY() - m.y) < 6) l.add(p);
		}
		return l;
	}

	/** {@code p}'nin {@code bas}'tan {@code yon} boyunca {@code boy} uzunluğundaki doğru parçasına yatay uzaklığı. */
	static double cizgiUzaklik(Vec3 p, Vec3 bas, Vec3 yon, double boy) {
		double t = Math.max(0, Math.min(boy, (p.x - bas.x) * yon.x + (p.z - bas.z) * yon.z));
		double x = bas.x + yon.x * t - p.x, z = bas.z + yon.z * t - p.z;
		return Math.sqrt(x * x + z * z);
	}

	private static void uyari(ServerLevel level, List<Vec3> merkezler, double r) {
		for (Vec3 m : merkezler) {
			for (int i = 0; i < 24; i++) {
				double a = Math.PI * 2 * i / 24;
				level.sendParticles(ASIT, m.x + Math.cos(a) * r, m.y + 0.2, m.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
			}
		}
	}

	private static void Gorsel(ServerLevel level, Vec3 a, Vec3 b, DustParticleOptions toz) {
		for (int i = 0; i <= 10; i++) {
			Vec3 n = a.lerp(b, i / 10.0);
			level.sendParticles(toz, n.x, n.y, n.z, 1, 0.03, 0.03, 0.03, 0);
		}
	}

	private static double zemin(ServerLevel level, Vec3 m, double y) {
		return y;
	}

	/** Duyuru metni (Baron doğunca). */
	static Component bicimAdi() {
		String ad = switch (bicim == null ? "" : bicim) {
			case "bolgeci" -> "bolgeci";
			case "herGoren" -> "her_goren";
			default -> "avci";
		};
		return Component.translatable("sampiyonlar.baron.bicim", Component.translatable("sampiyonlar.baron.bicim." + ad)).withStyle(ChatFormatting.LIGHT_PURPLE);
	}
}
