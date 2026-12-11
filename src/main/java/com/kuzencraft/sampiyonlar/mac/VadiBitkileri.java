package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Standart Vadi'nin bitkileri (LoL wiki Blast Cone, Honeyfruit; değerler {@code orman.bitkiler}). Bitki bir çiçek bloğudur:
 * vurmak (sol tık) ya da sağ tıklamak onu patlatır, iki takım da kullanabilir.
 * <ul>
 *   <li><b>Patlangaç</b> (8 yer, dörtte bir orman başına iç + dış): patlayınca çevresindeki şampiyon ve minyonları
 *       (patlatan dahil) bitkiden uzağa, duvarların üstünden savurur. Rakibin patlattığı savurma havaya kaldırmadır
 *       ({@link KitleKontrol#havayaKaldir}: büyü kalkanı ve bağışıklık engeller), dostunki değil. Kimya bölgesinde yarıçap 2 katı.</li>
 *   <li><b>Bal meyvesi</b> (hazır haritada nehrin iki yarısında 6'şar yer, nehir duvarlarının dibinde): 5 meyve düşürür;
 *       yiyen iyileşir, mana kazanır, 0.25 sn yavaşlar ({@link KimyaBitkileri#ye(ServerPlayer, boolean)}; Kimya bölgesinde
 *       yavaşlama yerine kalkan). Nehrin yarısında süre doldukça yeni meyve doğar, en çok 2; ilk meyve çukura yakın iki
 *       yerden birinde, her doğuşta koridora doğru bir yer daha açılır (wiki: çukurun yanında başlar, zamanla koridorlara yaklaşır).</li>
 * </ul>
 * Hazır Vadi haritasında yerler LoL'ün kendi harita verisinden ({@link #vadiYerleri}); başka haritada kamplara ve çukurlara
 * göre hesaplanır. Kimya bölgesinin ek bitkileri {@link KimyaBitkileri}'de. TAHMİN: savrulma yayı, iç/dış ayrımı, açılma hızı.
 */
public final class VadiBitkileri {
	private VadiBitkileri() {}

	public enum Tur { PATLANGAC, BAL, KESIF }

	/** Bir bitki yeri. {@code buyume}: doğacağı oyun tick'i (-1 = olgun, sahada). Bal meyvesi yerleri ayrıca nehir yarısına bağlı. */
	public static final class Bitki {
		public final Tur tur;
		public final BlockPos yer;
		/** Patlangaç: iç yer mi (ilk doğma ve yeniden doğma süreleri farklı). Bal meyvesi: nehir yarısı ("ust"/"alt"). */
		public final boolean ic;
		public final String nehir;
		/** Bal meyvesi: nehir yarısında çukura yakınlık sırası (0 = en yakın); {@code sira - 1} doğuştan sonra açılır. */
		public int sira;
		int buyume;

		Bitki(Tur tur, BlockPos yer, boolean ic, String nehir, int buyume) {
			this.tur = tur;
			this.yer = yer;
			this.ic = ic;
			this.nehir = nehir;
			this.buyume = buyume;
		}

		public boolean olgun() {
			return buyume < 0;
		}
	}

	private static final List<Bitki> BITKILER = new ArrayList<>();
	private static final List<KimyaBitkileri.Meyve> MEYVELER = new ArrayList<>();
	/** Nehir yarısı → bir sonraki bal meyvesinin doğacağı tick. */
	private static final Map<String, Integer> NEHIR_SAATI = new HashMap<>();
	/** Nehir yarısı → o yarıda şimdiye kadar doğan bal meyvesi sayısı (doğuş yerleri çukurdan koridora ilerler). */
	private static final Map<String, Integer> NEHIR_DOGAN = new HashMap<>();
	/** Bitki koymadan önceki bloklar: maç bitince geri konur. */
	private static final Map<BlockPos, BlockState> ESKI = new HashMap<>();
	private static boolean kayitli;
	private static ServerLevel level;
	private static final DustParticleOptions BAL = new DustParticleOptions(0xFFB040, 1.3F);
	private static final DustParticleOptions MOR = new DustParticleOptions(0xB070FF, 1.2F);
	private static final DustParticleOptions MAVI = new DustParticleOptions(0x50D0FF, 1.2F);

	public static JsonObject veri() {
		return LolVeri.orman().getAsJsonObject("bitkiler");
	}

	public static List<Bitki> bitkiler() {
		return Collections.unmodifiableList(BITKILER);
	}

	public static List<KimyaBitkileri.Meyve> meyveler() {
		return Collections.unmodifiableList(MEYVELER);
	}

	private static int rastgele(JsonArray a) {
		double sn = a.get(0).getAsDouble() + (level == null ? 0 : level.getRandom().nextDouble()) * (a.get(1).getAsDouble() - a.get(0).getAsDouble());
		return (int) Math.round(sn * 20);
	}

	// --- Kurulum ---------------------------------------------------------------------------------------------

	/** Maç başı: bitki yerlerini hesapla (hepsi daha doğmamış, ilk doğma süreleriyle). Nehirsiz haritada bitki yok. */
	public static void kur(MinecraftServer server) {
		kaydet();
		sifirla(server);
		level = VadiNoktalari.seviye(server);
		VadiNoktalari n = VadiNoktalari.get(server);
		VadiNoktalari.Us ejder = n.ejderCukuru(), baron = n.baronCukuru();
		if (level == null || ejder == null || baron == null) {
			level = null;
			return;
		}
		JsonObject v = veri(), pt = v.getAsJsonObject("patlangac"), bal = v.getAsJsonObject("balMeyvesi"), kesif = v.getAsJsonObject("kesifCicegi");
		if (n.vadiMi() && HaritaTanimi.hazir().bitkiler() != null) {
			vadiYerleri(pt, kesif, n.yerlesim(), HaritaTanimi.hazir().bitkiler());
		} else {
			hesaplaYerleri(ejder, baron, pt, kesif);
		}
		// Bal meyvesi sırası: nehir yarısında çukura yakından uzağa
		int balIlk = rastgele(bal.getAsJsonArray("ilk"));
		for (VadiNoktalari.Us cukur : new VadiNoktalari.Us[] {ejder, baron}) {
			String ad = cukur == ejder ? "alt" : "ust";
			List<Bitki> yari = new ArrayList<>();
			for (Bitki b : BITKILER) if (b.tur == Tur.BAL && ad.equals(b.nehir)) yari.add(b);
			yari.sort(java.util.Comparator.comparingDouble(b -> b.yer.distToCenterSqr(cukur.x, cukur.y, cukur.z)));
			for (int i = 0; i < yari.size(); i++) yari.get(i).sira = i;
			NEHIR_SAATI.put(ad, balIlk);
			NEHIR_DOGAN.put(ad, 0);
		}
	}

	/**
	 * Hazır Vadi haritası: bitki yerleri setin harita tanımında ({@link HaritaTanimi#bitkiler}). SR'de LoL'ün kendi harita
	 * verisindeki bitki noktaları (CommunityDragon, {@code data/maps/mapgeometry/map11/base_srx.materials.bin} →
	 * {@code Chunks/Plants} → {@code PlantLoc*}, 2026), docs/HARITA_DEGERLERI.md'deki dönüşümle; patlangaçlar en çok 3 blok,
	 * duvarın aynı tarafında yürünebilir bloğa kaydırıldı (savurma yayı en az bir duvarı aşıp yere iniyor; çukur yanındaki iki
	 * patlangaç oyuncuyu çukura atar). Bal meyvesi: nehir yarısı başına 6 öbek, öbek merkezi en yakın nehir bloğuna oturur.
	 * İç/dış: çeyrekteki iki patlangaçtan nehre uzak olan iç (ilk 1:15), yakın olan dış (ilk 9:00) (TAHMİN; Riot verisi
	 * ayırmıyor). Noktalar yerel; {@code y} ile dünyaya çevrilir.
	 */
	private static void vadiYerleri(JsonObject pt, JsonObject kesif, com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi y, HaritaTanimi.Bitkiler b) {
		// Patlangaçlar: x, ayak y, z; her çeyrekte iç sonra dış (json "ic")
		for (HaritaTanimi.Patlangac p : b.patlangac) {
			ekle(Tur.PATLANGAC, y.dunyaya(p.x + 0.5, p.y, p.z + 0.5), p.y + y.ky(), p.ic, null,
					rastgele(pt.getAsJsonObject(p.ic ? "ic" : "dis").getAsJsonArray("ilk")));
		}
		// Bal meyvesi öbekleri: ust = Baron yarısı, alt = Ejderha yarısı; NEHIR_SAATI doğurur
		for (String yari : new String[] {"ust", "alt"}) {
			for (double[] m : b.bal.getOrDefault(yari, java.util.List.of())) {
				ekle(Tur.BAL, y.dunyaya(m[0], b.balY, m[1]), b.balY + y.ky(), false, yari, Integer.MAX_VALUE);
			}
		}
		// Standart Vadi Keşif Çiçekleri (8 nokta)
		if (b.kesifCicegi != null) {
			for (HaritaTanimi.KesifNoktasi k : b.kesifCicegi) {
				ekle(Tur.KESIF, y.dunyaya(k.x + 0.5, k.y, k.z + 0.5), k.y + y.ky(), false, null,
						rastgele(kesif.getAsJsonArray("ilk")));
			}
		}
	}

	/** Bilinmeyen harita (özgün Vadi): yerler kamplara ve çukurlara göre (TAHMİN). */
	private static void hesaplaYerleri(VadiNoktalari.Us ejder, VadiNoktalari.Us baron, JsonObject pt, JsonObject kesif) {
		Vec3 orta = new Vec3((ejder.x + baron.x) / 2, (ejder.y + baron.y) / 2, (ejder.z + baron.z) / 2);
		// İç patlangaçlar: her takımın kurt ve yırtıcı kampının nehre bakan yanı (dörtte bir orman başına bir)
		for (Orman.Kamp k : Orman.kamplar()) {
			if (!"kurtlar".equals(k.tur) && !"yirticilar".equals(k.tur)) continue;
			Vec3 nehre = EjderBolgesi.yatay(orta.subtract(k.merkez));
			Vec3 yan = new Vec3(-nehre.z, 0, nehre.x);
			ekle(Tur.PATLANGAC, k.merkez.add(nehre.scale(6)), k.merkez.y, true, null, rastgele(pt.getAsJsonObject("ic").getAsJsonArray("ilk")));
			ekle(Tur.KESIF, k.merkez.add(nehre.scale(9)).add(yan.scale(5)), k.merkez.y, false, null, rastgele(kesif.getAsJsonArray("ilk")));
		}
		// Dış patlangaçlar ve çukur girişi keşif çiçekleri: iki çukurun iki takım ormanına bakan yanı
		for (VadiNoktalari.Us cukur : new VadiNoktalari.Us[] {ejder, baron}) {
			Vec3 c = new Vec3(cukur.x, cukur.y, cukur.z), nehir = EjderBolgesi.yatay(orta.subtract(c)), yan = new Vec3(-nehir.z, 0, nehir.x);
			for (int s : new int[] {1, -1}) {
				ekle(Tur.PATLANGAC, c.add(yan.scale(9 * s)).add(nehir.scale(3)), cukur.y + 2, false, null, rastgele(pt.getAsJsonObject("dis").getAsJsonArray("ilk")));
				ekle(Tur.KESIF, c.add(yan.scale(13 * s)).add(nehir.scale(6)), cukur.y, false, null, rastgele(kesif.getAsJsonArray("ilk")));
			}
		}
		// Bal meyvesi: çukur ile orta arasında nehrin iki kıyısı (nehrin yarısı başına iki yer)
		for (VadiNoktalari.Us cukur : new VadiNoktalari.Us[] {ejder, baron}) {
			String ad = cukur == ejder ? "alt" : "ust";
			Vec3 c = new Vec3(cukur.x, cukur.y, cukur.z), d = orta.subtract(c);
			Vec3 yan = new Vec3(-d.z, 0, d.x).normalize();
			for (int s : new int[] {1, -1}) {
				// Nehir kıvrımlı: ekle en yakın nehir hücresini arar (kıyıya düşmesin)
				ekle(Tur.BAL, c.add(d.scale(0.32)).add(yan.scale(3 * s)), cukur.y, false, ad, Integer.MAX_VALUE); // NEHIR_SAATI doğurur
			}
		}
	}

	private static void ekle(Tur tur, Vec3 yer, double refY, boolean ic, String nehir, int buyume) {
		boolean bal = tur == Tur.BAL;
		BlockPos p = uygunYer(yer, refY, bal ? 1.5 : 4, bal, bal ? 10 : 7);
		if (p == null) { // uygun hücre yok (düz test dünyası değil, garip arazi): eski yöntem
			double y = VadiNoktalari.guvenliY(level, yer.x, refY - 4, yer.z);
			if (Math.abs(y - refY) > 4) y = VadiNoktalari.guvenliY(level, yer.x, refY + 2, yer.z);
			p = BlockPos.containing(yer.x, y, yer.z);
		}
		BITKILER.add(new Bitki(tur, p, ic, nehir, buyume));
	}

	/**
	 * {@code hedef}'e en yakın (en çok {@code yaricap} blok) bitkiye uygun hücre: duruş yüksekliği {@code refY ± tol}, kendisi
	 * ve üstündeki iki blok hava (sütun, ağaç, köprü altı değil), altı üst yüzü sağlam blok; {@code nehir} ise sütun nehir
	 * ({@link Yengecler#nehirMi}). Başka bitkinin 3 blok yakınına konmaz. Yoksa null.
	 */
	private static BlockPos uygunYer(Vec3 hedef, double refY, double tol, boolean nehir, int yaricap) {
		BlockPos en = null;
		double enD = Double.MAX_VALUE;
		int bx = (int) Math.floor(hedef.x), bz = (int) Math.floor(hedef.z);
		for (int ox = -yaricap; ox <= yaricap; ox++) {
			for (int oz = -yaricap; oz <= yaricap; oz++) {
				double d = ox * ox + oz * oz;
				if (d >= enD || d > yaricap * yaricap) continue;
				double x = bx + ox + 0.5, z = bz + oz + 0.5;
				double y = VadiNoktalari.guvenliY(level, x, refY - tol - 1, z);
				if (Math.abs(y - refY) > tol) continue;
				BlockPos p = BlockPos.containing(x, y, z);
				if (!level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir() || !level.getBlockState(p.above(2)).isAir()) continue;
				if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)) continue;
				if (nehir && !Yengecler.nehirMi(level, x, z, y)) continue;
				boolean yakin = false;
				for (Bitki b : BITKILER) yakin |= b.yer.distSqr(p) < 9;
				if (yakin) continue;
				en = p;
				enD = d;
			}
		}
		return en;
	}

	private static void koy(BlockPos p, BlockState s) {
		ESKI.putIfAbsent(p.immutable(), level.getBlockState(p));
		level.setBlock(p, s, Block.UPDATE_CLIENTS);
	}

	private static void dik(Bitki b) {
		b.buyume = -1;
		Block cicek = b.tur == Tur.BAL ? Blocks.TORCHFLOWER : b.tur == Tur.KESIF ? Blocks.CORNFLOWER : Blocks.ALLIUM;
		koy(b.yer, cicek.defaultBlockState());
		Vec3 m = Vec3.atBottomCenterOf(b.yer);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, m.x, m.y + 0.5, m.z, 6, 0.3, 0.3, 0.3, 0);
	}

	/** Maç sonu/başı: bloklar geri, liste boş. */
	public static void sifirla(MinecraftServer server) {
		if (level != null) {
			for (var en : ESKI.entrySet()) level.setBlock(en.getKey(), en.getValue(), Block.UPDATE_CLIENTS);
		}
		ESKI.clear();
		BITKILER.clear();
		MEYVELER.clear();
		NEHIR_SAATI.clear();
		NEHIR_DOGAN.clear();
		level = null;
	}

	private static void kaydet() {
		if (kayitli) return;
		kayitli = true;
		AttackBlockCallback.EVENT.register((oyuncu, lv, el, pos, yon) -> {
			if (oyuncu instanceof ServerPlayer p && tetikle(p, pos)) return InteractionResult.SUCCESS;
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((oyuncu, lv, el, isabet) -> {
			if (oyuncu instanceof ServerPlayer p && tetikle(p, isabet.getBlockPos())) return InteractionResult.SUCCESS;
			return InteractionResult.PASS;
		});
	}

	// --- Tetikleme -------------------------------------------------------------------------------------------

	static boolean tetikle(ServerPlayer p, BlockPos pos) {
		if (level == null || p.level() != level) return false;
		for (Bitki b : BITKILER) {
			if (b.yer.equals(pos)) {
				// Menzil: Fabric'in saldırı olayı sunucunun uzaklık denetiminden önce gelir; uzaktan (hileli istemci) patlamasın
				if (b.olgun() && Mac.katilimciMi(p) && !Mac.oluMu(p) && !p.isSpectator() && p.isWithinBlockInteractionRange(pos, 1.0)) patlat(p, b);
				return b.olgun() || ESKI.containsKey(pos);
			}
		}
		return false;
	}

	private static boolean kimya() {
		return "kimya".equals(EjderBolgesi.element());
	}

	/** Testler için de: oyuncu bitkiyi patlatır. */
	public static void patlat(ServerPlayer p, Bitki b) {
		if (!b.olgun() || level == null) return;
		JsonObject v = veri();
		int simdi = Mac.oyunSuresi();
		Vec3 m = Vec3.atBottomCenterOf(b.yer);
		level.setBlock(b.yer, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
		if (b.tur == Tur.BAL) {
			b.buyume = Integer.MAX_VALUE; // yerin bir sonraki meyvesini nehir saati doğurur
			int sure = (int) Math.round(LolVeri.epik().getAsJsonObject("bolge").getAsJsonObject("kimya").getAsJsonObject("meyve").get("sure").getAsDouble() * 20);
			for (Vec3 y : KimyaBitkileri.meyveDagit(level, p, m)) MEYVELER.add(new KimyaBitkileri.Meyve(y, simdi + sure));
			return;
		}
		if (b.tur == Tur.KESIF) {
			JsonObject k = v.getAsJsonObject("kesifCicegi");
			b.buyume = simdi + rastgele(k.getAsJsonArray("yeniden"));
			KimyaBitkileri.cicekEfekti(level, p, m, k, simdi, kimya());
			return;
		}
		JsonObject pt = v.getAsJsonObject("patlangac");
		b.buyume = simdi + rastgele(pt.getAsJsonObject(b.ic ? "ic" : "dis").getAsJsonArray("yeniden"));
		patlangac(p, m, pt, kimya());
	}

	/** Patlangaç: yarıçaptaki şampiyon ve minyonlar bitkiden uzağa savrulur. @return savrulan sayısı */
	public static int patlangac(ServerPlayer p, Vec3 m, JsonObject pt, boolean kimya) {
		double r = LolVeri.blok(pt.get("yaricap").getAsDouble()) * (kimya ? pt.get("kimyaCarpani").getAsDouble() : 1);
		double mesafe = LolVeri.blok(pt.get("mesafe").getAsDouble());
		double vy = pt.get("yukseklik").getAsDouble();
		// Yay: dikeyde yerçekimi 0.08 + sürtünme 0.98, yatayda havada 0.91 (canlı varlık); ilk tick varlık hâlâ yerde
		// sayılır, yatay hız zemin sürtünmesiyle (0.6 x 0.91) azalır. Başlangıç yüksekliğine dönüş süresi ve o sürede
		// gidilen yatay yol katsayısı benzetimle bulunur; yatay hız mesafeye göre seçilir.
		double y = 0, hy = vy, kat = 0, h = 1;
		int ucus = 0;
		do {
			y += hy;
			hy = (hy - 0.08) * 0.98;
			kat += h;
			h *= ucus == 0 ? 0.6 * 0.91 : 0.91;
			ucus++;
		} while (y > 0 && ucus < 100);
		double yatay = mesafe / kat;
		level.sendParticles(ParticleTypes.EXPLOSION, m.x, m.y + 0.5, m.z, 1, 0, 0, 0, 0);
		level.sendParticles(MOR, m.x, m.y + 0.5, m.z, 30, r * 0.4, 0.4, r * 0.4, 0);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 1.4F, 0.7F);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
		int savrulan = 0;
		AABB kutu = new AABB(m, m).inflate(r, 3, r);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, kutu, x -> x.isAlive() && !x.isSpectator()
				&& (x instanceof ServerPlayer || x instanceof Kukla || x instanceof Minyon))) {
			Vec3 fark = new Vec3(e.getX() - m.x, 0, e.getZ() - m.z);
			if (fark.length() > r) continue;
			if (e instanceof ServerPlayer o && (o.isCreative() || Mac.oluMu(o))) continue;
			Vec3 yon = fark.lengthSqr() < 0.04 ? EjderBolgesi.yatay(p.getLookAngle()).scale(-1) : fark.normalize();
			if (e != p && KitleKontrol.dusmanMi(p, e)) {
				// Rakibin patlattığı savurma kitle kontroldür: kalkan/bağışıklık savarsa yerinde kalır
				KitleKontrol.havayaKaldir(e, ucus, vy);
				if (!KitleKontrol.havadaMi(e)) continue;
			}
			if (Hareket.zorlaHiz(e, new Vec3(yon.x * yatay, vy, yon.z * yatay))) savrulan++;
		}
		return savrulan;
	}

	// --- Tick ------------------------------------------------------------------------------------------------

	public static void tick(MinecraftServer server, int simdi) {
		if (level == null) return;
		JsonObject bal = veri().getAsJsonObject("balMeyvesi");
		// Nehir saati: süre doldu, yarıda 2'den az meyve varsa boş yerlerden birine yeni meyve
		for (var en : NEHIR_SAATI.entrySet()) {
			if (simdi < en.getValue()) continue;
			int olgun = 0, dogan = NEHIR_DOGAN.getOrDefault(en.getKey(), 0);
			List<Bitki> bos = new ArrayList<>(), acik = new ArrayList<>();
			for (Bitki b : BITKILER) {
				if (b.tur != Tur.BAL || !en.getKey().equals(b.nehir)) continue;
				if (b.olgun()) {
					olgun++;
				} else {
					bos.add(b);
					// İlk doğuşta çukura en yakın iki yer açık, her doğuşta koridora doğru bir yer daha
					if (b.sira <= dogan + 1) acik.add(b);
				}
			}
			if (acik.isEmpty()) acik = bos;
			if (olgun < bal.get("enFazla").getAsInt() && !acik.isEmpty()) {
				dik(acik.get(level.getRandom().nextInt(acik.size())));
				NEHIR_DOGAN.put(en.getKey(), dogan + 1);
			}
			en.setValue(simdi + rastgele(bal.getAsJsonArray("yeniden")));
		}
		for (Bitki b : BITKILER) {
			if ((b.tur == Tur.PATLANGAC || b.tur == Tur.KESIF) && !b.olgun() && simdi >= b.buyume) dik(b);
			if (b.olgun() && simdi % 20 == 0) {
				Vec3 m = Vec3.atBottomCenterOf(b.yer);
				level.sendParticles(b.tur == Tur.BAL ? BAL : b.tur == Tur.KESIF ? MAVI : MOR, m.x, m.y + 0.6, m.z, 2, 0.2, 0.2, 0.2, 0);
			}
		}
		// Yerdeki meyveler
		MEYVELER.removeIf(f -> f.bitis() <= simdi);
		double r = LolVeri.blok(LolVeri.epik().getAsJsonObject("bolge").getAsJsonObject("kimya").getAsJsonObject("meyve").get("toplama").getAsDouble());
		boolean kimya = kimya();
		for (var it = MEYVELER.iterator(); it.hasNext();) {
			KimyaBitkileri.Meyve f = it.next();
			if (simdi % 5 == 0) level.sendParticles(BAL, f.yer().x, f.yer().y + 0.25, f.yer().z, 2, 0.08, 0.08, 0.08, 0);
			for (ServerPlayer p : Mac.katilimcilar(server)) {
				if (Mac.oluMu(p) || p.level() != level || p.position().distanceTo(f.yer()) > Math.max(r, 0.9)) continue;
				KimyaBitkileri.ye(p, kimya);
				it.remove();
				break;
			}
		}
	}

	static { MacDurumu.kaydet("VadiBitkileri", MacDurumu.DUNYA, null, b -> sifirla(b.server()), b -> sifirla(null)); } // sıfırlama defteri
}
