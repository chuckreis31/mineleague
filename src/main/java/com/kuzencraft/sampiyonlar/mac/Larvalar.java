package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Mor Larvalar (LoL Voidgrubs, V26.01): 8:00'de Baron çukurunda 3 larva; 14:45'te (savaştaysa 14:55) kalıcı kaybolur.
 * Savaşta 12 sn'de bir her larva 4 kıymık çıkarır; bir larva ölünce kalanlar iyileşip sonra iyileştikleri kadar kendilerini
 * yer. Her larva takıma bir Larva Dokunuşu yükü verir (yapılara vuruş yanması); 3 yükte Larva Açlığı (yapıyla savaşta 15 sn'de
 * bir dost kıymık). Değerler {@code epik.larva}.
 */
public final class Larvalar {
	private static final List<EpikCanavar> LARVALAR = new ArrayList<>();
	private static int dogacak = -1;
	private static boolean bitti;
	private static Vec3 yer;
	/** larva → son sürü tick'i (-1 = savaşta değil) */
	private static final Map<UUID, Integer> SURU = new HashMap<>();
	/** takım → Larva Dokunuşu yükü */
	private static final Map<String, Integer> YUK = new HashMap<>();
	/** oyuncu → Larva Açlığı bekleme bitişi */
	private static final Map<UUID, Integer> ACLIK = new HashMap<>();
	private static final List<SaldiriKiymigi> KIYMIKLAR = new ArrayList<>();

	/** Yapı yanması: yapı → yanma */
	private static final class Yanma {
		UUID sahip;
		SaldiriKiymigi kiymik;
		String takim;
		boolean yakin;
		int bitis, sonraki;
	}

	private static final Map<LivingEntity, Yanma> YANMALAR = new HashMap<>();

	private Larvalar() {}

	private static JsonObject veri() {
		return LolVeri.epik().getAsJsonObject("larva");
	}

	public static List<EpikCanavar> larvalar() {
		return Collections.unmodifiableList(LARVALAR);
	}

	public static List<SaldiriKiymigi> kiymiklar() {
		return Collections.unmodifiableList(KIYMIKLAR);
	}

	public static int yuk(String takim) {
		return takim == null ? 0 : YUK.getOrDefault(takim, 0);
	}

	public static int dogacak() {
		return dogacak;
	}

	public static boolean yaniyor(LivingEntity yapi) {
		Yanma y = YANMALAR.get(yapi);
		return y != null && y.bitis > Mac.oyunSuresi();
	}

	static void kur(MinecraftServer server) {
		sifirla(server);
		VadiNoktalari n = VadiNoktalari.get(server);
		yer = n.gozcuCukuru() == null ? null : n.gozcuCukuru().konum();
		if (yer != null) dogacak = (int) Math.round(veri().get("ilk").getAsDouble() * 20);
	}

	static void sifirla(MinecraftServer server) {
		for (EpikCanavar l : LARVALAR) l.discard();
		for (SaldiriKiymigi k : KIYMIKLAR) k.discard();
		LARVALAR.clear();
		KIYMIKLAR.clear();
		SURU.clear();
		YUK.clear();
		ACLIK.clear();
		YANMALAR.clear();
		dogacak = -1;
		bitti = false;
		yer = null;
	}

	/** Testler için: yükü ayarla. */
	public static void yukVer(String takim, int yuk) {
		YUK.put(takim, yuk);
	}

	// --- Tick ------------------------------------------------------------------------------------------------

	static void tick(MinecraftServer server, int simdi) {
		JsonObject v = veri();
		if (dogacak >= 0 && simdi >= dogacak && yer != null) {
			dogacak = -1;
			dogur(server);
		}
		// Kaybolma: 14:45, savaştaysa 14:55
		if (!bitti && !LARVALAR.isEmpty()) {
			boolean savas = false;
			for (EpikCanavar l : LARVALAR) if (l.isAlive() && l.savasta()) savas = true;
			if (simdi >= v.get("savastaKaybolma").getAsDouble() * 20 || !savas && simdi >= v.get("kaybolma").getAsDouble() * 20) {
				for (EpikCanavar l : LARVALAR) l.discard();
				LARVALAR.clear();
				bitti = true;
				duyur(server, Component.translatable("sampiyonlar.larva.cekildi").withStyle(ChatFormatting.DARK_PURPLE));
			}
		}
		LARVALAR.removeIf(l -> !l.isAlive() || l.isRemoved());
		KIYMIKLAR.removeIf(k -> !k.isAlive() || k.isRemoved());
		yanmaTick(server, simdi);
	}

	private static void dogur(MinecraftServer server) {
		ServerLevel level = VadiNoktalari.seviye(server);
		JsonObject v = veri();
		int adet = v.get("adet").getAsInt();
		int seviye = Orman.ortalamaSeviye(server);
		for (int i = 0; i < adet; i++) {
			EpikCanavar c = Sampiyonlar.EPIK_LARVA.create(level, EntitySpawnReason.EVENT);
			if (c == null) continue;
			double a = Math.PI * 2 * i / adet;
			Vec3 p = yer.add(Math.cos(a) * 2.2, 0, Math.sin(a) * 2.2);
			c.snapTo(p.x, p.y, p.z, (float) Math.toDegrees(a), 0);
			c.kur("larva", p, seviye);
			level.addFreshEntity(c);
			LARVALAR.add(c);
		}
		bitti = false;
		duyur(server, Component.translatable("sampiyonlar.larva.belirdi")
				.withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	/** Testler için: larvaları hemen doğur. */
	public static void dogurTest(MinecraftServer server) {
		VadiNoktalari n = VadiNoktalari.get(server);
		yer = n.gozcuCukuru() == null ? null : n.gozcuCukuru().konum();
		if (yer != null) dogur(server);
	}

	/** Larva tick'i: savaşta 12 sn'de bir sürü. */
	static void tick(EpikCanavar l, ServerLevel level) {
		int simdi = Mac.oyunSuresi();
		if (!l.savasta()) {
			SURU.remove(l.getUUID());
			return;
		}
		Integer son = SURU.get(l.getUUID());
		if (son != null && simdi - son < veri().get("suruAraligi").getAsDouble() * 20) return;
		SURU.put(l.getUUID(), simdi);
		int n = veri().get("suruAdet").getAsInt();
		for (int i = 0; i < n; i++) {
			EpikCanavar k = Sampiyonlar.EPIK_KIYMIK.create(level, EntitySpawnReason.EVENT);
			if (k == null) continue;
			Vec3 p = l.position().add(level.getRandom().nextGaussian() * 0.8, 0.2, level.getRandom().nextGaussian() * 0.8);
			k.snapTo(p.x, p.y, p.z, 0, 0);
			k.kur("kiymik", p, l.seviye());
			level.addFreshEntity(k);
		}
		level.playSound(null, l.getX(), l.getY(), l.getZ(), SoundEvents.SILVERFISH_AMBIENT, SoundSource.HOSTILE, 1.0F, 0.6F);
	}

	/** Larva vuruldu (savaş başladı). */
	static void vuruldu(EpikCanavar l) {}

	/** Larva öldü: ödül, takıma yük, kalanlara Savunma. */
	static void oldu(EpikCanavar l, DamageSource kaynak) {
		LARVALAR.remove(l);
		SURU.remove(l.getUUID());
		MinecraftServer server = ((ServerLevel) l.level()).getServer();
		JsonObject v = veri();
		// Savunma: kalanlar iyileşir, sonra 10 sn'de iyileştikleri kadar kendilerini yer (öldürmez)
		JsonObject s = v.getAsJsonObject("savunma");
		for (EpikCanavar o : new ArrayList<>(LARVALAR)) {
			if (!o.isAlive()) continue;
			double iyi = o.getMaxHealth() * s.get("enFazla").getAsDouble() + (o.getMaxHealth() - o.getHealth()) * s.get("eksik").getAsDouble();
			double yeni = o.getHealth() + iyi;
			if (yeni > o.getMaxHealth()) o.setAbsorptionAmount((float) (o.getAbsorptionAmount() + yeni - o.getMaxHealth()));
			o.setHealth((float) Math.min(o.getMaxHealth(), yeni));
			((ServerLevel) o.level()).sendParticles(ParticleTypes.HEART, o.getX(), o.getY() + 1, o.getZ(), 4, 0.4, 0.3, 0.4, 0);
			int sure = (int) Math.round(s.get("sure").getAsDouble() * 20);
			for (int t = 20; t <= sure; t += 20) {
				EpikIsler.sonra(t, () -> {
					if (!o.isAlive()) return;
					double miktar = Math.min(iyi * 20 / sure, o.getHealth() + o.getAbsorptionAmount() - 1);
					if (miktar > 0) o.ozel(() -> Hasar.birimden(o, o, miktar, Hasar.Tur.GERCEK));
				});
			}
		}
		if (Mac.asama() != Mac.Asama.OYUN || !(kaynak.getEntity() instanceof ServerPlayer p) || !Mac.katilimciMi(p)) return;
		String takim = Takimlar.takimi(p);
		Dukkan.altinVer(p, v.get("altin").getAsInt(), Dukkan.bas(l));
		Mac.canavarCs(p, v);
		double r = LolVeri.blok(v.get("tpMenzil").getAsDouble());
		for (ServerPlayer d : Mac.yasayanDostlar(server, takim)) {
			if (d.distanceTo(l) > r && d != p) continue;
			PlayerState ps = AbilityManager.durum(d);
			if (ps != null && ps.statlar != null) StatMotoru.tpVer(d, ps.statlar, v.get("tp").getAsInt());
		}
		int enFazla = v.getAsJsonObject("dokunus").get("enFazla").getAsInt();
		int yuk = Math.min(enFazla, YUK.getOrDefault(takim, 0) + 1);
		YUK.put(takim, yuk);
		Takimlar.duyurGoreli(server, takim, dost -> Component.translatable(dost ? "sampiyonlar.larva.kesti.dost" : "sampiyonlar.larva.kesti.rakip", yuk, enFazla,
				yuk >= v.getAsJsonObject("aclik").get("yuk").getAsInt() ? Component.translatable("sampiyonlar.larva.aclik") : "")
				.withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	// --- Larva Dokunuşu / Açlığı -------------------------------------------------------------------------------

	/** Her hasar olayı (Mac.hasarKaydi): yapıya ek olmayan hasar → yanma; Açlık → kıymık. */
	static void hasar(LivingEntity kurban, DamageSource kaynak) {
		if (Mac.asama() != Mac.Asama.OYUN || !(kurban instanceof Yapi) || Hasar.procAktif() || !kurban.isAlive()) return;
		Entity s = kaynak.getEntity();
		String takim;
		ServerPlayer p = null;
		SaldiriKiymigi k = null;
		if (s instanceof ServerPlayer sp && Mac.katilimciMi(sp)) {
			p = sp;
			takim = Takimlar.takimi(sp);
		} else if (s instanceof SaldiriKiymigi sk) {
			k = sk;
			takim = sk.takim();
		} else {
			return;
		}
		int yuk = yuk(takim);
		if (yuk <= 0) return;
		JsonObject d = veri().getAsJsonObject("dokunus");
		int simdi = Mac.oyunSuresi();
		Yanma y = YANMALAR.get(kurban);
		if (y == null || y.bitis <= simdi) {
			y = new Yanma();
			y.sonraki = simdi + (int) Math.round(d.get("ara").getAsDouble() * 20);
			YANMALAR.put(kurban, y);
		}
		y.takim = takim;
		y.sahip = p != null ? p.getUUID() : k.sahip;
		y.kiymik = k;
		Statlar st = p == null ? null : Hasar.statlar(p);
		y.yakin = st == null || st.menzilBlok() < LolVeri.blok(300);
		y.bitis = simdi + (int) Math.round(d.get("sure").getAsDouble() * 20);
		// Larva Açlığı: yapıyla savaşta 15 sn'de bir kıymık
		JsonObject a = veri().getAsJsonObject("aclik");
		if (p != null && yuk >= a.get("yuk").getAsInt() && ACLIK.getOrDefault(p.getUUID(), 0) <= simdi) {
			ACLIK.put(p.getUUID(), simdi + (int) Math.round(a.get("bekleme").getAsDouble() * 20));
			kiymikCagir(p, kurban);
		}
	}

	private static void yanmaTick(MinecraftServer server, int simdi) {
		if (YANMALAR.isEmpty()) return;
		JsonObject d = veri().getAsJsonObject("dokunus");
		int ara = (int) Math.round(d.get("ara").getAsDouble() * 20);
		for (var it = YANMALAR.entrySet().iterator(); it.hasNext();) {
			var en = it.next();
			LivingEntity yapi = en.getKey();
			Yanma y = en.getValue();
			if (!yapi.isAlive() || y.bitis < simdi) {
				it.remove();
				continue;
			}
			if (simdi < y.sonraki) continue;
			y.sonraki = simdi + ara;
			int yuk = yuk(y.takim);
			if (yuk <= 0) continue;
			double hasar = d.getAsJsonArray(y.yakin ? "yakin" : "menzilli").get(Math.min(yuk, 3) - 1).getAsDouble();
			((ServerLevel) yapi.level()).sendParticles(ParticleTypes.WITCH, yapi.getX(), yapi.getY() + yapi.getBbHeight() * 0.5, yapi.getZ(),
					3, yapi.getBbWidth() / 3, yapi.getBbHeight() / 3, yapi.getBbWidth() / 3, 0);
			ServerPlayer p = y.sahip == null ? null : server.getPlayerList().getPlayer(y.sahip);
			if (p != null && Mac.katilimciMi(p) && !Mac.oluMu(p)) {
				Hasar.proc(() -> Hasar.ver(p, yapi, hasar, Hasar.Tur.GERCEK, true));
			} else if (y.kiymik != null && y.kiymik.isAlive()) {
				gercekYapiHasari(y.kiymik, yapi, hasar);
			}
		}
	}

	/** Minyon kaynaklı gerçek hasar (yapının zırhı atlanır). */
	static void gercekYapiHasari(Minyon m, LivingEntity yapi, double hasar) {
		Hasar.proc(() -> {
			if (yapi instanceof VadiYapisi v) v.minyonVurdu(m, hasar * (100 + v.zirh()) / 100);
			else if (yapi instanceof Nexus x) x.minyonVurdu(m, hasar);
		});
	}

	/** Larva Açlığı: oyuncunun yanında dost kıymık; en yakın koridordan rakip yapıya yürür. */
	static SaldiriKiymigi kiymikCagir(ServerPlayer p, LivingEntity hedefYapi) {
		MinecraftServer server = p.level().getServer();
		SaldiriKiymigi k = koridoraDogur(server, Sampiyonlar.LARVA_KIYMIGI, Takimlar.takimi(p), p.position());
		if (k == null) return null;
		k.sahip = p.getUUID();
		k.kiymikKur();
		KIYMIKLAR.add(k);
		((ServerLevel) p.level()).sendParticles(ParticleTypes.PORTAL, k.getX(), k.getY() + 0.5, k.getZ(), 20, 0.3, 0.3, 0.3, 0.2);
		return k;
	}

	/** Gözcü binicisi yapıya çarptı: o noktada sahibin takımına kıymık (en yakın rakip yapıya yürür). */
	static SaldiriKiymigi kiymikDogur(ServerPlayer sahip, Vec3 yer) {
		MinecraftServer server = sahip.level().getServer();
		SaldiriKiymigi k = koridoraDogur(server, Sampiyonlar.LARVA_KIYMIGI, Takimlar.takimi(sahip), yer);
		if (k == null) return null;
		k.sahip = sahip.getUUID();
		k.kiymikKur();
		KIYMIKLAR.add(k);
		return k;
	}

	static void kiymikOldu(SaldiriKiymigi k) {
		KIYMIKLAR.remove(k);
	}

	/** Testler için: oyuncu için kıymık çağır. */
	public static SaldiriKiymigi kiymikCagirTest(ServerPlayer p) {
		return kiymikCagir(p, null);
	}

	/**
	 * Bir Minyon alt sınıfını {@code yer}e en yakın koridorda doğurur (takımın yönünde; yol oradan devam eder). Minyon
	 * listesine girmez (dalga sayısı etkilenmez).
	 */
	static <T extends Minyon> T koridoraDogur(MinecraftServer server, EntityType<T> tip, String takim, Vec3 yer) {
		String enIyi = enYakinKoridor(server, yer);
		if (enIyi == null) return null;
		List<Vec3> yol = takimYolu(server, enIyi, takim);
		ServerLevel level = VadiNoktalari.seviye(server);
		T m = tip.create(level, EntitySpawnReason.EVENT);
		if (m == null) return null;
		double y = VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(yer.x), (int) Math.floor(yer.z));
		m.snapTo(yer.x, Math.min(y, yer.y + 2), yer.z, 0, 0);
		m.kur(Minyon.Tur.YAKIN, takim, yol, Minyonlar.yukseltme(Mac.oyunSuresi() / 20.0), Mac.oyunSuresi() / 20.0);
		m.koridor = enIyi;
		m.yolaYerles(yol); // koridorun ortasında doğduysa oradan ileri (kendi üssüne geri yürümez)
		m.seviyeAyarla(Minyonlar.takimSeviyesi(server, takim));
		level.addFreshEntity(m);
		server.getScoreboard().addPlayerToTeam(m.getScoreboardName(), Takimlar.takim(server.getScoreboard(), takim));
		return m;
	}

	/** {@code yer}e en yakın koridor ("ust", "orta", "alt"); harita noktaları yoksa null. */
	static String enYakinKoridor(MinecraftServer server, Vec3 yer) {
		VadiNoktalari n = VadiNoktalari.get(server);
		String enIyi = null;
		double enAz = Double.MAX_VALUE;
		for (String k : new String[] {"ust", "orta", "alt"}) {
			List<Vec3> yol = n.koridor(k);
			for (int i = 0; i + 1 < yol.size(); i++) {
				double u = BaronKiti.cizgiUzaklik(yer, yol.get(i), EjderBolgesi.yatay(yol.get(i + 1).subtract(yol.get(i))),
						Math.sqrt(sq(yol.get(i + 1).x - yol.get(i).x) + sq(yol.get(i + 1).z - yol.get(i).z)));
				if (u < enAz) {
					enAz = u;
					enIyi = k;
				}
			}
		}
		return enIyi;
	}

	/** Koridorun {@code takim} için yolu (kendi nexusundan rakibe). */
	static List<Vec3> takimYolu(MinecraftServer server, String koridor, String takim) {
		List<Vec3> yol = new ArrayList<>(VadiNoktalari.get(server).koridor(koridor));
		if (Takimlar.KIRMIZI.equals(takim)) Collections.reverse(yol);
		return yol;
	}

	private static double sq(double x) {
		return x * x;
	}

	private static void duyur(MinecraftServer server, Component c) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(c);
	}
}
