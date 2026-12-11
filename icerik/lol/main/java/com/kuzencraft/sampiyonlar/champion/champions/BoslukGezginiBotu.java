package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.mac.BotBaglami;
import com.kuzencraft.sampiyonlar.mac.BotKurali;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Boşluk Gezgini'nin bot kuralı (Parti 20). Evrim eşikle kendiliğinden gelir (botun seçeceği bir şey yok); kural yalnız iki
 * yeteneği kısıtlar:
 * <ul>
 *   <li><b>Av Atılımı</b>: yalnız plazma işaretli, görünen rakip şampiyona ve botun canı {@code mcBotUltiCan} oranından
 *       yüksekken (yarı ölü avcı rakibin ortasına atılmasın).</li>
 *   <li><b>Güç Taşkını</b> dolarken vuramaz: yalnız geri çekilirken ya da hedef şampiyon vuruş menzilinin dışındayken (kovalama).</li>
 * </ul>
 */
public final class BoslukGezginiBotu implements BotKurali {
	private static final int DOLUM = 2, ATILIM = 3;

	@Override
	public boolean yetenekOnay(BotBaglami b, int slot, LivingEntity hedef) {
		PlayerState ps = b.ps();
		ServerPlayer bot = b.bot();
		if (ps == null || !(ps.sampiyon instanceof BoslukGezgini bg)) return true;
		return switch (slot) {
			case ATILIM -> hedef != null && b.gorunenRakipSampiyon(hedef) && BoslukGezgini.isaretliMi(bot, ps, hedef)
					&& bot.getHealth() / bot.getMaxHealth() >= ps.statlar.veri.sayi("mcBotUltiCan") && bg.atilimHedefi(bot, ps) != null;
			case DOLUM -> b.geriCekiliyor() || hedef != null && Katilim.sampiyonMu(hedef) && b.kenarMesafe(hedef) > b.menzil();
			default -> true;
		};
	}
}
