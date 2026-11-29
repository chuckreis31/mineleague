package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Mac;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Uzak yere ışınlanma (LoL "global teleport": Kart Falcısı'nın Kader'i; Parti 17, sonra Galio/Pantheon benzerleri). Üç parça:
 * <ol>
 *   <li>{@link #rakipleriAc}: bütün rakip şampiyonlar takıma süreli açığa çıkar (sis ve çalı içinde de; {@link EkGorus}).</li>
 *   <li>{@link #nokta}: hedef yer; maçta gerçek oyuncuya harita açılır ({@link HaritaHedefi}, seçim yeteneği yeniden basar),
 *       maç dışında ve botta nişangahın yeri.</li>
 *   <li>{@link #baslat}: kanal (yerinde kalır; sersemletme / susturma / kök keser: {@link Kanal}), varış yerinde ve
 *       oyuncuda görsel, kanal bitince {@link Hareket#isinlanNoktaya}.</li>
 * </ol>
 * İkinci basış {@link Champion#hareketYetenegi} bildirir (köklü / yere bağlıyken kullanılmaz).
 */
public final class UzakIsinlanma {
	private UzakIsinlanma() {}

	/**
	 * Oyuncunun dünyasındaki bütün rakip şampiyonları (oyuncu, bot, kukla) {@code tick} boyunca takımına açığa çıkarır.
	 * @return açığa çıkanlar
	 */
	public static List<LivingEntity> rakipleriAc(ServerPlayer p, int tick) {
		List<LivingEntity> l = new ArrayList<>();
		String takim = Takimlar.takimi(p);
		int bitis = Mac.oyunSuresi() + tick;
		ServerLevel level = p.level();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(512),
				x -> x != p && (x instanceof ServerPlayer || x instanceof Kukla) && KitleKontrol.dusmanMi(p, x))) {
			if (e instanceof ServerPlayer sp && sp.isSpectator()) continue;
			if (takim != null) EkGorus.aciga(takim, e, bitis);
			l.add(e);
		}
		return l;
	}

	/**
	 * Işınlanma yeri. Maçta gerçek oyuncu henüz seçmediyse harita açılır ve null döner (yetenek o basışta işlemez; seçimle
	 * yeniden basılır); seçilen yer menzil dışıysa da null (uyarı {@link HaritaHedefi#nokta}'da). Maç dışında / botta
	 * nişangahın zemini.
	 */
	public static @Nullable Vec3 nokta(ServerPlayer p, int yuva, double menzil) {
		if (HaritaHedefi.noktaSecildi(p)) return HaritaHedefi.nokta(p, menzil);
		if (HaritaHedefi.sorNokta(p, yuva, menzil, 1.5)) return null;
		return Hedefleme.yereNisan(p, menzil);
	}

	/**
	 * Kanalı başlatır; bitince oyuncu {@code nokta}ya ışınlanır. @param stilYer varış yerindeki zemin görseli
	 * ({@link GorselEfekt#yer}; 0 = yok) @param stilOyuncu oyuncunun üstündeki görsel ({@link GorselEfekt#varlik}; 0 = yok)
	 * @param vardi ışınlandıktan sonra (null olabilir) @param kesildi kanal kesilince (null olabilir)
	 */
	public static void baslat(ServerPlayer p, Vec3 nokta, int kanal, int stilYer, int stilOyuncu, @Nullable Runnable vardi,
			@Nullable Runnable kesildi) {
		ServerLevel level = p.level();
		int yerId = stilYer != 0 ? GorselEfekt.yer(level, stilYer, nokta.add(0, 0.05, 0), 1.2, kanal + 4) : 0;
		int oyuncuId = stilOyuncu != 0 ? GorselEfekt.varlik(level, stilOyuncu, p, 1, kanal + 2) : 0;
		level.playSound(null, nokta.x, nokta.y, nokta.z, SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.35F, 1.6F);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.35F, 1.6F);
		Kanal.baslat(p, kanal, true, null, () -> {
			Vec3 once = p.position();
			if (Hareket.isinlanNoktaya(p, nokta)) {
				level.playSound(null, once.x, once.y, once.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.0F);
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.0F);
				if (vardi != null) vardi.run();
			}
		}, () -> {
			if (yerId > 0) GorselEfekt.bitir(level, yerId, nokta);
			if (oyuncuId > 0) GorselEfekt.bitir(level, oyuncuId, p.position());
			if (kesildi != null) kesildi.run();
		});
	}
}
