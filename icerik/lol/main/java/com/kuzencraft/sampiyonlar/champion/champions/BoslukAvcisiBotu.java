package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.YetenekEvrimi;
import com.kuzencraft.sampiyonlar.mac.BotBaglami;
import com.kuzencraft.sampiyonlar.mac.BotKurali;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Boşluk Avcısı'nın bot kuralı (Parti 20):
 * <ul>
 *   <li><b>Evrim</b>: puanı olunca kendisi seçer, sıra Yarık Pençe → Av Sıçrayışı → Gölge Kılığı → Diken Atışı (LoL'de en
 *       yaygın sıra; seçilemeyen atlanır).</li>
 *   <li><b>Av Sıçrayışı</b> yalnız şampiyona ya da yalnız (dostsuz) hedefe; minyon dalgasına sıçramaz.</li>
 *   <li><b>Gölge Kılığı</b> yalnız menzildeki ({@code mcBotUltiMenzil}) görünen rakip şampiyona karşı.</li>
 * </ul>
 */
public final class BoslukAvcisiBotu implements BotKurali {
	private static final int PENCE = 0, DIKEN = 1, SICRAYIS = 2, KILIK = 3;
	/** Evrim sırası. */
	public static final int[] SIRA = {PENCE, SICRAYIS, KILIK, DIKEN};
	/** Testler: botun seçtiği evrim sayısı. */
	public int evrimSecimi;

	@Override
	public boolean yetenekOnay(BotBaglami b, int slot, LivingEntity hedef) {
		PlayerState ps = b.ps();
		if (ps == null || hedef == null) return slot != KILIK && slot != SICRAYIS;
		return switch (slot) {
			case SICRAYIS -> Katilim.sampiyonMu(hedef) || Hedefleme.yalnizMi(hedef, BoslukAvcisi.yalnizYaricap(ps));
			case KILIK -> b.gorunenRakipSampiyon(hedef) && b.kenarMesafe(hedef) <= ps.statlar.veri.sayi("mcBotUltiMenzil");
			default -> true;
		};
	}

	@Override
	public void karar(BotBaglami b) {
		evrimSec(b.bot(), b.ps());
	}

	/** Puan varsa sıradaki seçilebilir yuvayı evrimleştirir; seçtiyse true. */
	public boolean evrimSec(ServerPlayer bot, PlayerState ps) {
		if (ps == null || YetenekEvrimi.puan(bot, ps) <= 0) return false;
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
