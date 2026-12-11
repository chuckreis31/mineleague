package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.mac.BotBaglami;
import com.kuzencraft.sampiyonlar.mac.BotKurali;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Diken Bahçıvan'ın bot kuralı (Parti 19; ayarlar {@code botlar.json → ozel}):
 * <ul>
 *   <li><b>Filiz Atışı</b> genel kuralla atılmaz: menzildeki en yakın görünen rakip şampiyonun ayağına tohum atılır, sonraki
 *       Diken Patlaması / Sarmaşık Kökleri onu bitkiye çevirir.</li>
 *   <li><b>Boğan Çalılık</b> yalnız görünen rakip şampiyona.</li>
 * </ul>
 */
public final class DikenBahcivanBotu implements BotKurali {
	private static final int FILIZ = 1, CALILIK = 3;
	/** Testler: atılan tohum sayısı. */
	public int tohumAtis;

	@Override
	public boolean yetenekOnay(BotBaglami b, int slot, LivingEntity hedef) {
		return switch (slot) {
			case FILIZ -> false; // karar() atar (rakibin ayağına)
			case CALILIK -> hedef != null && b.gorunenRakipSampiyon(hedef);
			default -> true;
		};
	}

	@Override
	public void karar(BotBaglami b) {
		PlayerState ps = b.ps();
		ServerPlayer bot = b.bot();
		if (ps == null || !(ps.sampiyon instanceof DikenBahcivan) || DikenBahcivan.sarj(ps) <= 0 || !b.hazir(FILIZ) || b.geriCekiliyor()) return;
		double menzil = ps.blok(FILIZ, "menzil") * BotBaglami.ozelAyar("tohumMenzil");
		LivingEntity rakip = null;
		double en = Double.MAX_VALUE;
		for (LivingEntity e : b.rakipSampiyonlar(bot.position(), menzil)) {
			double d = e.distanceToSqr(bot);
			if (d < en) {
				en = d;
				rakip = e;
			}
		}
		if (rakip == null) return;
		b.yereBak(rakip.position());
		if (b.kullan(FILIZ, null)) tohumAtis++;
	}
}
