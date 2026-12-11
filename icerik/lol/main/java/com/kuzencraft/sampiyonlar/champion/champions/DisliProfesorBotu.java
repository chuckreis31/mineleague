package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.mac.BotBaglami;
import com.kuzencraft.sampiyonlar.mac.BotKurali;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Dişli Profesör'ün bot kuralı (Parti 19; ayarlar {@code botlar.json → ozel}):
 * <ul>
 *   <li><b>Taret Kur</b> genel kuralla kullanılmaz: yakında ({@code taretSavas} blok) düşman varken kitle, botun önüne
 *       (düşmana doğru {@code taretOn} blok) taret kurulur; üç taret varsa ve düşman yoksa kurmaz (eskisini sökmesin).</li>
 *   <li><b>Büyük Güncelleme</b> yalnız görünen rakip şampiyona karşı ve Fırtına Bombası ya da roketler hazırken açılır;
 *       sonraki yetenek genel kuralla gelir.</li>
 * </ul>
 */
public final class DisliProfesorBotu implements BotKurali {
	private static final int KUR = 0, ROKET = 1, BOMBA = 2, GUNCELLE = 3;
	/** Testler: kurulan taret sayısı. */
	public int taretKurulan;

	@Override
	public boolean yetenekOnay(BotBaglami b, int slot, LivingEntity hedef) {
		return switch (slot) {
			case KUR -> false; // karar() kurar
			case GUNCELLE -> hedef != null && b.gorunenRakipSampiyon(hedef) && !DisliProfesor.guclu(b.ps()) && (b.hazir(BOMBA) || b.hazir(ROKET));
			default -> true;
		};
	}

	@Override
	public void karar(BotBaglami b) {
		PlayerState ps = b.ps();
		ServerPlayer bot = b.bot();
		if (ps == null || !(ps.sampiyon instanceof DisliProfesor) || DisliProfesor.kit(ps) <= 0 || !b.hazir(KUR) || b.geriCekiliyor()) return;
		double savas = BotBaglami.ozelAyar("taretSavas");
		LivingEntity dusman = null;
		double en = savas * savas;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(bot, bot.position(), savas, 3)) {
			if (!b.gorunur(e) || e instanceof com.kuzencraft.sampiyonlar.champion.Yapi) continue;
			double d = e.distanceToSqr(bot);
			if (d < en) {
				en = d;
				dusman = e;
			}
		}
		if (dusman == null) return;
		Vec3 fark = new Vec3(dusman.getX() - bot.getX(), 0, dusman.getZ() - bot.getZ());
		Vec3 yon = fark.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : fark.normalize();
		double uzak = Math.min(ps.blok(KUR, "menzil") - 0.3, BotBaglami.ozelAyar("taretOn"));
		b.yereBak(bot.position().add(yon.scale(uzak)));
		if (b.kullan(KUR, yon)) taretKurulan++;
	}
}
