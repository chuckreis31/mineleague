package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Yıkılan kule / inhibitörün haritadaki taş yapısı yukarıdan aşağıya silinir (her katta taş kırılma parçacıkları ve
 * toz), sonunda yerde LoL'deki gibi bir moloz yığını kalır. Değişen her blok kaydedilir: yapı yeniden doğunca, maç
 * bitince ya da sunucu kapanırken harita eski haline döner. Kayıt dünya klasörüne de yazılır
 * ({@code sampiyonlar_yikinti.nbt}); sunucu çökerse bir sonraki açılışta geri yüklenir.
 */
public final class YapiYikimi {
	/** {@code varlik}: afiş gibi blok varlığı olan bloğun verisi (desenler; geri konurken yüklenir), yoksa null. */
	private record Blok(BlockPos pos, BlockState eski, CompoundTag varlik) {
		Blok(BlockPos pos, BlockState eski) {
			this(pos, eski, null);
		}
	}

	private static final class Yikim {
		final String anahtar;
		final ServerLevel level;
		/** Silinecek yapı blokları, yukarıdan aşağıya. */
		final List<Blok> yapi;
		/** Yere bırakılan molozun yerindeki eski bloklar. */
		final List<Blok> moloz = new ArrayList<>();
		final double x, z;
		final int zemin;
		int sira;
		int tick;
		final int katArasi;
		boolean bitti;

		Yikim(String anahtar, ServerLevel level, List<Blok> yapi, double x, double z, int zemin, int katArasi) {
			this.anahtar = anahtar;
			this.level = level;
			this.yapi = yapi;
			this.x = x;
			this.z = z;
			this.zemin = zemin;
			this.katArasi = katArasi;
		}
	}

	/**
	 * Kalıntının taban izi zeminden bu kadar blok yüksekliğe kadar görünmez engelle (bariyer) dolar (kullanıcı, 16 Kasım 2026:
	 * "kırmızının iç kulesi yıkılınca minyonlar kalıntının üstünden yürüyor"; LoL'de de kule molozu geçilmez arazidir).
	 * Moloz en çok 2 blok; 3 blok yüksek engele ne minyon ne zıplayan oyuncu çıkar, minyonun yol bulucusu etrafından dolaşır.
	 */
	static final int ENGEL_BOY = 3;
	/** Testler için: kalıntı engelini kapat (eski davranışı ölçmek için). */
	public static boolean engelKapali;
	/** Testler için: rampa arazisi ayrımını kapat (eski davranışla karşılaştırmak için; {@link #arazi}). */
	public static boolean araziKapali;
	private static final BlockState BARIYER = Blocks.BARRIER.defaultBlockState();

	/** Yapıya bitişik afişler yarıçapın bu kadar ötesine kadar yıkıma girer (blok). */
	private static final double AFIS_PAYI = 2.0;
	private static final List<Yikim> YIKIMLAR = new ArrayList<>();
	private static final String DOSYA = "sampiyonlar_yikinti.nbt";
	/** Değiştirirken komşu güncellemesi yok (meşale, kapı vb. düşmesin), eşya düşmez. */
	private static final int BAYRAK = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	private YapiYikimi() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(YapiYikimi::tick);
		ServerLifecycleEvents.SERVER_STARTED.register(YapiYikimi::dosyadanGeriYukle);
	}

	static String anahtar(String takim, String koridor, String tur) {
		return takim + "/" + koridor + "/" + tur;
	}

	/** Yapı yıkıldı: taş yapısını bul ve silinmeye başla. */
	public static void baslat(VadiYapisi y) {
		if (!(y.level() instanceof ServerLevel level)) return;
		String a = anahtar(y.takim(), y.koridor, y.tur().id);
		for (Yikim v : YIKIMLAR) if (v.anahtar.equals(a)) return;
		int[] zt = zeminTavan(level, y);
		int zemin = zt[0];
		List<Blok> yapi = bul(level, y.getX(), y.getZ(), yaricap(y), zemin, zt[1]);
		if (yapi.isEmpty()) return;
		JsonObject v = LolVeri.yapilar().getAsJsonObject("yikim");
		int katSayisi = yapi.getFirst().pos().getY() - yapi.getLast().pos().getY() + 1;
		int katArasi = Math.max(1, (int) Math.round(v.get("sure").getAsDouble() * 20 / katSayisi));
		YIKIMLAR.add(new Yikim(a, level, yapi, y.getX(), y.getZ(), zemin, katArasi));
		dosyayaYaz(level.getServer());
	}

	/**
	 * Yapının blokları: ortadaki sütundan başlayıp birbirine değen (6 yön) dolu bloklar, yatayda {@code r} yarıçap ve
	 * zeminin üstüyle sınırlı (zemin = çevresindeki en alçak yüzey; koridor tabanı silinmez). Sıvılar ve blok varlıkları
	 * (sandık vb.) dokunulmaz.
	 */
	private static List<Blok> bul(ServerLevel level, double x, double z, double r, int zemin, int tavan) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		ArrayDeque<BlockPos> kuyruk = new ArrayDeque<>();
		Set<BlockPos> gorulen = new HashSet<>();
		Map<Long, Integer> arazi = arazi(level, x, z, r, zemin);
		int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
		for (int yy = zemin; yy <= tavan; yy++) {
			BlockPos p = new BlockPos(bx, yy, bz);
			if (uygun(level, p) && !araziMi(arazi, p)) {
				kuyruk.add(p);
				gorulen.add(p);
			}
		}
		List<Blok> l = new ArrayList<>();
		while (!kuyruk.isEmpty() && l.size() < 4000) {
			BlockPos p = kuyruk.poll();
			l.add(blok(level, p));
			for (Direction d : Direction.values()) {
				m.setWithOffset(p, d);
				if (m.getY() < zemin || m.getY() > tavan) continue;
				double dx = m.getX() + 0.5 - x, dz = m.getZ() + 0.5 - z;
				// Afişler yapının dışına sarkabilir (orta inhibitör ve nexus kulelerinde merkezden 4,1-4,5 blok; KuleMenzilTest)
				double sinir = afis(level.getBlockState(m)) ? r + AFIS_PAYI : r;
				if (dx * dx + dz * dz > sinir * sinir) continue;
				BlockPos q = m.immutable();
				if (gorulen.add(q) && uygun(level, q) && !araziMi(arazi, q)) kuyruk.add(q);
			}
		}
		// Yapıya bitişik olmayan bayrak sütunları (orta inhibitör / nexus kulelerinde yarıçap dışındaki görünmez bariyerin
		// üstünde duran afiş yığını, tepesinde duvar parçası): yarıçap + pay içindeki afişlerden başlayıp onlara değen
		// bloklar da gider. Zeminden 2 blok yukarısıyla sınırlı (koridor tabanı ve kaldırım taşları kalır).
		double rb = r + AFIS_PAYI;
		int ix0 = (int) Math.floor(x - rb), ix1 = (int) Math.floor(x + rb), iz0 = (int) Math.floor(z - rb), iz1 = (int) Math.floor(z + rb);
		for (int yy = zemin + 2; yy <= tavan; yy++) for (int xx = ix0; xx <= ix1; xx++) for (int zz = iz0; zz <= iz1; zz++) {
			double dx = xx + 0.5 - x, dz = zz + 0.5 - z;
			if (dx * dx + dz * dz > rb * rb) continue;
			BlockPos p = new BlockPos(xx, yy, zz);
			if (!gorulen.contains(p) && afis(level.getBlockState(p))) {
				gorulen.add(p);
				kuyruk.add(p);
			}
		}
		while (!kuyruk.isEmpty() && l.size() < 4000) {
			BlockPos p = kuyruk.poll();
			l.add(blok(level, p));
			for (Direction d : Direction.values()) {
				m.setWithOffset(p, d);
				if (m.getY() < zemin + 2 || m.getY() > tavan) continue;
				double dx = m.getX() + 0.5 - x, dz = m.getZ() + 0.5 - z;
				if (dx * dx + dz * dz > rb * rb) continue;
				BlockPos q = m.immutable();
				if (gorulen.add(q) && uygun(level, q) && !araziMi(arazi, q)) kuyruk.add(q);
			}
		}
		// Yukarıdan aşağıya; aynı katta ortadan dışa (silinme tepeden "erir" gibi görünsün)
		l.sort(Comparator.<Blok>comparingInt(b -> -b.pos().getY()).thenComparingDouble(b -> {
			double dx = b.pos().getX() + 0.5 - x, dz = b.pos().getZ() + 0.5 - z;
			return -(dx * dx + dz * dz);
		}));
		return l;
	}

	/**
	 * Yapının çevresindeki arazi (rampa, yükselti): sütun → yer katmanının tepesi (y). Yapı "zeminin (çevredeki en alçak
	 * yüzey) üstünde kalan, ortaya değen dolu bloklar" diye bulunur; rampadaki yapıda rampanın kendisi de zeminin üstündedir
	 * ve kuleye değer: eskiden silinip kalıntı bariyeriyle doluyordu (Ar-Ge 21, Iron Vale orta inhibitör kulesi: bariyer
	 * minyon yoluna taştı, MinyonDengeTest'te 5 takılma). Arazi = yarıçapın hemen dışında zeminden yüksek duran yer
	 * katmanından (en alçak yüzeyden en az 1 blok yüksek) içeri, aynı hizada ya da 1 blok aşağı inerek izlenen sütunlar;
	 * yapı gövdesi ve basamaklı kaide yapıya doğru yükselir, izlenmez, yapıda kalır. Düz zeminde dışarıda zeminden yüksek
	 * sütun yoktur: sonuç boş, davranış eskisi gibi.
	 */
	static Map<Long, Integer> arazi(ServerLevel level, double x, double z, double r, int zemin) {
		if (araziKapali) return Map.of();
		double rd = r + 1.5;
		Map<Long, Integer> tepe = new HashMap<>();
		Map<Long, Integer> sonuc = new HashMap<>();
		ArrayDeque<int[]> kuyruk = new ArrayDeque<>();
		for (int xx = (int) Math.floor(x - rd); xx <= (int) Math.floor(x + rd); xx++) {
			for (int zz = (int) Math.floor(z - rd); zz <= (int) Math.floor(z + rd); zz++) {
				double d = Math.hypot(xx + 0.5 - x, zz + 0.5 - z);
				if (d > rd) continue;
				int g = yerTepesi(level, xx, zz, zemin);
				long a = BlockPos.asLong(xx, 0, zz);
				tepe.put(a, g);
				if (d > r && g >= zemin + 1) {
					sonuc.put(a, g);
					kuyruk.add(new int[] {xx, zz, g});
				}
			}
		}
		int[][] yon = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		while (!kuyruk.isEmpty()) {
			int[] c = kuyruk.poll();
			for (int[] d : yon) {
				int nx = c[0] + d[0], nz = c[1] + d[1];
				long a = BlockPos.asLong(nx, 0, nz);
				Integer g = tepe.get(a);
				// yalnız aynı hizada ya da 1 aşağı: rampa yapıya doğru alçalır; basamaklı kaide (SR) yapıya doğru yükselir, tırmanılmaz
				if (g == null || sonuc.containsKey(a) || g < zemin || c[2] - g < 0 || c[2] - g > 1) continue;
				sonuc.put(a, g);
				kuyruk.add(new int[] {nx, nz, g});
			}
		}
		return sonuc;
	}

	/** Sütunun yer katmanının tepesi: zeminin bir altından yukarı kesintisiz yer bloğu (çarpışmalı; bariyer, afiş, blok varlığı değil). */
	private static int yerTepesi(ServerLevel level, int x, int z, int zemin) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, zemin, z);
		int y = zemin - 1;
		while (y < zemin + 64) {
			m.setY(y + 1);
			BlockState s = level.getBlockState(m);
			if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity() || s.is(Blocks.BARRIER)
					|| s.getCollisionShape(level, m).isEmpty()) break;
			y++;
		}
		return y;
	}

	private static boolean araziMi(Map<Long, Integer> arazi, BlockPos p) {
		Integer g = arazi.get(BlockPos.asLong(p.getX(), 0, p.getZ()));
		return g != null && p.getY() <= g;
	}

	/** Testler için: yapının çevresindeki arazi sütunları (yıkımda silinmez; {@link #arazi}). */
	public static Map<Long, Integer> araziSutunlari(VadiYapisi y) {
		if (!(y.level() instanceof ServerLevel level)) return Map.of();
		int[] zt = zeminTavan(level, y);
		return arazi(level, y.getX(), y.getZ(), yaricap(y), zt[0]);
	}

	/**
	 * Silinecek blok mu: dolu, sıvısız; blok varlığı olanlardan yalnız afişler (kulenin kırmızı/siyah bayrakları —
	 * kullanıcı, 15 Kasım 2026: "kule yıkılınca bayraklar havada kalıyor"). Sandık vb. dokunulmaz.
	 */
	private static boolean uygun(ServerLevel level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		return !s.isAir() && s.getFluidState().isEmpty() && (!s.hasBlockEntity() || afis(s));
	}

	private static boolean afis(BlockState s) {
		return s.getBlock() instanceof AbstractBannerBlock;
	}

	private static Blok blok(ServerLevel level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		BlockEntity be = s.hasBlockEntity() ? level.getBlockEntity(p) : null;
		return new Blok(p, s, be == null ? null : be.saveWithFullMetadata(level.registryAccess()));
	}

	/** Blok varlığının verisini (afiş desenleri) yerine koy. */
	private static void varlikKoy(ServerLevel level, BlockPos p, BlockState s, CompoundTag varlik) {
		if (varlik == null) return;
		BlockEntity be = BlockEntity.loadStatic(p, s, varlik.copy(), level.registryAccess());
		if (be != null) level.setBlockEntity(be);
	}

	/**
	 * Testler için: yapının yıkımda silinecek blokları (yıkım başlatmadan). Kulenin bayrakları dahil mi ölçülür.
	 */
	public static List<BlockPos> yapiBloklari(VadiYapisi y) {
		if (!(y.level() instanceof ServerLevel level)) return List.of();
		int[] zt = zeminTavan(level, y);
		return bul(level, y.getX(), y.getZ(), yaricap(y), zt[0], zt[1]).stream().map(Blok::pos).toList();
	}

	static double yaricap(VadiYapisi y) {
		return y.tur().genislik / 2.0 + 1.5;
	}

	static int[] zeminTavan(ServerLevel level, VadiYapisi y) {
		int zemin = (int) Math.floor(Yapilar.zeminY(level, y.getX(), y.getZ(), yaricap(y)));
		return new int[] {zemin, zemin + (int) Math.ceil(Math.max(y.getBbHeight(), y.tur().yukseklik)) + 6};
	}

	// --- Tick: kat kat silme ----------------------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		for (Yikim v : YIKIMLAR) {
			if (v.bitti || v.level.getServer() != server) continue;
			if (v.tick++ % v.katArasi != 0) continue;
			katSil(v);
		}
	}

	private static void katSil(Yikim v) {
		ServerLevel level = v.level;
		if (v.sira >= v.yapi.size()) {
			molozBirak(v);
			v.bitti = true;
			dosyayaYaz(level.getServer());
			return;
		}
		int kat = v.yapi.get(v.sira).pos().getY();
		boolean sesli = false;
		while (v.sira < v.yapi.size() && v.yapi.get(v.sira).pos().getY() == kat) {
			Blok b = v.yapi.get(v.sira++);
			BlockPos p = b.pos();
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, b.eski()), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
					5, 0.3, 0.3, 0.3, 0.08);
			if (!sesli) {
				// Katta bir kez kırılma sesi + parçacığı (her blok için ses gürültü olur)
				level.levelEvent(null, 2001, p, Block.getId(b.eski()));
				sesli = true;
			}
			level.setBlock(p, Blocks.AIR.defaultBlockState(), BAYRAK);
		}
		// Yere çöken toz
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, v.x, v.zemin + 0.3, v.z, 3, 1.4, 0.1, 1.4, 0.01);
		level.sendParticles(ParticleTypes.POOF, v.x, kat + 0.5, v.z, 6, 1.2, 0.3, 1.2, 0.02);
		if (v.sira % 3 == 0) level.playSound(null, v.x, kat, v.z, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.4F, 0.6F);
	}

	/**
	 * LoL: yıkılan kulenin yerinde moloz kalır. Yapının taban izine (zemin katındaki blokları) ortası yüksek, kenarları
	 * seyrek bir yığın: yapının kendi taşları (tam blok olanlar) ve kırık taş/basamak karışımı.
	 */
	private static void molozBirak(Yikim v) {
		ServerLevel level = v.level;
		List<BlockState> palet = new ArrayList<>();
		Map<Block, Integer> sayac = new HashMap<>();
		for (Blok b : v.yapi) {
			if (b.eski().isCollisionShapeFullBlock(level, b.pos())) sayac.merge(b.eski().getBlock(), 1, Integer::sum);
		}
		sayac.entrySet().stream().sorted(Map.Entry.<Block, Integer>comparingByValue().reversed()).limit(3)
				.forEach(e -> palet.add(e.getKey().defaultBlockState()));
		palet.add(Blocks.COBBLESTONE.defaultBlockState());
		palet.add(Blocks.MOSSY_COBBLESTONE.defaultBlockState());
		BlockState basamak = Blocks.COBBLESTONE_SLAB.defaultBlockState();
		RandomSource rnd = RandomSource.create(v.anahtar.hashCode());
		// Taban izi: yapının sütunları (x, z)
		Map<Long, int[]> sutunlar = new LinkedHashMap<>();
		for (Blok b : v.yapi) sutunlar.putIfAbsent(BlockPos.asLong(b.pos().getX(), 0, b.pos().getZ()), new int[] {b.pos().getX(), b.pos().getZ()});
		double enUzak = 0.5;
		for (int[] s : sutunlar.values()) enUzak = Math.max(enUzak, Math.hypot(s[0] + 0.5 - v.x, s[1] + 0.5 - v.z));
		for (int[] s : sutunlar.values()) {
			double oran = Math.hypot(s[0] + 0.5 - v.x, s[1] + 0.5 - v.z) / enUzak; // 0 orta, 1 kenar
			int yukseklik = oran < 0.35 ? 2 : oran < 0.75 ? 1 : 0;
			if (yukseklik == 1 && rnd.nextFloat() < 0.25) yukseklik = 0;
			if (yukseklik == 0 && rnd.nextFloat() < 0.45) {
				molozKoy(v, new BlockPos(s[0], v.zemin, s[1]), basamak);
				continue;
			}
			for (int i = 0; i < yukseklik; i++) {
				boolean ust = i == yukseklik - 1;
				BlockState t = ust && rnd.nextFloat() < 0.4 ? basamak : palet.get(rnd.nextInt(palet.size()));
				molozKoy(v, new BlockPos(s[0], v.zemin + i, s[1]), t);
			}
		}
		// Taban izi (zemin ve bir üst kattaki yapı sütunları; havaya sarkan afişler sayılmaz) görünmez engelle kaplanır.
		// molozKoy eski bloğu (hava) kaydeder: yapı yeniden doğunca / maç başında / maç sonunda engel de kalkar.
		if (!engelKapali) {
			Set<Long> taban = new HashSet<>();
			for (Blok b : v.yapi) {
				if (b.pos().getY() > v.zemin + 1 || afis(b.eski())) continue;
				if (!taban.add(BlockPos.asLong(b.pos().getX(), 0, b.pos().getZ()))) continue;
				for (int i = 0; i < ENGEL_BOY; i++) molozKoy(v, new BlockPos(b.pos().getX(), v.zemin + i, b.pos().getZ()), BARIYER);
			}
		}
		level.playSound(null, v.x, v.zemin, v.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.6F, 0.5F);
		level.sendParticles(ParticleTypes.EXPLOSION, v.x, v.zemin + 1, v.z, 3, 1.2, 0.5, 1.2, 0);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, v.x, v.zemin + 1, v.z, 20, 2, 0.5, 2, 0.02);
	}

	private static void molozKoy(Yikim v, BlockPos p, BlockState s) {
		BlockState eski = v.level.getBlockState(p);
		if (!eski.isAir()) return;
		v.moloz.add(new Blok(p, eski));
		v.level.setBlock(p, s, BAYRAK);
	}

	// --- Geri yükleme -----------------------------------------------------------------------------------

	/** Yapı yeniden doğarken: yerindeki molozu kaldır, taş yapıyı geri koy. */
	static void geriYukle(String takim, String koridor, String tur) {
		String a = anahtar(takim, koridor, tur);
		for (int i = YIKIMLAR.size() - 1; i >= 0; i--) {
			Yikim v = YIKIMLAR.get(i);
			if (!v.anahtar.equals(a)) continue;
			geriKoy(v.level, v.moloz, v.yapi);
			YIKIMLAR.remove(i);
			dosyayaYaz(v.level.getServer());
		}
	}

	/** Maç sonu / sıfırlama / kapanış: bütün yıkıntıları geri yükle. */
	public static void hepsiniGeriYukle() {
		MinecraftServer server = null;
		for (Yikim v : YIKIMLAR) {
			geriKoy(v.level, v.moloz, v.yapi);
			server = v.level.getServer();
		}
		YIKIMLAR.clear();
		if (server != null) dosyayaYaz(server);
	}

	private static void geriKoy(ServerLevel level, List<Blok> moloz, List<Blok> yapi) {
		for (Blok b : moloz) level.setBlock(b.pos(), b.eski(), BAYRAK);
		for (int i = yapi.size() - 1; i >= 0; i--) { // aşağıdan yukarı
			Blok b = yapi.get(i);
			level.setBlock(b.pos(), b.eski(), BAYRAK);
			varlikKoy(level, b.pos(), b.eski(), b.varlik());
		}
	}

	/** Testler için: süren ya da bitmiş yıkım sayısı. */
	public static int sayi() {
		return YIKIMLAR.size();
	}

	/** Testler için: yıkımın taban izi sütunları {x, z} (yapı anahtarıyla; yoksa boş). */
	public static List<int[]> tabanIzi(String takim, String koridor, String tur) {
		String a = anahtar(takim, koridor, tur);
		List<int[]> l = new ArrayList<>();
		for (Yikim v : YIKIMLAR) {
			if (!v.anahtar.equals(a)) continue;
			Set<Long> g = new HashSet<>();
			for (Blok b : v.yapi) {
				if (b.pos().getY() > v.zemin + 1 || afis(b.eski())) continue;
				if (g.add(BlockPos.asLong(b.pos().getX(), 0, b.pos().getZ()))) l.add(new int[] {b.pos().getX(), b.pos().getZ(), v.zemin});
			}
		}
		return l;
	}

	/** Testler için: bütün yıkımlar bitti mi (moloz bırakıldı mı)? */
	public static boolean hepsiBitti() {
		for (Yikim v : YIKIMLAR) if (!v.bitti) return false;
		return true;
	}

	// --- Çökmeye karşı dosya ----------------------------------------------------------------------------

	private static Path dosya(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).resolve(DOSYA);
	}

	private static void dosyayaYaz(MinecraftServer server) {
		if (server == null) return;
		Path f = dosya(server);
		try {
			if (YIKIMLAR.isEmpty()) {
				Files.deleteIfExists(f);
				return;
			}
			ListTag liste = new ListTag();
			for (Yikim v : YIKIMLAR) {
				// Önce moloz (eski hali), sonra yapı aşağıdan yukarı: geri yüklerken bu sırayla konur
				for (Blok b : v.moloz) liste.add(blokEtiketi(b));
				for (int i = v.yapi.size() - 1; i >= 0; i--) liste.add(blokEtiketi(v.yapi.get(i)));
			}
			CompoundTag kok = new CompoundTag();
			kok.put("bloklar", liste);
			NbtIo.writeCompressed(kok, f);
		} catch (IOException e) {
			Sampiyonlar.LOGGER.warn("Yıkıntı kaydı yazılamadı: {}", e.toString());
		}
	}

	private static CompoundTag blokEtiketi(Blok b) {
		CompoundTag t = new CompoundTag();
		t.putInt("x", b.pos().getX());
		t.putInt("y", b.pos().getY());
		t.putInt("z", b.pos().getZ());
		t.put("s", NbtUtils.writeBlockState(b.eski()));
		if (b.varlik() != null) t.put("v", b.varlik());
		return t;
	}

	/** Açılışta: önceki oturumdan (çökme) kalan yıkıntı varsa haritayı düzelt. */
	private static void dosyadanGeriYukle(MinecraftServer server) {
		YIKIMLAR.clear();
		Path f = dosya(server);
		if (!Files.exists(f)) return;
		try {
			CompoundTag kok = NbtIo.readCompressed(f, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
			ServerLevel level = VadiNoktalari.seviye(server);
			var bloklar = level.registryAccess().lookupOrThrow(Registries.BLOCK);
			int[] adet = {0};
			kok.getListOrEmpty("bloklar").compoundStream().forEach(t -> {
				BlockPos p = new BlockPos(t.getIntOr("x", 0), t.getIntOr("y", 0), t.getIntOr("z", 0));
				BlockState s = NbtUtils.readBlockState(bloklar, t.getCompoundOrEmpty("s"));
				level.setBlock(p, s, BAYRAK);
				t.getCompound("v").ifPresent(v -> varlikKoy(level, p, s, v));
				adet[0]++;
			});
			Files.deleteIfExists(f);
			Sampiyonlar.LOGGER.info("Önceki oturumdan kalan {} yıkıntı bloğu geri yüklendi", adet[0]);
		} catch (IOException e) {
			Sampiyonlar.LOGGER.warn("Yıkıntı kaydı okunamadı: {}", e.toString());
		}
	}

	static { MacDurumu.kanca("YapiYikimi.engelKapali", () -> engelKapali = false); MacDurumu.kanca("YapiYikimi.araziKapali", () -> araziKapali = false); } // sıfırlama defteri: YIKIMLAR: dünya klasöründe, açılışta dosyadan
}
