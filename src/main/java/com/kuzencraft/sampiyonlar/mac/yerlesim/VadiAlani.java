package com.kuzencraft.sampiyonlar.mac.yerlesim;

import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * "Bu nokta Vadi'de mi?" sorusunun tek yeri (Ar-Ge 13 §1). Eskiden "boyut = Vadi" diye bakan denetimler buraya sorar.
 * <ul>
 *   <li><b>Ayrı Vadi boyutu</b> ({@code sampiyonlar:vadi}): boyutun her noktası içinde, yerleşim {@link VadiYerlesimi#AYRI_BOYUT}
 *       (köken 0). Haritanın hangi dünyaya işaretli olduğundan bağımsız: davranış eskisiyle bit bit aynı.</li>
 *   <li><b>Gerçek dünyaya yerleştirilmiş Vadi</b> ({@link VadiNoktalari#yerlestirildi}): yalnız o dünyada,
 *       {@link VadiYerlesimi#alan()} kutusunun içindeki <b>maske</b> sütunları ({@link VadiYerlesimi#maskede}: haritanın
 *       gerçek dış hattı; boş köşeler ve süs halkası Vadi değil).</li>
 *   <li>Eski, elle ana dünyaya işaretlenmiş harita: alan yok (hiçbir yer içinde değil; eskisi gibi).</li>
 * </ul>
 * Aynı API iki tarafta: sunucuda etkin yerleşim {@link VadiNoktalari}'den ({@link #sunucuAyarla}), istemcide sunucunun
 * gönderdiği alan paketinden ({@code VadiAlaniPayload} → {@link #istemciAyarla}). Hangisine bakılacağını seviye söyler
 * ({@code level.isClientSide()}); tek oyunculuda iki taraf aynı JVM'de ama ayrı alanlarda.
 * <p>
 * Sıcak yollarda (blok değişimi, çarpışma) çağrılır: yalnız önbellekteki kayda bakar, dosya okumaz.
 */
public final class VadiAlani {
	private VadiAlani() {}

	/** Etkin yerleşim + boyut anahtarı + dünyadaki kutu (her soruda yeniden hesaplanmasın). */
	private record Etkin(VadiYerlesimi yerlesim, ResourceKey<Level> anahtar, BoundingBox kutu) {
		static Etkin of(VadiYerlesimi y) {
			if (y == null) return null;
			Identifier id = Identifier.tryParse(y.dunya());
			if (id == null) return null;
			return new Etkin(y, ResourceKey.create(Registries.DIMENSION, id), y.alan());
		}
	}

	/** Sunucunun etkin alanı ({@code etkin} null = alan yok / eski harita) ve hangi sunucu için bilindiği. */
	private record SunucuKaydi(MinecraftServer sahip, Etkin etkin) {}

	/** null = bilinmiyor: ilk soruda VadiNoktalari'den okunur. */
	private static volatile SunucuKaydi sunucu;
	/** İstemcinin bildiği alan (sunucunun paketi; null = yok). */
	private static volatile Etkin istemci;

	// --- Sorular ---------------------------------------------------------------------------------------------------------

	/** Bu dünya Vadi'nin kurulu olduğu dünya mı (alanın dışı da olabilir)? Vadi boyutu hep evet. */
	public static boolean dunyasi(Level level) {
		return yerlesim(level) != null;
	}

	/** Nokta Vadi alanının içinde mi? */
	public static boolean icinde(Level level, BlockPos pos) {
		if (level == null) return false;
		if (level.dimension() == VadiBoyutu.ANAHTAR) return true;
		Etkin e = etkin(level);
		return e != null && level.dimension() == e.anahtar && e.kutu.isInside(pos) && e.yerlesim.maskedeDunya(pos.getX(), pos.getZ());
	}

	public static boolean icinde(Level level, Vec3 pos) {
		return pos != null && icinde(level, pos.x, pos.y, pos.z);
	}

	public static boolean icinde(Level level, double x, double y, double z) {
		if (level == null) return false;
		if (level.dimension() == VadiBoyutu.ANAHTAR) return true;
		Etkin e = etkin(level);
		if (e == null || level.dimension() != e.anahtar) return false;
		BoundingBox k = e.kutu;
		// Kutu blok uçları dahil: [min, max + 1)
		return x >= k.minX() && x < k.maxX() + 1 && y >= k.minY() && y < k.maxY() + 1 && z >= k.minZ() && z < k.maxZ() + 1
				&& e.yerlesim.maskedeDunya(net.minecraft.util.Mth.floor(x), net.minecraft.util.Mth.floor(z));
	}

	/**
	 * Varlık Vadi alanında mı? Yatay (sütun) olarak: haritanın üstünde uçan izleyici, havaya fırlatılan şampiyon da içeride
	 * ({@link #yatayIcinde}).
	 */
	public static boolean icinde(Entity e) {
		return e != null && yatayIcinde(e.level(), e.getX(), e.getZ());
	}

	/**
	 * Varlık maçın alanında mı: maçın seviyesinde ({@link VadiNoktalari#seviye}) ve o dünyada Vadi alanı varsa içinde. Eski,
	 * elle ana dünyaya işaretli haritada (alan yok) maç seviyesinin tamamı; Vadi boyutunda boyutun tamamı. Yalnız sunucu.
	 */
	public static boolean macAlaninda(Entity e) {
		if (e == null || e.level().isClientSide()) return false;
		MinecraftServer s = e.level().getServer();
		if (s == null || e.level() != VadiNoktalari.seviye(s)) return false;
		return !dunyasi(e.level()) || icinde(e);
	}

	/**
	 * Yatay (x, z) olarak alanın içinde mi: yükseklikten bağımsız sorular (ses, mob, giriş) için. Alan kutusu dikeyde yalnız
	 * haritanın bloklarını (yerel y 0…31) kapsar; üstünde uçan / zıplayan da "Vadi'de" sayılır.
	 */
	public static boolean yatayIcinde(Level level, double x, double z) {
		if (level == null) return false;
		if (level.dimension() == VadiBoyutu.ANAHTAR) return true;
		Etkin e = etkin(level);
		if (e == null || level.dimension() != e.anahtar) return false;
		BoundingBox k = e.kutu;
		return x >= k.minX() && x < k.maxX() + 1 && z >= k.minZ() && z < k.maxZ() + 1
				&& e.yerlesim.maskedeDunya(net.minecraft.util.Mth.floor(x), net.minecraft.util.Mth.floor(z));
	}

	/** Bu dünyanın tamamı Vadi mi (ayrı Vadi boyutu)? İzleyici moduna zorlama gibi boyuta özgü kurallar için. */
	public static boolean ayriBoyut(Level level) {
		return level != null && level.dimension() == VadiBoyutu.ANAHTAR;
	}

	/**
	 * Bu dünyadaki Vadi yerleşimi: Vadi boyutunda {@link VadiYerlesimi#AYRI_BOYUT}, yerleştirilmiş Vadi'nin dünyasında o
	 * yerleşim, başka yerde null. Yerel ↔ dünya çevirisi bununla ({@code yerele}, {@code dunyaya}).
	 */
	public static VadiYerlesimi yerlesim(Level level) {
		if (level == null) return null;
		Etkin e = etkin(level);
		if (level.dimension() == VadiBoyutu.ANAHTAR) return e != null && e.yerlesim.ayriBoyut() ? e.yerlesim : VadiYerlesimi.AYRI_BOYUT;
		return e != null && level.dimension() == e.anahtar ? e.yerlesim : null;
	}

	/**
	 * Bu dünyadaki alan kutusu (dünya koordinatı; ayrı boyutta haritanın kutusu, kurallar yine bütün boyuta işler). Yerleşimde
	 * maskeyi kapsayan ölçüm çerçevesidir: "içinde mi" sorusu için {@link #icinde} / {@link #yatayIcinde} (maske). Ortak
	 * nesne: eskimiş {@code move}/{@code encapsulate} ile değiştirme, {@code moved} kullan.
	 */
	public static BoundingBox alan(Level level) {
		if (level == null) return null;
		Etkin e = etkin(level);
		if (level.dimension() == VadiBoyutu.ANAHTAR) return e != null && e.yerlesim.ayriBoyut() ? e.kutu : VadiYerlesimi.AYRI_BOYUT.alan();
		return e != null && level.dimension() == e.anahtar ? e.kutu : null; // önbellekteki kutu (sıcak yol: parça başına doğma)
	}

	/** {@link #alan(Level)}, varlık aramaları için (dikeyde dünyanın tamamı). */
	public static AABB alanKutusu(Level level) {
		BoundingBox k = alan(level);
		if (k == null) return null;
		return new AABB(k.minX(), level.getMinY(), k.minZ(), k.maxX() + 1, level.getMaxY() + 1, k.maxZ() + 1);
	}

	/** Etkin yerleşim (ayrı boyut ya da gerçek dünya; null = alan yok). Sunucuda; istemcide {@link #istemciYerlesimi}. */
	public static VadiYerlesimi sunucuYerlesimi(MinecraftServer server) {
		if (server == null) return null;
		Etkin e = sunucuEtkin(server);
		return e == null ? null : e.yerlesim;
	}

	/** Etkin yerleşimin dünyası (yüklü değilse ya da alan yoksa Vadi boyutu; o da yoksa null). */
	public static net.minecraft.server.level.ServerLevel sunucuSeviyesi(MinecraftServer server) {
		if (server == null) return null;
		Etkin e = sunucuEtkin(server);
		net.minecraft.server.level.ServerLevel l = e == null ? null : server.getLevel(e.anahtar);
		return l != null ? l : VadiBoyutu.seviye(server);
	}

	/** İstemcinin bildiği yerleşim (sunucunun alan paketi; ayrı boyutta da gelir). */
	public static VadiYerlesimi istemciYerlesimi() {
		Etkin e = istemci;
		return e == null ? null : e.yerlesim;
	}

	private static Etkin etkin(Level level) {
		if (level.isClientSide()) return istemci;
		MinecraftServer s = level.getServer();
		return s == null ? null : sunucuEtkin(s);
	}

	private static Etkin sunucuEtkin(MinecraftServer s) {
		SunucuKaydi k = sunucu;
		if ((k == null || k.sahip != s) && s.isSameThread()) {
			sunucuAyarla(s, VadiNoktalari.get(s).alanYerlesimi()); // ilk soru: VadiNoktalari'den (gerekirse dosyadan)
			k = sunucu;
		}
		return k != null && k.sahip == s ? k.etkin : null;
	}

	// --- Durum (yalnız VadiNoktalari ve istemci alıcısı yazar) ---------------------------------------------------------------

	/** {@link VadiNoktalari} okuyunca / kaydedince. */
	public static void sunucuAyarla(MinecraftServer server, VadiYerlesimi y) {
		sunucu = new SunucuKaydi(server, Etkin.of(y));
	}

	/** {@link VadiNoktalari#unut} ve sunucu duruşu: sonraki soru dosyadan yeniden okur. */
	public static void sunucuUnut() {
		sunucu = null;
	}

	/** İstemci alan paketi geldiğinde (null = alan yok) ve bağlantı sıfırlanınca. */
	public static void istemciAyarla(VadiYerlesimi y) {
		istemci = Etkin.of(y);
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.sunucuDurunca("VadiAlani", VadiAlani::sunucuUnut); } // sıfırlama defteri
}
