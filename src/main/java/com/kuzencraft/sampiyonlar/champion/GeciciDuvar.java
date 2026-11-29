package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Süreli arazi (LoL'de yetenekle oluşan geçilmez arazi: Sancak Prensi'nin Kıyamet halkası; ileride buz duvarı, sütun vb.).
 * Gerçek bloklar koyar (hareketi iki tarafta da Minecraft'ın kendisi engeller), süre bitince ya da {@link #kir} ile eski
 * hâline döndürür. Yalnız boş/değiştirilebilir yerlere (hava, çimen, çiçek) konur; orada duran birim LoL'deki gibi kenara
 * itilir (halkanın içine). Maç başı/sonu ({@link MacTemizligi}) ve sunucu kapanırken hepsi hemen geri alınır; Vadi haritasında
 * {@code HaritaOnarim} de değişen bölümleri maç başında onarır.
 */
public final class GeciciDuvar {
	private GeciciDuvar() {}

	private static final int BAYRAK = Block.UPDATE_CLIENTS;

	/** Bir yetenekle konmuş blok kümesi. */
	public static final class Duvar {
		final ServerLevel level;
		final BlockState blok;
		final Map<BlockPos, BlockState> eskiler = new LinkedHashMap<>();
		long bitis;
		final int kimlik;

		Duvar(ServerLevel level, BlockState blok, long bitis, int kimlik) {
			this.level = level;
			this.blok = blok;
			this.bitis = bitis;
			this.kimlik = kimlik;
		}

		public int blokSayisi() {
			return eskiler.size();
		}

		public boolean bittiMi() {
			return eskiler.isEmpty();
		}
	}

	private static final List<Duvar> AKTIF = new ArrayList<>();
	private static int sonKimlik;

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(GeciciDuvar::tick);
		// Geçici arazi kırılamaz (hayatta kalmada kalsit eşyası kazanılmasın; süre bitince zaten kalkar)
		net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register((level, oyuncu, pos, durum, be) ->
				!(level instanceof ServerLevel sl && duvarMi(sl, pos)));
	}

	/**
	 * Halka biçimli arazi: merkez çevresinde {@code yaricap} uzaklıkta, {@code yukseklik} blok boyunda.
	 * @param ic halkanın içi (itilenler buraya doğru, LoL'deki "kenara itilme")
	 * @return duvar (hiç blok konamadıysa da döner; {@link Duvar#blokSayisi} 0)
	 */
	public static Duvar halka(ServerLevel level, Vec3 merkez, double yaricap, int yukseklik, BlockState blok, int sure) {
		List<BlockPos> yerler = new ArrayList<>();
		int n = Math.max(8, (int) Math.ceil(2 * Math.PI * yaricap * 1.5));
		int tabanY = (int) Math.floor(merkez.y + 1.0E-3);
		for (int i = 0; i < n; i++) {
			double a = 2 * Math.PI * i / n;
			int x = (int) Math.floor(merkez.x + Math.cos(a) * yaricap);
			int z = (int) Math.floor(merkez.z + Math.sin(a) * yaricap);
			// Zemin: merkezin seviyesinden aşağı/yukarı 3 blok içinde yürünebilir yüzey
			Vec3 zemin = Hedefleme.zemin(level, new Vec3(x + 0.5, tabanY + 0.5, z + 0.5), 3, 4);
			int y0 = zemin != null ? (int) Math.floor(zemin.y + 1.0E-3) : tabanY;
			for (int dy = 0; dy < yukseklik; dy++) {
				BlockPos p = new BlockPos(x, y0 + dy, z);
				if (!yerler.contains(p)) yerler.add(p);
			}
		}
		return koy(level, yerler, blok, sure, merkez);
	}

	/**
	 * Verilen yerlere blok koyar ({@code sure} tick). Dolu (değiştirilemez) yerler atlanır.
	 * @param itmeMerkezi bloğun yerinde duran canlılar bu noktaya doğru dışarı itilir (null: itilmez)
	 */
	public static Duvar koy(ServerLevel level, List<BlockPos> yerler, BlockState blok, int sure, Vec3 itmeMerkezi) {
		Duvar d = new Duvar(level, blok, level.getGameTime() + sure, ++sonKimlik);
		for (BlockPos p : yerler) {
			BlockState eski = level.getBlockState(p);
			if (!eski.canBeReplaced() || !eski.getFluidState().isEmpty() || sahipli(p)) continue;
			if (itmeMerkezi != null) kenaraIt(level, p, itmeMerkezi);
			d.eskiler.put(p.immutable(), eski);
			level.setBlock(p, blok, BAYRAK);
		}
		if (!d.eskiler.isEmpty()) AKTIF.add(d);
		return d;
	}

	/** Bloğun içinde kalacak canlıyı merkeze doğru bloğun dışına taşır. */
	private static void kenaraIt(ServerLevel level, BlockPos p, Vec3 merkez) {
		AABB kutu = new AABB(p);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, kutu, LivingEntity::isAlive)) {
			Vec3 fark = new Vec3(merkez.x - e.getX(), 0, merkez.z - e.getZ());
			if (fark.lengthSqr() < 1.0E-4) continue;
			Vec3 yeni = e.position().add(fark.normalize().scale(1.2 + e.getBbWidth() / 2));
			Hareket.yerlestir(e, new Vec3(yeni.x, e.getY(), yeni.z));
		}
	}

	private static boolean sahipli(BlockPos p) {
		for (Duvar d : AKTIF) if (d.eskiler.containsKey(p)) return true;
		return false;
	}

	/** Duvarı hemen yıkar (blokları eski hâline döndürür). */
	public static void kir(Duvar d) {
		if (d == null) return;
		geriAl(d);
		AKTIF.remove(d);
	}

	private static void geriAl(Duvar d) {
		for (var g : d.eskiler.entrySet()) {
			// Arada başka bir şey değiştirdiyse (yapı yıkımı, onarım) dokunma
			if (d.level.getBlockState(g.getKey()) == d.blok) d.level.setBlock(g.getKey(), g.getValue(), BAYRAK);
		}
		d.eskiler.clear();
	}

	/** Bu konum aktif bir geçici duvarın bloğu mu? */
	public static boolean duvarMi(ServerLevel level, BlockPos p) {
		for (Duvar d : AKTIF) if (d.level == level && d.eskiler.containsKey(p)) return true;
		return false;
	}

	public static int aktifSayisi() {
		return AKTIF.size();
	}

	private static void tick(MinecraftServer server) {
		if (AKTIF.isEmpty()) return;
		for (Iterator<Duvar> it = AKTIF.iterator(); it.hasNext();) {
			Duvar d = it.next();
			if (d.level.getGameTime() < d.bitis) continue;
			geriAl(d);
			it.remove();
		}
	}

	/** Maç başı/sonu ve sunucu kapanışı: bütün geçici bloklar eski hâline döner. */
	public static void hepsiniTemizle(MinecraftServer server) {
		for (Duvar d : AKTIF) geriAl(d);
		AKTIF.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("GeciciDuvar", com.kuzencraft.sampiyonlar.mac.MacDurumu.NORMAL, b -> hepsiniTemizle(b.server()), b -> hepsiniTemizle(b.server()), b -> hepsiniTemizle(b.server())); } // sıfırlama defteri: bloklar eski hâline döner
}
