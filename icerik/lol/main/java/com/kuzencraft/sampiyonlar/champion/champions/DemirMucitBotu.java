package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.YetenekEvrimi;
import com.kuzencraft.sampiyonlar.mac.BotBaglami;
import com.kuzencraft.sampiyonlar.mac.BotKurali;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Demir Mucit'in bot kuralı (Parti 20):
 * <ul>
 *   <li><b>Evrim</b>: 100 parçada kendisi seçer, sıra Kesici Işın → Kıvılcım Şoku → Bükülme Alanı → Fırtına Çekirdeği (ulti
 *       zaten en son açılır).</li>
 *   <li><b>Fırtına Çekirdeği</b> yalnız rakip şampiyona; fırtına sürerken her karar aralığında en yakın görünen rakip
 *       şampiyona yönlendirilir (tekrar basış).</li>
 * </ul>
 */
public final class DemirMucitBotu implements BotKurali {
	private static final int ISIN = 2, EMIS = 0, ALAN = 1, FIRTINA = 3;
	public static final int[] SIRA = {ISIN, EMIS, ALAN, FIRTINA};
	public int evrimSecimi, yonlendirme;

	@Override
	public boolean yetenekOnay(BotBaglami b, int slot, LivingEntity hedef) {
		if (slot == FIRTINA) return hedef != null && Katilim.sampiyonMu(hedef) && b.gorunenRakipSampiyon(hedef);
		return true;
	}

	@Override
	public void karar(BotBaglami b) {
		ServerPlayer bot = b.bot();
		PlayerState ps = b.ps();
		if (ps == null) return;
		evrimSec(bot, ps);
		if (DemirMucit.firtinaVar(ps)) {
			LivingEntity en = null;
			double enD = Double.MAX_VALUE;
			for (LivingEntity e : b.rakipSampiyonlar(DemirMucit.firtinaKonumu(ps), 12)) {
				double d = e.position().distanceToSqr(DemirMucit.firtinaKonumu(ps));
				if (d < enD) {
					enD = d;
					en = e;
				}
			}
			if (en != null && enD > 1.5 * 1.5) {
				b.yereBak(en.position());
				b.tekrarBas(FIRTINA);
				yonlendirme++;
			}
		}
	}

	/** Seçilebilir yuvayı sıraya göre evrimleştirir; seçtiyse true. */
	public boolean evrimSec(ServerPlayer bot, PlayerState ps) {
		if (YetenekEvrimi.puan(bot, ps) <= 0) return false;
		int secilebilir = YetenekEvrimi.secilebilirler(bot, ps);
		for (int slot : SIRA) {
			if ((secilebilir & (1 << slot)) != 0 && YetenekEvrimi.sec(bot, slot) == null) {
				evrimSecimi++;
				return true;
			}
		}
		return false;
	}
}
