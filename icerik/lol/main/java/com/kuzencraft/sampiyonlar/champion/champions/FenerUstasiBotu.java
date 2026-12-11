package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.mac.BotBaglami;
import com.kuzencraft.sampiyonlar.mac.BotKurali;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Fener Ustası'nın bot kuralı (Parti 19; ayarlar {@code botlar.json → ozel}):
 * <ul>
 *   <li><b>Fener Sıçrayışı</b> geri çekilirken atılmaz (rakibin içine sıçramasın).</li>
 *   <li><b>Karşı Duruş</b> yalnız yakında ({@code karsiYakin} blok) rakip şampiyon ya da en az iki düşman varken açılır;
 *       1 sn geçince çevresinde rakip varsa tekrar basıp sersemletir (yoksa süre sonunda kendiliğinden).</li>
 *   <li><b>Usta Fenerci</b> yalnız alanında görünen rakip şampiyon varken.</li>
 * </ul>
 */
public final class FenerUstasiBotu implements BotKurali {
	private static final int SICRA = 0, KARSI = 2, USTA = 3;
	/** Testler: Karşı Duruş'u erken patlatma sayısı. */
	public int erkenPatlatma;

	@Override
	public boolean yetenekOnay(BotBaglami b, int slot, LivingEntity hedef) {
		ServerPlayer bot = b.bot();
		PlayerState ps = b.ps();
		return switch (slot) {
			case SICRA -> !b.geriCekiliyor();
			case KARSI -> {
				double r = BotBaglami.ozelAyar("karsiYakin");
				yield !b.rakipSampiyonlar(bot.position(), r).isEmpty() || KitleKontrol.alandakiDusmanlar(bot, bot.position(), r, 3).size() >= 2;
			}
			case USTA -> ps != null && !b.rakipSampiyonlar(bot.position(), ps.blok(USTA, "yaricap")).isEmpty();
			default -> true;
		};
	}

	@Override
	public void tick(BotBaglami b) {
		PlayerState ps = b.ps();
		ServerPlayer bot = b.bot();
		if (ps == null || !(ps.sampiyon instanceof FenerUstasi) || !FenerUstasi.kacinmada(ps)) return;
		if (!ps.sampiyon.tekrarKullanilabilir(bot, ps, KARSI)) return;
		if (!b.rakipSampiyonlar(bot.position(), ps.blok(KARSI, "yaricap")).isEmpty()) {
			b.tekrarBas(KARSI);
			erkenPatlatma++;
		}
	}
}
