package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Ejderha bölgesi (LoL Elemental Rift): 2. ejderha ölüp 3.'nün türü belli olunca harita o türe dönüşür. Minecraft'ta
 * özgün yorum, bloklar ve parçacıklarla; değiştirilen her blok kaydedilir ve maç bitince geri konur.
 * <ul>
 *   <li>Cehennem: çukur girişinde yanık zemin, girişteki yapraklar yanar; 20 sn'de bir haritaya kor kümesi düşer (üstünden
 *       geçen şampiyon %150 hız 2 sn'de azalarak + kalıcı 1 yetenek hızı; ölünce 5'i aşan yükün yarısı yere saçılır).</li>
 *   <li>Dağ: mavi/kızıl kamp, yırtıcılar ve çukur girişi yanında kaya kümeleri (yeni duvarlar).</li>
 *   <li>Okyanus: çukurun yanında yeni çalılar, kampların yanında su birikintileri.</li>
 *   <li>Bulut: mavi/kızıl kamplar, çukur ve yırtıcılar çevresinde rüzgâr bölgesi (%20 hız, savaş dışında %35).</li>
 *   <li>Hextech: üs ↔ kurtlar / kızıl kamp (yalnız üsten) ve mavi kamp ↔ çukur arkası geçitleri.</li>
 *   <li>Kimya: {@link KimyaBitkileri} — 8 bal meyvesi (iyileştirir + sönen kalkan, yavaşlatmaz) ve 14 görüş çiçeği
 *       (açığa çıkarır, totemleri 1 cana düşürür, dostlara yöne göre %40 hız).</li>
 * </ul>
 * Baron biçimine göre çukurun çevresi de değişir ({@link #baronCukuru}). Değerler {@code epik.bolge}.
 */
public final class EjderBolgesi {
	/** Değiştirilen bloklar → eski hâlleri (maç sonunda geri konur; çökmeye karşı dünya klasöründe de: {@link #DOSYA}). */
	private static final Map<BlockPos, BlockState> ESKI = new LinkedHashMap<>();
	/** {@link #ESKI}'de Baron çukuru biçiminin değiştirdiği konumlar (Baron ölünce geri konur). */
	private static final List<BlockPos> BARON = new ArrayList<>();
	/** {@link #koy} Baron çukuru içinden mi çağrılıyor? */
	private static boolean baronKaydi;
	/** {@link #ESKI} değişti, dosyaya yazılmadı. */
	private static boolean kayitKirli;
	private static final String DOSYA = "sampiyonlar_ejder_bolgesi.nbt";
	private static String element;
	private static ServerLevel level;
	/** Bulut bölgeleri, kor kümeleri, geçitler */
	private static final List<Vec3> BULUTLAR = new ArrayList<>();

	public record Kor(Vec3 konum, int bitis, int toplanabilir) {}

	private static final List<Kor> KORLAR = new ArrayList<>();
	/** oyuncu → kor yükü (kalıcı yetenek hızı) */
	private static final Map<UUID, Integer> KOR_YUKU = new HashMap<>();
	/** oyuncu → kor hızının bittiği tick */
	private static final Map<UUID, Integer> KOR_HIZI = new HashMap<>();
	private static int sonrakiKor;

	/** Geçit: giriş → çıkış (tek yönlü ise ters kaydı yok). */
	public record Gecit(Vec3 giris, Vec3 cikis) {}

	private static final List<Gecit> GECITLER = new ArrayList<>();
	/** oyuncu → {geçitte beklemeye başladığı tick, geçit indeksi} ; oyuncu → bekleme bitişi */
	private static final Map<UUID, int[]> KANAL = new HashMap<>();
	private static final Map<UUID, Integer> GECIT_BEKLEME = new HashMap<>();

	private EjderBolgesi() {}

	private static JsonObject veri() {
		return LolVeri.epik().getAsJsonObject("bolge");
	}

	public static String element() {
		return element;
	}

	public static int degisenBlok() {
		return ESKI.size();
	}

	public static List<Kor> korlar() {
		return KORLAR;
	}

	public static List<Gecit> gecitler() {
		return GECITLER;
	}

	public static List<Vec3> bulutlar() {
		return BULUTLAR;
	}

	public static int korYuku(ServerPlayer p) {
		return KOR_YUKU.getOrDefault(p.getUUID(), 0);
	}

	static void sifirla(MinecraftServer server) {
		ServerLevel l = level != null ? level : server == null ? null : VadiNoktalari.seviye(server);
		if (l != null) {
			// Ters sırayla: üst üste konanlar (iki katlı çimen) doğru sırada geri dönsün
			List<Map.Entry<BlockPos, BlockState>> l2 = new ArrayList<>(ESKI.entrySet());
			for (int i = l2.size() - 1; i >= 0; i--) l.setBlock(l2.get(i).getKey(), l2.get(i).getValue(), Block.UPDATE_CLIENTS);
		}
		boolean vardi = !ESKI.isEmpty();
		ESKI.clear();
		BARON.clear();
		if (vardi && l != null) dosyayaYaz(l.getServer());
		if (server != null) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				Statlar st = Hasar.statlar(p);
				if (st == null) continue;
				st.kaliciAyarla("yetenekHizi", "kor", 0);
				st.kaliciAyarla("hareket", "kor", 0);
				st.kaliciAyarla("hareket", "bulutBolge", 0);
			}
		}
		element = null;
		level = null;
		BULUTLAR.clear();
		KORLAR.clear();
		KOR_YUKU.clear();
		KOR_HIZI.clear();
		GECITLER.clear();
		KANAL.clear();
		GECIT_BEKLEME.clear();
		Cali.temizle();
		KimyaBitkileri.sifirla();
	}

	// --- Dönüşüm ---------------------------------------------------------------------------------------------

	/** Testler için: önceki dönüşümü geri alıp {@code el} türüne dönüştür. */
	public static void testDonustur(MinecraftServer server, String el) {
		sifirla(server);
		donustur(server, el);
	}

	/** Haritayı {@code el} türüne dönüştür (bir kez). */
	public static void donustur(MinecraftServer server, String el) {
		if (element != null || el == null) return;
		element = el;
		level = VadiNoktalari.seviye(server);
		VadiNoktalari n = VadiNoktalari.get(server);
		Vec3 cukur = n.ejderCukuru() == null ? null : n.ejderCukuru().konum();
		Vec3 orta = orta(n);
		Vec3 giris = cukur == null ? null : cukur.add(yatay(orta.subtract(cukur)).scale(LolVeri.blok(500)));
		JsonObject v = veri();
		switch (el) {
			case "cehennem" -> {
				if (giris != null) {
					int r = v.getAsJsonObject("cehennem").get("yanikYaricap").getAsInt();
					yak(giris, r);
				}
				sonrakiKor = Mac.oyunSuresi();
			}
			case "dag" -> {
				JsonObject d = v.getAsJsonObject("dag");
				for (Orman.Kamp k : Orman.kamplar()) {
					if (k.tur.equals("mavi_bekci") || k.tur.equals("kizil_diken") || k.tur.equals("yirticilar") && tarafi(n, k.merkez).equals(Takimlar.MAVI)) {
						kaya(kenar(k.merkez, orta, d.get("uzaklik").getAsDouble()), d.get("kaya").getAsInt(), d.get("yukseklik").getAsInt());
					}
				}
				if (giris != null) kaya(kenar(giris, orta, d.get("uzaklik").getAsDouble() * 0.6), d.get("kaya").getAsInt(), d.get("yukseklik").getAsInt());
			}
			case "okyanus" -> {
				JsonObject o = v.getAsJsonObject("okyanus");
				if (cukur != null) {
					for (int i = 0; i < o.get("cali").getAsInt(); i++) {
						Vec3 yan = kenar(giris, orta, 5 * (i == 0 ? 1 : -1));
						cali(yan, 2);
					}
				}
				int adet = 0, hedef = o.get("birikinti").getAsInt();
				for (Orman.Kamp k : Orman.kamplar()) {
					if (adet >= hedef) break;
					if (birikinti(kenar(k.merkez, orta, -4), o.get("birikintiYaricap").getAsInt())) adet++;
				}
			}
			case "bulut" -> {
				for (Orman.Kamp k : Orman.kamplar()) {
					if (k.tur.equals("mavi_bekci") || k.tur.equals("kizil_diken") || k.tur.equals("yirticilar")) BULUTLAR.add(k.merkez);
				}
				if (cukur != null) BULUTLAR.add(cukur);
			}
			case "hextech" -> {
				double arka = LolVeri.blok(v.getAsJsonObject("hextech").get("cukurArkasi").getAsDouble());
				for (String t : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
					VadiNoktalari.Us us = n.us(t);
					if (us == null) continue;
					Vec3 u = zeminde(us.konum());
					for (Orman.Kamp k : Orman.kamplar()) {
						if (!tarafi(n, k.merkez).equals(t)) continue;
						if (k.tur.equals("kurtlar") || k.tur.equals("kizil_diken")) GECITLER.add(new Gecit(u.add(yatay(k.merkez.subtract(u)).scale(3)), zeminde(k.merkez.add(yatay(orta.subtract(k.merkez)).scale(3)))));
						if (k.tur.equals("mavi_bekci")) {
							// Kampa en yakın epik çukur (SR'de mavinin Mavi Bekçisi Baron'a, kırmızınınki Ejderha'ya yakın; eskiden
							// takıma göre sabitti, harita tanımından bağımsız olsun diye uzaklıkla seçilir: SR'de sonuç aynı)
							VadiNoktalari.Us b = n.baronCukuru(), e = n.ejderCukuru();
							VadiNoktalari.Us c = b == null ? e : e == null ? b
									: k.merkez.distanceToSqr(b.konum()) <= k.merkez.distanceToSqr(e.konum()) ? b : e;
							if (c == null) continue;
							Vec3 arkasi = zeminde(c.konum().add(yatay(c.konum().subtract(orta)).scale(arka)));
							Vec3 kamp = zeminde(k.merkez.add(yatay(orta.subtract(k.merkez)).scale(3)));
							GECITLER.add(new Gecit(kamp, arkasi));
							GECITLER.add(new Gecit(arkasi, kamp));
						}
					}
				}
			}
			case "kimya" -> KimyaBitkileri.kur(server, level, n, orta);
			default -> {}
		}
		Cali.temizle();
		Orman.draconicYap();
		Component c = Component.translatable("sampiyonlar.ejder_bolge.donustu", Component.translatable("sampiyonlar.ejder_bolge.ad." + el),
				Component.translatable("sampiyonlar.ejder_bolge." + el)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(c);
	}

		// Bölge açıklamaları dil dosyasında: sampiyonlar.ejder_bolge.<element>

	/** Baron biçimine göre çukur: Bölgeci önüne duvar, Her Gören yana tünel. */
	static void baronCukuru(ServerLevel l, Vec3 ev, Vec3 yon, String bicim) {
		if (ev == null || ev == Vec3.ZERO || bicim == null) return;
		if (level == null) level = l;
		JsonObject b = veri().getAsJsonObject("baronCukuru");
		baronKaydi = true;
		try {
			baronCukuruDegistir(l, ev, yon, bicim, b);
		} finally {
			baronKaydi = false;
		}
		dosyayaYaz(l.getServer());
	}

	/**
	 * Baron öldü: çukurun biçim değişikliği (Bölgeci duvarı, Her Gören tüneli ve mor zemini) geri konur. Eskiden yalnız maç
	 * sonunda, bellekteki listeden geri dönüyordu; sunucu çöküp maç yarım kalınca mor zemin kalıcı oluyordu (21 Kasım maçı).
	 * Baron yeniden doğunca biçim yeniden uygulanır.
	 */
	static void baronCukuruGeriAl() {
		if (BARON.isEmpty()) return;
		ServerLevel l = level;
		for (int i = BARON.size() - 1; i >= 0; i--) {
			BlockState eski = ESKI.remove(BARON.get(i));
			if (l != null && eski != null) l.setBlock(BARON.get(i), eski, Block.UPDATE_CLIENTS);
		}
		BARON.clear();
		if (l != null) dosyayaYaz(l.getServer());
	}

	/** Testler için: Baron'un çukuruna {@code bicim}'i uygula (doğuştaki gibi). */
	public static void baronCukuruTest(EpikCanavar b, String bicim) {
		baronCukuru((ServerLevel) b.level(), b.ev, b.yon, bicim);
	}

	/** Testler için: Baron çukurunun değiştirdiği (henüz geri konmamış) blok sayısı. */
	public static int baronDegisenBlok() {
		return BARON.size();
	}

	private static void baronCukuruDegistir(ServerLevel l, Vec3 ev, Vec3 yon, String bicim, JsonObject b) {
		if (bicim.equals("bolgeci")) {
			Vec3 m = ev.add(yon.scale(LolVeri.blok(b.get("duvarUzaklik").getAsDouble())));
			Vec3 yan = new Vec3(-yon.z, 0, yon.x);
			int g = b.get("duvarGenislik").getAsInt();
			for (int i = -g / 2; i <= g / 2; i++) {
				Vec3 n = m.add(yan.scale(i));
				int y = zeminY(n);
				for (int h = 0; h < b.get("duvarYukseklik").getAsInt(); h++) {
					BlockPos p = BlockPos.containing(n.x, y + h, n.z);
					if (l.getBlockState(p).isAir()) koy(p, (h + i) % 2 == 0 ? Blocks.PURPUR_BLOCK.defaultBlockState() : Blocks.CRYING_OBSIDIAN.defaultBlockState());
				}
			}
		} else if (bicim.equals("herGoren")) {
			Vec3 yan = new Vec3(-yon.z, 0, yon.x);
			int y = (int) Math.floor(ev.y);
			for (int i = 3; i < 3 + b.get("tunelUzunluk").getAsInt(); i++) {
				for (int w = -1; w <= 1; w++) {
					Vec3 n = ev.add(yan.scale(i)).add(yon.scale(w));
					for (int h = 0; h < b.get("tunelYukseklik").getAsInt(); h++) {
						BlockPos p = BlockPos.containing(n.x, y + h, n.z);
						BlockState s = l.getBlockState(p);
						if (!s.isAir() && s.getFluidState().isEmpty() && s.getDestroySpeed(l, p) >= 0) koy(p, Blocks.AIR.defaultBlockState());
					}
					BlockPos zemin = BlockPos.containing(n.x, y - 1, n.z);
					if (!l.getBlockState(zemin).isAir()) koy(zemin, Blocks.PURPUR_BLOCK.defaultBlockState());
				}
			}
		}
	}

	// --- Tick ------------------------------------------------------------------------------------------------

	static void tick(MinecraftServer server, int simdi) {
		if (element == null || level == null) return;
		ServerLevel l = level;
		JsonObject v = veri();
		switch (element) {
			case "cehennem" -> korTick(server, l, v.getAsJsonObject("cehennem"), simdi);
			case "bulut" -> bulutTick(server, l, v.getAsJsonObject("bulut"), simdi);
			case "hextech" -> gecitTick(server, l, v.getAsJsonObject("hextech"), simdi);
			case "kimya" -> {
				if (simdi % 20 == 0) {
					for (Orman.Kamp k : Orman.kamplar()) l.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, k.merkez.x, k.merkez.y + 1.5, k.merkez.z, 6, 3, 1, 3, 0);
				}
				KimyaBitkileri.tick(server, l, simdi);
			}
			default -> {}
		}
		if (simdi % 20 == 0 && element.equals("cehennem")) {
			for (Vec3 b : yanik) l.sendParticles(ParticleTypes.SMOKE, b.x, b.y + 0.3, b.z, 1, 0.3, 0.1, 0.3, 0.01);
		}
	}

	private static final List<Vec3> yanik = new ArrayList<>();

	private static void korTick(MinecraftServer server, ServerLevel l, JsonObject k, int simdi) {
		// Yeni küme: 20 sn'de bir 2-3 kor, kampların yakınında; kaybeden takımın (altına göre) yarısında daha sık
		if (simdi >= sonrakiKor && !Orman.kamplar().isEmpty()) {
			sonrakiKor = simdi + (int) Math.round(k.get("aralik").getAsDouble() * 20);
			var adet = k.getAsJsonArray("adet");
			int n = adet.get(0).getAsInt() + l.getRandom().nextInt(adet.get(1).getAsInt() - adet.get(0).getAsInt() + 1);
			Orman.Kamp kamp = korKampi(server, l, k);
			for (int i = 0; i < n; i++) {
				Vec3 p = zeminde(kamp.merkez.add(l.getRandom().nextGaussian() * 3, 0, l.getRandom().nextGaussian() * 3));
				KORLAR.add(new Kor(p, simdi + (int) Math.round(k.get("sure").getAsDouble() * 20), simdi));
			}
		}
		KORLAR.removeIf(c -> c.bitis() <= simdi);
		double r = LolVeri.blok(k.get("toplama").getAsDouble());
		for (var it = KORLAR.iterator(); it.hasNext();) {
			Kor c = it.next();
			if (simdi % 5 == 0) l.sendParticles(ParticleTypes.FLAME, c.konum().x, c.konum().y + 0.3, c.konum().z, 2, 0.1, 0.15, 0.1, 0.01);
			if (simdi < c.toplanabilir()) continue;
			for (ServerPlayer p : Mac.katilimcilar(server)) {
				if (Mac.oluMu(p) || p.position().distanceTo(c.konum()) > r + 0.6) continue;
				korAl(p, k, simdi);
				it.remove();
				break;
			}
		}
		// Azalan hız
		int sure = (int) Math.round(k.get("hizSure").getAsDouble() * 20);
		for (var it = KOR_HIZI.entrySet().iterator(); it.hasNext();) {
			var en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			Statlar st = p == null ? null : Hasar.statlar(p);
			int kalan = en.getValue() - simdi;
			if (st != null) st.kaliciAyarla("hareket", "kor", kalan <= 0 ? 0 : k.get("hiz").getAsDouble() * kalan / sure);
			if (kalan <= 0) it.remove();
		}
	}

	/**
	 * Takım altını (cebindeki + eşyalarının değeri) daha az olan takım; eşitse null.
	 */
	public static String kaybedenTakim(MinecraftServer server) {
		double mavi = 0, kirmizi = 0;
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			Mac.Istatistik ist = Mac.istatistik(p);
			if (ist == null) continue;
			double deger = ist.altin;
			for (String e : ist.esyalar) {
				JsonObject es = e.isEmpty() ? null : LolVeri.esya(e);
				if (es != null && es.has("altin")) deger += es.get("altin").getAsDouble();
			}
			if (Takimlar.MAVI.equals(ist.takim)) mavi += deger;
			else if (Takimlar.KIRMIZI.equals(ist.takim)) kirmizi += deger;
		}
		return mavi == kirmizi ? null : mavi < kirmizi ? Takimlar.MAVI : Takimlar.KIRMIZI;
	}

	/** Kor kümesinin kampı: kaybeden takımın yarısındaki kampların ağırlığı {@code kaybedenAgirlik} kat. */
	public static Orman.Kamp korKampi(MinecraftServer server, ServerLevel l, JsonObject k) {
		String kaybeden = kaybedenTakim(server);
		VadiNoktalari n = VadiNoktalari.get(server);
		double agirlik = k.get("kaybedenAgirlik").getAsDouble();
		List<Orman.Kamp> kamplar = Orman.kamplar();
		double toplam = 0;
		double[] w = new double[kamplar.size()];
		for (int i = 0; i < w.length; i++) {
			w[i] = kaybeden != null && kaybeden.equals(tarafi(n, kamplar.get(i).merkez)) ? agirlik : 1;
			toplam += w[i];
		}
		double r = l.getRandom().nextDouble() * toplam;
		for (int i = 0; i < w.length; i++) {
			r -= w[i];
			if (r < 0) return kamplar.get(i);
		}
		return kamplar.get(w.length - 1);
	}

	/** Testler için de: oyuncu bir kor alır. */
	public static void korAl(ServerPlayer p, JsonObject k, int simdi) {
		if (k == null) k = veri().getAsJsonObject("cehennem");
		int yuk = KOR_YUKU.merge(p.getUUID(), 1, Integer::sum);
		KOR_HIZI.put(p.getUUID(), simdi + (int) Math.round(k.get("hizSure").getAsDouble() * 20));
		Statlar st = Hasar.statlar(p);
		if (st != null) {
			st.kaliciAyarla("yetenekHizi", "kor", yuk * k.get("yetenekHizi").getAsDouble());
			st.kaliciAyarla("hareket", "kor", k.get("hiz").getAsDouble());
		}
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.4F, 1.6F);
	}

	/** Şampiyon öldü: 5 kor yükünü tutar, fazlasının yarısı yere saçılır, gerisi kaybolur. */
	static void olum(ServerPlayer p) {
		Integer yuk = KOR_YUKU.get(p.getUUID());
		if (yuk == null || !"cehennem".equals(element)) return;
		JsonObject k = veri().getAsJsonObject("cehennem");
		int kalan = k.get("olumdeKalan").getAsInt();
		if (yuk <= kalan) return;
		int dusen = (int) Math.floor((yuk - kalan) * k.get("dusenOran").getAsDouble());
		KOR_YUKU.put(p.getUUID(), kalan);
		Statlar st = Hasar.statlar(p);
		if (st != null) st.kaliciAyarla("yetenekHizi", "kor", kalan * k.get("yetenekHizi").getAsDouble());
		int simdi = Mac.oyunSuresi();
		for (int i = 0; i < dusen; i++) {
			double a = Math.PI * 2 * i / Math.max(1, dusen);
			Vec3 n = zeminde(p.position().add(Math.cos(a) * 1.5, 0, Math.sin(a) * 1.5));
			KORLAR.add(new Kor(n, simdi + (int) Math.round(k.get("dusenSure").getAsDouble() * 20),
					simdi + (int) Math.round(k.get("toplamaGecikme").getAsDouble() * 20)));
		}
	}

	private static void bulutTick(MinecraftServer server, ServerLevel l, JsonObject b, int simdi) {
		double r = LolVeri.blok(b.get("yaricap").getAsDouble());
		if (simdi % 10 == 0) {
			for (Vec3 m : BULUTLAR) {
				for (int i = 0; i < 4; i++) {
					double a = l.getRandom().nextDouble() * Math.PI * 2, rr = Math.sqrt(l.getRandom().nextDouble()) * r;
					l.sendParticles(ParticleTypes.CLOUD, m.x + Math.cos(a) * rr, m.y + 0.5, m.z + Math.sin(a) * rr, 1, 0, 0.05, 0, 0.02);
				}
			}
		}
		if (simdi % 5 != 0) return;
		int savas = (int) Math.round(b.get("savasSuresi").getAsDouble() * 20);
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			Statlar st = Hasar.statlar(p);
			if (st == null) continue;
			boolean icinde = false;
			for (Vec3 m : BULUTLAR) {
				double dx = p.getX() - m.x, dz = p.getZ() - m.z;
				if (Math.sqrt(dx * dx + dz * dz) <= r && Math.abs(p.getY() - m.y) < 8) icinde = true;
			}
			double hiz = !icinde ? 0 : simdi - Epikler.sonSavas(p) > savas ? b.get("savasDisiHiz").getAsDouble() : b.get("hiz").getAsDouble();
			st.kaliciAyarla("hareket", "bulutBolge", hiz);
		}
	}

	private static void gecitTick(MinecraftServer server, ServerLevel l, JsonObject h, int simdi) {
		double r = LolVeri.blok(h.get("yaricap").getAsDouble());
		if (simdi % 5 == 0) {
			for (Gecit g : GECITLER) {
				for (int i = 0; i < 10; i++) {
					double a = Math.PI * 2 * i / 10 + simdi * 0.05;
					l.sendParticles(ParticleTypes.ELECTRIC_SPARK, g.giris().x + Math.cos(a) * r, g.giris().y + 0.2 + (i % 3) * 0.6,
							g.giris().z + Math.sin(a) * r, 1, 0, 0, 0, 0);
				}
			}
		}
		int kanal = (int) Math.round(h.get("kanal").getAsDouble() * 20);
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (Mac.oluMu(p) || GECIT_BEKLEME.getOrDefault(p.getUUID(), 0) > simdi) {
				KANAL.remove(p.getUUID());
				continue;
			}
			int bulunan = -1;
			for (int i = 0; i < GECITLER.size(); i++) {
				Vec3 g = GECITLER.get(i).giris();
				double dx = p.getX() - g.x, dz = p.getZ() - g.z;
				if (Math.sqrt(dx * dx + dz * dz) <= r + 0.3 && Math.abs(p.getY() - g.y) < 3) bulunan = i;
			}
			if (bulunan < 0) {
				KANAL.remove(p.getUUID());
				continue;
			}
			int[] k = KANAL.get(p.getUUID());
			if (k == null || k[1] != bulunan) {
				KANAL.put(p.getUUID(), new int[] {simdi, bulunan});
				p.sendOverlayMessage(Component.translatable("sampiyonlar.ejder_bolge.gecit_bekle"));
				continue;
			}
			if (simdi - k[0] < kanal) continue;
			Vec3 c = GECITLER.get(bulunan).cikis();
			l.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 30, 0.3, 0.8, 0.3, 0.1);
			p.teleportTo(c.x, c.y, c.z);
			l.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 1, c.z, 30, 0.3, 0.8, 0.3, 0.1);
			l.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 1.8F);
			KANAL.remove(p.getUUID());
			GECIT_BEKLEME.put(p.getUUID(), simdi + (int) Math.round(h.get("bekleme").getAsDouble() * 20));
		}
	}

	// --- Blok yardımcıları -------------------------------------------------------------------------------------

	static void koy(BlockPos p, BlockState s) {
		if (level == null) return;
		BlockPos k = p.immutable();
		if (!ESKI.containsKey(k)) {
			ESKI.put(k, level.getBlockState(k));
			if (baronKaydi) BARON.add(k);
		}
		level.setBlock(k, s, Block.UPDATE_CLIENTS);
		kayitKirli = true;
	}

	// --- Çökmeye karşı dosya (YapiYikimi gibi) -------------------------------------------------------------------

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(EjderBolgesi::dosyadanGeriYukle);
	}

	/** Değişiklik dosyaya yazılmadıysa yaz (Epikler.tick, saniyede bir). */
	static void kaydiYazGerekirse(MinecraftServer server) {
		if (kayitKirli && server != null) dosyayaYaz(server);
	}

	private static java.nio.file.Path dosya(MinecraftServer server) {
		return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve(DOSYA);
	}

	private static void dosyayaYaz(MinecraftServer server) {
		kayitKirli = false;
		if (server == null) return;
		java.nio.file.Path f = dosya(server);
		try {
			if (ESKI.isEmpty()) {
				java.nio.file.Files.deleteIfExists(f);
				return;
			}
			net.minecraft.nbt.ListTag liste = new net.minecraft.nbt.ListTag();
			for (var en : ESKI.entrySet()) {
				net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
				t.putInt("x", en.getKey().getX());
				t.putInt("y", en.getKey().getY());
				t.putInt("z", en.getKey().getZ());
				t.put("s", net.minecraft.nbt.NbtUtils.writeBlockState(en.getValue()));
				liste.add(t);
			}
			net.minecraft.nbt.CompoundTag kok = new net.minecraft.nbt.CompoundTag();
			kok.put("bloklar", liste);
			net.minecraft.nbt.NbtIo.writeCompressed(kok, f);
		} catch (java.io.IOException e) {
			com.kuzencraft.sampiyonlar.Sampiyonlar.LOGGER.warn("Ejderha bölgesi kaydı yazılamadı: {}", e.toString());
		}
	}

	/** Açılışta: önceki oturumdan (çökme) kalan bölge / Baron çukuru blokları varsa haritayı düzelt (ters sırayla). */
	private static void dosyadanGeriYukle(MinecraftServer server) {
		java.nio.file.Path f = dosya(server);
		if (!java.nio.file.Files.exists(f)) return;
		try {
			net.minecraft.nbt.CompoundTag kok = net.minecraft.nbt.NbtIo.readCompressed(f, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
			ServerLevel l = VadiNoktalari.seviye(server);
			var bloklar = l.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK);
			List<net.minecraft.nbt.CompoundTag> liste = kok.getListOrEmpty("bloklar").compoundStream().toList();
			for (int i = liste.size() - 1; i >= 0; i--) {
				net.minecraft.nbt.CompoundTag t = liste.get(i);
				BlockPos p = new BlockPos(t.getIntOr("x", 0), t.getIntOr("y", 0), t.getIntOr("z", 0));
				l.setBlock(p, net.minecraft.nbt.NbtUtils.readBlockState(bloklar, t.getCompoundOrEmpty("s")), Block.UPDATE_CLIENTS);
			}
			java.nio.file.Files.deleteIfExists(f);
			com.kuzencraft.sampiyonlar.Sampiyonlar.LOGGER.info("Önceki oturumdan kalan {} ejderha bölgesi / Baron çukuru bloğu geri yüklendi", liste.size());
		} catch (java.io.IOException | RuntimeException e) {
			com.kuzencraft.sampiyonlar.Sampiyonlar.LOGGER.warn("Ejderha bölgesi kaydı okunamadı: {}", e.toString());
		}
	}

	private static int zeminY(Vec3 n) {
		return VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(n.x), (int) Math.floor(n.z));
	}

	private static Vec3 zeminde(Vec3 n) {
		return level == null ? n : new Vec3(n.x, zeminY(n), n.z);
	}

	/** Cehennem: girişte yanık zemin; yapraklar yanar. */
	private static void yak(Vec3 m, int r) {
		yanik.clear();
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (dx * dx + dz * dz > r * r) continue;
				int x = (int) Math.floor(m.x) + dx, z = (int) Math.floor(m.z) + dz;
				int y = VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				BlockPos zemin = new BlockPos(x, y - 1, z);
				BlockState s = level.getBlockState(zemin);
				if (s.isSolidRender() && !s.is(Blocks.GLASS) && s.getFluidState().isEmpty()) {
					koy(zemin, (dx + dz) % 3 == 0 ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.BASALT.defaultBlockState());
					if ((dx * 7 + dz * 3) % 5 == 0) yanik.add(new Vec3(x + 0.5, y, z + 0.5));
				}
				// Yapraklar (orman duvarı) yanar
				for (int h = 0; h < 8; h++) {
					BlockPos p = new BlockPos(x, y + h, z);
					BlockState b = level.getBlockState(p);
					if (b.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) koy(p, Blocks.AIR.defaultBlockState());
				}
			}
		}
	}

	/** Dağ: kaya kümesi (yalnızca boş bloklara). */
	private static void kaya(Vec3 m, int g, int yuk) {
		int x0 = (int) Math.floor(m.x), z0 = (int) Math.floor(m.z);
		for (int dx = -g / 2; dx <= g / 2; dx++) {
			for (int dz = -g / 2; dz <= g / 2; dz++) {
				int y = VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0 + dx, z0 + dz);
				int h = yuk - (Math.abs(dx) + Math.abs(dz)) / 2;
				for (int i = 0; i < h; i++) {
					BlockPos p = new BlockPos(x0 + dx, y + i, z0 + dz);
					if (!level.getBlockState(p).isAir() || !level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
							new net.minecraft.world.phys.AABB(p)).isEmpty()) continue; // içinde biri varsa boğulmasın
					koy(p, switch ((dx * 3 + dz * 5 + i) & 3) {
						case 0 -> Blocks.ANDESITE.defaultBlockState();
						case 1 -> Blocks.COBBLESTONE.defaultBlockState();
						case 2 -> Blocks.TUFF.defaultBlockState();
						default -> Blocks.STONE.defaultBlockState();
					});
				}
			}
		}
	}

	/** Okyanus: uzun çimen kümesi (çalı). */
	private static void cali(Vec3 m, int r) {
		int x0 = (int) Math.floor(m.x), z0 = (int) Math.floor(m.z);
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				int y = VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0 + dx, z0 + dz);
				BlockPos alt = new BlockPos(x0 + dx, y, z0 + dz);
				if (!level.getBlockState(alt).isAir() || !level.getBlockState(alt.above()).isAir()) continue;
				if (!level.getBlockState(alt.below()).isSolidRender()) continue;
				koy(alt, Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
				koy(alt.above(), Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
			}
		}
	}

	/** Okyanus: su birikintisi (yalnızca dört yanı dolu zemin olan yerlere; su akmasın). */
	private static boolean birikinti(Vec3 m, int r) {
		int x0 = (int) Math.floor(m.x), z0 = (int) Math.floor(m.z);
		List<BlockPos> aday = new ArrayList<>();
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (dx * dx + dz * dz > r * r) continue;
				int y = VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0 + dx, z0 + dz);
				aday.add(new BlockPos(x0 + dx, y - 1, z0 + dz));
			}
		}
		List<BlockPos> uygun = new ArrayList<>();
		for (BlockPos p : aday) {
			if (!level.getBlockState(p).isSolidRender() || !level.getBlockState(p.above()).isAir()) continue;
			boolean kapali = true;
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos k = p.relative(d);
				if (!aday.contains(k) && !level.getBlockState(k).isSolidRender()) kapali = false;
				if (aday.contains(k) && k.getY() != p.getY()) kapali = false;
			}
			if (kapali && level.getBlockState(p.below()).isSolidRender()) uygun.add(p);
		}
		if (uygun.size() < 3) return false;
		for (BlockPos p : uygun) koy(p, Blocks.WATER.defaultBlockState());
		return true;
	}

	// --- Geometri ------------------------------------------------------------------------------------------------

	static Vec3 orta(VadiNoktalari n) {
		if (n.mavi == null || n.kirmizi == null) return Vec3.ZERO;
		return n.us(Takimlar.MAVI).konum().add(n.us(Takimlar.KIRMIZI).konum()).scale(0.5); // dünya
	}

	static Vec3 yatay(Vec3 v) {
		Vec3 d = new Vec3(v.x, 0, v.z);
		return d.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : d.normalize();
	}

	/** {@code m}'den haritanın ortasına dik yönde {@code uzak} blok yana. */
	private static Vec3 kenar(Vec3 m, Vec3 orta, double uzak) {
		Vec3 d = yatay(orta.subtract(m));
		return m.add(new Vec3(-d.z, 0, d.x).scale(uzak));
	}

	static String tarafi(VadiNoktalari n, Vec3 p) {
		if (n.mavi == null || n.kirmizi == null) return Takimlar.MAVI;
		return p.distanceToSqr(n.us(Takimlar.MAVI).konum()) <= p.distanceToSqr(n.us(Takimlar.KIRMIZI).konum()) ? Takimlar.MAVI : Takimlar.KIRMIZI;
	}

	/** Testler için: belirli bir bölgenin parçacık örneği. */
	public static DustParticleOptions renk(int rgb) {
		return new DustParticleOptions(rgb, 1.5F);
	}
}
